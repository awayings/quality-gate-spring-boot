package com.example.qualitygate.coverage;

import java.util.List;

/**
 * Defines which source files belong to which coverage bucket.
 *
 * <p>Equivalent to JS {@code CoverageScope} in coverage.js.
 */
public record CoverageScope(
    String id,
    String title,
    List<String> includePrefixes,
    List<String> excludeSuffixes
) {
}
