# 外部渠道接入与生产配置指南

> 本项目的支付、物流、短信、实名、对象存储全部走 **适配器接口 + Mock 实现**。
> 本地 demo 默认 `CHANNEL_MODE=mock`，不需要任何真实商户资质即可跑通完整业务闭环。
>
> **仓库不包含任何真实生产密钥、数据库密码、渠道参数或默认管理员账号。**
> 生产所需的值一律通过环境变量注入；`docs/INTEGRATION.md`、`.env.example`、
> `application.yml` 注释、`README.md`、`docker-compose.yml` 使用同名同义的配置项。
> 生产（`prod`/`production` profile）启动时会强校验，缺失或仍为占位值时 **fail-fast**，
> 并在日志中一次性列出全部缺失项。

## 1. 设计约定

| 能力 | 接口 | Mock 实现 | 真实实现放置位置建议 |
| --- | --- | --- | --- |
| 支付 | `channel/payment/PaymentGateway` | `MockPaymentGateway` | `channel/payment/wechat/`、`channel/payment/alipay/` |
| 物流 | `channel/logistics/LogisticsGateway` | `MockLogisticsGateway` | `channel/logistics/kuaidi100/` |
| 短信 | `channel/sms/SmsGateway` | `MockSmsGateway` | `channel/sms/aliyun/` |
| 实名 | `channel/identity/IdentityGateway` | `MockIdentityGateway` | `channel/identity/vendor/` |
| 对象存储 | `channel/storage/ObjectStorage` | `LocalObjectStorage` | `channel/storage/oss/` |
| 图片审核 | `channel/moderation/ImageModerationGateway` | `MockImageModerationGateway` | `channel/moderation/vendor/` |

Mock 实现均带 `@ConditionalOnProperty(name = "app.channel.mode", havingValue = "mock", matchIfMissing = true)`，
**只在 `demo`/`test` profile 或显式 `CHANNEL_MODE=mock` 时加载**。接入真实渠道时：

1. 新建实现类，加 `@Component` 与 `@ConditionalOnProperty(name = "app.channel.mode", havingValue = "production")`。
2. 或者按渠道细分：`app.channel.payment.provider=wechat`，让多个实现共存，由 `PaymentService` 按 `payment.channel` 路由。
3. 业务层只依赖接口与标准模型（`PaymentCallback`、`TrackingEvent` 等），不要泄漏渠道 SDK 类型。
4. 真实实现必须读取 `app.channel.*` 下的配置；缺失时由 `ProductionConfigGuard` 在启动阶段拦截。

### 1.1 生产启动校验（fail-fast）

`ProductionConfigGuard` + `StartupConfigValidator` 在容器启动时校验，`prod`/`production`
或 `STRICT_CONFIG=true` 时执行严格模式。典型失败日志：

```
启动配置校验失败，请修复以下问题后重试：
 - JWT_SECRET（app.jwt.secret）为空，至少需要 32 字节随机串
 - APP_DB_PASSWORD（spring.datasource.password）为空
 - CHANNEL_MODE（app.channel.mode）为空，production 必须显式配置渠道模式
 - PAYMENT_CHANNEL（app.payment.default-channel）生产必须配置为真实渠道，不能为空或 mock
 - 缺少 PAYMENT_PROVIDER：production 需明确 wechat 或 alipay
 - 缺少 SMS_ACCESS_KEY_ID（app.channel.sms.access-key-id）
 - production 禁止 CHANNEL_MODE=mock，必须配置真实支付/短信/实名/物流/存储渠道
 - production 必须设置 BOOTSTRAP_ADMIN_ENABLED=true 并提供初始管理员
配置说明见 docs/INTEGRATION.md 与 .env.example
```

严格模式规则（`prod`/`production`、`STRICT_CONFIG=true`，以及 **profile 为空的默认部署**）：

- `JWT_SECRET` 为空、少于 32 字符、或仍为示例值 → 失败。
- `APP_DB_PASSWORD` 为空或为常见默认值 → 失败。
- `ID_HMAC_SECRET` 为空 → 失败（身份证号 HMAC 必须使用独立 salt）。
- `CHANNEL_MODE=mock`、`MOCK_ENDPOINTS_ENABLED=true`、`DEMO_ENABLED=true` → 失败
  （默认部署想跑演示必须显式 `SPRING_PROFILES_ACTIVE=demo`）。
- `MOCK_SMS_CODE` / `app.channel.sms.mock.fixed-code` 非空 → 失败；固定验证码只在 `demo`/`test` 生效。
- 非 `demo`/`test` 的默认部署注入固定验证码或开启 mock 端点同样启动失败。
- Flyway `locations` 含 `db/seed`（demo 种子）→ 失败。
- 真实渠道参数按 `PAYMENT_PROVIDER` 分支逐项校验，全部缺失项汇总报错。
- 图片审核：`IMAGE_MODERATION_PROVIDER` 为空或没有对应 `ImageModerationGateway` Bean → 失败。
- `BOOTSTRAP_ADMIN_ENABLED=true` 且账号/强密码齐全才允许启动；仓库不带默认管理员。
- `CORS_ALLOWED_ORIGINS` 为空或含 `*` → 失败。

## 2. 支付

