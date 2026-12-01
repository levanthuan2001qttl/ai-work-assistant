package com.aiworkassistant;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class AiWorkAssistantApplication {

    public static void main(String[] args) {
        SpringApplication.run(AiWorkAssistantApplication.class, args);
    }
}
