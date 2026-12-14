# 通用平台模块

业务项目回灌的能力位于 `system` 的 `operationaudit`、`schedule` 包，沿用 Controller → App → Domain Repository → Infra 的调用边界。Flyway 增量迁移创建所需表和字典，不包含业务任务或业务数据。

## 操作审计

在 Controller 上声明 `@OperationAuditModule(code = "...")` 与 `@Tag(name = "...")`，在变更接口上声明 `@OperationAudit(action = ...)` 与 `@Operation(summary = "...")` 即可接入。当前覆盖字典变更和调度任务变更。

审计保存认证后的操作人快照、请求路径、耗时、状态及脱敏参数。复用 HTTP 日志脱敏规则，正文最多采集 8 KiB，不保存上传文件正文；审计使用独立事务记录业务失败，不影响主请求结果。身份与权限由可信 SSO 网关校验；应用保存网关操作人快照。默认记录网关对端 IP，可通过 ClientIpResolver 接入可信代理解析。

网关应配置查询权限 `system:audit:query`，前端菜单键为 `operation-audit`。

## 调度中心

支持任务增删改、启停、手动触发、执行/操作记录和 Cron 预览。Cron 使用 Spring 六段表达式，例如 `0 0/5 * * * ?`；保存时校验，数据库事务提交后再更新调度器。

```yaml
platform:
  schedule:
    time-zone: Asia/Shanghai
    allowed-bean-routes: bean://maintenanceJob.run
    allowed-http-origins: https://jobs.example.com
```

- Bean 任务实现为 Spring Bean 的无参公开方法，调用路由必须精确列入 `allowed-bean-routes`。
- HTTP 任务发送空 JSON POST；目标 origin 必须列入 `allowed-http-origins`。不跟随重定向，连接/读取/总调用超时为 5/30/35 秒。
- 两份白名单默认均为空。模板不注册实际业务任务。
- 当前调度器适用于单实例部署，没有分布式锁、集群一致性或补跑能力；多副本环境需先接入统一调度平台。源项目未实现的锁租约参数未暴露为模板功能。
- 网关应配置管理权限 `system:schedule:manage`，菜单键为 `schedule-center`。

## SSO 模板范围与历史兼容

SSO 模板不包含工作日历业务能力，不注册 `workcalendar` 能力包、Mapper 或 `/api/system/work-calendar/**` 接口，也不要求配置 `work-calendar` 菜单及 `system:calendar:manage` 权限。后续同步业务项目能力时应保持此边界。

历史迁移 `V20260915160820__add_platform_audit_schedule_calendar.sql` 曾同时引入审计、调度和工作日历。为保持 Flyway 校验与既有数据兼容，保留其原文以及 `sys_work_calendar_*` 表、`WORK_CALENDAR_*` 字典；新数据库执行历史迁移时仍会创建这些遗留对象，应用不再使用它们。已有部署升级后，原工作日历接口不再可用，应同步撤销前端入口和网关授权。

## 接入与裁剪

前端页面位于对应 feature 目录，路由集中于 `dashboard/system-management`；需在 SSO 平台登记并授权对应菜单键及接口权限。后端接口的枚举返回 code，由字典批量接口提供显示名称。

无需某模块时，可先撤销菜单授权。创建新业务项目前若要删除模块，应同时移除对应前端 feature/route、后端能力包、MapperScan 和 OpenAPI 场景注册，再重新生成客户端；已执行的历史迁移仍应保留。

## 调度执行记录更新（2026-11-06）

任务执行前通过独立短事务提交 `running` 记录，结束时更新同一行，业务事务回滚不丢失执行记录。分页通过领域仓储批量返回 `latestExecution` 和耗时，按开始时间、ID 降序确定最近记录。异常终止的进程可能留下 running，不自动重跑。

升级时先执行新增调度索引迁移、部署后端，再更新前端 SSO 的运行态展示和轮询。SSO 工作日历保持移除，网关认证和操作人透传契约不变。

## 2026-11-16 通用能力回灌

