# 测试报告（真实执行记录）

> 本文件只记录实际执行过的命令与结果。日期：2026-12-27。环境：Linux（无 Docker daemon），
> MySQL 8.0.46（本地实例，数据目录独立于原项目）、JDK 17.0.13、Maven 3.9.9、Node 20。

## 1. 环境与数据库

- 数据库 `bookmarket_prod` 由 **迁移账号** `bookmarket_migrator`（DDL）执行 Flyway，
  应用使用 **运行账号** `bookmarket_app`（仅 SELECT/INSERT/UPDATE/DELETE）。
- 启动日志确认 Flyway 应用 V1–V12，共 31 张表（16 基础表 + 14 扩展表 + `flyway_schema_history`）。
- `demo` profile 成功写入演示用户与书籍/订单数据（测试后 `user` 表 40 行，含冒烟新增账号）。

```sql
SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='bookmarket_prod';  -- 31
SELECT version, description FROM flyway_schema_history;
-- 1 baseline schema / ... / 8 p0 hardening / 9 p0 realname hash nullable
-- 10 single active payment and pay ref / 11 stage2 privacy moderation upgrade
-- 12 stage3 privacy and refund retry（清空历史 id_no_hash）
```

最小权限验证：`SHOW GRANTS FOR 'bookmarket_app'@'%'` 仅返回
`GRANT SELECT, INSERT, UPDATE, DELETE ON bookmarket_prod.*`；应用可正常读写，无法执行 DDL。

## 2. 后端自动化测试

命令：

```bash
cd backend && mvn -B verify
```

结果：本次记录（2026-12-27）为 **82 个测试全部通过，0 failures，0 errors，0 skipped。**
（Spring Boot 3.5.16 / Spring 6.2.19）。下表也只覆盖那一次运行。

> 现状说明：此后测试源码又有新增与扩充，`backend/src/test/java` 目前共 **116 个 `@Test` 方法、
> 22 个测试类**（含下表未列出的 `JwtJweRejectionTest`、`ModerationPrivateStorageTest`、
> `RefundProcessingTimeoutTest`、`HttpImageModerationGatewayTest` 等）。重跑后的用例数、耗时与
> 通过情况请以 `mvn -B verify` 的实际输出为准，并回填本节。

| 测试类 | 用例数 | 覆盖内容 | 耗时 |
| --- | --- | --- | --- |
| `AuthAddressPaymentTest` | 7 | Accept-Language 六语错误消息、traceId 响应头、地址快照、Mock 收银台支付与重复回调幂等、回调验签失败 401、超时关单、关单后支付自动退款 | 6.3s |
| `AfterSaleLogisticsTest` | 5 | 退货退款全流程、纠纷仲裁、拒绝后升级/驳回、超额申请校验、发货与轨迹权限 | 29.7s |
| `ModerationReportTest` | 5 | 高危评价自动拦截、中危进入人工审核、聊天敏感词拦截、举报下架与申诉恢复、无效目标举报 | 4.4s |
| `VerificationPrivacyTest` | 6 | 实名脱敏与信用分、拒绝分支、证件号防重复绑定、验证码频控与一次性、隐私导出、注销匿名化、错误密码 | 3.6s |
| `ChannelAdapterTest` | 4 | Mock 支付验签/时间窗、支付单号生成、Mock 物流轨迹推进、对象存储路径穿越防护 | 0.05s |
| `P0HardeningTest` | 10 | 并发支付回调、同一订单并发建支付单、第二笔成功支付自动退款、回调金额必填/退款态不可覆盖、累计退款校验、退款重试绕过拦截、部分+全额退款、已支付订单不可超时取消、支付/超时竞态、用户取消/支付回调竞态 | 7.4s |
| `P0IdentityPrivacyTest` | 11 | 注册短信验证码、手机号唯一、服务端同意版本、撤回限制、政策升级重同意、注销残留清理、进行中订单拒绝注销、导出限流/过期 | 6.2s |
| `P0ModerationTest` | 4 | 书籍标题/描述拦截、零宽字符归一化、昵称/售后描述拦截、图片名称审核与凭证鉴权 | 2.2s |
| `P0Stage2PrivacyTest` | 2 | 注销清理地区/支付回调/退款/书籍图片与文件/反馈/审核资产、被举报记录匿名化；导出含购物车/反馈/售后事件/审核资产/隐私请求/审计日志/被举报记录且无 500 条上限 | 4.2s |
| `P0Stage2ModerationTest` | 2 | 图片审核 pending 队列与管理员一次性放行、普通用户禁止访问队列 | 2.0s |
| `Stage3ConcurrencyTest` | 3 | 两个实例并发重试退款仅调用一次渠道且累计不超退、支付回调 vs 超时 errors 为空、取消 vs 回调无死锁/锁超时 | 2.3s |
| `ProductionConfigGuardTest` | 7 | production 默认值失败、禁止 mock/seed/demo/固定验证码、完整配置通过、demo 仅告警、默认部署拒绝固定验证码、空 profile 拒绝 mock 与占位口令 | 0.01s |
| `ProductionBeanGuardTest` | 2 | production 缺少真实适配器 Bean 时上下文启动失败、Bean 齐全时通过 | 0.6s |
| `MockImageModerationGatewayTest` | 3 | manual 模式正常图片进 pending、keyword 模式直接放行、manual 仍拒绝敏感图片 | 0.7s |
| `MigrationUpgradeTest` | 1 | V7→V12 升级：重复手机号/渠道交易号/退款单清理、同订单多张活跃支付单清理、active_order_id/uk_active_order/pay_payment_no、重复 HMAC 去重、历史 id_no_hash 清空 | 4.9s |
| `WebSocketOriginTest` | 2 | WebSocket 来源复用 CORS 白名单、允许配置来源并拒绝未知来源、丢弃通配符 | 0.002s |
| `ChatWebSocketHandlerTest` | 5 | 认证绑定、JWT 过期断开、tokenVersion 变更断开、封禁断开、closeUser 立即失效 | 0.4s |
| `IpUtilTest` | 3 | 不可信直连不能伪造 XFF、代理链从右向左解析、X-Real-IP 仅在可信代理后生效 | 0.002s |

