package io.github.kouhe3.effectframework.fabric.audit;

import io.github.kouhe3.effectframework.meta.MiniJson;
import io.github.kouhe3.effectframework.verify.Diagnostic;
import io.github.kouhe3.effectframework.verify.Severity;
import module java.base;
import org.objectweb.asm.AnnotationVisitor;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;

/// Best-effort pre-launch audit of third-party raw mixin classes. Reports raw mixins targeting
/// bridge-managed methods and high-signal overlaps between raw mixins. These reports are MAYBE
/// UNSAFE warnings; they do not prove a runtime conflict.
public final class RawMixinAuditor {
    public record MixinClassInput(String modId, String className, byte[] classBytes) {
        public MixinClassInput {
            Objects.requireNonNull(modId, "modId");
            Objects.requireNonNull(className, "className");
            classBytes = classBytes == null ? null : classBytes.clone();
        }

        @Override
        public byte[] classBytes() {
            return classBytes == null ? null : classBytes.clone();
        }
    }

    private static final String MIXIN_ANNOTATION = "Lorg/spongepowered/asm/mixin/Mixin;";
    private static final String OVERWRITE_ANNOTATION = "Lorg/spongepowered/asm/mixin/Overwrite;";
    private static final String MIXIN_INJECTION_PREFIX = "Lorg/spongepowered/asm/mixin/injection/";
    private static final String MIXIN_EXTRAS_PREFIX = "Lcom/llamalad7/mixinextras/injector/";

    private RawMixinAuditor() {
    }

    /// Parses the package and mixin class names of a Mixin JSON config. Only common and server
    /// mixins are returned for a server launch; client-only entries are included when requested.
    public static List<String> parseMixinConfigClassNames(String json, boolean includeClient) {
        Object parsed = MiniJson.parse(json);
        if (!(parsed instanceof Map<?, ?> map)) {
            throw new IllegalArgumentException("mixin config root must be a JSON object");
        }
        String packageName = "";
        Object pkgValue = map.get("package");
        if (pkgValue != null) {
            if (!(pkgValue instanceof String s)) {
                throw new IllegalArgumentException("mixin config package must be a string");
            }
            packageName = s;
        }
        LinkedHashSet<String> result = new LinkedHashSet<>();
        addConfigEntries(map.get("mixins"), packageName, result);
        addConfigEntries(map.get("server"), packageName, result);
        if (includeClient) {
            addConfigEntries(map.get("client"), packageName, result);
        }
        return List.copyOf(result);
    }

    private static void addConfigEntries(Object entries, String packageName, Set<String> out) {
        if (entries == null) {
            return;
        }
        if (!(entries instanceof List<?> list)) {
            throw new IllegalArgumentException("mixin config mixin list must be an array");
        }
        for (Object entry : list) {
            if (!(entry instanceof String s) || s.isBlank()) {
                throw new IllegalArgumentException("mixin config entry must be a non-empty string");
            }
            String className;
            if (packageName.isBlank()) {
                className = s;
            } else {
                className = packageName + "." + s;
            }
            out.add(className);
        }
    }

