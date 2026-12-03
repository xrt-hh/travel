# HANDOFF.md — 项目交接总览

> 最后更新时间：2026-12-03 17:00 (GMT+8)
> 对应 commit（HEAD）：`1218fd897b423aafaa5844a15221be9893519002`
> 当前分支：`main`
> ⚠️ **工作区状态：存在大量未提交变更**（P3 行程共建整个模块未 commit，见 §3）

---

## 0. 阅读须知（信息可信度标注约定）

本文及本目录所有文档统一使用三类标注：

- **✅ 已验证事实**：通过读取文件 / 运行只读或构建命令确认过；
- **🔶 合理推断**：根据代码或会话记录推断，未在本次交接会话重跑验证；
- **⚠️ 需人工确认**：信息缺失、不确定，或依赖负责人提供。

依据标注示例：「依据：`server/pom.xml`」「依据：`mvn compile` 输出」「依据：会话记录，未经本次重跑」。

---

## 1. 项目一句话目标

**主题旅行社交与行程共建平台**：用户发布主题旅行招募 → 陌生人报名成团 → 成团后成员协同共建一份行程，协同过程具备**版本快照 / 双键编辑锁 / 投票裁决 / 回滚**等机制。属毕业设计项目（课题「基于 SpringBoot+Vue 的主题旅行社交与行程共建平台的设计与实现」）。

✅ 依据：`README.md` 第 3 行；`代码开发计划.md` §一。

## 2. 当前阶段

**开发中**（非原型、非上线）：

- ✅ P0 地基（双工程骨架 + JWT + 跨域 + MyBatis-Plus）已完成；
- ✅ P1 招募主链路（账号 / 地点 / 招募发布与列表 / 详情脱敏 / 收藏 / 草稿审核）基本完成；
- ✅ P2 报名审批 + 名额并发控制已完成；
- ✅ P3 行程共建四大机制（共建 CRUD / 版本快照 / 编辑锁 / 投票 + 回滚）已完成（**后端全量，前端仅 `TripEdit.vue` 最小增强**）；
- ⚠️ 未上线、未部署（未发现部署配置，见 `ENV_AND_RUN.md`）。

## 3. 分支 / commit / 未提交变更

- 分支：`main`；
- HEAD：`1218fd897b423aafaa5844a15221be9893519002`（作者 xrt-hh，2026-12-02 21:40:41 +0800，提交说明「初始提交」）；
- **git 历史只有这 1 个 commit**；
- 工作区未提交变更（✅ 依据：`git status --short`）：
  - 已修改 5 个：`TravelApplication.java`（加 `@EnableScheduling`）、`ApplicationServiceImpl.java`、`web/package.json`（加 `vuedraggable`）、`web/package-lock.json`、`web/src/router/index.js`、`代码开发计划.md`；
  - 未跟踪约 60 个：**P3 行程共建整个模块**——`Trip/TripDay/TripItem/TripVersion/EditLock/Vote/VoteOption/VoteBallot/RollbackRequest` 的实体/Mapper/Service/Controller/定时任务，`TripController/TripVersionController/EditLockController/RollbackController/VoteController`，测试 `TripTest/TripVersionTest/EditLockTest/RollbackTest/VoteTest`，前端 `web/src/api/trip.js`、`web/src/views/TripEdit.vue`。

⚠️ **重要**：`1218fd8` 这个 commit 里**不包含** P3 模块。若新模型基于该 commit 切新分支，会丢失全部 P3 工作。接手后第一步应先让负责人决定是否 commit 当前工作区（见 `TASKS.md` P0-1）。

## 4. 已实现功能（✅ 依据：控制器路由 + 测试文件 + 会话记录）

| 模块 | 已实现 |
|---|---|
| 账号 | 注册 / 登录 / 资料 6 字段 CRUD / 改密 / 找回密码（伪短信验证码） |
| 地点 | 地点库搜索 `GET /api/place/search`（30 条种子数据） |
| 招募 | 发布（普通/探索式两套表单）/ 列表 6 维筛选 + 3 排序 + 搜索 + 分页 / 详情（探索式脱敏）/ 草稿提交审核取消 / 我发布的 |
| 标签 | 标签云 `GET /api/tag/list` |
| 收藏 | 收藏 / 取消 / 我的收藏 |
| 报名审批 | 报名 / 团主审批 / 候补队列 / 名额并发控制（FOR UPDATE 当前读） |
| 管理员 | 管理员登录 / 待审列表 / 通过 / 驳回（附理由） |
| 行程共建 P3 | ① 成团流转 + 天/地点项 CRUD + 拖拽排序；② 版本快照 / 历史 / 字段级 diff；③ 双键编辑锁 + 时段只读；④ 回滚 + 投票裁决 |
| 前端页面 | Login / Home / RecruitList / RecruitDetail / RecruitPublish / Favorites / MyRecruits / Applications / MyApplications / TripEdit |

## 5. 未实现功能（⚠️ 依据：`代码开发计划.md` 任务清单 + 会话记录）

