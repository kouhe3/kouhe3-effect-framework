package io.github.kouhe3.effectframework.fabric.audit;

import io.github.kouhe3.effectframework.verify.Diagnostic;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RawContentAuditorTest {
    private static RawContentAuditor.DataFile file(String modId, String path, String content) {
        return new RawContentAuditor.DataFile(modId, path, content.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void reportsReplaceTrueTagAsWarning() {
        List<Diagnostic> diagnostics = RawContentAuditor.audit(List.of(
                file("modA", "data/minecraft/tags/block/logs.json", "{\"replace\":true,\"values\":[]}")
        ));
        assertEquals(1, diagnostics.size());
        assertEquals("BRIDGE-W030", diagnostics.getFirst().code());
        assertTrue(diagnostics.getFirst().message().contains("replace=true"));
    }

    @Test
    void reportsDuplicateTagAndRecipeAcrossMods() {
        List<Diagnostic> diagnostics = RawContentAuditor.audit(List.of(
                file("modA", "data/test/tags/block/example.json", "{\"values\":[\"minecraft:stone\"]}"),
                file("modB", "data/test/tags/block/example.json", "{\"values\":[\"minecraft:dirt\"]}"),
                file("modA", "data/test/recipe/torch.json", "{}"),
                file("modB", "data/test/recipe/torch.json", "{}")
        ));
        assertTrue(diagnostics.stream().anyMatch(d -> d.code().equals("BRIDGE-W031")), () -> diagnostics.toString());
        assertTrue(diagnostics.stream().anyMatch(d -> d.code().equals("BRIDGE-W032")), () -> diagnostics.toString());
    }

    @Test
    void reportsMalformedTagJsonAndIgnoresUnrelatedFiles() {
        List<Diagnostic> diagnostics = RawContentAuditor.audit(List.of(
                file("modA", "data/test/tags/block/bad.json", "{"),
                file("modA", "data/test/advancements/example.json", "{}")
        ));
        assertTrue(diagnostics.stream().anyMatch(d -> d.code().equals("BRIDGE-W033")), () -> diagnostics.toString());
        assertEquals(1, diagnostics.size());
    }

    @Test
    void reportsShapelessRecipeSemanticCollisionDespiteOrderAndAlternatives() {
        List<Diagnostic> diagnostics = RawContentAuditor.audit(List.of(
                file("modA", "data/test/recipe/a.json", """
                        {"type":"minecraft:crafting_shapeless",
                         "ingredients":["minecraft:gold_ingot","minecraft:stone"],
                         "result":{"id":"minecraft:gold_block","count":1}}
                        """),
                file("modB", "data/test/recipe/b.json", """
                        {"type":"minecraft:crafting_shapeless",
                         "ingredients":["minecraft:stone",["minecraft:gold_ingot","minecraft:copper_ingot"]],
                         "result":{"id":"minecraft:copper_block","count":1}}
                        """)
        ));
        // Alternatives are not identical inputs; this should not collide.
        assertTrue(diagnostics.stream().noneMatch(d -> d.code().equals("BRIDGE-W034")), () -> diagnostics.toString());

        List<Diagnostic> colliding = RawContentAuditor.audit(List.of(
                file("modA", "data/test/recipe/a.json", """
                        {"type":"minecraft:crafting_shapeless",
                         "ingredients":["minecraft:gold_ingot","minecraft:stone"],
                         "result":{"id":"minecraft:gold_block"}}
                        """),
                file("modB", "data/test/recipe/b.json", """
                        {"type":"minecraft:crafting_shapeless",
                         "ingredients":["minecraft:stone","minecraft:gold_ingot"],
                         "result":{"id":"minecraft:iron_block"}}
                        """)
        ));
        assertTrue(colliding.stream().anyMatch(d -> d.code().equals("BRIDGE-W034")), () -> colliding.toString());
    }

    @Test
    void reportsShapedRecipeCollisionIgnoringOffsetAndSymbolNames() {
        List<Diagnostic> diagnostics = RawContentAuditor.audit(List.of(
                file("modA", "data/test/recipe/a.json", """
                        {"type":"minecraft:crafting_shaped",
                         "pattern":["#S"],
                         "key":{"#":"minecraft:gold_ingot","S":"minecraft:stone"},
                         "result":{"id":"minecraft:gold_block"}}
                        """),
                file("modB", "data/test/recipe/b.json", """
                        {"type":"minecraft:crafting_shaped",
                         "pattern":["", " AS"],
                         "key":{"A":"minecraft:gold_ingot","S":"minecraft:stone"},
                         "result":{"id":"minecraft:iron_block"}}
                        """)
        ));
        assertTrue(diagnostics.stream().anyMatch(d -> d.code().equals("BRIDGE-W034")), () -> diagnostics.toString());
    }

    @Test
    void doesNotFlagDistinctRecipes() {
        List<Diagnostic> diagnostics = RawContentAuditor.audit(List.of(
                file("modA", "data/test/recipe/a.json", """
                        {"type":"minecraft:crafting_shapeless",
                         "ingredients":["minecraft:gold_ingot"],
                         "result":{"id":"minecraft:gold_block"}}
                        """),
                file("modB", "data/test/recipe/b.json", """
                        {"type":"minecraft:crafting_shapeless",
                         "ingredients":["minecraft:iron_ingot"],
                         "result":{"id":"minecraft:iron_block"}}
                        """)
        ));
        assertTrue(diagnostics.stream().noneMatch(d -> d.code().equals("BRIDGE-W034")), () -> diagnostics.toString());
    }

    @Test
    void reportsSmeltingCollisionAndLootAdvancementDuplicates() {
        List<Diagnostic> diagnostics = RawContentAuditor.audit(List.of(
                file("modA", "data/test/recipe/ore_a.json", """
                        {"type":"minecraft:smelting","ingredient":"minecraft:raw_gold",
                         "result":{"id":"minecraft:gold_ingot"},"cookingtime":200}
                        """),
                file("modB", "data/test/recipe/ore_b.json", """
                        {"type":"minecraft:smelting","ingredient":"minecraft:raw_gold",
                         "result":{"id":"minecraft:copper_ingot"},"cookingtime":200}
                        """),
                file("modA", "data/test/loot_table/chests/example.json", "{}"),
                file("modB", "data/test/loot_table/chests/example.json", "{}"),
                file("modA", "data/test/advancement/example.json", "{}"),
                file("modB", "data/test/advancement/example.json", "{}")
        ));
        assertTrue(diagnostics.stream().anyMatch(d -> d.code().equals("BRIDGE-W034")), () -> diagnostics.toString());
        assertTrue(diagnostics.stream().anyMatch(d -> d.code().equals("BRIDGE-W035")), () -> diagnostics.toString());
        assertTrue(diagnostics.stream().anyMatch(d -> d.code().equals("BRIDGE-W036")), () -> diagnostics.toString());
    }

    @Test
    void smeltingCollisionIsScopedByCookingType() {
        List<Diagnostic> diagnostics = RawContentAuditor.audit(List.of(
                file("modA", "data/test/recipe/ore_a.json", """
                        {"type":"minecraft:smelting","ingredient":"minecraft:raw_gold",
                         "result":{"id":"minecraft:gold_ingot"}}
                        """),
                file("modB", "data/test/recipe/ore_b.json", """
                        {"type":"minecraft:blasting","ingredient":"minecraft:raw_gold",
                         "result":{"id":"minecraft:copper_ingot"}}
                        """)
        ));
        assertTrue(diagnostics.stream().noneMatch(d -> d.code().equals("BRIDGE-W034")), () -> diagnostics.toString());
    }
}
