package com.example.qualitygate.change;

import com.example.qualitygate.config.QualityGateProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.api.errors.GitAPIException;
import org.eclipse.jgit.diff.DiffEntry;
import org.eclipse.jgit.lib.ObjectReader;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.revwalk.RevCommit;
import org.eclipse.jgit.revwalk.RevWalk;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import org.eclipse.jgit.treewalk.CanonicalTreeParser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/**
 * L1: Change Policy — analyzes git diff to determine affected areas
 * and enforce blocking policies.
 *
 * <p>Equivalent to JS {@code change-policy.js}.
 */
@Component
public class ChangePolicyAnalyzer {

    private static final Logger log = LoggerFactory.getLogger(ChangePolicyAnalyzer.class);

    private final QualityGateProperties props;
    private final ObjectMapper mapper;

    private static final List<String> CLI_CORE_PREFIXES = List.of("scripts/", "bin/");
    private static final String LABEL_ALLOW_CLI = "allow-cli-core-change";
    private static final String LABEL_ALLOW_MISSING_TESTS = "allow-missing-tests";
    private static final String LABEL_ALLOW_COVERAGE = "allow-coverage-baseline-change";

    public ChangePolicyAnalyzer(QualityGateProperties props, ObjectMapper mapper) {
        this.props = props;
        this.mapper = mapper;
    }

    public PolicyResult analyze() throws IOException, GitAPIException {
        List<String> changedFiles = getChangedFiles();
        log.info("🔍 Change Policy: Analyzing {} changed files...", changedFiles.size());

        Set<String> allAreas = new LinkedHashSet<>();
        List<String> missingTestFiles = new ArrayList<>();
        boolean hasCliCoreChange = false;
        boolean hasCoverageConfigChange = false;
        List<String> messages = new ArrayList<>();

        for (String file : changedFiles) {
            Set<String> areas = areasForPath(file);
            allAreas.addAll(areas);

            if (CLI_CORE_PREFIXES.stream().anyMatch(file::startsWith)) {
                hasCliCoreChange = true;
            }
            if (file.contains("coverage-thresholds") || file.contains("coverage-baseline")) {
                hasCoverageConfigChange = true;
            }

            // Missing test detection
            if (file.startsWith("src/") && file.endsWith(".java")
                && !file.contains("/test/") && !file.endsWith("Test.java")) {
                String testFile = inferTestFile(file);
                if (testFile != null && !changedFiles.stream().anyMatch(f -> f.endsWith(testFile))) {
                    missingTestFiles.add(file);
                }
            }
        }

        // Report areas
        log.info("📋 Impact Areas:");
        for (String area : allAreas) {
            log.info("  - {}", area);
        }

        // Blocking checks
        if (hasCliCoreChange && !isEnvAllowed("ALLOW_CLI_CORE_CHANGE")) {
            messages.add("❌ BLOCKED: CLI core path changes require `allow-cli-core-change` label");
        }
        if (!missingTestFiles.isEmpty() && !isEnvAllowed("ALLOW_MISSING_TESTS")) {
            messages.add("❌ BLOCKED: Production code changes require matching tests");
            for (String f : missingTestFiles) messages.add("     Missing test for: " + f);
        }
        if (hasCoverageConfigChange && !isEnvAllowed("ALLOW_COVERAGE_BASELINE_CHANGE")) {
            messages.add("❌ BLOCKED: Coverage threshold changes require `allow-coverage-baseline-change` label");
        }

        // Save impact areas
        Path impactDir = Path.of("artifacts/impact");
        Files.createDirectories(impactDir);
        mapper.writeValue(impactDir.resolve("impact-areas.json").toFile(), new ArrayList<>(allAreas));

        boolean blocked = !messages.isEmpty();
        if (blocked) {
            messages.forEach(log::error);
        } else {
            log.info("✅ Change policy passed, impact areas saved: {}", allAreas);
        }

        return new PolicyResult(blocked, new ArrayList<>(allAreas), messages);
    }

    // ─── Git Diff ──────────────────────────────────────────────────────

    private List<String> getChangedFiles() throws IOException, GitAPIException {
        File gitDir = new File(".git");
        if (!gitDir.exists()) {
            log.warn("No .git directory found, returning empty change set");
            return List.of();
        }

        Repository repo = new FileRepositoryBuilder()
            .setGitDir(gitDir)
            .readEnvironment()
            .findGitDir()
            .build();

        try (Git git = new Git(repo)) {
            String baseRef = props.getGitBaseRef();
            RevCommit baseCommit;
            try (RevWalk walk = new RevWalk(repo)) {
                baseCommit = walk.parseCommit(repo.resolve(baseRef));
            }

            RevCommit headCommit;
            try (RevWalk walk = new RevWalk(repo)) {
                headCommit = walk.parseCommit(repo.resolve("HEAD"));
            }

            try (ObjectReader reader = repo.newObjectReader()) {
                CanonicalTreeParser oldTree = new CanonicalTreeParser();
                oldTree.reset(reader, baseCommit.getTree());
                CanonicalTreeParser newTree = new CanonicalTreeParser();
                newTree.reset(reader, headCommit.getTree());

                List<DiffEntry> diffs = git.diff()
                    .setOldTree(oldTree)
                    .setNewTree(newTree)
                    .call();

                return diffs.stream()
                    .map(DiffEntry::getNewPath)
                    .filter(p -> !p.equals("/dev/null"))
                    .toList();
            }
        }
    }

    // ─── Area Routing ──────────────────────────────────────────────────

    private Set<String> areasForPath(String path) {
        Set<String> areas = new LinkedHashSet<>();
        if (path.startsWith("src/main/java/") || path.startsWith("server/")) areas.add("server");
        if (path.startsWith("web/") || path.startsWith("src/main/resources/templates/")) areas.add("web");
        if (path.startsWith("adapters/")) areas.add("adapters");
        if (path.startsWith("docs/")) areas.add("docs");
        if (path.startsWith("scripts/") || path.startsWith("bin/")) areas.add("cli-core");
        if (path.endsWith(".md") && !path.equals("README.md")) areas.add("docs");
        return areas;
    }

    private String inferTestFile(String sourceFile) {
        // src/main/java/com/example/X.java -> src/test/java/com/example/XTest.java
        if (sourceFile.startsWith("src/main/java/")) {
            return sourceFile
                .replace("src/main/java/", "src/test/java/")
                .replace(".java", "Test.java");
        }
        return null;
    }

    private boolean isEnvAllowed(String var) {
        String val = System.getenv(var);
        return "1".equals(val) || "true".equalsIgnoreCase(val);
    }

    // ─── Result Record ─────────────────────────────────────────────────

    public record PolicyResult(boolean blocked, List<String> areas, List<String> messages) {}
}
