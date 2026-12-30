package io.github.kouhe3.effectframework.processor;

import io.github.kouhe3.effectframework.api.Provides;
import io.github.kouhe3.effectframework.api.SlotCatalog;
import io.github.kouhe3.effectframework.api.SlotMode;
import io.github.kouhe3.effectframework.meta.ContractKeys;
import io.github.kouhe3.effectframework.meta.ProviderDescriptor;
import java.io.IOException;
import java.io.Writer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import javax.annotation.processing.AbstractProcessor;
import javax.annotation.processing.RoundEnvironment;
import javax.annotation.processing.SupportedAnnotationTypes;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.TypeElement;
import javax.lang.model.util.ElementFilter;
import javax.tools.Diagnostic;
import javax.tools.FileObject;
import javax.tools.StandardLocation;

@SupportedAnnotationTypes(ProvidesProcessor.PROVIDES)
public final class ProvidesProcessor extends AbstractProcessor {
    public static final String PROVIDES = "io.github.kouhe3.effectframework.api.Provides";
    public static final String METADATA_PATH = "META-INF/bridge/providers.jsonl";
    private static final Pattern TARGET_PATTERN = Pattern.compile(
            "(?:[a-z0-9_.-]+:[a-z0-9_./-]+|#[a-z0-9_.-]+:[a-z0-9_./-]+|class:[A-Za-z_$][A-Za-z0-9_$.]*)");
    private static final Pattern CONTRACT_PATTERN = Pattern.compile(
            "(?:[a-z0-9_.-]+/)?[a-z0-9_.-]+:[a-z0-9_./-]+(?:@[1-9][0-9]*)?");

    @Override
    public SourceVersion getSupportedSourceVersion() {
        return SourceVersion.latestSupported();
    }

