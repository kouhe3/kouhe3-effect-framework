package io.github.kouhe3.effectframework.tools;

import io.github.kouhe3.effectframework.fabric.audit.RawContentAuditor;
import io.github.kouhe3.effectframework.fabric.audit.RawMixinAuditor;
import io.github.kouhe3.effectframework.meta.MiniJson;
import io.github.kouhe3.effectframework.verify.Diagnostic;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/// Standalone raw-audit runner for external Fabric mod jars. Emits a machine-readable JSON
/// summary containing jar hashes, mixin/content counts, diagnostics, and scan durations.
public final class RawAuditCommand {
    private RawAuditCommand() {
    }

    public static void main(String[] args) throws IOException {
        Path output = null;
        List<Path> jars = new ArrayList<>();
        for (int i = 0; i < args.length; i++) {
            if ("--output".equals(args[i])) {
                if (i + 1 >= args.length) {
                    throw new IllegalArgumentException("--output requires a path");
                }
                output = Path.of(args[++i]);
            } else {
                jars.add(Path.of(args[i]));
            }
        }
        if (jars.isEmpty()) {
            throw new IllegalArgumentException(
                    "usage: RawAuditCommand <mod.jar>... [--output <report.json>]");
        }
        String json = MiniJson.write(audit(jars)) + "\n";
        if (output == null) {
            System.out.print(json);
        } else {
            if (output.getParent() != null) {
                Files.createDirectories(output.getParent());
            }
            Files.writeString(output, json, StandardCharsets.UTF_8);
        }
    }

    public static Map<String, Object> audit(List<Path> jarPaths) throws IOException {
        List<Path> sorted = jarPaths.stream()
                .map(path -> path.toAbsolutePath().normalize())
                .sorted()
                .toList();
        List<RawMixinAuditor.MixinClassInput> mixinInputs = new ArrayList<>();
        List<RawContentAuditor.DataFile> contentFiles = new ArrayList<>();
        Set<Diagnostic> contentDiagnostics = new LinkedHashSet<>();
        List<Map<String, Object>> jarSummaries = new ArrayList<>();

        for (Path jarPath : sorted) {
            long startNanos = System.nanoTime();
            if (!Files.isRegularFile(jarPath)) {
                throw new IOException("jar not found: " + jarPath);
            }
            byte[] archiveBytes = Files.readAllBytes(jarPath);
            String fileName = jarPath.getFileName().toString();
            String modId = fileName;
            List<String> missingClasses = new ArrayList<>();
            List<String> configErrors = new ArrayList<>();
            int configCount = 0;
            int classCount = 0;

            try (ZipFile zip = new ZipFile(jarPath.toFile())) {
                Map<?, ?> fabricMetadata = readFabricMetadata(zip);
                String metadataId = stringValue(fabricMetadata == null ? null : fabricMetadata.get("id"));
                if (!metadataId.isBlank()) {
                    modId = metadataId;
                }
                Set<String> configNames = mixinConfigNames(zip, fabricMetadata);
                Set<String> classNames = new LinkedHashSet<>();
                for (String configName : configNames) {
                    ZipEntry configEntry = zip.getEntry(configName);
                    if (configEntry == null) {
                        configErrors.add("missing mixin config: " + configName);
                        continue;
                    }
                    configCount++;
                    String configJson;
                    try (InputStream input = zip.getInputStream(configEntry)) {
                        configJson = new String(input.readAllBytes(), StandardCharsets.UTF_8);
                    }
                    try {
                        classNames.addAll(RawMixinAuditor.parseMixinConfigClassNames(configJson, true));
                    } catch (IllegalArgumentException error) {
                        configErrors.add(configName + ": " + error.getMessage());
                    }
                }
                for (String className : classNames) {
                    ZipEntry classEntry = zip.getEntry(className.replace('.', '/') + ".class");
                    if (classEntry == null) {
                        missingClasses.add(className);
                        continue;
                    }
                    byte[] classBytes;
                    try (InputStream input = zip.getInputStream(classEntry)) {
                        classBytes = input.readAllBytes();
                    }
                    mixinInputs.add(new RawMixinAuditor.MixinClassInput(modId, className, classBytes));
                    classCount++;
                }
            }

            RawContentAuditor.ArchiveScan contentScan =
                    RawContentAuditor.scanArchive(modId, fileName, archiveBytes);
            contentFiles.addAll(contentScan.files());
            contentDiagnostics.addAll(contentScan.diagnostics());
            long elapsedNanos = System.nanoTime() - startNanos;

            Map<String, Object> mixinSummary = new LinkedHashMap<>();
            mixinSummary.put("configs", configCount);
            mixinSummary.put("classes", classCount);
            mixinSummary.put("missingClasses", missingClasses);
            mixinSummary.put("configErrors", configErrors);

            Map<String, Object> jarSummary = new LinkedHashMap<>();
            jarSummary.put("file", fileName);
            jarSummary.put("modId", modId);
            jarSummary.put("sha256", sha256(archiveBytes));
            jarSummary.put("bytes", archiveBytes.length);
            jarSummary.put("mixins", mixinSummary);
            jarSummary.put("contentFiles", contentScan.files().size());
            jarSummary.put("scanMillis", elapsedNanos / 1_000_000L);
            jarSummaries.add(jarSummary);
        }

        List<Diagnostic> mixinDiagnostics = RawMixinAuditor.audit(mixinInputs);
        contentDiagnostics.addAll(RawContentAuditor.audit(contentFiles));

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("jars", jarSummaries);
        result.put("mixinDiagnostics", diagnosticsToJson(mixinDiagnostics));
        result.put("contentDiagnostics", diagnosticsToJson(List.copyOf(contentDiagnostics)));
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("jars", jarSummaries.size());
        summary.put("mixinInputs", mixinInputs.size());
        summary.put("contentFiles", contentFiles.size());
        summary.put("mixinDiagnostics", mixinDiagnostics.size());
        summary.put("contentDiagnostics", contentDiagnostics.size());
        result.put("summary", summary);
        return result;
    }

