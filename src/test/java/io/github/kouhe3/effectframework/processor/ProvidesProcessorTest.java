package io.github.kouhe3.effectframework.processor;

import io.github.kouhe3.effectframework.api.BlockTargets;
import io.github.kouhe3.effectframework.api.SlotMode;
import io.github.kouhe3.effectframework.api.Slots;
import io.github.kouhe3.effectframework.meta.ProviderDescriptor;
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

class ProvidesProcessorTest {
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
            task.setProcessors(List.of(new ProvidesProcessor()));
            boolean success = Boolean.TRUE.equals(task.call());
            return new CompileResult(success, diagnostics.getDiagnostics(), outDir);
        }
    }

    @Test
    void generatesMetadataForValidProviders() throws IOException {
        CompileResult result = compile(Map.of(
                "testmod/GoodRule.java", """
                        package testmod;
                        import io.github.kouhe3.effectframework.api.*;
                        import java.util.List;
                        @Provides(slot = Slots.BLOCK_RANDOM_TICK, target = BlockTargets.GRASS_BLOCK, mode = SlotMode.FOLD)
                        public final class GoodRule implements BlockRandomTickRule {
                            @Override
                            public RuleResult apply(BlockTickContext context) {
                                return RuleResult.empty();
                            }
                        }
                        """,
                "testmod/SecondRule.java", """
                        package testmod;
                        import io.github.kouhe3.effectframework.api.*;
                        import java.util.List;
                        @Provides(slot = Slots.BLOCK_RANDOM_TICK, target = BlockTargets.GRASS_BLOCK, mode = SlotMode.FOLD)
                        public final class SecondRule implements BlockRandomTickRule {
                            @Override
                            public RuleResult apply(BlockTickContext context) {
                                return RuleResult.empty();
                            }
                        }
                        """
        ));
        assertTrue(result.success(), () -> result.diagnostics().toString());
        Path metadata = result.outDir().resolve("META-INF/bridge/providers.jsonl");
        assertTrue(Files.exists(metadata));
        List<String> lines = Files.readAllLines(metadata, StandardCharsets.UTF_8).stream()
                .filter(line -> !line.isBlank()).toList();
        assertEquals(2, lines.size());
        ProviderDescriptor first = ProviderDescriptor.parseJsonLine(lines.getFirst());
        assertEquals(new ProviderDescriptor(
                Slots.BLOCK_RANDOM_TICK, BlockTargets.GRASS_BLOCK, SlotMode.FOLD, "testmod.GoodRule"), first);
    }

    @Test
    void rejectsProviderWithInvalidContract() throws IOException {
        CompileResult result = compile(Map.of(
                "testmod/BadRule.java", """
                        package testmod;
                        import io.github.kouhe3.effectframework.api.*;
                        @Provides(slot = Slots.BLOCK_RANDOM_TICK, target = BlockTargets.GRASS_BLOCK, mode = SlotMode.FOLD)
                        public final class BadRule {
                        }
                        """
        ));
        assertFalse(result.success());
        assertTrue(result.messages().contains("BRIDGE-E006"), result::messages);
    }

    @Test
    void rejectsInvalidTarget() throws IOException {
        CompileResult result = compile(Map.of(
                "testmod/BadTarget.java", """
                        package testmod;
                        import io.github.kouhe3.effectframework.api.*;
                        import java.util.List;
                        @Provides(slot = Slots.BLOCK_RANDOM_TICK, target = "GrassBlock", mode = SlotMode.FOLD)
                        public final class BadTarget implements BlockRandomTickRule {
                            @Override
                            public RuleResult apply(BlockTickContext context) {
                                return RuleResult.empty();
                            }
                        }
                        """
        ));
        assertFalse(result.success());
        assertTrue(result.messages().contains("BRIDGE-E004"), result::messages);
    }

    @Test
    void acceptsTagAndClassTargetSelectors() throws IOException {
        CompileResult result = compile(Map.of(
                "testmod/TagRule.java", """
                        package testmod;
                        import io.github.kouhe3.effectframework.api.*;
                        @Provides(slot = Slots.BLOCK_RANDOM_TICK, target = "#minecraft:crops", mode = SlotMode.FOLD)
                        public final class TagRule implements BlockRandomTickRule {
                            @Override public RuleResult apply(BlockTickContext context) { return RuleResult.empty(); }
                        }
                        """,
                "testmod/ClassRule.java", """
                        package testmod;
                        import io.github.kouhe3.effectframework.api.*;
                        @Provides(slot = Slots.BLOCK_RANDOM_TICK,
                                  target = "class:net.minecraft.world.level.block.CropBlock",
                                  mode = SlotMode.FOLD)
                        public final class ClassRule implements BlockRandomTickRule {
                            @Override public RuleResult apply(BlockTickContext context) { return RuleResult.empty(); }
                        }
                        """
        ));
        assertTrue(result.success(), () -> result.diagnostics().toString());
        Path metadata = result.outDir().resolve("META-INF/bridge/providers.jsonl");
        List<String> lines = Files.readAllLines(metadata, StandardCharsets.UTF_8).stream()
                .filter(line -> !line.isBlank()).toList();
        assertEquals(List.of("#minecraft:crops", "class:net.minecraft.world.level.block.CropBlock"),
                lines.stream().map(ProviderDescriptor::parseJsonLine).map(ProviderDescriptor::target).sorted().toList());
    }

    @Test
    void rejectsDuplicateExclusiveProvidersInSameCompile() throws IOException {
        CompileResult result = compile(Map.of(
                "testmod/ExclusiveA.java", """
                        package testmod;
                        import io.github.kouhe3.effectframework.api.*;
                        import java.util.List;
                        @Provides(slot = Slots.BLOCK_RANDOM_TICK, target = BlockTargets.GRASS_BLOCK, mode = SlotMode.EXCLUSIVE)
                        public final class ExclusiveA implements BlockRandomTickRule {
                            @Override public RuleResult apply(BlockTickContext context) { return RuleResult.empty(); }
                        }
                        """,
                "testmod/ExclusiveB.java", """
                        package testmod;
                        import io.github.kouhe3.effectframework.api.*;
                        import java.util.List;
                        @Provides(slot = Slots.BLOCK_RANDOM_TICK, target = BlockTargets.GRASS_BLOCK, mode = SlotMode.EXCLUSIVE)
                        public final class ExclusiveB implements BlockRandomTickRule {
                            @Override public RuleResult apply(BlockTickContext context) { return RuleResult.empty(); }
                        }
                        """
        ));
        assertFalse(result.success());
        assertTrue(result.messages().contains("BRIDGE-E040"), result::messages);
    }

    @Test
    void generatesMetadataForContractsAndChainOrder() throws IOException {
        CompileResult result = compile(Map.of(
                "testmod/ChainRule.java", """
                        package testmod;
                        import io.github.kouhe3.effectframework.api.*;
                        import java.util.List;
                        @Provides(
                            slot = Slots.BLOCK_RANDOM_TICK,
                            target = BlockTargets.GRASS_BLOCK,
                            mode = SlotMode.CHAIN,
                            needs = "ex:needed",
                            provides = {"ex:offered", "ex:offered_2"},
                            forbids = "ex:forbidden",
                            order = 7
                        )
                        public final class ChainRule implements BlockRandomTickRule {
                            @Override public RuleResult apply(BlockTickContext context) { return RuleResult.empty(); }
                        }
                        """
        ));
        assertTrue(result.success(), () -> result.diagnostics().toString());
        Path metadata = result.outDir().resolve("META-INF/bridge/providers.jsonl");
        String line = Files.readAllLines(metadata, StandardCharsets.UTF_8).stream()
                .filter(l -> !l.isBlank()).findFirst().orElseThrow();
        ProviderDescriptor descriptor = ProviderDescriptor.parseJsonLine(line);
        assertEquals(new ProviderDescriptor(
                Slots.BLOCK_RANDOM_TICK,
                BlockTargets.GRASS_BLOCK,
                SlotMode.CHAIN,
                "testmod.ChainRule",
                List.of("ex:needed"),
                List.of("ex:offered", "ex:offered_2"),
                List.of("ex:forbidden"),
                7
        ), descriptor);
    }

    @Test
    void rejectsInvalidContractsAndChainOrder() throws IOException {
        CompileResult invalidContract = compile(Map.of(
                "testmod/BadContract.java", """
                        package testmod;
                        import io.github.kouhe3.effectframework.api.*;
                        import java.util.List;
                        @Provides(slot = Slots.BLOCK_RANDOM_TICK, target = BlockTargets.GRASS_BLOCK,
                                  mode = SlotMode.FOLD, needs = "Not A Contract")
                        public final class BadContract implements BlockRandomTickRule {
                            @Override public RuleResult apply(BlockTickContext context) { return RuleResult.empty(); }
                        }
                        """
        ));
        assertFalse(invalidContract.success());
        assertTrue(invalidContract.messages().contains("BRIDGE-E011"), invalidContract::messages);

        CompileResult missingChainOrder = compile(Map.of(
                "testmod/NoOrder.java", """
                        package testmod;
                        import io.github.kouhe3.effectframework.api.*;
                        import java.util.List;
                        @Provides(slot = Slots.BLOCK_RANDOM_TICK, target = BlockTargets.GRASS_BLOCK,
                                  mode = SlotMode.CHAIN)
                        public final class NoOrder implements BlockRandomTickRule {
                            @Override public RuleResult apply(BlockTickContext context) { return RuleResult.empty(); }
                        }
                        """
        ));
        assertFalse(missingChainOrder.success());
        assertTrue(missingChainOrder.messages().contains("BRIDGE-E012"), missingChainOrder::messages);

        CompileResult orderOnFold = compile(Map.of(
                "testmod/OrderOnFold.java", """
                        package testmod;
                        import io.github.kouhe3.effectframework.api.*;
                        import java.util.List;
                        @Provides(slot = Slots.BLOCK_RANDOM_TICK, target = BlockTargets.GRASS_BLOCK,
                                  mode = SlotMode.FOLD, order = 1)
                        public final class OrderOnFold implements BlockRandomTickRule {
                            @Override public RuleResult apply(BlockTickContext context) { return RuleResult.empty(); }
                        }
                        """
        ));
        assertFalse(orderOnFold.success());
        assertTrue(orderOnFold.messages().contains("BRIDGE-E013"), orderOnFold::messages);
    }

    @Test
    void generatesScopedVersionedMetadataAndRejectsInvalidScope() throws IOException {
        CompileResult valid = compile(Map.of(
                "testmod/ScopedRule.java", """
                        package testmod;
                        import io.github.kouhe3.effectframework.api.*;
                        @Provides(
                            slot = Slots.BLOCK_RANDOM_TICK,
                            target = BlockTargets.GRASS_BLOCK,
                            mode = SlotMode.FOLD,
                            provides = "ex:cap",
                            needs = "ex:other@2",
                            scope = "world",
                            version = 2
                        )
                        public final class ScopedRule implements BlockRandomTickRule {
                            @Override public RuleResult apply(BlockTickContext context) { return RuleResult.empty(); }
                        }
                        """
        ));
        assertTrue(valid.success(), () -> valid.diagnostics().toString());
        String line = Files.readAllLines(valid.outDir().resolve("META-INF/bridge/providers.jsonl")).stream()
                .filter(l -> !l.isBlank()).findFirst().orElseThrow();
        ProviderDescriptor descriptor = ProviderDescriptor.parseJsonLine(line);
        assertEquals("world", descriptor.scope());
        assertEquals(2, descriptor.version());
        assertEquals(List.of("ex:other@2"), descriptor.needs());
        assertEquals(List.of("ex:cap"), descriptor.provides());

        CompileResult invalidScope = compile(Map.of(
                "testmod/BadScope.java", """
                        package testmod;
                        import io.github.kouhe3.effectframework.api.*;
                        @Provides(slot = Slots.BLOCK_RANDOM_TICK, target = BlockTargets.GRASS_BLOCK,
                                  mode = SlotMode.FOLD, scope = "Bad Scope")
                        public final class BadScope implements BlockRandomTickRule {
                            @Override public RuleResult apply(BlockTickContext context) { return RuleResult.empty(); }
                        }
                        """
        ));
        assertFalse(invalidScope.success());
        assertTrue(invalidScope.messages().contains("BRIDGE-E062"), invalidScope::messages);

        CompileResult duplicateCanonical = compile(Map.of(
                "testmod/DupContract.java", """
                        package testmod;
                        import io.github.kouhe3.effectframework.api.*;
                        @Provides(slot = Slots.BLOCK_RANDOM_TICK, target = BlockTargets.GRASS_BLOCK,
                                  mode = SlotMode.FOLD, scope = "world", version = 2,
                                  needs = {"ex:cap", "world/ex:cap@2"})
                        public final class DupContract implements BlockRandomTickRule {
                            @Override public RuleResult apply(BlockTickContext context) { return RuleResult.empty(); }
                        }
                        """
        ));
        assertFalse(duplicateCanonical.success());
        assertTrue(duplicateCanonical.messages().contains("BRIDGE-E011"), duplicateCanonical::messages);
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
