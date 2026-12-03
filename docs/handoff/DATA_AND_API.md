# DATA_AND_API.md — 数据模型与 API

> 最后更新时间：2026-12-03 17:00 (GMT+8)
> 对应 commit（HEAD）：`1218fd897b423aafaa5844a15221be9893519002`
> 当前分支：`main`

---

## 1. 数据模型与迁移方式（✅ 依据：`数据库设计/schema.sql`）

### 1.1 24 张表清单

| 表 | 用途 | 已有实体 |
|---|---|---|
| `user` | 用户（含 role 字段区分 admin） | ✅ User |
| `place` | 地点库 | ✅ Place |
| `tag` | 主题标签 | ✅ Tag |
| `recruit_tag` | 招募-标签关联 | ✅ RecruitTag |
| `recruit` | 招募（含 status/reject_reason/draft_itinerary） | ✅ Recruit |
| `application` | 报名申请 | ✅ Application |
| `member` | 成员（owner/member/waitlist，member_role） | ✅ Member |
| `waitlist` | 候补队列 | ✅ Waitlist |
| `trip` | 行程（version_seq/current_version_id） | ✅ Trip |
| `trip_day` | 行程天 | ✅ TripDay |
| `trip_item` | 行程地点项 | ✅ TripItem |
| `trip_version` | 行程版本快照 | ✅ TripVersion |
| `edit_lock` | 编辑锁 | ✅ EditLock |
| `vote` | 投票（含 tie_rule/result_option_id） | ✅ Vote |
| `vote_option` | 投票选项 | ✅ VoteOption |
| `vote_ballot` | 投票票（一人一票唯一约束） | ✅ VoteBallot |
| `rollback_request` | 回滚申请 | ✅ RollbackRequest |
| `favorite` | 收藏（物理删） | ✅ Favorite |
| `checklist_item` | 清单项 | ❌ 无实体 |
| `transfer_request` | 转账请求 | ❌ 无实体 |
| `notification` | 通知 | ❌ 无实体 |
| `ai_suggestion` | AI 建议 | ❌ 无实体 |
| `operation_log` | 操作日志 | ❌ 无实体 |
| `fulfillment_record` | 履约记录 | ❌ 无实体 |

### 1.2 迁移方式

- **无 Flyway / Liquibase**（`server/pom.xml` 未引入）。建表靠手动执行 `数据库设计/schema.sql`。
- 种子数据：`seed_place_demo.sql`（地点）、`seed_tag_demo.sql`（标签）、`seed_admin_demo.sql`（管理员）。
- 重建库：`mysql -u<账号> -p < 数据库设计/schema.sql`（⚠️ 会清空/重建）。
- ⚠️ 注意：开发库有历史 `ALTER`（如 recruit 加 `reject_reason`），schema.sql 与开发库可能已同步；改表时**先改 schema.sql 再改实体**。

## 2. 核心 API 列表（✅ 依据：Controller 源码路由 grep）

### 2.1 鉴权规则（✅ 依据：`WebMvcConfig` + `JwtInterceptor`）

- `JwtInterceptor` 拦 `/api/**` 与 `/admin/**`；白名单：`/api/ping`、`/api/auth/**`、`/admin/login`；
- **游客可读**（可选 token）：`GET /api/recruit/{数字id}`、`GET /api/recruit/list`、`GET /api/tag/list`；
- `AdminInterceptor` 拦 `/admin/**`（除 login），校验 `role=admin`；
- 其余接口需 `Authorization: Bearer <JWT>`。

### 2.2 接口一览

**账号 / 用户**

| 方法 | 路径 | 鉴权 | 说明 |
|---|---|---|---|
| POST | `/api/auth/register` | 游客 | 注册 |
| POST | `/api/auth/login` | 游客 | 登录 |
| POST | `/api/auth/sms/code` | 游客 | 发短信验证码（伪验证码） |
| POST | `/api/auth/password/forgot` | 游客 | 找回密码 |
| GET | `/api/user/profile` | 登录 | 查资料 |
| PUT | `/api/user/profile` | 登录 | 改资料 |
| PUT | `/api/user/password` | 登录 | 改密码 |

