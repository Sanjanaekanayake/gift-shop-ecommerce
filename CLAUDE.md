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
  - The shop renders public pages on the server per request (`RenderMode.Server`); during rendering it
    calls the backend at `API_ORIGIN` (default `http://localhost:8080`). Personal pages (`/bag`, `/checkout`,
    `/order/:number`, `/track`) render in the browser only, and the bag (`BagStore`) loads after hydration.
    `server.ts` sends `s-maxage=60` for public pages and `no-store` for personal ones.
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
- Other modules reach products only through `giftshop.catalog.ProductShelf` (sellable products, take stock for an
  order line, return stock of a cancelled line once). Shop search: `?q=` uses `products.search_vector` with prefix words.
- Bag (`giftshop.cart`): guest bags only, recognised by the HttpOnly `aachis_bag` cookie (only its SHA-256 is stored);
  `/api/v1/bag`, `/bag/items`. Checkout reads it through `Bags.contents` / `markOrdered`.
- Delivery (`giftshop.delivery`): zones, blackout dates, windows MORNING/AFTERNOON/EVENING/ANYTIME, Colombo time
  (`giftshop.common.time.ShopTime`), lead days + cut-off hour, optional limit per date and window
  (`delivery_slot_bookings`, booked in the order transaction). `DeliveryPlanner` is the public API.
- Settings (`giftshop.settings.StoreSettings`): gift-wrap fee, free-delivery threshold, cut-off hour, orders per
  window (0 = no limit), checkout open; admin `/api/v1/admin/settings`.
- Orders (`giftshop.orders`): `POST /api/v1/checkout/quote` (server total), `POST /api/v1/orders` with an
  `Idempotency-Key` header (same key = same order), `GET /api/v1/orders/{number}?t=`, `POST /api/v1/orders/track`.
  Order, payment (`payments`) and delivery (`deliveries`, entity `Parcel`) have separate statuses; all changes go
  through `OrderFulfilment` and are written to `order_status_history`. Repeating a done action changes nothing.
  The private order link token is an HMAC of the order id (`ORDER_TRACKING_SECRET`); only its hash is stored.
- Notifications (`giftshop.notification`): `@ApplicationModuleListener`s on `OrderPlaced` / `OrderProgressed` send
  emails after commit; events are stored in `event_publication` (outbox) and retried every 5 minutes.
- Content (`giftshop.content`): home page banners (HERO / PROMO), `/api/v1/banners`, admin `/api/v1/admin/banners`.
- Public endpoints that can be abused use `giftshop.common.web.RequestRateLimiter` (429 + Retry-After).
- Images go to Cloudflare R2 when `R2_BUCKET` is set (`R2ImageStorage`), otherwise the local folder.
- Production: `infrastructure/production/compose.yml` (see `docs/DEPLOYMENT.md`), profile `prod`.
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
