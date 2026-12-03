# DECISIONS.md — 关键技术与架构决策

> 最后更新时间：2026-12-03 17:16 (GMT+8)
> 对应 commit（HEAD）：`b953caab9cc2327d52583816b3408ce52f1c1c27`
> 当前分支：`main`
> ⚠️ 决策历史依据代码 + 会话记录推断；P3 相关决策已由 commit `6345e02` 固化，早期决策因初始 commit 粒度粗仍无法从 git 逐条还原；每条标注可信度。

---

## D1. 单仓库双工程（server + web）

- **背景**：毕业设计项目，前后端同仓便于统一管理与提交。
- **选择**：`server/`（Spring Boot）+ `web/`（Vite）单仓双工程。
- **替代**：前后端拆两个仓库。
- **原因**：单人开发、便于整体版本控制。
- **影响**：CI/构建需分别进 `server`、`web`。
- 可信度：✅（依据：目录结构）。

## D2. 持久层用 MyBatis-Plus（非 JPA / 原生 MyBatis XML）

- **选择**：`mybatis-plus-spring-boot3-starter` 3.5.7，实体 + `BaseMapper` 为主，复杂查询用 `LambdaQueryWrapper` / `wrapper.apply` 子查询。
- **替代**：Spring Data JPA、MyBatis XML。
- **原因**：CRUD 快、少写 SQL；中文生态常见。
- **影响**：无 XML mapper 文件；逻辑删除/自动填充靠注解与 `MyMetaObjectHandler`。
- **关键坑**：逻辑删除是**局部 `@TableLogic`**（仅 User、Recruit 等有 `deleted` 列的表），**不开全局**（其余表无 deleted 列）。
- 可信度：✅（依据：`pom.xml` + `entity/` 注解 + `MybatisPlusConfig`）。

## D3. 不引入完整 Spring Security，自写 JWT 鉴权

- **选择**：仅引入 `spring-security-crypto`（BCrypt），自写 `JwtInterceptor` + `AdminInterceptor` + `UserContext`（ThreadLocal）。
- **替代**：完整 Spring Security 过滤链。
- **原因**：避免默认安全链对毕设项目的过度侵入，鉴权需求简单（登录 + role 区分）。
- **影响**：鉴权逻辑集中在拦截器，白名单在 `WebMvcConfig`。
- 可信度：✅（依据：`pom.xml` 注释 + `interceptor/`）。

## D4. 统一响应体 Result + 业务错误 HTTP 200

- **选择**：`Result{code,message,data}`；业务错误返回 HTTP 200 + `code`（401 等），而非真实 HTTP 状态码。
- **原因**：前端 axios 拦截器统一按 `code` 处理，避免双重状态码语义。
- **影响**：`GlobalExceptionHandler` 统一兜底；前端 `request.js` 按 `code` 判错。
- 可信度：✅（依据：`Result.java` + `GlobalExceptionHandler.java`）。

## D5. 成团流转采用「B 版」定时任务

- **选择**：名额满 → `recruiting→waiting`（非直接 formed）；`TripFormedTask`（`@Scheduled` 每分钟）扫 `waiting` 且过 `recruit_deadline` → `formed` + 生成行程。
- **替代**：名额满直接 formed（无 waiting 缓冲）。
- **原因**：成团与行程生成解耦，截止时间语义清晰。
- **影响**：启动类 `@EnableScheduling`；演示需等待定时任务或手动改时间。
- 可信度：✅（依据：`TripFormedTask` + `TravelApplication`）。

## D6. 版本快照「只追加不删」

- **选择**：每次保存 `INSERT` 一条 `trip_version`（整份行程 JSON 快照）；**回滚也追加新版本**（`rollback_from` 指向源版本号），绝不 UPDATE/DELETE 历史。
- **原因**：版本链完整、可审计、diff 可持续回溯。
- **影响**：历史只增不减；`trip.current_version_id` 指向最新。
- 可信度：✅（依据：`TripVersionServiceImpl`）。

## D7. 编辑锁双键 + TTL 心跳

- **选择**：锁键 `trip_id + day_id + time_slot`，唯一约束兜底并发；TTL 5min，心跳续期，过期懒清理。
- **原因**：同一「天+时段」同时刻仅一人编辑，避免冲突写。
- **影响**：`EditLock` 实体 + `EditLockService`；地点项增改做过期兜底校验（`assertSlotFree`）。
- 可信度：✅（依据：`EditLockServiceImpl` + schema `uk_lock_slot`）。

## D8. 名额并发控制用 FOR UPDATE 当前读

- **背景**：RR 隔离级别下 `selectCount` 是快照读，并发审批名额=1 时会超卖（曾出 bug）。
- **选择**：名额判定用 `SELECT ... FOR UPDATE`（当前读）+ 先锁 `recruit` 行悲观锁串行化。
- **原因**：修复超卖，保证 100 并发名额=1 → 恰 1 正式 + 99 候补。
- **影响**：`ApplicationServiceImpl` 名额计算用 `.last("FOR UPDATE")`；`ConcurrentQuotaTest` 验证。
- 可信度：✅（依据：`ApplicationServiceImpl` + `ConcurrentQuotaTest`）。

## D9. 编辑权限放开到「团主 + 正式成员」

- **选择**：抽 `TripAccess` 组件，编辑权限统一 = 团主（owner）或正式成员（member_role=member 且未退出），候补只读。
- **替代**：仅团主可编辑。
- **原因**：编辑锁/投票/回滚要有意义，需多人可编辑。
- **影响**：`requireEditor` / `requireReadable` 三处复用。
- 可信度：✅（依据：`TripAccess.java`）。

## D10. 投票结算「定时任务 + 懒触发」双保险，平票按 tie_rule

- **选择**：`VoteSettleTask` 每分钟扫已截止投票结算；`settleIfDue` 懒触发兜底。平票时 `tie_rule=owner_decides`（团主发起）→ closed 等团主 `decide`；`tie_rule=invalid`（成员发起）→ invalid 不生效。
- **原因**：保证截止后自动揭晓，同时避免漏结算。
- **影响**：`VoteServiceImpl` + `VoteSettleTask`。
- 可信度：✅（依据：`VoteServiceImpl` + `VoteSettleTask`）。

## D11. 探索式招募脱敏在「服务层置 null」

- **选择**：脱敏在服务层把目的地/封面/草案字段置 null（而非 DTO 层或 SQL）。
- **原因**：游客可读详情，脱敏逻辑集中在服务层，按 `currentUserId` 区分是否揭晓。
- **影响**：`RecruitServiceImpl` 的 `getDetail(id, currentUserId)`。
- 可信度：✅（依据：`RecruitServiceImpl` + 会话记录）。

## D12. 密钥不入库红线 + Git 推送由用户本地执行

- **选择**：`application-local.yml`、`.env.*`、`*.pem`、`.workbuddy/` 全部 `.gitignore` 排除；AI 只本地 `add/commit` + 配 remote，**push 由用户本地执行**（沙箱无 GitHub 凭据）。
- **原因**：防止明文密码/密钥入库、外发。
- **影响**：新模型接手时数据库口令需从负责人处获取或本地已存在。
- 可信度：✅（依据：`.gitignore` + 会话记录约定）。

## 需人工确认的决策

- 上述 D1~D12 中「原因」若写的是「会话记录」或未写明代码位置，均为**根据代码/会话推断**，无法从 git 历史确认真实决策动机。
- 邮箱验证（T1.2）为何跳过、SMTP 是否最终接入——**需人工确认**。
