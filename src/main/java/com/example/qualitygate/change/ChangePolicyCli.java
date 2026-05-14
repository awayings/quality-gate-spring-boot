package com.example.qualitygate.change;

import com.example.qualitygate.config.QualityGateProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * CLI entrypoint for change-policy check.
 *
 * <p>Usage: {@code java -cp target/classes com.example.qualitygate.change.ChangePolicyCli}
 */
public class ChangePolicyCli {

    public static void main(String[] args) {
        new SpringApplicationBuilder(ChangePolicyConfig.class)
            .web(WebApplicationType.NONE)
            .run(args);
    }

    @Configuration
    static class ChangePolicyConfig {

        @Bean
        QualityGateProperties qualityGateProperties() {
            return new QualityGateProperties();
        }

        @Bean
        ObjectMapper objectMapper() {
            return new ObjectMapper();
        }

        @Bean
        ChangePolicyAnalyzer changePolicyAnalyzer(QualityGateProperties props, ObjectMapper mapper) {
            return new ChangePolicyAnalyzer(props, mapper);
        }

        @Bean
        CommandLineRunner run(ChangePolicyAnalyzer analyzer) {
            return args -> {
                var result = analyzer.analyze();
                System.exit(result.blocked() ? 1 : 0);
            };
        }
    }
}
