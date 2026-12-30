package io.github.kouhe3.effectframework.verify;

import io.github.kouhe3.effectframework.api.SlotMode;
import io.github.kouhe3.effectframework.meta.ContractKeys;
import io.github.kouhe3.effectframework.meta.ProviderDescriptor;
import module java.base;

public final class FrameworkVerifier {
    private FrameworkVerifier() {
    }

    public static VerificationResult verify(List<ProviderEntry> entries) {
        List<Diagnostic> diagnostics = new ArrayList<>();
        Map<TargetKey, List<ProviderEntry>> groups = new LinkedHashMap<>();
        for (ProviderEntry entry : entries) {
            ProviderDescriptor descriptor = entry.descriptor();
            groups.computeIfAbsent(new TargetKey(descriptor.slot(), descriptor.target()),
                    _ -> new ArrayList<>()).add(entry);
        }

        for (Map.Entry<TargetKey, List<ProviderEntry>> group : groups.entrySet()) {
            TargetKey key = group.getKey();
            List<ProviderEntry> exclusive = group.getValue().stream()
                    .filter(e -> e.descriptor().mode() == SlotMode.EXCLUSIVE)
                    .toList();
            List<ProviderEntry> fold = group.getValue().stream()
                    .filter(e -> e.descriptor().mode() == SlotMode.FOLD)
                    .toList();
            List<ProviderEntry> chain = group.getValue().stream()
                    .filter(e -> e.descriptor().mode() == SlotMode.CHAIN)
                    .toList();
            if (exclusive.size() > 1) {
                diagnostics.add(new Diagnostic(
                        Severity.WILL_PANIC,
                        "BRIDGE-E040",
                        "slot=" + key.slot() + " target=" + key.target() + " has " + exclusive.size()
                                + " EXCLUSIVE providers: " + describeAll(exclusive)
                ));
            }
            if (!exclusive.isEmpty() && !fold.isEmpty()) {
                diagnostics.add(new Diagnostic(
                        Severity.WILL_PANIC,
                        "BRIDGE-E041",
                        "slot=" + key.slot() + " target=" + key.target()
                                + " EXCLUSIVE provider " + describeAll(exclusive)
                                + " cannot coexist with FOLD providers " + describeAll(fold)
                ));
            }
            if (!chain.isEmpty() && (!exclusive.isEmpty() || !fold.isEmpty())) {
                diagnostics.add(new Diagnostic(
                        Severity.WILL_PANIC,
                        "BRIDGE-E042",
                        "slot=" + key.slot() + " target=" + key.target()
                                + " CHAIN providers " + describeAll(chain)
                                + " cannot coexist with EXCLUSIVE/FOLD providers "
                                + describeAll(exclusive) + (fold.isEmpty() ? "" : ", " + describeAll(fold))
                ));
            }
            if (!chain.isEmpty()) {
                Set<Integer> seenOrders = new HashSet<>();
                for (ProviderEntry entry : chain) {
                    int order = entry.descriptor().order();
                    String provider = entry.modId() + "(" + entry.descriptor().className() + ")";
                    if (order == ProviderDescriptor.UNSPECIFIED_ORDER) {
                        diagnostics.add(new Diagnostic(
                                Severity.WILL_PANIC,
                                "BRIDGE-E043",
                                "slot=" + key.slot() + " target=" + key.target()
                                        + " CHAIN provider " + provider + " has no explicit order"
                        ));
                    } else if (!seenOrders.add(order)) {
                        diagnostics.add(new Diagnostic(
                                Severity.WILL_PANIC,
                                "BRIDGE-E044",
                                "slot=" + key.slot() + " target=" + key.target()
                                        + " CHAIN providers share order=" + order + ": " + describeAll(chain)
                        ));
                    }
                }
            }
        }

        Map<String, List<ProviderEntry>> providersByContract = new LinkedHashMap<>();
        Map<String, List<ProviderEntry>> forbiddersByContract = new LinkedHashMap<>();
        Map<TargetKey, Set<String>> providedInGroup = new HashMap<>();
        Map<TargetKey, Set<String>> neededInGroup = new HashMap<>();
        Map<String, List<TargetKey>> providedGroups = new LinkedHashMap<>();
        List<NormalizedProvider> normalized = new ArrayList<>();
        for (ProviderEntry entry : entries) {
            ProviderDescriptor descriptor = entry.descriptor();
            String provider = entry.modId() + "(" + descriptor.className() + ")";
            TargetKey group = new TargetKey(descriptor.slot(), descriptor.target());
            List<String> needs = normalizeContracts(provider, "needs", descriptor.needs(), descriptor, diagnostics);
            List<String> provides = normalizeContracts(provider, "provides", descriptor.provides(), descriptor, diagnostics);
            List<String> forbids = normalizeContracts(provider, "forbids", descriptor.forbids(), descriptor, diagnostics);
            normalized.add(new NormalizedProvider(entry, group, needs, provides, forbids));
            for (String contract : needs) {
                neededInGroup.computeIfAbsent(group, _ -> new LinkedHashSet<>()).add(contract);
                if (forbids.contains(contract)) {
                    diagnostics.add(new Diagnostic(
                            Severity.WILL_PANIC,
                            "BRIDGE-E063",
                            "provider " + provider + " both needs and forbids contract " + contract
                    ));
                }
            }
            for (String contract : provides) {
                providersByContract.computeIfAbsent(contract, _ -> new ArrayList<>()).add(entry);
                providedInGroup.computeIfAbsent(group, _ -> new LinkedHashSet<>()).add(contract);
                providedGroups.computeIfAbsent(contract, _ -> new ArrayList<>()).add(group);
            }
            for (String contract : forbids) {
                forbiddersByContract.computeIfAbsent(contract, _ -> new ArrayList<>()).add(entry);
            }
        }
        for (NormalizedProvider provider : normalized) {
            String label = provider.entry().modId() + "(" + provider.entry().descriptor().className() + ")";
            for (String contract : provider.needs()) {
                if (!providersByContract.containsKey(contract)) {
                    diagnostics.add(new Diagnostic(
                            Severity.WILL_PANIC,
                            "BRIDGE-E060",
                            "provider " + label + " needs contract " + contract
                                    + " but no provider offers it"
                    ));
                    continue;
                }
                boolean availableInGroup = providedInGroup
                        .getOrDefault(provider.group(), Set.of())
                        .contains(contract);
                if (!availableInGroup) {
                    diagnostics.add(new Diagnostic(
                            Severity.WILL_PANIC,
                            "BRIDGE-E074",
                            "provider " + label + " needs contract " + contract
                                    + " but it is only provided in another slot/target group;"
                                    + " contracts are resolved per slot+target dispatch group"
                    ));
                }
            }
        }
        for (Map.Entry<String, List<ProviderEntry>> forbidden : forbiddersByContract.entrySet()) {
            String contract = forbidden.getKey();
            List<ProviderEntry> offering = providersByContract.get(contract);
            if (offering != null && !offering.isEmpty()) {
                diagnostics.add(new Diagnostic(
                        Severity.WILL_PANIC,
                        "BRIDGE-E061",
                        "contract " + contract + " is forbidden by " + describeAll(forbidden.getValue())
                                + " but provided by " + describeAll(offering)
                ));
            }
        }
        for (Map.Entry<String, List<ProviderEntry>> provided : providersByContract.entrySet()) {
            List<ProviderEntry> offering = provided.getValue();
            if (offering.size() > 1) {
                boolean crossGroup = providedGroups.getOrDefault(provided.getKey(), List.of()).stream()
                        .distinct().count() > 1;
                diagnostics.add(new Diagnostic(
                        Severity.MAYBE_UNSAFE,
                        "BRIDGE-W023",
                        "contract " + provided.getKey() + " is provided by multiple providers: "
                                + describeAll(offering)
                                + (crossGroup ? " (duplicate spans multiple slot/target groups)" : "")
                ));
            }
        }

        for (ProviderEntry entry : entries) {
            ProviderDescriptor descriptor = entry.descriptor();
            String provider = entry.modId() + ":" + descriptor.className();
            byte[] classBytes = entry.classBytes();
            if (classBytes == null) {
                diagnostics.add(new Diagnostic(
                        Severity.MAYBE_UNSAFE,
                        "BRIDGE-W010",
                        "cannot read class bytes for slot=" + descriptor.slot() + " target=" + descriptor.target()
                                + " provider=" + provider
                ));
                continue;
            }
            List<PurityScanner.Violation> violations;
            try {
                violations = PurityScanner.scan(classBytes);
            } catch (RuntimeException e) {
                diagnostics.add(new Diagnostic(
                        Severity.MAYBE_UNSAFE,
                        "BRIDGE-W011",
                        "cannot inspect class bytes for provider=" + provider + ": " + e
                ));
                continue;
            }
            for (PurityScanner.Violation violation : violations) {
                diagnostics.add(new Diagnostic(
                        Severity.WILL_PANIC,
                        "BRIDGE-E020",
                        "slot=" + descriptor.slot() + " target=" + descriptor.target() + " provider=" + provider
                                + " " + violation.location() + " references forbidden type " + violation.reference()
                ));
            }
        }

        return new VerificationResult(diagnostics);
    }

