package com.example.qualitygate.core;

import java.util.List;

/**
 * Definition of a quality gate lane (a single check unit).
 *
 * <p>Equivalent to the JS {@code LaneDefinition} in modes.js.
 */
public record LaneDefinition(
    String id,
    String title,
    LaneKind kind,
    LaneCategory category,
    List<String> command,
    List<String> requiredForModes,
    String impactRequiredCheck,
    boolean live,
    boolean skipOnNoImpact
) {

    public enum LaneKind {
        COMMAND,          // Shell command execution
        BASELINE_CASE,    // Agent capability test
        PROVIDER_SMOKE,   // Live provider connectivity
        DESKTOP_SMOKE     // Desktop UI smoke test
    }

    public enum LaneCategory {
        SCOPE,      // Impact analysis
        GOVERNANCE, // Policy, quarantine
        UNIT,       // Unit tests
        COVERAGE,   // Coverage checks
        INTEGRATION,// Integration tests
        SMOKE,      // Live smoke tests
        NATIVE,     // Native build checks
        DOCS        // Documentation build
    }
}
