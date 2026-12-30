package io.github.kouhe3.effectframework.processor;

import io.github.kouhe3.effectframework.api.ContentType;
import io.github.kouhe3.effectframework.api.ResourcePolicy;
import io.github.kouhe3.effectframework.meta.ContentDescriptor;
import io.github.kouhe3.effectframework.meta.ContentPaths;
import io.github.kouhe3.effectframework.meta.FlatJson;
import io.github.kouhe3.effectframework.meta.MiniJson;
import module java.base;
import java.util.regex.Pattern;
import javax.annotation.processing.Filer;
import javax.lang.model.element.Element;
import javax.tools.FileObject;
import javax.tools.JavaFileManager.Location;
import javax.tools.StandardLocation;

/// Generates and writes resources for declared content while honoring [ResourcePolicy].
final class ContentResourceWriter {
    static final String RESOURCE_ROOTS_OPTION = "effectframework.resourceRoots";

    private enum Kind {
        LANG,
        TAG,
        STANDALONE
    }

    record Declaration(ContentDescriptor descriptor, ResourcePolicy resourcePolicy, Element element) {
        Declaration {
            Objects.requireNonNull(descriptor, "descriptor");
            Objects.requireNonNull(resourcePolicy, "resourcePolicy");
        }
    }

    record Issue(String code, String message, Element element) {
    }

    private static final class Plan {
        final String path;
        final Kind kind;
        final Set<ResourcePolicy> policies = EnumSet.noneOf(ResourcePolicy.class);
        final Set<String> contributors = new LinkedHashSet<>();
        final Map<String, String> langEntries = new TreeMap<>();
        final SortedSet<String> tagValues = new TreeSet<>();
        final Element firstElement;
        byte[] generatedBytes;
        String generatedConflict;

        Plan(String path, Kind kind, Element firstElement) {
            this.path = path;
            this.kind = kind;
            this.firstElement = firstElement;
        }
    }

    private record Existing(byte[] bytes) {
    }

    private record ResolvedResource(String path, byte[] bytes) {
    }

    private ContentResourceWriter() {
    }

    static List<Issue> write(
            Filer filer,
            Map<String, String> options,
            List<Declaration> declarations,
            Element[] originating
    ) throws IOException {
        List<Path> resourceRoots = resourceRoots(options.get(RESOURCE_ROOTS_OPTION));
        Map<String, Plan> plans = new TreeMap<>();
        List<Issue> issues = new ArrayList<>();
        for (Declaration declaration : declarations) {
            addDeclaration(plans, declaration);
        }
        if (!plans.values().stream().allMatch(plan -> plan.generatedConflict == null)) {
            for (Plan plan : plans.values()) {
                if (plan.generatedConflict != null) {
                    issues.add(new Issue("BRIDGE-E086", plan.generatedConflict, plan.firstElement));
                }
            }
            return issues;
        }

        List<ResolvedResource> resolved = new ArrayList<>();
        for (Plan plan : plans.values()) {
            if (plan.policies.size() > 1) {
                issues.add(new Issue(
                        "BRIDGE-E087",
                        "conflicting resourcePolicy for resource " + plan.path + ": " + plan.policies
                                + " from " + plan.contributors,
                        plan.firstElement));
                continue;
            }
            ResourcePolicy policy = plan.policies.iterator().next();
            Existing existing = findExisting(filer, resourceRoots, plan.path);
            byte[] finalBytes;
            if (existing == null) {
                finalBytes = generatedBytes(plan);
            } else if (policy == ResourcePolicy.OVERWRITE) {
                finalBytes = generatedBytes(plan);
            } else if (plan.kind == Kind.LANG) {
                finalBytes = mergeLang(plan, existing, issues);
                if (finalBytes == null) {
                    continue;
                }
            } else if (plan.kind == Kind.TAG) {
                finalBytes = mergeTag(plan, existing, issues);
                if (finalBytes == null) {
                    continue;
                }
            } else {
                finalBytes = existing.bytes;
            }
            if (existing == null || !Arrays.equals(finalBytes, existing.bytes)) {
                resolved.add(new ResolvedResource(plan.path, finalBytes));
            }
        }
        if (!issues.isEmpty()) {
            return issues;
        }
        for (ResolvedResource resource : resolved) {
            writeResource(filer, resource, originating);
        }
        return List.of();
    }

