package io.github.kouhe3.effectframework.verify;

import io.github.kouhe3.effectframework.api.BlockTargets;
import io.github.kouhe3.effectframework.api.SlotMode;
import io.github.kouhe3.effectframework.api.Slots;
import io.github.kouhe3.effectframework.fixtures.AllowedRule;
import io.github.kouhe3.effectframework.fixtures.ForbiddenRule;
import io.github.kouhe3.effectframework.fixtures.TestSupport;
import io.github.kouhe3.effectframework.meta.ProviderDescriptor;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FrameworkVerifierTest {
    private static ProviderDescriptor descriptor(SlotMode mode, String className) {
        return new ProviderDescriptor(Slots.BLOCK_RANDOM_TICK, BlockTargets.GRASS_BLOCK, mode, className);
    }

    @Test
    void acceptsMultipleFoldProviders() {
        byte[] bytes = TestSupport.classBytes(AllowedRule.class);
        VerificationResult result = FrameworkVerifier.verify(List.of(
                new ProviderEntry("modA", descriptor(SlotMode.FOLD, AllowedRule.class.getName()), bytes),
                new ProviderEntry("modB", descriptor(SlotMode.FOLD, AllowedRule.class.getName()), bytes)
        ));
        assertFalse(result.hasWillPanic(), result::report);
        assertTrue(result.diagnostics().isEmpty(), result::report);
    }

    @Test
    void rejectsTwoExclusiveProviders() {
        byte[] bytes = TestSupport.classBytes(AllowedRule.class);
        VerificationResult result = FrameworkVerifier.verify(List.of(
                new ProviderEntry("modA", descriptor(SlotMode.EXCLUSIVE, "modA.Rule"), bytes),
                new ProviderEntry("modB", descriptor(SlotMode.EXCLUSIVE, "modB.Rule"), bytes)
        ));
        assertTrue(result.hasWillPanic());
        assertTrue(result.diagnostics().stream().anyMatch(d -> d.code().equals("BRIDGE-E040")), result::report);
        assertTrue(result.report().contains("WILL PANIC"), result::report);
    }

    @Test
    void rejectsExclusiveAndFoldTogether() {
        byte[] bytes = TestSupport.classBytes(AllowedRule.class);
        VerificationResult result = FrameworkVerifier.verify(List.of(
                new ProviderEntry("modA", descriptor(SlotMode.EXCLUSIVE, "modA.Rule"), bytes),
                new ProviderEntry("modB", descriptor(SlotMode.FOLD, "modB.Rule"), bytes)
        ));
        assertTrue(result.hasWillPanic());
        assertTrue(result.diagnostics().stream().anyMatch(d -> d.code().equals("BRIDGE-E041")), result::report);
    }

    @Test
    void rejectsForbiddenProviderReferences() {
        VerificationResult result = FrameworkVerifier.verify(List.of(
                new ProviderEntry("modA", descriptor(SlotMode.FOLD, ForbiddenRule.class.getName()),
                        TestSupport.classBytes(ForbiddenRule.class))
        ));
        assertTrue(result.hasWillPanic());
        assertTrue(result.diagnostics().stream().anyMatch(d -> d.code().equals("BRIDGE-E020")), result::report);
    }

    @Test
    void missingClassBytesIsOnlyAWarning() {
        VerificationResult result = FrameworkVerifier.verify(List.of(
                new ProviderEntry("modA", descriptor(SlotMode.FOLD, "modA.Missing"), null)
        ));
        assertFalse(result.hasWillPanic(), result::report);
        assertEquals(Severity.MAYBE_UNSAFE, result.diagnostics().getFirst().severity());
        assertEquals("BRIDGE-W010", result.diagnostics().getFirst().code());
    }

    private static ProviderEntry entry(
            String modId,
            SlotMode mode,
            String className,
            List<String> needs,
            List<String> provides,
            List<String> forbids,
            int order
    ) {
        return new ProviderEntry(
                modId,
                new ProviderDescriptor(Slots.BLOCK_RANDOM_TICK, BlockTargets.GRASS_BLOCK, mode, className,
                        needs, provides, forbids, order),
                TestSupport.classBytes(AllowedRule.class)
        );
    }

    @Test
    void acceptsSatisfiedContracts() {
        VerificationResult result = FrameworkVerifier.verify(List.of(
                entry("modA", SlotMode.FOLD, "modA.Rule", List.of("ex:needed"), List.of("ex:offered"), List.of(), 0),
                entry("modB", SlotMode.FOLD, "modB.Rule", List.of(), List.of("ex:needed"), List.of(), 0)
        ));
        assertFalse(result.hasWillPanic(), result::report);
    }

    @Test
    void rejectsMissingNeededContract() {
        VerificationResult result = FrameworkVerifier.verify(List.of(
                entry("modA", SlotMode.FOLD, "modA.Rule", List.of("ex:missing"), List.of(), List.of(), 0)
        ));
        assertTrue(result.hasWillPanic());
        assertTrue(result.diagnostics().stream().anyMatch(d -> d.code().equals("BRIDGE-E060")), result::report);
    }

    @Test
    void rejectsForbiddenContractOfferedByAnotherProvider() {
        VerificationResult result = FrameworkVerifier.verify(List.of(
                entry("modA", SlotMode.FOLD, "modA.Rule", List.of(), List.of(), List.of("ex:shared"), 0),
                entry("modB", SlotMode.FOLD, "modB.Rule", List.of(), List.of("ex:shared"), List.of(), 0)
        ));
        assertTrue(result.hasWillPanic());
        assertTrue(result.diagnostics().stream().anyMatch(d -> d.code().equals("BRIDGE-E061")), result::report);
    }

    @Test
    void rejectsChainMixedWithFold() {
        VerificationResult result = FrameworkVerifier.verify(List.of(
                entry("modA", SlotMode.CHAIN, "modA.Rule", List.of(), List.of(), List.of(), 1),
                entry("modB", SlotMode.FOLD, "modB.Rule", List.of(), List.of(), List.of(), 0)
        ));
        assertTrue(result.hasWillPanic());
        assertTrue(result.diagnostics().stream().anyMatch(d -> d.code().equals("BRIDGE-E042")), result::report);
    }

    @Test
    void rejectsChainWithoutOrderAndDuplicateOrder() {
        VerificationResult missing = FrameworkVerifier.verify(List.of(
                entry("modA", SlotMode.CHAIN, "modA.Rule", List.of(), List.of(), List.of(),
                        ProviderDescriptor.UNSPECIFIED_ORDER)
        ));
        assertTrue(missing.hasWillPanic());
        assertTrue(missing.diagnostics().stream().anyMatch(d -> d.code().equals("BRIDGE-E043")), missing::report);

        VerificationResult duplicate = FrameworkVerifier.verify(List.of(
                entry("modA", SlotMode.CHAIN, "modA.Rule", List.of(), List.of(), List.of(), 7),
                entry("modB", SlotMode.CHAIN, "modB.Rule", List.of(), List.of(), List.of(), 7)
        ));
        assertTrue(duplicate.hasWillPanic());
        assertTrue(duplicate.diagnostics().stream().anyMatch(d -> d.code().equals("BRIDGE-E044")), duplicate::report);
    }

    @Test
    void rejectsInvalidAndContradictoryContracts() {
        VerificationResult invalid = FrameworkVerifier.verify(List.of(
                entry("modA", SlotMode.FOLD, "modA.Rule", List.of("Not A Key"), List.of(), List.of(), 0)
        ));
        assertTrue(invalid.hasWillPanic());
        assertTrue(invalid.diagnostics().stream().anyMatch(d -> d.code().equals("BRIDGE-E062")), invalid::report);

        VerificationResult contradictory = FrameworkVerifier.verify(List.of(
                entry("modA", SlotMode.FOLD, "modA.Rule", List.of("ex:same"), List.of(), List.of("ex:same"), 0)
        ));
        assertTrue(contradictory.hasWillPanic());
        assertTrue(contradictory.diagnostics().stream().anyMatch(d -> d.code().equals("BRIDGE-E063")), contradictory::report);

        VerificationResult duplicate = FrameworkVerifier.verify(List.of(
                entry("modA", SlotMode.FOLD, "modA.Rule", List.of("ex:same", "ex:same"), List.of(), List.of(), 0)
        ));
        assertTrue(duplicate.hasWillPanic());
        assertTrue(duplicate.diagnostics().stream().anyMatch(d -> d.code().equals("BRIDGE-E064")), duplicate::report);
    }

    @Test
    void warnsWhenMultipleProvidersOfferSameContract() {
        VerificationResult result = FrameworkVerifier.verify(List.of(
                entry("modA", SlotMode.FOLD, "modA.Rule", List.of(), List.of("ex:shared"), List.of(), 0),
                entry("modB", SlotMode.FOLD, "modB.Rule", List.of(), List.of("ex:shared"), List.of(), 0)
        ));
        assertFalse(result.hasWillPanic(), result::report);
        assertTrue(result.diagnostics().stream().anyMatch(d -> d.code().equals("BRIDGE-W023")), result::report);
    }

    @Test
    void scopeAndVersionMustMatchForNeedsAndForbids() {
        byte[] bytes = TestSupport.classBytes(AllowedRule.class);
        ProviderDescriptor needsV2 = new ProviderDescriptor(
                Slots.BLOCK_RANDOM_TICK, BlockTargets.GRASS_BLOCK, SlotMode.FOLD, "modA.Needs",
                List.of("ex:cap"), List.of(), List.of(), ProviderDescriptor.UNSPECIFIED_ORDER, "world", 2);
        ProviderDescriptor providesV1 = new ProviderDescriptor(
                Slots.BLOCK_RANDOM_TICK, BlockTargets.GRASS_BLOCK, SlotMode.FOLD, "modB.Provides",
                List.of(), List.of("ex:cap"), List.of(), ProviderDescriptor.UNSPECIFIED_ORDER, "world", 1);
        VerificationResult mismatch = FrameworkVerifier.verify(List.of(
                new ProviderEntry("modA", needsV2, bytes),
                new ProviderEntry("modB", providesV1, bytes)
        ));
        assertTrue(mismatch.hasWillPanic());
        assertTrue(mismatch.diagnostics().stream().anyMatch(d -> d.code().equals("BRIDGE-E060")),
                mismatch::report);

        ProviderDescriptor providesV2 = new ProviderDescriptor(
                Slots.BLOCK_RANDOM_TICK, BlockTargets.GRASS_BLOCK, SlotMode.FOLD, "modB.Provides",
                List.of(), List.of("ex:cap"), List.of(), ProviderDescriptor.UNSPECIFIED_ORDER, "world", 2);
        VerificationResult matched = FrameworkVerifier.verify(List.of(
                new ProviderEntry("modA", needsV2, bytes),
                new ProviderEntry("modB", providesV2, bytes)
        ));
        assertFalse(matched.hasWillPanic(), matched::report);

        ProviderDescriptor forbidsOtherVersion = new ProviderDescriptor(
                Slots.BLOCK_RANDOM_TICK, BlockTargets.GRASS_BLOCK, SlotMode.FOLD, "modC.Forbids",
                List.of(), List.of(), List.of("ex:cap"), ProviderDescriptor.UNSPECIFIED_ORDER, "world", 3);
        VerificationResult otherVersionForbid = FrameworkVerifier.verify(List.of(
                new ProviderEntry("modB", providesV2, bytes),
                new ProviderEntry("modC", forbidsOtherVersion, bytes)
        ));
        assertFalse(otherVersionForbid.hasWillPanic(), otherVersionForbid::report);

        ProviderDescriptor forbidsSameVersion = new ProviderDescriptor(
                Slots.BLOCK_RANDOM_TICK, BlockTargets.GRASS_BLOCK, SlotMode.FOLD, "modC.Forbids",
                List.of(), List.of(), List.of("world/ex:cap@2"), ProviderDescriptor.UNSPECIFIED_ORDER, "global", 1);
        VerificationResult sameVersionForbid = FrameworkVerifier.verify(List.of(
                new ProviderEntry("modB", providesV2, bytes),
                new ProviderEntry("modC", forbidsSameVersion, bytes)
        ));
        assertTrue(sameVersionForbid.hasWillPanic());
        assertTrue(sameVersionForbid.diagnostics().stream().anyMatch(d -> d.code().equals("BRIDGE-E061")),
                sameVersionForbid::report);
    }

    @Test
    void rejectsCrossSlotContractDependency() {
        byte[] bytes = TestSupport.classBytes(AllowedRule.class);
        ProviderDescriptor needs = new ProviderDescriptor(
                Slots.BLOCK_RANDOM_TICK, BlockTargets.GRASS_BLOCK, SlotMode.FOLD, "modA.Needs",
                List.of("ex:cap"), List.of(), List.of(), ProviderDescriptor.UNSPECIFIED_ORDER);
        ProviderDescriptor otherSlot = new ProviderDescriptor(
                Slots.BLOCK_SCHEDULED_TICK, BlockTargets.GRASS_BLOCK, SlotMode.FOLD, "modB.Provides",
                List.of(), List.of("ex:cap"), List.of(), ProviderDescriptor.UNSPECIFIED_ORDER);
        ProviderDescriptor duplicateInThirdSlot = new ProviderDescriptor(
                Slots.BLOCK_PLACED, BlockTargets.GRASS_BLOCK, SlotMode.FOLD, "modC.ProvidesToo",
                List.of(), List.of("ex:cap"), List.of(), ProviderDescriptor.UNSPECIFIED_ORDER);
        VerificationResult result = FrameworkVerifier.verify(List.of(
                new ProviderEntry("modA", needs, bytes),
                new ProviderEntry("modB", otherSlot, bytes),
                new ProviderEntry("modC", duplicateInThirdSlot, bytes)
        ));
        assertTrue(result.hasWillPanic());
        assertTrue(result.diagnostics().stream().anyMatch(d -> d.code().equals("BRIDGE-E074")), result::report);
        assertTrue(result.diagnostics().stream().anyMatch(d -> d.code().equals("BRIDGE-W023")
                && d.message().contains("multiple slot/target groups")), result::report);
    }
}