    public static List<Diagnostic> audit(Collection<MixinClassInput> inputs) {
        Set<Diagnostic> diagnostics = new LinkedHashSet<>();
        List<Occurrence> occurrences = new ArrayList<>();
        for (MixinClassInput input : inputs) {
            if (input == null || input.classBytes() == null) {
                continue;
            }
            Collected collected = collect(input.classBytes());
            for (String target : collected.targets) {
                for (Injection injection : collected.injections) {
                    for (String selector : injection.selectors) {
                        String methodName = selectorMethodName(selector);
                        if (methodName != null) {
                            occurrences.add(new Occurrence(
                                    input.modId(),
                                    input.className(),
                                    collected.priority,
                                    target,
                                    methodName,
                                    injection.kind,
                                    selectorDescriptor(selector),
                                    injection.at,
                                    injection.atTarget,
                                    injection.ordinal,
                                    injection.index
                            ));
                        }
                    }
                }
            }
            for (BridgeManagedTargets.ManagedTarget managed : BridgeManagedTargets.all()) {
                if (!collected.targets.contains(managed.className())) {
                    continue;
                }
                for (Injection injection : collected.injections) {
                    for (String selector : injection.selectors) {
                        if (matchesSelector(selector, managed.methodName(), managed.descriptor())) {
                            String targetDisplay = managed.className().replace('/', '.')
                                    + "#" + managed.methodName() + managed.descriptor();
                            diagnostics.add(new Diagnostic(
                                    Severity.MAYBE_UNSAFE,
                                    "BRIDGE-W020",
                                    "raw mixin mod=" + input.modId() + " class=" + input.className()
                                            + " " + injection.kind + " targets bridge-managed " + targetDisplay
                                            + injection.describeDetail()
                            ));
                        }
                    }
                }
            }
        }
        Set<String> reportedPairs = new LinkedHashSet<>();
        for (int i = 0; i < occurrences.size(); i++) {
            for (int j = i + 1; j < occurrences.size(); j++) {
                Occurrence a = occurrences.get(i);
                Occurrence b = occurrences.get(j);
                if (a.modId.equals(b.modId)
                        || a.className.equals(b.className)
                        || !a.targetClass.equals(b.targetClass)
                        || !a.methodName.equals(b.methodName)
                        || !descriptorCompatible(a.descriptor, b.descriptor)) {
                    continue;
                }
                OverlapKind overlap = classifyOverlap(a, b);
                if (overlap == OverlapKind.NONE) {
                    continue;
                }
                String pairKey = pairKey(a, b);
                if (!reportedPairs.add(pairKey)) {
                    continue;
                }
                String code = overlap == OverlapKind.ORDER_DEPENDENT_INJECT ? "BRIDGE-W022" : "BRIDGE-W021";
                diagnostics.add(new Diagnostic(
                        Severity.MAYBE_UNSAFE,
                        code,
                        "raw mixin " + overlap.description + " target=" + a.targetClass.replace('/', '.')
                                + "#" + a.methodName
                                + " between " + a.modId + "(" + a.className + " " + a.kind
                                + " priority=" + a.priority + a.detailDescription() + ") and "
                                + b.modId + "(" + b.className + " " + b.kind
                                + " priority=" + b.priority + b.detailDescription() + "); "
                                + priorityAdvice(a, b)
                ));
            }
        }
        return List.copyOf(diagnostics);
    }

    private static String pairKey(Occurrence a, Occurrence b) {
        String aKey = a.kind + "|" + a.detailKey();
        String bKey = b.kind + "|" + b.detailKey();
        return a.className.compareTo(b.className) <= 0
                ? a.className + "|" + aKey + "|" + b.className + "|" + bKey
                : b.className + "|" + bKey + "|" + a.className + "|" + aKey;
    }

    private static OverlapKind classifyOverlap(Occurrence a, Occurrence b) {
        if (a.kind.equals("Overwrite") || b.kind.equals("Overwrite")) {
            return OverlapKind.HIGH_SIGNAL;
        }
        if (a.kind.equals("Redirect") && b.kind.equals("Redirect")) {
            if (callSiteCompatible(a, b)) {
                return OverlapKind.HIGH_SIGNAL;
            }
            return OverlapKind.NONE;
        }
        if (a.kind.equals("WrapOperation") && b.kind.equals("WrapOperation")) {
            return callSiteCompatible(a, b) ? OverlapKind.HIGH_SIGNAL : OverlapKind.NONE;
        }
        if (a.kind.equals("ModifyConstant") && b.kind.equals("ModifyConstant")) {
            if (a.ordinal >= 0 && b.ordinal >= 0 && a.ordinal != b.ordinal) {
                return OverlapKind.NONE;
            }
            return OverlapKind.HIGH_SIGNAL;
        }
        if (a.kind.equals("ModifyVariable") && b.kind.equals("ModifyVariable")) {
            if (a.ordinal >= 0 && b.ordinal >= 0 && a.ordinal != b.ordinal) {
                return OverlapKind.NONE;
            }
            if (a.index >= 0 && b.index >= 0 && a.index != b.index) {
                return OverlapKind.NONE;
            }
            return OverlapKind.HIGH_SIGNAL;
        }
        if (a.kind.equals("Inject") && b.kind.equals("Inject")) {
            if (isOrderDependentPoint(a) || isOrderDependentPoint(b)) {
                if (a.at.isBlank() || b.at.isBlank() || a.at.equalsIgnoreCase(b.at)) {
                    return OverlapKind.ORDER_DEPENDENT_INJECT;
                }
            }
            return OverlapKind.NONE;
        }
        return OverlapKind.NONE;
    }

    private static boolean isOrderDependentPoint(Occurrence occurrence) {
        String at = occurrence.at.trim().toUpperCase(Locale.ROOT);
        return at.equals("RETURN") || at.equals("TAIL") || at.equals("HEAD");
    }

    private static boolean callSiteCompatible(Occurrence a, Occurrence b) {
        if (!a.atTarget.isBlank() && !b.atTarget.isBlank() && !a.atTarget.equals(b.atTarget)) {
            return false;
        }
        return true;
    }

