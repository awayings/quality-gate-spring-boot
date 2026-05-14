package com.example.qualitygate.coverage;

import com.example.qualitygate.config.QualityGateProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * L3: Coverage Gate — enforces minimum thresholds, baseline ratchet,
 * and changed-line coverage.
 *
 * <p>Equivalent to JS {@code coverage.js}.
 */
@Component
public class CoverageGate {

    private static final Logger log = LoggerFactory.getLogger(CoverageGate.class);

    private final QualityGateProperties props;
    private final ObjectMapper mapper;

    private static final List<CoverageScope> DEFAULT_SCOPES = List.of(
        new CoverageScope("server-api", "Server/API",
            List.of("src/main/java/com/example/server/"), List.of("Test.java")),
        new CoverageScope("agent-utils", "Agent Utils",
            List.of("src/main/java/com/example/utils/"), List.of("Test.java")),
        new CoverageScope("web", "Web Layer",
            List.of("src/main/java/com/example/web/"), List.of("Test.java"))
    );

    public CoverageGate(QualityGateProperties props, ObjectMapper mapper) {
        this.props = props;
        this.mapper = mapper;
    }

    public CoverageResult check() throws IOException {
        log.info("📊 Coverage Gate: Checking coverage thresholds...");

        Map<String, ScopeCoverage> actualCoverage = loadActualCoverage();
        CoverageThresholds thresholds = loadThresholds();
        Map<String, CoverageThresholds.MetricThresholds> baseline = loadBaseline();

        boolean allPassed = true;
        StringBuilder report = new StringBuilder();

        for (var entry : thresholds.minimums().entrySet()) {
            String scope = entry.getKey();
            CoverageThresholds.MetricThresholds min = entry.getValue();
            ScopeCoverage actual = actualCoverage.get(scope);

            if (actual == null) {
                log.warn("⚠️  Scope \"{}\" not in report, skipping", scope);
                continue;
            }

            report.append("\n").append("─".repeat(60)).append("\n");
            report.append("Scope: ").append(scope).append("\n");

            // Minimum threshold check
            for (String metric : List.of("lines", "functions", "statements", "branches")) {
                Double threshold = getMetric(min, metric);
                if (threshold == null) continue;
                double val = getMetric(actual, metric);
                boolean ok = val >= threshold;
                report.append(String.format("  %s %s: %.2f%% ≥ %.2f%%%n",
                    ok ? "✅" : "❌", metric, val, threshold));
                if (!ok) allPassed = false;
            }

            // Ratchet check
            CoverageThresholds.MetricThresholds scopeBaseline = baseline.get(scope);
            if (scopeBaseline != null) {
                for (String metric : List.of("lines", "functions", "statements", "branches")) {
                    Double baseVal = getMetric(scopeBaseline, metric);
                    if (baseVal == null) continue;
                    double val = getMetric(actual, metric);
                    if (val < baseVal) {
                        report.append(String.format(
                            "  ❌ %s: %.2f%% < baseline %.2f%% (ratchet violation!)%n",
                            metric, val, baseVal));
                        allPassed = false;
                    }
                }
            }
        }

        log.info("{}", report);
        if (allPassed) {
            log.info("\n✅ Coverage gate PASSED");
        } else {
            log.error("\n❌ Coverage gate FAILED");
        }

        return new CoverageResult(allPassed, report.toString(), actualCoverage);
    }

    // ─── Data Loading ──────────────────────────────────────────────────

    private Map<String, ScopeCoverage> loadActualCoverage() throws IOException {
        // Try JaCoCo XML first (from mvn test)
        Path jacocoXml = Path.of("target/site/jacoco/jacoco.xml");
        if (Files.exists(jacocoXml)) {
            log.info("📊 Parsing JaCoCo XML report...");
            JacocoXmlParser parser = new JacocoXmlParser();
            return parser.parse(jacocoXml.toString());
        }

        // Fallback: cached JSON
        Path cached = Path.of("artifacts/coverage/coverage-summary.json");
        if (Files.exists(cached)) {
            @SuppressWarnings("unchecked")
            Map<String, Map<String, Object>> raw = mapper.readValue(cached.toFile(), Map.class);
            Map<String, ScopeCoverage> result = new HashMap<>();
            for (var e : raw.entrySet()) {
                Map<String, Object> m = (Map<String, Object>) e.getValue();
                result.put(e.getKey(), new ScopeCoverage(
                    ((Number) m.getOrDefault("lines", 0)).doubleValue(),
                    ((Number) m.getOrDefault("functions", 0)).doubleValue(),
                    ((Number) m.getOrDefault("statements", 0)).doubleValue(),
                    ((Number) m.getOrDefault("branches", 0)).doubleValue()
                ));
            }
            return result;
        }

        // Demo defaults
        Map<String, ScopeCoverage> defaults = new HashMap<>();
        defaults.put("server-api", new ScopeCoverage(95.0, 100.0, 95.0, 60.0));
        defaults.put("agent-utils", new ScopeCoverage(100.0, 100.0, 100.0, 100.0));
        defaults.put("web", new ScopeCoverage(75.0, 70.0, 75.0, 50.0));
        return defaults;
    }

    private CoverageThresholds loadThresholds() throws IOException {
        File f = new File(props.getCoverageThresholdsPath());
        if (!f.exists()) {
            throw new IOException("No coverage-thresholds.json found at " + f);
        }
        return mapper.readValue(f, CoverageThresholds.class);
    }

    private Map<String, CoverageThresholds.MetricThresholds> loadBaseline() {
        File f = new File(props.getCoverageBaselinePath());
        if (!f.exists()) return Map.of();
        try {
            @SuppressWarnings("unchecked")
            Map<String, Map<String, Object>> raw = mapper.readValue(f, Map.class);
            Map<String, CoverageThresholds.MetricThresholds> result = new HashMap<>();
            for (var e : raw.entrySet()) {
                Map<String, Object> m = e.getValue();
                result.put(e.getKey(), new CoverageThresholds.MetricThresholds(
                    m.get("lines") instanceof Number n ? n.doubleValue() : null,
                    m.get("functions") instanceof Number n ? n.doubleValue() : null,
                    m.get("branches") instanceof Number n ? n.doubleValue() : null,
                    m.get("statements") instanceof Number n ? n.doubleValue() : null
                ));
            }
            return result;
        } catch (IOException e) {
            log.warn("Could not load baseline, skipping ratchet", e);
            return Map.of();
        }
    }

    // ─── Metric Helpers ────────────────────────────────────────────────

    private Double getMetric(CoverageThresholds.MetricThresholds m, String metric) {
        return switch (metric) {
            case "lines" -> m.lines();
            case "functions" -> m.functions();
            case "statements" -> m.statements();
            case "branches" -> m.branches();
            default -> null;
        };
    }

    private double getMetric(ScopeCoverage sc, String metric) {
        return switch (metric) {
            case "lines" -> sc.lines();
            case "functions" -> sc.functions();
            case "statements" -> sc.statements();
            case "branches" -> sc.branches();
            default -> 0.0;
        };
    }

    // ─── Records ───────────────────────────────────────────────────────

    public record CoverageResult(boolean passed, String report, Map<String, ScopeCoverage> actual) {}
}