集成测试连接真实 MySQL（`jdbc:mysql://127.0.0.1:3306/bookmarket_test`），每次用例前清空业务表，
Flyway 保持结构一致。

## 3. 端到端冒烟测试（真实 HTTP）

命令：

```bash
python3 scripts/smoke_test.py http://127.0.0.1:8080
```

结果：**13 个步骤全部通过**（日志 `docs/tests/results/smoke-20261227-043125-stage3.log`，基于阶段三最终 Spring Boot 3.5.16 构建）。

| 步骤 | 实际结果 |
| --- | --- |
| 管理员登录 | 成功获取 JWT |
| 注册卖家 / 买家 | 先发 `register` 短信（固定 123456），注册成功并返回 token |
| 发布书籍 + 管理员审核 | 书籍进入 `approved` |
| 新增默认地址 | 地址创建成功 |
| 下单 | 订单生成，`receiverName` 为地址快照值 |
| Mock 收银台支付 | 支付单 `success`，订单 `paid` |
| 卖家发货 + 买家查轨迹 | 运单 `MOCK...`，轨迹 1 条 |
| 申请售后并卖家同意 | 生成退款单，售后 `refunded`，支付单 `refunded` |
| 短信 + 实名 | 状态 `verified`，证件号返回 `310101********1899` |
| 隐私同意 + 异步导出 | POST 创建任务、轮询 `completed`、下载 JSON 含 account/orders 等 |
| 后台统计 | 返回 `pendingAfterSales`、`pendingReports` 等字段 |
| traceId | 响应头含 `X-Trace-Id` |

## 4. 多语言错误消息验证

```bash
for L in zh-CN en ja ko es fr; do
  curl -s -X POST localhost:8080/api/user/login -H "Accept-Language: $L" \
    -H 'Content-Type: application/json' -d '{"username":"admin","password":"bad"}'
done
```

实际返回（节选）：

| 语言 | message |
| --- | --- |
| zh-CN | 用户名或密码错误 |
| en | Incorrect username or password |
| ja | ユーザー名またはパスワードが正しくありません |
| ko | 사용자 이름 또는 비밀번호가 올바르지 않습니다 |
| es | Nombre de usuario o contraseña incorrectos |
| fr | Identifiant ou mot de passe incorrect |

连续失败触发登录锁定后，同样按语言返回 429 文案（示例：FR “Trop de tentatives… 299 secondes”）。

## 5. 可观测性

- `GET /actuator/health` 返回 `{"status":"UP"}`（含 DB 探针）。
- `GET /actuator/prometheus` 未携带管理员 JWT 时返回 401；携带后可见
  `bookmarket_payment_success_total`、`bookmarket_order_created_total` 等业务指标。
- 每个响应都带 `X-Trace-Id`；日志格式：`... [traceId=xxx] [user=1] ...`。

## 6. 备份脚本

```bash
DB_NAME=bookmarket_prod FLYWAY_USER=bookmarket_migrator MIGRATOR_DB_PASSWORD=*** \
  bash scripts/backup.sh /tmp/bm-backups
```

结果：生成 `bookmarket_prod-20261227-013938.sql.gz`（16K），`gzip -t` 与
“包含 CREATE TABLE”校验通过；使用最小权限迁移账号导出时无告警（已加 `--no-tablespaces`）。

## 7. 前端构建与多语言

```bash
cd frontend
npm run build
cd ..
node scripts/check-i18n.mjs   # 扫描 t('...') 调用并与六个语言包对比
```

实际结果：

- `npm run build` 通过，`✓ built in 19.71s`；产物在 `frontend/dist/`，入口
  `index-DSYwRJbt.js` 408.77 kB（gzip 138.10 kB），Element Plus 与 ECharts 已拆分。
