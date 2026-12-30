package io.github.kouhe3.effectframework.processor;

import io.github.kouhe3.effectframework.api.ContentType;
import io.github.kouhe3.effectframework.api.Declares;
import io.github.kouhe3.effectframework.meta.ContentDescriptor;
import io.github.kouhe3.effectframework.meta.ContentPaths;
import io.github.kouhe3.effectframework.meta.FlatJson;
import module java.base;
import java.util.regex.Pattern;
import javax.annotation.processing.AbstractProcessor;
import javax.annotation.processing.RoundEnvironment;
import javax.annotation.processing.SupportedAnnotationTypes;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.TypeElement;
import javax.tools.Diagnostic;
import javax.tools.FileObject;
import javax.tools.StandardLocation;

@SupportedAnnotationTypes(ContentProcessor.DECLARES)
public final class ContentProcessor extends AbstractProcessor {
    public static final String DECLARES = "io.github.kouhe3.effectframework.api.Declares";
    public static final String METADATA_PATH = "META-INF/bridge/content.jsonl";
    private static final Pattern ID_PATTERN = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");

    @Override
    public SourceVersion getSupportedSourceVersion() {
        return SourceVersion.latestSupported();
    }

    @Override
    public boolean process(Set<? extends TypeElement> annotations, RoundEnvironment roundEnv) {
        if (roundEnv.processingOver()) {
            return false;
        }
        TypeElement declaresType = processingEnv.getElementUtils().getTypeElement(DECLARES);
        if (declaresType == null) {
            return false;
        }
        Set<? extends Element> elements = roundEnv.getElementsAnnotatedWith(declaresType);
        if (elements.isEmpty()) {
            return false;
        }

        boolean valid = true;
        List<ContentDescriptor> descriptors = new ArrayList<>();
        Set<String> keys = new HashSet<>();
        for (Element element : elements) {
            if (element.getKind() != ElementKind.CLASS) {
                error(element, "BRIDGE-E080", "@Declares may only be applied to a class");
                valid = false;
                continue;
            }
            TypeElement type = (TypeElement) element;
            Declares declares = type.getAnnotation(Declares.class);
            if (declares == null) {
                error(type, "BRIDGE-E080", "cannot read @Declares annotation");
                valid = false;
                continue;
            }
            ContentType contentType = declares.type();
            String id = declares.id();
            if (contentType == null || id == null || !ID_PATTERN.matcher(id).matches()) {
                error(type, "BRIDGE-E080", "invalid declared content id: " + id);
                valid = false;
                continue;
            }
            if (declares.lightLevel() < 0 || declares.lightLevel() > 15) {
                error(type, "BRIDGE-E083", "lightLevel must be in 0..15: " + declares.lightLevel());
                valid = false;
                continue;
            }
            if (!Float.isFinite(declares.destroyTime()) || declares.destroyTime() < 0.0f) {
                error(type, "BRIDGE-E083", "destroyTime must be finite and non-negative: " + declares.destroyTime());
                valid = false;
                continue;
            }
            if (!Float.isFinite(declares.explosionResistance()) || declares.explosionResistance() < 0.0f) {
                error(type, "BRIDGE-E083", "explosionResistance must be finite and non-negative: " + declares.explosionResistance());
                valid = false;
                continue;
            }
            if (declares.maxStackSize() < 1 || declares.maxStackSize() > 99) {
                error(type, "BRIDGE-E083", "maxStackSize must be in 1..99: " + declares.maxStackSize());
                valid = false;
                continue;
            }
            List<String> blockTags = validateTags(type, declares.blockTags());
            List<String> itemTags = validateTags(type, declares.itemTags());
            if (blockTags == null || itemTags == null) {
                valid = false;
                continue;
            }
            String recipe = declares.recipe() == null ? "" : declares.recipe().trim();
            String[] rawIngredients = declares.recipeIngredients() == null ? new String[0] : declares.recipeIngredients();
            List<String> ingredients = validateIngredients(type, rawIngredients);
            if (ingredients == null) {
                valid = false;
                continue;
            }
            if (recipe.isEmpty() != ingredients.isEmpty()) {
                error(type, "BRIDGE-E084", "recipe and recipeIngredients must both be set or both be empty");
                valid = false;
                continue;
            }
            if (!recipe.isEmpty() && !ID_PATTERN.matcher(recipe).matches()) {
                error(type, "BRIDGE-E084", "invalid recipe id: " + recipe);
                valid = false;
                continue;
            }
            if (contentType == ContentType.ITEM) {
                if (declares.lightLevel() != 0 || Float.compare(declares.destroyTime(), 1.0f) != 0
                        || Float.compare(declares.explosionResistance(), 0.0f) != 0
                        || declares.requiresCorrectToolForDrops() || declares.registerBlockItem()
                        || declares.autoLootTable() || !blockTags.isEmpty()) {
                    error(type, "BRIDGE-E083", "block-only @Declares attributes are not valid for ITEM " + id);
                    valid = false;
                    continue;
                }
            }
            if (contentType == ContentType.BLOCK && !itemTags.isEmpty() && !declares.registerBlockItem()) {
                error(type, "BRIDGE-E083", "itemTags require registerBlockItem=true for BLOCK " + id);
                valid = false;
                continue;
            }
            if (contentType == ContentType.BLOCK
                    && (declares.maxStackSize() != 64 || declares.fireResistant())
                    && !declares.registerBlockItem()) {
                error(type, "BRIDGE-E083", "maxStackSize/fireResistant require registerBlockItem=true for BLOCK " + id);
                valid = false;
                continue;
            }
            if (!recipe.isEmpty() && contentType == ContentType.BLOCK && !declares.registerBlockItem()) {
                error(type, "BRIDGE-E084", "recipe for BLOCK " + id + " requires registerBlockItem=true");
                valid = false;
                continue;
            }
            String key = contentType.name() + "|" + id;
            if (!keys.add(key)) {
                error(type, "BRIDGE-E081", "duplicate declared content " + contentType + " " + id);
                valid = false;
                continue;
            }
            String binaryName = processingEnv.getElementUtils().getBinaryName(type).toString();
            descriptors.add(new ContentDescriptor(
                    contentType,
                    id,
                    binaryName,
                    declares.lightLevel(),
                    declares.destroyTime(),
                    declares.explosionResistance(),
                    declares.requiresCorrectToolForDrops(),
                    declares.registerBlockItem(),
                    blockTags,
                    itemTags,
                    recipe,
                    ingredients,
                    declares.autoLootTable(),
                    declares.maxStackSize(),
                    declares.fireResistant()
            ));
        }
        if (!valid) {
            return false;
        }
        descriptors.sort(Comparator.comparing((ContentDescriptor d) -> d.type().name())
                .thenComparing(ContentDescriptor::id));
        Element[] originating = elements.toArray(new Element[0]);
        try {
            writeText(METADATA_PATH, renderMetadata(descriptors), originating);
            writeGeneratedResources(descriptors, originating);
            return true;
        } catch (IOException e) {
            error(null, "BRIDGE-E082", "failed to write declared content resources: " + e);
            return false;
        }
    }

