# Sadaqaye Jariyah — Backend

Node.js + Express + PostgreSQL (via Drizzle ORM) API for the Sadaqaye Jariyah
Android app: authentication, the Zikr-counting competition feature (join, submit,
leaderboard, corrections, announcements), and admin user management.

The authoritative contract for every endpoint, data model field, and business
rule is [`../docs/BACKEND_API_SPEC.md`](../docs/BACKEND_API_SPEC.md). This
README is about running/deploying the implementation of that spec; if the two
ever disagree, the spec wins and this code has a bug.

## v1 scope (explicit decision, not an oversight)

Server-authoritative: **auth/users, competitions, admin user management,
blog, admin alerts (popup broadcasts), image uploads (Cloudflare R2), and
push notifications (device tokens + notification history + FCM delivery)**.
Donations, app config, zikr/tasbih counters, and prayer times stay
local-only on-device — they were never part of the "multi-device
competition/blog/alerts/notifications" requirement that motivated building
a backend at all. See the spec's "Scope for v1" section for the full,
current list — this file is a summary, that one is authoritative.

## Stack

Express, PostgreSQL, Drizzle ORM (`drizzle-orm/postgres-js` client + `postgres`
driver, `drizzle-kit` for authoring migrations), bcryptjs (cost factor 12) for
password hashing, jsonwebtoken for access tokens, zod for request validation,
express-rate-limit, helmet, cors, Docker + Docker Compose.

(Note: the implementation uses `bcryptjs`, a pure-JS bcrypt, instead of the
native `bcrypt` package. Functionally identical cost-factor-12 bcrypt hashing
— the swap was made only to drop a transitive `node-pre-gyp`/`tar` dependency
chain that `npm audit` flags as critical, and to avoid needing a C++ toolchain
in the Docker build.)

## How the known bugs are fixed (read this before touching auth or submissions)

The spec exists because a security/correctness audit of the original
local-only app found specific bugs. Each one is fixed *structurally* here,
not just avoided by convention — see the spec's "Why these design choices"
section for the full list. Pointers into this codebase:

| Bug | Where it's fixed |
|---|---|
| Reset code shown to whoever requested it | `src/routes/auth.routes.js` (`/password-reset/request` never puts the code in the response); only readable via `src/routes/admin.routes.js` `/users/:id/reset-codes` |
| Passwordless login | `src/schemas/auth.schemas.js` (`password` required, min 8 chars) — there is no code path that creates a user without a password |
| Admin authorization was UI-only | `src/middleware/auth.js` `requireAdmin`, which checks `req.user.role` freshly loaded from the DB every request, never a client-supplied field |
| Hardcoded demo admin | `src/bootstrapAdmin.js` — the only admin-creation path, gated on "zero admins exist," not on env-var presence |
| Blocked users kept access | `src/middleware/auth.js` `requireNotBlocked`, mounted on every authenticated router, not just at login |
| Race condition on daily submissions | DB `UNIQUE(competition_id, user_id, epoch_day)` (see migration) + `src/lib/submissionService.js` using a single Drizzle `insert(...).onConflictDoUpdate(...)` (`INSERT ... ON CONFLICT DO UPDATE`) for `'unlimited'`, or a plain `insert` relying on the same constraint for `'once'` — never check-then-insert |
| Banned users could submit/appear on leaderboard | `acceptSubmission()` in `src/lib/submissionService.js`; leaderboard query in `src/routes/competitions.routes.js` filters to non-banned participants before aggregating |
| Submissions accepted after competition ended | `src/lib/competitionState.js` `computeCompetitionState()` — the single function imported by both submission gating and every place the API reports `state` |
| Corrections misapplied to "today" | `src/routes/competitions.routes.js` correction-approval handler applies the delta to `correction.targetEpochDay`, never `new Date()` |
| No audit trail on score overrides | Every write to a submission's `count` via `/admin/.../adjust` or a correction approval happens inside a transaction that also inserts a `submission_audit_log` row |
| Timezone-dependent daily boundaries | `src/lib/epochDay.js` — `epoch_day` is always `floor(server_utc_ms / 86400000)`, computed server-side; client-supplied "local day" values are accepted only as an optional debug hint, never trusted |

## Repository layout