- 六个语言包均为 **1046 个键**，源码实际引用 **997 个键，缺失 0**（zh-CN / en / ja / ko / es / fr）。
- 语言切换写入 `localStorage.bm_locale`，直接访问带该值的页面时按所选语言渲染；Element Plus
  组件文案通过 `ElConfigProvider` 同步切换；axios 自动携带 `Accept-Language`，后端错误消息随之本地化。
- 界面截图由 Playwright + Chromium 在 1440×960 视口下生成，保存在
  `docs/screenshots/`，覆盖登录、首页、书籍列表/详情、购物车、订单（含地址快照）、聊天、个人中心、
  收货地址、后台仪表盘/用户/审核/订单/分类/公告/审计日志/售后仲裁/内容审核/举报申诉/敏感词，
  以及英文首页 `28-home-en.png`。数据来自 `demo` 种子与本地演练数据，未做修图。
  个人中心页面因新增“手机号换绑验证码/异步导出”交互，旧截图已删除，待重新截图后再补充。

## 8. 安全与配置校验（本轮新增）

### 8.1 production fail-fast 实测

在干净库 `bookmarket_prodfail` 上以 `SPRING_PROFILES_ACTIVE=prod` 启动、故意不提供生产密钥：

```bash
SPRING_PROFILES_ACTIVE=prod DB_NAME=bookmarket_prodfail DB_USER=... APP_DB_PASSWORD=... \
  java -jar target/bookmarket.jar
```

实际退出码 `1`，日志一次性输出：

```
启动配置校验失败，请修复以下问题后重试：
 - JWT_SECRET（app.jwt.secret）为空，至少需要 32 字节随机串
 - APP_DB_PASSWORD 仍是默认或占位密码，production 必须更换
 - ID_HMAC_SECRET（app.privacy.id-hmac-secret）为空，无法安全存储身份证号
 - CHANNEL_MODE（app.channel.mode）为空，production 必须显式配置渠道模式
 - PAYMENT_CHANNEL（app.payment.default-channel）生产必须配置为真实渠道，不能为空或 mock
 - 缺少 PAYMENT_PROVIDER：production 需明确 wechat 或 alipay
 - 缺少 SMS_PROVIDER / SMS_ACCESS_KEY_ID / SMS_ACCESS_KEY_SECRET / SMS_SIGN_NAME / SMS_TEMPLATE_CODE
 - 缺少 REALNAME_PROVIDER / REALNAME_ACCESS_KEY_ID / REALNAME_ACCESS_KEY_SECRET
 - 缺少 LOGISTICS_PROVIDER / KUAIDI100_CUSTOMER / KUAIDI100_KEY
 - STORAGE_PROVIDER 必须配置为真实对象存储（如 oss），production 不允许本地磁盘
 - 缺少 BOOTSTRAP_ADMIN_USERNAME / BOOTSTRAP_ADMIN_PASSWORD
 - production CORS 禁止通配符 *，请配置精确域名
配置说明见 docs/INTEGRATION.md 与 .env.example
```

校验由 `BeanFactoryPostProcessor` 执行，发生在 DataSource/Flyway 之前，因此数据库连不上时也能先看到配置缺失清单。

### 8.2 日志脱敏实测

清空 `backend/logs` 后重启 demo，发送一次错误密码登录与一次注册短信，再扫描日志：

```bash
grep -icE 'SensitivePass123|LoginRequest|smscode|13800001234|Bearer |eyJ' backend/logs/bookmarket.log
# 0
```

`org.springframework.web` 锁定 `WARN`，请求体（含密码/验证码）不再写入日志；Mock 短信只记录脱敏手机号；
实名日志不记录身份证号。

### 8.3 其他安全项

- `docker-compose.yml`：仅 `frontend` 映射宿主机端口；MySQL/后端使用 `expose`，只在 compose 内网。
- Nginx：CSP、HSTS、`X-Content-Type-Options`、`X-Frame-Options`、`Referrer-Policy`、`Permissions-Policy`。
- `IpUtil`：仅当直连方在 `TRUSTED_PROXIES` 内才解析 `X-Forwarded-For` / `X-Real-IP`。
- 身份证号：`HMAC-SHA256(ID_HMAC_SECRET)` + 脱敏展示，历史无盐 SHA-256 列置空。
- JWT：默认 12 小时；`POST /api/user/logout` 与改密递增 `tokenVersion`，旧 token 立即失效。
- 上传：按 `book/avatar/evidence` 分目录；凭证需登录且仅本人/管理员可读，并有单文件与每日配额。

## 9. 未验证项（如实说明）

- 当前环境没有 Docker daemon，`docker compose up` 与镜像构建未在本机执行；
  Dockerfile/compose 已通过静态检查，CI 中会在 GitHub Runner 上执行镜像构建。
- 真实微信支付/支付宝/快递100/短信/OSS 未接入，全部为 Mock 适配器；production 仅做参数校验与
  fail-fast，接口与验签约定见 `docs/INTEGRATION.md`。
- 图片审核目前基于文件名与上传元数据，未接入真实图像内容识别。
- 未做压力测试与移动端真机适配。
