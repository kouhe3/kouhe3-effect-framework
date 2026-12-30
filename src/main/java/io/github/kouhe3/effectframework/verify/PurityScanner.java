package io.github.kouhe3.effectframework.verify;

import org.objectweb.asm.AnnotationVisitor;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ConstantDynamic;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.Handle;
import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.RecordComponentVisitor;
import org.objectweb.asm.Type;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Conservative bytecode purity check for pure bridge providers. It rejects references to
 * Minecraft, Fabric, Mixin, reflection, I/O, networking, threads, unsafe, native loading, and
 * other escape hatches. A clean result means "no forbidden references found", not a proof of
 * behavioral purity.
 */
public final class PurityScanner {
    public record Violation(String location, String reference) {
    }

    private static final List<String> FORBIDDEN_PREFIXES = List.of(
            "net/minecraft/",
            "net/fabricmc/",
            "net/neoforged/",
            "net/minecraftforge/",
            "org/spongepowered/",
            "java/lang/reflect/",
            "java/io/",
            "java/nio/file/",
            "java/net/",
            "java/lang/Thread",
            "java/lang/ClassLoader",
            "sun/misc/",
            "jdk/internal/misc/"
    );

    private static final Set<String> FORBIDDEN_EXACT = Set.of(
            "java/lang/Runtime",
            "java/lang/Process",
            "java/lang/ProcessBuilder",
            "java/lang/ProcessHandle",
            "java/lang/invoke/MethodHandle",
            "java/lang/invoke/MethodHandles",
            "java/lang/invoke/MethodHandles$Lookup",
            "java/lang/invoke/MethodType",
            "java/lang/invoke/VarHandle",
            "java/lang/invoke/CallSite",
            "java/lang/invoke/SerializedLambda",
            "java/util/Random",
            "java/security/SecureRandom"
    );

    private static final Set<String> FORBIDDEN_METHODS = Set.of(
            "java/lang/Class#forName",
            "java/lang/Class#getClassLoader",
            "java/lang/Class#getResource",
            "java/lang/Class#getResourceAsStream",
            "java/lang/Class#getDeclaredMethod",
            "java/lang/Class#getDeclaredMethods",
            "java/lang/Class#getDeclaredField",
            "java/lang/Class#getDeclaredFields",
            "java/lang/Class#getDeclaredConstructor",
            "java/lang/Class#getDeclaredConstructors",
            "java/lang/Math#random",
            "java/lang/StrictMath#random",
            "java/lang/System#exit",
            "java/lang/System#getenv",
            "java/lang/System#load",
            "java/lang/System#loadLibrary",
            "java/lang/System#setProperty",
            "java/lang/System#currentTimeMillis",
            "java/lang/System#nanoTime"
    );

    private PurityScanner() {
    }

    public static List<Violation> scan(byte[] classBytes) {
        Objects.requireNonNull(classBytes, "classBytes");
        Set<Violation> violations = new LinkedHashSet<>();
        new ClassReader(classBytes).accept(new Checker(violations), ClassReader.SKIP_FRAMES);
        return new ArrayList<>(violations);
    }

    private static final class Checker extends ClassVisitor {
        private final Set<Violation> out;

        private Checker(Set<Violation> out) {
            super(Opcodes.ASM9);
            this.out = out;
        }

        @Override
        public void visit(int version, int access, String name, String signature, String superName, String[] interfaces) {
            String loc = "class " + name;
            checkInternalName(name, loc);
            checkInternalName(superName, loc);
            if (interfaces != null) {
                for (String iface : interfaces) {
                    checkInternalName(iface, loc);
                }
            }
        }

        @Override
        public AnnotationVisitor visitAnnotation(String descriptor, boolean visible) {
            checkDescriptor(descriptor, "class annotation");
            return annotationVisitor("class annotation " + descriptor);
        }

        @Override
        public FieldVisitor visitField(int access, String name, String descriptor, String signature, Object value) {
            String loc = "field " + name + " " + descriptor;
            checkDescriptor(descriptor, loc);
            checkValue(value, loc);
            return new FieldVisitor(Opcodes.ASM9) {
                @Override
                public AnnotationVisitor visitAnnotation(String desc, boolean visible) {
                    checkDescriptor(desc, loc + " annotation");
                    return annotationVisitor(loc + " annotation " + desc);
                }
            };
        }