    private static String priorityAdvice(Occurrence a, Occurrence b) {
        if (a.priority == b.priority) {
            return "equal priority; Mixin load order arbitrates (application order is not guaranteed)";
        }
        return a.priority > b.priority
                ? a.className + " has higher priority and applies first"
                : b.className + " has higher priority and applies first";
    }

    private enum OverlapKind {
        NONE("none"),
        HIGH_SIGNAL("overlap"),
        ORDER_DEPENDENT_INJECT("order-dependent Inject overlap");

        private final String description;

        OverlapKind(String description) {
            this.description = description;
        }
    }

    private static String selectorMethodName(String selector) {
        if (selector == null) {
            return null;
        }
        String s = selector.trim();
        if (s.startsWith("L")) {
            int semi = s.indexOf(';');
            if (semi >= 0) {
                s = s.substring(semi + 1);
            }
        }
        int paren = s.indexOf('(');
        String namePart = paren >= 0 ? s.substring(0, paren) : s;
        if (namePart.isEmpty() || namePart.equals("*")) {
            return null;
        }
        return namePart;
    }

    private static String selectorDescriptor(String selector) {
        if (selector == null) {
            return null;
        }
        int paren = selector.indexOf('(');
        return paren >= 0 ? selector.substring(paren) : null;
    }

    private static boolean descriptorCompatible(String a, String b) {
        return a == null || b == null || a.equals(b);
    }

    private static boolean matchesSelector(String selector, String methodName, String descriptor) {
        if (selector == null) {
            return false;
        }
        String s = selector.trim();
        if (s.startsWith("L")) {
            int semi = s.indexOf(';');
            if (semi >= 0) {
                s = s.substring(semi + 1);
            }
        }
        int paren = s.indexOf('(');
        String namePart = paren >= 0 ? s.substring(0, paren) : s;
        String descPart = paren >= 0 ? s.substring(paren) : null;
        if (!namePart.equals(methodName) && !namePart.equals("*")) {
            return false;
        }
        return descPart == null || descPart.equals(descriptor);
    }

    private record Occurrence(
            String modId,
            String className,
            int priority,
            String targetClass,
            String methodName,
            String kind,
            String descriptor,
            String at,
            String atTarget,
            int ordinal,
            int index
    ) {
        private String detailDescription() {
            StringBuilder builder = new StringBuilder();
            if (!at.isBlank()) {
                builder.append(" at=").append(at);
            }
            if (!atTarget.isBlank()) {
                builder.append(" call=").append(atTarget);
            }
            if (ordinal >= 0) {
                builder.append(" ordinal=").append(ordinal);
            }
            if (index >= 0) {
                builder.append(" index=").append(index);
            }
            return builder.toString();
        }

        private String detailKey() {
            return at + "|" + atTarget + "|" + ordinal + "|" + index;
        }
    }

    private static final class Injection {
        private final String kind;
        private final List<String> selectors;
        private final String at;
        private final String atTarget;
        private final int ordinal;
        private final int index;

        private Injection(
                String kind,
                List<String> selectors,
                String at,
                String atTarget,
                int ordinal,
                int index
        ) {
            this.kind = kind;
            this.selectors = List.copyOf(selectors);
            this.at = at == null ? "" : at;
            this.atTarget = atTarget == null ? "" : atTarget;
            this.ordinal = ordinal;
            this.index = index;
        }

        private String describeDetail() {
            StringBuilder builder = new StringBuilder();
            if (!at.isBlank()) {
                builder.append(" at=").append(at);
            }
            if (!atTarget.isBlank()) {
                builder.append(" call=").append(atTarget);
            }
            if (ordinal >= 0) {
                builder.append(" ordinal=").append(ordinal);
            }
            if (index >= 0) {
                builder.append(" index=").append(index);
            }
            return builder.toString();
        }
    }

    private static final class Collected {
        private final Set<String> targets = new LinkedHashSet<>();
        private final List<Injection> injections = new ArrayList<>();
        private int priority = 1000;
    }