- T1.2 邮箱验证（**跳过**：缺 SMTP 授权码）；
- T2.5 递补超时顺延 / T2.6 空缺占位（依赖 T4.3 通知，未做）；
- T4.x 通知系统（站内/推送，未做）；
- T3.12 / T3.13 前端版本历史页 + 回滚 / 投票 UI（模块 B/C/D 目前**纯后端 + TripEdit 最小增强**，完整 UI 未做）；
- T5.3 用户管理 / T5.4 统计报表 / T5.6 后台管理前端；
- AI 建议（`ai_suggestion` 表已建、功能未做）；信用/清单（`checklist_item`）、转账（`transfer_request`）、操作日志（`operation_log`）、履约（`fulfillment_record`）等表已建但**无对应实体/功能**。

## 6. 已知 bug / 风险

- ⚠️ 前端首包体积偏大：主 chunk `index-*.js` 约 1103 KB（gzip 365 KB），构建有 chunk 体积警告（✅ 依据：`npm run build` 输出）。非阻断，建议后续 code-split。
- 🔶 探索式招募当前库 `recruiting=0`（draft26 / pending28 / cancelled2），演示列表需临时 SQL 改状态或走完整审核流（依据：会话记录）。
- ⚠️ 中文路径限制：`mvn spring-boot:run` 在 `D:\WorkBuddy\旅行毕设` 下报 `ClassNotFoundException`，须用 `mvn package && java -jar`（✅ 依据：`README.md`）。
- 🔶 集成测试直接连开发库（无独立测试库、无 testcontainers），跑 `mvn test` 会写 `travel_bishe` 库（依据：测试类用 `@SpringBootTest` + JdbcTemplate 写入/清理）。

## 7. 最近 5 个重要变更（🔶 依据：`代码开发计划.md` §十一 执行记录 + 会话记录；git 仅 1 次 commit 无法还原）

1. **P3 模块 D：回滚 + 投票裁决**（2026-12-03）—— 回滚申请/批准执行/驳回 + 投票发起/一人一票/票数脱敏/相对多数结算/平票裁决/发起人 confirm 写入行程；
2. **P3 模块 B + C：版本快照/历史/diff + 双键编辑锁**（2026-12-02）—— 版本只追加不删、字段级 diff、编辑锁 day+时段双键 + TTL 心跳；
3. **P3 模块 A：行程共建 + 成团流转**（2026-12-02）—— 天/地点项 CRUD + 拖拽 + 成团定时流转（名额满→waiting→截止→formed）；
4. **P2 报名审批 + 名额并发控制** —— 修复 RR 隔离级别快照读导致超卖，改用 `SELECT ... FOR UPDATE` 当前读；
5. **T5.1 + T5.2 管理员审核 + T1.12「我发布的」** —— 管理员登录/审核/驳回 + 团主查看本人全部状态招募。

> 注：以上全部发生在未提交工作区，git log 无法追溯，故属「根据代码与会话记录推断」。

## 8. 下一步最优先任务（P0 / P1 / P2）

- **P0-1**：提交当前 P3 未提交工作（建立干净基线）—— 由负责人执行或授权；
- **P0-2**：T3.12 / T3.13 前端版本历史页 + 回滚 / 投票 UI（补全模块 B/C/D 前端，才能端到端演示深档机制）；
- **P1-1**：T4.3 通知系统（站内通知，作为递补的前置）；
- **P1-2**：T2.5 递补超时顺延 / T2.6 空缺占位；
- **P2-1**：T5.3 用户管理 / T5.4 统计 / T5.6 后台前端。

详见 `TASKS.md`。

## 9. 新模型接手第一天应运行的命令

```bash
# 1) 后端编译（只读，不写库）
cd server && mvn compile

# 2) 前端安装 + 构建
cd web && npm install && npm run build

# 3) 启动后端（需先配置 application-local.yml，见 ENV_AND_RUN.md）
cd server && mvn package -DskipTests && java -jar target/travel-server-0.0.1-SNAPSHOT.jar

# 4) 启动前端（另开终端）
cd web && npm run dev

# 5) 跑集成测试（⚠️ 会写开发库 travel_bishe，跑前须负责人确认）
cd server && mvn test
```

完整步骤、环境变量、常见错误见 `ENV_AND_RUN.md`；测试基线见 `TEST_AND_VERIFY.md`。

## 10. 三类信息清单（速览）

**✅ 已验证事实**：技术栈与版本（`pom.xml` / `web/package.json`）、目录结构、24 张表清单（`数据库设计/schema.sql`）、全部控制器路由（源码 grep）、鉴权拦截规则（`WebMvcConfig` / `JwtInterceptor`）、统一响应体与错误码（`Result` / `ResultCode` / `GlobalExceptionHandler`）、git 分支/commit/未提交状态、后端编译通过、前端构建通过。

**🔶 合理推断**：探索式招募当前库演示数据状态、部分状态机流转细节（依据代码实现与会话记录，未经本次重跑）。

**⚠️ 需人工确认**：`application-local.yml` 的真实密钥 / 连接串（**未读取**）、集成测试是否会污染现有演示数据（需负责人评估）、P3 未提交工作由谁 commit、AI / SMTP / 微信等第三方 key 是否已配置、集成测试「123 用例全绿」为上次会话结果（本次未重跑）。
