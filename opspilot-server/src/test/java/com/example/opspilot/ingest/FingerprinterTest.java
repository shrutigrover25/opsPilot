package com.example.opspilot.ingest;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

class FingerprinterTest {

    private static ParsedStackTrace.ExceptionInfo npe(String message, StackFrame... frames) {
        return new ParsedStackTrace.ExceptionInfo("java.lang.NullPointerException", message, List.of(frames));
    }

    @Test
    void sameCallPathWithShiftedLineNumbersGroupsTogether() {
        StackFrame a1 = new StackFrame("com.acme.A", "run", "A.java", 10);
        StackFrame b1 = new StackFrame("com.acme.B", "call", "B.java", 20);
        StackFrame a2 = new StackFrame("com.acme.A", "run", "A.java", 14);
        StackFrame b2 = new StackFrame("com.acme.B", "call", "B.java", 25);

        String first = Fingerprinter.fingerprint("shop", npe("x"), List.of(a1, b1), 5);
        String second = Fingerprinter.fingerprint("shop", npe("y"), List.of(a2, b2), 5);

        assertThat(first).isEqualTo(second).hasSize(64);
    }

    @Test
    void differentMethodServiceOrTypeSplitsIncidents() {
        StackFrame a = new StackFrame("com.acme.A", "run", "A.java", 10);
        StackFrame other = new StackFrame("com.acme.A", "stop", "A.java", 10);
        String base = Fingerprinter.fingerprint("shop", npe(null), List.of(a), 5);

        assertThat(Fingerprinter.fingerprint("shop", npe(null), List.of(other), 5)).isNotEqualTo(base);
        assertThat(Fingerprinter.fingerprint("billing", npe(null), List.of(a), 5)).isNotEqualTo(base);
        assertThat(Fingerprinter.fingerprint("shop",
                new ParsedStackTrace.ExceptionInfo("java.lang.IllegalStateException", null, List.of(a)), List.of(a), 5))
                .isNotEqualTo(base);
    }

    @Test
    void onlyTheConfiguredNumberOfFramesCounts() {
        StackFrame top = new StackFrame("com.acme.A", "run", "A.java", 10);
        StackFrame caller1 = new StackFrame("com.acme.Web", "get", "Web.java", 3);
        StackFrame caller2 = new StackFrame("com.acme.Jobs", "tick", "Jobs.java", 3);

        assertThat(Fingerprinter.fingerprint("shop", npe(null), List.of(top, caller1), 1))
                .isEqualTo(Fingerprinter.fingerprint("shop", npe(null), List.of(top, caller2), 1));
    }

    @Test
    void withoutAppFramesTheMessageShapeIsUsed() {
        StackFrame lib = new StackFrame("org.postgresql.Driver", "connect", "Driver.java", 1);

        String a = Fingerprinter.fingerprint("shop", npe("timeout after 3000 ms", lib), List.of(), 5);
        String b = Fingerprinter.fingerprint("shop", npe("timeout after 5000 ms", lib), List.of(), 5);
        String c = Fingerprinter.fingerprint("shop", npe("connection refused", lib), List.of(), 5);

        assertThat(a).isEqualTo(b).isNotEqualTo(c);
    }

    @Test
    void normalizesVolatileParts() {
        assertThat(Fingerprinter.normalizeMessage(
                "Order 4521 for user 'asha' (asha@example.com) id 3f2b9c1e-8a7d-4c2e-9f10-1a2b3c4d5e6f failed after 2.5s"))
                .isEqualTo("Order <n> for user <str> (<email>) id <uuid> failed after <n>s");
        assertThat(Fingerprinter.normalizeMessage(null)).isEmpty();
    }
}
