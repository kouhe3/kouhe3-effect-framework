package io.github.kouhe3.effectframework.processor;

import io.github.kouhe3.effectframework.api.ContentType;
import io.github.kouhe3.effectframework.meta.ContentDescriptor;
import io.github.kouhe3.effectframework.meta.FlatJson;
import io.github.kouhe3.effectframework.meta.MiniJson;
import module java.base;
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

    private enum ResourceMode {
        NONE,
        ROOTS,
        CLASSPATH,
        OUTPUT
    }

    private CompileResult compile(Map<String, String> sources) throws IOException {
        return compile(sources, Map.of(), ResourceMode.NONE);
    }

    private CompileResult compile(
            Map<String, String> sources,
            Map<String, byte[]> resources,
            ResourceMode resourceMode
    ) throws IOException {
        Path runDir = Files.createTempDirectory(tempDir, "compile-");
        Path sourceDir = runDir.resolve("src");
        Path outDir = runDir.resolve("out");
        Path resourceDir = runDir.resolve("resources");
        Files.createDirectories(sourceDir);
        Files.createDirectories(outDir);
        Files.createDirectories(resourceDir);
        Path resourceBase = resourceMode == ResourceMode.OUTPUT ? outDir : resourceDir;
        for (Map.Entry<String, byte[]> resource : resources.entrySet()) {
            Path file = resourceBase.resolve(resource.getKey());
            Files.createDirectories(file.getParent());
            Files.write(file, resource.getValue());
        }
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
            String classpath = System.getProperty("java.class.path");
            if (resourceMode == ResourceMode.CLASSPATH) {
                classpath = classpath + File.pathSeparator + resourceDir;
            }
            List<String> options = new ArrayList<>(List.of(
                    "-classpath", classpath,
                    "-d", outDir.toString()
            ));
            if (resourceMode == ResourceMode.ROOTS) {
                options.add("-Aeffectframework.resourceRoots=" + resourceDir);
            }
            JavaCompiler.CompilationTask task = compiler.getTask(
                    null, fileManager, diagnostics, options, null, units);
            task.setProcessors(List.of(new ContentProcessor()));
            boolean success = Boolean.TRUE.equals(task.call());
            return new CompileResult(success, diagnostics.getDiagnostics(), outDir, resourceDir);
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

    @Test
    void mergesExistingSharedResourcesAndPreservesStandaloneResources() throws IOException {
        Map<String, byte[]> existing = Map.of(
                "assets/example/lang/en_us.json", utf8("""
                        {
                          "block.example.test_block": "Custom Block",
                          "custom.keep": "Kept"
                        }
                        """),
                "data/example/tags/item/test_items.json", utf8("""
                        {
                          "replace": true,
                          "values": [
                            "minecraft:stick",
                            {"id": "minecraft:dirt", "required": false}
                          ]
                        }
                        """),
                "assets/example/blockstates/test_block.json", utf8("{\"custom\":\"blockstate\"}\n"),
                "assets/example/textures/block/test_block.png", new byte[]{1, 2, 3, 4},
                "data/example/recipe/test_block_recipe.json", utf8("{\"custom\":\"recipe\"}\n")
        );
        CompileResult result = compile(Map.of(
                "testmod/TestBlock.java", """
                        package testmod;
                        import io.github.kouhe3.effectframework.api.*;
                        @Declares(
                            type = ContentType.BLOCK,
                            id = "example:test_block",
                            registerBlockItem = true,
                            itemTags = "example:test_items",
                            recipe = "example:test_block_recipe",
                            recipeIngredients = {"minecraft:dirt"},
                            autoLootTable = true
                        )
                        public final class TestBlock {}
                        """
        ), existing, ResourceMode.ROOTS);
        assertTrue(result.success(), () -> result.messages());

        Path out = result.outDir();
        Map<String, String> lang = FlatJson.parseObject(
                Files.readString(out.resolve("assets/example/lang/en_us.json")));
        assertEquals("Custom Block", lang.get("block.example.test_block"));
        assertEquals("Kept", lang.get("custom.keep"));
        assertEquals("Test Block", lang.get("item.example.test_block"));

        Map<?, ?> tag = (Map<?, ?>) MiniJson.parse(
                Files.readString(out.resolve("data/example/tags/item/test_items.json")));
        assertEquals(Boolean.TRUE, tag.get("replace"));
        List<?> values = (List<?>) tag.get("values");
        assertEquals(3, values.size(), values::toString);
        assertEquals("minecraft:stick", values.getFirst());
        assertTrue(values.stream().anyMatch(
                value -> value instanceof Map<?, ?> map && "minecraft:dirt".equals(map.get("id"))));
        assertEquals("example:test_block", values.getLast());

        assertFalse(Files.exists(out.resolve("assets/example/blockstates/test_block.json")));
        assertFalse(Files.exists(out.resolve("assets/example/textures/block/test_block.png")));
        assertFalse(Files.exists(out.resolve("data/example/recipe/test_block_recipe.json")));
        assertEquals("{\"custom\":\"blockstate\"}\n",
                Files.readString(result.resourceDir().resolve("assets/example/blockstates/test_block.json")));
        assertTrue(Arrays.equals(new byte[]{1, 2, 3, 4},
                Files.readAllBytes(result.resourceDir().resolve("assets/example/textures/block/test_block.png"))));
        assertEquals("{\"custom\":\"recipe\"}\n",
                Files.readString(result.resourceDir().resolve("data/example/recipe/test_block_recipe.json")));
        assertTrue(Files.exists(out.resolve("assets/example/models/block/test_block.json")));
        assertTrue(Files.exists(out.resolve("data/example/loot_table/blocks/test_block.json")));
    }

    @Test
    void overwritePolicyReplacesExistingResources() throws IOException {
        Map<String, byte[]> existing = Map.of(
                "assets/example/lang/en_us.json", utf8("""
                        {
                          "block.example.test_block": "Custom Block",
                          "custom.keep": "Kept"
                        }
                        """),
                "data/example/tags/item/test_items.json", utf8("""
                        {"replace": true, "values": ["minecraft:stick"]}
                        """),
                "assets/example/blockstates/test_block.json", utf8("{\"custom\":\"blockstate\"}\n"),
                "assets/example/textures/block/test_block.png", new byte[]{1, 2, 3, 4},
                "data/example/recipe/test_block_recipe.json", utf8("{\"custom\":\"recipe\"}\n")
        );
        CompileResult result = compile(Map.of(
                "testmod/TestBlock.java", """
                        package testmod;
                        import io.github.kouhe3.effectframework.api.*;
                        @Declares(
                            type = ContentType.BLOCK,
                            id = "example:test_block",
                            registerBlockItem = true,
                            itemTags = "example:test_items",
                            recipe = "example:test_block_recipe",
                            recipeIngredients = {"minecraft:dirt"},
                            resourcePolicy = ResourcePolicy.OVERWRITE
                        )
                        public final class TestBlock {}
                        """
        ), existing, ResourceMode.ROOTS);
        assertTrue(result.success(), () -> result.messages());

        Path out = result.outDir();
        Map<String, String> lang = FlatJson.parseObject(
                Files.readString(out.resolve("assets/example/lang/en_us.json")));
        assertFalse(lang.containsKey("custom.keep"));
        assertEquals("Test Block", lang.get("block.example.test_block"));
        assertEquals("Test Block", lang.get("item.example.test_block"));

        Map<?, ?> tag = (Map<?, ?>) MiniJson.parse(
                Files.readString(out.resolve("data/example/tags/item/test_items.json")));
        assertFalse(tag.containsKey("replace"));
        assertEquals(List.of("example:test_block"), tag.get("values"));

        String blockstate = Files.readString(out.resolve("assets/example/blockstates/test_block.json"));
        assertTrue(blockstate.contains("example:block/test_block"), blockstate);
        byte[] texture = Files.readAllBytes(out.resolve("assets/example/textures/block/test_block.png"));
        assertEquals((byte) 0x89, texture[0]);
        assertEquals('P', texture[1]);
        String recipe = Files.readString(out.resolve("data/example/recipe/test_block_recipe.json"));
        assertTrue(recipe.contains("minecraft:crafting_shapeless"), recipe);

        assertEquals("{\"custom\":\"blockstate\"}\n",
                Files.readString(result.resourceDir().resolve("assets/example/blockstates/test_block.json")));
    }

    @Test
    void mergesExistingResourcesFromCompilerLocations() throws IOException {
        byte[] existingLang = utf8("""
                {"block.example.test_block": "Custom Block", "custom.keep": "Kept"}
                """);
        CompileResult outputMerge = compile(Map.of(
                "testmod/TestBlock.java", """
                        package testmod;
                        import io.github.kouhe3.effectframework.api.*;
                        @Declares(
                            type = ContentType.BLOCK,
                            id = "example:test_block",
                            registerBlockItem = true
                        )
                        public final class TestBlock {}
                        """
        ), Map.of(
                "assets/example/lang/en_us.json", existingLang,
                "assets/example/blockstates/test_block.json", utf8("{\"custom\":true}\n")
        ), ResourceMode.OUTPUT);
        assertTrue(outputMerge.success(), () -> outputMerge.messages());
        Map<String, String> outputLang = FlatJson.parseObject(
                Files.readString(outputMerge.outDir().resolve("assets/example/lang/en_us.json")));
        assertEquals("Custom Block", outputLang.get("block.example.test_block"));
        assertEquals("Kept", outputLang.get("custom.keep"));
        assertEquals("Test Block", outputLang.get("item.example.test_block"));
        assertEquals("{\"custom\":true}\n",
                Files.readString(outputMerge.outDir().resolve("assets/example/blockstates/test_block.json")));

        CompileResult classpathMerge = compile(Map.of(
                "testmod/TestItem.java", """
                        package testmod;
                        import io.github.kouhe3.effectframework.api.*;
                        @Declares(type = ContentType.ITEM, id = "example:test_item")
                        public final class TestItem {}
                        """
        ), Map.of(
                "assets/example/lang/en_us.json", utf8("{\"custom.keep\":\"Kept\"}")
        ), ResourceMode.CLASSPATH);
        assertTrue(classpathMerge.success(), () -> classpathMerge.messages());
        Map<String, String> classpathLang = FlatJson.parseObject(
                Files.readString(classpathMerge.outDir().resolve("assets/example/lang/en_us.json")));
        assertEquals("Kept", classpathLang.get("custom.keep"));
        assertEquals("Test Item", classpathLang.get("item.example.test_item"));
    }

    @Test
    void rejectsMalformedExistingResourcesAndConflictingPolicies() throws IOException {
        CompileResult badLang = compile(Map.of(
                "testmod/TestItem.java", """
                        package testmod;
                        import io.github.kouhe3.effectframework.api.*;
                        @Declares(type = ContentType.ITEM, id = "example:test_item")
                        public final class TestItem {}
                        """
        ), Map.of(
                "assets/example/lang/en_us.json", utf8("{broken")
        ), ResourceMode.ROOTS);
        assertFalse(badLang.success());
        assertTrue(badLang.messages().contains("BRIDGE-E086"), badLang::messages);
        assertTrue(badLang.messages().contains("assets/example/lang/en_us.json"), badLang::messages);
        assertFalse(Files.exists(badLang.outDir().resolve("META-INF/bridge/content.jsonl")));

        CompileResult badTag = compile(Map.of(
                "testmod/TestItem.java", """
                        package testmod;
                        import io.github.kouhe3.effectframework.api.*;
                        @Declares(
                            type = ContentType.ITEM,
                            id = "example:test_item",
                            itemTags = "example:test_items"
                        )
                        public final class TestItem {}
                        """
        ), Map.of(
                "data/example/tags/item/test_items.json", utf8("{\"values\":\"not-an-array\"}")
        ), ResourceMode.ROOTS);
        assertFalse(badTag.success());
        assertTrue(badTag.messages().contains("BRIDGE-E086"), badTag::messages);

        CompileResult policyConflict = compile(Map.of(
                "testmod/A.java", """
                        package testmod;
                        import io.github.kouhe3.effectframework.api.*;
                        @Declares(type = ContentType.ITEM, id = "example:a")
                        public final class A {}
                        """,
                "testmod/B.java", """
                        package testmod;
                        import io.github.kouhe3.effectframework.api.*;
                        @Declares(type = ContentType.ITEM, id = "example:b",
                                resourcePolicy = ResourcePolicy.OVERWRITE)
                        public final class B {}
                        """
        ), Map.of(), ResourceMode.NONE);
        assertFalse(policyConflict.success());
        assertTrue(policyConflict.messages().contains("BRIDGE-E087"), policyConflict::messages);
        assertTrue(policyConflict.messages().contains("assets/example/lang/en_us.json"),
                policyConflict::messages);
        assertFalse(Files.exists(policyConflict.outDir().resolve("META-INF/bridge/content.jsonl")));

        CompileResult generatedConflict = compile(Map.of(
                "testmod/Block.java", """
                        package testmod;
                        import io.github.kouhe3.effectframework.api.*;
                        @Declares(type = ContentType.BLOCK, id = "example:same", registerBlockItem = true)
                        public final class Block {}
                        """,
                "testmod/Item.java", """
                        package testmod;
                        import io.github.kouhe3.effectframework.api.*;
                        @Declares(type = ContentType.ITEM, id = "example:same")
                        public final class Item {}
                        """
        ), Map.of(), ResourceMode.NONE);
        assertFalse(generatedConflict.success());
        assertTrue(generatedConflict.messages().contains("BRIDGE-E086"), generatedConflict::messages);
        assertTrue(generatedConflict.messages().contains("assets/example/items/same.json"),
                generatedConflict::messages);
    }

    private static byte[] utf8(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }

    private record CompileResult(
            boolean success,
            List<javax.tools.Diagnostic<? extends JavaFileObject>> diagnostics,
            Path outDir,
            Path resourceDir
    ) {
        String messages() {
            return diagnostics.stream().map(d -> d.getMessage(null)).reduce("", (a, b) -> a + "\n" + b);
        }
    }
}