    private static Collected collect(byte[] classBytes) {
        Collected collected = new Collected();
        new ClassReader(classBytes).accept(new ClassVisitor(Opcodes.ASM9) {
            @Override
            public AnnotationVisitor visitAnnotation(String descriptor, boolean visible) {
                if (!MIXIN_ANNOTATION.equals(descriptor)) {
                    return null;
                }
                return new AnnotationVisitor(Opcodes.ASM9) {
                    @Override
                    public void visit(String name, Object value) {
                        if ("value".equals(name) && value instanceof Type type) {
                            collected.targets.add(type.getInternalName());
                        } else if ("targets".equals(name) && value instanceof String target) {
                            addTarget(target, collected);
                        } else if ("priority".equals(name) && value instanceof Integer priority) {
                            collected.priority = priority;
                        }
                    }

                    @Override
                    public AnnotationVisitor visitArray(String name) {
                        if (!"value".equals(name) && !"targets".equals(name)) {
                            return null;
                        }
                        return new AnnotationVisitor(Opcodes.ASM9) {
                            @Override
                            public void visit(String _ignored, Object value) {
                                if ("value".equals(name) && value instanceof Type type) {
                                    collected.targets.add(type.getInternalName());
                                } else if ("targets".equals(name) && value instanceof String target) {
                                    addTarget(target, collected);
                                }
                            }
                        };
                    }
                };
            }

            @Override
            public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                return new MethodVisitor(Opcodes.ASM9) {
                    @Override
                    public AnnotationVisitor visitAnnotation(String annotationDescriptor, boolean visible) {
                        if (OVERWRITE_ANNOTATION.equals(annotationDescriptor)) {
                            collected.injections.add(new Injection(
                                    "Overwrite", List.of(name + descriptor), "", "", -1, -1));
                            return null;
                        }
                        String kind = injectionKind(annotationDescriptor);
                        if (kind == null) {
                            return null;
                        }
                        return new InjectionVisitor(collected, kind);
                    }
                };
            }
        }, ClassReader.SKIP_FRAMES);
        return collected;
    }

    private static final class InjectionVisitor extends AnnotationVisitor {
        private final Collected collected;
        private final String kind;
        private final List<String> selectors = new ArrayList<>();
        private String at = "";
        private String atTarget = "";
        private int ordinal = -1;
        private int index = -1;

        private InjectionVisitor(Collected collected, String kind) {
            super(Opcodes.ASM9);
            this.collected = collected;
            this.kind = kind;
        }

        @Override
        public void visit(String name, Object value) {
            if ("method".equals(name) && value instanceof String selector) {
                selectors.add(selector);
            } else if ("ordinal".equals(name) && value instanceof Integer number) {
                ordinal = number;
            } else if ("index".equals(name) && value instanceof Integer number) {
                index = number;
            }
        }

        @Override
        public AnnotationVisitor visitAnnotation(String name, String descriptor) {
            if ("at".equals(name)) {
                return new AnnotationVisitor(Opcodes.ASM9) {
                    @Override
                    public void visit(String key, Object value) {
                        if ("value".equals(key) && value instanceof String string) {
                            at = string;
                        } else if ("target".equals(key) && value instanceof String string) {
                            atTarget = string;
                        }
                    }
                };
            }
            return null;
        }

        @Override
        public AnnotationVisitor visitArray(String name) {
            if ("method".equals(name)) {
                return new AnnotationVisitor(Opcodes.ASM9) {
                    @Override
                    public void visit(String _ignored, Object value) {
                        if (value instanceof String selector) {
                            selectors.add(selector);
                        }
                    }
                };
            }
            if ("at".equals(name)) {
                return new AnnotationVisitor(Opcodes.ASM9) {
                    @Override
                    public AnnotationVisitor visitAnnotation(String _name, String descriptor) {
                        return new AnnotationVisitor(Opcodes.ASM9) {
                            @Override
                            public void visit(String key, Object value) {
                                if ("value".equals(key) && value instanceof String string) {
                                    at = string;
                                } else if ("target".equals(key) && value instanceof String string) {
                                    atTarget = string;
                                }
                            }
                        };
                    }
                };
            }
            return null;
        }

        @Override
        public void visitEnd() {
            if (!selectors.isEmpty()) {
                collected.injections.add(new Injection(kind, selectors, at, atTarget, ordinal, index));
            }
        }
    }

    private static void addTarget(String rawTarget, Collected collected) {
        String target = rawTarget.trim();
        if (target.startsWith("L") && target.endsWith(";")) {
            target = target.substring(1, target.length() - 1);
        }
        collected.targets.add(target.replace('.', '/'));
    }

    private static String injectionKind(String descriptor) {
        if (descriptor == null) {
            return null;
        }
        if (!descriptor.startsWith(MIXIN_INJECTION_PREFIX) && !descriptor.startsWith(MIXIN_EXTRAS_PREFIX)) {
            return null;
        }
        int lastSlash = descriptor.lastIndexOf('/');
        int end = descriptor.endsWith(";") ? descriptor.length() - 1 : descriptor.length();
        if (lastSlash < 0 || lastSlash + 1 >= end) {
            return null;
        }
        return descriptor.substring(lastSlash + 1, end);
    }
}
