package com.aireply;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class AiReplyAssistantApplication {

    public static void main(String[] args) {
        SpringApplication.run(AiReplyAssistantApplication.class, args);
    }
}
