package com.testpilot;

import com.testpilot.config.AppProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties(AppProperties.class)
public class TestPilotApplication {

    public static void main(String[] args) {
        SpringApplication.run(TestPilotApplication.class, args);
    }
}
