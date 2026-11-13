package ru.vivt.creditpipeline;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@ConfigurationPropertiesScan
@EnableScheduling
public class CreditPipelineApplication {

    public static void main(String[] args) {
        SpringApplication.run(CreditPipelineApplication.class, args);
    }
}