### 2.1 接口

```java
public interface PaymentGateway {
    String channel();                                                  // 与 payment_order.channel 对应
    PaymentIntent create(PaymentCreateCommand command);                // 下单，返回渠道交易号 + 收银台地址
    PaymentCallback parseCallback(String rawBody, Map<String,String> headers); // 验签 + 解析
    RefundResult refund(RefundCommand command);                        // 退款
    PaymentQueryResult query(String paymentNo);                        // 主动查单（回调丢失时补偿）
}
```

### 2.2 当前 Mock 行为

- `POST /api/payments` 创建 `payment_order`，状态 `created`，15 分钟过期（`PAYMENT_EXPIRE_MINUTES`）。
- 前端打开 Mock 收银台，点击“模拟支付成功”调用 `POST /api/payments/mock/pay`；
  后端按**真实回调同样链路**构造报文并用 HMAC-SHA256 签名，再走 `POST /api/payments/callback/mock` 的处理逻辑。
- Mock 端点仅在 `MOCK_ENDPOINTS_ENABLED=true` 且非 production 时注册；production 强制关闭。
- 回调签名：`X-Channel-Timestamp` + `X-Channel-Signature = hex(HMAC-SHA256(secret, timestamp + "\n" + rawBody))`，
  默认时间窗 ±300 秒（`PAYMENT_CALLBACK_WINDOW_SECONDS`）。
- 入账幂等：同一 `provider_trade_no` 唯一；`payment_order.status=success` 直接返回；
  **回调金额必填且必须与支付单一致**；`refunded`/`partial_refunded` 状态不会被回调覆盖；
  订单已关闭则自动创建 `refund_order` 原路退回。
- 所有状态变更使用条件更新并检查影响行数，并发重复回调只会成功一次。
- 退款重试：失败单由定时任务补偿，取得“订单→支付单→退款单”行锁后**重新读取状态**，
  并通过 `failed → processing` 条件更新抢占；多实例部署下只有一个实例会调用渠道退款，
  重试前重新累计已退金额，超过实付金额立即停止并转人工。
  若实例在调用渠道后退款单停留在 `processing`（进程崩溃），不会自动再次出款，需人工对账后处理。
- 并发锁顺序统一为 **订单 → 支付单 → 退款单**（创建支付、回调、取消、超时、注销、售后退款一致），
  避免多路径反向加锁死锁。
- 超时：`PaymentService` 每分钟关闭过期支付单；`OrderService` 每 5 分钟关闭超时订单（仅未支付），
  取消成功后才恢复书籍上架。

### 2.3 替换为微信支付（API v3）

配置项（`.env`）：

```dotenv
CHANNEL_MODE=production
PAYMENT_PROVIDER=wechat
PAYMENT_CHANNEL=wechat
WECHAT_PAY_APP_ID=wx...
WECHAT_PAY_MCH_ID=1900000000
WECHAT_PAY_API_V3_KEY=32位APIv3密钥
WECHAT_PAY_MERCHANT_SERIAL_NO=商户证书序列号
WECHAT_PAY_PRIVATE_KEY_PATH=/run/secrets/apiclient_key.pem
```

实现要点：

1. `create`：调用 `POST https://api.mch.weixin.qq.com/v3/pay/transactions/native`（或 JSAPI/H5），
   `out_trade_no` 使用平台 `paymentNo`，`notify_url` 指向 `https://<域名>/api/payments/callback/wechat`，
   返回 `code_url` 写入 `payUrl`（前端渲染二维码）。
2. `parseCallback`：
   - 验签：使用微信平台证书对 `Wechatpay-Timestamp`、`Wechatpay-Nonce`、`body` 计算 SHA256-RSA2048 签名；
   - 时间窗：`|now - Wechatpay-Timestamp| > 300s` 直接拒绝；
   - 解密：`resource` 字段用 APIv3 密钥 AES-256-GCM 解密，得到 `out_trade_no`、`transaction_id`、`amount.total`；
   - 映射为 `PaymentCallback(paymentNo, providerTradeNo, amount/100, success=TRADE_SUCCESS, rawStatus)`。
3. `refund`：调用 `/v3/refund/domestic/refunds`，`out_refund_no` 使用平台 `refundNo`。
4. 回调响应：成功返回 `{"code":"SUCCESS"}`；验签失败返回 401 + `{"code":"FAIL","message":"..."}`。

### 2.4 替换为支付宝

```dotenv
PAYMENT_PROVIDER=alipay
PAYMENT_CHANNEL=alipay
ALIPAY_APP_ID=2021...
ALIPAY_PRIVATE_KEY=应用私钥
ALIPAY_PUBLIC_KEY=支付宝公钥
```

- 下单：`alipay.trade.page.pay`（PC 网站支付）或 `alipay.trade.wap.pay`，`out_trade_no=paymentNo`。
- 回调：`POST /api/payments/callback/alipay`，使用 RSA2 对**排序后的表单参数**验签（注意剔除 `sign`、`sign_type`），
  校验 `app_id`、`seller_id`、`total_amount` 与支付单一致，`trade_status` 为 `TRADE_SUCCESS` / `TRADE_FINISHED`。
