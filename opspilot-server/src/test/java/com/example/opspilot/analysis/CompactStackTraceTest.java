package com.example.opspilot.analysis;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.example.opspilot.ingest.StackTraceParser;

class CompactStackTraceTest {

    @Test
    void foldsFrameworkFramesButKeepsAppFramesAndTheThrowingJdkCall() {
        String trace = """
                java.lang.ArithmeticException: Non-terminating decimal expansion
                \tat java.base/java.math.BigDecimal.divide(BigDecimal.java:1780)
                \tat com.acme.Pricing.emi(Pricing.java:20)
                \tat com.acme.PricingController.emi(PricingController.java:9)
                \tat jdk.internal.reflect.DirectMethodHandleAccessor.invoke(DirectMethodHandleAccessor.java:103)
                \tat java.lang.reflect.Method.invoke(Method.java:580)
                \tat org.springframework.web.method.support.InvocableHandlerMethod.doInvoke(InvocableHandlerMethod.java:258)
                \tat org.springframework.web.servlet.DispatcherServlet.doDispatch(DispatcherServlet.java:1089)
                \tat jakarta.servlet.http.HttpServlet.service(HttpServlet.java:564)
                """;

        String compact = AnalysisContextBuilder.compact(StackTraceParser.parse(trace),
                f -> f.className().startsWith("com.acme"));

        assertThat(compact).isEqualTo("""
                java.lang.ArithmeticException: Non-terminating decimal expansion
                \tat java.math.BigDecimal.divide(BigDecimal.java:1780)
                \tat com.acme.Pricing.emi(Pricing.java:20)
                \tat com.acme.PricingController.emi(PricingController.java:9)
                \tat jdk.internal.reflect.DirectMethodHandleAccessor.invoke(DirectMethodHandleAccessor.java:103)
                \tat java.lang.reflect.Method.invoke(Method.java:580)
                \t... 3 framework frames""");
    }
}
