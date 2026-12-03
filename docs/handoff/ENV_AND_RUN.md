# ENV_AND_RUN.md — 环境与运行

> 最后更新时间：2026-12-03 17:00 (GMT+8)
> 对应 commit（HEAD）：`1218fd897b423aafaa5844a15221be9893519002`
> 当前分支：`main`

---

## 1. 本地开发环境要求（✅ 依据：`README.md` + `server/pom.xml` + `web/package.json`）

| 项 | 版本要求 | 本机实际 |
|---|---|---|
| JDK | 21 | 21.0.7 |
| Maven | 3.9+ | 3.9.9（本地仓库已指向 `D:\maven-repo`） |
| Node.js | 20+ | 22.22.2（npm 缓存已指向 `D:\npm-cache`） |
| MySQL | 9.x | 9.3.0 |

> ⚠️ 本机 C 盘容量紧张，Maven 仓库与 npm 缓存已迁到 D 盘（`D:\maven-repo`、`D:\npm-cache`）。若换机器需调整 `~/.m2/settings.xml` 与 npm 缓存路径。

## 2. 依赖安装 / 启动 / 构建 / 测试 / lint / typecheck

```bash
# ---- 后端 ----
cd server
mvn compile                 # 编译（只读，不写库）
mvn package -DskipTests     # 打包（产出 target/travel-server-0.0.1-SNAPSHOT.jar）
java -jar target/travel-server-0.0.1-SNAPSHOT.jar   # 启动（端口 8080）
mvn test                    # 跑测试（⚠️ 会写开发库，见 TEST_AND_VERIFY.md）

# ---- 前端 ----
cd web
npm install                 # 安装依赖
npm run dev                 # 启动开发服务器（端口 5173，proxy /api → 8080）
npm run build               # 生产构建（产出 dist/）
npm run preview             # 预览构建产物
```

- **lint / typecheck**：⚠️ 未发现 ESLint / Prettier / TypeScript 配置（前端为 JS，非 TS；`web/package.json` 无 lint 脚本）。

## 3. 环境变量清单（✅ 依据：`application.yml` + `README.md`；不写真实密钥）

| 变量名 | 用途 | 是否必填 | 占位符示例 |
|---|---|---|---|
| `JWT_SECRET` | JWT HS256 签名密钥 | 生产必填（本地有默认值） | `请使用至少 32 字节随机串` |
| `JWT_EXPIRE_DAYS` | token 有效期（天） | 选填 | `7`（默认） |
| 数据库连接 | 库地址/账号/口令 | **必填**（本地已有） | 见下 |

**数据库连接不在环境变量**，而在 `server/src/main/resources/application-local.yml`（已被 `.gitignore` 排除，**未读取其内容**）。该文件据 README 含：数据库口令、AI key、SMTP 授权码。新机器需自建该文件，参考结构（仅示意，非真实值）：

```yaml
spring:
  datasource:
    url: jdbc:mysql://127.0.0.1:3306/travel_bishe?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai
    username: <数据库账号>
    password: <数据库口令>
    driver-class-name: com.mysql.cj.jdbc.Driver
```

> ⚠️ **红线**：`application-local.yml`、`*.pem`、`.env`、`.workbuddy/` 均被 `.gitignore` 排除，**严禁提交**（见 `AGENTS.md`）。

## 4. 常见启动错误与解决办法

| 错误 | 原因 | 解决 |
|---|---|---|
| `mvn spring-boot:run` 报 `ClassNotFoundException: com.travel.platform.TravelApplication` | 中文路径 `D:\WorkBuddy\旅行毕设` 下 spring-boot-maven-plugin run goal fork JVM 的已知限制 | 改用 `mvn package -DskipTests && java -jar ...`（✅ 依据：`README.md`） |
| 后端起不来 / 连库失败 | `application-local.yml` 缺失或口令错误 | 确认该文件存在且数据库口令正确（本地库 `travel_bishe`） |
| 前端请求 `/api` 404 | 后端未启动，或 vite 代理未生效 | 先启后端，确认 `web/vite.config.js` 代理 `/api → 8080` |
| 登录返回 401 | token 过期/缺失 | 重新登录；`JWT_EXPIRE_DAYS` 默认 7 天 |

## 5. 部署与回滚

⚠️ **未发现部署配置**：仓库内无 Dockerfile、docker-compose、CI（无 `.github/workflows`、无 GitLab CI）、无云部署脚本。项目当前仅本地运行。如需部署，需自建方案（不在本次交接范围）。
