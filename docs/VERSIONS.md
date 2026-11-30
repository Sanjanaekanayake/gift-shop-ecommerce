# Versions

Exact versions used by the project. Update this file whenever one changes.

## Runtimes and tools

| Tool | Version | Where it comes from |
|---|---|---|
| Java (JDK) | Temurin 25.0.5.1 | Portable zip, `C:\dev\tools\jdk-25` locally; `actions/setup-java` in CI |
| Maven | 3.10.2 | Maven wrapper (`backend/mvnw`), downloads from Maven Central |
| Node.js | 24.22.3 | Local install via fnm; `actions/setup-node` in CI (`.nvmrc` = 24) |
| pnpm | 12.23.0 | Corepack, pinned by `packageManager` in `frontend/package.json` |
| PostgreSQL | 16.16 | Portable zip locally; `postgres:16-alpine` in Testcontainers |
| Mailpit | 1.34.0 | Portable binary locally (SMTP 1025, web UI 8025) |

## Backend

| Library | Version |
|---|---|
| Spring Boot | 4.2.0 |
| Spring Modulith | 2.2.0 |
| springdoc-openapi | 3.2.1 |
| Flyway | managed by Spring Boot |
| Testcontainers | managed by Spring Boot |

## Frontend

| Library | Version |
|---|---|
| Angular (core, cli, build, ssr, cdk) | 22.3.0 |
| TypeScript | 6.0.3 |
| PrimeNG | 22.1.6 |
| @primeuix/themes | 3.1.1 |
| Tailwind CSS (+ @tailwindcss/postcss) | 4.3.5 |
| Vitest | 5.1.2 |
| Express (SSR server) | 5.3.0 |
| @openapitools/openapi-generator-cli | 2.44.0 |

## Package sources

All dependencies come from public registries only:

- Maven: Maven Central, enforced by `backend/.mvn/settings.xml` (mirror of `*`).
- npm: registry.npmjs.org, set in `.npmrc`, `frontend/.npmrc` and `frontend/pnpm-workspace.yaml`.
