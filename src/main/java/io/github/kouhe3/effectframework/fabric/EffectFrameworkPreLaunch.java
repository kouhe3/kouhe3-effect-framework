package io.github.kouhe3.effectframework.fabric;

import io.github.kouhe3.effectframework.EffectFrameworkMod;
import io.github.kouhe3.effectframework.fabric.audit.MiniJson;
import io.github.kouhe3.effectframework.fabric.audit.RawContentAuditor;
import io.github.kouhe3.effectframework.fabric.audit.RawMixinAuditor;
import io.github.kouhe3.effectframework.meta.ContentDescriptor;
import io.github.kouhe3.effectframework.meta.ContentPaths;
import io.github.kouhe3.effectframework.meta.ProviderDescriptor;
import io.github.kouhe3.effectframework.runtime.ContentRegistry;
import io.github.kouhe3.effectframework.verify.ContentVerifier;
import io.github.kouhe3.effectframework.runtime.BridgeRuntime;
import io.github.kouhe3.effectframework.verify.Diagnostic;
import io.github.kouhe3.effectframework.verify.FrameworkVerifier;
import io.github.kouhe3.effectframework.verify.ProviderEntry;
import io.github.kouhe3.effectframework.verify.RawContentScanner;
import io.github.kouhe3.effectframework.verify.Severity;
import io.github.kouhe3.effectframework.verify.VerificationResult;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import net.fabricmc.api.EnvType;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.entrypoint.PreLaunchEntrypoint;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class EffectFrameworkPreLaunch implements PreLaunchEntrypoint {
    public static final String METADATA_PATH = "META-INF/bridge/providers.jsonl";
    public static final String CONTENT_METADATA_PATH = "META-INF/bridge/content.jsonl";
    private static final Logger LOGGER = LoggerFactory.getLogger("kouhe3_effect_framework");

    @Override
    public void onPreLaunch() {
        List<ProviderEntry> entries = new ArrayList<>();
        List<ContentVerifier.ContentEntry> contentEntries = new ArrayList<>();
        List<Diagnostic> loadDiagnostics = new ArrayList<>();
        List<RawMixinAuditor.MixinClassInput> rawMixins = new ArrayList<>();
        List<RawContentAuditor.DataFile> rawContent = new ArrayList<>();
        List<RawContentScanner.RawContentRef> rawContentRefs = new ArrayList<>();
        List<ModContainer> mods = new ArrayList<>();
        Set<String> modsWithProviders = new LinkedHashSet<>();
        boolean includeClientMixins = FabricLoader.getInstance().getEnvironmentType() == EnvType.CLIENT;

        for (ModContainer mod : FabricLoader.getInstance().getAllMods()) {
            mods.add(mod);
            String modId = mod.getMetadata().getId();
            if (!modId.equals(EffectFrameworkMod.MOD_ID)) {
                collectRawMixins(mod, modId, includeClientMixins, rawMixins, loadDiagnostics);
                if (!modId.equals("minecraft") && !modId.equals("java") && !modId.equals("fabricloader")) {
                    collectRawContent(mod, modId, rawContent, loadDiagnostics);
                    rawContentRefs.addAll(collectRawContentIds(mod, modId));
                }
            }
            byte[] contentBytes = readModResource(mod, CONTENT_METADATA_PATH);
            if (contentBytes != null) {
                String contentMetadata = new String(contentBytes, StandardCharsets.UTF_8);
                String[] lines = contentMetadata.split("\n", -1);
                for (int i = 0; i < lines.length; i++) {
                    String line = lines[i].strip();
                    if (line.isEmpty()) {
                        continue;
                    }
                    try {
                        contentEntries.add(new ContentVerifier.ContentEntry(
                                modId, ContentDescriptor.parseJsonLine(line)));
                    } catch (IllegalArgumentException e) {
                        loadDiagnostics.add(new Diagnostic(
                                Severity.WILL_PANIC,
                                "BRIDGE-E031",
                                "mod=" + modId + " malformed " + CONTENT_METADATA_PATH
                                        + " line " + (i + 1) + ": " + e.getMessage()
                        ));
                    }
                }
            }
            byte[] metadataBytes = readModResource(mod, METADATA_PATH);
            if (metadataBytes == null) {
                continue;
            }
            String metadata = new String(metadataBytes, StandardCharsets.UTF_8);
            String[] lines = metadata.split("\n", -1);
            for (int i = 0; i < lines.length; i++) {
                String line = lines[i].strip();
                if (line.isEmpty()) {
                    continue;
                }
                ProviderDescriptor descriptor;
                try {
                    descriptor = ProviderDescriptor.parseJsonLine(line);
                } catch (IllegalArgumentException e) {
                    loadDiagnostics.add(new Diagnostic(
                            Severity.WILL_PANIC,
                            "BRIDGE-E030",
                            "mod=" + modId + " malformed " + METADATA_PATH + " line " + (i + 1) + ": " + e.getMessage()
                    ));
                    continue;
                }
                String classResource = descriptor.className().replace('.', '/') + ".class";
                byte[] classBytes = readModResource(mod, classResource);
                if (classBytes == null) {
                    classBytes = readClasspathResource(classResource);
                }
                entries.add(new ProviderEntry(modId, descriptor, classBytes));
                modsWithProviders.add(modId);
            }
        }

        VerificationResult verified = FrameworkVerifier.verify(entries);
        VerificationResult verifiedContent = ContentVerifier.verify(contentEntries, rawContentRefs);
        List<Diagnostic> all = new ArrayList<>(loadDiagnostics);
        all.addAll(verifyContentResources(contentEntries, mods));
        all.addAll(verified.diagnostics());
        all.addAll(verifiedContent.diagnostics());
        all.addAll(RawMixinAuditor.audit(rawMixins));
        all.addAll(RawContentAuditor.audit(rawContent));
        VerificationResult combined = new VerificationResult(all);

        for (Diagnostic diagnostic : combined.diagnostics()) {
            if (diagnostic.severity() == Severity.MAYBE_UNSAFE) {
                LOGGER.warn(diagnostic.format());
            }
        }
        if (combined.hasWillPanic()) {
            throw new IllegalStateException(
                    "kouhe3 effect framework pre-launch verification failed:\n" + combined.report());
        }

        List<ProviderDescriptor> descriptors = entries.stream().map(ProviderEntry::descriptor).toList();
        BridgeRuntime.setDescriptors(descriptors);
        ContentRegistry.setDescriptors(contentEntries.stream().map(ContentVerifier.ContentEntry::descriptor).toList());
        LOGGER.info("kouhe3 effect framework verified {} provider(s) from {} mod(s)",
                descriptors.size(), modsWithProviders.size());
        LOGGER.info("kouhe3 effect framework verified {} declared content item(s)", contentEntries.size());
    }

    private static void collectRawMixins(
            ModContainer mod,
            String modId,
            boolean includeClient,
            List<RawMixinAuditor.MixinClassInput> out,
            List<Diagnostic> diagnostics
    ) {
        byte[] modJsonBytes = readModResource(mod, "fabric.mod.json");
        if (modJsonBytes == null) {
            return;
        }
        List<String> configNames;
        try {
            configNames = mixinConfigNamesFromJson(new String(modJsonBytes, StandardCharsets.UTF_8));
        } catch (RuntimeException e) {
            diagnostics.add(new Diagnostic(
                    Severity.MAYBE_UNSAFE,
                    "BRIDGE-W012",
                    "mod=" + modId + " cannot parse fabric.mod.json: " + e.getMessage()
            ));
            return;
        }
        for (String configName : configNames) {
            byte[] configBytes = readModResource(mod, configName);
            if (configBytes == null) {
                continue;
            }
            List<String> classNames;
            try {
                classNames = RawMixinAuditor.parseMixinConfigClassNames(
                        new String(configBytes, StandardCharsets.UTF_8), includeClient);
            } catch (RuntimeException e) {
                diagnostics.add(new Diagnostic(
                        Severity.MAYBE_UNSAFE,
                        "BRIDGE-W012",
                        "mod=" + modId + " cannot parse mixin config " + configName + ": " + e.getMessage()
                ));
                continue;
            }
            for (String className : classNames) {
                byte[] classBytes = readModResource(mod, className.replace('.', '/') + ".class");
                if (classBytes == null) {
                    diagnostics.add(new Diagnostic(
                            Severity.MAYBE_UNSAFE,
                            "BRIDGE-W013",
                            "mod=" + modId + " cannot read raw mixin class " + className
                    ));
                    continue;
                }
                out.add(new RawMixinAuditor.MixinClassInput(modId, className, classBytes));
            }
        }
    }

    private static List<String> mixinConfigNamesFromJson(String json) {
        Object root = MiniJson.parse(json);
        if (!(root instanceof java.util.Map<?, ?> map)) {
            return List.of();
        }
        Object mixins = map.get("mixins");
        if (mixins == null) {
            return List.of();
        }
        if (mixins instanceof String s) {
            return List.of(s);
        }
        if (!(mixins instanceof List<?> list)) {
            throw new IllegalArgumentException("fabric.mod.json mixins must be an array or string");
        }
        List<String> names = new ArrayList<>();
        for (Object entry : list) {
            if (entry instanceof String s) {
                names.add(s);
            } else if (entry instanceof java.util.Map<?, ?> object) {
                Object config = object.get("config");
                if (config instanceof String s) {
                    names.add(s);
                }
            }
        }
        return names;
    }

    private static void collectRawContent(
            ModContainer mod,
            String modId,
            List<RawContentAuditor.DataFile> out,
            List<Diagnostic> diagnostics
    ) {
        Optional<Path> dataRoot = mod.findPath("data");
        if (dataRoot.isPresent()) {
            Path root = dataRoot.get();
            try (var paths = Files.walk(root)) {
                paths.filter(Files::isRegularFile).forEach(path -> {
                    String relative = root.relativize(path).toString().replace('\\', '/');
                    if (!relative.endsWith(".json")) {
                        return;
                    }
                    try {
                        out.add(new RawContentAuditor.DataFile(
                                modId,
                                "data/" + relative,
                                Files.readAllBytes(path)
                        ));
                    } catch (IOException _) {
                        // Best-effort audit only; unreadable data files are skipped.
                    }
                });
            } catch (IOException | RuntimeException _) {
                // Some mod roots may not expose a walkable data directory.
            }
        }
        Optional<Path> datapacksRoot = mod.findPath("datapacks");
        if (datapacksRoot.isPresent()) {
            Path root = datapacksRoot.get();
            try (var paths = Files.walk(root)) {
                paths.filter(Files::isRegularFile).forEach(path -> {
                    String relative = root.relativize(path).toString().replace('\\', '/');
                    try {
                        if (relative.endsWith(".json")) {
                            String normalized = normalizeDatapackJson(relative);
                            if (normalized != null) {
                                out.add(new RawContentAuditor.DataFile(modId, normalized, Files.readAllBytes(path)));
                            }
                        } else if (relative.endsWith(".zip") || relative.endsWith(".jar")) {
                            RawContentAuditor.ArchiveScan scan = RawContentAuditor.scanArchive(
                                    modId, "datapacks/" + relative, Files.readAllBytes(path));
                            out.addAll(scan.files());
                            diagnostics.addAll(scan.diagnostics());
                        }
                    } catch (IOException | RuntimeException _) {
                        // Best-effort nested archive audit.
                    }
                });
            } catch (IOException | RuntimeException _) {
                // Ignore non-walkable datapack roots.
            }
        }
        for (Path rootPath : mod.getRootPaths()) {
            if (!Files.isRegularFile(rootPath)) {
                continue;
            }
            try {
                byte[] archiveBytes = Files.readAllBytes(rootPath);
                scanRootArchive(modId, archiveBytes, out, diagnostics);
            } catch (IOException | RuntimeException _) {
                // Best-effort archive scan.
            }
        }
    }

    private static void scanRootArchive(
            String modId,
            byte[] archiveBytes,
            List<RawContentAuditor.DataFile> out,
            List<Diagnostic> diagnostics
    ) {
        try (ZipInputStream zip = new ZipInputStream(new java.io.ByteArrayInputStream(archiveBytes))) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                if (entry.isDirectory()) {
                    continue;
                }
                String name = entry.getName().replace('\\', '/');
                if (name.endsWith(".json") && name.startsWith("datapacks/")) {
                    String normalized = normalizeDatapackJson(name);
                    if (normalized != null) {
                        out.add(new RawContentAuditor.DataFile(modId, normalized, zip.readAllBytes()));
                    }
                } else if (name.endsWith(".jar") || name.endsWith(".zip")) {
                    RawContentAuditor.ArchiveScan scan = RawContentAuditor.scanArchive(
                            modId, name, zip.readAllBytes());
                    out.addAll(scan.files());
                    diagnostics.addAll(scan.diagnostics());
                }
            }
        } catch (IOException | RuntimeException error) {
            diagnostics.add(new Diagnostic(
                    Severity.MAYBE_UNSAFE,
                    "BRIDGE-W033",
                    "mod=" + modId + " cannot inspect nested archives: " + error
            ));
        }
    }

    private static String normalizeDatapackJson(String relative) {
        String normalized = relative;
        if (normalized.startsWith("datapacks/")) {
            int secondSlash = normalized.indexOf('/', "datapacks/".length());
            if (secondSlash < 0) {
                return null;
            }
            normalized = normalized.substring(secondSlash + 1);
        } else if (normalized.startsWith("data/")) {
            return normalized;
        } else {
            int dataIndex = normalized.indexOf("/data/");
            if (dataIndex < 0) {
                return null;
            }
            normalized = normalized.substring(dataIndex + 1);
        }
        return normalized.startsWith("data/") && normalized.endsWith(".json") ? normalized : null;
    }

    private static List<RawContentScanner.RawContentRef> collectRawContentIds(ModContainer mod, String modId) {
        List<String> paths = new ArrayList<>();
        collectResourcePaths(mod, "assets", paths);
        collectResourcePaths(mod, "data", paths);
        return RawContentScanner.scan(modId, paths);
    }

    private static void collectResourcePaths(ModContainer mod, String rootName, List<String> out) {
        Optional<Path> rootOpt = mod.findPath(rootName);
        if (rootOpt.isEmpty()) {
            return;
        }
        Path root = rootOpt.get();
        try (var paths = Files.walk(root)) {
            paths.filter(Files::isRegularFile).forEach(path -> {
                String relative = root.relativize(path).toString().replace('\\', '/');
                if (relative.endsWith(".json")) {
                    out.add(rootName + "/" + relative);
                }
            });
        } catch (IOException | RuntimeException _) {
            // Best-effort raw content detection.
        }
    }

    private static List<Diagnostic> verifyContentResources(
            List<ContentVerifier.ContentEntry> entries,
            List<ModContainer> mods
    ) {
        Map<String, ModContainer> byId = new HashMap<>();
        for (ModContainer mod : mods) {
            byId.put(mod.getMetadata().getId(), mod);
        }
        List<Diagnostic> diagnostics = new ArrayList<>();
        for (ContentVerifier.ContentEntry entry : entries) {
            ModContainer mod = byId.get(entry.modId());
            if (mod == null) {
                continue;
            }
            for (String path : ContentPaths.expectedResources(entry.descriptor())) {
                boolean exists = false;
                try {
                    Optional<Path> found = mod.findPath(path);
                    exists = found.isPresent() && Files.isRegularFile(found.get());
                } catch (RuntimeException _) {
                    // Fall back to the classpath below.
                }
                if (!exists) {
                    exists = readClasspathResource(path) != null;
                }
                if (!exists) {
                    diagnostics.add(new Diagnostic(
                            Severity.WILL_PANIC,
                            "BRIDGE-E085",
                            "mod=" + entry.modId() + " declared content " + entry.descriptor().id()
                                    + " is missing generated resource " + path
                    ));
                }
            }
        }
        return diagnostics;
    }

    private static byte[] readModResource(ModContainer mod, String path) {
        try {
            Optional<Path> found = mod.findPath(path);
            if (found.isPresent() && Files.isRegularFile(found.get())) {
                return Files.readAllBytes(found.get());
            }
        } catch (IOException | RuntimeException e) {
            LOGGER.warn("failed to read {} from mod {}: {}", path, mod.getMetadata().getId(), e.toString());
            return null;
        }
        return null;
    }

    private static byte[] readClasspathResource(String path) {
        try (InputStream in = EffectFrameworkPreLaunch.class.getClassLoader().getResourceAsStream(path)) {
            return in == null ? null : in.readAllBytes();
        } catch (IOException e) {
            LOGGER.warn("failed to read {} from classpath: {}", path, e.toString());
            return null;
        }
    }
}
