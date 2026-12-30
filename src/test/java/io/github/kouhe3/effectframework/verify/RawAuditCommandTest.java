package io.github.kouhe3.effectframework.verify;

import io.github.kouhe3.effectframework.meta.MiniJson;
import io.github.kouhe3.effectframework.tools.RawAuditCommand;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.jar.JarOutputStream;
import java.util.zip.ZipEntry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.objectweb.asm.AnnotationVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RawAuditCommandTest {
    @Test
    void scansFabricJarMetadataMixinsAndContentIntoJson(@TempDir Path tempDir) throws IOException {
        Path jar = tempDir.resolve("demo.jar");
        try (JarOutputStream out = new JarOutputStream(Files.newOutputStream(jar))) {
            writeEntry(out, "fabric.mod.json",
                    "{\"id\":\"demo\",\"mixins\":[\"demo.mixins.json\"]}");
            writeEntry(out, "demo.mixins.json",
                    "{\"package\":\"demo.mixin\",\"mixins\":[\"DemoMixin\"]}");
            writeEntry(out, "demo/mixin/DemoMixin.class", mixinBytes());
            writeEntry(out, "data/demo/tags/item/example.json",
                    "{\"replace\":true,\"values\":[\"minecraft:stone\"]}");
        }

        Map<String, Object> report = RawAuditCommand.audit(List.of(jar));
        Map<?, ?> parsed = (Map<?, ?>) MiniJson.parse(MiniJson.write(report));
        Map<?, ?> summary = (Map<?, ?>) parsed.get("summary");
        assertEquals(1, number(summary.get("jars")));
        assertEquals(1, number(summary.get("mixinInputs")));
        assertEquals(1, number(summary.get("contentFiles")));

        List<?> jars = (List<?>) parsed.get("jars");
        Map<?, ?> jarSummary = (Map<?, ?>) jars.getFirst();
        assertEquals("demo", jarSummary.get("modId"));
        assertEquals(64, ((String) jarSummary.get("sha256")).length());
        Map<?, ?> mixins = (Map<?, ?>) jarSummary.get("mixins");
        assertEquals(1, number(mixins.get("configs")));
        assertEquals(1, number(mixins.get("classes")));
        assertTrue(((List<?>) mixins.get("missingClasses")).isEmpty());
        assertTrue(((List<?>) mixins.get("configErrors")).isEmpty());
    }

    private static int number(Object value) {
        return ((Number) value).intValue();
    }

    private static byte[] mixinBytes() {
        ClassWriter cw = new ClassWriter(0);
        cw.visit(Opcodes.V25, Opcodes.ACC_PUBLIC, "demo/mixin/DemoMixin", null, "java/lang/Object", null);
        AnnotationVisitor mixin = cw.visitAnnotation("Lorg/spongepowered/asm/mixin/Mixin;", true);
        AnnotationVisitor values = mixin.visitArray("value");
        values.visit(null, Type.getObjectType("net/minecraft/world/level/block/OtherBlock"));
        values.visitEnd();
        mixin.visitEnd();
        MethodVisitor method = cw.visitMethod(Opcodes.ACC_PUBLIC, "tick", "()V", null, null);
        method.visitAnnotation("Lorg/spongepowered/asm/mixin/Overwrite;", true).visitEnd();
        method.visitInsn(Opcodes.RETURN);
        method.visitMaxs(0, 1);
        method.visitEnd();
        cw.visitEnd();
        return cw.toByteArray();
    }

    private static void writeEntry(JarOutputStream out, String name, String text) throws IOException {
        out.putNextEntry(new ZipEntry(name));
        out.write(text.getBytes(StandardCharsets.UTF_8));
        out.closeEntry();
    }

    private static void writeEntry(JarOutputStream out, String name, byte[] bytes) throws IOException {
        out.putNextEntry(new ZipEntry(name));
        out.write(bytes);
        out.closeEntry();
    }
}
