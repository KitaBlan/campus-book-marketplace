# Security policy

This is a learning project, not a commercial service. Payments, logistics, SMS, real-name checks
and image moderation all run through mock adapters, and there is no on-call rotation behind it.
Security reports are still welcome and taken seriously — they are just handled on a best-effort
basis by one maintainer.

## Reporting a vulnerability

Please do not open a public issue for anything that could be exploited.

Use the private advisory form: **Security → Report a vulnerability** on
[KitaBlan/campus-book-marketplace](https://github.com/KitaBlan/campus-book-marketplace/security/advisories/new).
It keeps the report, the discussion and the fix private until an advisory is published, and it
gives us one place to coordinate the disclosure date.

If that form is not available to you, email **fanxiaodubf@outlook.com** instead. Useful details:

- affected version or commit (a `prod-v1.0.x` tag or a commit SHA from `main`)
- what an attacker can do and what they need to start (a normal account, the demo profile, ...)
- reproduction steps or a short proof of concept
- whether the issue is already public somewhere

## What to expect

- Acknowledgement that the report arrived: usually a few days.
- First assessment (reproduced / not reproduced, severity, rough fix plan): usually within a week.
- Fixes land on `main`. If the report affects a tagged release, a new tag is cut after the fix.

These are targets, not a service-level commitment. This project has no bug bounty and no paid
support, so please keep that in mind before investing a lot of time in a report.

## Supported versions

| Version | Supported |
| --- | --- |
| `main` | Yes — fixes are developed and released here first |
| `prod-v1.0.x` tags | Yes, for the issues that also affect `main`; fixes ship as a new tag |
| `v1-thesis` | No — it is the frozen graduation-thesis branch, kept for reference only |

Older commits, forks and local modifications are not supported.

## Scope

In scope: authentication and authorization flaws, injection, unsafe deserialization, privilege
escalation between buyer / seller / admin, leaking other users' personal data (phone numbers, ID
numbers, addresses, order details), payment or refund logic that lets someone move money or goods
without paying, and anything that lets an unauthenticated visitor reach admin or upload paths.

Out of scope, because they are documented behaviour of the demo build rather than bugs:

- the fixed SMS code `123456`, the mock payment / logistics / moderation endpoints, and the seeded
  demo accounts — they only exist when `SPRING_PROFILES_ACTIVE=demo` and are rejected in `prod`
- running the demo profile, default `.env.example` values or `CHANNEL_MODE=mock` in production
- missing security headers on a local `npm run dev` server, and self-XSS or clickjacking that needs
  the victim to paste code into their own console
- findings that only apply to dependencies without an upstream fix — those are tracked by Dependabot
  alerts rather than by a code change here

If you are unsure whether something is in scope, report it privately and we will figure it out
together.
