package io.github.kouhe3.effectframework.verify;

import java.util.Objects;

public record Diagnostic(Severity severity, String code, String message) {
    public Diagnostic {
        Objects.requireNonNull(severity, "severity");
        Objects.requireNonNull(code, "code");
        Objects.requireNonNull(message, "message");
    }

    public String format() {
        return "[" + code + "] " + severity.label() + ": " + message;
    }
}
