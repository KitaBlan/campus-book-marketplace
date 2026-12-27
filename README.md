# Campus Second-Hand Book Marketplace

**校园二手书交易平台** · A campus marketplace for used textbooks.

> This project was built with AI assistance: AI had a hand in the code, docs, and tests, and some parts were done to get things working before they were polished. It's meant for learning, sharing, and tinkering rather than commercial deployment — if you plan to use it in production, please do your own assessment. Beyond that, use and distribution follow the MIT License.

[![CI](https://github.com/KitaBlan/campus-book-marketplace/actions/workflows/ci.yml/badge.svg)](https://github.com/KitaBlan/campus-book-marketplace/actions/workflows/ci.yml)

[中文说明](README.zh-CN.md) · [Integration guide](docs/INTEGRATION.md) · [API](docs/API.md) · [Database](docs/DATABASE.md) · [Test report](docs/TEST-REPORT.md)

A full-stack marketplace for buying and selling used textbooks on campus. Beyond the usual
listing/cart/order flow, it implements the parts most demo projects skip: payment orders with
timeout closing, refunds and platform arbitration, shipping with tracking, SMS + real-name
verification, content moderation with reports and appeals, privacy consent/export/account deletion,
and a six-language UI.

Everything external — payments, logistics, SMS, identity checks, object storage — runs through
adapter interfaces with local mock implementations, so the whole flow works offline with no
merchant account. Replacing them with WeChat Pay, Alipay, Kuaidi100, Aliyun SMS or OSS is
documented step by step in [docs/INTEGRATION.md](docs/INTEGRATION.md).

![Home page](docs/screenshots/01-home.png)

## Contents

- [Features](#features)
- [Tech stack](#tech-stack)
- [Architecture](#architecture)
- [Quick start](#quick-start)
- [Demo accounts](#demo-accounts)
- [Internationalization](#internationalization)
- [Mock channels vs. real providers](#mock-channels-vs-real-providers)
- [Project layout](#project-layout)
- [Testing](#testing)
- [Roadmap](#roadmap)
- [Contributing](#contributing)
- [License](#license)

## Features

**Accounts and trust**

- JWT authentication, BCrypt (cost 12), token versioning, login lockout after repeated failures
- SMS verification codes (rate-limited, hashed at rest) and real-name verification through a
  pluggable identity adapter; ID numbers are stored masked + hashed only
- Credit score derived from review history and verification status

**Catalog and trading**

- Two-level categories, search by title/author/ISBN/major/course, filters and sorting
- Publish → admin review → on sale → sold/off-shelf state machine
- Cart, favorites, batch checkout with atomic anti-oversell (`UPDATE ... WHERE status='approved'`)
- Shipping addresses with default handling, and an **address snapshot** copied into each order

**Money**

- Payment orders with expiry, mock cashier, signed callbacks, idempotent settlement
- Automatic order closing after timeout, with book restored to the shelf
- Refunds (full/partial), payment status rollback, and automatic refund when a payment arrives
  after the order was closed

**After-sales and disputes**

- Refund-only, return-and-refund, and dispute tickets
- Seller approval/rejection, buyer return shipment, escalation to platform
- Admin arbitration (refund / partial refund / reject) with a full event timeline

**Logistics**

- Carrier selection, waybill creation, tracking events persisted with idempotent dedupe
- Mock carrier can advance tracking over time for demos

**Content safety**

- Sensitive-word moderation for reviews and chat (levels 1–3: allow / manual review / block)
- Review moderation queue in the admin console
- User reports on books, reviews, messages and accounts; appeals with restore-on-accept

**Privacy**

- Consent records for terms/privacy/marketing
- One-click personal data export (JSON)
- Account deletion with anonymization, password re-confirmation and an audit trail

**Operations**

- Flyway migrations, externalized configuration, `.env.example`
- Dockerfile + docker-compose, GitHub Actions CI
- Actuator health/metrics/Prometheus, Micrometer business counters
- `traceId` on every response and log line, structured JSON log profile
- Least-privilege database accounts (runtime DML vs. migration DDL), backup script

**Admin console**

Dashboard, user management, book review, order search, category/announcement management,
feedback, audit logs, after-sale arbitration, review moderation, reports/appeals, sensitive words.

## Tech stack

| Layer | Choices |
| --- | --- |
| Backend | Java 17, Spring Boot 3.5, Spring Security 6.5, MyBatis-Plus 3.5, Flyway, WebSocket, Actuator + Micrometer |
| Database | MySQL 8.0 (utf8mb4), HikariCP, optimistic locking |
| Frontend | Vue 3.5, Vite 6, Element Plus, Pinia, Vue Router, ECharts, vue-i18n |
| Build & ops | Maven, npm, Docker multi-stage builds, Nginx, GitHub Actions |
| Observability | Actuator, Prometheus registry, `logback-spring.xml` (text + JSON), `X-Trace-Id` |

## Architecture

```mermaid
flowchart LR
    U["Browser<br/>Vue 3 + Element Plus + vue-i18n"] -->|"/api, /ws"| N["Nginx (Docker)<br/>or Vite dev proxy"]
    N --> S["Spring Boot 3<br/>REST + WebSocket"]
    S --> DB[(MySQL 8)]
    S --> F["Flyway<br/>V1–V13"]
    S --> SEC["JWT filter + RBAC<br/>TraceId filter"]
    S --> MOD["Moderation<br/>sensitive words"]
    S --> AD["Channel adapters"]
    AD --> PAY["PaymentGateway<br/>mock / WeChat / Alipay"]
    AD --> LOG["LogisticsGateway<br/>mock / Kuaidi100"]
    AD --> SMS["SmsGateway<br/>mock / Aliyun"]
    AD --> ID["IdentityGateway<br/>mock / vendor"]
    AD --> OSS["ObjectStorage<br/>local / OSS"]
    S --> ACT["Actuator / Prometheus"]
```

Domain layers:

```
controller → service → mapper (MyBatis-Plus) → MySQL
                ↘ channel adapters (payment / logistics / sms / identity / storage)
```

The order/payment/after-sale state machines are documented in [docs/DATABASE.md](docs/DATABASE.md).

## Quick start

### Docker Compose (recommended)

```bash
git clone https://github.com/KitaBlan/campus-book-marketplace.git
cd campus-book-marketplace

cp .env.example .env
# edit .env: set JWT_SECRET, ID_HMAC_SECRET, APP_DB_PASSWORD, MIGRATOR_DB_PASSWORD,
#            MYSQL_ROOT_PASSWORD — compose refuses to start while they are empty
docker compose up --build
```

- Frontend: http://localhost:8081
- Backend and MySQL are **not** published to the host by default; they live only on the compose
  network. For local debugging, add a `docker-compose.override.yml` that maps `8080`/`3306`, or
  use `docker compose exec backend curl -s localhost:8080/actuator/health`.
- **Safe default:** leaving `SPRING_PROFILES_ACTIVE` empty loads no demo data (no demo seed, no
  bootstrap admin, no mock endpoints, no fixed SMS code) and does not start a usable instance
  either: the empty profile goes through the same strict configuration guard as production, so an
  empty `CHANNEL_MODE`, a default/placeholder DB password, the demo JWT secret,
  `CHANNEL_MODE=mock`, `MOCK_ENDPOINTS_ENABLED=true` or a non-empty `MOCK_SMS_CODE` fail fast
  before DataSource/Flyway start. Run the demo with the `demo` profile; compose (and a sourced
  `.env`) export `MOCK_ENDPOINTS_ENABLED=false` and an empty `MOCK_SMS_CODE`, which override the
  demo profile defaults, so set them again:
  `SPRING_PROFILES_ACTIVE=demo DEMO_ENABLED=true MOCK_ENDPOINTS_ENABLED=true MOCK_SMS_CODE=123456 docker compose up --build`.
  `.env.example` leaves `CHANNEL_MODE` empty on purpose: demo mode comes from the `demo` profile,
  while production must set `CHANNEL_MODE=production` explicitly.
- `CORS_ALLOWED_ORIGINS` must be an explicit list (CORS and WebSocket handshakes share it);
  the default is the four local dev origins, production must use real domains.
- `SPRING_PROFILES_ACTIVE=prod` additionally requires all real channel credentials and fails fast
  when anything is missing (see
  [docs/INTEGRATION.md §1.1](docs/INTEGRATION.md#11-生产启动校验fail-fast)).

> Demo registration and phone changes require an SMS code; the demo profile uses the fixed code
> `123456`. Outside `demo`/`test` the fixed code and mock endpoints are rejected at startup.

### Manual (JDK 17 + Maven + Node 20 + MySQL 8)

```bash
# 1. load environment (Spring Boot does not read .env automatically)
cp .env.example .env   # fill DB_USER / APP_DB_PASSWORD / FLYWAY_USER / MIGRATOR_DB_PASSWORD / JWT_SECRET / ID_HMAC_SECRET
set -a; source .env; set +a

# 2. create database + least-privilege accounts
bash scripts/create-db-user.sh

# 3. backend (Flyway migrates on startup; the demo profile loads sample data).
#    Sourcing .env exported MOCK_ENDPOINTS_ENABLED=false and an empty MOCK_SMS_CODE,
#    which override the demo profile defaults, so pass them again here.
cd backend && SPRING_PROFILES_ACTIVE=demo MOCK_ENDPOINTS_ENABLED=true MOCK_SMS_CODE=123456 \
  mvn spring-boot:run   # http://localhost:8080

# 4. frontend
cd frontend && npm install && npm run dev   # http://localhost:5173
```

### Tests

```bash
cd backend && mvn -B verify          # full suite, needs MySQL
cd frontend && npm run build
node scripts/check-i18n.mjs          # locale key coverage (6 languages)
python3 scripts/smoke_test.py        # end-to-end flow against a running backend
```

### Configuration

Every environment variable is defined once in `application.yml` as `${VAR:default}` and appears with
the same name in `.env.example`, `docker-compose.yml`, and the cross-check table in
[docs/INTEGRATION.md §8](docs/INTEGRATION.md#8-配置项交叉核对表). Demo defaults are confined to
`demo`/`test`; `prod` — and any deployment with an empty profile — validates all required values
before DataSource/Flyway startup and fails fast.

## Demo accounts

| Role | Username | Password |
| --- | --- | --- |
| Admin | `admin` | `Admin@123456` |
| Student | `xiaoming` | `Student@123` |
| Student | `xiaohong` | `Student@123` |

These accounts exist only in the `demo` seed. Change or remove them before any public deployment.
New registrations in `demo` must request an SMS code; the mock gateway accepts the fixed code
`123456` (`MOCK_SMS_CODE`), which is never enabled in production.

| Orders | Admin dashboard |
| --- | --- |
| ![Orders](docs/screenshots/06-orders.png) | ![Admin dashboard](docs/screenshots/12-admin-dashboard.png) |

| Book list | Chat |
| --- | --- |
| ![Book list](docs/screenshots/02-book-list.png) | ![Chat](docs/screenshots/07-chat.png) |

| Shipping addresses | After-sales arbitration |
| --- | --- |
| ![Addresses](docs/screenshots/27-addresses.png) | ![After-sales](docs/screenshots/24-admin-after-sales.png) |

| Review moderation | Reports and appeals |
| --- | --- |
| ![Image moderation](docs/screenshots/25-admin-moderation.png) | ![Reports](docs/screenshots/26-admin-reports.png) |
| ![Register consent](docs/screenshots/08-register-consent.png) | ![Profile export](docs/screenshots/20-profile-export.png) |

| English UI | Sensitive words |
| --- | --- |
| ![English UI](docs/screenshots/28-home-en.png) | ![Sensitive words](docs/screenshots/29-admin-sensitive-words.png) |

## Internationalization

- UI supports **简体中文 / English / 日本語 / 한국어 / Español / Français**, switchable from the
  header; the choice is persisted in `localStorage`.
- Locale files live in `frontend/src/locales/`; adding a language means adding one file and
  registering it.
- The backend resolves errors via `Accept-Language` (`AcceptHeaderLocaleResolver` + `MessageSource`),
  with translations in `backend/src/main/resources/i18n/messages_*.properties`.
- API clients should send `Accept-Language: en` (or another supported tag) to get localized errors;
  missing translations fall back to Chinese.

## Mock channels vs. real providers

| Capability | Mock (default) | Production replacement |
| --- | --- | --- |
| Payment | Local cashier, HMAC-signed callback | WeChat Pay API v3 / Alipay RSA2 |
| Logistics | Generated waybill + simulated tracking | Kuaidi100, SF, JD Logistics |
| SMS | Fixed code `123456` (demo/test only, never logged) | Aliyun / Tencent Cloud SMS |
| Identity | Rule-based pass/reject (demo/test only) | Three-factor / two-factor provider |
| Object storage | Local disk under `/uploads` | Aliyun OSS / S3 + CDN |
| Image moderation | Keyword-based mock, admin release queue | Cloud content-safety provider (`IMAGE_MODERATION_PROVIDER`) |

Set `CHANNEL_MODE=production`, implement the corresponding adapter, and configure credentials.
In `prod`, startup fails fast with the full list of missing values instead of silently falling back
to mocks. Callback signature rules, idempotency, refund and verification details are in
[docs/INTEGRATION.md](docs/INTEGRATION.md).

> The mock SMS fixed code and mock identity checks are **not** security controls. Never enable them
> in a real deployment.

## Project layout

```
backend/
  src/main/java/com/campus/bookmarket/
    channel/      payment, logistics, sms, identity, storage, moderation adapters + mocks
    config/       security, i18n, traceId, MyBatis-Plus
    controller/   REST endpoints (user, book, order, payment, after-sale, admin...)
    service/      domain logic
    mapper/       MyBatis-Plus mappers
  src/main/resources/
    db/migration/ Flyway V1–V13
    db/seed/      idempotent demo data
    i18n/         backend error messages (6 languages)
frontend/
  src/locales/    six locale files
  src/views/      user pages + admin console
db/init/          docker-entrypoint init (database + least-privilege users)
docs/             API, database, integration, test report, screenshots
scripts/          db init, start, backup, smoke test
```

Demo cover images (`backend/uploads/covers/*.png`, 120 files) ship with the repository and are
baked into the backend image, so the compose `uploads` named volume is seeded with them on first
creation and demo data shows real book covers. Real user uploads (`uploads/private`, `book`,
`avatar`, `evidence`) are never committed or included in the image.

## Testing

Real results from the current working tree (MySQL 8.0, JDK 17):

- `mvn -B verify` — backend suite: **116 test methods across 22 test classes**, counted from
  `backend/src/test/java` (integration tests against a real MySQL instance, plus adapter unit tests
  and hardened suites: concurrent payment callbacks, cumulative refunds, multi-instance refund
  retry, timeout/cancel races, deletion residue, consent/export, moderation, WebSocket
  origin/token revocation, migration upgrades, config guard). The last recorded run, with raw
  output, is in [docs/TEST-REPORT.md](docs/TEST-REPORT.md).
- `scripts/smoke_test.py` — end-to-end: register with SMS → publish → admin approve → address →
  order with snapshot → mock payment → ship → tracking → refund → verification → privacy export →
  admin stats.
- Frontend `npm run build` — production build succeeds.

Details, commands and raw logs are recorded in [docs/TEST-REPORT.md](docs/TEST-REPORT.md).
Test results in this repository are from actual runs, not fabricated.

## Roadmap

- [ ] Real WeChat Pay / Alipay adapter implementations with reconciliation jobs
- [ ] Kuaidi100 tracking subscription + webhook
- [ ] Image moderation (currently text-only) and a moderation audit dashboard
- [ ] Full-text search (Elasticsearch/OpenSearch) for large catalogs
- [ ] Rate limiting at the gateway and per-endpoint quotas
- [ ] Kubernetes manifests and Helm chart
- [ ] Accessibility pass and mobile-first layout refinements
- [ ] More languages and RTL support
- [ ] Coverage reporting and mutation testing in CI

## Contributing

Issues and pull requests are welcome. Read [CONTRIBUTING.md](CONTRIBUTING.md) first — it covers
local setup, migration rules, i18n requirements, test expectations and commit style.

Please do not report security vulnerabilities in public issues.

## License

[MIT](LICENSE) © 2026 Campus Second-Hand Book Marketplace contributors.

This project is provided for learning and technical exchange. It is not commercially supported and
comes with no production warranty; evaluate it yourself before using it for anything real.
