package com.example.qualitygate.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/**
 * Quality Gate configuration properties.
 * Bound from application.yml or command-line args.
 */
@ConfigurationProperties(prefix = "gate")
public class QualityGateProperties {

    /** Gate mode: pr | baseline | release */
    private String mode = "pr";

    /** Allow live tests (external service calls) */
    private boolean allowLive = false;

    /** Only run these lane IDs (empty = all) */
    private List<String> only = List.of();

    /** Skip these lane IDs */
    private List<String> skip = List.of();

    /** Coverage threshold config path */
    private String coverageThresholdsPath = "scripts/quality-gate/coverage-thresholds.json";

    /** Coverage baseline (ratchet) path */
    private String coverageBaselinePath = "scripts/quality-gate/coverage-baseline.json";

    /** Quarantine manifest path */
    private String quarantinePath = "scripts/quality-gate/quarantine.json";

    /** Output directory for reports */
    private String artifactsDir = "artifacts/quality-runs";

    /** Git diff base ref (default: HEAD~1) */
    private String gitBaseRef = "HEAD~1";

    // ─── Getters / Setters ─────────────────────────────────────────────

    public String getMode() { return mode; }
    public void setMode(String mode) { this.mode = mode; }

    public boolean isAllowLive() { return allowLive; }
    public void setAllowLive(boolean allowLive) { this.allowLive = allowLive; }

    public List<String> getOnly() { return only; }
    public void setOnly(List<String> only) { this.only = only; }

    public List<String> getSkip() { return skip; }
    public void setSkip(List<String> skip) { this.skip = skip; }

    public String getCoverageThresholdsPath() { return coverageThresholdsPath; }
    public void setCoverageThresholdsPath(String path) { this.coverageThresholdsPath = path; }

    public String getCoverageBaselinePath() { return coverageBaselinePath; }
    public void setCoverageBaselinePath(String path) { this.coverageBaselinePath = path; }

    public String getQuarantinePath() { return quarantinePath; }
    public void setQuarantinePath(String path) { this.quarantinePath = path; }

    public String getArtifactsDir() { return artifactsDir; }
    public void setArtifactsDir(String dir) { this.artifactsDir = dir; }

    public String getGitBaseRef() { return gitBaseRef; }
    public void setGitBaseRef(String ref) { this.gitBaseRef = ref; }
}
