package com.example.qualitygate.governance;

import com.example.qualitygate.config.QualityGateProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * L4: Quarantine Governance — validates quarantined tests manifest.
 *
 * <p>Equivalent to JS {@code quarantine.js}.
 */
@Component
public class QuarantineValidator {

    private static final Logger log = LoggerFactory.getLogger(QuarantineValidator.class);

    private final QualityGateProperties props;
    private final ObjectMapper mapper;

    public QuarantineValidator(QualityGateProperties props, ObjectMapper mapper) {
        this.props = props;
        this.mapper = mapper;
    }

    public ValidationResult validate() throws IOException {
        log.info("🔒 Quarantine Governance: Validating quarantined tests...");

        Path quarantinePath = Path.of(props.getQuarantinePath());
        QuarantineManifest manifest;

        if (!Files.exists(quarantinePath)) {
            log.info("✅ No quarantine manifest found. Creating default...");
            Files.createDirectories(quarantinePath.getParent());
            manifest = new QuarantineManifest(List.of());
            mapper.writeValue(quarantinePath.toFile(), manifest);
            return new ValidationResult(true, 0, List.of());
        }

        manifest = mapper.readValue(quarantinePath.toFile(), QuarantineManifest.class);
        if (manifest.quarantined() == null) {
            manifest = new QuarantineManifest(List.of());
        }

        List<String> errors = new ArrayList<>();
        for (QuarantineEntry entry : manifest.quarantined()) {
            if (entry.id() == null || entry.id().isBlank()) {
                errors.add("Entry missing id");
            }
            if (entry.path() == null || entry.path().isBlank()) {
                errors.add("Entry " + entry.id() + " missing path");
            }
            if (entry.reason() == null || entry.reason().isBlank()) {
                errors.add("Entry " + entry.id() + " missing reason");
            }
            if (entry.owner() == null || entry.owner().isBlank()) {
                errors.add("Entry " + entry.id() + " missing owner");
            }
            if (entry.reviewAfter() == null) {
                errors.add("Entry " + entry.id() + " missing reviewAfter");
            } else {
                if (entry.reviewAfter().isBefore(LocalDate.now())) {
                    errors.add("Entry " + entry.id() + ": EXPIRED (reviewAfter "
                        + entry.reviewAfter() + " is in the past)");
                }
            }
            if (entry.exitCriteria() == null || entry.exitCriteria().isBlank()) {
                errors.add("Entry " + entry.id() + " missing exitCriteria");
            }
        }

        if (!errors.isEmpty()) {
            log.error("❌ Quarantine validation FAILED:");
            for (String e : errors) log.error("  - {}", e);
            return new ValidationResult(false, manifest.quarantined().size(), errors);
        }

        log.info("✅ Quarantine valid: {} entries, all within review window",
            manifest.quarantined().size());
        return new ValidationResult(true, manifest.quarantined().size(), List.of());
    }

    public record ValidationResult(boolean valid, int entryCount, List<String> errors) {}
}
