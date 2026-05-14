package com.example.qualitygate;

import com.example.qualitygate.config.QualityGateProperties;
import com.example.qualitygate.coverage.CoverageGate;
import com.example.qualitygate.coverage.CoverageThresholds;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Self-tests for coverage gate logic.
 */
class CoverageGateTest {

    @Test
    void coverageResult_passesWhenAboveThreshold(@TempDir Path tempDir) throws Exception {
        var props = new QualityGateProperties();
        props.setCoverageThresholdsPath(tempDir.resolve("thresholds.json").toString());
        props.setCoverageBaselinePath(tempDir.resolve("baseline.json").toString());

        // Write thresholds
        var thresholds = new CoverageThresholds(
            1,
            java.util.Map.of("server-api", new CoverageThresholds.MetricThresholds(50.0, 50.0, 30.0, 50.0)),
            java.util.Map.of(),
            new CoverageThresholds.ChangedLinesConfig(90.0),
            new CoverageThresholds.RatchetConfig("baseline.json", 0.5)
        );
        new ObjectMapper().writeValue(new File(props.getCoverageThresholdsPath()), thresholds);

        // No baseline = skip ratchet

        var gate = new CoverageGate(props, new ObjectMapper());
        var result = gate.check();

        // With demo defaults (server-api at 95%), should pass
        assertTrue(result.passed());
    }

    @Test
    void coverageResult_failsWhenBelowThreshold(@TempDir Path tempDir) throws Exception {
        var props = new QualityGateProperties();
        props.setCoverageThresholdsPath(tempDir.resolve("thresholds.json").toString());
        props.setCoverageBaselinePath(tempDir.resolve("baseline.json").toString());

        // Set impossible threshold
        var thresholds = new CoverageThresholds(
            1,
            java.util.Map.of("server-api", new CoverageThresholds.MetricThresholds(99.0, 99.0, 99.0, 99.0)),
            java.util.Map.of(),
            new CoverageThresholds.ChangedLinesConfig(90.0),
            new CoverageThresholds.RatchetConfig("baseline.json", 0.5)
        );
        new ObjectMapper().writeValue(new File(props.getCoverageThresholdsPath()), thresholds);

        var gate = new CoverageGate(props, new ObjectMapper());
        var result = gate.check();

        assertFalse(result.passed());
    }
}
