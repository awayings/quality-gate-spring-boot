package com.example.qualitygate.change;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * CLI entrypoint for impact report generation.
 *
 * <p>Usage: {@code java -cp target/classes com.example.qualitygate.change.ImpactReportCli}
 */
public class ImpactReportCli {

    public static void main(String[] args) {
        new SpringApplicationBuilder(ImpactReportConfig.class)
            .web(WebApplicationType.NONE)
            .run(args);
    }

    @Configuration
    static class ImpactReportConfig {

        @Bean
        ObjectMapper objectMapper() {
            return new ObjectMapper();
        }

        @Bean
        CommandLineRunner run(ObjectMapper mapper) {
            return args -> {
                Path impactFile = Path.of("artifacts/impact/impact-areas.json");
                if (!Files.exists(impactFile)) {
                    System.out.println("No impact data yet, skipping impact report...");
                    System.exit(0);
                }

                @SuppressWarnings("unchecked")
                List<String> areas = mapper.readValue(impactFile.toFile(), List.class);

                System.out.println("# Impact Report\n");
                System.out.println("## Changed Areas");
                for (String area : areas) {
                    String desc = switch (area) {
                        case "server" -> "✅ Server API — business logic, services, controllers";
                        case "web" -> "✅ Web Layer — controllers, templates, REST endpoints";
                        case "adapters" -> "🔌 Adapter Layer — external integrations";
                        case "docs" -> "📝 Documentation only — no production code affected";
                        case "cli-core" -> "⚠️ CLI core paths — requires maintainer approval";
                        default -> "🔍 " + area;
                    };
                    System.out.println("- **" + area + "**: " + desc);
                }

                System.out.println("\n## Required Checks");
                for (String area : areas) {
                    String checks = switch (area) {
                        case "server" -> "- `check:server` — Server unit tests (Maven surefire)";
                        case "web" -> "- `check:web` — Web layer tests + Spring Boot build";
                        case "adapters" -> "- `check:adapter` — Adapter unit tests";
                        case "docs" -> "- `check:docs` — Docs build (Asciidoctor/MkDocs)";
                        case "cli-core" -> "- Manual review required";
                        default -> "";
                    };
                    if (!checks.isEmpty()) System.out.println(checks);
                }
                System.exit(0);
            };
        }
    }
}
