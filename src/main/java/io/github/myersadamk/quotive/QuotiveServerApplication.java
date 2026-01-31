package io.github.myersadamk.quotive;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * Main Spring Boot application for Quote IQ.
 */
@SpringBootApplication
@ConfigurationPropertiesScan("io.github.myersadamk.quotive.config")
public class QuotiveServerApplication {

    public static void main(String[] args) {
        SpringApplication.run(QuotiveServerApplication.class, args);
    }
}
