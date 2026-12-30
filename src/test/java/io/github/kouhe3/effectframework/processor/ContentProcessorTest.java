package io.github.kouhe3.effectframework.processor;

import io.github.kouhe3.effectframework.api.ContentType;
import io.github.kouhe3.effectframework.meta.ContentDescriptor;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ContentProcessorTest {
    @TempDir
    Path tempDir;

    private CompileResult compile(Map<String, String> sources) throws IOException {
        Path sourceDir = tempDir.resolve("src");
        Path outDir = tempDir.resolve("out");
        Files.createDirectories(sourceDir);
        Files.createDirectories(outDir);
        List<Path> files = new ArrayList<>();
        for (Map.Entry<String, String> source : sources.entrySet()) {
            Path file = sourceDir.resolve(source.getKey());
            Files.createDirectories(file.getParent());
            Files.writeString(file, source.getValue(), StandardCharsets.UTF_8);
            files.add(file);
        }
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
        try (StandardJavaFileManager fileManager =
                     compiler.getStandardFileManager(diagnostics, null, StandardCharsets.UTF_8)) {
            Iterable<? extends JavaFileObject> units = fileManager.getJavaFileObjectsFromPaths(files);
            List<String> options = List.of(
                    "-classpath", System.getProperty("java.class.path"),
                    "-d", outDir.toString()
            );
            JavaCompiler.CompilationTask task = compiler.getTask(
                    null, fileManager, diagnostics, options, null, units);
            task.setProcessors(List.of(new ContentProcessor()));
            boolean success = Boolean.TRUE.equals(task.call());
            return new CompileResult(success, diagnostics.getDiagnostics(), outDir);
        }
    }

    @Test
    void generatesContentMetadata() throws IOException {
        CompileResult result = compile(Map.of(
                "testmod/TestBlock.java", """
                        package testmod;
                        import io.github.kouhe3.effectframework.api.*;
                        @Declares(type = ContentType.BLOCK, id = "example:test_block")
                        public final class TestBlock {}
                        """,
                "testmod/TestItem.java", """
                        package testmod;
                        import io.github.kouhe3.effectframework.api.*;
                        @Declares(type = ContentType.ITEM, id = "example:test_item")
                        public final class TestItem {}
                        """
        ));
        assertTrue(result.success(), () -> result.diagnostics().toString());
        Path metadata = result.outDir().resolve("META-INF/bridge/content.jsonl");
        assertTrue(Files.exists(metadata));
        List<String> lines = Files.readAllLines(metadata, StandardCharsets.UTF_8).stream()
                .filter(line -> !line.isBlank()).toList();
        assertEquals(2, lines.size());
        assertEquals(
                new ContentDescriptor(ContentType.BLOCK, "example:test_block", "testmod.TestBlock"),
                ContentDescriptor.parseJsonLine(lines.getFirst())
        );
    }

    @Test
    void rejectsInvalidAndDuplicateDeclarations() throws IOException {
        CompileResult invalid = compile(Map.of(
                "testmod/Bad.java", """
                        package testmod;
                        import io.github.kouhe3.effectframework.api.*;
                        @Declares(type = ContentType.BLOCK, id = "Bad Id")
                        public final class Bad {}
                        """
        ));
        assertFalse(invalid.success());
        assertTrue(invalid.messages().contains("BRIDGE-E080"), invalid::messages);

        CompileResult duplicate = compile(Map.of(
                "testmod/A.java", """
                        package testmod;
                        import io.github.kouhe3.effectframework.api.*;
                        @Declares(type = ContentType.ITEM, id = "example:same")
                        public final class A {}
                        """,
                "testmod/B.java", """
                        package testmod;
                        import io.github.kouhe3.effectframework.api.*;
                        @Declares(type = ContentType.ITEM, id = "example:same")
                        public final class B {}
                        """
        ));
        assertFalse(duplicate.success());
        assertTrue(duplicate.messages().contains("BRIDGE-E081"), duplicate::messages);
    }

    @Test
    void generatesDeclaredMetadataResourcesAndTranslationFiles() throws IOException {
        CompileResult result = compile(Map.of(
                "testmod/TestBlock.java", """
                        package testmod;
                        import io.github.kouhe3.effectframework.api.*;
                        @Declares(
                            type = ContentType.BLOCK,
                            id = "example:test_block",
                            lightLevel = 7,
                            destroyTime = 2.0f,
                            explosionResistance = 3.0f,
                            requiresCorrectToolForDrops = true,
                            registerBlockItem = true,
                            blockTags = "example:test_blocks",
                            itemTags = "example:test_items",
                            recipe = "example:test_block_recipe",
                            recipeIngredients = {"minecraft:dirt", "minecraft:stone"},
                            autoLootTable = true
                        )
                        public final class TestBlock {}
                        """,
                "testmod/TestItem.java", """
                        package testmod;
                        import io.github.kouhe3.effectframework.api.*;
                        @Declares(
                            type = ContentType.ITEM,
                            id = "example:test_item",
                            itemTags = "example:test_items",
                            recipe = "example:test_item_recipe",
                            recipeIngredients = {"#minecraft:planks", "minecraft:stick"},
                            maxStackSize = 16,
                            fireResistant = true
                        )
                        public final class TestItem {}
                        """
        ));
        assertTrue(result.success(), () -> result.diagnostics().toString());
        Path out = result.outDir();
        for (String path : List.of(
                "assets/example/blockstates/test_block.json",
                "assets/example/models/block/test_block.json",
                "assets/example/items/test_block.json",
                "assets/example/textures/block/test_block.png",
                "assets/example/items/test_item.json",
                "assets/example/models/item/test_item.json",
                "assets/example/textures/item/test_item.png",
                "assets/example/lang/en_us.json",
                "data/example/tags/block/test_blocks.json",
                "data/example/tags/item/test_items.json",
                "data/example/recipe/test_block_recipe.json",
                "data/example/recipe/test_item_recipe.json",
                "data/example/loot_table/blocks/test_block.json"
        )) {
            assertTrue(Files.exists(out.resolve(path)), "missing generated resource " + path);
        }
        String blockstate = Files.readString(out.resolve("assets/example/blockstates/test_block.json"));
        assertTrue(blockstate.contains("example:block/test_block"), blockstate);
        String tag = Files.readString(out.resolve("data/example/tags/item/test_items.json"));
        assertTrue(tag.contains("example:test_block") && tag.contains("example:test_item"), tag);
        String loot = Files.readString(out.resolve("data/example/loot_table/blocks/test_block.json"));
        assertTrue(loot.contains("example:test_block") && loot.contains("survives_explosion"), loot);
        byte[] png = Files.readAllBytes(out.resolve("assets/example/textures/block/test_block.png"));
        assertEquals((byte) 0x89, png[0]);
        assertEquals('P', png[1]);
        String lang = Files.readString(out.resolve("assets/example/lang/en_us.json"));
        assertTrue(lang.contains("block.example.test_block") && lang.contains("item.example.test_item"), lang);

        List<String> lines = Files.readAllLines(out.resolve("META-INF/bridge/content.jsonl")).stream()
                .filter(line -> !line.isBlank()).toList();
        ContentDescriptor block = ContentDescriptor.parseJsonLine(lines.getFirst());
        assertEquals(7, block.lightLevel());
        assertEquals(2.0f, block.destroyTime());
        assertTrue(block.registerBlockItem());
        assertTrue(block.autoLootTable());
        assertEquals(List.of("example:test_blocks"), block.blockTags());
        ContentDescriptor item = lines.stream().map(ContentDescriptor::parseJsonLine)
                .filter(descriptor -> descriptor.id().equals("example:test_item"))
                .findFirst().orElseThrow();
        assertEquals("example:test_item_recipe", item.recipe());
        assertEquals(List.of("#minecraft:planks", "minecraft:stick"), item.recipeIngredients());
        assertEquals(16, item.maxStackSize());
        assertTrue(item.fireResistant());
    }

    @Test
    void rejectsInvalidExtendedContentAttributes() throws IOException {
        CompileResult itemBlockAttribute = compile(Map.of(
                "testmod/BadItem.java", """
                        package testmod;
                        import io.github.kouhe3.effectframework.api.*;
                        @Declares(type = ContentType.ITEM, id = "example:bad_item", lightLevel = 7)
                        public final class BadItem {}
                        """
        ));
        assertFalse(itemBlockAttribute.success());
        assertTrue(itemBlockAttribute.messages().contains("BRIDGE-E083"), itemBlockAttribute::messages);

        CompileResult blockItemTagsWithoutItem = compile(Map.of(
                "testmod/BadBlock.java", """
                        package testmod;
                        import io.github.kouhe3.effectframework.api.*;
                        @Declares(type = ContentType.BLOCK, id = "example:bad_block", itemTags = "example:test_items")
                        public final class BadBlock {}
                        """
        ));
        assertFalse(blockItemTagsWithoutItem.success());
        assertTrue(blockItemTagsWithoutItem.messages().contains("BRIDGE-E083"),
                blockItemTagsWithoutItem::messages);

        CompileResult recipeWithoutIngredients = compile(Map.of(
                "testmod/BadRecipe.java", """
                        package testmod;
                        import io.github.kouhe3.effectframework.api.*;
                        @Declares(type = ContentType.ITEM, id = "example:bad_recipe", recipe = "example:r")
                        public final class BadRecipe {}
                        """
        ));
        assertFalse(recipeWithoutIngredients.success());
        assertTrue(recipeWithoutIngredients.messages().contains("BRIDGE-E084"),
                recipeWithoutIngredients::messages);
    }

    private record CompileResult(
            boolean success,
            List<javax.tools.Diagnostic<? extends JavaFileObject>> diagnostics,
            Path outDir
    ) {
        String messages() {
            return diagnostics.stream().map(d -> d.getMessage(null)).reduce("", (a, b) -> a + "\n" + b);
        }
    }
}
