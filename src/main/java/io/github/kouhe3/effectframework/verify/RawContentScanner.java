package io.github.kouhe3.effectframework.verify;

import io.github.kouhe3.effectframework.api.ContentType;
import module java.base;

/// Extracts high-confidence raw content ids from resource paths of mods that bypass @Declares.
public final class RawContentScanner {
    public record RawContentRef(String modId, ContentType type, String id, String sourcePath) {
        public RawContentRef {
            if (modId == null || modId.isBlank()) {
                throw new IllegalArgumentException("modId must not be blank");
            }
            if (type == null || id == null || sourcePath == null) {
                throw new IllegalArgumentException("raw content ref fields must not be null");
            }
        }
    }

    private RawContentScanner() {
    }

    public static List<RawContentRef> scan(String modId, Collection<String> resourcePaths) {
        LinkedHashMap<String, RawContentRef> found = new LinkedHashMap<>();
        for (String rawPath : resourcePaths) {
            if (rawPath == null) {
                continue;
            }
            String path = rawPath.replace('\\', '/');
            while (path.startsWith("/")) {
                path = path.substring(1);
            }
            RawContentRef ref = classify(modId, path);
            if (ref != null) {
                found.putIfAbsent(ref.type().name() + "|" + ref.id(), ref);
            }
        }
        return List.copyOf(found.values());
    }

    private static RawContentRef classify(String modId, String path) {
        String[] parts = path.split("/", 4);
        if (parts.length < 4) {
            return null;
        }
        String namespace = parts[1];
        String kind = parts[2];
        String rest = parts[3];
        if (namespace.isBlank()) {
            return null;
        }
        if (path.startsWith("assets/")) {
            if ((kind.equals("blockstates") && rest.endsWith(".json"))
                    || (kind.equals("models") && rest.startsWith("block/") && rest.endsWith(".json"))) {
                String content = stripPrefixAndSuffix(kind, rest, "block/", ".json");
                return content == null ? null : new RawContentRef(modId, ContentType.BLOCK,
                        namespace + ":" + content, path);
            }
            if ((kind.equals("items") && rest.endsWith(".json"))
                    || (kind.equals("models") && rest.startsWith("item/") && rest.endsWith(".json"))) {
                String content = stripPrefixAndSuffix(kind, rest, "item/", ".json");
                return content == null ? null : new RawContentRef(modId, ContentType.ITEM,
                        namespace + ":" + content, path);
            }
            return null;
        }
        if (path.startsWith("data/")) {
            if ((kind.equals("loot_table") || kind.equals("loot_tables"))
                    && rest.startsWith("blocks/") && rest.endsWith(".json")) {
                String content = rest.substring("blocks/".length(), rest.length() - ".json".length());
                return content.isBlank() ? null : new RawContentRef(modId, ContentType.BLOCK,
                        namespace + ":" + content, path);
            }
        }
        return null;
    }

    private static String stripPrefixAndSuffix(String kind, String rest, String prefix, String suffix) {
        if (kind.equals("blockstates") || kind.equals("items")) {
            if (!rest.endsWith(suffix)) {
                return null;
            }
            String content = rest.substring(0, rest.length() - suffix.length());
            return content.isBlank() ? null : content;
        }
        if (!rest.startsWith(prefix) || !rest.endsWith(suffix)) {
            return null;
        }
        String content = rest.substring(prefix.length(), rest.length() - suffix.length());
        return content.isBlank() ? null : content;
    }
}