```
backend/
  drizzle.config.js        drizzle-kit config (used only for `npm run db:generate` / `db:studio`)
  drizzle/
    *.sql                   Checked-in SQL migrations (never edited after being applied anywhere)
    meta/                    drizzle-kit's migration journal/snapshots
  src/
    app.js                  Express app assembly (middleware, routes, error handler)
    server.js                Process entrypoint: bootstraps admin, then listens
    bootstrapAdmin.js         The one-time, DB-state-gated admin creation logic
    config/env.js              Fail-fast env var loading — no default secrets, ever
    db/
      schema.js                 Drizzle schema (source of truth for the DB shape — tables, enums, FKs, CHECK constraints)
      migrate.js                 Production migration runner (drizzle-orm's postgres-js migrator; run via `npm run db:migrate`, and on every container start — see Dockerfile)
    lib/                        Framework-agnostic core logic (see below); `lib/db.js` is the shared Drizzle client singleton
    middleware/                  requireAuth, requireAdmin, requireNotBlocked, rate limiters, error handler, zod validators
    routes/                       auth, admin, competitions, sync, blog, alerts, uploads, deviceTokens, notifications
    schemas/                       zod request schemas, one file per route group
    __tests__/                      Jest + Supertest, against a real Postgres
```

Notable files in `lib/`:
- `db.js` — the shared Drizzle client singleton (`drizzle-orm/postgres-js` + a pooled `postgres` connection), analogous to the old shared PrismaClient instance.
- `competitionState.js` — `computeCompetitionState()`, the single source of truth described above.
- `submissionService.js` — `acceptSubmission()`, shared by the interactive submit endpoint and the offline batch-sync endpoint, so they can never diverge on what's valid.
- `epochDay.js` — server-side, UTC-anchored day computation.
- `tokens.js` — JWT signing, opaque refresh-token generation/hashing, reset-code generation.
- `errors.js` — `AppError` + factory functions, so every error path produces the spec's `{error:{code,message}}` shape.
- `alertState.js` — `computeAlertState()`, the alert-eligibility single source of truth, analogous to `competitionState.js`.
- `uploads.js` — Cloudflare R2 client (`@aws-sdk/client-s3`), magic-byte image validation, and `deleteUploadedImage()` cleanup.
- `push.js` — Firebase Admin SDK (FCM) send wrapper; no-ops with a logged warning if `FIREBASE_SERVICE_ACCOUNT_BASE64` isn't set.
- `notifications.js` — shared `notifyUser`/`notifyUsers`/`notifyAll` helpers used by every notification trigger point.

## Running locally (no Docker)

Requires Node 20+ and a local Postgres.

```bash
cd backend
npm install
cp .env.example .env
# edit .env: at minimum set DATABASE_URL to a Postgres you have running,
# and generate a JWT_SECRET (see command below)
npm run db:migrate
npm run dev
```

## Running tests

Tests run against a **real Postgres**, not a mock — several of them
(concurrency, constraint behavior) only mean something against real
Postgres semantics.

```bash
# Start a disposable Postgres for testing:
docker run -d --name sadaqaye_pg_test \
  -e POSTGRES_USER=sadaqaye -e POSTGRES_PASSWORD=devpassword \
  -e POSTGRES_DB=sadaqaye_jariyah_test \
  -p 127.0.0.1:5544:5432 postgres:16-alpine

cd backend
npm install
DATABASE_URL="postgresql://sadaqaye:devpassword@127.0.0.1:5544/sadaqaye_jariyah_test?schema=public" \
  npm run db:migrate

npm test
```

`npm test` runs `jest --runInBand` — intentionally serial, because every test
file shares one Postgres database and truncates tables between tests;
running test files in parallel against the same DB causes cross-file
interference (this was verified while building this suite — running `jest`
without `--runInBand` produces spurious unique-constraint and FK failures
from concurrent test files, not real bugs).

What the suite specifically proves (not just exercises):
- Two concurrent submissions for the same user/competition/day converge to
  exactly one row with the last value — never two rows, never a silently
  lost update.
- A banned participant's submission is rejected (`403 USER_BANNED`), and a
  participant banned *after* submitting disappears from the leaderboard.
- A submission after `end_date` (no grace configured) is rejected
  (`409 COMPETITION_NOT_LIVE`); one within an explicit
  `allow_late_submissions` grace window is accepted.
- Approving a correction with `target_epoch_day` different from today
  modifies that day's row (and only that day's row) — a same-day
  "today" row seeded in the same test is asserted untouched — and writes
  a `submission_audit_log` row.
- `POST /api/auth/password-reset/request` never contains the code anywhere
  in its response body, for both existing and non-existing phone numbers;
  the code is only ever retrievable via the admin-only endpoint.
