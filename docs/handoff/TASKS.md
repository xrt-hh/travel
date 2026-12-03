# TASKS.md — 待办任务清单

> 最后更新时间：2026-12-03 17:16 (GMT+8)
> 对应 commit（HEAD）：`b953caab9cc2327d52583816b3408ce52f1c1c27`
> 当前分支：`main`

> 任务来源：`代码开发计划.md`（P0~P5 阶段、T1~T5 任务）。已完成任务见 `HANDOFF.md` §4。下表仅列**待办**，按 P0/P1/P2 排序，粒度尽量小。

---

## P0（最高优先，接手即做）

### P0-1 ~~提交 P3 未提交工作~~ ✅ 已完成，仅剩 push
- **状态**：✅ 已完成——`6345e02`（P3 代码+测试+前端）+ `b953caa`（交接文档）已 commit，`git status` 已干净。
- **剩余动作**：⚠️ 本地领先远程 2 commit，**push 需负责人本地执行**：`git push origin main`（沙箱无 GitHub 凭据）。
- **验收**：`git status` 干净（✅ 已达成）；`git log` 有 P3 提交记录（✅ 已达成）；远程 `origin/main` 追平（⚠️ 待 push）。
- **风险**：⚠️ 若基于旧 commit `1218fd8` 切分支会丢 P3，务必从最新 `b953caa` 切。
- **依赖**：无。
- **注意**：按项目约定 push 由用户本地执行，AI 只 `git add/commit`。

### P0-2 前端版本历史页 + 回滚/投票 UI（T3.12 / T3.13）
- **目标**：补全模块 B/C/D 的前端，让深档机制可端到端演示。
- **涉及文件**：新增 `web/src/views/TripHistory.vue`（版本历史 + 并排 diff）、`TripVersionRollback.vue` 或并入 `TripEdit.vue`（回滚申请 + 投票发起/投票/结果）；`web/src/api/trip.js` 补版本/回滚/投票接口调用；`web/src/router/index.js` 加路由。
- **验收**：能查看版本历史、点开任意两版看 diff、发起回滚申请并走完审批、发起投票到结算/confirm 全流程。
- **风险**：后端接口已就绪，前端工作量集中在状态机交互与脱敏展示。
- **依赖**：P0-1（建议先 commit 基线）。

## P1

### P1-1 通知系统（T4.3）
- **目标**：站内通知（`notification` 表已建，无实体/接口）。
- **涉及文件**：新增 `entity/Notification` + `NotificationMapper` + `NotificationService` + Controller；`GET /api/notification/mine`、未读数等。
- **验收**：关键动作（报名/审批/成团/被驳回）产生通知，用户可查。
- **风险**：涉及多触发点埋点，改动面广。
- **依赖**：无硬依赖（是 T2.5/T2.6 的前置）。

### P1-2 递补超时顺延 / 空缺占位（T2.5 / T2.6）
- **目标**：候补队列超时顺延 + 空缺占位（依赖通知告知候补人）。
- **涉及文件**：`Waitlist` 相关服务、`task/` 定时任务、通知埋点。
- **验收**：正式成员退出后候补按 queue_no 自动补位并收到通知。
- **风险**：⚠️ 需在名额/成团/成员退出的状态机里加触发，注意与 P2 名额并发逻辑的交互。
- **依赖**：P1-1（通知）。

## P2

### P2-1 用户管理 / 统计 / 后台前端（T5.3 / T5.4 / T5.6）
- **目标**：管理员用户列表/禁用；平台统计报表；后台管理前端页。
- **涉及文件**：`AdminController` 扩展、统计服务（`operation_log` 可作数据源）、新增后台 `web/src/views/Admin*.vue`。
- **验收**：管理员可管用户、看核心统计。
- **风险**：统计口径需先与需求确认（避免返工）。
- **依赖**：无。

### P2-2（可选）邮箱验证 T1.2 / AI 建议 / 清单 / 转账
- **目标**：按需补齐已建表但无功能的模块（`ai_suggestion`/`checklist_item`/`transfer_request` 等）。
- **风险**：⚠️ 邮箱验证缺 SMTP 授权码；AI 建议需 AI key；均依赖第三方配置，先确认再动。
- **依赖**：负责人提供第三方凭据。

---

## 不要做的事（红线清单，详见 `AGENTS.md`）

- 不要改 `数据库设计/schema.sql` 之外的表结构而不同步实体；
- 不要开全局逻辑删除（会误伤无 `deleted` 列的表）；
- 不要提交 `application-local.yml` / `.workbuddy/` / `.env` / `*.pem`；
- 不要用 `mvn spring-boot:run`（中文路径 bug），统一 `java -jar`；
- 不要在集成测试里写死过去时间戳（`recruit` 有 `chk_recruit_deadline` 检查约束，deadline 必须 > created_at，测试用相对当前时间）；
- 不要擅自升级大依赖（Spring Boot / MyBatis-Plus / Vite / Vue 主版本）。

## 已知坑（详见对应文档）

- 集成测试写开发库 → 跑前确认（`TEST_AND_VERIFY.md`）；
- 并发测试线程池必须 ≥ 任务数，否则 CountDownLatch 死锁；
- 前端数组参数需自定义 `paramsSerializer` 重复 key；
- MockMvc 中文响应用 `getContentAsByteArray()`；
- `LocalTime` 序列化带秒，`timeSlot` 需 `toHHmm` 对齐。
