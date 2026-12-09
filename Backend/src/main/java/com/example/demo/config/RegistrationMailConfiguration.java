package com.example.demo.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.TaskExecutor;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@Configuration(proxyBeanMethods = false)
public class RegistrationMailConfiguration {
    @Bean(defaultCandidate = false)
    public TaskExecutor registrationMailExecutor() {
        return mailExecutor("registration-mail-");
    }

    @Bean(defaultCandidate = false)
    public TaskExecutor recoveryMailExecutor() {
        return mailExecutor("recovery-mail-");
    }

    private TaskExecutor mailExecutor(String prefix) {
        var executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(1);
        executor.setMaxPoolSize(2);
        executor.setQueueCapacity(32);
        executor.setThreadNamePrefix(prefix);
        return executor;
    }
}
