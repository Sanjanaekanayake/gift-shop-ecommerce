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
  - `ui`: shared brand theme (`src/styles/theme.css`), catalogue icons and `formatRupees`, import as `@giftshop/ui`.
  - `api-client`: typed API calls and models, import as `@giftshop/api-client`. Hand-written for now
    (`pnpm api:generate` can replace it later).
  - The shop renders every page on the server per request (`RenderMode.Server`); during rendering it
    calls the backend at `API_ORIGIN` (default `http://localhost:8080`).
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
- Catalogue (`giftshop.catalog`): categories and occasions. Admin CRUD + `PUT .../display-order` under
  `/api/v1/admin/categories|occasions`; public `GET /api/v1/categories[/{slug}]`, `/api/v1/occasions`.
  Icons are the `CatalogIcon` enum (frontend mirror: `projects/ui/src/catalog-icons.ts`).
- Images (`giftshop.media`): `ImageUploads.store(file, folder)` accepts JPEG/PNG up to 5 MB, re-encodes
  (strips metadata, applies EXIF rotation, max 1600 px) and saves under a random key through
  `ImageStorage` (local folder `backend/data/uploads` now, Cloudflare R2 later). Served at `/api/v1/media/**`.
- Products (`giftshop.catalog.product`): admin CRUD under `/api/v1/admin/products` (+ `/images`,
  `/images/display-order`, `/stock-movements`); public `GET /api/v1/products?category=&occasion=&featured=&page=&size=`
  and `/api/v1/products/{slug}` (ACTIVE products only). Status DRAFT / ACTIVE / INACTIVE / ARCHIVED.
- Product variants are out of scope for the MVP: each product has exactly one hidden option
  (`ProductOption`, table `product_variants`, named "Standard") holding price, "was" price (`compare_at_price`),
  SKU and stock. Cart, order lines and the stock ledger point at that option, so sizes can be added later.
- Stock changes only through `StockLedger` (row lock + `inventory_transactions` line); the entity never
  writes `stock_on_hand`. Products that were ordered cannot be deleted (archive them instead).
- The `dev` profile adds 8 sample draft products on start when there are none (`DevSampleProducts`).
- Errors: throw `NotFoundException` / `ConflictException` / `InvalidRequestException` / `InvalidFieldException`
  (`giftshop.common.web`); `ApiExceptionHandler` turns them into problem responses whose `detail` is shown to
  the user as-is, with per-field messages under `errors`.
- Other modules learn who is signed in through `giftshop.identity.AccountDirectory` (session principal = account id).
- Times are stored in UTC.

## Commands

- Backend: `cd backend; ./mvnw verify` / `./mvnw spring-boot:run -Dspring-boot.run.profiles=dev`
- Frontend: `cd frontend; pnpm ng build shop|admin`, `pnpm ng test shop|admin --watch=false`,
  `pnpm ng serve shop|admin` (ports 4200 / 4300, `/api` proxied to 8080).
- Services: `infrastructure/local/start-services.ps1` / `stop-services.ps1`.
