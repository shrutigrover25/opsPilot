package com.example.opspilot.analysis;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.example.opspilot.code.SourceLookup;

class PromptFactoryTest {

    @Test
    void includesEverySectionOfEvidence() {
        AnalysisContext ctx = new AnalysisContext("shop", "java.lang.NullPointerException", "address is null",
                "java.lang.NullPointerException\n\tat com.acme.A.a(A.java:3)",
                List.of(new SourceLookup.Snippet("src/A.java", "com.acme.A", "a", 3, "→ 3 | return address.city();")),
                List.of(new AnalysisContext.RelatedCode("src/B.java", "b()", 10, 12, "void b() {}")),
                "INFO OrderService - Building summary for order 103", 7);

        String prompt = PromptFactory.user(ctx);

        assertThat(prompt)
                .contains("Error: java.lang.NullPointerException: address is null")
                .contains("Seen 7 time(s).")
                .contains("### src/A.java — com.acme.A.a line 3")
                .contains("→ 3 | return address.city();")
                .contains("### src/B.java lines 10-12")
                .contains("Building summary for order 103");
        assertThat(PromptFactory.evidence(ctx)).contains("// src/A.java (com.acme.A.a)").contains("// related: src/B.java");
    }

    @Test
    void saysSoWhenNoSourceIsIndexed() {
        AnalysisContext ctx = new AnalysisContext("shop", "java.lang.IllegalStateException", null, "trace",
                List.of(), List.of(), null, 1);

        assertThat(PromptFactory.user(ctx))
                .contains("source code for the failing frames is not indexed")
                .doesNotContain("## Related code")
                .doesNotContain("## Logs just before");
    }
}
