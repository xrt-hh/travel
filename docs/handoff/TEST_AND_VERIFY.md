# TEST_AND_VERIFY.md — 测试与验收

> 最后更新时间：2026-12-03 17:00 (GMT+8)
> 对应 commit（HEAD）：`1218fd897b423aafaa5844a15221be9893519002`
> 当前分支：`main`

---

## 1. 测试框架与目录（✅ 依据：`server/pom.xml` + 文件扫描）

- 框架：**JUnit 5** + `spring-boot-starter-test` + **MockMvc**（`@SpringBootTest` + `@AutoConfigureMockMvc`）。
- 测试目录：`server/src/test/java/com/travel/platform/`，分三包：
  - `controller/`：15 个 HTTP 集成测试（用 MockMvc 调接口，**连真实开发库**）；
  - `service/impl/ConcurrentQuotaTest.java`：并发名额控制测试（100 并发）；
  - `util/JwtUtilTest.java`：JWT 工具单测。

**17 个测试类清单**：

```
controller/AdminAuditTest
controller/ApplicationTest
controller/AuthFlowTest
controller/EditLockTest
controller/FavoriteTest
controller/PlaceSearchTest
controller/RecruitCreateTest
controller/RecruitDetailTest
controller/RecruitLifecycleTest
controller/RecruitListTest
controller/RecruitMineTest
controller/RollbackTest
controller/TripTest
controller/TripVersionTest
controller/VoteTest
service/impl/ConcurrentQuotaTest
util/JwtUtilTest
```

## 2. 如何跑测试

```bash
cd server
mvn test                                   # 全量（⚠️ 会写开发库）
mvn test -Dtest=TripTest                   # 单个类
mvn test -Dtest=TripVersionTest,EditLockTest   # 多个类
mvn clean package                          # 全量测试 + 打包
```

## 3. 当前测试基线

| 项 | 结果 | 可信度 |
|---|---|---|
| 后端编译 `mvn compile` | ✅ exit 0（本次交接会话验证，2026-12-03） | ✅ 已验证 |
| 前端构建 `npm run build` | ✅ exit 0，25.66s（有 chunk 体积警告，非阻断） | ✅ 已验证 |
| 全量测试 `mvn test` | 🔶 **上次会话（2026-12-03 早些时候）结果：123 用例全绿、BUILD SUCCESS** | 🔶 会话记录，**本次未重跑** |
| 本交接会话 `mvn test` | ⚠️ **未运行**（会写开发库 `travel_bishe`，按交接规则跳过） | ⚠️ 未运行 |

> 说明：集成测试通过 JdbcTemplate 向真实 MySQL 写入/清理测试数据（测试内做幂等清理），**跑测试会改开发库**，故本次交接未重跑 `mvn test`。上次会话「123 用例全绿」来源为会话记录，**需人工复核或由负责人在确认安全后重跑**。

## 4. 修改代码后必须执行的验证命令

```bash
cd server && mvn compile                        # 编译必须过
cd server && mvn test -Dtest=<改动的测试类>      # 相关测试（需确认会写开发库）
cd web && npm run build                         # 前端改动后必须过
```

**前端无 lint/typecheck**（未发现 ESLint/TS 配置），以 `npm run build` 作为唯一前端门禁。

## 5. 手工验收步骤（冒烟）

1. 启动后端 + 前端（见 `ENV_AND_RUN.md`）；
2. 浏览器打开 `http://localhost:5173`，首页应显示后端连通（`/api/ping` 返回 `db=connected`）；
3. 注册/登录 → 发布招募（普通/探索式）→ 草稿提交审核；
4. 管理员 `admin` 登录 → 待审列表 → 通过 → 招募进入 `recruiting`；
5. 其他账号报名 → 团主审批 → 名额满成团（`waiting`）→ 等定时任务过截止 → `formed` 生成行程；
6. 打开 `TripEdit` → 加锁编辑 → 保存版本 → 查看历史 → 发起投票/回滚；
7. 收藏、我的发布、我的申请等页面正常。

## 6. 测试的外部依赖 / mock 方式

- **数据库**：测试**依赖真实 MySQL**（`application-local.yml` 提供连接）。⚠️ **未使用 H2 / testcontainers / mock 数据库**。
- **跳过条件**：无数据库或 `application-local.yml` 缺失时，集成测试无法运行。
- **并发测试注意**（✅ 依据：`ConcurrentQuotaTest` 与既往经验）：
  - 线程池大小必须 ≥ 并发任务数，否则 CountDownLatch 死锁；
  - `member` 表名在 MySQL 8+ 非保留字，可不用反引号；
  - MockMvc 断言中文响应用 `getContentAsByteArray()`（避免 `getContentAsString()` 乱码）。

## 7. 未运行的测试（明确标注）

- **本交接会话未运行 `mvn test` / `mvn clean package`**（会写开发库）。基线「123 用例全绿」为上次会话结果，**待人工重跑确认**。
