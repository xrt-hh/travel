# AGENTS.md — 项目规则（给新模型）

> 最后更新时间：2026-12-03 17:00 (GMT+8)
> 对应 commit（HEAD）：`1218fd897b423aafaa5844a15221be9893519002`
> 当前分支：`main`

> 本文件是新 AI 模型接手本仓库时的**强制遵守规则**。先读 `HANDOFF.md` 再读本文件。

---

## 1. 代码风格与命名约定

- 后端包名 `com.travel.platform`，分层 `controller / service / service.impl / mapper / entity / dto / vo / common / config / interceptor / util / task`。
- 实体用 Lombok `@Data`；字段驼峰，DB 下划线（`map-underscore-to-camel-case: true`）。
- 统一响应体 `Result{code,message,data}`；错误码见 `common/ResultCode.java`（200/400/401/403/404/500）。
- 前端目录 `web/src/{api,router,store,utils,views}`；接口封装在 `api/*.js`；页面在 `views/*.vue`。
- 中文注释/文档用简体中文；代码标识符、路径、命令、变量名保留英文原文。

## 2. 禁止修改的文件 / 目录

- `server/src/main/resources/application-local.yml`（本地密钥，**未读取、禁止改动内容或提交**）；
- `.workbuddy/`（含数据库明文密码等敏感记忆，**禁止提交、禁止读取其密钥内容写入文档**）；
- `database/` 不存在；权威表结构是 `数据库设计/schema.sql`，改动前先说明影响面；
- `tools/` 下开发脚本改动需谨慎（非运行时依赖）。

## 3. 提交前必须运行的命令

```bash
cd server && mvn compile                 # 后端编译必须过
cd web && npm run build                  # 前端构建必须过（前端无 lint/typecheck）
# 跑相关集成测试（⚠️ 会写开发库，先确认安全）
cd server && mvn test -Dtest=<改动的测试类>
```

## 4. 小步修改与验证

- 一次只改一个关注点，改完即编译/构建/跑相关测试；
- 改接口先改 `schema.sql`（如需）→ 实体 → Mapper → Service → Controller → 前端，逐层验证；
- 每步输出：①完成了什么 ②改了哪些文件 ③验证结果 ④下一步。

## 5. 遇到不确定先读哪些文件

- 项目全貌 → `docs/handoff/HANDOFF.md`；
- 架构与目录 → `docs/handoff/ARCHITECTURE.md`；
- 数据表/API → `docs/handoff/DATA_AND_API.md` + `数据库设计/schema.sql`；
- 运行环境 → `docs/handoff/ENV_AND_RUN.md`；
- 历史决策 → `docs/handoff/DECISIONS.md`；
- 测试 → `docs/handoff/TEST_AND_VERIFY.md`；
- 原始开发计划 → 根目录 `代码开发计划.md`。

## 6. 安全红线

- **不泄露密钥**：不输出、不提交、不写入文档任何真实密码/token/连接串；文档只写变量名 + 占位符；
- **不读取** `application-local.yml`、`.env`、`.workbuddy/` 内的密钥内容；
- 数据库口令只从负责人处获取或确认本地已存在。

## 7. 严禁事项

- 不要擅自升级大依赖（Spring Boot / MyBatis-Plus / Vite / Vue 主版本）；
- 不要大规模重写/重构现有可运行代码；
- 不要绕过测试；集成测试会写开发库，跑前须确认安全；
- 不要开全局逻辑删除（仅局部 `@TableLogic`）；
- 不要用 `mvn spring-boot:run`（中文路径 bug），统一 `java -jar`；
- 不要 push（按约定 push 由用户本地执行）。

## 8. 修改核心逻辑前必须先说明

修改以下核心逻辑前，**必须先说明计划与影响范围**，得到确认后再动：

- 鉴权（`JwtInterceptor` / `AdminInterceptor` / `WebMvcConfig` 白名单）；
- 成团流转 / 名额并发（`TripFormedTask` / `ApplicationServiceImpl` 的 FOR UPDATE）；
- 版本/回滚（`TripVersionServiceImpl` 追加逻辑）；
- 编辑锁 / 投票结算（`EditLockServiceImpl` / `VoteServiceImpl` / `VoteSettleTask`）；
- 数据库 schema 变更（`数据库设计/schema.sql`）。

## 9. 交接文档维护

- 每次完成实质改动后，更新 `docs/handoff/HANDOFF.md` 的「已实现/未实现/最近变更」与 `CHANGELOG_HANDOFF.md`；
- 更新 `代码开发计划.md` §十一执行记录；
- 更新 `.workbuddy/memory/`（项目内工作记忆，注意其内容不入库）。