- A non-admin calling an admin route gets `403 FORBIDDEN`; an unauthenticated
  request gets `401`, not a role check at all.
- A user blocked mid-session is locked out on their very next request with
  the same still-unexpired access token — no requirement to log out first.
- Submitting a `role` field in a profile update is silently ignored (there is
  no privilege-escalation path via any user-writable field).

Run `npm test` yourself for the current pass count (was 31/31 at the point this paragraph was
first written, before blog/alerts/notifications were added — deliberately not hardcoding a
number here again, since it'll only go stale the next time a feature adds more tests; all suites
should always be green on `main`).

## Deploying to a fresh Ubuntu VPS

This assumes a fresh Ubuntu 22.04/24.04 VPS you can SSH into, and a domain
name (e.g. `api.yourdomain.com`) with an A record already pointed at the
VPS's IP. Comfortable with a terminal, never run a Dockerized Node service
before — this walks through everything.

### 1. Install Docker + Docker Compose

```bash
ssh youruser@your.vps.ip

curl -fsSL https://get.docker.com | sudo sh
sudo usermod -aG docker $USER
# Log out and back in for the group change to take effect:
exit
ssh youruser@your.vps.ip

docker --version
docker compose version
```

(`get.docker.com` installs the Docker Compose v2 plugin automatically, so
`docker compose` — no hyphen — is the command you want, not the old
standalone `docker-compose`.)

### 2. Get `docker-compose.yml` and `.env` onto the server

The image (`alamgirh/sadaqaye-jariyah-android-app-backend`) is built and
pushed from your own machine, not on the VPS — the VPS never needs the
source code at all, only these two files. Build + push locally:

```bash
# The VPS is amd64; if you're building on Apple Silicon (arm64), buildx
# --push is required — a plain `docker build` produces an arm64 image
# that won't run on the VPS.
docker buildx build --platform linux/amd64 \
  -t alamgirh/sadaqaye-jariyah-android-app-backend:latest \
  --push ./backend
```

Then, from your own machine:

```bash
scp backend/docker-compose.yml backend/.env.example youruser@your.vps.ip:~/sadaqaye-jariyah-backend/
```

### 3. Create and fill in `.env`

```bash
ssh youruser@your.vps.ip
mkdir -p ~/sadaqaye-jariyah-backend && cd ~/sadaqaye-jariyah-backend
cp .env.example .env
```

Generate a strong JWT secret and drop it straight into `.env`:

```bash
openssl rand -base64 48
```

Edit `.env` (`nano .env`) and set, at minimum:
- `JWT_SECRET` — the value you just generated
- `POSTGRES_PASSWORD` and the matching password inside `DATABASE_URL`
- `ADMIN_BOOTSTRAP_PHONE` / `ADMIN_BOOTSTRAP_PASSWORD` — a real phone number
  your team controls and a strong, unique password. This creates your one
  and only initial admin account on first boot; you do not need to remove
  these variables afterward (see "How the known bugs are fixed" above).
- `CORS_ORIGIN` — leave as `*` for a mobile-only client with no browser
  callers, or restrict it if you ever add a web dashboard.
- `APP_HOST_PORT` — optional, defaults to `3000`. If this VPS already runs
  another container on `3000`, set this to a free port instead; Nginx's
  `proxy_pass` in step 6 just needs to point at whichever port you pick.
- `R2_ACCOUNT_ID` / `R2_ACCESS_KEY_ID` / `R2_SECRET_ACCESS_KEY` / `R2_BUCKET_NAME` /
  `R2_PUBLIC_URL` — needed for image uploads (alert popups today). Set up a bucket first:
  1. Cloudflare dashboard → R2 Object Storage → **Create bucket**. Any name/region is fine.
  2. Bucket → **Settings** → note the **S3 API** endpoint's account ID (the
     `<account-id>` in `https://<account-id>.r2.cloudflarestorage.com`) → that's `R2_ACCOUNT_ID`.
  3. Bucket → **Settings** → **Public access** → enable it, either via the
     bucket's `r2.dev` URL (fine for testing) or a custom domain you control
     (recommended for production) → that base URL is `R2_PUBLIC_URL` (no trailing slash).
  4. R2 → **Manage API Tokens** → **Create API Token** → scope it to *this one
     bucket*, **Object Read & Write** permission only → the resulting key
     pair is `R2_ACCESS_KEY_ID` / `R2_SECRET_ACCESS_KEY`. Treat the secret
     like a password — it's shown only once.
  The server boots fine without these set; only image uploads need them, and
  fail with a clear error (not a silent no-op) if they're missing.
