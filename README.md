# java-admin-starter

模块化单体架构的 Java 后端项目，基于 Spring Boot 3.x + MyBatis-Plus + MySQL 8。当前 `main` 分支内置本地 IAM 管理后台基础能力，不依赖网关 SSO 承接登录鉴权。

## 当前完成状态

- 当前工作分支：`main`
- `boot` / `core` / `iam` / `system` 底座已完成。
- `dev` profile 支持通过 `JAVA_ADMIN_STARTER_DATASOURCE_*` 环境变量连接独立 MySQL；未配置时回退到仓库根目录 `compose.yaml` 的本地 MySQL。
- `iam` 已落地本地登录、JWT、refresh token 轮换、员工、部门、角色、菜单/按钮权限、数据权限、登录日志和操作日志。
- `system` 承载后台系统管理与平台能力：全局字典、导出中心、文件存储。
- 文件存储支持 `local` / `qiniu` / `minio` 三种 provider，通过配置切换。
- 动态查询 DSL 已在 `core` 落地，当前接入全局字典类型、字典项和导出记录分页场景；IAM 员工、角色、登录日志和操作日志分页保留已发布平铺契约，新增分页和组合查询使用 DSL。
- 顶层模块边界约定为：`boot` 负责启动，`core` 负责底层通用能力与原生抽象，`iam` 承载本地身份权限，`system` 承载系统管理与平台能力，`{biz}` 承载具体业务。
- 模块目录名与 Maven `artifactId` 保持一致，统一使用仓库内语义名，不重复添加 `admin-` 或项目名前缀；管理后台命名空间由仓库名、`groupId` 和 Java 包名表达。
- 仓库基线 Maven `groupId` 与 Java 根包统一使用 `com.oigit.admin`；通过初始化脚本生成业务项目时，由 `--package` 替换为目标项目命名空间。

## 架构总览

```
                         HTTP / Bearer JWT
                                │
                                ▼
┌──────────────────────────────────────────────────────────────────────────────┐
│                                     boot                                     │
│                       Spring Boot 启动 · 配置装配 · Bean 扫描                 │
├──────────────────────────────────────────────────────────────────────────────┤
│                                                                              │
│  ┌─────────────────────────────┐  ┌───────────────────────────────────────┐  │
│  │             iam             │  │                system                 │  │
│  │       本地身份与权限          │  │       系统管理与平台能力               │  │
│  │  auth / staff / dept / role  │  │  dict / export / file                │  │
│  │  menu / permission / logs    │  │  local / qiniu / minio providers     │  │
│  └──────────────┬──────────────┘  └───────────────────┬───────────────────┘  │
│                 │                                      │                      │
│                 └──────────────┬───────────────────────┘                      │
│                                ▼                                              │
│                         ┌────────────────┐                                    │
│                         │      core      │                                    │
│                         │ R / Exception  │                                    │
│                         │ Trace / Query  │                                    │
│                         │ Export SPI     │                                    │
│                         │ MyBatis config │                                    │
│                         └────────────────┘                                    │
│                                                                              │
└───────────────────────────────┬──────────────────────────────────────────────┘
                                │
                ┌───────────────┴────────────────┐
                ▼                                ▼
          ┌──────────┐                    ┌──────────────┐
          │ MySQL 8  │                    │ 对象存储      │
          │ Flyway   │                    │ Local/Qiniu/ │
          │ tables   │                    │ MinIO        │
          └──────────┘                    └──────────────┘
```

**模块依赖方向**：

```
boot
   ├──▶ iam ─────▶ core
   │          └───────▶ MySQL 8
   │
   └──▶ system ──▶ core
              ├──────▶ iam（权限标注）
              ├──────▶ MySQL 8
              └──────▶ 对象存储（Local / Qiniu / MinIO）
```

**模块内调用链路**：

```
Controller → AppService → Domain
                           ↑
                  Infra implements port
                           ↓
                         Mapper
                  （按需复用 IService/ServiceImpl）
```

## 项目结构

