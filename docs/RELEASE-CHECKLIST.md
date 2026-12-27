# 发布前检查清单（Release Checklist）

> 适用范围：把当前生产化版本从 demo 环境切换到正式环境前的逐项确认。
> 关联文档：[INTEGRATION.md](INTEGRATION.md)、[TEST-REPORT.md](TEST-REPORT.md)、
> 根目录 `.env.example`、`docker-compose.yml`、`docs/screenshots/`。
> 每项确认后在发布记录中打勾并注明负责人。

## 1. 分支与交付版本

- [ ] `v1-thesis`：保留论文/答辩版本（早期 mock 全链路实现），**冻结**，不再合入生产化改造；
      如需修复只做论文相关问题，并以 `thesis-v1` 之类的 tag 归档。
- [ ] `main`：生产化版本唯一发布分支；发布只从 `main` 的 tag（如 `prod-v1.0.0`）构建，
      不得从开发分支、demo 数据卷或本地工作区直接发布。
- [ ] 确认两个分支的 README/迁移脚本差异已被理解：`v1-thesis` 不含 V8–V12、渠道 fail-fast、
      隐私导出/注销清理、图片私有目录等生产化内容。
- [ ] 注：本次收尾改动尚未提交/推送 GitHub；由仓库管理员按团队流程在 `main` 上提交并建 tag。

## 2. 配置与安全（缺一不可）

| 检查项 | 要求 | 失败表现 |
| --- | --- | --- |
| `SPRING_PROFILES_ACTIVE` | `prod` | 空 profile 按严格标准校验 |
| `DEMO_ENABLED` | `false` | production 直接拒绝 |
| `MOCK_ENDPOINTS_ENABLED` | `false`，`MOCK_SMS_CODE` 为空 | production 拒绝 mock 端点/固定验证码 |
| `CHANNEL_MODE` | `production` | 为空或 `mock` 启动失败 |
| `JWT_SECRET` | ≥32 字符随机串，非示例值 | 启动失败 |
| `ID_HMAC_SECRET` | ≥32 字符且字符分布足够随机（去重字符 ≥12） | 启动失败 |
| `APP_DB_PASSWORD` / `MIGRATOR_DB_PASSWORD` | 必填、独立强随机；运行账号仅 DML，迁移账号 DDL | 为空或占位值启动失败 |
| `CORS_ALLOWED_ORIGINS` | 精确前端域名列表，禁止 `*` | 启动失败 |
| `TRUSTED_PROXIES` | 仅实际反向代理网段（XFF 只信任这些来源） | 伪造 XFF 风险 |
| `BOOTSTRAP_ADMIN_*` | 一次性强密码（≥12 位）、创建后立即改密或停用 | 启动校验拒绝弱口令 |
| `STORAGE_PROVIDER` | 真实对象存储（如 `oss`） | production 不允许 `local` |
| `IMAGE_MODERATION_PROVIDER` | `http`（内置通用网关）或自实现 provider 名 | 缺失/不匹配启动失败 |
| `IMAGE_MODERATION_ENDPOINT` / `API_KEY` | provider=http 时必填 | 启动失败 |
| `PAYMENT_CHANNEL` / `PAYMENT_PROVIDER` | 真实渠道，不能为空或 `mock` | 启动失败 |
| 上传卷权限 | `book/`、`avatar/`、`covers/` 可公开；`private/`、`evidence/` 不静态暴露 | 未过审凭证泄露 |

参考实现：`ProductionConfigGuard`（配置项）与 `ProductionBeanGuard`（真实 Bean）会在启动早期
汇总缺失项并一次性 fail-fast。

## 3. 数据与迁移

- [ ] 生产使用**全新空库**；禁止把跑过 demo seed 的库或数据卷直接切换到 prod
      （Flyway 会报 `applied migration not resolved locally: R__demo_seed.sql`）。
