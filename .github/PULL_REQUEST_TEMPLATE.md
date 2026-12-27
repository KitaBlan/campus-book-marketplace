## What does this PR do?

<!-- One paragraph. Link the issue: Closes #123 -->

## Type of change

- [ ] Bug fix
- [ ] New feature
- [ ] Refactor / performance
- [ ] Documentation / i18n
- [ ] Build / CI

## How was it tested?

<!-- Commands you actually ran, plus the outcome. Do not paste invented results. -->

```bash
cd backend && mvn -B verify
cd frontend && npm run build
```

## Checklist

- [ ] `mvn -B verify` passes locally
- [ ] `npm run build` passes locally
- [ ] New API endpoints are documented in `docs/API.md`
- [ ] Database changes are added as a new Flyway migration (never edit an applied one)
- [ ] No secrets, tokens or real user data are committed
- [ ] New UI text is added to all six locale files
- [ ] I have read `CONTRIBUTING.md`

## Screenshots / API examples

<!-- For UI changes, attach a screenshot. For API changes, paste a request/response sample. -->
