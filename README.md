# Quality Gate Spring Boot

多层质量门禁框架的 **Maven + Spring Boot** 实现。移植自 TypeScript 版本，保持相同的五层架构和核心理念。

## 五层架构

```
┌─────────────────────────────────────────────────────────────┐
│                    QUALITY GATE SYSTEM                       │
├─────────────────────────────────────────────────────────────┤
│  L1: CHANGE POLICY    →  Git diff 分析，区域路由            │
│  L2: LOCAL CHECKS     →  Maven 测试/编译 按模块执行          │
│  L3: COVERAGE GATE    →  JaCoCo 阈值 + 棘轮 + 增量覆盖       │
│  L4: GOVERNANCE       →  隔离区清单 + 策略自检               │
│  L5: LIVE VALIDATION  →  基线用例 + 冒烟测试                 │
├─────────────────────────────────────────────────────────────┤
│  OUTPUT: Markdown report + JSON + JUnit XML                 │
└─────────────────────────────────────────────────────────────┘
```

## 快速开始

### 1. 添加到你的 Spring Boot 项目

**方式 A：作为 Maven 依赖**

```xml
<dependency>
    <groupId>com.example</groupId>
    <artifactId>quality-gate-spring-boot</artifactId>
    <version>1.0.0-SNAPSHOT</version>
    <scope>test</scope>
</dependency>
```

**方式 B：直接复制代码**

将 `src/main/java/com/example/qualitygate` 复制到你的项目 `src/main/java` 下。

### 2. 配置

在 `application.yml` 或 `application.properties`：

```yaml
gate:
  mode: pr                    # pr | baseline | release
  allow-live: false           # 是否允许调用外部服务
  coverage-thresholds-path: scripts/quality-gate/coverage-thresholds.json
  coverage-baseline-path: scripts/quality-gate/coverage-baseline.json
  quarantine-path: scripts/quality-gate/quarantine.json
```

### 3. 运行

```bash
# PR 模式（快速）
mvn spring-boot:run -Dspring-boot.run.arguments=--gate.mode=pr

# 或通过 Java 直接运行
java -jar target/quality-gate-spring-boot-*.jar --gate.mode=pr

# Baseline 模式（含线上验证）
mvn spring-boot:run -Dspring-boot.run.arguments="--gate.mode=baseline,--gate.allow-live=true"

# Release 模式（全面）
mvn spring-boot:run -Dspring-boot.run.arguments="--gate.mode=release,--gate.allow-live=true"
```

### 4. Maven Profile 方式（推荐）

```bash
# PR 模式
mvn verify -P gate-pr

# Baseline 模式
mvn verify -P gate-baseline

# Release 模式
mvn verify -P gate-release
```

## 覆盖率数据来源

### 模式A：本地开发（提交前）

```bash
# 1. 跑测试生成 JaCoCo XML
mvn test

# 2. quality-gate 自动读取 target/site/jacoco/jacoco.xml
mvn spring-boot:run -Dspring-boot.run.arguments=--gate.mode=pr
```

**流程：**
```
mvn test → JaCoCo XML → QualityGate 解析 → 生成报告
```

### 模式B：CI/CD 流水线（推荐）

```yaml
# .github/workflows/quality-gate.yml
jobs:
  quality-gate:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - name: Run tests with JaCoCo
        run: mvn test jacoco:report
      - name: Run Quality Gate
        run: mvn spring-boot:run -Dspring-boot.run.arguments=--gate.mode=pr
```

**流程：**
```
提交代码 → CI 跑 mvn test → JaCoCo XML → QualityGate 解析 → 生成报告 → 上传 Artifact
```

### Scope 映射配置

修改 `JacocoXmlParser.inferScope()` 适配你的包结构：

```java
private String inferScope(String packageName) {
    if (packageName.contains(".order.")) return "order-service";
    if (packageName.contains(".payment.")) return "payment-service";
    if (packageName.contains(".user.")) return "user-service";
    return "other";
}
```

## 配置文件

### coverage-thresholds.json