```
java-admin-starter/
├── pom.xml                                          # 根 POM：依赖版本管理与模块聚合
├── README.md                                        # 项目说明文档
├── AGENTS.md                                        # AI agent 基础规范
├── CLAUDE.md                                        # Claude Code 配置
├── lefthook.yml                                     # Git Hook 配置
├── compose.yaml                                     # 本地开发 MySQL 编排
├── .agents/
│   └── skills/
│       └── oig-java-development/                    # AI Java 开发规范 skill 与按需加载 references
│
├── .github/workflows/
│   └── verify.yml                                   # Maven、迁移差异与脚本回归检查
│
├── scripts/
│   ├── check-migrations.sh                          # Flyway migration 约束检查脚本
│   ├── tests/test_check_migrations.sh                # 临时 Git 仓库迁移保护回归
│   └── start-dev.sh                                 # 检查 Docker/MySQL 并启动 dev 服务
│
├── docs/
│   └── prd/                                         # 当前产品需求基线
│
├── boot/                                            # 启动模块：Spring Boot 装配、配置、启动入口
│   └── src/
│       ├── main/
│       │   ├── java/com/oigit/admin/boot/
│       │   │   ├── AdminBootApplication.java         # 启动类
│       │   │   └── config/                          # OpenAPI 等启动层配置
│       │   └── resources/
│       │       ├── application.yml                  # 通用配置
│       │       ├── application-dev.yml              # dev 环境
│       │       ├── application-test.yml             # test 环境
│       │       ├── logback-spring.xml               # 日志配置
│       │       └── db/migration/                    # Flyway SQL 迁移脚本
│       └── test/
│           ├── java/com/oigit/admin/boot/                  # 启动层契约、OpenAPI、Flyway 与 IAM 集成测试
│           └── resources/                           # 测试 profile 与 Mockito 配置
│
├── core/                                            # 全局共享基础设施与业务无关的底层抽象
│   └── src/main/java/com/oigit/admin/core/
│       ├── web/                                     # R<T>、PageReqDTO、PageResult
│       ├── exception/                               # 错误码、BizException、全局异常处理
│       ├── validation/                              # Bean Validation 集成
│       ├── jackson/                                 # Jackson 全局配置
│       ├── trace/                                   # TraceId 过滤器与 MDC
│       ├── logging/                                 # HTTP 完成日志、脱敏与限长缓存
│       ├── operator/                                # 操作人上下文、IP 解析端口与可选网关过滤器
│       ├── translation/                             # 审计、字典和主数据批量翻译引擎
│       ├── mybatis/                                 # MyBatis-Plus 配置、审计字段自动填充
│       ├── export/                                  # 导出框架 SPI 与通用模型
│       └── query/                                   # 动态查询 DSL 框架
│
├── iam/                                             # 本地 IAM 模块：认证、员工、部门、角色、菜单、权限和日志
│   └── src/main/java/com/oigit/admin/iam/
│       ├── controller/                              # IAM HTTP 接口
│       ├── dto/
│       │   ├── req/                                 # 独立请求 DTO，保留已发布 JSON/schema
│       │   └── rsp/                                 # 独立响应 DTO
│       ├── app/                                     # 事务边界与流程编排
│       ├── domain/                                  # model/query/repository/gateway/service
│       ├── infra/
│       │   ├── persistence/                         # Entity、Mapper 与 Repository 适配
│       │   ├── security/                            # Spring Security、JWT/密码与权限切面适配
│       │   ├── config/                              # IAM 配置与装配
│       │   └── request/                             # 可信代理客户端 IP 解析
│       ├── annotation/                              # 权限与操作日志标注
│       └── enums/                                   # IAM 错误码和业务枚举
│
└── system/                                          # 系统管理与平台能力模块
    └── src/main/java/com/oigit/admin/
        ├── dict/                                    # 全局字典
        ├── export/                                  # 导出领域模型、编排与记录持久化适配
        └── file/                                    # 文件领域规则、存储端口与 provider 适配
```

## 模块职责

| 模块 | 职责 | 约束 |
|------|------|------|
| `boot` | Spring Boot 启动、配置装配、Bean 扫描 | 不写业务逻辑 |
| `core` | 全局通用基础设施，以及与具体业务解耦的底层原生抽象 | 不放具体业务流程编排、不落具体业务表、不承载具体业务场景语义 |
| `iam` | 本地身份与权限能力，负责认证、员工、部门、角色、菜单、权限、数据权限和审计日志 | 不依赖 SSO；不放通用主数据或第三方 provider |
| `system` | 后台系统管理与平台能力，负责全局字典、导出中心、文件存储等能力 | 外部厂商 SDK 只能出现在对应 provider 适配层 |
| `{biz}` | 其余具体业务模块 | 只放本业务域实现；如需导出、文件、字典等能力，应复用 `core/system` 提供的基础抽象与平台服务 |

## 技术栈