    private static List<String> normalizeContracts(
            String provider,
            String field,
            List<String> contracts,
            ProviderDescriptor descriptor,
            List<Diagnostic> diagnostics
    ) {
        List<String> result = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (String contract : contracts) {
            String canonical;
            try {
                canonical = ContractKeys.canonical(contract, descriptor.scope(), descriptor.version());
            } catch (RuntimeException _) {
                diagnostics.add(new Diagnostic(
                        Severity.WILL_PANIC,
                        "BRIDGE-E062",
                        "provider " + provider + " has invalid contract key in " + field + ": " + contract
                ));
                continue;
            }
            if (!seen.add(canonical)) {
                diagnostics.add(new Diagnostic(
                        Severity.WILL_PANIC,
                        "BRIDGE-E064",
                        "provider " + provider + " repeats contract " + canonical + " in " + field
                ));
                continue;
            }
            result.add(canonical);
        }
        return result;
    }

    private static String describeAll(List<ProviderEntry> entries) {
        return entries.stream()
                .map(e -> e.modId() + "(" + e.descriptor().className() + ")")
                .collect(Collectors.joining(", "));
    }

    private record TargetKey(String slot, String target) {
    }

    private record NormalizedProvider(
            ProviderEntry entry,
            TargetKey group,
            List<String> needs,
            List<String> provides,
            List<String> forbids
    ) {
    }
}