        @Override
        public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
            String loc = "method " + name + descriptor;
            checkDescriptor(descriptor, loc);
            if (exceptions != null) {
                for (String ex : exceptions) {
                    checkInternalName(ex, loc + " throws");
                }
            }
            return new MethodVisitor(Opcodes.ASM9) {
                @Override
                public AnnotationVisitor visitAnnotation(String desc, boolean visible) {
                    checkDescriptor(desc, loc + " annotation");
                    return annotationVisitor(loc + " annotation " + desc);
                }

                @Override
                public AnnotationVisitor visitParameterAnnotation(int parameter, String desc, boolean visible) {
                    checkDescriptor(desc, loc + " parameter annotation");
                    return annotationVisitor(loc + " parameter annotation " + desc);
                }

                @Override
                public void visitTypeInsn(int opcode, String type) {
                    checkTypeReference(type, loc);
                }

                @Override
                public void visitFieldInsn(int opcode, String owner, String name, String descriptor) {
                    checkInternalName(owner, loc);
                    checkDescriptor(descriptor, loc);
                }

                @Override
                public void visitMethodInsn(int opcode, String owner, String name, String descriptor, boolean isInterface) {
                    checkInternalName(owner, loc);
                    checkDescriptor(descriptor, loc);
                    if (FORBIDDEN_METHODS.contains(owner + "#" + name)) {
                        out.add(new Violation(loc, owner + "#" + name));
                    }
                }

                @Override
                public void visitInvokeDynamicInsn(String name, String descriptor, Handle bootstrapMethodHandle, Object... bootstrapMethodArguments) {
                    checkDescriptor(descriptor, loc);
                    if (bootstrapMethodArguments != null) {
                        for (Object arg : bootstrapMethodArguments) {
                            checkValue(arg, loc);
                        }
                    }
                }

                @Override
                public void visitLdcInsn(Object value) {
                    checkValue(value, loc);
                }

                @Override
                public void visitMultiANewArrayInsn(String descriptor, int numDimensions) {
                    checkDescriptor(descriptor, loc);
                }

                @Override
                public void visitTryCatchBlock(Label start, Label end, Label handler, String type) {
                    if (type != null) {
                        checkInternalName(type, loc);
                    }
                }
            };
        }

        @Override
        public void visitOuterClass(String owner, String name, String descriptor) {
            checkInternalName(owner, "enclosing class");
            if (descriptor != null) {
                checkDescriptor(descriptor, "enclosing method");
            }
        }

        @Override
        public void visitNestHost(String nestHost) {
            checkInternalName(nestHost, "nest host");
        }

        @Override
        public void visitNestMember(String nestMember) {
            checkInternalName(nestMember, "nest member");
        }

        @Override
        public void visitPermittedSubclass(String permittedSubclass) {
            checkInternalName(permittedSubclass, "permitted subclass");
        }

        @Override
        public RecordComponentVisitor visitRecordComponent(String name, String descriptor, String signature) {
            String loc = "record component " + name;
            checkDescriptor(descriptor, loc);
            return new RecordComponentVisitor(Opcodes.ASM9) {
                @Override
                public AnnotationVisitor visitAnnotation(String desc, boolean visible) {
                    checkDescriptor(desc, loc + " annotation");
                    return annotationVisitor(loc + " annotation " + desc);
                }
            };
        }

        private AnnotationVisitor annotationVisitor(String loc) {
            return new AnnotationVisitor(Opcodes.ASM9) {
                @Override
                public void visit(String name, Object value) {
                    checkValue(value, loc);
                }

                @Override
                public void visitEnum(String name, String descriptor, String value) {
                    checkDescriptor(descriptor, loc);
                }

                @Override
                public AnnotationVisitor visitAnnotation(String name, String descriptor) {
                    checkDescriptor(descriptor, loc);
                    return annotationVisitor(loc + " " + name);
                }

                @Override
                public AnnotationVisitor visitArray(String name) {
                    return annotationVisitor(loc + " " + name);
                }
            };
        }

        private void checkValue(Object value, String loc) {
            if (value instanceof Type type) {
                checkType(type, loc);
            } else if (value instanceof Handle handle) {
                checkInternalName(handle.getOwner(), loc);
                checkDescriptor(handle.getDesc(), loc);
                if (FORBIDDEN_METHODS.contains(handle.getOwner() + "#" + handle.getName())) {
                    out.add(new Violation(loc, handle.getOwner() + "#" + handle.getName()));
                }
            } else if (value instanceof ConstantDynamic dynamic) {
                checkDescriptor(dynamic.getDescriptor(), loc);
                for (int i = 0; i < dynamic.getBootstrapMethodArgumentCount(); i++) {
                    checkValue(dynamic.getBootstrapMethodArgument(i), loc);
                }
            }
        }

        private void checkTypeReference(String type, String loc) {
            if (type == null) {
                return;
            }
            if (type.startsWith("L") || type.startsWith("[")) {
                try {
                    checkType(Type.getType(type), loc);
                } catch (IllegalArgumentException e) {
                    out.add(new Violation(loc, type));
                }
            } else {
                checkInternalName(type, loc);
            }
        }

        private void checkDescriptor(String descriptor, String loc) {
            if (descriptor == null) {
                return;
            }
            if (descriptor.indexOf('(') >= 0) {
                Type methodType = Type.getMethodType(descriptor);
                checkType(methodType.getReturnType(), loc);
                for (Type argument : methodType.getArgumentTypes()) {
                    checkType(argument, loc);
                }
            } else {
                checkType(Type.getType(descriptor), loc);
            }
        }

        private void checkType(Type type, String loc) {
            switch (type.getSort()) {
                case Type.OBJECT -> checkInternalName(type.getInternalName(), loc);
                case Type.ARRAY -> checkType(type.getElementType(), loc);
                case Type.METHOD -> {
                    checkType(type.getReturnType(), loc);
                    for (Type argument : type.getArgumentTypes()) {
                        checkType(argument, loc);
                    }
                }
                default -> {
                }
            }
        }

        private void checkInternalName(String name, String loc) {
            if (name == null || name.isEmpty()) {
                return;
            }
            if (name.startsWith("[")) {
                checkTypeReference(name, loc);
                return;
            }
            if (FORBIDDEN_EXACT.contains(name)) {
                out.add(new Violation(loc, name));
                return;
            }
            for (String prefix : FORBIDDEN_PREFIXES) {
                if (name.startsWith(prefix)) {
                    out.add(new Violation(loc, name));
                    return;
                }
            }
        }
    }
}