- [ ] `spring.flyway.locations` 仅 `classpath:db/migration`，不含 `db/seed`。
- [ ] 升级前备份：`MIGRATOR_DB_PASSWORD=... bash scripts/backup.sh /backup/...`，并演练恢复。
- [ ] 确认 V10/V11/V12/V13 行为：`uk_active_order` 唯一活跃支付单、`pay_payment_no` 回填、
      旧实名 `id_no_hash` 清空 + `reverify_required`、重复 HMAC 去重、
      同一订单历史重复 `success` 只保留最早一条、其余转 `needs_reconcile`。
- [ ] 对账与补偿口径（不伪造退款）：
  - `payment_order.status='needs_reconcile'` 且 `fail_reason='duplicate_success_needs_reconcile'`：
    上线后逐单人工核对渠道流水，确认多余入账后走线下/渠道退款，再手工更新状态。
  - `refund_order.status='needs_reconcile'` 且 `fail_reason='processing_timeout_needs_reconcile'`：
    `processing` 超过 `REFUND_PROCESSING_TIMEOUT_MINUTES`（默认 15）仍未回写，结果未知；
    定时扫描只做标记，**不会自动重复调用渠道**，需按支付单号到渠道后台核对后再处理。
  - 冻结规则：同一 `payment_id` 存在 `needs_reconcile` 时，该金额计入 `sumOccupied`，
    新退款、重复支付自动退款、售后失败重试全部拒绝（自动退款仅告警 + 指标，不改订单/支付状态），
    必须对账完成并人工处理后才能继续退款。
  - 指标：`bookmarket.refund.processing_timeout`、`bookmarket.refund.channel_call`、
    `bookmarket.payment.auto_refund_blocked`。
- [ ] 迁移后核对：`flyway_schema_history` 最新版本、`payment_order.uk_active_order`、
      `real_name_verification.uk_id_no_hmac`、`orders.pay_payment_no`。
- [ ] 历史实名用户需要重新认证的通知/客服话术已准备。
- [ ] 迁移脚本不可自动回滚：回滚以“镜像回退 + 数据库备份恢复”为准。

## 4. 真实渠道 adapter 接入点

| 能力 | 接口 / 位置 | 启用配置 | 缺失时行为 | 接入要点 |
| --- | --- | --- | --- | --- |
| 支付 | `channel/payment/PaymentGateway` | `PAYMENT_PROVIDER=wechat/alipay` + 对应密钥/证书 | 启动失败 | 回调验签、金额校验、幂等；第二笔成功支付自动退款 |
| 短信 | `channel/sms/SmsGateway` | `SMS_PROVIDER` + AK/SK/签名/模板 | 启动失败 | 生产禁止固定验证码；限频/日限额已在服务层 |
| 实名 | `channel/identity/IdentityGateway` | `REALNAME_PROVIDER` + AK/SK | 启动失败 | 身份证号仅存 HMAC + 掩码，`ID_HMAC_SECRET` 独立保管 |
| 物流 | `channel/logistics/LogisticsGateway` | `LOGISTICS_PROVIDER=kuaidi100` + customer/key | 启动失败 | 轨迹回调验签、运单号幂等 |
| 对象存储 | `channel/storage/ObjectStorage`（`put/open/publicUrl/delete`） | `STORAGE_PROVIDER=oss` + 桶/endpoint/AK/SK | 启动失败 | 桶私有读；`open` 供审核转存与管理员预览 |
| 图片审核 | `channel/moderation/ImageModerationGateway` | `IMAGE_MODERATION_PROVIDER=http` | 启动失败 | 内置 `HttpImageModerationGateway`：Bearer 鉴权、JSON 协议、超时转人工；也可自实现 Bean |

图片审核 HTTP 协议（见 INTEGRATION.md 第 6 节）：POST endpoint，body
`{"userId","filename","contentType","size","contentBase64"}`，响应
`{"action":"APPROVE|MANUAL_REVIEW|REJECT","labels":[],"reason":""}`。
未过审图片落在 `UPLOAD_PRIVATE_DIR=private`，批准后才转存公开目录；拒绝直接删除。

