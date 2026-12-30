package io.github.kouhe3.effectframework.fabric.audit;

import io.github.kouhe3.effectframework.meta.MiniJson;
import io.github.kouhe3.effectframework.verify.Diagnostic;
import io.github.kouhe3.effectframework.verify.Severity;
import module java.base;

/// Best-effort pre-launch audit of raw data-pack files. Reports replace=true tag wipes,
/// duplicate tag definitions, duplicate recipe/loot/advancement/trade files, semantic recipe
/// collisions, duplicate tag values under merge semantics, and differing loot definitions.
public final class RawContentAuditor {
    private record RecipeUse(String recipeId, String modId, String output) {
    }

    public record DataFile(String modId, String path, byte[] bytes) {
        public DataFile {
            Objects.requireNonNull(modId, "modId");
            Objects.requireNonNull(path, "path");
            Objects.requireNonNull(bytes, "bytes");
            bytes = bytes.clone();
            path = path.replace('\\', '/');
            while (path.startsWith("/")) {
                path = path.substring(1);
            }
        }

        @Override
        public byte[] bytes() {
            return bytes.clone();
        }
    }

    public record ArchiveScan(List<DataFile> files, List<Diagnostic> diagnostics) {
        public ArchiveScan {
            files = List.copyOf(files);
            diagnostics = List.copyOf(diagnostics);
        }
    }

    private RawContentAuditor() {
    }

    /// Reads data-pack JSON files from a zip/jar archive, including datapacks/ folders and
    /// nested jars up to depth 3. Paths are normalized so datapacks/pack/data/... becomes
    /// data/... for collision checks.
    public static ArchiveScan scanArchive(String modId, String archiveName, byte[] archiveBytes) {
        List<DataFile> files = new ArrayList<>();
        List<Diagnostic> diagnostics = new ArrayList<>();
        readArchive(modId, archiveName, archiveBytes, 0, files, diagnostics);
        return new ArchiveScan(files, diagnostics);
    }

