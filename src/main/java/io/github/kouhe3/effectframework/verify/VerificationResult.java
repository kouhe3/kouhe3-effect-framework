package io.github.kouhe3.effectframework.verify;

import java.util.List;
import java.util.stream.Collectors;

public final class VerificationResult {
    private final List<Diagnostic> diagnostics;

    public VerificationResult(List<Diagnostic> diagnostics) {
        this.diagnostics = List.copyOf(diagnostics);
    }

    public List<Diagnostic> diagnostics() {
        return diagnostics;
    }

    public boolean hasWillPanic() {
        return diagnostics.stream().anyMatch(d -> d.severity() == Severity.WILL_PANIC);
    }

    public String report() {
        if (diagnostics.isEmpty()) {
            return "(no diagnostics)";
        }
        return diagnostics.stream().map(Diagnostic::format).collect(Collectors.joining(System.lineSeparator()));
    }
}
