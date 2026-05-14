package com.example.qualitygate.coverage;

import com.example.qualitygate.config.QualityGateProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * CLI entrypoint for coverage gate check.
 *
 * <p>Usage: {@code java -cp target/classes com.example.qualitygate.coverage.CoverageGateCli}
 */
public class CoverageGateCli {

    public static void main(String[] args) {
        new SpringApplicationBuilder(CoverageGateConfig.class)
            .web(WebApplicationType.NONE)
            .run(args);
    }

    @Configuration
    static class CoverageGateConfig {

        @Bean
        QualityGateProperties qualityGateProperties() {
            return new QualityGateProperties();
        }

        @Bean
        ObjectMapper objectMapper() {
            return new ObjectMapper();
        }

        @Bean
        CoverageGate coverageGate(QualityGateProperties props, ObjectMapper mapper) {
            return new CoverageGate(props, mapper);
        }

        @Bean
        CommandLineRunner run(CoverageGate gate) {
            return args -> {
                var result = gate.check();
                System.exit(result.passed() ? 0 : 1);
            };
        }
    }
}
