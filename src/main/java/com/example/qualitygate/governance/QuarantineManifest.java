package com.example.qualitygate.governance;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * Quarantine manifest root.
 */
public record QuarantineManifest(
    @JsonProperty("quarantined") List<QuarantineEntry> quarantined
) {
}
