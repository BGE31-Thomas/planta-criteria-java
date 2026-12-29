package com.java.planta_criteria.security.audit;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.ThreadPoolExecutor;

@Configuration
public class SecurityNotificationConfig {

    @Bean("securityMailExecutor")
    public ThreadPoolTaskExecutor securityMailExecutor() {

        ThreadPoolTaskExecutor executor =
            new ThreadPoolTaskExecutor();

        executor.setCorePoolSize(1);

        executor.setMaxPoolSize(1);

        executor.setQueueCapacity(20);

        executor.setThreadNamePrefix(
            "security-mail-"
        );

        executor.setRejectedExecutionHandler(
            new ThreadPoolExecutor.AbortPolicy()
        );

        return executor;
    }
}