- `FIREBASE_SERVICE_ACCOUNT_BASE64` — needed for push notifications (new competitions, new
  blog posts, correction decisions, score adjustments, alerts, competition announcements). Set
  up a Firebase project first:
  1. [Firebase console](https://console.firebase.google.com) → **Add project** (or reuse one
     if your team already has one for other purposes).
  2. Add an Android app to it with package name **`com.sadaqayejariyah.app`** (must match the
     Android app's `applicationId` exactly) — this is also where you download the
     `google-services.json` the *Android* app needs (see the Android app's own setup notes;
     that file has nothing to do with this backend).
  3. Project Settings (gear icon) → **Service Accounts** tab → **Generate new private key** →
     downloads a JSON file. Treat it like a password.
  4. Base64-encode it onto a single line and paste the result as
     `FIREBASE_SERVICE_ACCOUNT_BASE64` in `.env`:
     ```bash
     base64 -i service-account.json | tr -d '\n'   # macOS
     base64 -w0 service-account.json               # Linux
     ```
  The server boots fine without this set, and the whole notification system still works —
  notifications are recorded and the in-app Notification Center is fully functional — only the
  actual push send is skipped (with a logged warning) until it's configured. Safe to deploy
  first and add real push later without anything else changing.

### 4. Start it

```bash
docker compose pull
docker compose up -d
```

`pull` fetches `alamgirh/sadaqaye-jariyah-android-app-backend:latest` from
Docker Hub (no local build happens on the VPS). Compose then starts
Postgres, waits for its healthcheck to pass, then starts the app — which
itself runs `node src/db/migrate.js` (drizzle-orm's own postgres-js
migrator) before listening, so the schema is always in sync with whatever
image tag you deployed.

Every container/volume/network name is prefixed
`sadaqaye-jariyah-android-*` on purpose, so they're unambiguous in `docker
ps`/`docker volume ls`/`docker network ls` on a VPS running other projects
too.

### 5. Verify it's running

```bash
docker compose ps
# both sadaqaye-jariyah-android-db and sadaqaye-jariyah-android-app should show as healthy

docker compose logs sadaqaye-jariyah-android-app --tail=50
# look for: "Bootstrapped initial admin user." (only on first boot) and
# "Sadaqaye Jariyah backend listening"

curl http://127.0.0.1:${APP_HOST_PORT:-3000}/health
# {"status":"ok","time":"..."}
```

The app container only binds to `127.0.0.1` on the host (see
`docker-compose.yml`) — it is not directly reachable from the internet yet.
That's intentional; Nginx is the public-facing edge, next.

### 6. Set up Nginx as a reverse proxy

```bash
sudo apt update
sudo apt install -y nginx
```

Create `/etc/nginx/sites-available/sadaqaye-api`:

```nginx
server {
    listen 80;
    server_name api.yourdomain.com;

    client_max_body_size 2m;

    location / {
        # Match this to APP_HOST_PORT in .env if you changed it from the 3000 default.
        proxy_pass http://127.0.0.1:3000;
        proxy_http_version 1.1;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
    }
}
```

Enable it:

```bash
sudo ln -s /etc/nginx/sites-available/sadaqaye-api /etc/nginx/sites-enabled/
sudo nginx -t
sudo systemctl reload nginx
```

At this point `http://api.yourdomain.com/health` should work from anywhere.

### 7. Get a Let's Encrypt certificate

```bash
sudo apt install -y certbot python3-certbot-nginx
sudo certbot --nginx -d api.yourdomain.com
```

Certbot edits the Nginx config in place to add the `listen 443 ssl;` block
and the certificate paths, and sets up automatic HTTP→HTTPS redirect. It
also installs a systemd timer for automatic renewal — no cron job needed.
Verify renewal works without actually renewing:

```bash
sudo certbot renew --dry-run
```

The app never needs to know about TLS at all — Nginx terminates it and
proxies plain HTTP to the app container on `127.0.0.1:3000`.

### 8. Point the Android app at it

Give the Android team `https://api.yourdomain.com` as the API base URL.

### Updating a deployed instance

Build and push the new image from your own machine (same cross-build note
as step 2 applies if you're on Apple Silicon):

```bash
docker buildx build --platform linux/amd64 \
  -t alamgirh/sadaqaye-jariyah-android-app-backend:latest \
  --push ./backend
```

Then, on the VPS:

```bash
cd ~/sadaqaye-jariyah-backend
docker compose pull
docker compose up -d
```

The app's start command always runs `node src/db/migrate.js` before
listening, so any new migrations baked into the image are applied
automatically and safely (it's a no-op if there's nothing new). If you need
to run it by hand against the production DB for any reason (e.g. after a
hotfix, without restarting the app):

```bash
docker compose exec sadaqaye-jariyah-android-app node src/db/migrate.js
```

Prefer a version tag over floating `:latest` once this is live with real
users (e.g. `:v1.2.0`) — `docker compose pull` re-pulling a moved `:latest`
tag on every deploy is fine for solo iteration, but a tag makes it obvious
exactly which image is running and gives you something to roll back to
(`docker compose up -d` after editing the tag in `docker-compose.yml`, or
overriding via an `IMAGE_TAG` env var if you want that pattern).

### Backing up the database

Postgres data lives in the named Docker volume
`sadaqaye-jariyah-android-pgdata` (defined in `docker-compose.yml`), which
survives `docker compose down` (but not `docker compose down -v` — the
`-v` flag deletes volumes, so never run that in production without a fresh
backup in hand). A simple logical backup:

```bash
docker compose exec sadaqaye-jariyah-android-db pg_dump -U sadaqaye sadaqaye_jariyah > backup-$(date +%F).sql
```

## Environment variables

See `.env.example` for the full, commented list. The two that matter most:

- `JWT_SECRET` — **no default, ever.** The app refuses to start without it
  (and refuses a value under 32 characters). Generate with
  `openssl rand -base64 48`. Never reuse across environments; rotating it
  invalidates every currently-issued access token (refresh tokens, being
  opaque random strings rather than JWTs, are unaffected).
- `DATABASE_URL` — also no default. Points at Postgres.

## Judgment calls made beyond the literal spec text

The spec is explicit about almost everything, but a few things were left to
implementation judgment. Each is called out in a code comment at the
decision site as well:

1. **Draft-competition visibility**: non-admins never see `admin_state:
   'draft'` competitions in list/detail/join/leaderboard — they 404 as if
   the competition doesn't exist. (`src/routes/competitions.routes.js`,
   `visibleToRole()`.)
2. **`daily_submission_limit` ('once' vs 'unlimited')**: resolved and
   server-enforced in `src/lib/submissionService.js`'s `acceptSubmission()`.
   `'once'` does a plain `INSERT` relying on the
   `UNIQUE(competition_id,user_id,epoch_day)` constraint — a second
   submission the same day hits Postgres error 23505 and the API returns
   `409 ALREADY_SUBMITTED_TODAY`. `'unlimited'` does an atomic
   `INSERT ... ON CONFLICT DO UPDATE SET count = count + excluded.count`, so
   each submission adds to that day's running total instead of overwriting
   it. Both paths still respect the same row-per-day uniqueness constraint;
   only the conflict behavior differs.
3. **`GET /api/sync/competitions` participant deltas**: `competition_participants`
   has no `updated_at` column in the spec's data model, only `joined_at`, so
   a ban/unban toggle on an already-synced participant can't be detected via
   this incremental endpoint — only newly-joined participants show up. Full,
   correct participant state (including ban status) is always available via
   the admin `GET /api/competitions/:id/participants` endpoint; this is
   flagged as a known limitation in a code comment rather than silently
   glossed over.
4. **Correction approval also writes a `submission_audit_log` row**, not
   just `POST /admin/competitions/:id/adjust`. The spec's audit-trail bullet
   names only the `/adjust` endpoint, but a correction approval is the same
   kind of event in substance (an admin changing a stored count) — so it
   gets the same audit trail for consistency.
5. **Correction approval underflow**: if applying a correction's delta would
   drive a day's count below zero (which the DB's `CHECK (count >= 0)`
   constraint would otherwise reject as a raw 500), the endpoint instead
   returns a clean `409 CORRECTION_WOULD_UNDERFLOW` before attempting the
   write.
6. **Login timing**: password verification always happens before the
   `is_blocked` check, and a bcrypt compare always runs (against a dummy
   hash) even when the phone doesn't exist — so neither "this account is
   blocked" nor "this account doesn't exist" is distinguishable from "wrong
   password" by an unauthenticated caller.