- 退款：`alipay.trade.refund`，`out_request_no=refundNo`。

### 2.5 回调与退款安全清单

- [x] 验签失败一律 401，不落任何业务状态
- [x] 时间戳窗口校验，拒绝重放
- [x] 回调金额必填并与平台支付单严格比对
- [x] `provider_trade_no` 唯一 + 条件更新 + 行数检查保证幂等
- [x] `refunded` / `partial_refunded` 不被重复支付回调覆盖
- [x] 回调原文存入 `payment_order.callback_payload` 便于对账
- [x] 订单已关闭后的支付成功自动退款
- [x] 退款按 payment 累计：`(payment_id, after_sale_id)` 唯一 + 支付单行锁 + 累计已退金额校验
- [x] 退款失败写入 `retry_count` / `next_retry_at`，由定时任务重试补偿
- [ ] 生产环境建议再加：渠道侧证书轮换、IP 白名单、异步通知重试告警

## 3. 物流

接口：`create` 生成运单号，`query` 拉取标准轨迹事件。

- Mock：运单号 `MOCK...`，默认只返回“已揽收”；设置 `MOCK_LOGISTICS_ADVANCE_MINUTES=1` 可在 1/2 分钟后看到
  “运输中”“已签收”两条轨迹，便于演示。
- 真实（快递100）：`LOGISTICS_PROVIDER=kuaidi100`，配置 `KUAIDI100_CUSTOMER`、`KUAIDI100_KEY`，
  调用实时查询 API，把 `data[]` 映射为 `TrackingEvent(status, description, location, occurredAt)`；
  轨迹写入 `shipment_track`，`UNIQUE(shipment_id,status,occurred_at)` 保证重复拉取幂等。
- 生产缺失 `LOGISTICS_PROVIDER` / 快递100 账号 → 启动失败并列出缺失项。
- 若使用顺丰/京东主动推送，新增 `POST /api/logistics/callback/{carrier}`，按签名校验后复用
  `ShipmentService.sync` 的落库逻辑。

## 4. 短信

接口：`SmsGateway.send(SmsMessage{phone, scene, code, templateId})`。

- Mock 仅 `demo`/`test` 生效：不再把验证码写入日志，只记录脱敏手机号与场景；
  `MOCK_SMS_CODE=123456` 时使用固定验证码，方便自动化测试。
- 频控：同手机号同场景 60 秒一次（`SMS_INTERVAL_SECONDS`），每日 10 条（`SMS_DAILY_LIMIT`），
  同 IP 每小时 30 条（`SMS_IP_HOURLY_LIMIT`）；验证码 5 分钟有效（`SMS_TTL_SECONDS`），最多尝试 5 次（`SMS_MAX_ATTEMPTS`）。
- 验证码只存 SHA-256，不落明文；消费使用**条件更新**（`used=0 → 1`），并发下只有一次成功；
  失败尝试次数原子递增。
- 注册、换绑手机号强制校验验证码；短信场景仅允许 `register/login/realname/change_phone/reset`。
- 接阿里云短信：实现 `SmsGateway`，读取 `SMS_PROVIDER`、`SMS_ACCESS_KEY_ID`、`SMS_ACCESS_KEY_SECRET`、
  `SMS_SIGN_NAME`、`SMS_TEMPLATE_CODE`；模板变量传 `code`；失败返回 `success=false`，
  业务层提示“短信发送失败”，不写成功记录。
- **production 下 Mock 固定验证码不加载**；缺少真实短信参数会 fail-fast。

## 5. 实名认证

接口：`IdentityGateway.verify(VerifyCommand{userId, realName, idNo})`。

- Mock 仅 `demo`/`test` 生效：姓名含“拒绝”或证件号以 `0000` 结尾返回不通过；
  配置 `MOCK_REALNAME_ACCEPT_PREFIX`（默认 `测试`）时，姓名以该前缀开头直接通过，便于演示。
- 真实：对接公安三要素/运营商二要素，返回布尔结果 + 渠道流水号；
  读取 `REALNAME_PROVIDER`、`REALNAME_ACCESS_KEY_ID`、`REALNAME_ACCESS_KEY_SECRET`。
- 数据保护：`real_name_verification` 只保存**脱敏证件号**（前 6 + 后 4）与证件号
  **HMAC-SHA256(salt=ID_HMAC_SECRET)**，不保存明文证件号，也不再使用无盐 SHA-256；
  用户表只保存姓名与认证状态。日志不记录身份证号，姓名脱敏。
- 同一证件 HMAC 已绑定其他已认证账号时拒绝，数据库 `uk_id_no_hmac` 唯一索引兜底并发。
- 升级前历史数据只有无盐 SHA-256、没有 HMAC 的记录无法反推明文：V11 会把这些账号
  标记为 `unverified`（记录状态 `reverify_required`），用户必须重新实名后才能继续使用。
- 换绑/解绑需走人工审核，当前版本未开放。

## 6. 对象存储与上传

接口：`ObjectStorage.put(key, stream, size, contentType)`、`open(key)`、`publicUrl(key)`、`delete(key)`。

- Mock（`LocalObjectStorage`）：写入 `UPLOAD_DIR`，书籍/头像/内置封面通过 `/uploads/book/**`、
  `/uploads/avatar/**`、`/uploads/covers/**` 静态映射访问。