| 领域 | 选型 | 版本约束 |
|------|------|----------|
| JDK | 17 | 固定 |
| 框架 | Spring Boot | 3.x |
| ORM | MyBatis-Plus | 锁定明确版本 |
| 数据库 | MySQL | 8 |
| 数据库迁移 | Flyway | 锁定明确版本 |
| 接口文档 | OpenAPI 3 + Knife4j | 锁定明确版本 |
| JSON | Jackson（Spring Boot 默认） | - |
| 连接池 | HikariCP（Spring Boot 默认） | - |
| 测试 | JUnit 5 + Spring Boot Test + ArchUnit | - |
| 鉴权 | 本地 IAM + Spring Security + JWT | access token 只承载员工身份，权限快照每次请求加载 |

所有依赖版本统一锁定，禁止使用 `LATEST`、`RELEASE` 或动态范围。

## 通用平台模块

操作审计、调度中心和工作日历的接入、权限及运行边界见 [模块说明](docs/platform-modules.md)。

## 工程规范

- 详细开发规范位于 `.agents/skills/oig-java-development/`。
- 每个独立开发任务首次修改文件前，先读取一次 `SKILL.md`，再按改动类型读取对应 `references/`。
- 当前任务中，已读取的 `SKILL.md` 和对应 reference 可直接复用，无需在每次文件修改或提交前重复读取。
- 仅在新增改动类型、当前任务明确修改了相应规范文件，或当前上下文已无法保留其完整内容时，补读或重新读取。

核心入口：

- 架构边界、模块职责、调用链、操作人与文件/导出架构：`.agents/skills/oig-java-development/references/architecture-boundaries.md`
- API、错误码、命名、枚举、数据规范与对象模型：`.agents/skills/oig-java-development/references/api-and-modeling-contracts.md`
- 分页查询和条件查询：`.agents/skills/oig-java-development/references/dynamic-query-dsl.md`
- Flyway 数据库迁移：`.agents/skills/oig-java-development/references/database-migrations.md`
- 验证命令、跨模块测试与完成标准：`.agents/skills/oig-java-development/references/verification.md`

README 只保留项目说明、架构概览、启动方式和关键入口，避免开发规范与项目介绍混在一起。

业务能力内部统一采用 `controller / dto(req,rsp) / app / domain / infra / enums` 分层。`AppService`
负责用例编排和事务边界，持久化调用下沉到 `infra/persistence`；MyBatis-Plus
`IService/ServiceImpl` 只能作为 Infra 实现使用。详细设计见
[能力分层与翻译架构](docs/architecture/2026-08-04-capability-layering-and-translation.md)。

审计字段保留 `createById/updateById`，响应另提供批量翻译后的 `createByName/updateByName`。
字典值在普通页面响应中保持编码，由前端批量字典组件显示名称；导出场景由后端翻译。所有翻译先收集、去重，
再按类型批量查询，禁止逐行或逐单元格查询。

HTTP 请求完成日志由 `core/logging` 统一输出并携带 `traceId`，正文执行类型过滤、字段脱敏和大小限制。
userId 只读取认证请求属性；纯格式校验的网关头不构成认证身份。
详见 [HTTP 请求日志规范](docs/architecture/2026-08-04-http-request-logging.md)。

## 启动方式

推荐使用统一启动脚本。未配置远程数据源时，脚本会检查 Docker 是否运行；macOS 会自动启动 Docker Desktop，Linux 会尝试启动 `docker.service`，随后启动本地 MySQL 并等待健康检查通过：

```bash
# 1. 配置本地 JWT 密钥（至少 32 个随机字符）
export IAM_JWT_SECRET='<从本地安全配置读取>'

# 2. 可选：使用远程独立库 java_admin_starter_iam；配置后脚本会跳过 Docker
export JAVA_ADMIN_STARTER_DATASOURCE_URL='jdbc:mysql://192.168.186.154:32425/java_admin_starter_iam?useUnicode=true&characterEncoding=UTF-8&serverTimezone=Asia/Shanghai&createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true'
export JAVA_ADMIN_STARTER_DATASOURCE_USERNAME=oig
export JAVA_ADMIN_STARTER_DATASOURCE_PASSWORD='<从本地安全配置读取>'

# 3. 检查并启动依赖，然后启动应用
./scripts/start-dev.sh
```

`dev` 默认监听 `127.0.0.1`。仅在单独启用 `dev` 时，密码校验通过后默认可直接登录，数据库中的改密标记保留。要验证首次登录或管理员重置密码后的强制改密流程，设置 `IAM_ENFORCE_PASSWORD_CHANGE=true` 后启动。其他环境及多 profile 组合始终执行 IAM 改密策略。

