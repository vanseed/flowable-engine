# AGENTS.md

此文件为 Qoder (qoder.com) 在此代码库中工作时提供指导。

## 项目概述

Flowable 是一个企业级 BPM (业务流程管理) 平台，用 Java 编写，支持 BPMN 2.0、CMMN (案例管理)、DMN (决策管理) 等标准。

- **版本**: 6.8.2
- **许可证**: Apache v2.0  
- **Java 版本**: JDK 17 (pom.xml 中指定)
- **框架**: Spring Framework 6.2.1, Spring Boot 3.4.1

## 构建和测试命令

### Windows 环境

```bash
# 快速安装（跳过测试和文档生成）
mvnw.cmd install -DskipTests -Dmaven.javadoc.skip=true

# 运行所有测试
mvnw.cmd verify -Pdistro,ui

# 运行特定模块的测试
mvnw.cmd test -pl modules/flowable-engine

# 运行单个测试类
mvnw.cmd test -Dtest=ProcessEngineTest -pl modules/flowable-engine

# 针对特定数据库测试（如 PostgreSQL）
mvnw.cmd test -Ppostgresql -Djdbc.url=jdbc:postgresql://localhost/flowable

# 运行带异步历史的测试
mvnw.cmd test -Pcfghistoryasync -pl modules/flowable-engine
```

### Unix/Linux 环境

```bash
# 快速安装
./mvnw install -DskipTests -Dmaven.javadoc.skip=true

# 其他命令将 mvnw.cmd 替换为 ./mvnw 即可
```

## 架构概览

### 核心引擎层次结构

Flowable 采用多引擎架构，每个引擎负责特定领域：

| 引擎 | 核心模块 | 职责 |
|------|---------|------|
| **BPMN 引擎** | `flowable-engine` | 业务流程执行、流程实例管理 |
| **CMMN 引擎** | `flowable-cmmn-engine` | 案例管理、动态任务编排 |
| **DMN 引擎** | `flowable-dmn-engine` | 决策表执行、规则引擎 |
| **Form 引擎** | `flowable-form-engine` | 表单定义、表单数据处理 |
| **IDM 引擎** | `flowable-idm-engine` | 用户、组、权限管理 |
| **Content 引擎** | `flowable-content-engine` | 文档和附件存储 |
| **Event Registry** | `flowable-event-registry` | 事件定义、发布订阅 |
| **App 引擎** | `flowable-app-engine` | 应用部署、版本管理 |

### 模块命名约定

每个引擎遵循一致的模块分层结构：

```
flowable-<engine>-model         # 领域模型（BPMN/CMMN/DMN 定义）
flowable-<engine>-api            # 公共 API 接口
flowable-<engine>-engine         # 引擎核心实现
flowable-<engine>-rest           # REST API 端点
flowable-<engine>-spring         # Spring 集成
flowable-<engine>-spring-configurator  # Spring 自动配置
flowable-<engine>-converter      # XML/JSON 转换器
flowable-<engine>-image-generator # 图形生成器
```

### 共享服务层

以下服务模块被多个引擎共享：

- **`flowable-engine-common`**: 所有引擎的通用基础设施
- **`flowable-task-service`**: 任务管理（人工任务、服务任务）
- **`flowable-job-service`**: 异步作业执行、定时器、重试机制
- **`flowable-variable-service`**: 流程变量存储和类型处理
- **`flowable-batch-service`**: 批量操作支持
- **`flowable-entitylink-service`**: 实体间关联关系
- **`flowable-identitylink-service`**: 候选人、候选组链接
- **`flowable-eventsubscription-service`**: 事件订阅管理

### 核心设计模式

1. **命令模式 (Command Pattern)**
   - 所有数据库操作封装为 `Command` 对象
   - 通过 `CommandExecutor` 在事务上下文中执行
   - 位置: `org.flowable.engine.impl.interceptor.Command`

2. **实体管理器模式**
   - 每种实体类型有对应的 `EntityManager`
   - 负责 CRUD 操作、缓存管理
   - 位置: `org.flowable.engine.impl.persistence.entity`

3. **配置器模式 (Configurator Pattern)**
   - 引擎通过 `EngineConfigurator` 组合
   - 支持模块化、按需加载引擎
   - 位置: `org.flowable.*.configurator`

4. **监听器链模式**
   - 流程执行事件通过监听器链传播
   - 支持全局监听器和任务级监听器

## 关键技术栈