```json
{
  "schemaVersion": 1,
  "minimums": {
    "server-api": { "lines": 50, "functions": 50, "branches": 30, "statements": 50 }
  },
  "targets": {
    "server-api": { "lines": 80, "functions": 80, "statements": 80 }
  },
  "changedLines": { "minimumPercent": 90 },
  "ratchet": {
    "baselinePath": "scripts/quality-gate/coverage-baseline.json",
    "allowedDropPercent": 0.5
  }
}
```

### quarantine.json

```json
{
  "quarantined": [
    {
      "id": "server:cron-scheduler",
      "path": "src/test/java/com/example/CronSchedulerTest.java",
      "reason": "Known unstable scheduler timing assertions",
      "owner": "maintainers",
      "reviewAfter": "2026-06-01",
      "exitCriteria": "Replace timing-sensitive assertions with deterministic controls"
    }
  ]
}
```

## 输出报告

每次运行后生成到 `artifacts/quality-runs/<timestamp>/`：

```
artifacts/quality-runs/
└── 2026-05-13T12-00-00-000Z/
    ├── report.md      # 人类可读摘要
    ├── report.json    # 机器可读
    └── junit.xml      # CI 兼容
```

## Lane 过滤

```bash
# 只运行指定 lane
java -jar app.jar --gate.mode=pr --gate.only=server-checks --gate.only=coverage

# 跳过指定 lane
java -jar app.jar --gate.mode=pr --gate.skip=docs-checks

# 前缀通配
java -jar app.jar --gate.mode=baseline --gate.only=provider-smoke:*
```

## 环境变量覆盖

```bash
ALLOW_CLI_CORE_CHANGE=1          # 绕过 CLI core 变更阻断
ALLOW_MISSING_TESTS=1            # 绕过缺失测试阻断
ALLOW_COVERAGE_BASELINE_CHANGE=1 # 绕过覆盖率阈值变更阻断
```

## CI/CD 集成

### GitHub Actions PR 检查

将 `.github/workflows/` 下的 workflow 复制到你的项目：

| Workflow | 适用场景 | 特点 |
|----------|----------|------|
| `quality-gate.yml` | 完整五层检查 | 分阶段并行，PR 评论详细报告 |
| `quality-gate-simple.yml` | 快速接入 | 单 job，配置简单 |

#### 完整版效果

PR 中会收到三条评论：
1. **Change Analysis** — 变更范围、CLI core 检测、测试缺失提醒
2. **Coverage Result** — 覆盖率详细报告
3. **Final Report** — 五层汇总，通过/失败状态

#### 使用方式

```bash
# 1. 复制 workflow 到你的项目
cp .github/workflows/quality-gate-simple.yml /your-project/.github/workflows/

# 2. 确保项目有 JaCoCo 和 Quality Gate 依赖
# 3. 提交后，PR 会自动触发检查
```

### GitLab CI

```yaml
# .gitlab-ci.yml
quality-gate:
  stage: test
  image: maven:3.9-eclipse-temurin-21
  script:
    - mvn test jacoco:report -q
    - mvn spring-boot:run -Dspring-boot.run.arguments=--gate.mode=pr
  artifacts:
    reports:
      junit: target/surefire-reports/*.xml
    paths:
      - artifacts/quality-runs/
  rules:
    - if: $CI_PIPELINE_SOURCE == "merge_request_event"
```

### 本地预提交检查（可选）

```bash
# .git/hooks/pre-commit
#!/bin/bash
mvn test jacoco:report -q && \
mvn spring-boot:run -Dspring-boot.run.arguments=--gate.mode=pr
if [ $? -ne 0 ]; then
    echo "❌ Quality gate failed — commit aborted"
    exit 1
fi
```

| 特性 | TS 版本 | Java/Spring Boot 版本 |
|------|---------|----------------------|
| 执行引擎 | Node.js spawn | Apache Commons Exec |
| Git 操作 | child_process | JGit |
| 覆盖率 | Istanbul/nyc | JaCoCo |
| 静态检查 | ESLint | SpotBugs + Checkstyle |
| 配置 | JSON + 环境变量 | YAML + Spring Boot Properties |
| 报告格式 | Markdown/JSON/JUnit | 相同 |
| 模式系统 | CLI args | CLI args + Maven Profiles |