    @Override
    public boolean process(Set<? extends TypeElement> annotations, RoundEnvironment roundEnv) {
        if (roundEnv.processingOver()) {
            return false;
        }
        TypeElement providesType = processingEnv.getElementUtils().getTypeElement(PROVIDES);
        if (providesType == null) {
            return false;
        }
        Set<? extends Element> elements = roundEnv.getElementsAnnotatedWith(providesType);
        if (elements.isEmpty()) {
            return false;
        }

        boolean valid = true;
        List<ProviderDescriptor> descriptors = new ArrayList<>();
        Map<String, Element> exclusiveOwners = new HashMap<>();
        Map<String, TypeElement> chainOrders = new HashMap<>();
        for (Element element : elements) {
            if (element.getKind() != ElementKind.CLASS) {
                error(element, "BRIDGE-E001", "@Provides may only be applied to a class");
                valid = false;
                continue;
            }
            TypeElement type = (TypeElement) element;
            Provides provides = type.getAnnotation(Provides.class);
            if (provides == null) {
                error(type, "BRIDGE-E002", "cannot read @Provides annotation");
                valid = false;
                continue;
            }
            String slot = provides.slot();
            String target = provides.target();
            SlotMode mode = provides.mode();
            String contractName = SlotCatalog.slotInterfaces().get(slot);
            if (contractName == null) {
                error(type, "BRIDGE-E003", "unknown slot: " + slot);
                valid = false;
                continue;
            }
            if (target == null || !TARGET_PATTERN.matcher(target).matches()) {
                error(type, "BRIDGE-E004", "invalid target id: " + target);
                valid = false;
                continue;
            }
            if (mode == null) {
                error(type, "BRIDGE-E005", "slot mode is missing");
                valid = false;
                continue;
            }
            TypeElement contract = processingEnv.getElementUtils().getTypeElement(contractName);
            if (contract == null || !processingEnv.getTypeUtils().isAssignable(type.asType(), contract.asType())) {
                error(type, "BRIDGE-E006", "provider must implement " + contractName + " for slot " + slot);
                valid = false;
                continue;
            }
            Set<Modifier> modifiers = type.getModifiers();
            if (!modifiers.contains(Modifier.PUBLIC) || modifiers.contains(Modifier.ABSTRACT)) {
                error(type, "BRIDGE-E007", "provider class must be public and non-abstract");
                valid = false;
                continue;
            }
            if (type.getEnclosingElement() instanceof TypeElement && !modifiers.contains(Modifier.STATIC)) {
                error(type, "BRIDGE-E008", "nested provider class must be static");
                valid = false;
                continue;
            }
            List<ExecutableElement> constructors = ElementFilter.constructorsIn(type.getEnclosedElements());
            if (!constructors.isEmpty()) {
                boolean hasPublicNoArg = constructors.stream().anyMatch(c ->
                        c.getParameters().isEmpty() && c.getModifiers().contains(Modifier.PUBLIC));
                if (!hasPublicNoArg) {
                    error(type, "BRIDGE-E009", "provider class must have a public no-argument constructor");
                    valid = false;
                    continue;
                }
            }
            if (mode == SlotMode.EXCLUSIVE) {
                String key = slot + "\u0000" + target;
                Element previous = exclusiveOwners.putIfAbsent(key, type);
                if (previous != null) {
                    error(type, "BRIDGE-E040", "slot=" + slot + " target=" + target
                            + " already has EXCLUSIVE provider " + ((TypeElement) previous).getQualifiedName());
                    valid = false;
                    continue;
                }
            }
            String scope = provides.scope();
            int version = provides.version();
            if (scope == null || !scope.matches("[a-z0-9_.-]+")) {
                error(type, "BRIDGE-E062", "invalid contract scope: " + scope);
                valid = false;
                continue;
            }
            if (version < 1) {
                error(type, "BRIDGE-E062", "contract version must be >= 1: " + version);
                valid = false;
                continue;
            }
            List<String> needs = validateContracts(type, provides.needs(), "needs", scope, version);
            List<String> providesList = validateContracts(type, provides.provides(), "provides", scope, version);
            List<String> forbids = validateContracts(type, provides.forbids(), "forbids", scope, version);
            if (needs == null || providesList == null || forbids == null) {
                valid = false;
                continue;
            }
            int order = provides.order();
            if (mode == SlotMode.CHAIN) {
                if (order == ProviderDescriptor.UNSPECIFIED_ORDER) {
                    error(type, "BRIDGE-E012", "CHAIN provider must declare an explicit order");
                    valid = false;
                    continue;
                }
                String orderKey = slot + "\u0000" + target + "\u0000" + order;
                TypeElement previous = chainOrders.putIfAbsent(orderKey, type);
                if (previous != null) {
                    error(type, "BRIDGE-E044", "slot=" + slot + " target=" + target + " order=" + order
                            + " is already used by " + previous.getQualifiedName());
                    valid = false;
                    continue;
                }
            } else if (order != ProviderDescriptor.UNSPECIFIED_ORDER) {
                error(type, "BRIDGE-E013", "order is only valid for CHAIN providers");
                valid = false;
                continue;
            }
            String binaryName = processingEnv.getElementUtils().getBinaryName(type).toString();
            descriptors.add(new ProviderDescriptor(
                    slot, target, mode, binaryName, needs, providesList, forbids, order, scope, version));
        }

        if (!valid) {
            return false;
        }
        descriptors.sort(Comparator.comparing(ProviderDescriptor::slot)
                .thenComparing(ProviderDescriptor::target)
                .thenComparing(ProviderDescriptor::className));
        try {
            FileObject resource = processingEnv.getFiler().createResource(
                    StandardLocation.CLASS_OUTPUT, "", METADATA_PATH, elements.toArray(new Element[0]));
            try (Writer writer = resource.openWriter()) {
                for (ProviderDescriptor descriptor : descriptors) {
                    writer.write(descriptor.toJsonLine());
                    writer.write('\n');
                }
            }
            return true;
        } catch (IOException e) {
            error(null, "BRIDGE-E010", "failed to write " + METADATA_PATH + ": " + e);
            return false;
        }
    }

    private void error(Element element, String code, String message) {
        String formatted = "[" + code + "] " + message;
        if (element == null) {
            processingEnv.getMessager().printMessage(Diagnostic.Kind.ERROR, formatted);
        } else {
            processingEnv.getMessager().printMessage(Diagnostic.Kind.ERROR, formatted, element);
        }
    }

    private List<String> validateContracts(
            TypeElement type,
            String[] values,
            String field,
            String scope,
            int version
    ) {
        if (values == null) {
            return List.of();
        }
        LinkedHashSet<String> result = new LinkedHashSet<>();
        LinkedHashSet<String> canonicalSet = new LinkedHashSet<>();
        for (String value : values) {
            if (value == null || !CONTRACT_PATTERN.matcher(value).matches()) {
                error(type, "BRIDGE-E011", "invalid contract key in " + field + ": " + value);
                return null;
            }
            String canonical;
            try {
                canonical = ContractKeys.canonical(value, scope, version);
            } catch (RuntimeException e) {
                error(type, "BRIDGE-E011", "invalid contract key in " + field + ": " + value);
                return null;
            }
            if (!canonicalSet.add(canonical)) {
                error(type, "BRIDGE-E011", "duplicate contract key in " + field + ": " + value);
                return null;
            }
            result.add(value);
        }
        return List.copyOf(result);
    }
}
