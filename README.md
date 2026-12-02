# 主题旅行社交与行程共建平台 —— 启动说明

> 课题：基于 SpringBoot+Vue 的主题旅行社交与行程共建平台的设计与实现
> 单仓库双工程：`server/`（后端）+ `web/`（前端）

## 一、环境要求（本机已就绪）

| 项 | 版本 |
|---|---|
| JDK | 21（本机 21.0.7） |
| Maven | 3.9+（本机 3.9.9，本地仓库已指向 `D:\maven-repo`） |
| Node.js | 20+（本机 22.22.2，npm 缓存已指向 `D:\npm-cache`） |
| MySQL | 9.x（本机 9.3.0） |

## 二、数据库（已就绪，无需重建）

- 库名 `travel_bishe`，账号 `travel_bishe`，24 张表已由 `数据库设计/schema.sql` 建好并验证。
- 如需重建：`mysql -u<账号> -p < 数据库设计/schema.sql`

## 三、配置说明（密钥不入库）

- `server/src/main/resources/application-local.yml`：本地密钥文件（数据库口令 / AI key / SMTP 授权码），已被 `.gitignore` 排除，**严禁提交**。
- JWT 密钥通过环境变量 `JWT_SECRET` 注入，默认值仅用于本地开发；有效期 `JWT_EXPIRE_DAYS`（默认 7 天）。
- 后端端口 `8080`，前端端口 `5173`。

## 四、启动步骤

### 后端

```bash
cd server
mvn package -DskipTests
java -jar target/travel-server-0.0.1-SNAPSHOT.jar
```

> ⚠️ 注意：因项目路径含中文（`D:\WorkBuddy\旅行毕设`），`mvn spring-boot:run` 会报
> `ClassNotFoundException: com.travel.platform.TravelApplication`（spring-boot-maven-plugin
> run goal fork JVM 对中文路径的已知限制）。**统一用 `java -jar` 方式启动**，功能等价。

### 前端

```bash
cd web
npm install
npm run dev
```

浏览器访问 http://localhost:5173 ，首页会请求 `/api/ping` 显示后端连通状态。

## 五、联调自检（P0 已通过）

| 检查项 | 命令 | 预期 |
|---|---|---|
| 后端健康 | `curl http://localhost:8080/api/ping` | `code=200` 且 `db=connected` |
| 无 token 受保护接口 | `curl http://localhost:8080/api/ping/auth` | `code=401` |
| 带 token 受保护接口 | `curl -H "Authorization: Bearer <token>" http://localhost:8080/api/ping/auth` | `code=200` 且返回 `userId` |
| 前端 proxy 转发 | `curl http://localhost:5173/api/ping` | 同上 `db=connected` |

> 测试 token 可由 `mvn test -Dtest=JwtUtilTest` 生成，写于 `server/target/generated-token.txt`。