- 调度请求快照：`POST /api/system/schedule/job/request-logs`，operationId 为 `scheduleJobRequestLogs`，继承原调度管理权限。每任务只保留最新执行，最多 200 条请求、1 MiB，正文最多 64 KiB；不记录认证头，正文、参数和 URL 先脱敏。超限内容明确省略，不依赖 Elastic。
- 调度 HTTP runner 复用 `core/http` 的严格超时、禁止重定向、禁止自动重试配置，保留部署方 origin 白名单。反射任务内其他 HTTP 客户端需显式接入采集器，平台不拦截任意第三方 SDK。
- 执行记录清理默认关闭。部署方设置 `platform.schedule.execution-log-cleanup-enabled=true` 后，默认每天 03:00 分批清理 7 天前的成功/失败记录；可用 `execution-log-retention-days` 和 `execution-log-cleanup-cron` 配置，执行中记录保留。
- 导出新增 XLSX renderer、`ExportSheet`、`WorkbookExportHandler` 和 `ChunkedExportHandler`。多 Sheet handler 可在自己的只读快照内完成查询和本地渲染；上传与记录状态仍由模板的异步执行服务负责。分批 handler 按固定 5000 条读取并批量翻译，须提供稳定排序。原 CSV、ZIP、文件临时路径和异步契约保持兼容。
- `core/http` 的代理配置为 `platform.http.proxy.http-url/https-url/no-proxy`；默认沿用系统 ProxySelector，loopback 始终直连，配置 URL 不允许内联凭据。
- 错误码可以覆盖 `getHttpStatus()`；默认仍为 200，`ErrorCodeDetail` 保留基础错误码的 HTTP 语义。
- Flyway 失败诊断只记录文件、行号、SQLState、错误码和有界脱敏原因，不自动 repair 或重试。


## 调度目标与执行审计

调度器在注册 Cron 或立即触发前检查本机 Bean 的白名单、装配与无参方法，以及 HTTP 路由的白名单。目标不可用时跳过 Cron 注册，手动触发返回 `3005013`。任务配置与运行中的执行记录保留。手动触发成功受理后，操作审计按任务执行结果写入，并使用触发请求的身份、可信代理 IP、TraceId 和脱敏参数。排队被拒绝时仍记录原 HTTP 请求结果。

## 保护全局字典引用

- 业务写入事务内先调用 `DictAppService.requireEnabledItemForReference(typeCode, itemCode)` 获取字典项锁，再保存引用。同一事务操作多个字典项时应使用稳定的加锁顺序。
- 引用存储方提供 `GlobalDictItemReferenceChecker` Bean，按字典类型批量查询编码是否存在引用。检查应读取当前事务内可见的最新数据，例如使用带参数绑定的锁定读取。字典停用、迁移编码和删除均在持锁期间调用检查器。显示名称、说明及排序仍可调整。
- [引用保护集成测试](../boot/src/test/java/com/oigit/admin/boot/mybatis/GlobalDictReferenceIntegrationTests.java) 演示引用事务和字典停用如何协调。

## 大批量多工作表导出

[可运行示例](../boot/src/test/java/com/oigit/admin/boot/mybatis/CursorWorkbookExportExampleTests.java) 在 `WorkbookExportHandler.renderWorkbook` 的只读可重复读事务内消费所有工作表的行源。每张表按唯一 ID 基于游标分批读取，SQL 只取导出所需列。事务结束后由导出中心上传文件、记录结果。

示例可用 `mvn -pl boot -am -Dtest=CursorWorkbookExportExampleTests test` 运行，也纳入隔离 MySQL 8 验证。业务接入时按实际行数配置批大小和索引。需要名称翻译时按批处理；对输出文本使用现有 XLSX renderer。

## 表格偏好、附件与导入（2026-12-14）

升级时先执行 `V20261214162914__add_user_table_preference.sql`，再发布后端和前端。沿用原有授权方式。网关须对表格偏好校验登录身份，并将文件打包路径限制为文件管理员。应用要求可信网关提供当前操作人 ID，不在应用内复核网关角色。

### 个人表格偏好

每个资源提供 `POST /get`、`POST /save`、`POST /clear`。读取和清除只传 `tableId`，保存示例如下。