    private static void addDeclaration(Map<String, Plan> plans, Declaration declaration) throws IOException {
        ContentDescriptor descriptor = declaration.descriptor();
        ContentPaths.SplitId split = ContentPaths.split(descriptor.id());
        if (descriptor.type() == ContentType.BLOCK) {
            addLang(plans, split.namespace(), ContentPaths.translationKey(ContentType.BLOCK, descriptor.id()),
                    displayName(split.path()), declaration);
            addStandalone(plans, ContentPaths.blockstatePath(descriptor.id()),
                    blockstateJson(descriptor.id()).getBytes(StandardCharsets.UTF_8), declaration);
            addStandalone(plans, ContentPaths.blockModelPath(descriptor.id()),
                    blockModelJson(descriptor.id()).getBytes(StandardCharsets.UTF_8), declaration);
            int color = Math.floorMod(descriptor.id().hashCode(), 0xFFFFFF);
            addStandalone(plans, ContentPaths.blockTexturePath(descriptor.id()),
                    PngResources.placeholderPng((color >> 16) & 0xFF, (color >> 8) & 0xFF, color & 0xFF),
                    declaration);
            if (descriptor.registerBlockItem()) {
                addLang(plans, split.namespace(), ContentPaths.translationKey(ContentType.ITEM, descriptor.id()),
                        displayName(split.path()), declaration);
                addStandalone(plans, ContentPaths.itemDefinitionPath(descriptor.id()),
                        itemDefinitionJson(descriptor.id(), "block/" + split.path())
                                .getBytes(StandardCharsets.UTF_8), declaration);
            }
            if (descriptor.autoLootTable()) {
                addStandalone(plans, ContentPaths.blockLootTablePath(descriptor.id()),
                        lootTableJson(descriptor.id()).getBytes(StandardCharsets.UTF_8), declaration);
            }
            for (String tag : descriptor.blockTags()) {
                addTag(plans, ContentPaths.tagPath(ContentType.BLOCK, tag), descriptor.id(), declaration);
            }
            for (String tag : descriptor.itemTags()) {
                addTag(plans, ContentPaths.tagPath(ContentType.ITEM, tag), descriptor.id(), declaration);
            }
        } else {
            addLang(plans, split.namespace(), ContentPaths.translationKey(ContentType.ITEM, descriptor.id()),
                    displayName(split.path()), declaration);
            addStandalone(plans, ContentPaths.itemDefinitionPath(descriptor.id()),
                    itemDefinitionJson(descriptor.id(), "item/" + split.path())
                            .getBytes(StandardCharsets.UTF_8), declaration);
            addStandalone(plans, ContentPaths.itemModelPath(descriptor.id()),
                    itemModelJson(descriptor.id()).getBytes(StandardCharsets.UTF_8), declaration);
            int color = Math.floorMod(descriptor.id().hashCode(), 0xFFFFFF);
            addStandalone(plans, ContentPaths.itemTexturePath(descriptor.id()),
                    PngResources.placeholderPng((color >> 16) & 0xFF, (color >> 8) & 0xFF, color & 0xFF),
                    declaration);
            for (String tag : descriptor.itemTags()) {
                addTag(plans, ContentPaths.tagPath(ContentType.ITEM, tag), descriptor.id(), declaration);
            }
        }
        if (!descriptor.recipe().isEmpty()) {
            addStandalone(plans, ContentPaths.recipePath(descriptor.recipe()),
                    recipeJson(descriptor).getBytes(StandardCharsets.UTF_8), declaration);
        }
    }

    private static Plan planFor(Map<String, Plan> plans, String path, Kind kind, Declaration declaration) {
        Plan plan = plans.get(path);
        if (plan == null) {
            plan = new Plan(path, kind, declaration.element());
            plans.put(path, plan);
        } else if (plan.kind != kind) {
            plan.generatedConflict = "resource " + path + " is generated with conflicting kinds ("
                    + plan.kind + " and " + kind + ")";
            return plan;
        }
        plan.policies.add(declaration.resourcePolicy());
        plan.contributors.add(declaration.descriptor().type().name() + " " + declaration.descriptor().id());
        return plan;
    }

    private static void addLang(
            Map<String, Plan> plans,
            String namespace,
            String key,
            String value,
            Declaration declaration
    ) {
        Plan plan = planFor(plans, ContentPaths.langPath(namespace), Kind.LANG, declaration);
        if (plan.generatedConflict == null) {
            plan.langEntries.put(key, value);
        }
    }

