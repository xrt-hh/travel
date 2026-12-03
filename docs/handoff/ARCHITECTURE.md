# ARCHITECTURE.md — 架构与目录地图

> 最后更新时间：2026-12-03 17:16 (GMT+8)
> 对应 commit（HEAD）：`b953caab9cc2327d52583816b3408ce52f1c1c27`
> 当前分支：`main`
> ✅ 代码已提交（P3 见 commit `6345e02`），本地领先远程 2 commit 待 push，详见 `HANDOFF.md` §3。

---

## 1. 总体架构

单仓库、双工程、前后端分离：

```
旅行毕设/
├── server/          Spring Boot 3 后端（REST API，端口 8080）
├── web/             Vue 3 + Vite 前端（SPA，端口 5173，dev 代理 /api 到 8080）
├── 数据库设计/      schema.sql（权威表结构）+ seed_*.sql 种子 + ER 图/设计说明书
├── tools/           开发期脚本（生成 SQL / 建库用户 / 密文扫描等，非运行时依赖）
├── output/          需求/计划/ER 设计的生成产物（历史文档）
├── docs/handoff/    本交接文档目录
└── *.md             毕业设计过程文档（需求、计划、文献等）
```

✅ 依据：根目录 `ls -la` + `find`。

## 2. 目录结构地图（关键目录/文件职责）

### 2.1 后端 `server/`

```
server/
├── pom.xml                          Maven 配置：SB 3.3.5 / Java 21 / MP 3.5.7 / jjwt 0.12.6
└── src/main/java/com/travel/platform/
    ├── TravelApplication.java       启动主类（@EnableScheduling，含 @Scheduled 定时任务）
    ├── common/                      通用：Result(统一响应体)、ResultCode(错误码)、
    │                                BusinessException、GlobalExceptionHandler、UserContext(ThreadLocal)、PasswordPolicy
    ├── config/                      CorsConfig、WebMvcConfig(拦截器注册)、MybatisPlusConfig、
    │                                MyMetaObjectHandler(自动填充)、PasswordConfig(BCrypt)
    ├── interceptor/                 JwtInterceptor(登录鉴权)、AdminInterceptor(role=admin 鉴权)
    ├── util/                        JwtUtil(签发/解析 token)
    ├── entity/                      18 个实体（对应 24 表中已实现的 18 张）
    ├── mapper/                      MyBatis-Plus Mapper 接口（18 个）
    ├── dto/                         请求体 DTO（24 个）
    ├── vo/                          响应体 VO（22 个）
    ├── service/ + service/impl/     业务服务接口与实现（含 TripAccess 权限组件）
    ├── controller/                  13 个 Controller（REST 路由）
    └── task/                        TripFormedTask(成团流转)、VoteSettleTask(投票结算) 定时任务
```

### 2.2 前端 `web/`

```
web/
├── package.json                     Vue 3.5 / Vite 5.4 / Element Plus / Pinia / axios / vuedraggable
├── vite.config.js                   Vite 配置（含 /api → 8080 代理）
├── index.html                       SPA 入口
└── src/
    ├── main.js                      Vue 实例挂载入口
    ├── router/index.js              路由（含 requiresAuth 守卫）
    ├── store/index.js               Pinia（token/user 持久化）
    ├── utils/request.js             axios 封装（拦截器注入 token、统一错误处理、数组参数序列化）
    ├── api/                         auth/recruit/place/application/trip 五组接口封装
    └── views/                       10 个页面组件（见 HANDOFF §4）
```

### 2.3 数据库 `数据库设计/`

| 文件 | 职责 |
|---|---|
| `schema.sql` | **权威表结构**（24 张表，含约束/唯一索引/检查约束），建库即用 |
| `seed_place_demo.sql` | 地点种子（30 条） |
| `seed_tag_demo.sql` | 主题标签种子（10 条） |
| `seed_admin_demo.sql` | 管理员账号种子（admin） |
| `数据库表结构设计说明.md` / `数据库设计说明书.docx` / ER 图 | 设计文档 |

> ⚠️ 注意：`tools/schema.sql` 是**旧生成副本**（比权威版小约 50 字节），请以 `数据库设计/schema.sql` 为准。

## 3. 核心模块调用关系与数据流

```
浏览器(Vue SPA)
   │  axios (Authorization: Bearer <JWT>)
   ▼
JwtInterceptor / AdminInterceptor          —— 鉴权，写入 UserContext(ThreadLocal)
   ▼
Controller (REST)                          —— 参数绑定 + 调 Service
   ▼
Service / ServiceImpl                      —— 业务 + 事务(@Transactional) + 权限校验(TripAccess)
   ▼
Mapper (MyBatis-Plus BaseMapper)           —— SQL 访问
   ▼
MySQL (travel_bishe, 24 表)
```

