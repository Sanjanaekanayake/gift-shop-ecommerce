# Deploying Aachi's

Production runs on one Linux VPS with Docker Compose. Everything sits behind Nginx on one domain:

| Address | Goes to |
|---|---|
| `https://<domain>/` | shop (Angular server rendering, Node, port 4000 inside Docker) |
| `https://<domain>/admin/` | admin app (static files served by Nginx) |
| `https://<domain>/api/` | backend (Spring Boot, port 8080 inside Docker) |

PostgreSQL, the backend and the shop are not reachable from the internet; only Nginx publishes ports 80 and 443.
The files are in [`infrastructure/production/`](../infrastructure/production/). Doing it for the first time?
Use the beginner walkthrough in [GO-LIVE-GUIDE.md](GO-LIVE-GUIDE.md).

## 1. What you need

- A VPS with Ubuntu 24.04, at least 2 GB RAM and 2 vCPU (for example DigitalOcean, Hetzner or Linode), and SSH access.
- A domain whose DNS `A` record (and `www`) points at the server's IP address.
- An SMTP account for order emails (Brevo, Mailgun, Amazon SES or your mail host).
- Optional but recommended: a Cloudflare R2 bucket for product pictures (see step 5).

## 2. Prepare the server (once)

```bash
# Docker Engine and the compose plugin (official instructions: https://docs.docker.com/engine/install/ubuntu/)
curl -fsSL https://get.docker.com | sh
sudo usermod -aG docker $USER        # log out and in again

# Firewall: SSH and web only
sudo ufw allow OpenSSH && sudo ufw allow 80 && sudo ufw allow 443 && sudo ufw enable

# The code (your personal GitHub repository)
git clone git@github.com:<you>/<repository>.git aachis
cd aachis/infrastructure/production
cp .env.example .env
nano .env                             # fill in every value; see the comments in the file
```

## 3. HTTPS certificate (Let's Encrypt)

Get the first certificate before starting Nginx, with certbot's own small web server:

```bash
sudo apt install -y certbot
sudo certbot certonly --standalone -d <domain> -d www.<domain> --email <your email> --agree-tos
```

Renewals: certbot's timer renews automatically, but Nginx now owns port 80, so switch renewals to the webroot
that Nginx serves, and reload Nginx after each renewal:

```bash
mkdir -p ~/aachis/infrastructure/production/certbot-www
sudo certbot certonly --webroot -w ~/aachis/infrastructure/production/certbot-www -d <domain> -d www.<domain> --force-renewal
echo 'docker compose -f /home/<user>/aachis/infrastructure/production/compose.yml exec web nginx -s reload' \
  | sudo tee /etc/letsencrypt/renewal-hooks/deploy/reload-nginx.sh && sudo chmod +x /etc/letsencrypt/renewal-hooks/deploy/reload-nginx.sh
```

Using Cloudflare in front instead? Create a Cloudflare *origin certificate*, save it as
`/etc/letsencrypt/live/<domain>/fullchain.pem` and `privkey.pem`, and set SSL mode to "Full (strict)".

## 4. First start

```bash
cd ~/aachis/infrastructure/production
docker compose up -d --build          # first build takes several minutes
docker compose ps                     # all services "healthy" / "running"
docker compose logs -f backend        # look for "Created initial admin account"
```

Then remove `INITIAL_ADMIN_EMAIL` and `INITIAL_ADMIN_PASSWORD` from `.env` and run `docker compose up -d backend`.
Open `https://<domain>/admin/`, sign in, and set up delivery areas, settings, categories and products.

The sample products are only added in the `dev` profile; production starts with an empty catalogue.

## 5. Pictures in Cloudflare R2

Without R2, uploaded pictures are kept in the `media` Docker volume on the server (and are not in the database
backup). To keep them safe in R2:

1. Cloudflare dashboard → R2 → create a bucket (e.g. `aachis-media`). Keep it private.
2. R2 → Manage API tokens → create a token with *Object Read & Write* for that bucket.
3. Put the bucket name, the S3 endpoint (`https://<account id>.r2.cloudflarestorage.com`), the access key id
   and secret in `.env`, then `docker compose up -d backend`.

The backend serves the pictures itself (`/api/v1/media/...`) with a one-year cache header, so the bucket never
needs to be public. Pictures uploaded before switching stay in the volume; upload them again, or copy the files
from the volume into the bucket with the same names.

## 6. Updating

```bash
cd ~/aachis && git pull
cd infrastructure/production && docker compose up -d --build
docker image prune -f
```

Database changes run automatically (Flyway) when the backend starts. Check GitHub Actions is green before pulling.

## 7. Backups and the restore test

- The `backup` service dumps the database every night (20:00 UTC = 01:30 Colombo) to
  `infrastructure/production/backups/` and keeps 14 days. It also makes one dump each time it starts.
- **Copy the dumps off the server.** A server failure takes local backups with it. Simplest: a daily `rclone copy`
  of the `backups` folder to the R2 bucket (in a separate `backups/` prefix) or to Google Drive, from a cron job.
- **Restore test, once a month** (and after any change to the database setup):

  ```bash
  cd ~/aachis/infrastructure/production
  ls backups/                                         # pick the newest
  sh scripts/restore.sh backups/aachis-<date>.dump --test
  ```

  It restores into a scratch database, prints how many orders and products it holds and the latest order time,
  then deletes the scratch database. Write the date and the numbers down. If it fails, fix backups first.
- **Real restore** (data loss on the live server): `sh scripts/restore.sh backups/aachis-<date>.dump --live`.
  It asks for confirmation, stops the backend while restoring, and starts it again.

## 8. Watching it

- `docker compose ps` shows each service's health; Docker restarts a service that stops (`restart: unless-stopped`).
- Logs: `docker compose logs --since 1h backend`. The backend writes JSON lines; every request carries the same
  `requestId` as Nginx's `X-Request-Id`, so one shopper's problem can be followed across the log.
- Health from the server itself: `docker compose exec backend bash -c 'exec 3<>/dev/tcp/127.0.0.1/8080; printf "GET /actuator/health HTTP/1.0\r\n\r\n" >&3; cat <&3'`.
- Uptime: add a free external monitor (UptimeRobot, Better Stack) for `https://<domain>/` and
  `https://<domain>/api/v1/categories`, alerting your phone or email.
- Disk: backups and logs are capped (14 days; 5 × 20 MB log files per service), but check `df -h` monthly.

## 9. Security checklist

- `.env` holds every secret and is never committed (`chmod 600 .env`).
- Sign-in, order placement and order lookups are rate limited twice: by Nginx per address and by the backend.
- The session cookie is `Secure`, `HttpOnly` and `SameSite=Lax` in production; CSRF protection is on.
- Uploads: JPEG/PNG only, 5 MB at most, re-encoded (metadata removed) and saved under random names.
- API documentation (`/swagger-ui.html`) is switched off in production; `/actuator` is not reachable from outside.
- Keep the server updated: `sudo apt update && sudo apt upgrade` monthly, and `docker compose pull` for the
  PostgreSQL and Nginx base images when rebuilding.