- 目录按用途分离：`UPLOAD_BOOK_DIR=book`、`UPLOAD_AVATAR_DIR=avatar`、`UPLOAD_EVIDENCE_DIR=evidence`、
  `UPLOAD_PRIVATE_DIR=private`（未过审临时区，不在静态映射内）、`UPLOAD_COVER_DIR=covers`。
- **未过审图片（pending/rejected）写入 `private/`**：公开 URL 在批准前不存在，直接访问返回 404；
  管理员批准时才转存到 `book/`、`avatar/` 公开 key，拒绝则删除物理文件。
  管理员队列缩略图通过 `GET /api/admin/moderation/assets/{id}/file`（需管理员令牌）读取私有文件。
- Nginx 用 `location ^~ /uploads/` 把上述路径反代到后端（`^~` 防止被静态资源正则 location 抢占），
  不存在的文件返回 404，不会落到 SPA 的 index.html。
- **售后/举报凭证**写入 `evidence/`，不通过 `/uploads/**` 公开；只能经
  `GET /uploads/evidence/**`（`SecureFileController`）访问，要求登录且为上传者本人或管理员。
- 配额：单文件 `UPLOAD_EVIDENCE_MAX_BYTES`（默认 5MB），每人每日 `UPLOAD_EVIDENCE_DAILY_LIMIT`（默认 20）。
- 上传入口做扩展名、Content-Type、文件魔数三重校验；文件名命中敏感词直接拦截；
  审核结果写入 `moderation_asset`（scene/sha256/status）。
- 图片审核走 `ImageModerationGateway`：Mock 基于本地敏感词库；命中中危词进入 `pending`，
  管理员通过 `GET /api/admin/moderation/assets?status=pending` 查看队列，
  `POST /api/admin/moderation/assets/{id}/review`（`approve`/`reject`）放行或拒绝，同一资产只能处理一次。
  `IMAGE_MODERATION_MODE=manual` 时正常图片也进入 `pending`（demo 默认），便于演示完整人工放行流程；
  `keyword` 只拦截词库命中。
  **真实渠道接入点**：仓库内置通用 `HttpImageModerationGateway`（`IMAGE_MODERATION_PROVIDER=http`）：
  POST `IMAGE_MODERATION_ENDPOINT`，`Authorization: Bearer <IMAGE_MODERATION_API_KEY>`，JSON
  `{"userId","filename","contentType","size","contentBase64"}`；响应
  `{"action":"APPROVE|MANUAL_REVIEW|REJECT","labels":["..."],"reason":"..."}`。
  网络异常/超时（`IMAGE_MODERATION_TIMEOUT_MS`，默认 3000）按人工审核处理，不自动放行。
  endpoint/api-key 缺失时启动即失败；也可自行实现 `ImageModerationGateway` 并注册 Bean，
  使 `IMAGE_MODERATION_PROVIDER` 与 `provider()` 一致。production 未注册实现时启动失败。
- 注销账号会删除该用户全部 `moderation_asset` 记录及对象存储文件，并清理书籍图片与描述；
  别人举报该用户/其书籍的举报记录会匿名化描述与凭证引用。
- 阿里云 OSS：实现 `put` 调用 `PutObject`，`publicUrl` 返回 CDN/自定义域名；配置
  `STORAGE_PROVIDER=oss`、`ALIYUN_OSS_ENDPOINT`、`ALIYUN_OSS_BUCKET`、`ALIYUN_OSS_ACCESS_KEY_ID`、
  `ALIYUN_OSS_ACCESS_KEY_SECRET`、`STORAGE_PUBLIC_BASE_URL`。production 不允许 `local`。

## 7. 本地验证示例

手动启动（后端 8080，前端 5173）：

```bash
# 1. 登录拿 token
TOKEN=$(curl -s -X POST localhost:8080/api/user/login \
  -H 'Content-Type: application/json' \
  -d '{"username":"xiaoming","password":"Student@123"}' | jq -r .data.token)

# 2. 建支付单
PAY=$(curl -s -X POST localhost:8080/api/payments -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' -d '{"orderId":1,"channel":"mock"}' | jq -r .data.paymentNo)

# 3. 模拟收银台成功（仅 demo/test 且 MOCK_ENDPOINTS_ENABLED=true）
curl -s -X POST localhost:8080/api/payments/mock/pay -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' -d "{\"paymentNo\":\"$PAY\"}"

# 4. 发送注册验证码（Mock 固定 123456）
curl -s -X POST localhost:8080/api/verification/sms \
  -H 'Content-Type: application/json' -d '{"phone":"13812340001","scene":"register"}'
```

> Docker Compose 只暴露前端 Nginx（默认 `http://localhost:8081`）；MySQL 与后端只在
> compose 内网，需本地调试时用 `docker compose exec` 或在 `docker-compose.override.yml`
> 临时映射端口。详见 README「Quick start」。

## 8. 配置项交叉核对表

`application.yml` 使用 `${ENV_VAR:default}` 形式引用环境变量，因此**环境变量名 = 变量名**，
与 `.env.example`、`docker-compose.yml` 同名同义。默认值一列写 `demo/test` 下的实际生效值；
「生产必填」为 `prod`/`production` 启动校验要求。

