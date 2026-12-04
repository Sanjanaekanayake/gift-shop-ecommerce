# Taking Aachi's live: a step-by-step guide for beginners

This guide takes you from "the code is on GitHub" to "customers can order at https://your-domain". It assumes
you have never rented a server before. Follow the steps in order; each one ends with a check so you know it worked
before moving on. Plan for **one or two evenings**, plus up to a day of waiting for DNS and email verification.

[DEPLOYMENT.md](DEPLOYMENT.md) is the short reference for later; this guide explains every step.

---

## 0. The big picture

```
 Customer's phone / browser
            │  https://your-domain
            ▼
 ┌───────────────── Your VPS (one Linux server) ─────────────────┐
 │  web (Nginx + HTTPS) ──► shop   (Angular, renders the pages)  │
 │        │            └──► backend (Spring Boot, the API)       │
 │        └── /admin/  ──► admin app files                       │
 │  database (PostgreSQL)   backup (nightly database copies)     │
 └───────────────────────────────────────────────────────────────┘
        │ emails                     │ pictures, backup copies
        ▼                            ▼
   Brevo (SMTP)              Cloudflare R2 (storage)
```

All five boxes on the server are **Docker containers** started by one file, `infrastructure/production/compose.yml`.
You don't install Java, Node or PostgreSQL on the server: Docker downloads and runs them.

### Accounts you will create

| Service | What for | Cost (check current prices) |
|---|---|---|
| Domain registrar | your address, e.g. `aachis.lk` or `aachis.com` | .com ≈ US$10–12/year; .lk from the LK Domain Registry |
| Cloudflare (free plan) | DNS for the domain, R2 storage | free; R2 free up to 10 GB |
| VPS provider (DigitalOcean, Vultr or Hetzner) | the server | ≈ US$12–25/month for 2 vCPU / 4 GB |
| Brevo (free plan) | sending order emails | free up to 300 emails/day |
| UptimeRobot (free plan) | tells you when the site is down | free |

Use your **personal** email and card for all of them, not the office ones.

### Checklist before you start

- [ ] GitHub Actions is green for the latest commit (repository → **Actions** tab → newest run has a green tick).
      This was checked for commit `4476141`: all jobs passed, including building the production images.
- [ ] You can open PowerShell on your laptop.
- [ ] You have about 2 hours and a phone nearby (for account verification codes).

---

## 1. Get a domain

**Option A, a `.com` (easiest):** create a free Cloudflare account at https://dash.cloudflare.com/sign-up, then
**Domain Registration → Register Domains**, search for the name and buy it. The domain is then already on
Cloudflare, so skip step 2's "move DNS" part.