**关键数据流（成团 → 行程 → 协同）**：

1. 用户报名 `POST /api/recruit/{id}/apply` → 审批 `POST /api/application/{id}/approve`（名额满 `recruiting→waiting`）；
2. 定时任务 `TripFormedTask`（每分钟）扫 `waiting` 且过截止时间 → `formed` + `TripService.formTrip` 生成行程（有草案解析草案，无草案按 `recruit.days` 建空天）+ 自动生成版本 v1；
3. 成员在 `TripEdit.vue` 编辑天/地点项（先 `POST /trip/{id}/lock` 加锁，心跳续期，释放）；
4. 保存生成新版本 `POST /trip/{id}/version`（追加 `trip_version`）；
5. 冲突用投票 `POST /trip/{id}/vote` 裁决，`VoteSettleTask` 到期结算，发起人 confirm 写入行程并生成新版本；
6. 回滚 `POST /trip/{id}/version/{v}/rollback-request` → 团主 approve → 取快照重建行程 + 追加新版本。

✅ 依据：控制器路由 + `TripServiceImpl` / `TripFormedTask` / `VoteSettleTask` 源码。

## 4. 入口文件、启动流程、构建流程

**后端入口**：`server/src/main/java/com/travel/platform/TravelApplication.java`（`mainClass`，`@SpringBootApplication` + `@EnableScheduling`）。
**前端入口**：`web/index.html` → `web/src/main.js`。

启动/构建流程见 `ENV_AND_RUN.md` §3。

## 5. 外部服务、数据库、缓存、队列、第三方 API

- **数据库**：MySQL 9.x（本机 9.3.0），库 `travel_bishe`，连接配置在 `application-local.yml`（gitignored，未读取）。
- **缓存 / 队列 / 中间件**：**未发现**（无 Redis、无 MQ；定时任务用 Spring `@Scheduled` 内存调度）。
- **第三方 API**：SMTP 邮箱、AI 建议、微信登录等**预留但未接入**（README 提到 `application-local.yml` 可放 AI key / SMTP 授权码，功能未实现）。
- **无外部云服务依赖**：纯本地可跑（除需本地 MySQL）。

## 6. 关键设计决策（详见 `DECISIONS.md`）

1. 单仓双工程（`server` + `web`）；
2. MyBatis-Plus（`mybatis-plus-spring-boot3-starter`），逻辑删除**局部** `@TableLogic`（仅 User/Recruit 等有 `deleted` 列的表，**不开全局**）；
3. 不引入完整 Spring Security，仅用 `spring-security-crypto` 做 BCrypt，自写 `JwtInterceptor` 鉴权；
4. 统一响应体 `Result{code,message,data}`，业务错误返回 HTTP 200 + `code`（401 等）；
5. 成团流转 B 版：名额满 → `waiting` → 截止时间到 → `formed`（定时任务）；
6. 版本快照只追加不删；回滚也追加新版本（`rollback_from` 指向源）；
7. 编辑锁双键（`day_id + time_slot`）+ TTL 5min + 心跳 + 唯一约束兜底；
8. 名额并发控制用 `SELECT ... FOR UPDATE` 当前读（RR 隔离级别快照读会超卖）；
9. 编辑权限放开到「团主 + 正式成员」（`TripAccess` 组件统一校验）。

## 7. 新模型修改某类功能时应先读的文件

| 想改什么 | 先读 |
|---|---|
| 新增/修改一个 REST 接口 | 对应 `controller/*Controller.java` → `service/*Service.java`(接口) → `service/impl/*ServiceImpl.java`；看 `Result` / `ResultCode` 约定 |
| 改鉴权/白名单 | `config/WebMvcConfig.java` + `interceptor/JwtInterceptor.java` + `interceptor/AdminInterceptor.java` |
| 改数据表 | `数据库设计/schema.sql`（**先改 schema 再同步实体**，实体在 `entity/`，字段用 Lombok `@Data`） |
| 改行程/版本/锁/投票/回滚 | `service/TripAccess.java`（权限）+ `TripService` / `TripVersionService` / `EditLockService` / `VoteService` / `RollbackService` |
| 改前端页面 | `web/src/views/*.vue` + `web/src/api/*.js` + `web/src/utils/request.js` + `web/src/router/index.js` |
| 改定时任务 | `task/TripFormedTask.java` / `task/VoteSettleTask.java`（`@Scheduled`，启动类已 `@EnableScheduling`） |
| 加新实体 | 参考 `entity/Trip.java` 等，注意：无 `deleted` 列的表**不要**打 `@TableLogic` |
| 跑测试 | `TEST_AND_VERIFY.md`，测试模板参考 `server/src/test/java/com/travel/platform/controller/TripTest.java` |