    private List<String> validateTags(TypeElement type, String[] rawTags) {
        if (rawTags == null) {
            return List.of();
        }
        LinkedHashSet<String> tags = new LinkedHashSet<>();
        for (String raw : rawTags) {
            String tag = raw == null ? "" : raw.trim();
            if (!ID_PATTERN.matcher(tag).matches()) {
                error(type, "BRIDGE-E083", "invalid tag id: " + raw);
                return null;
            }
            tags.add(tag);
        }
        return List.copyOf(tags);
    }

    private List<String> validateIngredients(TypeElement type, String[] rawIngredients) {
        LinkedHashSet<String> ingredients = new LinkedHashSet<>();
        for (String raw : rawIngredients) {
            String ingredient = raw == null ? "" : raw.trim();
            String bare = ingredient.startsWith("#") ? ingredient.substring(1) : ingredient;
            if (!ID_PATTERN.matcher(bare).matches()) {
                error(type, "BRIDGE-E084", "invalid recipe ingredient: " + raw);
                return null;
            }
            ingredients.add(ingredient);
        }
        return List.copyOf(ingredients);
    }

    private String renderMetadata(List<ContentDescriptor> descriptors) {
        StringBuilder out = new StringBuilder();
        for (ContentDescriptor descriptor : descriptors) {
            out.append(descriptor.toJsonLine()).append('\n');
        }
        return out.toString();
    }

