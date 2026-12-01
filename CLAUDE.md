# Project context

Gift shop e-commerce: online chocolates and gifts store. Delivery within Colombo, cash on delivery.
Personal project, hosted on a personal GitHub account.

## Rules

- Use only public package sources: Maven Central and registry.npmjs.org. Never add company/private
  registries, mirrors or credentials.
- Ask before installing any new tool or adding a dependency.
- Use meaningful names for packages, classes, variables and folders. No country-code folders
  (e.g. `lk`) and no empty placeholder files.
- Planning documents live in `docs/private/` (gitignored) and must never be committed.
- Load `infrastructure/local/dev-env.ps1` in a terminal before running Maven, Node or pnpm, so the
  project JDK, Node and public registries are used.

## Stack

- Backend: Spring Boot 4.2, Java 25, Maven wrapper, Spring Modulith 2.2, PostgreSQL 16, Flyway,
  Spring Session JDBC, Spring Security, springdoc-openapi. Base package `giftshop`,
  main class `GiftShopApplication`.
- Frontend: Angular 22 workspace (pnpm 12, Node 24), standalone components, Vitest.
  - `shop`: customer site with SSR, Tailwind 4, selector prefix `shop`.
  - `admin`: back office with Angular Material (brand theme in `projects/admin/src/material-theme.scss`),
    prefix `admin`. PrimeNG is not used: from v22 it needs a commercial/community license key.
  - `ui`: shared brand theme (`src/styles/theme.css`) and components, import as `@giftshop/ui`.
  - `api-client`: OpenAPI-generated client (`pnpm api:generate`), import as `@giftshop/api-client`.
- Local: portable PostgreSQL and Mailpit, no Docker. CI: GitHub Actions (`.github/workflows/ci.yml`).

## Backend conventions

- Each business area is a Spring Modulith module: a direct sub-package of `giftshop`
  (e.g. `giftshop.catalog`). `giftshop.common` is an OPEN shared module.
  `ModularityTests` verifies module boundaries; keep it passing.
- Modules talk through events or their public API, never through another module's internals.
- Schema changes only through new Flyway migrations in `backend/src/main/resources/db/migration`
  (`V<n>__description.sql`); never edit an applied migration. Hibernate runs with `ddl-auto: validate`.
- REST API under `/api/v1`; admin endpoints under `/api/v1/admin` require role ADMIN.
- Auth (`giftshop.identity`): session cookie stored in PostgreSQL, sign-in at `POST /api/v1/auth/login`,
  `GET /api/v1/auth/me`, `POST /api/v1/auth/logout`; CSRF cookie from `GET /api/v1/auth/csrf`.
  First admin comes from `INITIAL_ADMIN_*` environment variables (see README).
- Times are stored in UTC.

## Commands

- Backend: `cd backend; ./mvnw verify` / `./mvnw spring-boot:run -Dspring-boot.run.profiles=dev`
- Frontend: `cd frontend; pnpm ng build shop|admin`, `pnpm ng test shop|admin --watch=false`,
  `pnpm ng serve shop|admin` (ports 4200 / 4300, `/api` proxied to 8080).
- Services: `infrastructure/local/start-services.ps1` / `stop-services.ps1`.
