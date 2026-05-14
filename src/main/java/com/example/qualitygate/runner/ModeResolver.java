package com.example.qualitygate.runner;

import com.example.qualitygate.core.LaneDefinition;
import com.example.qualitygate.core.LaneDefinition.LaneCategory;
import com.example.qualitygate.core.LaneDefinition.LaneKind;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * Resolves which lanes run in which gate mode.
 *
 * <p>Equivalent to JS {@code modes.js} — defines the lane registry and
 * mode-to-lane mappings for PR / Baseline / Release gates.
 */
@Component
public class ModeResolver {

    private final Map<String, LaneDefinition> lanes = new LinkedHashMap<>();
    private final Map<String, List<String>> modeLanes = new HashMap<>();

    public ModeResolver() {
        registerDefaultLanes();
    }

    private void registerDefaultLanes() {
        // L1: Scope / Impact Analysis
        register(new LaneDefinition(
            "impact-report", "Impact Report", LaneKind.COMMAND,
            LaneCategory.SCOPE,
            List.of("mvn", "exec:java", "-Dexec.mainClass=com.example.qualitygate.change.ImpactReportCli", "-q"),
            List.of("pr", "baseline", "release"),
            null, false, false
        ));

        register(new LaneDefinition(
            "change-policy", "Change Policy", LaneKind.COMMAND,
            LaneCategory.GOVERNANCE,
            List.of("mvn", "exec:java", "-Dexec.mainClass=com.example.qualitygate.change.ChangePolicyCli", "-q"),
            List.of("pr", "baseline", "release"),
            null, false, false
        ));

        // L2: Per-Area Local Checks (Maven-based) — simplified for single-module demo
        register(new LaneDefinition(
            "server-checks", "Server Checks", LaneKind.COMMAND,
            LaneCategory.UNIT,
            List.of("mvn", "test", "--batch-mode"),
            List.of("pr", "baseline", "release"),
            "check:server", false, false
        ));

        register(new LaneDefinition(
            "compile-check", "Compile Check", LaneKind.COMMAND,
            LaneCategory.UNIT,
            List.of("mvn", "compile", "--batch-mode"),
            List.of("pr", "baseline", "release"),
            null, false, false
        ));

        // L3: Coverage Gate
        register(new LaneDefinition(
            "coverage", "Coverage Gate", LaneKind.COMMAND,
            LaneCategory.COVERAGE,
            List.of("mvn", "exec:java", "-Dexec.mainClass=com.example.qualitygate.coverage.CoverageGateCli", "-q"),
            List.of("pr", "baseline", "release"),
            null, false, false
        ));

        // L4: Governance
        register(new LaneDefinition(
            "quarantine", "Quarantine Governance", LaneKind.COMMAND,
            LaneCategory.GOVERNANCE,
            List.of("mvn", "exec:java", "-Dexec.mainClass=com.example.qualitygate.governance.QuarantineCli", "-q"),
            List.of("pr", "baseline", "release"),
            null, false, false
        ));

        // L5: Live Validation (Baseline / Release only)
        register(new LaneDefinition(
            "provider-smoke", "Provider Smoke Tests", LaneKind.PROVIDER_SMOKE,
            LaneCategory.SMOKE,
            List.of("mvn", "test", "-Dtest=*SmokeTest", "--batch-mode"),
            List.of("baseline", "release"),
            null, true, false
        ));

        register(new LaneDefinition(
            "integration-tests", "Integration Tests", LaneKind.COMMAND,
            LaneCategory.INTEGRATION,
            List.of("mvn", "verify", "-P", "integration-test", "--batch-mode"),
            List.of("baseline", "release"),
            null, true, false
        ));

        // Mode mappings
        modeLanes.put("pr", List.of(
            "impact-report", "change-policy",
            "server-checks", "compile-check",
            "quarantine", "coverage"
        ));
        modeLanes.put("baseline", List.of(
            "impact-report", "change-policy",
            "server-checks", "compile-check",
            "quarantine", "coverage",
            "provider-smoke", "integration-tests"
        ));
        modeLanes.put("release", List.of(
            "impact-report", "change-policy",
            "server-checks", "compile-check",
            "quarantine", "coverage",
            "provider-smoke", "integration-tests"
        ));
    }

    private void register(LaneDefinition lane) {
        lanes.put(lane.id(), lane);
    }

    public LaneDefinition getLane(String id) {
        return lanes.get(id);
    }

    public List<String> getLanesForMode(String mode) {
        return modeLanes.getOrDefault(mode, modeLanes.get("pr"));
    }

    public Collection<LaneDefinition> allLanes() {
        return lanes.values();
    }
}