### 8.1 运行与数据库

| 配置项 | application.yml 键 | 默认值 | 生产必填 | 说明 |
| --- | --- | --- | --- | --- |
| `SERVER_PORT` | `server.port` | `8080` | 否 | 后端监听端口 |
| `SPRING_PROFILES_ACTIVE` | Spring 内置 | `demo`（compose/示例） | 是（须为 `prod`） | 生产必须用 `prod`，demo 才加载种子 |
| `LOG_DIR` | `LOG_DIR`/logback | `./logs` | 否 | 日志目录 |
| `LOG_LEVEL` | `logging.level.root` | `INFO` | 否 | 生产建议 `INFO` |
| `TOMCAT_MAX_THREADS` | `server.tomcat.threads.max` | `200` | 否 | 最大工作线程 |
| `ACTUATOR_HEALTH_DETAILS` | `management.endpoint.health.show-details` | `never` | 否 | 生产保持 `never` |
| `DB_HOST` | datasource url | `127.0.0.1` | 是 | 数据库地址 |
| `DB_PORT` | datasource url | `3306` | 是 | 数据库端口 |
| `DB_NAME` | datasource url | `bookmarket` | 是 | 库名 |
| `DB_USER` | `spring.datasource.username` | `bookmarket_app` | 是 | 仅 DML 运行账号 |
| `APP_DB_PASSWORD` | `spring.datasource.password` | 空 | 是 | 为空或默认值直接失败 |
| `DB_POOL_SIZE` | `spring.datasource.hikari.maximum-pool-size` | `30` | 否 | 连接池上限 |
| `FLYWAY_ENABLED` | `spring.flyway.enabled` | `true` | 否 | 生产可保留启动迁移 |
| `FLYWAY_USER` | `spring.flyway.user` | `bookmarket_migrator` | 是 | DDL 迁移账号 |
| `MIGRATOR_DB_PASSWORD` | `spring.flyway.password` | 空 | 是 | 迁移账号密码 |
| `FLYWAY_LOCATIONS` | `spring.flyway.locations` | `classpath:db/migration` | 是 | 生产不得含 `db/seed` |

### 8.2 JWT、安全与 CORS

| 配置项 | application.yml 键 | 默认值 | 生产必填 | 说明 |
| --- | --- | --- | --- | --- |
| `JWT_SECRET` | `app.jwt.secret` | 空（demo 有专用值） | 是 | 32+ 随机字符，禁止示例值 |
| `JWT_EXPIRE_HOURS` | `app.jwt.expire-hours` | `12` | 否 | 注销/改密递增 tokenVersion 立即失效 |
| `LOGIN_MAX_FAIL` | `app.security.login-max-fail` | `5` | 否 | 登录失败锁定阈值 |
| `LOGIN_LOCK_SECONDS` | `app.security.login-lock-seconds` | `300` | 否 | 锁定时长 |
| `CHAT_RATE_PER_MINUTE` | `app.security.chat-rate-per-minute` | `30` | 否 | 聊天限流 |
| `CHAT_MAX_CONNECTIONS_PER_IP` | `app.security.chat-max-connections-per-ip` | `5` | 否 | 单 IP 连接上限 |
| `WS_REVALIDATE_SECONDS` | `app.security.ws-revalidate-seconds` | `60` | 否 | 已认证 WebSocket 身份复检间隔；改密/注销/封禁最迟此时限断开 |
| `WS_SWEEP_SECONDS` | `app.security.ws-sweep-seconds` | `30` | 否 | 过期会话主动扫描间隔，不等客户端发消息 |
| `WS_IDLE_TIMEOUT_SECONDS` | `app.security.ws-idle-timeout-seconds` | `1800` | 否 | 空闲超时（含 ping），0 关闭 |
| `WS_USER_CACHE_SECONDS` | `app.security.ws-user-cache-seconds` | `5` | 否 | 跨实例身份快照短 TTL 缓存；其他实例改密最迟 TTL 后感知 |
| `TRUSTED_PROXIES` | `app.security.trusted-proxies` | `127.0.0.1/32,::1/128` | 否（建议按实际代理配置） | 仅信任这些代理的 XFF；默认回环是安全值 |
| `STRICT_CONFIG` | `app.security.strict-config` | `false` | 否 | true 时非 prod 也严格校验 |
| `CORS_ALLOWED_ORIGINS` | `app.cors.allowed-origins` | `http://localhost:5173,http://127.0.0.1:5173,http://localhost:8081,http://127.0.0.1:8081` | 是 | 明确来源列表；CORS 与 WebSocket 握手共用，禁止 `*` |

### 8.3 业务规则