**地点 / 标签**

| 方法 | 路径 | 鉴权 | 说明 |
|---|---|---|---|
| GET | `/api/place/search` | 登录 | 地点搜索 |
| GET | `/api/tag/list` | 游客 | 标签云 |

**招募**

| 方法 | 路径 | 鉴权 | 说明 |
|---|---|---|---|
| POST | `/api/recruit` | 登录 | 发布招募 |
| GET | `/api/recruit/list` | 游客 | 列表（6 维筛选 + 3 排序 + 搜索 + 分页） |
| GET | `/api/recruit/{id}` | 游客 | 详情（探索式脱敏） |
| POST | `/api/recruit/{id}/favorite` | 登录 | 收藏 |
| DELETE | `/api/recruit/{id}/favorite` | 登录 | 取消收藏 |
| GET | `/api/recruit/favorites` | 登录 | 我的收藏 |
| GET | `/api/recruit/mine` | 登录 | 我发布的（团主，不脱敏） |
| POST | `/api/recruit/{id}/submit` | 登录(owner) | 提交审核 draft→pending |
| POST | `/api/recruit/{id}/cancel` | 登录(owner) | 取消招募 |
| DELETE | `/api/recruit/{id}` | 登录(owner) | 删草稿（逻辑删） |
| POST | `/api/recruit/{id}/apply` | 登录 | 报名（理由 ≥50 字） |
| GET | `/api/recruit/{id}/applications` | 登录(owner) | 报名列表 |
| GET | `/api/recruit/{id}/members` | 登录 | 成员列表 |

**报名审批**

| 方法 | 路径 | 鉴权 | 说明 |
|---|---|---|---|
| POST | `/api/application/{id}/approve` | 登录(owner) | 批准（名额满转候补） |
| POST | `/api/application/{id}/reject` | 登录(owner) | 驳回 |
| GET | `/api/application/mine` | 登录 | 我的申请 |

**管理员**

| 方法 | 路径 | 鉴权 | 说明 |
|---|---|---|---|
| POST | `/admin/login` | 游客 | 管理员登录 |
| GET | `/admin/recruit/pending` | admin | 待审列表（含自动体检） |
| POST | `/admin/recruit/{id}/approve` | admin | 通过 pending→recruiting |
| POST | `/admin/recruit/{id}/reject` | admin | 驳回 pending→draft + 理由 |

**行程共建（P3）**