    private void writeGeneratedResources(List<ContentDescriptor> descriptors, Element[] originating) throws IOException {
        Map<String, SortedSet<String>> tags = new TreeMap<>();
        Map<String, Map<String, String>> lang = new TreeMap<>();
        for (ContentDescriptor descriptor : descriptors) {
            ContentPaths.SplitId split = ContentPaths.split(descriptor.id());
            Map<String, String> langEntries = lang.computeIfAbsent(split.namespace(), _ -> new TreeMap<>());
            if (descriptor.type() == ContentType.BLOCK) {
                langEntries.put(ContentPaths.translationKey(ContentType.BLOCK, descriptor.id()),
                        displayName(split.path()));
                writeText(ContentPaths.blockstatePath(descriptor.id()), blockstateJson(descriptor.id()), originating);
                writeText(ContentPaths.blockModelPath(descriptor.id()), blockModelJson(descriptor.id()), originating);
                int color = Math.floorMod(descriptor.id().hashCode(), 0xFFFFFF);
                writeBytes(ContentPaths.blockTexturePath(descriptor.id()),
                        PngResources.placeholderPng((color >> 16) & 0xFF, (color >> 8) & 0xFF, color & 0xFF),
                        originating);
                if (descriptor.registerBlockItem()) {
                    langEntries.put(ContentPaths.translationKey(ContentType.ITEM, descriptor.id()),
                            displayName(split.path()));
                    writeText(ContentPaths.itemDefinitionPath(descriptor.id()),
                            itemDefinitionJson(descriptor.id(), "block/" + split.path()), originating);
                }
                if (descriptor.autoLootTable()) {
                    writeText(ContentPaths.blockLootTablePath(descriptor.id()),
                            lootTableJson(descriptor.id()), originating);
                }
                for (String tag : descriptor.blockTags()) {
                    tags.computeIfAbsent(ContentPaths.tagPath(ContentType.BLOCK, tag), _ -> new TreeSet<>())
                            .add(descriptor.id());
                }
                for (String tag : descriptor.itemTags()) {
                    tags.computeIfAbsent(ContentPaths.tagPath(ContentType.ITEM, tag), _ -> new TreeSet<>())
                            .add(descriptor.id());
                }
            } else {
                langEntries.put(ContentPaths.translationKey(ContentType.ITEM, descriptor.id()),
                        displayName(split.path()));
                writeText(ContentPaths.itemDefinitionPath(descriptor.id()),
                        itemDefinitionJson(descriptor.id(), "item/" + split.path()), originating);
                writeText(ContentPaths.itemModelPath(descriptor.id()), itemModelJson(descriptor.id()), originating);
                int color = Math.floorMod(descriptor.id().hashCode(), 0xFFFFFF);
                writeBytes(ContentPaths.itemTexturePath(descriptor.id()),
                        PngResources.placeholderPng((color >> 16) & 0xFF, (color >> 8) & 0xFF, color & 0xFF),
                        originating);
                for (String tag : descriptor.itemTags()) {
                    tags.computeIfAbsent(ContentPaths.tagPath(ContentType.ITEM, tag), _ -> new TreeSet<>())
                            .add(descriptor.id());
                }
            }
            if (!descriptor.recipe().isEmpty()) {
                writeText(ContentPaths.recipePath(descriptor.recipe()), recipeJson(descriptor), originating);
            }
        }
        for (Map.Entry<String, SortedSet<String>> entry : tags.entrySet()) {
            StringBuilder json = new StringBuilder("{\"values\":[");
            boolean first = true;
            for (String value : entry.getValue()) {
                if (!first) {
                    json.append(',');
                }
                first = false;
                json.append('"').append(value).append('"');
            }
            json.append("]}\n");
            writeText(entry.getKey(), json.toString(), originating);
        }
        for (Map.Entry<String, Map<String, String>> entry : lang.entrySet()) {
            writeText(ContentPaths.langPath(entry.getKey()),
                    FlatJson.toJsonObject(new LinkedHashMap<>(entry.getValue())) + "\n", originating);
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

    private void writeText(String path, String content, Element[] originating) throws IOException {
        writeBytes(path, content.getBytes(StandardCharsets.UTF_8), originating);
    }

    private void writeBytes(String path, byte[] content, Element[] originating) throws IOException {
        FileObject resource;
        try {
            resource = processingEnv.getFiler().createResource(
                    StandardLocation.CLASS_OUTPUT, "", path, originating);
        } catch (IOException e) {
            throw new IOException("cannot create resource " + path + ": " + e.getMessage(), e);
        }
        try (OutputStream out = resource.openOutputStream()) {
            out.write(content);
        }
    }

    private void error(Element element, String code, String message) {
        String formatted = "[" + code + "] " + message;
        if (element == null) {
            processingEnv.getMessager().printMessage(Diagnostic.Kind.ERROR, formatted);
        } else {
            processingEnv.getMessager().printMessage(Diagnostic.Kind.ERROR, formatted, element);
        }
    }
}