## 5. 自动化与验收证据

- [ ] 后端：`mvn -B verify`（当前：116 个测试方法 / 22 个测试类；最近一次运行记录见 [TEST-REPORT.md](TEST-REPORT.md)）
- [ ] 前端：`npm run build`
- [ ] 六语：`node scripts/check-i18n.mjs`（当前：6 语言 1046 keys，missing=0）
- [ ] 冒烟：`python3 scripts/smoke_test.py http://127.0.0.1:8080`（13 步；会写数据，需在可重置环境执行）
- [ ] 浏览器快检（本轮已做）：管理员图片审核
      `docs/screenshots/21-admin-image-queue.png`、`22-admin-image-approved.png`
- [ ] 发布前在目标环境重跑以上命令，并把结果补进 [TEST-REPORT.md](TEST-REPORT.md)。

## 6. 待验证项（当前沙箱无法完成）

- [ ] **SCA**：Trivy / Grype / OWASP Dependency-Check 尚未实际执行（无镜像仓库/网络），
      CI 中需作为阻断项；重点关注 Jackson 2.x/3.x 双版本与 Spring Boot 依赖。
- [ ] **Docker / Nginx**：`docker compose config`、`build`、`up`、`/uploads` 路由、证书与
      静态缓存未在沙箱内实机验证；发布前在预发环境走一遍。
- [ ] **多实例**：WS 身份短 TTL 缓存 + 定时扫描、退款重试独占、`uk_active_order` 仅为逻辑/单库验证，
      需真实双实例联调（改密踢线、并发回调、重试退款）。
- [ ] **真实渠道**：支付/短信/实名/物流/OSS/图片审核均未接真实服务，只验证了协议与失败分支；
      需渠道沙箱账号、回调域名、证书与对账用例。
- [ ] **全量浏览器回归**：本轮只做图片审核快检，其余 30+ 页面回归以既有截图与自动化测试为准。

## 7. demo 账号与数据

- demo 种子账号（仅 `SPRING_PROFILES_ACTIVE=demo` 生效）：
  - 管理员 `admin / Admin@123456`
  - 学生 `xiaoming`、`xiaohong`、`zhangwei`、`liuyang`、`chenjing`、`zhaolei` / `Student@123`
- 生产禁止：`DEMO_ENABLED=true`、加载 `db/seed`、保留 demo 管理员。
- 跑过 demo 的旧数据卷在切换 prod 前必须清理或重建：
  ```sql
  DELETE FROM `user` WHERE role='ADMIN' AND username='admin';
  -- 或直接新建库并重新迁移，避免任何 demo 业务数据进入生产
  ```
- 本次交付状态：demo 库已重置为干净种子（用户 1–7、书籍 40、订单 8、审核资产 0、举报 0），
  上传目录仅保留种子封面 `covers/`；图片审核快检产生的 `private/`、`book/` 临时文件已随第二次重置删除。
- 发布前最后一步：在 prod 空库执行迁移，使用 `BOOTSTRAP_ADMIN_*` 创建一次性管理员，随后关闭
  demo profile 与 mock 端点。

## 8. 发布步骤（命令级）

1. `git checkout main && git pull`，确认 tag/提交与测试记录一致。
2. 准备 `.env`（第 2 节全部必填项），`docker compose config` 校验占位符。
3. `docker compose build`，随后 `docker compose up -d`。
4. 观察启动日志：Flyway 版本、`production_bean_validation_passed`、无 fail-fast 列表。
5. 健康检查：compose 未把 8080 发布到宿主机、Nginx 也没有 `/actuator` 路由，需进容器执行
   `docker compose exec backend curl -fsS localhost:8080/actuator/health` 确认为 UP；
   随后登录管理员完成一次只读巡检。
6. 备份首个生产快照；记录镜像 tag 与迁移版本。
7. 回滚：停止服务 → 回退镜像 tag → 用发布前备份恢复数据库（迁移不回滚）。
