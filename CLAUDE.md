# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

Flowable 是一个用 Java 编写的工作流和业务流程管理 (BPM) 平台，支持 BPMN 2.0、CMMN、DMN 等标准。

- **版本**: 6.8.1
- **许可证**: Apache v2.0
- **Java 版本**: JDK 8+
- **框架**: Spring Framework 5.3.32, Spring Boot 2.7.18

## Build Commands

```bash
# 安装项目（跳过测试，用于快速设置）
./mvnw install -DskipTests -Dmaven.javadoc.skip=true

# 运行所有测试
./mvnw verify -Pdistro,ui

# 运行特定模块的测试
./mvnw test -pl modules/flowable-engine

# 运行单个测试类
./mvnw test -Dtest=ProcessEngineTest -pl modules/flowable-engine

# 运行带异步历史的测试
./mvnw test -Pcfghistoryasync -pl modules/flowable-engine

# 针对特定数据库测试（如 PostgreSQL）
./mvnw test -Ppostgresql -Djdbc.url=jdbc:postgresql://localhost/flowable
```

## Architecture

### 核心引擎

| 引擎 | 模块 | 用途 |
|------|------|------|
| BPMN | flowable-engine | 业务流程执行 |
| CMMN | flowable-cmmn-engine | 案例管理 |
| DMN | flowable-dmn-engine | 决策管理 |
| Form | flowable-form-engine | 表单处理 |
| IDM | flowable-idm-engine | 身份管理 |
| Content | flowable-content-engine | 内容存储 |
| Event Registry | flowable-event-registry | 事件处理 |

### 模块结构模式

每个引擎遵循相同的模块结构：
- `flowable-*-api` - 公共 API 接口
- `flowable-*-engine` - 引擎实现
- `flowable-*-rest` - REST API
- `flowable-*-spring` - Spring 集成
- `flowable-*-configurator` - 配置器（用于引擎组合）

### 服务层模块

- `flowable-task-service` - 任务管理
- `flowable-job-service` - 异步作业执行
- `flowable-variable-service` - 变量存储
- `flowable-batch-service` - 批量操作
- `flowable-entitylink-service` - 实体关联
- `flowable-identitylink-service` - 身份关联

### 设计模式

- **命令模式**: 所有数据库操作通过 Command 对象执行，在事务中运行
- **实体管理器模式**: 通过 EntityManager 管理实体
- **配置器模式**: 引擎通过 Configurator 组合，支持模块化部署

## Key Technologies

| 组件 | 版本 |
|------|------|
| MyBatis | 3.5.10 |
| Liquibase | 4.9.0 |
| HikariCP | 4.0.3 |
| Jackson | 2.13.5 |
| JUnit 4/5 | 4.13.2 / 5.9.3 |
| Mockito | 4.0.0 |
| TestContainers | 1.18.3 |

## Maven Profiles

| Profile | 用途 |
|---------|------|
| `distro` | 完整分发构建 |
| `ui` | 包含 UI 模块 |
| `cfghistoryasync` | 启用异步历史测试 |
| `postgresql`, `mysql`, `oracle` 等 | 特定数据库测试 |

## Module Count

项目包含 116 个子模块，位于 `modules/` 目录下。`flowable5-*` 模块提供与旧版 Activiti 5 的向后兼容。

## CI/CD

GitHub Actions 工作流位于 `.github/workflows/`：
- `main.yml` - 主构建（JDK 8, 11, 13, 17）
- `postgres.yml`, `mysql.yml`, `oracle.yml` 等 - 数据库特定测试
- `async-history.yml` - 异步历史模式测试