| 组件 | 版本 | 用途 |
|------|------|------|
| MyBatis | 3.5.16 | 持久层 ORM |
| Liquibase | 4.30.0 | 数据库版本管理 |
| HikariCP | 6.2.1 | 数据库连接池 |
| Jackson | 2.18.2 | JSON 序列化 |
| JUnit 4/5 | 4.13.2 / 5.11.4 | 单元测试 |
| Mockito | 5.14.2 | Mock 框架 |
| TestContainers | 1.20.4 | 集成测试（数据库容器） |
| Camel | 4.9.0 | 企业集成 |
| CXF | 4.1.0 | Web 服务 |

## Maven Profiles

| Profile | 作用 |
|---------|------|
| `distro` | 构建完整发行版（包含所有模块） |
| `ui` | 包含 UI 前端模块（Modeler、Admin、Task、IDM） |
| `deploy` | Maven Central 部署配置 |
| `postgresql`, `mysql`, `oracle` 等 | 针对特定数据库运行测试 |
| `cfghistoryasync` | 启用异步历史模式测试 |
| `coverage` | 生成 JaCoCo 代码覆盖率报告 |
| `check` | 构建核心模块（用于 CI 快速检查） |

## 项目结构

```
flowable/
├── modules/                    # 116+ 个子模块
│   ├── flowable-engine/       # BPMN 引擎核心
│   ├── flowable-cmmn-engine/  # CMMN 引擎核心
│   ├── flowable-dmn-engine/   # DMN 引擎核心
│   ├── flowable-ui/           # Web UI 应用
│   ├── flowable5-*/           # Activiti 5 兼容层
│   └── ...
├── docs/                      # 文档（用户指南、API 文档）
├── k8s/                       # Kubernetes 部署配置
├── docker/                    # Docker 镜像定义
├── pom.xml                    # 根 POM（依赖管理）
└── mvnw / mvnw.cmd           # Maven Wrapper
```

## 数据库支持

Flowable 支持以下数据库（通过 MyBatis 和 Liquibase）：

- H2 (默认，用于测试)
- PostgreSQL
- MySQL / MariaDB
- Oracle
- Microsoft SQL Server
- DB2

每个数据库有对应的 Maven Profile 和 JDBC 驱动依赖。

## 测试策略

1. **单元测试**: 使用 JUnit 5, Mockito
2. **集成测试**: 使用 TestContainers 启动真实数据库
3. **数据库测试**: 通过 Profiles 切换数据库（`-Ppostgresql`）
4. **异步历史测试**: `cfghistoryasync` Profile

## CI/CD

GitHub Actions 工作流（`.github/workflows/`）：

- **`main.yml`**: 多 JDK 版本构建 (JDK 8, 11, 17)
- **`<database>.yml`**: 针对特定数据库的测试（postgres, mysql, oracle 等）
- **`async-history.yml`**: 异步历史模式测试

## 常见开发场景

### 修改 BPMN 引擎核心逻辑

1. 核心执行逻辑在 `modules/flowable-engine/src/main/java/org/flowable/engine/impl/`
2. 数据库实体在 `org/flowable/engine/impl/persistence/entity/`
3. Service API 实现在 `org/flowable/engine/impl/`
4. 修改后运行: `mvnw.cmd test -pl modules/flowable-engine`

### 添加 REST API 端点

1. REST 模块在 `modules/flowable-rest/`
2. 端点定义在 `org/flowable/rest/service/api/`
3. 使用 Spring MVC 注解
4. Swagger 文档自动生成

### 修改数据库 Schema

1. Liquibase 变更集在 `modules/flowable-engine/src/main/resources/org/flowable/db/liquibase/`
2. 支持增量升级和数据库特定脚本
3. 测试时使用 `databaseSchemaUpdate=true` 自动应用变更

### Spring Boot 集成

1. Spring Boot Starters 在 `modules/flowable-spring-boot/`
2. 自动配置类在 `flowable-spring-boot-starter-*/src/main/java/.../autoconfigure/`
3. 支持多引擎自动配置

## 向后兼容

- **flowable5-\*** 模块提供与 Activiti 5 的兼容层
- 允许在 Flowable 6 中运行 Activiti 5 流程定义
- 主要用于迁移场景

## 注意事项

1. **事务管理**: 所有引擎操作必须在事务中执行（通过 Command 模式保证）
2. **线程安全**: `ProcessEngine` 等引擎实例是线程安全的，可以作为单例使用
3. **异步执行**: 作业通过 `JobExecutor` 异步处理，测试时需要手动触发或使用同步模式
4. **变量类型**: 支持多种变量类型（String, Integer, Date, Serializable 等），通过 `VariableType` 扩展