| 配置项 | application.yml 键 | 默认值 | 生产必填 | 说明 |
| --- | --- | --- | --- | --- |
| `ORDER_TIMEOUT_MINUTES` | `app.order.timeout-minutes` | `30` | 否 | 未支付关单分钟 |
| `ORDER_AUTO_COMPLETE_DAYS` | `app.order.auto-complete-days` | `7` | 否 | 自动确认收货天数 |
| `ORDER_AUTO_COMPLETE_ENABLED` | `app.order.auto-complete-enabled` | `true` | 否 | 是否启用自动完成 |
| `PAYMENT_CHANNEL` | `app.payment.default-channel` | 空（demo `mock`） | 是 | 默认支付渠道，不能用 mock |
| `PAYMENT_EXPIRE_MINUTES` | `app.payment.expire-minutes` | `15` | 否 | 支付单有效期 |
| `PAYMENT_CALLBACK_WINDOW_SECONDS` | `app.payment.callback-window-seconds` | `300` | 否 | 回调时间窗 |
| `AFTER_SALE_AUTO_CLOSE_DAYS` | `app.after-sale.auto-close-days` | `7` | 否 | 售后自动关闭 |
| `MODERATION_REVIEW_MANUAL_THRESHOLD` | `app.moderation.review-manual-threshold` | `2` | 否 | 转人工审核等级 |
| `MODERATION_REVIEW_REJECT_THRESHOLD` | `app.moderation.review-reject-threshold` | `3` | 否 | 直接拒绝等级 |
| `MODERATION_CHAT_BLOCK_THRESHOLD` | `app.moderation.chat-block-threshold` | `2` | 否 | 聊天拦截等级 |
| `SMS_INTERVAL_SECONDS` | `app.verification.sms-interval-seconds` | `60` | 否 | 同号同场景间隔 |
| `SMS_DAILY_LIMIT` | `app.verification.sms-daily-limit` | `10` | 否 | 单号每日上限 |
| `SMS_TTL_SECONDS` | `app.verification.sms-ttl-seconds` | `300` | 否 | 验证码有效期 |
| `SMS_MAX_ATTEMPTS` | `app.verification.sms-max-attempts` | `5` | 否 | 最大尝试次数 |
| `SMS_IP_HOURLY_LIMIT` | `app.verification.sms-ip-hourly-limit` | `30` | 否 | 单 IP 每小时上限 |

### 8.4 隐私与上传

| 配置项 | application.yml 键 | 默认值 | 生产必填 | 说明 |
| --- | --- | --- | --- | --- |
| `PRIVACY_POLICY_VERSION` | `app.privacy.policy-version` | `2026-01` | 否 | 升级后需重新同意 |
| `PRIVACY_EXPORT_RETENTION_DAYS` | `app.privacy.export-retention-days` | `7` | 否 | 导出文件有效期 |
| `PRIVACY_EXPORT_DAILY_LIMIT` | `app.privacy.export-daily-limit` | `3` | 否 | 每日导出次数 |
| `PRIVACY_EXPORT_MAX_CONCURRENT` | `app.privacy.export-max-concurrent` | `1` | 否 | 单用户并发导出 |
| `ID_HMAC_SECRET` | `app.privacy.id-hmac-secret` | 空 | 是 | 身份证 HMAC salt |
| `UPLOAD_DIR` | `app.upload.dir` | `./uploads` | 否 | 上传根目录 |
| `UPLOAD_MAX_SIZE` | `spring.servlet.multipart.max-file-size` | `10MB` | 否 | multipart 单文件上限 |
| `UPLOAD_MAX_BYTES` | `app.upload.max-size` | `10485760` | 否 | 业务层字节上限 |
| `UPLOAD_BOOK_DIR` | `app.upload.book-dir` | `book` | 否 | 书籍图片子目录 |
| `UPLOAD_AVATAR_DIR` | `app.upload.avatar-dir` | `avatar` | 否 | 头像子目录 |
| `UPLOAD_EVIDENCE_DIR` | `app.upload.evidence-dir` | `evidence` | 否 | 凭证子目录（鉴权访问） |
| `UPLOAD_PRIVATE_DIR` | `app.upload.private-dir` | `private` | 否 | 未过审图片私有目录（不静态暴露） |
| `UPLOAD_COVER_DIR` | `app.upload.cover-dir` | `covers` | 否 | demo 内置封面子目录（公开静态访问） |
| `UPLOAD_EVIDENCE_MAX_BYTES` | `app.upload.evidence-max-size` | `5242880` | 否 | 凭证单文件上限 |
| `UPLOAD_EVIDENCE_DAILY_LIMIT` | `app.upload.evidence-daily-limit` | `20` | 否 | 凭证每日配额 |
| `STORAGE_PUBLIC_BASE_URL` | `app.channel.storage.local.public-base-url` | `/uploads` | 否 | 本地存储访问前缀 |

> 个人数据导出为异步任务，包含账号、地址、订单/物流、售后与流转事件、支付/退款、消息、评价、
> 书籍与书籍图片、购物车、收藏、通知、登录/浏览日志、同意记录、举报/申诉、**别人举报该用户本人
> 或其书籍的记录（reportsAgainstMe）**、反馈、审核资产、隐私请求与用户审计日志；不再设置固定
> 条数上限，按用户实际数据完整导出。
>
> 注销账号时，别人举报该用户/其书籍的 `content_report` 保留审计行，但描述与凭证引用会被匿名化；
> 用户作为举报人提交的记录随账号删除。V12 迁移会清空历史 `real_name_verification.id_no_hash`
> （无盐 SHA-256），身份证号只保留 HMAC。

### 8.5 渠道与管理员

