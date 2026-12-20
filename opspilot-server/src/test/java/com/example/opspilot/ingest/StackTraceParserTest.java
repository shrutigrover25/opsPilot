package com.example.opspilot.ingest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class StackTraceParserTest {

    private static final String WRAPPED = """
            org.springframework.web.util.NestedServletException: Request processing failed; nested exception is java.lang.IllegalStateException: boom
            \tat org.springframework.web.servlet.FrameworkServlet.processRequest(FrameworkServlet.java:1014)
            \tat jakarta.servlet.http.HttpServlet.service(HttpServlet.java:564)
            Caused by: java.lang.IllegalStateException: boom
            \tat com.acme.shop.OrderService.place(OrderService.java:42)
            \tat com.acme.shop.OrderController.create(OrderController.java:27)
            \t... 48 common frames omitted
            Caused by: java.lang.NullPointerException: Cannot invoke "com.acme.shop.Address.city()" because "address" is null
            \tat com.acme.shop.DeliveryEstimator.estimate(DeliveryEstimator.java:13)
            \tat com.acme.shop.OrderService.place(OrderService.java:40)
            \t... 50 common frames omitted
            """;

    @Test
    void parsesCauseChainOutermostFirst() {
        ParsedStackTrace trace = StackTraceParser.parse(WRAPPED);

        assertThat(trace.chain()).extracting(ParsedStackTrace.ExceptionInfo::type).containsExactly(
                "org.springframework.web.util.NestedServletException",
                "java.lang.IllegalStateException",
                "java.lang.NullPointerException");
        assertThat(trace.rootCause().message()).isEqualTo("Cannot invoke \"com.acme.shop.Address.city()\" because \"address\" is null");
        assertThat(trace.rootCause().frames()).containsExactly(
                new StackFrame("com.acme.shop.DeliveryEstimator", "estimate", "DeliveryEstimator.java", 13),
                new StackFrame("com.acme.shop.OrderService", "place", "OrderService.java", 40));
    }

    @Test
    void inAppFramesComeFromTheRootCause() {
        ParsedStackTrace trace = StackTraceParser.parse(WRAPPED);

        assertThat(trace.inAppFrames(f -> f.className().startsWith("com.acme")))
                .extracting(StackFrame::shortForm)
                .containsExactly("DeliveryEstimator.estimate:13", "OrderService.place:40");
    }

    @Test
    void fallsBackToOuterExceptionWhenRootCauseIsInsideALibrary() {
        String trace = """
                java.lang.RuntimeException: wrapper
                \tat com.acme.Job.run(Job.java:10)
                Caused by: java.net.ConnectException: Connection refused
                \tat java.base/sun.nio.ch.Net.connect0(Native Method)
                \tat java.base/sun.nio.ch.Net.connect(Net.java:579)
                """;

        assertThat(StackTraceParser.parse(trace).inAppFrames(f -> f.className().startsWith("com.acme")))
                .extracting(StackFrame::shortForm).containsExactly("Job.run:10");
    }

    @Test
    void handlesModulePrefixesNativeMethodsAndInnerClasses() {
        String trace = """
                java.lang.ArithmeticException: Non-terminating decimal expansion; no exact representable decimal result.
                \tat java.base/java.math.BigDecimal.divide(BigDecimal.java:1780)
                \tat app//com.acme.Pricing$Emi.monthly(Pricing.java:31)
                \tat java.base/jdk.internal.reflect.DirectMethodHandleAccessor.invoke(Native Method)
                """;

        ParsedStackTrace parsed = StackTraceParser.parse(trace);

        assertThat(parsed.rootCause().frames()).hasSize(3);
        StackFrame inner = parsed.rootCause().frames().get(1);
        assertThat(inner.className()).isEqualTo("com.acme.Pricing$Emi");
        assertThat(inner.topLevelClass()).isEqualTo("com.acme.Pricing");
        assertThat(inner.line()).isEqualTo(31);
        assertThat(parsed.rootCause().frames().get(2).line()).isEqualTo(-1);
    }

    @Test
    void ignoresSuppressedExceptionsAndKeepsMultiLineMessages() {
        String trace = """
                java.lang.IllegalArgumentException: first line
                second line
                \tat com.acme.A.a(A.java:1)
                \tSuppressed: java.io.IOException: close failed
                \t\tat com.acme.B.close(B.java:9)
                \tat com.acme.A.b(A.java:2)
                """;

        ParsedStackTrace parsed = StackTraceParser.parse(trace);

        assertThat(parsed.chain()).hasSize(1);
        assertThat(parsed.rootCause().message()).isEqualTo("first line\nsecond line");
        assertThat(parsed.rootCause().frames()).extracting(StackFrame::className).containsExactly("com.acme.A");
    }

    @Test
    void exceptionWithoutMessage() {
        ParsedStackTrace parsed = StackTraceParser.parse("java.lang.NullPointerException\n\tat com.acme.A.a(A.java:5)");

        assertThat(parsed.rootCause().message()).isNull();
        assertThat(parsed.rootCause().simpleType()).isEqualTo("NullPointerException");
    }

    @Test
    void rejectsTextThatIsNotAStackTrace() {
        assertThatThrownBy(() -> StackTraceParser.parse("   ")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> StackTraceParser.parse("something went wrong"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
