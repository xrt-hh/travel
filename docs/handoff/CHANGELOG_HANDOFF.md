# CHANGELOG_HANDOFF.md — 交接变更记录

> 最后更新时间：2026-12-03 17:16 (GMT+8)
> 对应 commit（HEAD）：`b953caab9cc2327d52583816b3408ce52f1c1c27`
> 当前分支：`main`
> git 历史现为 3 次 commit（见下「提交历史」）；早期（P0~P2/T5）时间线因初始 commit 粒度粗仍据文档+会话整理，P3 起已由 commit 固化。

---

## 提交历史（git log，✅ 已验证）

| hash（短） | 时间 | 说明 |
|---|---|---|
| `b953caa` | 2026-12-03 17:16 | docs: 新增项目交接文档包 docs/handoff |
| `6345e02` | 2026-12-03 17:16 | feat: P3 行程共建四大机制（版本快照/编辑锁/投票/回滚） |
| `1218fd8` | 2026-12-02 21:40 | 初始提交（不含 P3） |

---

## 2026-12-03

- **P3 模块 D：回滚 + 投票裁决**（纯后端 + 测试）：
  - 新增 `RollbackRequest` / `Vote` / `VoteOption` / `VoteBallot` 实体 + Mapper；
  - `RollbackService`：提交申请 / 列表 / 批准执行回滚 / 驳回，48h 过期；回滚=取快照重建行程 + 追加新版本（`rollback_from`）；
  - `VoteService`：发起（团主直接 voting / 成员待批）/ 批准 / 驳回 / 一人一票 / 详情截止前票数脱敏 / 相对多数结算 / 平票按 `tie_rule` / confirm 写入行程并生成新版本；
  - `VoteSettleTask` 定时结算 + `TripService` 注入 `VoteMapper` 冻结校验（投票期间该天编辑拦截）；
  - 测试 `RollbackTest`(8) + `VoteTest`(11)；全量 **123 用例全绿**（🔶 会话记录，本次交接未重跑）。

## 2026-12-02

- **P3 模块 B + C：版本快照/历史/diff + 双键编辑锁**：
  - `TripVersion` 实体 + 快照序列化 + 字段级 diff 引擎（天按 dayIndex、地点项按 name 对齐）；
  - `EditLock` 实体 + 双键锁（day+slot）+ TTL 5min + 心跳 + 唯一约束兜底 + 过期懒清理 + 保存兜底；
  - 编辑权限放开到「团主 + 正式成员」（`TripAccess` 组件）；`formTrip` 自动生成 v1；
  - 测试 `TripVersionTest`(7) + `EditLockTest`(8)；全量 104 用例全绿。

- **P3 模块 A：行程共建 + 成团流转**：
  - `Trip` / `TripDay` / `TripItem` 实体 + 天/地点项 CRUD + 拖拽排序；
  - 成团流转 B 版：名额满→waiting→截止→formed（`TripFormedTask` 定时任务）；
  - 前端 `TripEdit.vue`（vuedraggable 拖拽 + 地点选择）；测试 `TripTest`(10)。

- **T5.1 + T5.2 管理员审核**：`admin` 登录 / 待审列表（自动体检）/ 通过 / 驳回（附 `reject_reason`，recruit 表 `ALTER` 加字段）。

- **T1.12 我发布的**：`GET /api/recruit/mine` + 前端 `MyRecruits.vue`（8 态徽章 + 驳回理由）。

- **T1.7 草稿/提交审核/取消招募** + **P2 报名审批与名额控制**（含 FOR UPDATE 修复超卖 bug）也在本日完成。

- **Git 首次 commit `1218fd8`**（171 文件；此时**不含** P3 模块）。

## 2026-12-01

- **T1.4 地点库 + 搜索接口**（30 条种子）；
- **T1.5 招募发布接口**（普通/探索式两套表单）；
- **T1.6 探索式脱敏 + 详情接口**；
- **T1.9 收藏**、**T1.8 招募列表**、**T1.11 前端列表/详情页**、**T1.10 发布页 + 登录页** 陆续完成（前端）。

## 2026-11-28

- **P0 地基**：双工程骨架 + JWT + 跨域 + MyBatis-Plus 配置完成；
- **T1.1 注册/登录/资料 CRUD**；
- **T1.3 密码强度 + 找回密码（伪验证码）**；**T1.2 邮箱验证跳过**（缺 SMTP）。

## 2026-11-20

- 计划编制 + 数据库模型落地（T0.6 / T0.7），24 张表建好。

---

## 破坏性 / 需注意的变更（影响新模型接手）

1. **P3 模块全部未提交**：`1218fd8` 不含 P3，切分支会丢（见 `HANDOFF.md` §3 / `TASKS.md` P0-1）。
2. **recruit 表加 `reject_reason` 字段**（开发库已 `ALTER`，schema.sql 应已同步，接手后需确认二者一致）。
3. **成团时机语义**：`approve` 名额满只到 `waiting`，要等定时任务才 `formed`（演示/测试注意）。
4. **编辑权限从「仅团主」改为「团主+正式成员」**：模块 A 早期仅团主可编辑，现已放开。
5. **数据库口令曾失效**：旧口令作废，现口令在 `application-local.yml`（未读取，需负责人提供）。
