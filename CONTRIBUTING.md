# Contributing

Thanks for considering a contribution. This project is a learning-oriented codebase, so clear and
well-tested changes matter more than clever ones.

## 1. Before you start

- Search existing issues and pull requests first.
- For anything larger than a bug fix, open an issue (or a discussion) so we can agree on the approach.
- Never commit secrets, real user data, merchant credentials or production dumps.
- Security problems: please do **not** open a public issue. Use GitHub Security Advisories.

## 2. Local setup

### Docker (recommended)

```bash
cp .env.example .env          # fill in JWT_SECRET, DB passwords
# demos need the demo profile; compose forwards MOCK_ENDPOINTS_ENABLED=false and an empty
# MOCK_SMS_CODE, which override the demo profile defaults, so set them explicitly
SPRING_PROFILES_ACTIVE=demo DEMO_ENABLED=true MOCK_ENDPOINTS_ENABLED=true MOCK_SMS_CODE=123456 \
  docker compose up --build
# frontend http://localhost:8081 (the only port published to the host)
# backend health: docker compose exec backend curl -fsS localhost:8080/actuator/health
```

### Manual

```bash
# JDK 17, Maven 3.9+, Node 20+, MySQL 8
export APP_DB_PASSWORD=... MIGRATOR_DB_PASSWORD=...
bash scripts/create-db-user.sh
cd backend && mvn spring-boot:run -Dspring-boot.run.profiles=demo
cd frontend && npm install && npm run dev
```

Demo accounts: `admin / Admin@123456`, `xiaoming / Student@123`.

## 3. Project layout

```
backend/   Spring Boot 3 + MyBatis-Plus + Flyway
frontend/  Vue 3 + Element Plus + Vite + vue-i18n
db/        init scripts for docker-compose, legacy schema/seed for reference
docs/      API, database, integration, test report
scripts/   db init, start, backup
```

## 4. Coding guidelines

### Backend

- Java 17. Constructor injection via Lombok `@RequiredArgsConstructor`; no field injection.
- Errors: throw `BusinessException` with a **Chinese message or a semantic key** that exists in
  `backend/src/main/resources/i18n/messages*.properties`. The handler translates it by `Accept-Language`.
- Money: `BigDecimal`, never `double`.
- Write operations that change order/payment state must be idempotent or guarded by a status check.
- Log with `traceId` context already provided by `TraceIdFilter`; include business keys
  (`orderNo`, `paymentNo`) in log messages, never full phone numbers or ID numbers.
- External services go through an adapter interface in `com.campus.bookmarket.channel`, never a direct
  SDK call from a service.

### Database

- All schema changes are new files under `backend/src/main/resources/db/migration` (`V8__...sql`).
  **Never edit a migration that has already shipped.**
- Add indexes for every new query pattern; see existing migrations for naming (`idx_*`, `uk_*`).
- Demo data lives in `db/seed/R__demo_seed.sql` and must stay idempotent (`INSERT IGNORE`).
- Keep the runtime account DML-only; schema changes go through the migrator account.

### Frontend

- Vue 3 `<script setup>`, Element Plus components, no additional UI framework.
- All user-facing text goes through `vue-i18n`: add the key to **all six** locale files
  (`zh-CN`, `en`, `ja`, `ko`, `es`, `fr`). Chinese is the source of truth.
- Do not hard-code API base URLs; use `src/api/index.js`.
- New pages need a route entry and a navigation entry if user-facing.

## 5. Tests

```bash
cd backend && mvn -B verify     # unit + integration tests against MySQL
cd frontend && npm run build    # type/telemetry-free production build
node scripts/check-i18n.mjs     # fails if any locale misses a used key
python3 scripts/smoke_test.py   # end-to-end flow against a running backend
```

- Bug fix → add a regression test.
- New API → add at least one integration test covering success and one failure path.
- Integration tests run against a real MySQL database (`bookmarket_test`); CI starts a MySQL service.
- Test results must be real. Do not describe a test as passing unless you ran it.

## 6. Commit & PR

- Conventional Commits: `feat:`, `fix:`, `docs:`, `test:`, `refactor:`, `chore:`, `ci:`.
- One logical change per PR; keep diffs reviewable.
- Fill in the PR template, including the commands you actually ran.
- CI must be green before review.

## 7. Adding a language

Backend:

1. Copy `backend/src/main/resources/i18n/messages_en.properties`.
2. Translate values, keep keys and `{0}` placeholders untouched.
3. Avoid apostrophes in values (Java `MessageFormat` treats them as quotes).
4. Register the locale in `I18nConfig` (`AcceptHeaderLocaleResolver`).

Frontend:

1. Copy `frontend/src/locales/en.js` (or the locale directory) and translate values.
2. Register it in `frontend/src/i18n/index.js` and in the language switcher.
3. Check long German/French strings do not break the header or tables.

## 8. What we will not merge

- Bypassing authorization or verification checks "for convenience".
- Committing generated build output, `node_modules`, `.env`, or logs.
- Switching the mock adapters to call real providers without configuration and documentation.
- Large unrelated refactors mixed with a feature.