    private static void addTag(
            Map<String, Plan> plans,
            String path,
            String value,
            Declaration declaration
    ) {
        Plan plan = planFor(plans, path, Kind.TAG, declaration);
        if (plan.generatedConflict == null) {
            plan.tagValues.add(value);
        }
    }

    private static void addStandalone(
            Map<String, Plan> plans,
            String path,
            byte[] bytes,
            Declaration declaration
    ) {
        Plan plan = planFor(plans, path, Kind.STANDALONE, declaration);
        if (plan.generatedConflict != null) {
            return;
        }
        if (plan.generatedBytes == null) {
            plan.generatedBytes = bytes;
        } else if (!Arrays.equals(plan.generatedBytes, bytes)) {
            plan.generatedConflict = "multiple declarations generate different content for resource "
                    + path + " (" + plan.contributors + ")";
        }
    }

    private static byte[] generatedBytes(Plan plan) {
        return switch (plan.kind) {
            case LANG -> (FlatJson.toJsonObject(new LinkedHashMap<>(plan.langEntries))
                    + "\n").getBytes(StandardCharsets.UTF_8);
            case TAG -> (MiniJson.write(Map.of("values", new ArrayList<>(plan.tagValues)))
                    + "\n").getBytes(StandardCharsets.UTF_8);
            case STANDALONE -> plan.generatedBytes;
        };
    }

    private static byte[] mergeLang(Plan plan, Existing existing, List<Issue> issues) {
        Map<String, String> existingEntries;
        try {
            existingEntries = FlatJson.parseObject(new String(existing.bytes, StandardCharsets.UTF_8));
        } catch (IllegalArgumentException e) {
            issues.add(new Issue(
                    "BRIDGE-E086",
                    "cannot merge existing lang resource " + plan.path + ": " + e.getMessage(),
                    plan.firstElement));
            return null;
        }
        Map<String, String> merged = new LinkedHashMap<>(existingEntries);
        for (Map.Entry<String, String> entry : plan.langEntries.entrySet()) {
            merged.putIfAbsent(entry.getKey(), entry.getValue());
        }
        return (FlatJson.toJsonObject(merged) + "\n").getBytes(StandardCharsets.UTF_8);
    }

