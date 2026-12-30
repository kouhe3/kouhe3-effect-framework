package io.github.kouhe3.effectframework.verify;

import io.github.kouhe3.effectframework.api.BlockKey;
import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CorePurityTest {
    @Test
    void apiMetaAndVerifierPackagesDoNotReferenceForbiddenTypes() throws Exception {
        Path mainClasses = mainClassesRoot();
        for (String pkg : List.of("api", "meta", "verify")) {
            Path dir = mainClasses.resolve("io/github/kouhe3/effectframework").resolve(pkg);
            try (Stream<Path> files = Files.walk(dir)) {
                List<Path> classFiles = files.filter(p -> p.toString().endsWith(".class")).toList();
                for (Path classFile : classFiles) {
                    byte[] bytes = Files.readAllBytes(classFile);
                    List<PurityScanner.Violation> violations = PurityScanner.scan(bytes);
                    assertEquals(List.of(), violations, () -> classFile + " has forbidden references");
                }
            }
        }
    }

    @Test
    void corePackagesAreFreeOfMinecraftFabricAndMixinReferences() throws Exception {
        Path mainClasses = mainClassesRoot();
        for (String pkg : List.of("api", "meta", "verify", "processor", "runtime")) {
            Path dir = mainClasses.resolve("io/github/kouhe3/effectframework").resolve(pkg);
            try (Stream<Path> files = Files.walk(dir)) {
                List<Path> classFiles = files.filter(p -> p.toString().endsWith(".class")).toList();
                for (Path classFile : classFiles) {
                    if (classFile.getFileName().toString().equals("PurityScanner.class")) {
                        continue;
                    }
                    String raw = new String(Files.readAllBytes(classFile), StandardCharsets.ISO_8859_1);
                    for (String forbidden : List.of("net/minecraft/", "net/fabricmc/", "org/spongepowered/")) {
                        if (raw.contains(forbidden)) {
                            throw new AssertionError(classFile + " references " + forbidden);
                        }
                    }
                }
            }
        }
    }

    private static Path mainClassesRoot() throws URISyntaxException {
        Path classFile = Path.of(BlockKey.class.getResource("BlockKey.class").toURI());
        int packageDepth = BlockKey.class.getPackageName().split("\\.").length;
        Path root = classFile;
        for (int i = 0; i < packageDepth + 1; i++) {
            root = root.getParent();
        }
        return root;
    }
}
