# 校园二手书交易平台

**Campus Second-Hand Book Marketplace** · 面向校园的二手教材交易平台。

> 这个项目是 AI 辅助写出来的：代码、文档和测试都有 AI 参与，也保留了一些"先跑通再打磨"的取舍。它主要面向学习、交流和小范围折腾，不是为商业上线准备的产品；如果打算用于生产环境，请自行评估。除此之外，使用与分发遵循 MIT 协议。

[![CI](https://github.com/KitaBlan/campus-book-marketplace/actions/workflows/ci.yml/badge.svg)](https://github.com/KitaBlan/campus-book-marketplace/actions/workflows/ci.yml)

[English](README.md) · [渠道接入指南](docs/INTEGRATION.md) · [接口文档](docs/API.md) · [数据库设计](docs/DATABASE.md) · [测试记录](docs/TEST-REPORT.md)

一个面向校园的二手教材交易平台。除了常规的发布、购物车、下单流程，它把很多演示项目会跳过的部分也做了：
支付单与超时关单、退款与平台仲裁、发货与物流轨迹、短信与实名认证、敏感词审核与举报申诉、
隐私同意/数据导出/账号注销，以及六种语言的界面。

支付、物流、短信、实名、对象存储全部通过适配器接口调用，本地 Mock 实现可以离线跑通完整流程，
不需要任何商户资质。以后要接微信支付、支付宝、快递100、阿里云短信或 OSS，按
[docs/INTEGRATION.md](docs/INTEGRATION.md) 替换实现并改环境变量即可。

![首页](docs/screenshots/01-home.png)

## 目录

- [功能清单](#功能清单)
- [技术栈](#技术栈)
- [架构](#架构)
- [快速启动](#快速启动)
- [演示账号](#演示账号)
- [多语言](#多语言)
- [Mock 渠道与真实服务](#mock-渠道与真实服务)
- [目录结构](#目录结构)
- [测试](#测试)
- [路线图](#路线图)
- [贡献](#贡献)
- [License](#license)

## 功能清单

**账号与信任**

- JWT 认证、BCrypt(cost 12)、token version 失效机制、登录失败锁定
- 短信验证码（频控、只存哈希）与实名认证（适配器接入，证件号只存脱敏值 + 哈希）
- 依据评价与实名状态计算信用分

**书籍与交易**

- 两级分类，按书名/作者/ISBN/专业/课程检索，支持排序与筛选
- 发布 → 管理员审核 → 在售 → 已售/下架的状态机
- 购物车、收藏、批量下单，`UPDATE ... WHERE status='approved'` 原子抢占防超卖
- 收货地址管理与**订单地址快照**，改地址不影响历史订单

**资金**

- 支付单（15 分钟过期）、Mock 收银台、签名回调、幂等入账
- 未支付订单超时自动关闭并恢复书籍上架
- 全额/部分退款、支付单状态回滚；关单后收到支付成功回调会自动退款

**售后与纠纷**

- 仅退款 / 退货退款 / 纠纷仲裁三种类型
- 卖家同意或拒绝、买家寄回、申请平台介入
- 管理员仲裁（退款/部分退款/驳回），全流程事件时间线

**物流**

- 选择快递、生成运单、轨迹落库（唯一键去重）
- Mock 快递可配置时间推进，演示“运输中/已签收”

**内容安全**

- 评价与聊天敏感词审核（等级 1 提示 / 2 人工审核 / 3 拦截）
- 管理后台评价审核队列
- 书籍、评价、消息、账号举报；处罚申诉，通过后自动恢复内容

**隐私**

- 服务条款/隐私政策/营销同意的记录与撤回
- 一键导出个人数据（JSON）
- 密码二次确认后注销，账号匿名化并留审计记录

**工程化**

- Flyway 迁移、配置外置、`.env.example`
- Dockerfile + docker-compose、GitHub Actions CI
- Actuator 健康检查/指标/Prometheus、Micrometer 业务计数
- 每个响应与日志都带 `traceId`，支持 JSON 结构化日志
- 最小权限数据库账号（运行账号仅 DML，迁移账号负责 DDL）、备份脚本

**管理后台**

数据看板、用户管理、书籍审核、订单检索、分类/公告、反馈、审计日志、售后仲裁、评价审核、
举报申诉、敏感词维护。

## 技术栈

| 层 | 选型 |
| --- | --- |
| 后端 | Java 17、Spring Boot 3.5、Spring Security 6.5、MyBatis-Plus 3.5、Flyway、WebSocket、Actuator + Micrometer |
| 数据库 | MySQL 8.0（utf8mb4）、HikariCP、乐观锁 |
| 前端 | Vue 3.5、Vite 6、Element Plus、Pinia、Vue Router、ECharts、vue-i18n |
| 构建与部署 | Maven、npm、Docker 多阶段构建、Nginx、GitHub Actions |
| 可观测性 | Actuator、Prometheus、`logback-spring.xml`（文本 + JSON）、`X-Trace-Id` |

## 架构

```mermaid
flowchart LR
    U["浏览器<br/>Vue 3 + Element Plus + vue-i18n"] -->|"/api, /ws"| N["Nginx（Docker）<br/>或 Vite 代理"]
    N --> S["Spring Boot 3<br/>REST + WebSocket"]
    S --> DB[(MySQL 8)]
    S --> F["Flyway<br/>V1–V13"]
    S --> SEC["JWT + RBAC<br/>TraceId Filter"]
    S --> MOD["敏感词审核"]
    S --> AD["渠道适配器"]
    AD --> PAY["PaymentGateway<br/>mock / 微信 / 支付宝"]
    AD --> LOG["LogisticsGateway<br/>mock / 快递100"]
    AD --> SMS["SmsGateway<br/>mock / 阿里云"]
    AD --> ID["IdentityGateway<br/>mock / 服务商"]
    AD --> OSS["ObjectStorage<br/>本地 / OSS"]
    S --> ACT["Actuator / Prometheus"]
```

分层：`controller → service → mapper(MyBatis-Plus) → MySQL`，外部能力统一走 `channel` 适配器。
订单、支付、售后状态机见 [docs/DATABASE.md](docs/DATABASE.md)。

## 快速启动

### Docker Compose（推荐）

```bash
git clone https://github.com/KitaBlan/campus-book-marketplace.git
cd campus-book-marketplace

cp .env.example .env
# 修改 .env：JWT_SECRET、ID_HMAC_SECRET、APP_DB_PASSWORD、MIGRATOR_DB_PASSWORD、
#            MYSQL_ROOT_PASSWORD（以上密码为空时 compose 直接拒绝启动）
docker compose up --build
```

- 前端：http://localhost:8081
- 后端与 MySQL **默认不映射到宿主机**，只在 compose 内网；本地调试请用
  `docker-compose.override.yml` 临时映射 `8080`/`3306`，或
  `docker compose exec backend curl -s localhost:8080/actuator/health`。
- **安全默认**：`SPRING_PROFILES_ACTIVE` 留空时不会加载任何演示数据（无 demo seed、不创建管理员、
  不启用 mock 端点、不启用固定短信码），但也不会启动成功：空 profile 走与 production 相同的严格配置校验，
  `CHANNEL_MODE` 为空、默认/占位数据库口令、demo 默认 JWT_SECRET、`CHANNEL_MODE=mock`、
  `MOCK_ENDPOINTS_ENABLED=true` 或非空 `MOCK_SMS_CODE` 都会在 DataSource/Flyway 启动前 fail-fast。
  跑演示请用 `demo` profile；compose（以及 `source .env` 导出的变量）会传入
  `MOCK_ENDPOINTS_ENABLED=false` 与空的 `MOCK_SMS_CODE`，覆盖 demo profile 的内置默认值，所以要再显式给一次：
  `SPRING_PROFILES_ACTIVE=demo DEMO_ENABLED=true MOCK_ENDPOINTS_ENABLED=true MOCK_SMS_CODE=123456 docker compose up --build`。
  `.env.example` 故意将 `CHANNEL_MODE` 留空：demo 由 `demo` profile 内置 mock，生产必须显式设置
  `CHANNEL_MODE=production`。
- `CORS_ALLOWED_ORIGINS` 必须是明确来源列表（CORS 与 WebSocket 握手共用）；默认四个本地开发来源，
  生产必须改为真实域名。
- `SPRING_PROFILES_ACTIVE=prod` 还必须提供全部真实渠道参数，缺失会 fail-fast
  （见 [docs/INTEGRATION.md §1.1](docs/INTEGRATION.md#11-生产启动校验fail-fast)）。

> demo 下注册和换绑手机号需要短信验证码，demo profile 使用固定码 `123456`；
> 非 `demo`/`test` 环境注入固定码或开启 mock 端点会在启动时被拒绝。

### 手动启动（JDK 17 + Maven + Node 20 + MySQL 8）

```bash
# 1. 加载环境变量（Spring Boot 不会自动读取 .env）
cp .env.example .env   # 填写 DB_USER / APP_DB_PASSWORD / FLYWAY_USER / MIGRATOR_DB_PASSWORD / JWT_SECRET / ID_HMAC_SECRET
set -a; source .env; set +a

# 2. 建库 + 最小权限账号
bash scripts/create-db-user.sh

# 3. 后端（启动时自动执行 Flyway；demo profile 加载演示数据）。
#    source .env 已导出 MOCK_ENDPOINTS_ENABLED=false 与空的 MOCK_SMS_CODE，
#    会覆盖 demo profile 的内置默认值，这里需要再显式传一次。
cd backend && SPRING_PROFILES_ACTIVE=demo MOCK_ENDPOINTS_ENABLED=true MOCK_SMS_CODE=123456 \
  mvn spring-boot:run   # http://localhost:8080

# 4. 前端
cd frontend && npm install && npm run dev   # http://localhost:5173
```

### 测试

```bash
cd backend && mvn -B verify          # 全量单元/集成测试，需要 MySQL
cd frontend && npm run build
node scripts/check-i18n.mjs          # 六语言键覆盖检查
python3 scripts/smoke_test.py        # 对运行中的后端做端到端冒烟
```

### 配置说明

所有环境变量在 `application.yml` 中以 `${VAR:默认值}` 定义，并在 `.env.example`、
`docker-compose.yml` 与 [docs/INTEGRATION.md §8](docs/INTEGRATION.md#8-配置项交叉核对表)
交叉核对表中保持同名同义。demo 默认值只在 `demo`/`test` 生效；`prod` 会在 DataSource/Flyway
启动前校验全部必填项，缺失即 fail-fast。

## 演示账号

| 角色 | 用户名 | 密码 |
| --- | --- | --- |
| 管理员 | `admin` | `Admin@123456` |
| 学生 | `xiaoming` | `Student@123` |
| 学生 | `xiaohong` | `Student@123` |

仅存在于 `demo` 种子数据中，公网部署前请删除或改密。demo 新注册需获取短信验证码，
Mock 短信固定接受 `123456`（`MOCK_SMS_CODE`），生产不会启用。

| 订单页 | 管理后台 |
| --- | --- |
| ![订单](docs/screenshots/06-orders.png) | ![后台](docs/screenshots/12-admin-dashboard.png) |

| 书籍列表 | 聊天 |
| --- | --- |
| ![书籍列表](docs/screenshots/02-book-list.png) | ![聊天](docs/screenshots/07-chat.png) |

| 收货地址 | 售后仲裁 |
| --- | --- |
| ![收货地址](docs/screenshots/27-addresses.png) | ![售后仲裁](docs/screenshots/24-admin-after-sales.png) |

| 评价审核 | 举报与申诉 |
| --- | --- |
| ![评价审核](docs/screenshots/25-admin-moderation.png) | ![举报申诉](docs/screenshots/26-admin-reports.png) |

| 英文界面 | 敏感词管理 |
| --- | --- |
| ![英文界面](docs/screenshots/28-home-en.png) | ![敏感词](docs/screenshots/29-admin-sensitive-words.png) |

## 多语言

- 界面支持 **简体中文 / English / 日本語 / 한국어 / Español / Français**，右上角切换，选择持久化到
  `localStorage`。
- 语言包在 `frontend/src/locales/`，新增语言只需加一个文件并注册。
- 后端通过 `Accept-Language` 协商错误消息语言（`AcceptHeaderLocaleResolver` + `MessageSource`），
  翻译文件在 `backend/src/main/resources/i18n/messages_*.properties`。
- 接口调用方传 `Accept-Language: en` 等即可获得对应语言的错误提示；缺失翻译回退中文。

## Mock 渠道与真实服务

| 能力 | Mock（默认） | 生产替换 |
| --- | --- | --- |
| 支付 | 本地收银台 + HMAC 回调 | 微信支付 API v3 / 支付宝 RSA2 |
| 物流 | 生成运单 + 模拟轨迹 | 快递100、顺丰、京东物流 |
| 短信 | 固定验证码 `123456`（仅 demo/test，不写日志） | 阿里云 / 腾讯云短信 |
| 实名 | 规则判定通过/拒绝 | 三要素 / 二要素服务商 |
| 对象存储 | 本地磁盘 `/uploads` | 阿里云 OSS / S3 + CDN |
| 图片审核 | 敏感词 Mock + 管理员放行队列 | 云内容安全服务（`IMAGE_MODERATION_PROVIDER`） |

切换方式：`CHANNEL_MODE=production`，实现对应适配器并配置凭据。`prod` 启动时会校验全部渠道参数，
缺失即 fail-fast 并列出缺失清单，不会静默回退到 Mock。回调验签、幂等、退款与实名细节见
[docs/INTEGRATION.md](docs/INTEGRATION.md)。

> Mock 的固定验证码和实名规则不是安全措施，真实部署绝不能开启。

## 目录结构

```
backend/
  src/main/java/com/campus/bookmarket/
    channel/      支付、物流、短信、实名、存储、图片审核适配器与 Mock
    config/       安全、i18n、traceId、MyBatis-Plus
    controller/   REST 接口
    service/      领域逻辑
    mapper/       MyBatis-Plus Mapper
  src/main/resources/
    db/migration/ Flyway V1–V13
    db/seed/      可重复执行的演示数据
    i18n/         后端错误消息（6 种语言）
frontend/
  src/locales/    六种语言包
  src/views/      用户页面 + 管理后台
db/init/          Docker 初始化（建库 + 最小权限账号）
docs/             接口、数据库、渠道接入、测试记录、截图
scripts/          建库、启动、备份、冒烟测试
```

## 测试

当前工作区的真实结果（MySQL 8.0，JDK 17）：

- `mvn -B verify`：后端测试共 **116 个测试方法 / 22 个测试类**（按 `backend/src/test/java` 统计；
  真实 MySQL 集成测试 + 适配器单元测试 + 加固用例：并发支付回调、累计退款、多实例退款重试、
  超时/取消竞态、注销残留、同意/导出、内容审核、WebSocket 来源与令牌失效、迁移升级、配置校验），
  最近一次运行记录见 [docs/TEST-REPORT.md](docs/TEST-REPORT.md)。
- `scripts/smoke_test.py`：注册 → 发布 → 审核 → 地址 → 下单快照 → Mock 支付 → 发货 → 轨迹 →
  退款 → 实名 → 隐私导出 → 后台统计，全链路通过
- 前端 `npm run build`：生产构建通过

命令、原始输出与截图记录在 [docs/TEST-REPORT.md](docs/TEST-REPORT.md)。仓库中的测试结果均来自实际执行。

## 路线图

- [ ] 微信支付/支付宝真实适配器与对账任务
- [ ] 快递100 轨迹订阅与 Webhook
- [ ] 图片内容审核（当前仅文本）与审核工作台
- [ ] Elasticsearch/OpenSearch 全文检索
- [ ] 网关限流与接口级配额
- [ ] Kubernetes 清单与 Helm Chart
- [ ] 无障碍与移动端布局优化
- [ ] 更多语言与 RTL 支持
- [ ] CI 覆盖率报告与变异测试

## 贡献

欢迎提 issue 和 PR。动手前请阅读 [CONTRIBUTING.md](CONTRIBUTING.md)，其中说明了本地环境、
迁移脚本规则、多语言要求、测试要求和提交规范。

安全问题请勿公开提 issue。

## License

[MIT](LICENSE) © 2026 Campus Second-Hand Book Marketplace contributors

本项目用于学习与技术交流，不提供商业支持，也不对生产环境质量做保证；如果要用在真实业务中，请自行评估。
