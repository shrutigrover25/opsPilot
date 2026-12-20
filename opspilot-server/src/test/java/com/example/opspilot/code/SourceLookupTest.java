package com.example.opspilot.code;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class SourceLookupTest {

    @Test
    void marksTheFailingLineAndClampsToFileBounds() {
        String content = "a\nb\nc\nd\ne";

        assertThat(SourceLookup.numbered(content, 2, 1)).isEqualTo("""
                  1 | a
                → 2 | b
                  3 | c""");
        assertThat(SourceLookup.numbered(content, 5, 10)).startsWith("  1 | a").endsWith("→ 5 | e");
    }
}
