package com.example.qualitygate;

import com.example.qualitygate.config.QualityGateProperties;
import com.example.qualitygate.core.LaneResult;
import com.example.qualitygate.runner.GateRunner;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 集成测试：验证 GateRunner 在 Spring Boot 上下文中的行为
 */
@SpringBootTest(classes = com.example.qualitygate.core.QualityGateApplication.class)
class QualityGateApplicationTest {

    @Autowired
    private GateRunner gateRunner;

    @Autowired
    private QualityGateProperties properties;

    @Test
    void contextLoads() {
        assertNotNull(gateRunner);
        assertNotNull(properties);
    }

    @Test
    void prMode_runsWithoutError() {
        // PR 模式下运行（不依赖 git 仓库，部分 lane 会跳过或失败）
        List<LaneResult> results = gateRunner.runGate("pr", false);

        assertNotNull(results);
        assertFalse(results.isEmpty());

        // 验证结果结构
        for (LaneResult result : results) {
            assertNotNull(result.laneId());
            assertNotNull(result.status());
        }
    }

    @Test
    void properties_boundCorrectly() {
        assertEquals("pr", properties.getMode());
        assertFalse(properties.isAllowLive());
        assertEquals("scripts/quality-gate/coverage-thresholds.json", properties.getCoverageThresholdsPath());
    }
}