也可以继续手动启动：

```bash
# 1. 可选：启动本地 MySQL fallback
docker compose up -d

# 2. 先在仓库根目录构建并安装启动模块依赖的兄弟模块
mvn -pl boot -am install -DskipTests

# 3. 以 dev profile 启动应用
cd boot
mvn spring-boot:run -Dspring-boot.run.profiles=dev
```

未设置 `JAVA_ADMIN_STARTER_DATASOURCE_*` 时，本地 fallback 数据库映射如下：

| 项目 | 值 |
|------|----|
| Compose 项目标识 | `java-admin-starter-main-iam` |
| MySQL 端口 | `3300` |
| 数据库名 | `java_admin_starter_iam` |
| 用户名 | `root` |
| 密码 | `root` |

### VS Code / Cursor 调试

使用 JDK 17，并安装 [Extension Pack for Java](https://marketplace.visualstudio.com/items?itemName=vscjava.vscode-java-pack)。从仓库根目录打开工作区，等待 Maven 项目导入完成。

1. 首次配置时，将 `.env.example` 复制为 `.env.local`，填写至少 32 个随机字符的 `IAM_JWT_SECRET`；数据库默认指向上述本地 MySQL。已有 `.env.local` 时保留其中的本机配置。
2. 确认 MySQL 已启动，在“运行和调试”中选择 **启动后端（dev）**，按 `F5` 调试，或按 `Ctrl+F5` 运行。

`.vscode/launch.json` 指定 `boot` 模块与 `dev` profile，由 Java 扩展构建工作区并解析运行时依赖；本机变量通过 `envFile` 加载。共享启动配置可提交，`.env.local` 保持 Git 忽略。配置选项见 [VS Code Java 调试文档](https://code.visualstudio.com/docs/java/java-debugging#_configuration-options)。

启动后可访问接口文档：

- `http://127.0.0.1:8080/doc.html`
- `http://127.0.0.1:8080/v3/api-docs`
- `http://127.0.0.1:8080/v3/api-docs/iam`
- `http://127.0.0.1:8080/v3/api-docs/mdm-dict`
- `http://127.0.0.1:8080/v3/api-docs/file-storage`
- `http://127.0.0.1:8080/v3/api-docs/mdm-export`

### 日志客户端 IP

HTTP 完成日志通过 `core.operator.ClientIpResolver` 复用 IAM 的可信代理解析实现，与登录日志、刷新令牌和操作日志使用同一 IP 规则。没有解析实现或默认未配置可信代理时，使用 TCP 对端地址。应用部署在 Nginx、Ingress 或负载均衡之后时，必须把实际代理来源网段配置为可信代理：

```bash
export IAM_CLIENT_IP_TRUSTED_PROXY_CIDRS='127.0.0.1/32,10.20.30.0/24'
```

- 多个 IPv4/IPv6 CIDR 使用英文逗号分隔，只配置能够直连应用的真实代理网段。
- 可信代理请求按 `X-Forwarded-For`、`Forwarded`、`X-Real-IP` 的优先级解析客户端地址。
- `X-Forwarded-For` 从右向左剥离可信代理，在第一个非可信地址停止，防止客户端伪造最左侧地址。
- 禁止配置 `0.0.0.0/0` 或 `::/0`，否则等同于重新信任任意客户端提供的转发头。

当前基座业务端点范围：

- `/api/iam/auth/**`
- `/api/iam/staff/**`
- `/api/iam/dept/**`
- `/api/iam/role/**`
- `/api/iam/menu/**`
- `/api/iam/log/**`
- `/api/system/dict/global/**`
- `/api/mdm/export/**`
- `/api/file/storage/**`

除登录、刷新、健康检查、接口文档和本地文件访问外，业务接口默认要求 Bearer token。

明确不包含：

- `track-bench-postloan` 模块
- `com.oigit.admin.postloan.*` / `com.trackbench.postloan.*`
- `tb_track_*`、客户工作台、订单、库存、贷后跟踪、附件业务表
- `/api/postloan/**`

## 数据库初始化

Flyway 自动迁移，应用启动时执行。推荐使用独立库验证本地 IAM 基座：

```bash
mysql --protocol=tcp -h 192.168.186.154 -P 32425 -u oig -p \
  -e "create database if not exists java_admin_starter_iam character set utf8mb4 collate utf8mb4_general_ci;"
```

如需单独执行迁移，可在启动模块下运行：

```bash
cd boot
mvn flyway:migrate
```

常用本地数据库命令：

```bash
docker compose ps
docker compose logs -f mysql
docker compose down
docker compose down -v
```

`down -v` 会删除当前分支对应的 MySQL 数据卷，只适合在确认要清空本地开发数据时使用。

## 数据库迁移

- 版本化迁移文件统一放在 `boot/src/main/resources/db/migration/`。
- 当前初始化基线为 `V20260805103327__squash_initial_schema.sql`；它记录已经发生的历史合并，不提供再次 squash 的通用例外。
- 该基线的 7 处 CREATE TABLE 语法修正通过固定路径和完整内容校验单次放行，具体范围见 [基线修复记录](docs/superpowers/specs/2026-09-05-migration-baseline-syntax-repair.md)。
- 历史 `V*__*.sql` 一旦提交，禁止修改、删除、重命名文件名或内容；结构变更通过新增下一版本 migration 演进。经批准的模块目录整体重命名只允许随目录原样搬迁。
- 新增版本必须高于仓库当前最大版本，禁止重复、倒退或插入历史版本。
- `pre-commit` 通过 `scripts/check-migrations.sh` 检查暂存迁移，CI 同时检查 PR 相对基线的迁移变更；脚本回归位于 `scripts/tests/test_check_migrations.sh`。
- 完整迁移规范见 `.agents/skills/oig-java-development/references/database-migrations.md`。

## Lefthook 启用

```bash
# 本地安装 Lefthook CLI 后执行
lefthook install

# 可手动验证 pre-commit 规则
lefthook run pre-commit
```

## 完成标准

完成标准与跨模块测试流程见 `.agents/skills/oig-java-development/references/verification.md`。每次修改后必须运行并汇报实际验证命令；涉及数据库迁移时必须验证 Flyway 脚本，且至少保证一套真实 MySQL 8 环境通过。

跨模块定向测试可从仓库根目录使用 `mvn -pl boot -am "-Dtest=测试类名" test`，由当前 reactor 构建依赖；指定测试后核对 Surefire 的实际测试类和数量。认证、日志等运行配置按影响面验证，不归入纯文档检查。

全量验证入口：

```bash
mvn clean test
bash scripts/check-migrations.sh --all
bash scripts/tests/test_check_migrations.sh
```

CI 配置位于 [.github/workflows/verify.yml](.github/workflows/verify.yml)，规则与测试对应关系见 [验证与完成标准](.agents/skills/oig-java-development/references/verification.md)。

### 基础能力回灌（2026-11-06）

- 普通和动态分页统一限制 `pageSize` 为 1–2000，默认条数不变。参数化业务提示通过模块命名工厂和 `ErrorCodeDetail` 保留基础错误码身份。
- 调度任务执行前独立提交 `running` 记录，结束后更新同一行；分页批量返回 `latestExecution` 和耗时。进程异常终止时记录可能停留在 `running`，当前不自动判定或重跑。
- 工作日历保留草稿试算接口，新增 `/api/system/work-calendar/version/evaluate`，校验版本 ID、锁版本与年份；只有当前生效发布版本返回权威结果。
- 升级时先执行新增 Flyway 迁移并部署后端，再部署前端的调度展示和版本试算。
- 隔离迁移验收：`scripts/testing/verify-flyway-mysql8.sh`，可用 `--ref <提交>` 验证指定 Git 版本。默认 `mysql:8.0`，可用 `FLYWAY_VERIFY_MYSQL_IMAGE` 覆盖；始终新建临时容器和空库，随机本机端口，退出只清理本次资源，日志保存在 `target/flyway-mysql-verify/`。

### 通用能力回灌（2026-11-16）

新增调度请求快照、显式启用的执行记录清理、XLSX 多工作表及分批导出、统一出站 HTTP、TraceId/日志防护和 Flyway 诊断。接口与接入边界见 [模块说明](docs/platform-modules.md#2026-11-16-通用能力回灌)。部署前追加执行新迁移；历史迁移保持原样。MySQL 验收默认固定为 8.0.24，并覆盖旧调度版本升级。

### DSL 字段与否定筛选回灌（2026-11-17）

从 track-bench 回灌 QueryFieldSpec，将字段映射、类型、名称、操作符与排序集中定义；补齐文本 NE／NOT_IN／NOT_CONTAINS、枚举 NE／NOT_IN 以及时间 EQ／NE 的请求入口。保留原有字段枚举、JSON、schema、operationId、查询限额与鉴权。详见 [回灌说明](docs/implementation/2026-11-17-dsl-backport.md)。
