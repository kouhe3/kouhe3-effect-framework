package io.github.kouhe3.effectframework.verify;

import io.github.kouhe3.effectframework.fixtures.AllowedRule;
import io.github.kouhe3.effectframework.fixtures.ForbiddenRule;
import io.github.kouhe3.effectframework.fixtures.TestSupport;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PurityScannerTest {
    @Test
    void allowedRuleHasNoForbiddenReferences() {
        List<PurityScanner.Violation> violations =
                PurityScanner.scan(TestSupport.classBytes(AllowedRule.class));
        assertTrue(violations.isEmpty(), () -> "unexpected violations: " + violations);
    }

    @Test
    void reflectionCallIsRejected() {
        List<PurityScanner.Violation> violations =
                PurityScanner.scan(TestSupport.classBytes(ForbiddenRule.class));
        assertFalse(violations.isEmpty());
        assertTrue(violations.stream().anyMatch(v -> v.reference().equals("java/lang/Class#forName")),
                () -> "violations: " + violations);
    }
}
