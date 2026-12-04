# Gift shop e-commerce

Online chocolates and gifts store (Colombo delivery, cash on delivery).

| Folder | Contents |
|---|---|
| `backend/` | Spring Boot 4.2 API (Java 25, Maven wrapper, Spring Modulith, PostgreSQL, Flyway) |
| `frontend/` | Angular 22 workspace: `shop` (customer site, SSR), `admin` (Angular Material), `ui` (shared theme/components), `api-client` (generated API client) |
| `infrastructure/local/` | Scripts for the local PostgreSQL and Mailpit |
| `docs/` | Project documentation ([versions](docs/VERSIONS.md)) |

## Development in GitHub Codespaces (recommended)

GitHub → **Code** → **Codespaces** → **Create codespace on main**. The first start takes a few
minutes; it installs Java 25, Node 24 and pnpm, starts PostgreSQL 16 and Mailpit, and downloads all
dependencies (see [.devcontainer/](.devcontainer/)). Then, in the codespace terminal (bash):

```bash
# first run only: create the admin account
export INITIAL_ADMIN_EMAIL='you@example.com' INITIAL_ADMIN_PASSWORD='<at least 12 characters>'
cd backend && ./mvnw spring-boot:run -Dspring-boot.run.profiles=dev

# in a second terminal
cd frontend && pnpm ng serve admin --host 0.0.0.0      # or: shop
```

Open the forwarded ports from the **Ports** tab (Admin 4300, Shop 4200, Mailpit 8025). They are
private to your GitHub account. The full test suite, including the Testcontainers database tests,
runs here: `cd backend && ./mvnw verify`.

Stop the codespace when you finish (it also stops itself after 30 minutes idle).

## Local setup (Windows, no Docker)

The local setup uses portable tools under `C:\dev\tools` (JDK 25, PostgreSQL 16, Mailpit) and Node 24.
See [docs/VERSIONS.md](docs/VERSIONS.md) for exact versions.

Load the project environment in every new **PowerShell** terminal (not Command Prompt). It sets Java,
Node, pnpm, PostgreSQL tools and the public package registries for this terminal only:

```powershell
Set-ExecutionPolicy -Scope Process Bypass -Force   # only if scripts are blocked (AllSigned policy); this window only
. .\infrastructure\local\dev-env.ps1
```

One-time database setup:

```powershell
.\infrastructure\local\init-db.ps1
```

### First admin account

The first admin is created when the backend starts and no admin exists yet. Set these in the
terminal before the first `spring-boot:run` (they are not stored in the repository):

```powershell
$env:INITIAL_ADMIN_EMAIL = 'you@example.com'
$env:INITIAL_ADMIN_PASSWORD = '<at least 12 characters>'
$env:INITIAL_ADMIN_FIRST_NAME = 'YourName'     # optional, defaults to "Admin"
```

After the log shows `Created initial admin account`, close that terminal or clear the variables.
They are ignored once an admin exists.

Locked out? Set the same email with a new password plus `$env:INITIAL_ADMIN_RESET_PASSWORD = 'true'`,
start the backend once, then remove all three variables.

## Running

```powershell
.\infrastructure\local\start-services.ps1    # PostgreSQL :5432, Mailpit :1025 / http://localhost:8025

cd backend
.\mvnw spring-boot:run "-Dspring-boot.run.profiles=dev"   # http://localhost:8080

cd frontend
pnpm install
pnpm ng serve shop     # http://localhost:4200
pnpm ng serve admin    # http://localhost:4300

.\infrastructure\local\stop-services.ps1
```

With the `dev` profile, an empty database gets 8 sample products as drafts; publish them in the admin
(Products → set status to "In the shop") to see them in the shop.

Order emails go to Mailpit (http://localhost:8025) in development. Set `SHOP_INBOX` to also get a "new order"
email for the shop.

## Trying the whole journey

1. Admin (4300): publish some products, check Delivery (areas, fees) and Settings (gift wrap fee, cut-off time).
2. Shop (4200): search or browse, add gifts to the bag, check out with a delivery area, date and time.
3. Mailpit: the confirmation email has the private order link.
4. Admin → Orders: confirm, pack, add the rider, send out, mark delivered with the cash; print the packing slip.
5. Shop → Track an order (number + phone or email), or the email link: the timeline follows each step.

## Production

One VPS with Docker Compose, Nginx and HTTPS. First time? Follow the step-by-step
[go-live guide](docs/GO-LIVE-GUIDE.md); the short reference is [docs/DEPLOYMENT.md](docs/DEPLOYMENT.md).

Uploaded images are saved in `backend/data/uploads` (gitignored; change with `MEDIA_FOLDER`).
When the shop's server-side rendering runs somewhere other than next to the backend, set
`API_ORIGIN` (for example `http://backend:8080`).

Useful URLs while the backend runs:

- Health: http://localhost:8080/actuator/health
- API docs: http://localhost:8080/swagger-ui.html

## Tests

```powershell
cd backend;  .\mvnw verify
cd frontend; pnpm ng test shop --watch=false; pnpm ng test admin --watch=false
```

The end-to-end backend tests (sign-in, catalogue, products, checkout and fulfilment) use Testcontainers and are skipped
when Docker is not available; they run in GitHub Actions and in Codespaces.
