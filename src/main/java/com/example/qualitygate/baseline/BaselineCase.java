package com.example.qualitygate.baseline;

import java.util.List;

/**
 * L5: Baseline case definition — standardized agent capability test.
 *
 * <p>Equivalent to JS {@code baselineCases} in baseline/cases.ts.
 */
public record BaselineCase(
    String id,
    String title,
    String fixture,
    String prompt,
    String mode,
    List<String> requiredCapabilities,
    long timeoutMs,
    BaselineVerify verify
) {

    public record BaselineVerify(
        List<List<String>> commands,
        List<String> requiredFiles,
        List<String> forbiddenFiles
    ) {}
}
