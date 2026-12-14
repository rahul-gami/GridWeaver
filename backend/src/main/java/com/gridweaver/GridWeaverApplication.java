package com.gridweaver;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Entry point for the GridWeaver microgrid state engine backend.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class GridWeaverApplication {

    public static void main(String[] args) {
        SpringApplication.run(GridWeaverApplication.class, args);
    }
}
