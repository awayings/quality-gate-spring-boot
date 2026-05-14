package com.example.qualitygate.reporter;

import com.example.qualitygate.core.LaneResult;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Generates quality gate reports in multiple formats.
 *
 * <p>Equivalent to JS {@code reporter.js}.
 */
@Component
public class QualityReporter {

    private final ObjectMapper mapper;

    public QualityReporter(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    // ─── Markdown Report ───────────────────────────────────────────────

    public String generateMarkdownReport(List<LaneResult> results, String mode, Instant timestamp) {
        long passed = results.stream().filter(r -> r.status() == LaneResult.Status.PASSED).count();
        long failed = results.stream().filter(r -> r.status() == LaneResult.Status.FAILED).count();
        long skipped = results.stream().filter(r -> r.status() == LaneResult.Status.SKIPPED).count();
        String line = "─".repeat(72);

        StringBuilder md = new StringBuilder();
        md.append("# Quality Gate Report\n");
        md.append("**Mode:** ").append(mode)
          .append(" | **Timestamp:** ").append(DateTimeFormatter.ISO_INSTANT.format(timestamp))
          .append("\n\n");

        md.append("## Result Matrix\n\n");
        md.append("| Lane | Status | Detail |\n");
        md.append("|------|--------|--------|\n");

        for (LaneResult r : results) {
            String detail;
            switch (r.status()) {
                case PASSED -> detail = "✅";
                case FAILED -> detail = "❌ (exit: " + r.exitCode() + ")";
                case SKIPPED -> detail = "⏭️ " + (r.skipReason() != null ? r.skipReason() : "");
                default -> detail = "⚠️ " + (r.error() != null ? r.error() : "");
            }
            md.append("| ").append(r.laneId())
              .append(" | ").append(r.status())
              .append(" | ").append(detail).append(" |\n");
        }

        md.append("\n## Summary\n\n");
        md.append("- ✅ **Passed:** ").append(passed).append("\n");
        md.append("- ❌ **Failed:** ").append(failed).append("\n");
        md.append("- ⏭️ **Skipped:** ").append(skipped).append("\n");
        md.append("- **Total:** ").append(results.size()).append("\n\n");

        if (failed > 0) {
            md.append("## ❌ Failed Lanes\n\n");
            for (LaneResult r : results) {
                if (r.status() == LaneResult.Status.FAILED) {
                    md.append("- **").append(r.laneId()).append("**: exit code ").append(r.exitCode()).append("\n");
                }
            }
            md.append("\n> ⚠️ Gate **FAILED**. Fix the failures above before merging.\n");
        } else {
            md.append("> ✅ Gate **PASSED**. All checks green.\n");
        }
        md.append("\n").append(line).append("\n");
        return md.toString();
    }

    // ─── JSON Report ───────────────────────────────────────────────────

    public String generateJsonReport(List<LaneResult> results) {
        ObjectNode root = mapper.createObjectNode();
        root.put("timestamp", DateTimeFormatter.ISO_INSTANT.format(Instant.now()));

        ArrayNode resultsArr = root.putArray("results");
        for (LaneResult r : results) {
            ObjectNode node = resultsArr.addObject();
            node.put("lane", r.laneId());
            node.put("status", r.status().name());
            if (r.exitCode() != null) node.put("exitCode", r.exitCode());
            if (r.skipReason() != null) node.put("skipReason", r.skipReason());
            if (r.error() != null) node.put("error", r.error());
        }

        ObjectNode summary = root.putObject("summary");
        summary.put("passed", results.stream().filter(r -> r.status() == LaneResult.Status.PASSED).count());
        summary.put("failed", results.stream().filter(r -> r.status() == LaneResult.Status.FAILED).count());
        summary.put("skipped", results.stream().filter(r -> r.status() == LaneResult.Status.SKIPPED).count());
        summary.put("total", results.size());

        return root.toPrettyString();
    }

    // ─── JUnit XML Report ──────────────────────────────────────────────

    public String generateJUnitReport(List<LaneResult> results) {
        StringBuilder xml = new StringBuilder();
        xml.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        xml.append("<testsuites>\n");
        xml.append("  <testsuite name=\"quality-gate\" tests=\"").append(results.size()).append("\"\n");

        long failures = results.stream().filter(r -> r.status() == LaneResult.Status.FAILED).count();
        xml.append("             failures=\"").append(failures).append("\"\n");
        xml.append("             timestamp=\"").append(DateTimeFormatter.ISO_INSTANT.format(Instant.now())).append("\">\n");

        for (LaneResult r : results) {
            xml.append("    <testcase name=\"").append(escapeXml(r.laneId())).append("\" classname=\"quality-gate\"\n");

            switch (r.status()) {
                case PASSED -> xml.append("              time=\"0.0\"/>\n");
                case FAILED -> {
                    xml.append("              time=\"0.0\">\n");
                    xml.append("      <failure message=\"Exit code ").append(r.exitCode()).append("\"/>\n");
                    xml.append("    </testcase>\n");
                }
                case SKIPPED -> {
                    xml.append("              time=\"0.0\">\n");
                    xml.append("      <skipped message=\"").append(escapeXml(r.skipReason())).append("\"/>\n");
                    xml.append("    </testcase>\n");
                }
                case ERROR -> {
                    xml.append("              time=\"0.0\">\n");
                    xml.append("      <error message=\"").append(escapeXml(r.error())).append("\"/>\n");
                    xml.append("    </testcase>\n");
                }
            }
        }

        xml.append("  </testsuite>\n");
        xml.append("</testsuites>\n");
        return xml.toString();
    }

    private String escapeXml(String text) {
        if (text == null) return "";
        return text.replace("&", "&amp;")
                   .replace("<", "&lt;")
                   .replace(">", "&gt;")
                   .replace("\"", "&quot;");
    }
}
