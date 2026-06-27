package com.inovace.logsummarizer;

import com.inovace.logsummarizer.config.GeminiConfig;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties(GeminiConfig.class)
public class LogSummarizerApplication {

    public static void main(String[] args) {
        SpringApplication.run(LogSummarizerApplication.class, args);
    }
}
