package com.example.qualitygate.runner;

import com.example.qualitygate.config.QualityGateProperties;
import com.example.qualitygate.core.LaneDefinition;
import com.example.qualitygate.core.LaneResult;
import com.example.qualitygate.reporter.QualityReporter;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.commons.exec.CommandLine;
import org.apache.commons.exec.DefaultExecutor;
import org.apache.commons.exec.ExecuteWatchdog;
import org.apache.commons.exec.PumpStreamHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Quality Gate execution engine.
 *
 * <p>Runs lanes sequentially, applying mode-based filtering, impact-aware
 * skipping, and live-test gating. Equivalent to JS {@code runner.js}.
 */
@Component
public class GateRunner {

    private static final Logger log = LoggerFactory.getLogger(GateRunner.class);

    private final QualityGateProperties props;
    private final ModeResolver modeResolver;
    private final QualityReporter reporter;
    private final ObjectMapper mapper;

    public GateRunner(QualityGateProperties props, ModeResolver modeResolver,
                      QualityReporter reporter, ObjectMapper mapper) {
        this.props = props;
        this.modeResolver = modeResolver;
        this.reporter = reporter;
        this.mapper = mapper;
    }

    public List<LaneResult> runGate(String mode, boolean allowLive) {
        log.info("[quality-gate] Running {} gate...", mode);

        List<String> laneIds = modeResolver.getLanesForMode(mode);
        List<LaneResult> results = new ArrayList<>();

        // Run impact report first (populates impact-areas.json)
        if (laneIds.contains("impact-report")) {
            runImpactReport();
        }

        for (String laneId : laneIds) {
            LaneDefinition lane = modeResolver.getLane(laneId);
            if (lane == null) {
                results.add(LaneResult.error(laneId, "Unknown lane: " + laneId));
                continue;
            }

            // --only / --skip filtering
            LaneResult filterResult = applyFilters(lane);
            if (filterResult != null) {
                results.add(filterResult);
                continue;
            }

            // Impact-based skipping (PR mode)
            if ("pr".equals(mode) && lane.impactRequiredCheck() != null
                && !laneId.equals("impact-report") && !laneId.equals("change-policy")) {
                if (!isAreaRequired(lane.impactRequiredCheck())) {
                    results.add(LaneResult.skipped(laneId,
                        "not required by impact report (" + lane.impactRequiredCheck() + ")"));
                    continue;
                }
            }

            // Live test gating
            if (lane.live() && !allowLive) {
                if ("release".equals(mode)) {
                    // Release mode: skipped live tests = failure
                    results.add(LaneResult.failed(laneId, 1,
                        "Live tests required in release mode but --allow-live not set"));
                } else {
                    results.add(LaneResult.skipped(laneId,
                        "live tests skipped (pass --allow-live to enable)"));
                }
                continue;
            }

            // Execute lane
            results.add(executeLane(lane));
        }

        // Generate reports
        writeReports(results, mode);

        long passed = results.stream().filter(r -> r.status() == LaneResult.Status.PASSED).count();
        long failed = results.stream().filter(r -> r.status() == LaneResult.Status.FAILED).count();
        long skipped = results.stream().filter(r -> r.status() == LaneResult.Status.SKIPPED).count();
        log.info("[quality-gate] {} gate complete: {} passed, {} failed, {} skipped",
            mode, passed, failed, skipped);

        return results;
    }

    // ─── Filtering ─────────────────────────────────────────────────────

    private LaneResult applyFilters(LaneDefinition lane) {
        List<String> skip = props.getSkip();
        List<String> only = props.getOnly();

        if (!skip.isEmpty() && skip.stream().anyMatch(s -> lane.id().startsWith(s))) {
            return LaneResult.skipped(lane.id(), "explicitly skipped via --skip");
        }
        if (!only.isEmpty() && only.stream().noneMatch(o -> lane.id().startsWith(o))) {
            return LaneResult.skipped(lane.id(), "not in --only filter");
        }
        return null;
    }

    // ─── Impact Analysis ───────────────────────────────────────────────

    private void runImpactReport() {
        try {
            Path impactFile = Path.of("artifacts/impact/impact-areas.json");
            if (!Files.exists(impactFile.getParent())) {
                Files.createDirectories(impactFile.getParent());
            }
        } catch (IOException e) {
            log.warn("Could not create impact directory", e);
        }
    }

    private boolean isAreaRequired(String check) {
        Path impactFile = Path.of("artifacts/impact/impact-areas.json");
        if (!Files.exists(impactFile)) return true; // Run all if no impact data

        try {
            @SuppressWarnings("unchecked")
            List<String> areas = mapper.readValue(impactFile.toFile(), List.class);
            return switch (check) {
                case "check:server" -> areas.stream().anyMatch(a ->
                    a.contains("server") || a.contains("agent-utils"));
                case "check:desktop" -> areas.stream().anyMatch(a -> a.contains("desktop"));
                case "check:docs" -> areas.stream().anyMatch(a -> a.contains("docs"));
                default -> true;
            };
        } catch (IOException e) {
            log.warn("Could not read impact file, defaulting to required", e);
            return true;
        }
    }

    // ─── Lane Execution ────────────────────────────────────────────────

    private LaneResult executeLane(LaneDefinition lane) {
        log.info("[quality-gate] Running lane: {}", lane.title());

        try {
            ByteArrayOutputStream stdout = new ByteArrayOutputStream();
            ByteArrayOutputStream stderr = new ByteArrayOutputStream();

            CommandLine cmd = new CommandLine(lane.command().get(0));
            for (int i = 1; i < lane.command().size(); i++) {
                cmd.addArgument(lane.command().get(i));
            }

            DefaultExecutor executor = new DefaultExecutor();
            executor.setWorkingDirectory(new File(System.getProperty("user.dir")));
            executor.setStreamHandler(new PumpStreamHandler(stdout, stderr));
            executor.setWatchdog(new ExecuteWatchdog(300000)); // 5 min timeout

            int exitCode = executor.execute(cmd);
            String output = stdout.toString() + stderr.toString();
            if (!output.isBlank()) {
                System.out.print(output);
            }

            return LaneResult.passed(lane.id(), output);
        } catch (org.apache.commons.exec.ExecuteException e) {
            // Command returned non-zero exit code
            String output = e.getMessage();
            System.err.println("[quality-gate] Lane " + lane.id() + " failed: " + output);
            return LaneResult.failed(lane.id(), e.getExitValue(), output);
        } catch (IOException e) {
            return LaneResult.error(lane.id(), e.getMessage());
        }
    }

    // ─── Report Generation ─────────────────────────────────────────────

    private void writeReports(List<LaneResult> results, String mode) {
        try {
            String ts = Instant.now().toString().replace(":", "-");
            Path outDir = Path.of(props.getArtifactsDir(), ts);
            Files.createDirectories(outDir);

            String md = reporter.generateMarkdownReport(results, mode, Instant.now());
            Files.writeString(outDir.resolve("report.md"), md);

            String json = reporter.generateJsonReport(results);
            Files.writeString(outDir.resolve("report.json"), json);

            String junit = reporter.generateJUnitReport(results);
            Files.writeString(outDir.resolve("junit.xml"), junit);

            log.info("[quality-gate] Reports written to {}", outDir);
        } catch (IOException e) {
            log.error("Failed to write reports", e);
        }
    }
}