    private static byte[] mergeTag(Plan plan, Existing existing, List<Issue> issues) {
        Object parsed;
        try {
            parsed = MiniJson.parse(new String(existing.bytes, StandardCharsets.UTF_8));
        } catch (IllegalArgumentException e) {
            issues.add(new Issue(
                    "BRIDGE-E086",
                    "cannot merge existing tag resource " + plan.path + ": " + e.getMessage(),
                    plan.firstElement));
            return null;
        }
        if (!(parsed instanceof Map<?, ?> rawMap)) {
            issues.add(new Issue(
                    "BRIDGE-E086",
                    "cannot merge existing tag resource " + plan.path + ": root must be a JSON object",
                    plan.firstElement));
            return null;
        }
        Map<String, Object> merged = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : rawMap.entrySet()) {
            if (!(entry.getKey() instanceof String key)) {
                issues.add(new Issue(
                        "BRIDGE-E086",
                        "cannot merge existing tag resource " + plan.path + ": non-string JSON key",
                        plan.firstElement));
                return null;
            }
            merged.put(key, entry.getValue());
        }
        Object rawValues = merged.get("values");
        if (!(rawValues instanceof List<?> list)) {
            issues.add(new Issue(
                    "BRIDGE-E086",
                    "cannot merge existing tag resource " + plan.path + ": values must be a JSON array",
                    plan.firstElement));
            return null;
        }
        List<Object> values = new ArrayList<>(list);
        for (String generated : plan.tagValues) {
            if (!containsTagValue(values, generated)) {
                values.add(generated);
            }
        }
        merged.put("values", values);
        try {
            return (MiniJson.write(merged) + "\n").getBytes(StandardCharsets.UTF_8);
        } catch (IllegalArgumentException e) {
            issues.add(new Issue(
                    "BRIDGE-E086",
                    "cannot merge existing tag resource " + plan.path + ": " + e.getMessage(),
                    plan.firstElement));
            return null;
        }
    }

    private static boolean containsTagValue(List<Object> values, String id) {
        for (Object value : values) {
            if (value instanceof String text && text.equals(id)) {
                return true;
            }
            if (value instanceof Map<?, ?> entry && id.equals(entry.get("id"))) {
                return true;
            }
        }
        return false;
    }

    private static Existing findExisting(Filer filer, List<Path> roots, String path) throws IOException {
        for (Path root : roots) {
            Path file = root.resolve(path);
            if (Files.isRegularFile(file)) {
                return new Existing(Files.readAllBytes(file));
            }
        }
        Existing fromOutput = readFilerResource(filer, StandardLocation.CLASS_OUTPUT, path);
        if (fromOutput != null) {
            return fromOutput;
        }
        return readFilerResource(filer, StandardLocation.CLASS_PATH, path);
    }

    private static Existing readFilerResource(Filer filer, Location location, String path) throws IOException {
        FileObject file;
        try {
            file = filer.getResource(location, "", path);
        } catch (FileNotFoundException | NoSuchFileException e) {
            return null;
        }
        try (InputStream in = file.openInputStream()) {
            return new Existing(in.readAllBytes());
        } catch (FileNotFoundException | NoSuchFileException e) {
            return null;
        }
    }

    private static List<Path> resourceRoots(String configured) {
        if (configured == null || configured.isBlank()) {
            return List.of();
        }
        List<Path> roots = new ArrayList<>();
        for (String part : configured.split(Pattern.quote(File.pathSeparator))) {
            String trimmed = part.trim();
            if (!trimmed.isEmpty()) {
                roots.add(Path.of(trimmed));
            }
        }
        return List.copyOf(roots);
    }

    private static void writeResource(Filer filer, ResolvedResource resource, Element[] originating)
            throws IOException {
        FileObject output;
        try {
            output = filer.createResource(StandardLocation.CLASS_OUTPUT, "", resource.path, originating);
        } catch (IOException e) {
            throw new IOException("cannot create resource " + resource.path + ": " + e.getMessage(), e);
        }
        try (OutputStream out = output.openOutputStream()) {
            out.write(resource.bytes);
        }
    }

    private static String displayName(String path) {
        String[] parts = path.replace('/', '_').split("_");
        StringBuilder builder = new StringBuilder();
        for (String part : parts) {
            if (part.isEmpty()) {
                continue;
            }
            if (!builder.isEmpty()) {
                builder.append(' ');
            }
            builder.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
        }
        return builder.toString();
    }

    private static String blockstateJson(String id) {
        ContentPaths.SplitId split = ContentPaths.split(id);
        return "{\n  \"variants\": {\n    \"\": {\n      \"model\": \"" + split.namespace()
                + ":block/" + split.path() + "\"\n    }\n  }\n}\n";
    }

    private static String blockModelJson(String id) {
        ContentPaths.SplitId split = ContentPaths.split(id);
        return "{\n  \"parent\": \"minecraft:block/cube_all\",\n  \"textures\": {\n    \"all\": \""
                + split.namespace() + ":block/" + split.path() + "\"\n  }\n}\n";
    }

    private static String itemModelJson(String id) {
        ContentPaths.SplitId split = ContentPaths.split(id);
        return "{\n  \"parent\": \"minecraft:item/generated\",\n  \"textures\": {\n    \"layer0\": \""
                + split.namespace() + ":item/" + split.path() + "\"\n  }\n}\n";
    }

    private static String itemDefinitionJson(String id, String modelPath) {
        ContentPaths.SplitId split = ContentPaths.split(id);
        return "{\n  \"model\": {\n    \"type\": \"minecraft:model\",\n    \"model\": \""
                + split.namespace() + ":" + modelPath + "\"\n  }\n}\n";
    }

    private static String lootTableJson(String id) {
        ContentPaths.SplitId split = ContentPaths.split(id);
        return """
                {
                  "type": "minecraft:block",
                  "pools": [
                    {
                      "condition": {
                        "type": "minecraft:survives_explosion"
                      },
                      "entries": [
                        {
                          "type": "minecraft:item",
                          "name": "%s"
                        }
                      ],
                      "rolls": 1
                    }
                  ],
                  "random_sequence": "%s:blocks/%s"
                }
                """.formatted(id, split.namespace(), split.path());
    }

    private static String recipeJson(ContentDescriptor descriptor) {
        StringBuilder ingredients = new StringBuilder();
        boolean first = true;
        for (String ingredient : descriptor.recipeIngredients()) {
            if (!first) {
                ingredients.append(", ");
            }
            first = false;
            ingredients.append('"').append(ingredient).append('"');
        }
        return """
                {
                  "type": "minecraft:crafting_shapeless",
                  "category": "misc",
                  "ingredients": [%s],
                  "result": {
                    "id": "%s"
                  }
                }
                """.formatted(ingredients, descriptor.id());
    }
}
