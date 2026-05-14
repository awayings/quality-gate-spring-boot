package com.example.qualitygate.coverage;

/**
 * Coverage metrics for a single scope (module/package group).
 */
public record ScopeCoverage(double lines, double functions, double statements, double branches) {
}