    private static void readArchive(
            String modId,
            String archiveName,
            byte[] bytes,
            int depth,
            List<DataFile> outFiles,
            List<Diagnostic> diagnostics
    ) {
        if (depth > 3) {
            diagnostics.add(new Diagnostic(
                    Severity.MAYBE_UNSAFE,
                    "BRIDGE-W033",
                    "nested archive depth limit reached at " + archiveName + " from mod=" + modId
            ));
            return;
        }
        if (bytes.length < 4 || bytes[0] != 'P' || bytes[1] != 'K') {
            diagnostics.add(new Diagnostic(
                    Severity.MAYBE_UNSAFE,
                    "BRIDGE-W033",
                    "cannot parse archive " + archiveName + " from mod=" + modId + ": not a zip archive"
            ));
            return;
        }
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(bytes))) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                if (entry.isDirectory()) {
                    continue;
                }
                String name = entry.getName().replace('\\', '/');
                byte[] entryBytes = zip.readAllBytes();
                if (name.endsWith(".json")) {
                    String normalized = normalizeArchivePath(name);
                    if (normalized != null) {
                        outFiles.add(new DataFile(modId, normalized, entryBytes));
                    }
                } else if (name.endsWith(".jar") || name.endsWith(".zip")) {
                    readArchive(modId, archiveName + "!" + name, entryBytes, depth + 1, outFiles, diagnostics);
                }
            }
        } catch (IOException | RuntimeException e) {
            diagnostics.add(new Diagnostic(
                    Severity.MAYBE_UNSAFE,
                    "BRIDGE-W033",
                    "cannot parse archive " + archiveName + " from mod=" + modId + ": " + e.getMessage()
            ));
        }
    }

    private static String normalizeArchivePath(String path) {
        String normalized = path;
        if (normalized.startsWith("datapacks/")) {
            int secondSlash = normalized.indexOf('/', "datapacks/".length());
            if (secondSlash < 0) {
                return null;
            }
            normalized = normalized.substring(secondSlash + 1);
        }
        return normalized.startsWith("data/") && normalized.endsWith(".json") ? normalized : null;
    }

    public static List<Diagnostic> audit(Collection<DataFile> files) {
        Map<String, List<DataFile>> tags = new LinkedHashMap<>();
        Map<String, List<DataFile>> recipes = new LinkedHashMap<>();
        Map<String, List<DataFile>> trades = new LinkedHashMap<>();
        Map<String, List<DataFile>> lootTables = new LinkedHashMap<>();
        Map<String, List<DataFile>> advancements = new LinkedHashMap<>();
        for (DataFile file : files) {
            if (file == null || !file.path().endsWith(".json")) {
                continue;
            }
            String path = file.path();
            if (path.contains("/tags/")) {
                tags.computeIfAbsent(path, _ -> new ArrayList<>()).add(file);
            } else if (path.contains("/recipe/") || path.contains("/recipes/")) {
                recipes.computeIfAbsent(path, _ -> new ArrayList<>()).add(file);
            } else if (path.contains("/trade/") || path.contains("/trades/") || path.contains("/villager_trade/")) {
                trades.computeIfAbsent(path, _ -> new ArrayList<>()).add(file);
            } else if (path.contains("/loot_table/") || path.contains("/loot_tables/")) {
                lootTables.computeIfAbsent(path, _ -> new ArrayList<>()).add(file);
            } else if (path.contains("/advancement/") || path.contains("/advancements/")) {
                advancements.computeIfAbsent(path, _ -> new ArrayList<>()).add(file);
            }
        }

        Set<Diagnostic> diagnostics = new LinkedHashSet<>();
        for (Map.Entry<String, List<DataFile>> entry : tags.entrySet()) {
            String path = entry.getKey();
            List<DataFile> tagFiles = entry.getValue();
            boolean replace = false;
            List<Map<String, Set<String>>> parsedTags = new ArrayList<>();
            for (DataFile file : tagFiles) {
                try {
                    Object parsed = MiniJson.parse(new String(file.bytes(), StandardCharsets.UTF_8));
                    if (parsed instanceof Map<?, ?> map) {
                        if (Boolean.TRUE.equals(map.get("replace"))) {
                            replace = true;
                        }
                        parsedTags.add(parseTagValues(map, path, file.modId()));
                    }
                } catch (RuntimeException e) {
                    diagnostics.add(new Diagnostic(
                            Severity.MAYBE_UNSAFE,
                            "BRIDGE-W033",
                            "cannot parse raw tag " + path + " from mod=" + file.modId() + ": " + e.getMessage()
                    ));
                }
            }
            if (replace) {
                diagnostics.add(new Diagnostic(
                        Severity.MAYBE_UNSAFE,
                        "BRIDGE-W030",
                        "raw tag " + path + " uses replace=true from " + describe(tagFiles)
                                + "; existing entries may be discarded"
                ));
            } else if (tagFiles.size() > 1 || distinctMods(tagFiles) > 1) {
                diagnostics.add(new Diagnostic(
                        Severity.MAYBE_UNSAFE,
                        "BRIDGE-W031",
                        "raw tag " + path + " is defined by multiple sources: " + describe(tagFiles)
                ));
                Map<String, Integer> valueCounts = new LinkedHashMap<>();
                for (Map<String, Set<String>> parsed : parsedTags) {
                    Set<String> values = parsed.getOrDefault("values", Set.of());
                    for (String value : values) {
                        valueCounts.merge(value, 1, Integer::sum);
                    }
                }
                List<String> duplicates = valueCounts.entrySet().stream()
                        .filter(e -> e.getValue() > 1)
                        .map(Map.Entry::getKey)
                        .sorted()
                        .toList();
                if (!duplicates.isEmpty()) {
                    diagnostics.add(new Diagnostic(
                            Severity.MAYBE_UNSAFE,
                            "BRIDGE-W037",
                            "raw tag " + path + " merges replace=false sources with duplicate values "
                                    + duplicates + ": " + describe(tagFiles)
                    ));
                }
            }
        }
        for (Map.Entry<String, List<DataFile>> entry : recipes.entrySet()) {
            List<DataFile> recipeFiles = entry.getValue();
            if (recipeFiles.size() > 1 || distinctMods(recipeFiles) > 1) {
                diagnostics.add(new Diagnostic(
                        Severity.MAYBE_UNSAFE,
                        "BRIDGE-W032",
                        "raw recipe " + entry.getKey() + " is defined by multiple sources: " + describe(recipeFiles)
                ));
            }
        }
        for (Map.Entry<String, List<DataFile>> entry : trades.entrySet()) {
            if (entry.getValue().size() > 1 || distinctMods(entry.getValue()) > 1) {
                diagnostics.add(new Diagnostic(
                        Severity.MAYBE_UNSAFE,
                        "BRIDGE-W038",
                        "raw trade " + entry.getKey() + " is defined by multiple sources: " + describe(entry.getValue())
                ));
            }
        }
        for (Map.Entry<String, List<DataFile>> entry : lootTables.entrySet()) {
            List<DataFile> lootFiles = entry.getValue();
            if (lootFiles.size() > 1 || distinctMods(lootFiles) > 1) {
                diagnostics.add(new Diagnostic(
                        Severity.MAYBE_UNSAFE,
                        "BRIDGE-W035",
                        "raw loot table " + entry.getKey() + " is defined by multiple sources: "
                                + describe(lootFiles)
                ));
                Set<String> canonicalLoot = new LinkedHashSet<>();
                for (DataFile file : lootFiles) {
                    try {
                        Object parsed = MiniJson.parse(new String(file.bytes(), StandardCharsets.UTF_8));
                        canonicalLoot.add(canonicalLootContent(parsed));
                    } catch (RuntimeException e) {
                        diagnostics.add(new Diagnostic(
                                Severity.MAYBE_UNSAFE,
                                "BRIDGE-W033",
                                "cannot parse raw loot table " + entry.getKey() + " from mod=" + file.modId()
                                        + ": " + e.getMessage()
                        ));
                    }
                }
                if (canonicalLoot.size() > 1) {
                    diagnostics.add(new Diagnostic(
                            Severity.MAYBE_UNSAFE,
                            "BRIDGE-W039",
                            "raw loot table " + entry.getKey()
                                    + " has differing contents across sources: " + describe(lootFiles)
                    ));
                }
            }
        }
        for (Map.Entry<String, List<DataFile>> entry : advancements.entrySet()) {
            if (entry.getValue().size() > 1 || distinctMods(entry.getValue()) > 1) {
                diagnostics.add(new Diagnostic(
                        Severity.MAYBE_UNSAFE,
                        "BRIDGE-W036",
                        "raw advancement " + entry.getKey() + " is defined by multiple sources: "
                                + describe(entry.getValue())
                ));
            }
        }

        Map<String, List<RecipeUse>> byInput = new LinkedHashMap<>();
        Map<String, List<DataFile>> allParsedSources = new LinkedHashMap<>();
        allParsedSources.putAll(recipes);
        allParsedSources.putAll(trades);
        for (Map.Entry<String, List<DataFile>> entry : allParsedSources.entrySet()) {
            for (DataFile file : entry.getValue()) {
                try {
                    Object parsed = MiniJson.parse(new String(file.bytes(), StandardCharsets.UTF_8));
                    if (!(parsed instanceof Map<?, ?> recipe)) {
                        continue;
                    }
                    ParsedRecipe parsedRecipe = parseRecipe(recipe);
                    if (parsedRecipe == null) {
                        continue;
                    }
                    byInput.computeIfAbsent(parsedRecipe.canonicalInputs(), _ -> new ArrayList<>())
                            .add(new RecipeUse(entry.getKey(), file.modId(), parsedRecipe.output()));
                } catch (RuntimeException e) {
                    diagnostics.add(new Diagnostic(
                            Severity.MAYBE_UNSAFE,
                            "BRIDGE-W033",
                            "cannot parse raw recipe " + entry.getKey() + " from mod=" + file.modId()
                                    + ": " + e.getMessage()
                    ));
                }
            }
        }
        for (Map.Entry<String, List<RecipeUse>> entry : byInput.entrySet()) {
            List<RecipeUse> uses = entry.getValue();
            Set<String> outputs = new LinkedHashSet<>();
            for (RecipeUse use : uses) {
                outputs.add(use.output());
            }
            if (uses.size() > 1 && outputs.size() > 1) {
                diagnostics.add(new Diagnostic(
                        Severity.MAYBE_UNSAFE,
                        "BRIDGE-W034",
                        "recipe collision inputs=" + entry.getKey()
                                + " outputs=" + outputs + " recipes=" + describeRecipes(uses)
                ));
            }
        }
        return List.copyOf(diagnostics);
    }

    private static Map<String, Set<String>> parseTagValues(Map<?, ?> map, String path, String modId) {
        Object valuesValue = map.get("values");
        if (!(valuesValue instanceof List<?> values)) {
            return Map.of("values", Set.of());
        }
        Set<String> parsed = new LinkedHashSet<>();
        for (Object raw : values) {
            if (raw instanceof String value) {
                parsed.add(value);
            } else if (raw instanceof Map<?, ?> object && object.get("id") instanceof String id) {
                boolean required = !Boolean.FALSE.equals(object.get("required"));
                parsed.add(required ? id : "?" + id);
            }
        }
        return Map.of("values", parsed);
    }

    private static String canonicalLootContent(Object parsed) {
        return canonicalJson(parsed);
    }

    private static String canonicalJson(Object value) {
        if (value == null) {
            return "null";
        }
        if (value instanceof Map<?, ?> map) {
            TreeMap<String, String> sorted = new TreeMap<>();
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                sorted.put(String.valueOf(entry.getKey()), canonicalJson(entry.getValue()));
            }
            StringBuilder builder = new StringBuilder("{");
            boolean first = true;
            for (Map.Entry<String, String> entry : sorted.entrySet()) {
                if (!first) {
                    builder.append(',');
                }
                first = false;
                builder.append(quote(entry.getKey())).append(':').append(entry.getValue());
            }
            return builder.append('}').toString();
        }
        if (value instanceof List<?> list) {
            List<String> items = new ArrayList<>();
            for (Object item : list) {
                items.add(canonicalJson(item));
            }
            return "[" + String.join(",", items) + "]";
        }
        if (value instanceof String string) {
            return quote(string);
        }
        if (value instanceof Number || value instanceof Boolean) {
            return String.valueOf(value);
        }
        return quote(String.valueOf(value));
    }

    private static String quote(String value) {
        StringBuilder builder = new StringBuilder();
        builder.append('"');
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"' -> builder.append("\\\"");
                case '\\' -> builder.append("\\\\");
                case '\n' -> builder.append("\\n");
                case '\r' -> builder.append("\\r");
                case '\t' -> builder.append("\\t");
                default -> builder.append(c);
            }
        }
        return builder.append('"').toString();
    }

    private record ParsedRecipe(String canonicalInputs, String output) {
    }

    private static ParsedRecipe parseRecipe(Map<?, ?> recipe) {
        Object typeValue = recipe.get("type");
        if (typeValue instanceof String type) {
            if (type.equals("minecraft:crafting_shapeless")) {
                return parseShapeless(recipe);
            }
            if (type.equals("minecraft:crafting_shaped")) {
                return parseShaped(recipe);
            }
            if (type.equals("minecraft:smelting")
                    || type.equals("minecraft:blasting")
                    || type.equals("minecraft:smoking")
                    || type.equals("minecraft:campfire_cooking")) {
                String ingredient = parseIngredient(recipe.get("ingredient"));
                String output = parseOutput(recipe.get("result"));
                if (ingredient == null || output == null) {
                    return null;
                }
                return new ParsedRecipe(type + "|" + ingredient, output);
            }
            if (type.equals("minecraft:stonecutting")) {
                String ingredient = parseIngredient(recipe.get("ingredient"));
                String output = parseOutput(recipe.get("result"));
                if (ingredient == null || output == null) {
                    return null;
                }
                return new ParsedRecipe("stonecutting|" + ingredient, output);
            }
            if (type.equals("minecraft:smithing_transform") || type.equals("minecraft:smithing_trim")
                    || type.equals("minecraft:smithing")) {
                String template = parseIngredient(recipe.get("template"));
                String base = parseIngredient(recipe.get("base"));
                String addition = parseIngredient(recipe.get("addition"));
                if (template == null || base == null || addition == null) {
                    return null;
                }
                String output = parseOutput(recipe.get("result"));
                if (type.equals("minecraft:smithing_trim")) {
                    output = output == null ? "trim" : output;
                }
                if (output == null) {
                    return null;
                }
                return new ParsedRecipe(type + "|" + template + "|" + base + "|" + addition, output);
            }
        }
        String buyA = parseOutput(recipe.get("buying"));
        if (buyA == null) {
            buyA = parseOutput(recipe.get("buy"));
        }
        if (buyA == null && recipe.get("costA") != null) {
            buyA = parseOutput(recipe.get("costA"));
        }
        String sell = parseOutput(recipe.get("sell"));
        if (sell == null) {
            sell = parseOutput(recipe.get("selling"));
        }
        if (sell == null) {
            sell = parseOutput(recipe.get("result"));
        }
        if (buyA != null && sell != null) {
            String buyB = parseOutput(recipe.get("buyingB"));
            if (buyB == null) {
                buyB = parseOutput(recipe.get("buyB"));
            }
            if (buyB == null && recipe.get("costB") != null) {
                buyB = parseOutput(recipe.get("costB"));
            }
            return new ParsedRecipe("trade|" + buyA + (buyB == null ? "" : "+" + buyB), sell);
        }
        return null;
    }

    private static ParsedRecipe parseShapeless(Map<?, ?> recipe) {
        String output = parseOutput(recipe.get("result"));
        if (output == null) {
            return null;
        }
        Object ingredientsValue = recipe.get("ingredients");
        if (!(ingredientsValue instanceof List<?> ingredients)) {
            return null;
        }
        List<String> tokens = new ArrayList<>();
        for (Object raw : ingredients) {
            String token = parseIngredient(raw);
            if (token == null) {
                return null;
            }
            tokens.add(token);
        }
        if (tokens.isEmpty()) {
            return null;
        }
        Collections.sort(tokens);
        return new ParsedRecipe("shapeless|" + String.join(",", tokens), output);
    }

    private static ParsedRecipe parseShaped(Map<?, ?> recipe) {
        String output = parseOutput(recipe.get("result"));
        if (output == null) {
            return null;
        }
        Object patternValue = recipe.get("pattern");
        Object keyValue = recipe.get("key");
        if (!(patternValue instanceof List<?> pattern) || !(keyValue instanceof Map<?, ?> key)) {
            return null;
        }
        Map<Character, String> tokens = new LinkedHashMap<>();
        for (Map.Entry<?, ?> entry : key.entrySet()) {
            if (!(entry.getKey() instanceof String symbol) || symbol.length() != 1) {
                return null;
            }
            String token = parseIngredient(entry.getValue());
            if (token == null) {
                return null;
            }
            tokens.put(symbol.charAt(0), token);
        }
        List<List<String>> grid = new ArrayList<>();
        int width = 0;
        for (Object rowValue : pattern) {
            if (!(rowValue instanceof String row)) {
                return null;
            }
            List<String> cells = new ArrayList<>();
            for (int i = 0; i < row.length(); i++) {
                char symbol = row.charAt(i);
                if (symbol == ' ') {
                    cells.add("");
                } else {
                    String token = tokens.get(symbol);
                    if (token == null) {
                        return null;
                    }
                    cells.add(token);
                }
            }
            width = Math.max(width, cells.size());
            grid.add(cells);
        }
        for (List<String> row : grid) {
            while (row.size() < width) {
                row.add("");
            }
        }
        while (!grid.isEmpty() && GridUtil.isEmptyRow(grid.getFirst())) {
            grid.removeFirst();
        }
        while (!grid.isEmpty() && GridUtil.isEmptyRow(grid.getLast())) {
            grid.removeLast();
        }
        if (grid.isEmpty()) {
            return null;
        }
        while (!grid.isEmpty() && GridUtil.isEmptyColumn(grid, 0)) {
            for (List<String> row : grid) {
                row.removeFirst();
            }
            width--;
        }
        while (!grid.isEmpty() && GridUtil.isEmptyColumn(grid, width - 1)) {
            for (List<String> row : grid) {
                row.removeLast();
            }
            width--;
        }
        List<String> rows = new ArrayList<>();
        for (List<String> row : grid) {
            rows.add(String.join(",", row));
        }
        return new ParsedRecipe("shaped|" + String.join(";", rows), output);
    }

    private static final class GridUtil {
        private GridUtil() {
        }

        private static boolean isEmptyRow(List<String> row) {
            return row.stream().allMatch(String::isEmpty);
        }

        private static boolean isEmptyColumn(List<List<String>> grid, int column) {
            for (List<String> row : grid) {
                if (!row.get(column).isEmpty()) {
                    return false;
                }
            }
            return true;
        }
    }

    private static String parseIngredient(Object raw) {
        if (raw instanceof String string) {
            return string.isBlank() ? null : string;
        }
        if (raw instanceof List<?> alternatives) {
            List<String> tokens = new ArrayList<>();
            for (Object entry : alternatives) {
                String token = parseIngredient(entry);
                if (token == null) {
                    return null;
                }
                tokens.add(token);
            }
            if (tokens.isEmpty()) {
                return null;
            }
            Collections.sort(tokens);
            return "[" + String.join("|", tokens) + "]";
        }
        if (raw instanceof Map<?, ?> object) {
            if (object.get("item") instanceof String item) {
                return item;
            }
            if (object.get("tag") instanceof String tag) {
                return tag.startsWith("#") ? tag : "#" + tag;
            }
            if (object.get("items") instanceof List<?> items) {
                return parseIngredient(items);
            }
            if (object.get("choices") instanceof List<?> choices) {
                return parseIngredient(choices);
            }
        }
        return null;
    }

    private static String parseOutput(Object raw) {
        if (raw instanceof String id) {
            return id + "x1";
        }
        if (raw instanceof Map<?, ?> result) {
            Object idValue = result.get("id");
            if (idValue == null) {
                idValue = result.get("item");
            }
            if (!(idValue instanceof String id) || id.isBlank()) {
                return null;
            }
            int count = 1;
            if (result.get("count") instanceof Number number) {
                if (number instanceof Double || number instanceof Float) {
                    return null;
                }
                count = number.intValue();
            }
            return id + "x" + count;
        }
        return null;
    }

    private static String describeRecipes(List<RecipeUse> uses) {
        List<String> entries = new ArrayList<>();
        for (RecipeUse use : uses) {
            entries.add(use.modId() + ":" + use.recipeId() + "->" + use.output());
        }
        return entries.toString();
    }

    private static int distinctMods(List<DataFile> files) {
        return (int) files.stream().map(DataFile::modId).distinct().count();
    }

    private static String describe(List<DataFile> files) {
        List<String> entries = new ArrayList<>();
        for (DataFile file : files) {
            entries.add(file.modId());
        }
        return entries.toString();
    }
}