    private static Map<?, ?> readFabricMetadata(ZipFile zip) throws IOException {
        ZipEntry entry = zip.getEntry("fabric.mod.json");
        if (entry == null) {
            return null;
        }
        try (InputStream input = zip.getInputStream(entry)) {
            Object parsed = MiniJson.parse(new String(input.readAllBytes(), StandardCharsets.UTF_8));
            return parsed instanceof Map<?, ?> map ? map : null;
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    private static Set<String> mixinConfigNames(ZipFile zip, Map<?, ?> metadata) {
        Set<String> names = new LinkedHashSet<>();
        if (metadata != null && metadata.get("mixins") instanceof List<?> mixins) {
            for (Object entry : mixins) {
                if (entry instanceof String name) {
                    names.add(name);
                } else if (entry instanceof Map<?, ?> map) {
                    String config = stringValue(map.get("config"));
                    if (!config.isBlank()) {
                        names.add(config);
                    }
                }
            }
        }
        if (names.isEmpty()) {
            zip.stream()
                    .map(ZipEntry::getName)
                    .filter(name -> name.endsWith(".json") && name.toLowerCase().contains("mixin"))
                    .forEach(names::add);
        }
        return names;
    }

    private static String stringValue(Object value) {
        return value instanceof String text ? text : "";
    }

    private static List<Map<String, Object>> diagnosticsToJson(List<Diagnostic> diagnostics) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Diagnostic diagnostic : diagnostics) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("severity", diagnostic.severity().name());
            item.put("code", diagnostic.code());
            item.put("message", diagnostic.message());
            out.add(item);
        }
        return out;
    }

    private static String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException error) {
            throw new IllegalStateException("SHA-256 unavailable", error);
        }
    }
}
