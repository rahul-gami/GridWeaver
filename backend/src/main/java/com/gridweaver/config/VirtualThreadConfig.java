package com.gridweaver.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Dedicated Java 21 virtual-thread-per-task executor for simulated device work.
 * The executor is closed by Spring when the application context shuts down.
 */
@Configuration
public class VirtualThreadConfig {

    @Bean(name = "deviceVirtualThreadExecutor", destroyMethod = "close")
    public ExecutorService deviceVirtualThreadExecutor() {
        return Executors.newVirtualThreadPerTaskExecutor();
    }
}
