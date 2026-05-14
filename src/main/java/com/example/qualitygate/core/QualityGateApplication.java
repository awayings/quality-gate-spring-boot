package com.example.qualitygate.core;

import com.example.qualitygate.config.QualityGateProperties;
import com.example.qualitygate.runner.GateRunner;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;

/**
 * Quality Gate Spring Boot Application Entry Point.
 *
 * <p>Can be run as:
 * <ul>
 *   <li>CLI tool: {@code java -jar quality-gate.jar --mode=pr}</li>
 *   <li>Maven plugin: {@code mvn quality-gate:check -Dgate.mode=release}</li>
 *   <li>Spring Boot app: {@code mvn spring-boot:run -Dspring-boot.run.arguments=--mode=baseline}</li>
 * </ul>
 */
@SpringBootApplication
@ComponentScan(
    basePackages = "com.example.qualitygate",
    excludeFilters = @ComponentScan.Filter(
        type = FilterType.REGEX,
        pattern = ".*Cli\\$.*Config"
    )
)
@EnableConfigurationProperties(QualityGateProperties.class)
public class QualityGateApplication implements CommandLineRunner {

    private final GateRunner gateRunner;
    private final QualityGateProperties properties;

    public QualityGateApplication(GateRunner gateRunner, QualityGateProperties properties) {
        this.gateRunner = gateRunner;
        this.properties = properties;
    }

    public static void main(String[] args) {
        SpringApplication.run(QualityGateApplication.class, args);
    }

    @Override
    public void run(String... args) throws Exception {
        var results = gateRunner.runGate(properties.getMode(), properties.isAllowLive());

        long failed = results.stream().filter(r -> r.status() == LaneResult.Status.FAILED).count();
        if (failed > 0) {
            System.err.println("\n❌ Quality Gate FAILED — " + failed + " lane(s) failed");
            // Don't System.exit in tests — let caller decide
            if (!isTestMode()) {
                System.exit(1);
            }
        } else {
            System.out.println("\n✅ Quality Gate PASSED — all lanes green");
        }
    }

    private boolean isTestMode() {
        return System.getProperty("spring.profiles.active", "").contains("test")
            || System.getenv("QUALITY_GATE_TEST") != null;
    }
}
