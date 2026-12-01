# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Commands

```bash
docker compose up -d db                  # PostgreSQL 16 on :5432 (needed for the default profile)
./mvnw spring-boot:run                   # run the app on :8080 (postgres profile)
SPRING_PROFILES_ACTIVE=demo ./mvnw spring-boot:run   # run on in-memory H2, no Docker

./mvnw test                              # all Java tests (JUnit 5, MockMvc, H2)
./mvnw test -Dtest=DashboardRepositoryTest            # one Java test class
./mvnw test -Dtest=DashboardRepositoryTest#kpis*      # one method (wildcards allowed)

npm install                              # once
npm test                                 # all Jest tests (jsdom)
npx jest render.test.js                  # one frontend test file
npx jest -t "partial test name"          # tests matching a name
```

There is no linter or build step for the frontend. Java tests always run on the `demo`
profile (`@ActiveProfiles("demo")`), so they do not need Docker.

## Architecture

**Data flow.** Flyway migrations (`src/main/resources/db/migration/`) create the schema and
load the seed. Java reads it with plain SQL through `NamedParameterJdbcTemplate`; there is no
JPA and no entity mapping. The flow is `*Controller` → `*Repository` → SQL, and each
controller returns a `record` from the same package (`Kpis`, `CarrierOnTime`, `LateDelivery`,
`TicketCategoryCount`, `Vendor`). Everything is read-only; the API accepts only `GET`.

**The frontend is a single script.** `src/main/resources/static/app.js` is one IIFE,
`initApp(document, fetchImpl)`. It talks to `/api` through `createApi`, and every render
function takes data and writes DOM, so the same code runs in the browser and in Jest. Charts
are hand-built inline SVG. Keep it that way: there is no bundler or framework to add.

**Dates are pinned.** `ClockConfig` provides a fixed `Clock` for `ops.today=2026-09-21`
(in `application.properties`). `DateRange.resolve` uses that clock for defaults, so
"last 30 days" means the 30 days before 2026-09-21, not before the real date. Anything
date-dependent must take the `Clock` rather than call `LocalDate.now()` directly, or the
tests and the seed data will disagree.

**Query conventions live in `DashboardRepository`'s Javadoc.** The rules are: deliveries count
on `delivered_date`, so in-transit parcels are excluded; on time means
`delivered_date <= promised_date`; revenue excludes cancelled orders; tickets count on
`opened_at`. The seed and the answer key follow the same rules, so change them together.

**Seed data is generated.** `tools/make_seed.py` writes `V2__seed.sql`, the CSV in `docs/data/`,
and the git-ignored answer key. Edit the generator and regenerate, not the SQL by hand.
`V1__schema.sql` and `V2__seed.sql` must run unchanged on both PostgreSQL and H2 in
PostgreSQL mode, so avoid Postgres-only syntax in migrations.

**Profiles.** `postgres` is the default (`application-postgres.properties`, configurable via
`DATABASE_URL`, `DATABASE_USER`, `DATABASE_PASSWORD`). `demo` (`application-demo.properties`)
is in-memory H2 in PostgreSQL mode. Both run the same migrations.

## Constraints and gotchas

- **`pom.xml` dependencies are frozen.** The header says changes need a CHG ticket
  (see `docs/PRE-WORK.md`). Do not add or bump dependencies without one.
- **The frontend harness must track element IDs.** `src/test/javascript/setup/loadApp.js`
  holds `REGISTERED_IDS`, and `harness.test.js` fails if `index.html` contains an ID that is not
  in that list. Adding an interactive element means adding its ID there too.
- **Input validation is missing on purpose.** A malformed `from`/`to` date returns 500,
  `from` after `to` returns an empty result, and `limit` is unbounded. This is ticket TODO-232
  (`docs/tickets/`), so don't "fix" it as a drive-by change.
- **`.mcp.json` runs a `postgres` MCP server** against the local compose database. It is
  read-only (`READ ONLY` transactions). `.claude/settings.local.json` is git-ignored.
- **`docs/` and `workshop/` are training material** for the three-lab session. Don't treat
  them as app documentation or change them unless the task is about the workshop.
