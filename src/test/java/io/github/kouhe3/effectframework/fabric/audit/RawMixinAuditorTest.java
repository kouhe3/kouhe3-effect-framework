package io.github.kouhe3.effectframework.fabric.audit;

import io.github.kouhe3.effectframework.verify.Diagnostic;
import io.github.kouhe3.effectframework.verify.Severity;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.AnnotationVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RawMixinAuditorTest {
    private static final String TARGET = "net/minecraft/world/level/block/SpreadingSnowyBlock";
    private static final String TARGET_DESCRIPTOR =
            "(Lnet/minecraft/world/level/block/state/BlockState;"
                    + "Lnet/minecraft/server/level/ServerLevel;"
                    + "Lnet/minecraft/core/BlockPos;"
                    + "Lnet/minecraft/util/RandomSource;)V";

    @Test
    void reportsInjectTargetingManagedMethod() {
        byte[] bytes = mixinClass("test/raw/MixinA", TARGET, null, "randomTick", false);
        List<Diagnostic> diagnostics = RawMixinAuditor.audit(List.of(
                new RawMixinAuditor.MixinClassInput("rawmod", "test.raw.MixinA", bytes)
        ));
        assertEquals(1, diagnostics.size());
        Diagnostic diagnostic = diagnostics.getFirst();
        assertEquals(Severity.MAYBE_UNSAFE, diagnostic.severity());
        assertEquals("BRIDGE-W020", diagnostic.code());
        assertTrue(diagnostic.message().contains("rawmod"));
        assertTrue(diagnostic.message().contains("Inject"));
        assertTrue(diagnostic.message().contains("SpreadingSnowyBlock#randomTick"));
    }

    @Test
    void reportsOverwriteUsingTargetsString() {
        byte[] bytes = mixinClass("test/raw/MixinB", null, "net.minecraft.world.level.block.SpreadingSnowyBlock", "randomTick", true);
        List<Diagnostic> diagnostics = RawMixinAuditor.audit(List.of(
                new RawMixinAuditor.MixinClassInput("rawmod", "test.raw.MixinB", bytes)
        ));
        assertEquals(1, diagnostics.size());
        assertEquals("BRIDGE-W020", diagnostics.getFirst().code());
        assertTrue(diagnostics.getFirst().message().contains("Overwrite"));
    }

    @Test
    void ignoresUnrelatedTargetOrMethod() {
        byte[] otherTarget = mixinClass("test/raw/MixinC", "net/minecraft/world/level/block/OtherBlock", null, "randomTick", false);
        byte[] otherMethod = mixinClass("test/raw/MixinD", TARGET, null, "tick", false);
        byte[] wrongDescriptor = mixinClass("test/raw/MixinE", TARGET, null, "randomTick()V", false);
        List<Diagnostic> diagnostics = RawMixinAuditor.audit(List.of(
                new RawMixinAuditor.MixinClassInput("rawmod", "test.raw.MixinC", otherTarget),
                new RawMixinAuditor.MixinClassInput("rawmod", "test.raw.MixinD", otherMethod),
                new RawMixinAuditor.MixinClassInput("rawmod", "test.raw.MixinE", wrongDescriptor)
        ));
        assertTrue(diagnostics.isEmpty(), () -> diagnostics.toString());
    }

    @Test
    void parsesEnvironmentSpecificMixinEntries() {
        String config = """
                {
                  "package": "test.mixin",
                  "mixins": ["CommonMixin"],
                  "server": ["ServerMixin"],
                  "client": ["ClientMixin"]
                }
                """;
        assertEquals(
                List.of("test.mixin.CommonMixin", "test.mixin.ServerMixin"),
                RawMixinAuditor.parseMixinConfigClassNames(config, false)
        );
        assertEquals(
                List.of("test.mixin.CommonMixin", "test.mixin.ServerMixin", "test.mixin.ClientMixin"),
                RawMixinAuditor.parseMixinConfigClassNames(config, true)
        );
        assertThrows(IllegalArgumentException.class, () -> RawMixinAuditor.parseMixinConfigClassNames("[]", false));
        assertThrows(IllegalArgumentException.class, () -> RawMixinAuditor.parseMixinConfigClassNames(
                "{\"mixins\":[123]}", false));
    }

    @Test
    void ignoresNullInputs() {
        List<Diagnostic> diagnostics = RawMixinAuditor.audit(List.of(
                new RawMixinAuditor.MixinClassInput("rawmod", "test.raw.Empty", null)
        ));
        assertTrue(diagnostics.isEmpty());
    }

    @Test
    void reportsHighSignalOverwriteOverlap() {
        byte[] overwrite = mixinClass("test/raw/OverwriteMixin", TARGET, null, "randomTick", true);
        byte[] inject = mixinClass("test/raw/InjectMixin", TARGET, null, "randomTick", false);
        List<Diagnostic> diagnostics = RawMixinAuditor.audit(List.of(
                new RawMixinAuditor.MixinClassInput("modA", "test.raw.OverwriteMixin", overwrite),
                new RawMixinAuditor.MixinClassInput("modB", "test.raw.InjectMixin", inject)
        ));
        assertTrue(diagnostics.stream().anyMatch(d -> d.code().equals("BRIDGE-W021")), () -> diagnostics.toString());
        assertTrue(diagnostics.stream().anyMatch(d -> d.message().contains("Overwrite")
                && d.message().contains("Inject")), () -> diagnostics.toString());
    }

    @Test
    void doesNotReportInjectInjectOverlapAsHighSignal() {
        byte[] injectA = mixinClass("test/raw/InjectA", TARGET, null, "randomTick", false);
        byte[] injectB = mixinClass("test/raw/InjectB", TARGET, null, "randomTick", false);
        List<Diagnostic> diagnostics = RawMixinAuditor.audit(List.of(
                new RawMixinAuditor.MixinClassInput("modA", "test.raw.InjectA", injectA),
                new RawMixinAuditor.MixinClassInput("modB", "test.raw.InjectB", injectB)
        ));
        assertTrue(diagnostics.stream().noneMatch(d -> d.code().equals("BRIDGE-W021")), () -> diagnostics.toString());
    }

    @Test
    void doesNotReportIntraModOverlapsAsCrossModConflicts() {
        byte[] overwrite = mixinClass("test/raw/SameModOverwrite", TARGET, null, "randomTick", true);
        byte[] inject = mixinClass("test/raw/SameModInject", TARGET, null, "randomTick", false);
        List<Diagnostic> diagnostics = RawMixinAuditor.audit(List.of(
                new RawMixinAuditor.MixinClassInput("sameMod", "test.raw.SameModOverwrite", overwrite),
                new RawMixinAuditor.MixinClassInput("sameMod", "test.raw.SameModInject", inject)
        ));
        assertTrue(diagnostics.stream().noneMatch(d -> d.code().equals("BRIDGE-W021")),
                () -> diagnostics.toString());
    }

    @Test
    void distinguishesOverloadDescriptorsInOverlapDetection() {
        byte[] overwrite = mixinClass("test/raw/OverwriteDescribed", TARGET, null, "randomTick", true);
        byte[] differentOverload = mixinClass("test/raw/InjectOtherOverload", TARGET, null, "randomTick()V", false);
        List<Diagnostic> diagnostics = RawMixinAuditor.audit(List.of(
                new RawMixinAuditor.MixinClassInput("modA", "test.raw.OverwriteDescribed", overwrite),
                new RawMixinAuditor.MixinClassInput("modB", "test.raw.InjectOtherOverload", differentOverload)
        ));
        assertTrue(diagnostics.stream().noneMatch(d -> d.code().equals("BRIDGE-W021")), () -> diagnostics.toString());
    }

    @Test
    void reportsMixinExtrasWrapOperationTargetingManagedMethod() {
        byte[] bytes = mixinExtrasClass("test/raw/WrapMixin", TARGET, "randomTick");
        List<Diagnostic> diagnostics = RawMixinAuditor.audit(List.of(
                new RawMixinAuditor.MixinClassInput("rawmod", "test.raw.WrapMixin", bytes)
        ));
        assertTrue(diagnostics.stream().anyMatch(d -> d.code().equals("BRIDGE-W020")
                && d.message().contains("WrapOperation")), () -> diagnostics.toString());
    }

    @Test
    void modifyVariableOverlapIsScopedByOrdinal() {
        byte[] ordinalZeroA = annotatedMixinClass("test/raw/VarA", TARGET, 1000,
                "Lorg/spongepowered/asm/mixin/injection/ModifyVariable;", "randomTick", 0, null, null);
        byte[] ordinalZeroB = annotatedMixinClass("test/raw/VarB", TARGET, 1000,
                "Lorg/spongepowered/asm/mixin/injection/ModifyVariable;", "randomTick", 0, null, null);
        byte[] ordinalOne = annotatedMixinClass("test/raw/VarC", TARGET, 1000,
                "Lorg/spongepowered/asm/mixin/injection/ModifyVariable;", "randomTick", 1, null, null);
        List<Diagnostic> same = RawMixinAuditor.audit(List.of(
                new RawMixinAuditor.MixinClassInput("modA", "test.raw.VarA", ordinalZeroA),
                new RawMixinAuditor.MixinClassInput("modB", "test.raw.VarB", ordinalZeroB)
        ));
        assertTrue(same.stream().anyMatch(d -> d.code().equals("BRIDGE-W021")
                && d.message().contains("ordinal=0")), same::toString);
        List<Diagnostic> different = RawMixinAuditor.audit(List.of(
                new RawMixinAuditor.MixinClassInput("modA", "test.raw.VarA", ordinalZeroA),
                new RawMixinAuditor.MixinClassInput("modB", "test.raw.VarC", ordinalOne)
        ));
        assertTrue(different.stream().noneMatch(d -> d.code().equals("BRIDGE-W021")), different::toString);
    }

    @Test
    void reportsModifyConstantWrapOperationAndRedirectCallSiteOverlaps() {
        byte[] constantA = annotatedMixinClass("test/raw/ConstA", TARGET, 1000,
                "Lorg/spongepowered/asm/mixin/injection/ModifyConstant;", "randomTick", 0, null, null);
        byte[] constantB = annotatedMixinClass("test/raw/ConstB", TARGET, 1000,
                "Lorg/spongepowered/asm/mixin/injection/ModifyConstant;", "randomTick", 0, null, null);
        List<Diagnostic> constants = RawMixinAuditor.audit(List.of(
                new RawMixinAuditor.MixinClassInput("modA", "test.raw.ConstA", constantA),
                new RawMixinAuditor.MixinClassInput("modB", "test.raw.ConstB", constantB)
        ));
        assertTrue(constants.stream().anyMatch(d -> d.code().equals("BRIDGE-W021")
                && d.message().contains("ModifyConstant")), constants::toString);

        byte[] wrapA = annotatedMixinClass("test/raw/MixWrapA", TARGET, 1000,
                "Lcom/llamalad7/mixinextras/injector/WrapOperation;", "randomTick", -1, null, null);
        byte[] wrapB = annotatedMixinClass("test/raw/MixWrapB", TARGET, 1200,
                "Lcom/llamalad7/mixinextras/injector/WrapOperation;", "randomTick", -1, null, null);
        List<Diagnostic> wraps = RawMixinAuditor.audit(List.of(
                new RawMixinAuditor.MixinClassInput("modA", "test.raw.MixWrapA", wrapA),
                new RawMixinAuditor.MixinClassInput("modB", "test.raw.MixWrapB", wrapB)
        ));
        assertTrue(wraps.stream().anyMatch(d -> d.code().equals("BRIDGE-W021")
                && d.message().contains("WrapOperation")), wraps::toString);

        byte[] redirectA = annotatedMixinClass("test/raw/RedirectA", TARGET, 1000,
                "Lorg/spongepowered/asm/mixin/injection/Redirect;", "randomTick", -1,
                "INVOKE", "Lnet/minecraft/world/level/Level;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;");
        byte[] redirectB = annotatedMixinClass("test/raw/RedirectB", TARGET, 1000,
                "Lorg/spongepowered/asm/mixin/injection/Redirect;", "randomTick", -1,
                "INVOKE", "Lnet/minecraft/world/level/Level;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;");
        byte[] redirectOther = annotatedMixinClass("test/raw/RedirectC", TARGET, 1000,
                "Lorg/spongepowered/asm/mixin/injection/Redirect;", "randomTick", -1,
                "INVOKE", "Lnet/minecraft/world/level/Level;getFluidState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/material/FluidState;");
        List<Diagnostic> sameRedirect = RawMixinAuditor.audit(List.of(
                new RawMixinAuditor.MixinClassInput("modA", "test.raw.RedirectA", redirectA),
                new RawMixinAuditor.MixinClassInput("modB", "test.raw.RedirectB", redirectB)
        ));
        assertTrue(sameRedirect.stream().anyMatch(d -> d.code().equals("BRIDGE-W021")
                && d.message().contains("Redirect")), sameRedirect::toString);
        List<Diagnostic> differentRedirect = RawMixinAuditor.audit(List.of(
                new RawMixinAuditor.MixinClassInput("modA", "test.raw.RedirectA", redirectA),
                new RawMixinAuditor.MixinClassInput("modB", "test.raw.RedirectC", redirectOther)
        ));
        assertTrue(differentRedirect.stream().noneMatch(d -> d.code().equals("BRIDGE-W021")),
                differentRedirect::toString);
    }

    @Test
    void injectReturnOrderOverlapReportsPriorityAdvice() {
        byte[] returnA = annotatedMixinClass("test/raw/ReturnA", TARGET, 1000,
                "Lorg/spongepowered/asm/mixin/injection/Inject;", "randomTick", -1, "RETURN", null);
        byte[] returnB = annotatedMixinClass("test/raw/ReturnB", TARGET, 1500,
                "Lorg/spongepowered/asm/mixin/injection/Inject;", "randomTick", -1, "RETURN", null);
        List<Diagnostic> diagnostics = RawMixinAuditor.audit(List.of(
                new RawMixinAuditor.MixinClassInput("modA", "test.raw.ReturnA", returnA),
                new RawMixinAuditor.MixinClassInput("modB", "test.raw.ReturnB", returnB)
        ));
        assertTrue(diagnostics.stream().anyMatch(d -> d.code().equals("BRIDGE-W022")
                && d.message().contains("higher priority")), diagnostics::toString);

        List<String> config = RawMixinAuditor.parseMixinConfigClassNames("""
                {"package":"test.mixin","mixins":["A","A"],"server":["A","B"]}
                """, false);
        assertEquals(List.of("test.mixin.A", "test.mixin.B"), config);
    }

    private static byte[] mixinClass(
            String internalName,
            String targetTypeInternalName,
            String targetString,
            String methodSelector,
            boolean overwrite
    ) {
        ClassWriter cw = new ClassWriter(0);
        cw.visit(Opcodes.V25, Opcodes.ACC_PUBLIC, internalName, null, "java/lang/Object", null);
        AnnotationVisitor mixin = cw.visitAnnotation("Lorg/spongepowered/asm/mixin/Mixin;", true);
        if (targetTypeInternalName != null) {
            AnnotationVisitor values = mixin.visitArray("value");
            values.visit(null, Type.getObjectType(targetTypeInternalName));
            values.visitEnd();
        } else {
            AnnotationVisitor targets = mixin.visitArray("targets");
            targets.visit(null, targetString);
            targets.visitEnd();
        }
        mixin.visitEnd();

        String methodName = overwrite ? "randomTick" : "injector";
        String methodDescriptor = overwrite ? TARGET_DESCRIPTOR : "()V";
        MethodVisitor method = cw.visitMethod(Opcodes.ACC_PRIVATE, methodName, methodDescriptor, null, null);
        if (overwrite) {
            method.visitAnnotation("Lorg/spongepowered/asm/mixin/Overwrite;", true).visitEnd();
        } else {
            AnnotationVisitor inject = method.visitAnnotation("Lorg/spongepowered/asm/mixin/injection/Inject;", true);
            AnnotationVisitor methods = inject.visitArray("method");
            methods.visit(null, methodSelector);
            methods.visitEnd();
            inject.visitEnd();
        }
        method.visitInsn(Opcodes.RETURN);
        method.visitMaxs(0, 1);
        method.visitEnd();
        cw.visitEnd();
        return cw.toByteArray();
    }

    private static byte[] mixinExtrasClass(String internalName, String targetInternalName, String selector) {
        ClassWriter cw = new ClassWriter(0);
        cw.visit(Opcodes.V25, Opcodes.ACC_PUBLIC, internalName, null, "java/lang/Object", null);
        AnnotationVisitor mixin = cw.visitAnnotation("Lorg/spongepowered/asm/mixin/Mixin;", true);
        AnnotationVisitor values = mixin.visitArray("value");
        values.visit(null, Type.getObjectType(targetInternalName));
        values.visitEnd();
        mixin.visitEnd();
        MethodVisitor method = cw.visitMethod(Opcodes.ACC_PRIVATE, "wrap", "()V", null, null);
        AnnotationVisitor annotation = method.visitAnnotation(
                "Lcom/llamalad7/mixinextras/injector/WrapOperation;", true);
        AnnotationVisitor methods = annotation.visitArray("method");
        methods.visit(null, selector);
        methods.visitEnd();
        annotation.visitEnd();
        method.visitInsn(Opcodes.RETURN);
        method.visitMaxs(0, 1);
        method.visitEnd();
        cw.visitEnd();
        return cw.toByteArray();
    }

    private static byte[] annotatedMixinClass(
            String internalName,
            String targetInternalName,
            int priority,
            String annotationDescriptor,
            String selector,
            int ordinal,
            String atValue,
            String atTarget
    ) {
        ClassWriter cw = new ClassWriter(0);
        cw.visit(Opcodes.V25, Opcodes.ACC_PUBLIC, internalName, null, "java/lang/Object", null);
        AnnotationVisitor mixin = cw.visitAnnotation("Lorg/spongepowered/asm/mixin/Mixin;", true);
        AnnotationVisitor values = mixin.visitArray("value");
        values.visit(null, Type.getObjectType(targetInternalName));
        values.visitEnd();
        mixin.visit("priority", priority);
        mixin.visitEnd();
        MethodVisitor method = cw.visitMethod(Opcodes.ACC_PRIVATE, "injector", "()V", null, null);
        AnnotationVisitor annotation = method.visitAnnotation(annotationDescriptor, true);
        AnnotationVisitor methods = annotation.visitArray("method");
        methods.visit(null, selector);
        methods.visitEnd();
        if (ordinal >= 0) {
            annotation.visit("ordinal", ordinal);
        }
        if (atValue != null || atTarget != null) {
            AnnotationVisitor atArray = annotation.visitArray("at");
            AnnotationVisitor at = atArray.visitAnnotation(null, "Lorg/spongepowered/asm/mixin/injection/At;");
            if (atValue != null) {
                at.visit("value", atValue);
            }
            if (atTarget != null) {
                at.visit("target", atTarget);
            }
            at.visitEnd();
            atArray.visitEnd();
        }
        annotation.visitEnd();
        method.visitInsn(Opcodes.RETURN);
        method.visitMaxs(0, 1);
        method.visitEnd();
        cw.visitEnd();
        return cw.toByteArray();
    }
}
