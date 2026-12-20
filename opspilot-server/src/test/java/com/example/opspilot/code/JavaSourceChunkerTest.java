package com.example.opspilot.code;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class JavaSourceChunkerTest {

    private static final String SOURCE = """
            package com.acme.shop;

            import java.math.BigDecimal;

            public class Pricing {

                private final int scale = 2;

                public BigDecimal emi(BigDecimal amount, int months) {
                    return amount.divide(BigDecimal.valueOf(months));
                }

                static class Rules {
                    boolean allowed(String coupon) {
                        return coupon.startsWith("SAVE");
                    }
                }
            }
            """;

    private final JavaSourceChunker chunker = new JavaSourceChunker();

    @Test
    void splitsIntoMethodsAndClassOutlines() {
        ParsedSourceFile file = chunker.parse("src/main/java/com/acme/shop/Pricing.java", SOURCE).orElseThrow();

        assertThat(file.className()).isEqualTo("com.acme.shop.Pricing");
        assertThat(file.chunks()).extracting(c -> c.className() + "#" + c.member()).containsExactlyInAnyOrder(
                "com.acme.shop.Pricing#null",
                "com.acme.shop.Pricing#emi(BigDecimal, int)",
                "com.acme.shop.Pricing$Rules#null",
                "com.acme.shop.Pricing$Rules#allowed(String)");
    }

    @Test
    void methodChunksKeepOriginalLinesAndNumbers() {
        CodeChunk emi = chunker.parse("Pricing.java", SOURCE).orElseThrow().chunks().stream()
                .filter(c -> "emi(BigDecimal, int)".equals(c.member())).findFirst().orElseThrow();

        assertThat(emi.startLine()).isEqualTo(9);
        assertThat(emi.endLine()).isEqualTo(11);
        assertThat(emi.code()).contains("return amount.divide(BigDecimal.valueOf(months));");
        assertThat(emi.toEmbeddingText()).startsWith("// Pricing.java (lines 9-11)");
    }

    @Test
    void outlineListsFieldsAndSignatures() {
        CodeChunk outline = chunker.parse("Pricing.java", SOURCE).orElseThrow().chunks().get(0);

        assertThat(outline.code()).contains("public class Pricing {")
                .contains("private final int scale = 2;")
                .contains("public BigDecimal emi(BigDecimal amount, int months);");
    }

    @Test
    void brokenCodeIsSkipped() {
        assertThat(chunker.parse("Broken.java", "public class { oops")).isEmpty();
    }
}
