package io.github.kouhe3.effectframework.verify;

import io.github.kouhe3.effectframework.api.ContentType;
import io.github.kouhe3.effectframework.meta.ContentDescriptor;
import module java.base;

public final class ContentVerifier {
    public record ContentEntry(String modId, ContentDescriptor descriptor) {
    }

    private static final Pattern ID_PATTERN = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");
    private static final Pattern INGREDIENT_PATTERN = Pattern.compile("#?[a-z0-9_.-]+:[a-z0-9_./-]+");

    private ContentVerifier() {
    }

    public static VerificationResult verify(List<ContentEntry> entries) {
        return verify(entries, List.of());
    }

    public static VerificationResult verify(
            List<ContentEntry> entries,
            List<RawContentScanner.RawContentRef> rawContent
    ) {
        List<Diagnostic> diagnostics = new ArrayList<>();
        Map<String, ContentEntry> owners = new LinkedHashMap<>();
        Map<String, String> declaredItems = new LinkedHashMap<>();
        Map<String, Set<String>> declaredModsByIdentity = new LinkedHashMap<>();
        for (ContentEntry entry : entries) {
            ContentDescriptor descriptor = entry.descriptor();
            String owner = entry.modId() + "(" + descriptor.className() + ")";
            declaredModsByIdentity.computeIfAbsent(descriptor.type().name() + "|" + descriptor.id(),
                    ignored -> new LinkedHashSet<>()).add(entry.modId());
            if (!ID_PATTERN.matcher(descriptor.id()).matches()) {
                diagnostics.add(new Diagnostic(
                        Severity.WILL_PANIC,
                        "BRIDGE-E066",
                        "invalid content id " + descriptor.id() + " from " + owner
                ));
            }
            validateDescriptor(descriptor, owner, diagnostics);
            String key = descriptor.type().name() + "|" + descriptor.id();
            ContentEntry previous = owners.putIfAbsent(key, entry);
            if (previous != null) {
                diagnostics.add(new Diagnostic(
                        Severity.WILL_PANIC,
                        "BRIDGE-E065",
                        "content " + descriptor.type() + " " + descriptor.id() + " is declared by multiple providers, including " + owner
                ));
            }
            if (descriptor.type() == ContentType.ITEM) {
                declaredItems.putIfAbsent(descriptor.id(), owner);
            }
        }
        for (ContentEntry entry : entries) {
            ContentDescriptor descriptor = entry.descriptor();
            if (descriptor.type() == ContentType.BLOCK && descriptor.registerBlockItem()) {
                String itemOwner = declaredItems.get(descriptor.id());
                if (itemOwner != null) {
                    diagnostics.add(new Diagnostic(
                            Severity.WILL_PANIC,
                            "BRIDGE-E069",
                            "block " + descriptor.id() + " from " + entry.modId() + "(" + descriptor.className()
                                    + ") registers a BlockItem with id " + descriptor.id()
                                    + " but ITEM " + descriptor.id() + " is also declared by " + itemOwner
                    ));
                }
            }
        }
        for (RawContentScanner.RawContentRef raw : rawContent) {
            if (raw == null) {
                continue;
            }
            ContentDescriptor matching = null;
            for (ContentEntry entry : entries) {
                ContentDescriptor descriptor = entry.descriptor();
                if (descriptor.type() == raw.type() && descriptor.id().equals(raw.id())) {
                    matching = descriptor;
                    break;
                }
            }
            if (matching == null) {
                continue;
            }
            String identity = raw.type().name() + "|" + raw.id();
            Set<String> declaringMods = declaredModsByIdentity.getOrDefault(identity, Set.of());
            if (declaringMods.contains(raw.modId())) {
                continue;
            }
            diagnostics.add(new Diagnostic(
                    Severity.WILL_PANIC,
                    "BRIDGE-E067",
                    "declared content " + raw.type() + " " + raw.id()
                            + " conflicts with raw content resources in mod=" + raw.modId()
                            + " at " + raw.sourcePath()
            ));
        }
        return new VerificationResult(diagnostics);
    }

    private static void validateDescriptor(ContentDescriptor descriptor, String owner, List<Diagnostic> diagnostics) {
        if (descriptor.type() == ContentType.ITEM
                && (descriptor.lightLevel() != 0 || Float.compare(descriptor.destroyTime(), 1.0f) != 0
                || Float.compare(descriptor.explosionResistance(), 0.0f) != 0
                || descriptor.requiresCorrectToolForDrops() || descriptor.registerBlockItem()
                || descriptor.autoLootTable() || !descriptor.blockTags().isEmpty())) {
            diagnostics.add(new Diagnostic(
                    Severity.WILL_PANIC,
                    "BRIDGE-E083",
                    "block-only content attributes are set on ITEM " + descriptor.id() + " from " + owner
            ));
        }
        if (descriptor.type() == ContentType.BLOCK && !descriptor.itemTags().isEmpty() && !descriptor.registerBlockItem()) {
            diagnostics.add(new Diagnostic(
                    Severity.WILL_PANIC,
                    "BRIDGE-E083",
                    "itemTags require registerBlockItem=true for BLOCK " + descriptor.id() + " from " + owner
            ));
        }
        if (descriptor.type() == ContentType.BLOCK
                && (descriptor.maxStackSize() != 64 || descriptor.fireResistant())
                && !descriptor.registerBlockItem()) {
            diagnostics.add(new Diagnostic(
                    Severity.WILL_PANIC,
                    "BRIDGE-E083",
                    "maxStackSize/fireResistant require registerBlockItem=true for BLOCK "
                            + descriptor.id() + " from " + owner
            ));
        }
        for (String tag : descriptor.blockTags()) {
            if (!ID_PATTERN.matcher(tag).matches()) {
                diagnostics.add(new Diagnostic(Severity.WILL_PANIC, "BRIDGE-E083",
                        "invalid block tag " + tag + " on " + owner));
            }
        }
        for (String tag : descriptor.itemTags()) {
            if (!ID_PATTERN.matcher(tag).matches()) {
                diagnostics.add(new Diagnostic(Severity.WILL_PANIC, "BRIDGE-E083",
                        "invalid item tag " + tag + " on " + owner));
            }
        }
        if (descriptor.recipe().isEmpty() != descriptor.recipeIngredients().isEmpty()) {
            diagnostics.add(new Diagnostic(Severity.WILL_PANIC, "BRIDGE-E084",
                    "recipe and recipeIngredients must both be set or both be empty for " + owner));
        } else if (!descriptor.recipe().isEmpty()) {
            if (!ID_PATTERN.matcher(descriptor.recipe()).matches()) {
                diagnostics.add(new Diagnostic(Severity.WILL_PANIC, "BRIDGE-E084",
                        "invalid recipe id " + descriptor.recipe() + " on " + owner));
            }
            if (descriptor.type() == ContentType.BLOCK && !descriptor.registerBlockItem()) {
                diagnostics.add(new Diagnostic(Severity.WILL_PANIC, "BRIDGE-E084",
                        "recipe on BLOCK " + descriptor.id() + " requires registerBlockItem=true, owner " + owner));
            }
            for (String ingredient : descriptor.recipeIngredients()) {
                if (!INGREDIENT_PATTERN.matcher(ingredient).matches()) {
                    diagnostics.add(new Diagnostic(Severity.WILL_PANIC, "BRIDGE-E084",
                            "invalid recipe ingredient " + ingredient + " on " + owner));
                }
            }
        }
    }
}
