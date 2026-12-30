package io.github.kouhe3.effectframework.verify;

import io.github.kouhe3.effectframework.api.ContentType;
import io.github.kouhe3.effectframework.meta.ContentDescriptor;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ContentVerifierTest {
    @Test
    void rejectsDuplicateAndInvalidIds() {
        VerificationResult duplicate = ContentVerifier.verify(List.of(
                new ContentVerifier.ContentEntry("modA",
                        new ContentDescriptor(ContentType.BLOCK, "example:test", "modA.A")),
                new ContentVerifier.ContentEntry("modB",
                        new ContentDescriptor(ContentType.BLOCK, "example:test", "modB.B"))
        ));
        assertTrue(duplicate.hasWillPanic());
        assertTrue(duplicate.diagnostics().stream().anyMatch(d -> d.code().equals("BRIDGE-E065")));

        VerificationResult invalid = ContentVerifier.verify(List.of(
                new ContentVerifier.ContentEntry("modA",
                        new ContentDescriptor(ContentType.ITEM, "Bad Id", "modA.A"))
        ));
        assertTrue(invalid.hasWillPanic());
        assertTrue(invalid.diagnostics().stream().anyMatch(d -> d.code().equals("BRIDGE-E066")));
    }

    @Test
    void allowsSameIdForDifferentContentTypes() {
        VerificationResult result = ContentVerifier.verify(List.of(
                new ContentVerifier.ContentEntry("modA",
                        new ContentDescriptor(ContentType.BLOCK, "example:test", "modA.A")),
                new ContentVerifier.ContentEntry("modA",
                        new ContentDescriptor(ContentType.ITEM, "example:test", "modA.B"))
        ));
        assertFalse(result.hasWillPanic(), result::report);
    }

    @Test
    void rejectsRawContentIdConflictsAndGeneratedBlockItemCollisions() {
        ContentDescriptor block = new ContentDescriptor(ContentType.BLOCK, "example:test_block", "modA.A");
        List<RawContentScanner.RawContentRef> raw = RawContentScanner.scan("modB", List.of(
                "assets/example/blockstates/test_block.json",
                "assets/example/models/item/other.json"
        ));
        assertTrue(raw.stream().anyMatch(r -> r.id().equals("example:test_block") && r.type() == ContentType.BLOCK));
        VerificationResult conflict = ContentVerifier.verify(
                List.of(new ContentVerifier.ContentEntry("modA", block)), raw);
        assertTrue(conflict.hasWillPanic());
        assertTrue(conflict.diagnostics().stream().anyMatch(d -> d.code().equals("BRIDGE-E067")), conflict::report);

        VerificationResult sameMod = ContentVerifier.verify(
                List.of(new ContentVerifier.ContentEntry("modA", block)), raw.stream()
                        .map(r -> new RawContentScanner.RawContentRef("modA", r.type(), r.id(), r.sourcePath()))
                        .toList());
        assertFalse(sameMod.hasWillPanic(), sameMod::report);

        ContentDescriptor blockItem = new ContentDescriptor(
                ContentType.BLOCK, "example:shared", "modA.Block",
                0, 1.0f, 0.0f, false, true, List.of(), List.of(), "", List.of(), false);
        ContentDescriptor item = new ContentDescriptor(ContentType.ITEM, "example:shared", "modB.Item");
        VerificationResult collision = ContentVerifier.verify(List.of(
                new ContentVerifier.ContentEntry("modA", blockItem),
                new ContentVerifier.ContentEntry("modB", item)
        ));
        assertTrue(collision.hasWillPanic());
        assertTrue(collision.diagnostics().stream().anyMatch(d -> d.code().equals("BRIDGE-E069")), collision::report);
    }

    @Test
    void rejectsInvalidExtendedContentAttributes() {
        ContentDescriptor itemWithBlockAttrs = new ContentDescriptor(
                ContentType.ITEM, "example:item", "modA.Item",
                7, 1.0f, 0.0f, false, false, List.of(), List.of(), "", List.of(), false);
        ContentDescriptor badRecipe = new ContentDescriptor(
                ContentType.ITEM, "example:item2", "modA.Item2",
                0, 1.0f, 0.0f, false, false, List.of(), List.of(), "example:only_recipe", List.of(), false);
        ContentDescriptor badIngredient = new ContentDescriptor(
                ContentType.ITEM, "example:item3", "modA.Item3",
                0, 1.0f, 0.0f, false, false, List.of(), List.of(),
                "example:recipe", List.of("Bad Ingredient"), false);
        VerificationResult result = ContentVerifier.verify(List.of(
                new ContentVerifier.ContentEntry("modA", itemWithBlockAttrs),
                new ContentVerifier.ContentEntry("modA", badRecipe),
                new ContentVerifier.ContentEntry("modA", badIngredient)
        ));
        assertTrue(result.hasWillPanic());
        assertTrue(result.diagnostics().stream().anyMatch(d -> d.code().equals("BRIDGE-E083")), result::report);
        assertTrue(result.diagnostics().stream().anyMatch(d -> d.code().equals("BRIDGE-E084")), result::report);
    }
}
