package com.example.qualitygate.governance;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.LocalDate;

/**
 * Single quarantine entry.
 */
public record QuarantineEntry(
    String id,
    String path,
    String reason,
    String owner,
    @JsonProperty("reviewAfter") LocalDate reviewAfter,
    @JsonProperty("exitCriteria") String exitCriteria
) {
}