| 配置项 | application.yml 键 | 默认值 | 生产必填 | 说明 |
| --- | --- | --- | --- | --- |
| `CHANNEL_MODE` | `app.channel.mode` | 空（demo `mock`） | 是 | production 禁止 mock |
| `MOCK_ENDPOINTS_ENABLED` | `app.channel.mock.endpoints-enabled` | `false`（demo `true`） | 否 | production 必须 false |
| `PAYMENT_PROVIDER` | `app.channel.payment.provider` | 空 | 是 | `wechat` / `alipay` |
| `MOCK_PAY_NOTIFY_BASE_URL` | `app.channel.payment.mock.notify-base-url` | `http://localhost:8080/api/payments/callback/mock` | 否 | 仅 mock |
| `MOCK_PAY_SECRET` | `app.channel.payment.mock.secret` | 空（demo 有值） | 否 | 仅 mock |
| `LOGISTICS_PROVIDER` | `app.channel.logistics.provider` | 空 | 是 | 如 `kuaidi100` |
| `MOCK_LOGISTICS_SECRET` | `app.channel.logistics.mock.secret` | 空（demo 有值） | 否 | 仅 mock |
| `MOCK_LOGISTICS_ADVANCE_MINUTES` | `app.channel.logistics.mock.auto-advance-minutes` | `0` | 否 | 仅 mock |
| `SMS_PROVIDER` | `app.channel.sms.provider` | 空 | 是 | 如 `aliyun` |
| `SMS_ACCESS_KEY_ID` | `app.channel.sms.access-key-id` | 空 | 是 | 短信 AK |
| `SMS_ACCESS_KEY_SECRET` | `app.channel.sms.access-key-secret` | 空 | 是 | 短信 SK |
| `SMS_SIGN_NAME` | `app.channel.sms.sign-name` | 空 | 是 | 短信签名 |
| `SMS_TEMPLATE_CODE` | `app.channel.sms.template-code` | 空 | 是 | 短信模板 |
| `MOCK_SMS_CODE` | `app.channel.sms.mock.fixed-code` | 空（demo `123456`） | 否 | 仅 demo/test |
| `REALNAME_PROVIDER` | `app.channel.realname.provider` | 空 | 是 | 实名渠道 |
| `REALNAME_ACCESS_KEY_ID` | `app.channel.realname.access-key-id` | 空 | 是 | 实名 AK |
| `REALNAME_ACCESS_KEY_SECRET` | `app.channel.realname.access-key-secret` | 空 | 是 | 实名 SK |
| `MOCK_REALNAME_ACCEPT_PREFIX` | `app.channel.realname.mock.accept-prefix` | 空（demo `测试`） | 否 | 仅 mock |
| `STORAGE_PROVIDER` | `app.channel.storage.provider` | `local` | 是 | production 不允许 local |
| `IMAGE_MODERATION_PROVIDER` | `app.channel.moderation.provider` | 空 | 是 | `http` 使用内置通用网关；缺失时启动失败 |
| `IMAGE_MODERATION_ENDPOINT` | `app.channel.moderation.http.endpoint` | 空 | 条件必填 | `IMAGE_MODERATION_PROVIDER=http` |
| `IMAGE_MODERATION_API_KEY` | `app.channel.moderation.http.api-key` | 空 | 条件必填 | Bearer 令牌 |
| `IMAGE_MODERATION_TIMEOUT_MS` | `app.channel.moderation.http.timeout-ms` | `3000` | 否 | 超时按人工审核处理 |
| `IMAGE_MODERATION_MAX_RESPONSE_BYTES` | `app.channel.moderation.http.max-response-bytes` | `65536` | 否 | 响应体上限，超限转人工 |
| `REFUND_PROCESSING_TIMEOUT_MINUTES` | `app.payment.refund-processing-timeout-minutes` | `15` | 否 | processing 超时转 needs_reconcile 人工对账，不自动重调渠道 |
| `IMAGE_MODERATION_MODE` | `app.channel.moderation.mock.mode` | `keyword`（demo `manual`） | 否 | Mock 行为：`keyword` 只拦敏感词，`manual` 正常图片也进 pending 管理员队列 |
| `WECHAT_PAY_APP_ID` | `app.channel.wechat.pay.app-id` | 空 | 条件必填 | `PAYMENT_PROVIDER=wechat` |
| `WECHAT_PAY_MCH_ID` | `app.channel.wechat.pay.mch-id` | 空 | 条件必填 | 同上 |
| `WECHAT_PAY_API_V3_KEY` | `app.channel.wechat.pay.api-v3-key` | 空 | 条件必填 | 同上 |
| `WECHAT_PAY_MERCHANT_SERIAL_NO` | `app.channel.wechat.pay.merchant-serial-no` | 空 | 条件必填 | 同上 |
| `WECHAT_PAY_PRIVATE_KEY_PATH` | `app.channel.wechat.pay.private-key-path` | 空 | 条件必填 | 同上 |
| `ALIPAY_APP_ID` | `app.channel.alipay.app-id` | 空 | 条件必填 | `PAYMENT_PROVIDER=alipay` |
| `ALIPAY_PRIVATE_KEY` | `app.channel.alipay.private-key` | 空 | 条件必填 | 同上 |
| `ALIPAY_PUBLIC_KEY` | `app.channel.alipay.public-key` | 空 | 条件必填 | 同上 |
| `KUAIDI100_CUSTOMER` | `app.channel.kuaidi100.customer` | 空 | 条件必填 | `LOGISTICS_PROVIDER=kuaidi100` |
| `KUAIDI100_KEY` | `app.channel.kuaidi100.key` | 空 | 条件必填 | 同上 |
| `ALIYUN_OSS_ENDPOINT` | `app.channel.aliyun.oss.endpoint` | 空 | 条件必填 | `STORAGE_PROVIDER=oss` |
| `ALIYUN_OSS_BUCKET` | `app.channel.aliyun.oss.bucket` | 空 | 条件必填 | 同上 |
| `ALIYUN_OSS_ACCESS_KEY_ID` | `app.channel.aliyun.oss.access-key-id` | 空 | 条件必填 | 同上 |
| `ALIYUN_OSS_ACCESS_KEY_SECRET` | `app.channel.aliyun.oss.access-key-secret` | 空 | 条件必填 | 同上 |
| `BOOTSTRAP_ADMIN_ENABLED` | `app.bootstrap-admin.enabled` | `false` | 是（须 true） | 首次启动创建管理员 |
| `BOOTSTRAP_ADMIN_USERNAME` | `app.bootstrap-admin.username` | 空 | 是 | 初始管理员账号 |
| `BOOTSTRAP_ADMIN_PASSWORD` | `app.bootstrap-admin.password` | 空 | 是 | ≥12 位且非示例值 |
| `BOOTSTRAP_ADMIN_PHONE` | `app.bootstrap-admin.phone` | 空 | 否 | 若填须为合法手机号 |
| `DEMO_ENABLED` | `app.demo.enabled` | `false`（demo `true`） | 否 | production 必须 false |

