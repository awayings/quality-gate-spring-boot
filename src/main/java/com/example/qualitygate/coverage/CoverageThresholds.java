package com.example.qualitygate.coverage;

import java.util.Map;

/**
 * Coverage threshold configuration.
 * Loaded from coverage-thresholds.json.
 */
public record CoverageThresholds(
    int schemaVersion,
    Map<String, MetricThresholds> minimums,
    Map<String, MetricThresholds> targets,
    ChangedLinesConfig changedLines,
    RatchetConfig ratchet
) {

    public record MetricThresholds(
        Double lines,
        Double functions,
        Double branches,
        Double statements
    ) {}

    public record ChangedLinesConfig(
        double minimumPercent
    ) {}

    public record RatchetConfig(
        String baselinePath,
        double allowedDropPercent
    ) {}
}
