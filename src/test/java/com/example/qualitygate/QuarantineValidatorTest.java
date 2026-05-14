package com.example.qualitygate;

import com.example.qualitygate.config.QualityGateProperties;
import com.example.qualitygate.governance.QuarantineEntry;
import com.example.qualitygate.governance.QuarantineManifest;
import com.example.qualitygate.governance.QuarantineValidator;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Self-tests for quarantine governance logic.
 */
class QuarantineValidatorTest {

    @Test
    void validManifest_passes(@TempDir Path tempDir) throws Exception {
        var props = new QualityGateProperties();
        props.setQuarantinePath(tempDir.resolve("quarantine.json").toString());

        var manifest = new QuarantineManifest(java.util.List.of(
            new QuarantineEntry(
                "server:cron-scheduler",
                "src/test/java/com/example/CronSchedulerTest.java",
                "Known unstable scheduler timing assertions",
                "maintainers",
                LocalDate.now().plusMonths(1),
                "Replace timing-sensitive assertions with deterministic controls"
            )
        ));

        var mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        mapper.writeValue(Path.of(props.getQuarantinePath()).toFile(), manifest);

        var validator = new QuarantineValidator(props, mapper);
        var result = validator.validate();

        assertTrue(result.valid());
        assertEquals(1, result.entryCount());
    }

    @Test
    void expiredEntry_fails(@TempDir Path tempDir) throws Exception {
        var props = new QualityGateProperties();
        props.setQuarantinePath(tempDir.resolve("quarantine.json").toString());

        var manifest = new QuarantineManifest(java.util.List.of(
            new QuarantineEntry(
                "server:expired",
                "src/test/java/com/example/ExpiredTest.java",
                "Expired test",
                "maintainers",
                LocalDate.now().minusDays(1),  // Expired!
                "Fix and remove"
            )
        ));

        var mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        mapper.writeValue(Path.of(props.getQuarantinePath()).toFile(), manifest);

        var validator = new QuarantineValidator(props, mapper);
        var result = validator.validate();

        assertFalse(result.valid());
        assertTrue(result.errors().stream().anyMatch(e -> e.contains("EXPIRED")));
    }
}