### 8.6 docker compose 专用

| 配置项 | 用途 | 默认值 | 生产必填 |
| --- | --- | --- | --- |
| `FRONTEND_PORT` | 宿主机映射到 Nginx 80 | `8081` | 否 |
| `MYSQL_ROOT_PASSWORD` | MySQL root 密码 | 空（compose `:?` 必填，无占位回退） | 是 |
| `APP_DB_PASSWORD` | 应用账号密码（直接作为 `APP_DB_PASSWORD` 注入） | 空（compose `:?` 必填） | 是 |
| `MIGRATOR_DB_PASSWORD` | 迁移账号密码（直接作为 `MIGRATOR_DB_PASSWORD` 注入） | 空（compose `:?` 必填） | 是 |

> 以上所有项在 `application.yml` 中都有 `${...}` 占位符；`docker-compose.yml` 只透传
> 与默认值不同的项，键名保持一致。

## 9. 上线检查清单

- [ ] 生产使用**干净数据库**：不要把已执行 `R__demo_seed.sql` 的 demo 库切到 `prod`
      （Flyway 会报 `applied migration not resolved locally: demo seed`），应新建库重新迁移
- [ ] `SPRING_PROFILES_ACTIVE=prod`，`DEMO_ENABLED=false`，`MOCK_ENDPOINTS_ENABLED=false`
- [ ] `JWT_SECRET` 使用 32+ 字节随机值，且不进代码库
- [ ] `APP_DB_PASSWORD` / `MIGRATOR_DB_PASSWORD` / `ID_HMAC_SECRET` 为独立强随机值
      （HMAC 至少 32 字符且字符分布足够随机，否则启动校验失败）
- [ ] 跑过 demo 的旧数据卷已清理 demo 管理员（`DELETE FROM user WHERE role='ADMIN' AND username='admin'`）
      或改用全新库，避免生产沿用 demo 账号
- [ ] `CHANNEL_MODE=production`，支付/短信/实名/物流/存储真实参数齐全（否则启动会报缺失清单）
- [ ] 图片审核已实现 `ImageModerationGateway`（否则 production 启动失败）
- [ ] 升级前已确认无重复手机号/渠道交易号/退款记录；启动时 Flyway 回调
      `db/migration/beforeMigrate.sql` 会自动清理，仍有重复时由 V8 唯一索引报错、迁移失败
      （排查脚本 `scripts/preflight_v8_v9.sql`）
- [ ] 历史实名记录已按 V11 标记 `reverify_required`，V12 已清空旧 `id_no_hash`，并通知用户重新认证
- [ ] Mock 固定验证码、`MOCK_*` 密钥未进入生产环境
- [ ] `BOOTSTRAP_ADMIN_*` 使用一次性强密码，创建后按需改密或停用
- [ ] 支付/物流/短信回调域名使用 HTTPS，并在渠道后台配置
- [ ] 运行账号仅有 DML 权限，迁移账号单独保管
- [ ] `CORS_ALLOWED_ORIGINS` 收紧到真实域名
- [ ] Actuator 的 `metrics`/`prometheus` 仅内网可访问
- [ ] 备份脚本已加入 cron，并定期做恢复演练
- [ ] 日志接入 ELK/Loki（`SPRING_PROFILES_ACTIVE=prod,json`），确认不含密码/验证码/身份证
