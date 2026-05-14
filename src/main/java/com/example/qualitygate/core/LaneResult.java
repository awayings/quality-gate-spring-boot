package com.example.qualitygate.core;

/**
 * Result of executing a single lane.
 */
public record LaneResult(
    String laneId,
    Status status,
    Integer exitCode,
    String skipReason,
    String error,
    String output
) {
    public enum Status {
        PASSED, FAILED, SKIPPED, ERROR
    }

    public static LaneResult passed(String laneId) {
        return new LaneResult(laneId, Status.PASSED, 0, null, null, null);
    }

    public static LaneResult passed(String laneId, String output) {
        return new LaneResult(laneId, Status.PASSED, 0, null, null, output);
    }

    public static LaneResult failed(String laneId, int exitCode) {
        return new LaneResult(laneId, Status.FAILED, exitCode, null, null, null);
    }

    public static LaneResult failed(String laneId, int exitCode, String output) {
        return new LaneResult(laneId, Status.FAILED, exitCode, null, null, output);
    }

    public static LaneResult skipped(String laneId, String reason) {
        return new LaneResult(laneId, Status.SKIPPED, null, reason, null, null);
    }

    public static LaneResult error(String laneId, String error) {
        return new LaneResult(laneId, Status.ERROR, null, null, error, null);
    }
}