| 方法 | 路径 | 鉴权 | 说明 |
|---|---|---|---|
| GET | `/api/trip/{tripId}` | owner/member | 行程详情 |
| GET | `/api/trip/by-recruit/{recruitId}` | owner/member | 按招募查行程 |
| POST | `/api/trip/{tripId}/day` | 编辑权限 | 加天 |
| PUT | `/api/trip/{tripId}/day/{dayId}` | 编辑权限 | 改天 |
| DELETE | `/api/trip/{tripId}/day/{dayId}` | 编辑权限 | 删天（至少留 1 天） |
| POST | `/api/trip/{tripId}/item` | 编辑权限 | 加地点项 |
| PUT | `/api/trip/{tripId}/item/{itemId}` | 编辑权限 | 改地点项（锁校验） |
| DELETE | `/api/trip/{tripId}/item/{itemId}` | 编辑权限 | 删地点项（冻结校验） |
| POST | `/api/trip/{tripId}/items/reorder` | 编辑权限 | 地点项排序（拖拽） |
| POST | `/api/trip/{tripId}/version` | 编辑权限 | 保存版本 |
| GET | `/api/trip/{tripId}/versions` | owner/member | 版本历史列表 |
| GET | `/api/trip/{tripId}/versions/{versionNo}` | owner/member | 版本详情（含快照） |
| GET | `/api/trip/{tripId}/versions/{from}/diff` | owner/member | 两版本并排 diff（`?target=`） |
| POST | `/api/trip/{tripId}/lock` | 编辑权限 | 加锁（day+slot） |
| PUT | `/api/trip/{tripId}/lock/{lockId}` | 编辑权限 | 心跳续期 |
| DELETE | `/api/trip/{tripId}/lock/{lockId}` | 编辑权限 | 释放锁 |
| GET | `/api/trip/{tripId}/locks` | owner/member | 查某天各时段占用 |
| POST | `/api/trip/{tripId}/version/{v}/rollback-request` | 编辑权限 | 提交回滚申请 |
| GET | `/api/trip/{tripId}/rollback-requests` | owner/member | 回滚申请列表 |
| POST | `/api/rollback/{requestId}/approve` | owner | 批准并执行回滚 |
| POST | `/api/rollback/{requestId}/reject` | owner | 驳回回滚 |
| POST | `/api/trip/{tripId}/vote` | 编辑权限 | 发起投票（团主直接 voting，成员待批） |
| GET | `/api/trip/{tripId}/votes` | owner/member | 投票列表 |
| GET | `/api/vote/{voteId}` | owner/member | 投票详情（截止前脱敏） |
| POST | `/api/vote/{voteId}/approve` | owner | 批准投票 |
| POST | `/api/vote/{voteId}/reject` | owner | 驳回投票 |
| POST | `/api/vote/{voteId}/ballot` | 成员 | 投票（一人一票） |
| POST | `/api/vote/{voteId}/decide` | owner | 平票团主决定 |
| POST | `/api/vote/{voteId}/confirm` | 发起人 | 确认写入行程 |

**健康检查**

| 方法 | 路径 | 鉴权 | 说明 |
|---|---|---|---|
| GET | `/api/ping` | 游客 | 健康检查（含 db=connected） |
| GET | `/api/ping/auth` | 登录 | 需 token 的探针 |

> 说明：编辑权限 = 团主 + 正式成员（`member_role=owner/member` 且未退出，`TripAccess` 组件统一校验）；候补只读。

## 3. 前后端约定

- **统一响应体**：`{ code, message, data }`（✅ 依据：`Result.java`）。
- **错误码语义**：`200` 成功、`400` 参数错误、`401` 未登录、`403` 无权限、`404` 不存在、`500` 系统错误（✅ 依据：`ResultCode.java`）。
- **业务错误返回 HTTP 200 + code**（非真实 HTTP 状态码）：`GlobalExceptionHandler` 捕获 `BusinessException` 返回 `Result.fail(code,msg)`，未设 `@ResponseStatus`，故 HTTP 层为 200（✅ 依据：`GlobalExceptionHandler.java`）。
- **时间格式**：`LocalDateTime` 前端传 ISO `YYYY-MM-DDTHH:mm:ss`；`LocalTime` 序列化默认带秒 `HH:mm:ss`，前端 `timeSlot` 需 `toHHmm` 截断对齐 `EditLockService.slot`（依据：会话记录）。
- **分页**：列表接口返回 `total` + 分页字段（见 `RecruitListDTO` / `RecruitListVO`）。
- **数组参数序列化**：axios 需自定义 `paramsSerializer` 把数组序列化为重复 key（`tagIds=1&tagIds=2`），而非 `tagIds[]=1`（✅ 依据：`web/src/utils/request.js` + 会话记录）。
- **脱敏口径**：探索式招募列表/详情对游客脱敏（目的地「未揭晓」、封面占位、草案不可见）；`mine` 与 `favorites` 不脱敏（`toListVO` 的 `desensitize` 参数控制）。

## 4. 未发现

- 无 OpenAPI/Swagger 文档、无 API 版本号（`/v1`）约定、无 GraphQL。