| 资源前缀 | 保存请求 | 限制 |
| --- | --- | --- |
| `/api/system/table-sort` | `{"tableId":"staff","sorting":[{"id":"name","desc":false}]}` | 按优先级排列，最多 20 列 |
| `/api/system/table-column-order` | `{"tableId":"staff","columnOrder":["name","dept"],"layoutVersion":1}` | 最多 300 列 |
| `/api/system/table-column-visibility` | `{"tableId":"staff","visibility":[{"id":"dept","visible":false}],"layoutVersion":1}` | 最多 300 列 |

- 用户取自 `OperatorContext`。同一用户、表格和偏好类型仅保留一条有效记录。并发保存按数据库实际写入顺序覆盖，`version` 从 0 开始递增。
- `saved=false` 时页面使用默认配置。显式保存空数组会返回 `saved=true`。清除可重复执行，不影响另外两类偏好。无法读取的内容和未知 schema 版本按未配置处理。
- 页面将 `layoutVersion` 与当前布局版本比对，版本不同则忽略旧布局。列偏好仅供展示，执行排序仍须经过查询场景白名单，列显隐不授予数据访问权限。

### 附件与导出

`POST /api/file/storage/object/archive/download`（`downloadFileObjectArchive`）接收以下形式的请求。

```json
{"fileName":"附件.zip","files":[{"objectKey":"attachment/example/report.pdf","entryName":"资料/报告.pdf"}]}
```

- 仅供有权管理全部存储对象的文件管理员使用。普通业务下载由业务端点按记录批量校验归属与访问权限，并在服务端构造文件清单。模板没有附件归属表，不能用前端传来的对象键判断归属。
- 同步流式打包，最多 50 个对象，按读取的原始字节累计限制 200 MiB。条目只允许相对路径，重名自动追加序号。与导出中心共用 `ZipArchiveWriter`，导出中心继续按用户校验导出记录。
- 返回 `fileName`、`objectKey`、`downloadUrl`、`contentType` 和 `fileSize`。失败时清理临时文件，生成访问地址失败时尝试删除已上传的 ZIP。成功包写入 `file/archive/`，链接失效不会自动删除对象，按存储策略设置保留期。local 模式返回本地访问路径。
- 业务事务内需要上传新附件时调用 `FileAppService.uploadWithRollbackCleanup(input, size, bizPath, originalFilename, contentType)`，由调用者关闭输入流。无活动事务时拒绝上传，只对明确回滚的新对象尝试删除。提交结果未知时保留对象，异常退出和清理失败需要另行核对。普通上传与导出流程保持原有行为。

### XLSX 小批量导入

`system` 模块的 `ImportWorkbookSupport` 提供模板生成和首张工作表解析，复用现有 POI 依赖。业务模块自行定义表头、行上限和入库策略。单文件上限 5 MiB，所有 ZIP 条目解压后合计上限 16 MiB。解析器在内存中打开工作簿，仅适合小批量导入。

```java
var headers = List.of("名称", "启用");
byte[] template = ImportWorkbookSupport.buildTemplate("导入", headers);
record Item(String name, Boolean enabled) {}
var result = ImportWorkbookSupport.parseRows(input, headers, 200,
        cells -> new Item(cells.requiredText("名称"), cells.optionalBoolean("启用")));
```

- 调用方关闭输入流。表头缺失或重复、空表、行数超限会终止解析。空行跳过，失败行计入上限。行转换抛出的 `IllegalArgumentException` 按 Excel 原始行号写入 `failures()`。用 `total()`、`rows().size()`、`failures().size()` 统计总行数、解析成功数和失败数。业务写入应在解析完成后进行。
- 通过 `DictAppService.listGlobalOptions` 一次获取所需的字典组，对每组 `getItems()` 构建一个 `ImportDictLookup`。调用 `require(列名, 原值)` 优先匹配编码，再精确匹配名称，排除禁用项并拒绝歧义。不要逐行查库。

### 批量翻译

需要保留历史名称快照的字段可使用 `@Translate(..., missing = MissingTranslationPolicy.KEEP)`。查到名称就覆盖，未命中则保留原值。默认策略仍为 `NULL`，原有 `SOURCE` 行为不变。
