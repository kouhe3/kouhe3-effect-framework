package io.github.kouhe3.effectframework.verify;

public enum Severity {
    WILL_PANIC("WILL PANIC"),
    MAYBE_UNSAFE("MAYBE UNSAFE"),
    INFO("INFO");

    private final String label;

    Severity(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
