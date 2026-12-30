package io.github.kouhe3.effectframework.fabric.audit;

import io.github.kouhe3.effectframework.verify.Diagnostic;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RawAuditExtendedTest {
    private static RawContentAuditor.DataFile file(String modId, String path, String content) {
        return new RawContentAuditor.DataFile(modId, path, content.getBytes(StandardCharsets.UTF_8));
    }

    private static byte[] zip(String... namesAndContents) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(out)) {
            for (int i = 0; i < namesAndContents.length; i += 2) {
                zip.putNextEntry(new ZipEntry(namesAndContents[i]));
                zip.write(namesAndContents[i + 1].getBytes(StandardCharsets.UTF_8));
                zip.closeEntry();
            }
        }
        return out.toByteArray();
    }

    @Test
    void reportsStonecuttingSmithingAndTradeCollisions() {
        List<Diagnostic> diagnostics = RawContentAuditor.audit(List.of(
                file("modA", "data/test/recipe/stone_a.json", """
                        {"type":"minecraft:stonecutting","ingredient":"minecraft:stone",
                         "result":{"id":"minecraft:stone_slab","count":2}}
                        """),
                file("modB", "data/test/recipe/stone_b.json", """
                        {"type":"minecraft:stonecutting","ingredient":"minecraft:stone",
                         "result":{"id":"minecraft:cobblestone_slab","count":2}}
                        """),
                file("modA", "data/test/recipe/smith_a.json", """
                        {"type":"minecraft:smithing_transform",
                         "template":"minecraft:netherite_upgrade_smithing_template",
                         "base":"minecraft:diamond_sword","addition":"minecraft:netherite_ingot",
                         "result":{"id":"minecraft:netherite_sword"}}
                        """),
                file("modB", "data/test/recipe/smith_b.json", """
                        {"type":"minecraft:smithing_transform",
                         "template":"minecraft:netherite_upgrade_smithing_template",
                         "base":"minecraft:diamond_sword","addition":"minecraft:netherite_ingot",
                         "result":{"id":"minecraft:iron_sword"}}
                        """),
                file("modA", "data/test/villager_trade/same.json", """
                        {"buying":{"id":"minecraft:emerald"},"selling":{"id":"minecraft:bread"}}
                        """),
                file("modB", "data/test/villager_trade/same.json", """
                        {"buying":{"id":"minecraft:emerald"},"selling":{"id":"minecraft:apple"}}
                        """),
                file("modA", "data/test/villager_trade/other.json", """
                        {"buying":{"id":"minecraft:emerald","count":2},"selling":{"id":"minecraft:bread","count":3}}
                        """),
                file("modB", "data/test/villager_trade/other.json", """
                        {"buying":{"id":"minecraft:emerald","count":2},"selling":{"id":"minecraft:apple","count":3}}
                        """)
        ));
        long w034 = diagnostics.stream().filter(d -> d.code().equals("BRIDGE-W034")).count();
        assertTrue(w034 >= 3, () -> "expected recipe/trade semantic collisions: " + diagnostics);
        assertTrue(diagnostics.stream().anyMatch(d -> d.code().equals("BRIDGE-W038")), () -> diagnostics.toString());
    }

    @Test
    void reportsMergeDuplicateTagValuesAndDifferingLootContents() {
        List<Diagnostic> diagnostics = RawContentAuditor.audit(List.of(
                file("modA", "data/test/tags/item/example.json",
                        "{\"replace\":false,\"values\":[\"minecraft:stone\",\"minecraft:dirt\"]}"),
                file("modB", "data/test/tags/item/example.json",
                        "{\"values\":[\"minecraft:dirt\",\"minecraft:gold_ingot\"]}"),
                file("modA", "data/test/loot_table/chests/example.json",
                        "{\"pools\":[{\"rolls\":1,\"entries\":[{\"type\":\"minecraft:item\",\"name\":\"minecraft:diamond\"}]}]}"),
                file("modB", "data/test/loot_table/chests/example.json",
                        "{\"pools\":[{\"rolls\":1,\"entries\":[{\"type\":\"minecraft:item\",\"name\":\"minecraft:emerald\"}]}]}")
        ));
        assertTrue(diagnostics.stream().anyMatch(d -> d.code().equals("BRIDGE-W031")), diagnostics::toString);
        assertTrue(diagnostics.stream().anyMatch(d -> d.code().equals("BRIDGE-W037")
                && d.message().contains("minecraft:dirt")), diagnostics::toString);
        assertTrue(diagnostics.stream().anyMatch(d -> d.code().equals("BRIDGE-W035")), diagnostics::toString);
        assertTrue(diagnostics.stream().anyMatch(d -> d.code().equals("BRIDGE-W039")), diagnostics::toString);
        assertFalse(diagnostics.stream().anyMatch(d -> d.code().equals("BRIDGE-W030")), diagnostics::toString);
    }

    @Test
    void scansDatapacksAndNestedArchivesAndDegradesOnCorruptArchive() throws IOException {
        byte[] nested = zip(
                "data/test/recipe/inner.json",
                "{\"type\":\"minecraft:crafting_shapeless\",\"ingredients\":[\"minecraft:dirt\"],\"result\":{\"id\":\"minecraft:stone\"}}"
        );
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(out)) {
            zip.putNextEntry(new ZipEntry("datapacks/pack1/data/test/recipe/a.json"));
            zip.write("{\"type\":\"minecraft:crafting_shapeless\",\"ingredients\":[\"minecraft:stone\"],\"result\":{\"id\":\"minecraft:gold_block\"}}"
                    .getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
            zip.putNextEntry(new ZipEntry("META-INF/jars/inner.jar"));
            zip.write(nested);
            zip.closeEntry();
        }
        RawContentAuditor.ArchiveScan scan = RawContentAuditor.scanArchive(
                "modA", "outer.jar", out.toByteArray());
        assertEquals(2, scan.files().size(), scan.files().toString());
        assertTrue(scan.files().stream().anyMatch(f -> f.path().equals("data/test/recipe/a.json")));
        assertTrue(scan.files().stream().anyMatch(f -> f.path().equals("data/test/recipe/inner.json")));
        assertTrue(scan.diagnostics().isEmpty(), scan.diagnostics()::toString);

        RawContentAuditor.ArchiveScan corrupt = RawContentAuditor.scanArchive(
                "modA", "broken.jar", "not a zip".getBytes(StandardCharsets.UTF_8));
        assertTrue(corrupt.files().isEmpty());
        assertTrue(corrupt.diagnostics().stream().anyMatch(d -> d.code().equals("BRIDGE-W033")));
    }

    @Test
    void largeAuditCompletesWithinThresholdAndContinuesAfterMalformedJson() {
        List<RawContentAuditor.DataFile> files = new ArrayList<>();
        for (int i = 0; i < 400; i++) {
            files.add(file("modA", "data/test/recipe/r" + i + ".json", """
                    {"type":"minecraft:crafting_shapeless",
                     "ingredients":["minecraft:stone","minecraft:dirt"],
                     "result":{"id":"minecraft:gold_block"}}
                    """));
            files.add(file("modB", "data/test/tags/block/t" + i + ".json",
                    "{\"values\":[\"minecraft:stone\"]}"));
        }
        files.add(file("modA", "data/test/recipe/broken.json", "{"));
        files.add(file("modB", "data/test/recipe/r0.json", """
                {"type":"minecraft:crafting_shapeless",
                 "ingredients":["minecraft:stone","minecraft:dirt"],
                 "result":{"id":"minecraft:gold_block"}}
                """));
        long start = System.nanoTime();
        List<Diagnostic> diagnostics = RawContentAuditor.audit(files);
        long elapsedMillis = (System.nanoTime() - start) / 1_000_000L;
        assertTrue(elapsedMillis < 5_000L, "audit took too long: " + elapsedMillis + "ms");
        assertTrue(diagnostics.stream().anyMatch(d -> d.code().equals("BRIDGE-W033")),
                "malformed JSON should be reported without aborting");
        assertTrue(diagnostics.stream().anyMatch(d -> d.code().equals("BRIDGE-W032")),
                "duplicate recipe files should still be detected");
    }
}
