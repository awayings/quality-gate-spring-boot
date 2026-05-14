package com.example.qualitygate.governance;

import com.example.qualitygate.config.QualityGateProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * CLI entrypoint for quarantine validation.
 *
 * <p>Usage: {@code java -cp target/classes com.example.qualitygate.governance.QuarantineCli}
 */
public class QuarantineCli {

    public static void main(String[] args) {
        new SpringApplicationBuilder(QuarantineConfig.class)
            .web(WebApplicationType.NONE)
            .run(args);
    }

    @Configuration
    static class QuarantineConfig {

        @Bean
        QualityGateProperties qualityGateProperties() {
            return new QualityGateProperties();
        }

        @Bean
        ObjectMapper objectMapper() {
            return new ObjectMapper();
        }

        @Bean
        QuarantineValidator quarantineValidator(QualityGateProperties props, ObjectMapper mapper) {
            return new QuarantineValidator(props, mapper);
        }

        @Bean
        CommandLineRunner run(QuarantineValidator validator) {
            return args -> {
                var result = validator.validate();
                System.exit(result.valid() ? 0 : 1);
            };
        }
    }
}
