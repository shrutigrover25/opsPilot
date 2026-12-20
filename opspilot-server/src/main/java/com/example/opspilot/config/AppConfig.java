package com.example.opspilot.config;

import java.time.Clock;
import java.util.concurrent.ThreadPoolExecutor;

import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.TaskExecutor;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import com.example.opspilot.ingest.ApiKeyFilter;

@Configuration
@EnableAsync
public class AppConfig {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    /**
     * Runs analyses and alerts. LLM calls are slow, so the queue is bounded and extra spike
     * events are dropped rather than piling up.
     */
    @Bean
    TaskExecutor incidentExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setThreadNamePrefix("incident-");
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(4);
        executor.setQueueCapacity(500);
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.DiscardOldestPolicy());
        executor.initialize();
        return executor;
    }

    @Bean
    FilterRegistrationBean<ApiKeyFilter> apiKeyFilter(CopilotProperties properties) {
        FilterRegistrationBean<ApiKeyFilter> registration = new FilterRegistrationBean<>(new ApiKeyFilter(properties));
        registration.addUrlPatterns("/api/v1/logs", "/api/v1/logs/*", "/api/v1/services/*");
        return registration;
    }
}
