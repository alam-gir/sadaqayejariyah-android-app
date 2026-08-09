# Sadaqaye Jariyah — Backend API Spec (v1)

This is the shared contract between the backend (Node.js + Express + PostgreSQL, deployed via Docker on the team's VPS) and the Android client (offline-first, syncs when connectivity returns). Both sides must implement exactly this — do not invent additional fields or diverge without updating this file.

## Scope for v1

Server-authoritative: **auth/users, competitions (join/submit/leaderboard/corrections/announcements), admin user management, blog (posts + per-user bookmarks), admin alerts (popup broadcasts + per-user dismissal state), image uploads, push notifications (device tokens + notification history + FCM delivery).**
Stays local-only on-device for v1 (not synced): donations, app config, zikr/tasbih counters, prayer times (prayer reminders are device-local/location-based by nature — an `AlarmManager` schedule, not a server event — and already have their own delivery path via `NotificationHelper.CHANNEL_PRAYER`; they intentionally do NOT get a `notifications` row or push, that would be a separate, much smaller feature and wasn't part of this requirement). These were not part of the "multi-device competition/blog/alerts" requirement — call this out to the user as an explicit v1 scope decision, not an oversight.

## Why these design choices (context for whoever implements this)

- The original local-only app had these bugs, which this contract fixes by construction:
  - Password-reset code was shown on-screen to whoever requested it → **fix:** the reset-request endpoint never returns the code to the caller; it's only readable via an admin-only endpoint, matching the original intended design of "admin relays it manually."
  - Passwordless accounts logged in on phone number alone → **fix:** password is now required at registration, always checked at login.
  - Admin authorization was UI-hiding only, never enforced → **fix:** every admin action is a real JWT-role-checked server endpoint; the client cannot forge admin access.
  - Hardcoded demo admin (`+8801700000000` / `admin123`) shipped in the client APK → **fix:** the only way to create the first admin is a one-time server-side bootstrap driven by environment variables on first run, never baked into client code.
  - Blocked users kept full access until manual logout → **fix:** every authenticated request checks `is_blocked` server-side; the client force-logs-out on a 403 `USER_BLOCKED` response.
  - No DB constraint stopped duplicate daily submissions (race condition) → **fix:** `UNIQUE(competition_id, user_id, epoch_day)` with `ON CONFLICT DO UPDATE` (upsert), so it's correct even under retries/double-taps.
  - Banned participants could still submit and appear on the leaderboard → **fix:** every submission and leaderboard query checks `is_banned` server-side.
  - Submissions were accepted after a competition ended (status-field vs. date mismatch) → **fix:** one canonical `computeCompetitionState()` function (see below) is the only source of truth, used by submission acceptance, the leaderboard, and the API's status field alike.
  - `allow_late_submissions` was stored but never enforced → **fix:** it's now read by `computeCompetitionState()` to allow a grace window past `end_date`.
  - Correction approval always misapplied the delta to "today" instead of the day in question → **fix:** corrections now carry `target_epoch_day` explicitly.
  - Admin score overrides had no audit trail → **fix:** every admin adjustment writes a `submission_audit_log` row.
  - `min_count_to_appear` / `leaderboard_visibility` were editable but never enforced → **fix:** the leaderboard endpoint applies both.

## Data model (PostgreSQL, via Drizzle ORM)

```
users
  id                uuid PK
  phone             text UNIQUE NOT NULL   -- normalized E.164, e.g. +8801xxxxxxxxx
  name              text NOT NULL
  password_hash     text NOT NULL          -- bcrypt, cost >= 12
  role              enum('user','admin') NOT NULL DEFAULT 'user'
  is_blocked        boolean NOT NULL DEFAULT false
  avatar_url        text NULL
  created_at        timestamptz NOT NULL DEFAULT now()
  updated_at        timestamptz NOT NULL DEFAULT now()

refresh_tokens
  id                uuid PK
  user_id           uuid FK -> users.id ON DELETE CASCADE
  token_hash        text NOT NULL          -- store hashed, never raw
  expires_at        timestamptz NOT NULL
  revoked_at        timestamptz NULL
  created_at        timestamptz NOT NULL DEFAULT now()

password_reset_codes
  id                uuid PK
  user_id           uuid FK -> users.id ON DELETE CASCADE
  code              text NOT NULL          -- 6 digits
  expires_at        timestamptz NOT NULL   -- now() + 15 min
  used              boolean NOT NULL DEFAULT false
  created_at        timestamptz NOT NULL DEFAULT now()
  -- NEVER returned in any non-admin API response.

competitions
  id                     uuid PK
  title                  text NOT NULL
  description            text NULL
  banner_image_url       text NULL
  admin_state            enum('draft','active','archived') NOT NULL DEFAULT 'draft'
  start_date             date NOT NULL
  end_date               date NOT NULL
  daily_submission_limit enum('once','unlimited') NOT NULL DEFAULT 'once'   -- see "Daily submission limit semantics" below
  allow_late_submissions boolean NOT NULL DEFAULT false
  late_grace_days        int NOT NULL DEFAULT 0   -- only matters if allow_late_submissions
  min_count_to_appear    int NULL
  leaderboard_visibility enum('public','participants_only','hidden') NOT NULL DEFAULT 'public'
  created_by             uuid FK -> users.id
  created_at             timestamptz NOT NULL DEFAULT now()
  updated_at             timestamptz NOT NULL DEFAULT now()

competition_participants
  competition_id    uuid FK -> competitions.id ON DELETE CASCADE
  user_id           uuid FK -> users.id ON DELETE CASCADE
  is_banned         boolean NOT NULL DEFAULT false
  joined_at         timestamptz NOT NULL DEFAULT now()
  PRIMARY KEY (competition_id, user_id)

competition_submissions
  id                     uuid PK
  competition_id         uuid FK -> competitions.id ON DELETE CASCADE
  user_id                uuid FK -> users.id ON DELETE CASCADE
  epoch_day              int NOT NULL            -- days since epoch, UTC-anchored (see below)
  count                  int NOT NULL CHECK (count >= 0 AND count <= 1000000)
  source                 enum('user','admin_adjustment') NOT NULL DEFAULT 'user'
  client_submission_id   uuid NULL               -- client-generated, for offline-sync idempotency/debugging
  created_at             timestamptz NOT NULL DEFAULT now()
  updated_at             timestamptz NOT NULL DEFAULT now()
  UNIQUE (competition_id, user_id, epoch_day)

submission_audit_log
  id                uuid PK
  submission_id     uuid FK -> competition_submissions.id ON DELETE CASCADE
  changed_by_admin_id uuid FK -> users.id
  previous_count    int NOT NULL
  new_count         int NOT NULL
  reason            text NULL
  created_at        timestamptz NOT NULL DEFAULT now()

competition_corrections
  id                uuid PK
  competition_id    uuid FK -> competitions.id ON DELETE CASCADE
  user_id           uuid FK -> users.id ON DELETE CASCADE
  target_epoch_day  int NOT NULL          -- the day this correction is actually about
  type              enum('add','subtract') NOT NULL
  amount             int NOT NULL CHECK (amount >= 0)
  reason            text NOT NULL
  status            enum('pending','approved','rejected') NOT NULL DEFAULT 'pending'
  modified_amount   int NULL
  admin_note        text NULL
  reviewed_by        uuid FK -> users.id NULL
  created_at        timestamptz NOT NULL DEFAULT now()
  reviewed_at       timestamptz NULL

competition_announcements
  id                uuid PK
  competition_id    uuid FK -> competitions.id ON DELETE CASCADE
  title             text NOT NULL
  body              text NOT NULL
  send_push         boolean NOT NULL DEFAULT false
  created_by        uuid FK -> users.id
  created_at        timestamptz NOT NULL DEFAULT now()

competition_notes   -- admin-only internal notes, not shown to users
  id                uuid PK
  competition_id    uuid FK -> competitions.id ON DELETE CASCADE
  author_admin_id   uuid FK -> users.id
  body              text NOT NULL
  created_at        timestamptz NOT NULL DEFAULT now()

blog_posts
  id                uuid PK
  title_en          text NOT NULL
  title_bn          text NOT NULL
  excerpt_en        text NOT NULL DEFAULT ''
  excerpt_bn        text NOT NULL DEFAULT ''
  content_en        text NOT NULL DEFAULT ''   -- markdown
  content_bn        text NOT NULL DEFAULT ''   -- markdown
  category          enum('quran_hadith','faith','lifestyle','stories') NOT NULL DEFAULT 'faith'
  cover_image_url   text NULL
  author            text NOT NULL DEFAULT ''
  read_time_minutes int NOT NULL DEFAULT 4
  is_published      boolean NOT NULL DEFAULT true
  like_count        int NOT NULL DEFAULT 0     -- carried through from the client; nothing increments it yet on either side (no "like" UI exists) — display-only for now, same as before the backend existed
  created_by        uuid FK -> users.id
  created_at        timestamptz NOT NULL DEFAULT now()
  updated_at        timestamptz NOT NULL DEFAULT now()

blog_bookmarks
  user_id           uuid FK -> users.id ON DELETE CASCADE
  blog_id           uuid FK -> blog_posts.id ON DELETE CASCADE
  created_at        timestamptz NOT NULL DEFAULT now()
  PRIMARY KEY (user_id, blog_id)

alerts   -- admin-authored popup broadcasts
  id                uuid PK
  title             text NULL                  -- optional short heading
  message           text NULL                  -- at least one of message/image_url required (validated, not a DB constraint)
  image_url         text NULL
  frequency         enum('once','daily') NOT NULL DEFAULT 'once'
  start_at          timestamptz NOT NULL        -- real date+time, unlike competitions' date-only start/end — an alert has a time of day, not just a day
  end_at            timestamptz NULL            -- NULL = shows until manually deactivated
  is_active         boolean NOT NULL DEFAULT true  -- admin's manual on/off switch, independent of the start/end window
  created_by        uuid FK -> users.id
  created_at        timestamptz NOT NULL DEFAULT now()
  updated_at        timestamptz NOT NULL DEFAULT now()

alert_dismissals   -- one row per (user, alert) that has ever been shown to that user
  user_id                uuid FK -> users.id ON DELETE CASCADE
  alert_id               uuid FK -> alerts.id ON DELETE CASCADE
  last_shown_epoch_day   int NOT NULL           -- UTC epoch day of the most recent time this was shown/dismissed
  dismissed_permanently  boolean NOT NULL DEFAULT false   -- "don't show again" was checked, OR frequency is 'once' (see semantics below)
  updated_at             timestamptz NOT NULL DEFAULT now()
  PRIMARY KEY (user_id, alert_id)

device_tokens   -- one row per (user, FCM registration token) — a user can have several (multiple devices)
  id                uuid PK
  user_id           uuid FK -> users.id ON DELETE CASCADE
  token             text UNIQUE NOT NULL     -- the FCM token itself; unique across the whole table, not just per-user, since a token can only ever be valid for the app install that generated it
  platform          text NOT NULL DEFAULT 'android'
  created_at        timestamptz NOT NULL DEFAULT now()
  last_seen_at      timestamptz NOT NULL DEFAULT now()   -- bumped every time the client re-registers (app start, token refresh)

notifications
  id                uuid PK
  target_user_id    uuid FK -> users.id ON DELETE CASCADE NULL   -- NULL = broadcast to every user
  type              enum('competition','blog','correction','adjustment','alert','announcement','general') NOT NULL DEFAULT 'general'
  title_en          text NOT NULL
  title_bn          text NOT NULL
  body_en           text NOT NULL
  body_bn           text NOT NULL
  entity_id         uuid NULL   -- a portable reference (competition id, blog post id, ...) the CLIENT resolves to a local screen — see "Notification triggers & deep-link contract" below. Never an Android route string; the backend has no business knowing Android's navigation internals.
  created_at        timestamptz NOT NULL DEFAULT now()

notification_reads   -- one row per (user, notification) once that user has read it
  user_id           uuid FK -> users.id ON DELETE CASCADE
  notification_id   uuid FK -> notifications.id ON DELETE CASCADE
  read_at           timestamptz NOT NULL DEFAULT now()
  PRIMARY KEY (user_id, notification_id)
```

`epoch_day` is computed **server-side, anchored to UTC** (`floor(unix_ms / 86400000)`), not the device's local date — this removes the timezone-drift bug from the original local-only version. The client sends its submission; the server assigns the day.

## Canonical competition state (single source of truth, both submission-gating and display use this)

```
function computeCompetitionState(competition, nowUtc):
  if competition.admin_state == 'draft': return 'draft'
  if competition.admin_state == 'archived': return 'archived'
  if nowUtc.date < competition.start_date: return 'upcoming'
  cutoff = competition.end_date + (competition.allow_late_submissions ? competition.late_grace_days : 0) days
  if nowUtc.date > cutoff: return 'ended'
  return 'live'
```
Submissions are accepted only when state == 'live'. Nothing else gates submission.

## Daily submission limit semantics

`daily_submission_limit` was, for a while, a field the schema and both DTOs carried but that
**nothing actually enforced** — every submission just overwrote whatever the day's row already
held, regardless of its value. That gap is closed as follows:

- **`'once'`**: the first submission for a (competition, user, day) wins. Every subsequent
  submission for that same day is rejected outright with `409 ALREADY_SUBMITTED_TODAY` — not
  merged, not silently overwritten. Implemented as a plain `INSERT`, not an upsert: the real
  Postgres unique constraint on `(competition_id, user_id, epoch_day)` is what makes this
  atomic under concurrency (two simultaneous "first" submissions for the same day can't both
  succeed — the loser gets a unique-violation, translated to the 409). There is no
  check-then-insert race here; the constraint itself is the guard, same as the original
  race-condition fix.
- **`'unlimited'`**: every submission **adds** to that day's existing total, via an atomic
  `count = count + $new` update (Postgres serializes concurrent increments at the row level, so
  two simultaneous submissions can't lose one of them). This is a deliberate product decision,
  not an implementation detail: it matches how dhikr/tasbih counting naturally works across a
  day — 33 in the morning, 33 more in the evening, the day shows 66 — not "last value wins."
  Still exactly one row per (competition, user, day); the *count inside it* grows, the row count
  doesn't, so the leaderboard/audit-log/correction logic elsewhere needed zero changes.
- Both modes still respect the `count` `CHECK` constraint (0–1,000,000). For `'unlimited'`,
  accumulation makes that ceiling reachable through ordinary repeated use, not just one huge
  input — a submission that would push the day's total over it is rejected with
  `400 VALIDATION_ERROR`, not a raw database error.
- Admin score overrides (`POST /api/admin/competitions/:id/adjust`) and approved corrections
  bypass all of this — they always *set* the day's value directly, per their own existing
  semantics, regardless of `daily_submission_limit`. This field only governs the ordinary
  user-submission path.
- **Android implication**: the submit form's number field means different things depending on
  this setting — under `'once'` it's still "your total for today" (one shot), but under
  `'unlimited'` it must be treated as "how many just now" (an increment to add), not "your new
  running total" — the client accumulates locally to match, both in its optimistic UI update and
  in how it collapses same-day offline submissions in its outbox before syncing.

## Alert eligibility and dismissal semantics

`computeAlertState(alert, nowUtc)`, the same shape as `computeCompetitionState`:
```
function computeAlertState(alert, nowUtc):
  if !alert.is_active: return 'inactive'
  if nowUtc < alert.start_at: return 'scheduled'
  if alert.end_at != null and nowUtc > alert.end_at: return 'expired'
  return 'active'
```

An alert is **eligible to show to a given user** right now iff `computeAlertState(...) == 'active'`
AND, per that user's `alert_dismissals` row (if any):
- No row exists yet → eligible (never seen it).
- A row exists with `dismissed_permanently = true` → never eligible again, regardless of frequency.
- A row exists with `dismissed_permanently = false`:
  - `frequency = 'once'` → **not** eligible. For `'once'`, any dismissal at all — checkbox or
    not — means done; there is no scenario where a `'once'` alert has a non-permanent dismissal
    row that still leaves it eligible.
  - `frequency = 'daily'` → eligible only if `last_shown_epoch_day < today's UTC epoch day`
    (hasn't been shown yet today).

Dismissal (`POST /api/alerts/:id/dismiss {dontShowAgain}`) always upserts the caller's
`alert_dismissals` row with `last_shown_epoch_day = today` and
`dismissed_permanently = dontShowAgain OR alert.frequency == 'once'` — the server decides the
`'once'` case itself; the client does not need to know to force `dontShowAgain = true` for
`'once'` alerts, though sending it doesn't change anything either way.

**"Make alert again" from the admin's history view is a client-side action, not a distinct
endpoint** — pre-fill a new alert's create form from an old one's `title`/`message`/`imageUrl`/
`frequency` and let the admin set fresh dates, then `POST /api/admin/alerts` like any other
creation. The old alert row is untouched, so history stays intact.

## Notification triggers & deep-link contract

Every notification-worthy event writes a `notifications` row (always — this is the source of
truth for the in-app Notification Center) and *best-effort* sends an FCM push to the relevant
device tokens (a push failure — no Firebase configured, a token that's gone stale, FCM being
down — never fails the request that triggered it; see "Firebase / push delivery" below). One
shared `lib/notifications.js` helper (`notifyUser(userId, {...})`, `notifyUsers(userIds, {...})`,
`notifyAll({...})`) does both halves together — no route should write a `notifications` row and
call FCM separately, or the two can drift.

Trigger points, all wired directly into the routes that already existed for the underlying action
(nothing here is a new route by itself):

| Event | Where | Target | `type` | `entity_id` |
|---|---|---|---|---|
| A competition first becomes `adminState: 'active'` — created that way directly, or transitions there via a later `PUT` (the common create-as-draft-then-publish workflow) | `POST`\|`PUT /api/competitions/:id` | all users | `competition` | the competition's id |
| A blog post first becomes `isPublished: true` — including the create-with-no-`isPublished`-field case, since it defaults to `true` — or transitions there via a later `PUT` | `POST`/`PUT /api/blog` | all users | `blog` | the post's id |
| A submission correction is approved or rejected | `POST /api/competitions/:id/corrections/:cid/approve`\|`reject` | the correction's own `userId` | `correction` | the competition's id |
| An admin manually adjusts a user's score | `POST /api/admin/competitions/:id/adjust` | the adjusted `userId` | `adjustment` | the competition's id |
| A new alert becomes active immediately (`startAt` in the past/now, `isActive: true`) | `POST /api/admin/alerts` | all users | `alert` | `null` — tapping just opens the app; the existing `GET /api/alerts/active` polling flow shows the popup itself, no separate screen to deep-link to |
| A competition announcement is created with `sendPush: true` | `POST /api/competitions/:id/announcements` | that competition's participants only (not all users) | `announcement` | the competition's id |

**Deep-link contract (client responsibility, not a backend format):** `entity_id` is a bare server
UUID — a competition id or blog post id, meaning nothing to Android's navigation graph on its own.
The client resolves `(type, entity_id)` to a local screen itself: look up the local cached row by
its `serverId` matching `entity_id` (same local-id↔server-id mapping already used everywhere else
— `CompetitionEntity`/`BlogEntity`'s `serverId` field) and navigate to that local id's detail
screen. If nothing is cached yet for that id (e.g. a cold app start from a notification tap before
any sync has happened), fall back to the relevant list screen (competitions or blog) rather than
blocking the tap on a network fetch — the content will be there once the list syncs normally.
`alert`/`general` notifications have no screen of their own to deep-link to; tapping one just opens
the app.

**Firebase / push delivery:** the backend never receives a push failure as fatal. If
`FIREBASE_SERVICE_ACCOUNT_BASE64` isn't configured, `notifyUser`/`notifyUsers`/`notifyAll` still
write the `notifications` row (the Notification Center works, is testable, and has real data)
and skip the FCM call with a logged warning — this is deliberate, so the whole notification
system is usable and testable before a real Firebase project exists, the same way alert image
uploads degrade gracefully without real R2 credentials. A token that FCM reports as invalid/
unregistered during a send is removed from `device_tokens` right then (stale-token cleanup), not
left to accumulate forever. The FCM `data` payload carries **both languages**
(`titleEn`/`titleBn`/`bodyEn`/`bodyBn`) — the backend has no per-user language preference to pick
with (that's a local, on-device setting), so the Android client picks which to display when it
builds the system notification, exactly like the in-app Notification Center already does for the
same rows.

## Image uploads

One endpoint, deliberately generic (not `/api/admin/alerts/upload-image`) so competition banners
and avatars can be pointed at it later without a new endpoint:

| Method | Path | Auth | Notes |
|---|---|---|---|
| POST | /api/admin/uploads/image | admin | `multipart/form-data`, field name `image`. Max 8MB, JPEG/PNG/WebP only (validated by content — real magic-byte sniffing, not just the declared MIME type/extension). Returns `{url}` — the object's public URL on the R2 bucket (`R2_PUBLIC_URL` env var + `/<generated-key>`), ready to store directly as `coverImageUrl`/`bannerImageUrl`/`imageUrl` on any resource. |

Storage is Cloudflare R2 (S3-compatible object storage), not local disk — the backend has no
persistent volume for uploads and doesn't serve `/uploads/*` itself; every uploaded image lives
entirely in the configured R2 bucket, publicly readable at `R2_PUBLIC_URL`, uploading gated by
admin auth. **Cleanup is automatic, not manual**: whenever a resource's image reference is
replaced (a `PUT` that changes `imageUrl` to something else) or the owning resource is deleted
(`DELETE`), the backend deletes the now-unreferenced R2 object itself — best-effort (an R2
hiccup logs an error but never blocks the request that triggered it), so orphaned objects don't
silently accumulate as admins edit and delete alerts over time. See `lib/uploads.js` for the
one place this logic lives — any future resource that adopts this endpoint (blog covers,
competition banners, avatars) should call `deleteUploadedImage()` the same way on its own
update/delete paths, not reimplement it.

## Response shape convention — read this before adding any endpoint

Every endpoint returns its resource **bare** — a single object as the top-level JSON body, a
list as a top-level JSON array — never wrapped in an envelope like `{"competition": {...}}` or
`{"competitions": [...]}`. This was **not** followed consistently in the first implementation
pass (competitions/corrections/announcements/submissions/users were all wrapped) and had to be
fixed after the fact once it was caught by actually running the backend and diffing its real
responses against the Android DTOs — every endpoint's shape was verified live, not just by
reading the route code. The only exceptions, because they're genuinely composite responses, not
a single resource: `AuthResponseDto` (`{user, accessToken, refreshToken}`), admin user list
(`{users, page, pageSize, total, totalPages}` — has real pagination metadata to carry), sync
batch (`{results: [...]}`), and sync pull (`{competitions, announcements, serverTime}`). Every
other endpoint in this document — including the Blog endpoints below — is bare. When
implementing a new endpoint, boot the backend and `curl` it for real before calling it done;
don't assume the route code matches this doc without checking.

## Auth endpoints

| Method | Path | Auth | Notes |
|---|---|---|---|
| POST | /api/auth/register | none | `{name, phone, countryCode, countryIso, password}`. Password required, min 8 chars. Returns `{user, accessToken, refreshToken}`. Rate-limited. |
| POST | /api/auth/login | none | `{phone, password}`. Returns `{user, accessToken, refreshToken}`. Rate-limited (5/min/phone). 403 `USER_BLOCKED` if blocked. |
| POST | /api/auth/refresh | none | `{refreshToken}` → new `{accessToken, refreshToken}` (rotate). |
| POST | /api/auth/logout | bearer | Revokes the given refresh token. |
| GET | /api/auth/me | bearer | Current user profile. |
| PUT | /api/auth/me | bearer | `{name?, avatarUrl?}`. |
| PUT | /api/auth/me/phone | bearer | `{newPhone}`, 409 if taken. |
| POST | /api/auth/password-reset/request | none | `{phone}`. Always 202, never reveals whether the phone exists, never returns the code. Rate-limited hard (3/hour/phone). |
| POST | /api/auth/password-reset/confirm | none | `{phone, code, newPassword}`. |

Access token: JWT, 30 min expiry, claims `{sub: userId, role}`. Refresh token: opaque random string, 30-day expiry, stored hashed, rotated on use.

## Admin endpoints (all require `role: admin`, enforced server-side via middleware — never trust the client)

| Method | Path | Notes |
|---|---|---|
| GET | /api/admin/users?search=&page= | List/search users. |
| GET | /api/admin/users/:id | Detail. |
| POST | /api/admin/users/:id/block | `{blocked: bool}`. |
| GET | /api/admin/users/:id/reset-codes | Latest pending reset code, for manual relay. This is the ONLY place a reset code is ever readable. |
| POST | /api/admin/competitions/:id/adjust | `{userId, epochDay, newCount, reason}` — writes `submission_audit_log`. |
| POST/PUT/DELETE | /api/admin/competitions... | Full competition CRUD — see below, admin-only subset overlaps with the general competition routes via role check, not separate paths, except `adjust` above. |

## Competition endpoints

| Method | Path | Auth | Notes |
|---|---|---|---|
| GET | /api/competitions | bearer | List, each with computed `state`. |
| GET | /api/competitions/:id | bearer | Detail. |
| POST | /api/competitions | admin | Create. |
| PUT | /api/competitions/:id | admin | Update. |
| POST | /api/competitions/:id/archive | admin | Sets `admin_state='archived'`. |
| POST | /api/competitions/:id/join | bearer | Idempotent (no-op if already joined). |
| GET | /api/competitions/:id/participants | admin | |
| POST | /api/competitions/:id/participants/:userId/ban | admin | `{banned: bool}`. |
| POST | /api/competitions/:id/submissions | bearer | `{epochDayLocal?, count, clientSubmissionId}` — server computes the authoritative `epoch_day` (UTC); rejects if not participant, banned, or state != 'live'. Behavior on a same-day resubmission depends on `dailySubmissionLimit` — see "Daily submission limit semantics" above; `'once'` can return `409 ALREADY_SUBMITTED_TODAY`. |
| GET | /api/competitions/:id/submissions/me | bearer | |
| GET | /api/competitions/:id/leaderboard?period=daily\|weekly\|all_time | bearer | Excludes banned users, applies `min_count_to_appear` and `leaderboard_visibility`. |
| GET/POST | /api/competitions/:id/corrections | bearer/admin | User: create (`{targetEpochDay, type, amount, reason}`) and list own. Admin: list all. |
| POST | /api/competitions/:id/corrections/:cid/approve | admin | `{modifiedAmount?}` — applies delta to `target_epoch_day`, not today. |
| POST | /api/competitions/:id/corrections/:cid/reject | admin | `{reason}`. |
| GET/POST/PUT/DELETE | /api/competitions/:id/announcements | bearer(read)/admin(write) | |

## Blog endpoints

| Method | Path | Auth | Notes |
|---|---|---|---|
| GET | /api/blog | bearer | List. Non-admin sees `is_published=true` only; admin sees everything (same visibility pattern as competitions). Bare array. |
| GET | /api/blog/:id | bearer | Detail. Same visibility rule — 404 if unpublished and not admin. |
| POST | /api/blog | admin | `{titleEn, titleBn, excerptEn?, excerptBn?, contentEn?, contentBn?, category?, coverImageUrl?, author?, readTimeMinutes?, isPublished?}`. `titleEn`/`titleBn` required, everything else defaults per the data model. |
| PUT | /api/blog/:id | admin | Same body shape, all fields optional (partial update). |
| DELETE | /api/blog/:id | admin | 204. Hard delete (matches the original local-only app's behavior — no archive/soft-delete concept for blog posts). |
| GET | /api/blog/bookmarks | bearer | Current user's bookmarked post IDs. Bare array of strings (blog post UUIDs) — deliberately minimal, matching the original local `BlogBookmarkEntity` shape (just the id pairs); the client already fetches full post data separately and joins locally, same as it did before the backend existed. |
| POST | /api/blog/:id/bookmark | bearer | Idempotent add. 204. |
| DELETE | /api/blog/:id/bookmark | bearer | Idempotent remove. 204. |

No "like" endpoint exists — `like_count` is a stored, display-only field; there was never a like button in the client, so nothing increments it on either side. Category filtering (`quran_hadith`/`faith`/`lifestyle`/`stories`/"all") stays entirely client-side over the full fetched list, same as before.

## Alert endpoints

| Method | Path | Auth | Notes |
|---|---|---|---|
| GET | /api/alerts/active | bearer | Bare array of alerts currently eligible to show to the caller — see "Alert eligibility and dismissal semantics" above. Sorted newest-`createdAt`-first. Typically 0 or 1 items; can be more if several are eligible at once — the client shows them one at a time, dismissing each before the next. |
| POST | /api/alerts/:id/dismiss | bearer | `{dontShowAgain: boolean}`. Idempotent — upserts the caller's dismissal row. 204. |
| GET | /api/admin/alerts | admin | Bare array, **all** alerts (history), each with computed `state` (`scheduled`\|`active`\|`expired`\|`inactive`). |
| GET | /api/admin/alerts/:id | admin | Bare object, with `state`. |
| POST | /api/admin/alerts | admin | `{title?, message?, imageUrl?, frequency, startAt, endAt?, isActive?}`. At least one of `message`/`imageUrl` required. `startAt`/`endAt` are full ISO 8601 timestamps (date **and** time), not date-only like competitions. |
| PUT | /api/admin/alerts/:id | admin | Same body shape, all fields optional (partial update). |
| POST | /api/admin/alerts/:id/deactivate | admin | Sets `is_active=false`. History is preserved — this is the normal way to "stop" an alert, not `DELETE`. |
| DELETE | /api/admin/alerts/:id | admin | Hard delete, for actual cleanup (typos, test alerts) — not the normal stop-an-alert action. |

## Notification endpoints

| Method | Path | Auth | Notes |
|---|---|---|---|
| POST | /api/device-tokens | bearer | `{token, platform?}`. Upserts by `token` (unique across the table) and associates it with the caller — registers a fresh token, or just bumps `last_seen_at` and re-associates it with whichever user is now logged in if the same device previously belonged to someone else (a shared/handed-down device). Call on every app start and whenever FCM's SDK reports a new/rotated token. 204. |
| DELETE | /api/device-tokens/:token | bearer | Removes this token — call on logout, so a signed-out device stops receiving pushes meant for that account. 204, idempotent. |
| GET | /api/notifications?page=&pageSize= | bearer | Every notification targeted at the caller (`target_user_id = me`) or broadcast (`target_user_id IS NULL`), newest first, each with a computed `isRead` (joined against `notification_reads`). Paginated same shape as the admin user list (`{notifications, page, pageSize, total, totalPages}` — a real composite response, not bare, same exception class as the admin user list). |
| POST | /api/notifications/:id/read | bearer | Idempotent. Upserts a `notification_reads` row for the caller. 204. |
| POST | /api/notifications/read-all | bearer | Marks every currently-visible notification (own + broadcast) read for the caller in one call — what the Notification Center's "mark all read" action uses. 204. |

## Offline-sync endpoints (used by the Android client's background sync worker)

| Method | Path | Notes |
|---|---|---|
| POST | /api/sync/submissions/batch | `{submissions: [{competitionId, epochDayLocal, count, clientSubmissionId}, ...]}` → per-item `{clientSubmissionId, status: 'accepted'\|'rejected', reason?}`. Client clears only accepted items from its local outbox. |
| GET | /api/sync/competitions?since=<ISO timestamp> | Incremental pull: competitions/participants/announcements changed since `since`, for cheap periodic refresh. |

## Error format

```json
{ "error": { "code": "USER_BLOCKED", "message": "Your account has been blocked." } }
```
Client maps known codes (`USER_BLOCKED`, `INVALID_CREDENTIALS`, `NOT_PARTICIPANT`, `COMPETITION_NOT_LIVE`, `ALREADY_SUBMITTED_TODAY`, `PHONE_TAKEN`, `RATE_LIMITED`, ...) to localized strings; unknown codes fall back to a generic message.

## Deployment target

Docker + docker-compose (app container + Postgres container) on the team's VPS, fronted by Nginx with a Let's Encrypt certificate. `.env` holds `DATABASE_URL`, `JWT_SECRET`, `ADMIN_BOOTSTRAP_PHONE`, `ADMIN_BOOTSTRAP_PASSWORD` (bootstrap runs once, only if zero admins exist, then never again), the R2 credentials (`R2_ACCOUNT_ID`, `R2_ACCESS_KEY_ID`, `R2_SECRET_ACCESS_KEY`, `R2_BUCKET_NAME`, `R2_PUBLIC_URL`) — uploaded images live entirely on Cloudflare R2, not on the VPS — and `FIREBASE_SERVICE_ACCOUNT_BASE64` (a base64-encoded Firebase service-account JSON, for sending push via FCM; see "Notification triggers & deep-link contract" above for how the app degrades without it). The app container itself is fully disposable/rebuildable at any time — no upload- or push-specific Docker volume to manage or back up. Full step-by-step deployment instructions, including R2 bucket and Firebase project setup, live in `backend/README.md`.
