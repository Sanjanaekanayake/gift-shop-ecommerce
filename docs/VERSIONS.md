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

## Production images (Docker, see DEPLOYMENT.md)

| Image | Tag |
|---|---|
| Backend build / run | `eclipse-temurin:25-jdk` / `eclipse-temurin:25-jre` |
| Frontend build, shop server | `node:24-alpine` |
| Web (Nginx + admin) | `nginx:1.28-alpine` |
| Database and backups | `postgres:16-alpine` |

## Backend

| Library | Version |
|---|---|
| Spring Boot | 4.2.0 |
| Spring Modulith | 2.2.0 |
| springdoc-openapi | 3.2.1 |
| AWS SDK for Java (S3 client, for Cloudflare R2) | 2.59.2 (URL-connection HTTP client only) |
| Flyway | managed by Spring Boot |
| Testcontainers | managed by Spring Boot |

## Frontend

| Library | Version |
|---|---|
| Angular (core, cli, build, ssr, cdk) | 22.3.0 |
| TypeScript | 6.0.3 |
| Angular Material (+ CDK) | 22.3.0 |
| Tailwind CSS (+ @tailwindcss/postcss) | 4.3.5 |
| Vitest | 5.1.2 |
| Express (SSR server) | 5.3.0 |
| @openapitools/openapi-generator-cli | 2.44.0 |

## Package sources

All dependencies come from public registries only:

- Maven: Maven Central, enforced by `backend/.mvn/settings.xml` (mirror of `*`).
- npm: registry.npmjs.org, set in `.npmrc`, `frontend/.npmrc` and `frontend/pnpm-workspace.yaml`.