**Option B, a `.lk`:** register at the LK Domain Registry (https://www.domains.lk). It needs local contact details
and can take a day or two. When it's active, you'll point it at Cloudflare in step 2.

✅ **Check:** you can see the domain in your registrar's dashboard.

---

## 2. Put the domain's DNS on Cloudflare

DNS is the phone book that turns `aachis.lk` into your server's IP address. Cloudflare's DNS is free and fast.

1. Cloudflare dashboard → **Add a domain** → type your domain → choose the **Free** plan.
2. Cloudflare shows two **nameservers** (like `ada.ns.cloudflare.com`). At your registrar (LK Domain Registry or
   other), replace the domain's nameservers with those two. (Not needed for Option A.)
3. Wait until Cloudflare emails you "your domain is now active" (minutes to 24 hours).

You will add the actual address records in step 6, after you have a server.

✅ **Check:** the domain shows **Active** in Cloudflare.

---

## 3. Make an SSH key on your laptop (your server "key")

You log in to the server with a key instead of a password. Make a **new, separate** key just for this server, so
your office keys are never touched.

Open **PowerShell** on your laptop:

```powershell
ssh-keygen -t ed25519 -f "$HOME\.ssh\id_ed25519_aachis_vps" -C "aachis-vps"
# Press Enter for no passphrase, or type one (safer; you'll type it when connecting).

Get-Content "$HOME\.ssh\id_ed25519_aachis_vps.pub"
# Copy the whole line it prints (starts with "ssh-ed25519"). This is the PUBLIC half: safe to paste into websites.
```

Never share the file without `.pub`. That is the private key.

✅ **Check:** both `id_ed25519_aachis_vps` and `id_ed25519_aachis_vps.pub` exist in `C:\Users\<you>\.ssh\`.

---

## 4. Rent the server (VPS)

Any of these works. Pick **Singapore** as the region: it's the closest to Sri Lanka, so pages load fast.

- **DigitalOcean**: Create → Droplets → Ubuntu **24.04 LTS** → Basic, Regular, **2 vCPU / 4 GB**.
- **Vultr**: Deploy → Cloud Compute → Singapore → Ubuntu 24.04 → 2 vCPU / 4 GB.
- **Hetzner**: Cloud → Singapore → Ubuntu 24.04 → a 2 vCPU / 4 GB type (cheapest, but billing needs ID checks).

While creating it:

1. Under **Authentication**, choose **SSH key** → **Add new** → paste the `.pub` line from step 3.
2. Name the server, for example `aachis-prod`.
3. Turn on the provider's **automatic backups** if it costs only a little (≈20% extra). It's a second safety net
   besides the database backups you will set up.

Why 4 GB? The first build of the shop needs a lot of memory. 2 GB works only with the swap file from step 5.

✅ **Check:** the dashboard shows the server **running** with a public **IPv4 address** (like `203.0.113.25`).
Write it down; this guide calls it `SERVER_IP`.

---

## 5. First login and preparing the server

### 5.1 Connect

Make connecting easy by adding a shortcut. In PowerShell:

```powershell
notepad "$HOME\.ssh\config"
```

Add these lines at the **end** of the file (don't change anything already in it), then save:

```
Host aachis-vps
    HostName SERVER_IP
    User root
    IdentityFile ~/.ssh/id_ed25519_aachis_vps
    IdentitiesOnly yes
```

Connect:

```powershell
ssh aachis-vps
```

Type `yes` the first time. You are now on the server: the prompt looks like `root@aachis-prod:~#`.
Everything in the grey boxes below runs **on the server** unless it says "laptop".

### 5.2 Create your own user (don't work as root)

Replace `sanjana` with any short lower-case name you like (and use it everywhere this guide says `sanjana`):

```bash
adduser sanjana                     # choose a password; you'll need it for sudo. Other questions: just press Enter
usermod -aG sudo sanjana
mkdir -p /home/sanjana/.ssh && cp ~/.ssh/authorized_keys /home/sanjana/.ssh/
chown -R sanjana:sanjana /home/sanjana/.ssh && chmod 700 /home/sanjana/.ssh
exit
```

On the **laptop**, change `User root` to `User sanjana` in `~/.ssh/config`, then `ssh aachis-vps` again.

### 5.3 Updates, firewall, swap, Docker

```bash
sudo apt update && sudo apt upgrade -y
sudo apt install -y unattended-upgrades && sudo dpkg-reconfigure -f noninteractive unattended-upgrades   # security updates by themselves

# Firewall: only SSH, HTTP and HTTPS may come in
sudo ufw allow OpenSSH && sudo ufw allow 80 && sudo ufw allow 443
sudo ufw enable                     # answer y
sudo ufw status                     # shows the three rules

# Swap: extra emergency memory, so builds never run out
sudo fallocate -l 4G /swapfile && sudo chmod 600 /swapfile && sudo mkswap /swapfile && sudo swapon /swapfile
echo '/swapfile none swap sw 0 0' | sudo tee -a /etc/fstab

# Server clock in UTC (the app converts to Colombo time itself)
sudo timedatectl set-timezone UTC

# Docker (official install script) and permission to use it without sudo
curl -fsSL https://get.docker.com | sudo sh
sudo usermod -aG docker sanjana
exit
```

Log in again (`ssh aachis-vps`) so the Docker permission takes effect.

### 5.4 Turn off password logins (only your key can get in)

```bash
sudo sed -i 's/^#\?PasswordAuthentication.*/PasswordAuthentication no/; s/^#\?PermitRootLogin.*/PermitRootLogin no/' /etc/ssh/sshd_config
# Some providers' Ubuntu images switch passwords back on in an extra file; switch them off there too.
sudo sed -i 's/^PasswordAuthentication.*/PasswordAuthentication no/' /etc/ssh/sshd_config.d/*.conf 2>/dev/null
sudo systemctl restart ssh
sudo sshd -T | grep -E '^(passwordauthentication|permitrootlogin)'   # both should say "no"
```

Keep this window open and, in a **second** PowerShell window, check `ssh aachis-vps` still works before closing
the first.

✅ **Check:** `docker run --rm hello-world` prints "Hello from Docker!", and `free -h` shows Swap 4.0Gi.

---

## 6. Point the domain at the server

Cloudflare → your domain → **DNS → Records → Add record**, twice:

| Type | Name | IPv4 address | Proxy status |
|---|---|---|---|
| A | `@` (the domain itself) | SERVER_IP | **DNS only** (grey cloud) |
| A | `www` | SERVER_IP | **DNS only** (grey cloud) |

Keep the cloud **grey** (DNS only). The server gets its own HTTPS certificate from Let's Encrypt (step 10), and
that is simplest without Cloudflare's proxy in between. You can switch the proxy on later (see "Later" at the end).

✅ **Check** (laptop PowerShell): `Resolve-DnsName your-domain` shows SERVER_IP. It can take a few minutes.

---

## 7. Email: Brevo

Order confirmations and status emails go out through an email service, so they don't land in spam.

1. Sign up at https://www.brevo.com (free plan).
2. **Senders, Domains & Dedicated IPs → Domains → Add a domain** → your domain. Brevo shows DNS records
   (a TXT "brevo-code", DKIM records, and a DMARC suggestion).
3. In Cloudflare → DNS → Records, add each record **exactly** as Brevo shows (type, name, value). Grey cloud.
4. Back in Brevo, click **Verify**. It can take up to a few hours.
5. **Senders → Add a sender**: `orders@your-domain`, name `Aachi's`.
6. **SMTP & API → SMTP** tab → **Generate a new SMTP key**. Write down:
   - SMTP server: `smtp-relay.brevo.com`, port `587`
   - Login (looks like `xxxx@smtp-brevo.com`)
   - The SMTP key (shown once; this is the password)

Customers' replies go to the sender address; to receive mail at `orders@your-domain`, set up Cloudflare
**Email → Email Routing** to forward it to your personal inbox (free).

✅ **Check:** Brevo shows the domain as **Authenticated** (green).

---

## 8. Pictures and backup copies: Cloudflare R2

Product pictures should not live only on the server's disk, and nightly database backups should have a copy
somewhere else. R2 is Cloudflare's storage; 10 GB is free.

1. Cloudflare dashboard → **R2 Object Storage** → enable it (it asks for a card even on the free tier).
2. **Create bucket** `aachis-media` (location: Automatic). Create a second bucket `aachis-backups`.
   Keep both **private** (the default).
3. **R2 → Manage API tokens → Create API token**:
   - Permissions: **Object Read & Write**
   - Specify buckets: `aachis-media` and `aachis-backups`
   - Create, then write down the **Access Key ID**, the **Secret Access Key** (shown once) and the
     **S3 endpoint** (`https://<account id>.r2.cloudflarestorage.com`).

✅ **Check:** both buckets are listed, and you have the four values written down.

---

## 9. Put the code on the server and fill in the settings

```bash
cd ~
git clone https://github.com/Sanjanaekanayake/gift-shop-ecommerce.git aachis
cd ~/aachis/infrastructure/production
cp .env.example .env
chmod 600 .env                      # only you can read it

# Make two long random secrets and print them; copy them into .env next
openssl rand -hex 24                # for DB_PASSWORD
openssl rand -hex 32                # for ORDER_TRACKING_SECRET

nano .env
```

(If the repository is private, cloning asks for a GitHub username and a *personal access token* instead of
a password: GitHub → Settings → Developer settings → Fine-grained tokens → read-only access to this repository.)

In `nano`, fill in every line (arrow keys to move, **Ctrl+O** Enter to save, **Ctrl+X** to quit):

| Setting | What to put |
|---|---|
| `SHOP_DOMAIN` | `your-domain` (no `https://`, no `www`) |
| `DB_PASSWORD` | the first random value |
| `ORDER_TRACKING_SECRET` | the second random value. **Never change it later**: it would break links in emails already sent |
| `MAIL_HOST` / `MAIL_PORT` | `smtp-relay.brevo.com` / `587` |
| `MAIL_USERNAME` / `MAIL_PASSWORD` | Brevo SMTP login / SMTP key |
| `MAIL_FROM` | `Aachi's <orders@your-domain>` (the sender you verified) |
| `SHOP_INBOX` | your personal email, to get a "New order" email for every order |
| `R2_BUCKET` | `aachis-media` |
| `R2_ENDPOINT`, `R2_ACCESS_KEY_ID`, `R2_SECRET_ACCESS_KEY` | from step 8 |
| `INITIAL_ADMIN_EMAIL` / `INITIAL_ADMIN_PASSWORD` | your admin login (password at least 12 characters) |
| `INITIAL_ADMIN_FIRST_NAME` | your first name |

Keep a copy of the finished `.env` in a password manager (Bitwarden, 1Password…). Never commit it to Git
(`.gitignore` already blocks it) and never paste it into chats.

✅ **Check:** `grep -c '=$' .env` prints a small number: only optional lines may still be empty.

---

## 10. HTTPS certificate (Let's Encrypt, free)

```bash
sudo apt install -y certbot
sudo certbot certonly --standalone -d your-domain -d www.your-domain --email you@example.com --agree-tos --no-eff-email
```

You get a "Successfully received certificate" message. Certificates last 90 days and certbot renews them
automatically. Because Nginx will soon use port 80, switch renewals to Nginx's folder now:

```bash
mkdir -p ~/aachis/infrastructure/production/certbot-www
sudo sed -i 's/^authenticator = standalone/authenticator = webroot/' /etc/letsencrypt/renewal/your-domain.conf
echo "webroot_path = /home/sanjana/aachis/infrastructure/production/certbot-www," | sudo tee -a /etc/letsencrypt/renewal/your-domain.conf
printf '#!/bin/sh\ndocker compose -f /home/sanjana/aachis/infrastructure/production/compose.yml exec -T web nginx -s reload\n' \
  | sudo tee /etc/letsencrypt/renewal-hooks/deploy/reload-nginx.sh
sudo chmod +x /etc/letsencrypt/renewal-hooks/deploy/reload-nginx.sh
```

✅ **Check:** `sudo ls /etc/letsencrypt/live/your-domain/` lists `fullchain.pem` and `privkey.pem`.
(You'll test renewal in step 11.)

---

## 11. Start everything

```bash
cd ~/aachis/infrastructure/production
docker compose up -d --build        # first time: 10–20 minutes (downloads and builds everything)
docker compose ps                   # wait until backend shows "healthy" and the others "running"
docker compose logs backend | grep -i "initial admin"    # → "Created initial admin account"
```

Now **remove the admin password** from the server: open `.env`, delete the values after
`INITIAL_ADMIN_EMAIL=` and `INITIAL_ADMIN_PASSWORD=`, save, and run:

```bash
docker compose up -d backend
sudo certbot renew --dry-run        # → "Congratulations, all simulated renewals succeeded"
```

✅ **Check:**

- `https://your-domain` shows the shop with a padlock (an empty catalogue for now).
- `https://your-domain/admin/` shows the sign-in page, and you can sign in.
- `http://your-domain` (no s) redirects to https.

If something is wrong, see **Troubleshooting** at the end.

---

## 12. Set up the shop in the admin

In `https://your-domain/admin/`:

1. **Settings**: gift-wrap fee, free-delivery amount, order cut-off time (default 2 pm), and the most orders per
   time window (0 = no limit).
2. **Delivery**: check the 18 areas and fees (Colombo 1–15, Dehiwala, Nugegoda, Rajagiriya at Rs. 400 / 500).
   Edit, add or switch off areas. Add the poya days and holidays you won't deliver on.
3. **Categories** and **Occasions**: they come pre-filled. Add pictures, edit names, reorder.
4. **Products**: add the real products with photos, prices, stock, categories and occasions. Set the status to
   **In the shop** when ready. Mark a few as **featured** for the home page.
5. **Banners**: optionally, a hero banner for the top of the home page (otherwise the built-in welcome shows).

✅ **Check:** the products appear on the shop's home page, category pages and search.

---

## 13. Test like a customer (before telling anyone)

Use your own phone, on mobile data (not Wi-Fi), to see what customers see:

1. Search, open a product, **Add to bag**, open the bag, **Checkout**.
2. Fill it in with **your own** email and phone, choose an area, date and time, gift wrap and a message.
3. **Place order**. You should see "Thank you!" and get two emails within a minute: the confirmation (to you as
   the customer) and "New order" (to `SHOP_INBOX`). Check the spam folder too.
4. In the admin → **Orders**: open it, **Confirm order**. You get an "order is confirmed" email.
5. Click the link in the confirmation email: the timeline shows "Order confirmed".
6. Try **Track an order** on the shop with the order number and your phone number.
7. **Cancel order** with the reason "Test order". The stock goes back (check the product's stock history).

Also try the packing slip (**Packing slip** button → Print) on the printer you'll use.

✅ **Check:** every step worked and every email arrived. If emails don't arrive, see Troubleshooting.

---

## 14. Copy backups off the server (once, 10 minutes)

The server makes a database backup every night at 01:30 Colombo time in `infrastructure/production/backups/`
(14 days are kept). If the server itself is lost, those copies go with it, so send them to R2 too:

```bash
sudo apt install -y rclone
rclone config create r2 s3 provider=Cloudflare env_auth=false \
  access_key_id=YOUR_R2_ACCESS_KEY_ID secret_access_key=YOUR_R2_SECRET_ACCESS_KEY \
  endpoint=https://YOUR_ACCOUNT_ID.r2.cloudflarestorage.com acl=private
rclone copy ~/aachis/infrastructure/production/backups r2:aachis-backups   # first copy by hand
rclone ls r2:aachis-backups                                                 # lists the .dump file(s)

# Every night at 02:30 Colombo (21:00 UTC), after the backup is made:
( crontab -l 2>/dev/null; echo '0 21 * * * rclone copy /home/sanjana/aachis/infrastructure/production/backups r2:aachis-backups --max-age 48h' ) | crontab -
```

In Cloudflare → R2 → `aachis-backups` → **Settings → Object lifecycle rules**, add a rule to delete objects
older than 60 days, so storage stays small.

### The monthly restore test (put a reminder in your phone)

A backup only counts if it can be restored. Once a month:

```bash
cd ~/aachis/infrastructure/production
ls backups/                                         # pick the newest file
sh scripts/restore.sh backups/aachis-YYYYMMDD-HHMM.dump --test
```

It restores into a temporary database, prints the number of orders and products and the latest order time,
then removes the temporary database. Check the numbers look right and write down the date.

✅ **Check:** `rclone ls r2:aachis-backups` shows a dump, and the restore test prints sensible numbers.

---

## 15. Know when it's down: UptimeRobot

1. Sign up at https://uptimerobot.com (free).
2. **Add New Monitor** → HTTP(s) → URL `https://your-domain` → every 5 minutes.
3. Add a second one for `https://your-domain/api/v1/categories` (the backend).
4. Alert contacts: your email, and the mobile app for push notifications.

✅ **Check:** both monitors show **Up**.

---

## 16. Making changes later: laptop → GitHub → server

How to change the code and get it onto the live site:

**On the laptop** (PowerShell, in `C:\dev\aachis`, after loading the project environment as in the README):

```powershell
git status                          # what changed
git add -A
git commit -m "Short description of the change"
git push origin main                # goes to your personal GitHub (the github-personal SSH key)
```

Then open the repository on GitHub → **Actions** and wait for the green tick (about 10 minutes). Don't deploy a
red build.

**On the server:**

```bash
ssh aachis-vps
cd ~/aachis && git pull
cd infrastructure/production && docker compose up -d --build
docker compose ps                   # all healthy again
docker image prune -f               # tidy away old images
```

Database changes (new Flyway migrations) apply automatically when the backend restarts. The site is unavailable
for about a minute while the backend restarts, so deploy in a quiet hour.

**Rolling back** if an update goes wrong: `git log --oneline -5`, then `git checkout <previous commit id>` and
`docker compose up -d --build`. Return to normal later with `git checkout main`. (If the bad update included a
database migration, ask for help before rolling back, or restore last night's backup.)

---

## 17. Troubleshooting

| What you see | Likely cause → what to do |
|---|---|
| `docker compose up` stops with "set DB_PASSWORD in .env" (or another name) | That line in `.env` is empty. Fill it in. |
| Build fails with "Killed" or "JavaScript heap out of memory" | Not enough memory. Check swap (`free -h`) from step 5.3, or pick a 4 GB server. |
| `backend` never becomes healthy | `docker compose logs --tail 100 backend`. Wrong database password: if you changed `DB_PASSWORD` after the first start, the database still has the old one (fix it in `.env`, or ask for help). |
| Browser says "connection refused" | `docker compose ps`: is `web` running? `sudo ufw status`: are 80/443 allowed? Does DNS (step 6) point to the right IP? |
| `web` keeps restarting | `docker compose logs web`. Usually the certificate path: the domain in `.env` must match the one in `/etc/letsencrypt/live/`. |
| The shop shows "Invalid host" or HTTP 400 | `SHOP_DOMAIN` in `.env` doesn't match the address you typed. |
| No emails | `docker compose logs backend \| grep -i mail`. Check the Brevo SMTP login/key and that `MAIL_FROM` is a verified sender. Failed emails are retried every 5 minutes once fixed. |
| Emails go to spam | Brevo domain not authenticated yet (step 7), or the DMARC record is missing. |
| "Too many attempts" when signing in | 5 wrong passwords lock that email for 15 minutes. Wait. |
| Forgot the admin password | In `.env` set `INITIAL_ADMIN_EMAIL` (your admin email), a new `INITIAL_ADMIN_PASSWORD` and `INITIAL_ADMIN_RESET_PASSWORD=true`; run `docker compose up -d backend`; sign in; then empty the first two, set the third back to `false` and run `docker compose up -d backend` again. |
| Disk full | `df -h`; `docker system df`; `docker image prune -a -f` removes unused images. |

The most useful command: `docker compose logs --tail 200 <service>` (service = `web`, `shop`, `backend`,
`database` or `backup`).

---

## 18. Go-live checklist

- [ ] HTTPS works on `https://your-domain` and `www` redirects to it
- [ ] Admin signs in; the `INITIAL_ADMIN_*` values are removed from `.env`
- [ ] Real products, prices, stock and photos are in; test products are archived
- [ ] Delivery areas, fees, cut-off time and closed days are right
- [ ] A test order went through every step, all emails arrived, and the test order is cancelled
- [ ] Backups: tonight's dump exists, it was copied to R2, and a restore test passed
- [ ] UptimeRobot monitors are up
- [ ] `.env` is saved in a password manager
- [ ] Reminders in your calendar: monthly restore test, monthly `sudo apt upgrade`

---

## Later (optional)

- **Cloudflare proxy (orange cloud):** hides the server's IP and caches pages (the shop already sends the right
  cache headers). Before turning it on, set Cloudflare **SSL/TLS → Full (strict)**. Test that
  `sudo certbot renew --dry-run` still passes; if it doesn't, switch the records back to grey.
- **A second admin user**, **PayHere card payments**, **SMS notifications**: plan stage 10, after cash-on-delivery
  orders run smoothly.
