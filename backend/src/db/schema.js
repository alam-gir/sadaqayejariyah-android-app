'use strict';

// Sadaqaye Jariyah backend — Drizzle ORM schema
//
// This mirrors the data model in /docs/BACKEND_API_SPEC.md exactly, and is
// a direct, faithful translation of the former prisma/schema.prisma (see
// git history). Do not diverge from the spec without updating it first —
// the Android client is built against it.
//
// Notes on choices carried over from the Prisma schema (do not "improve"
// these without updating the spec first):
//   - id / FK columns are `text`, not Postgres's native `uuid` type — this
//     matches exactly what Prisma generated (Prisma's `String @id
//     @default(uuid())` compiles to a plain TEXT column with NO db-level
//     default; the UUID is generated in the application layer). We
//     replicate that here with `$defaultFn(() => randomUUID())` rather than
//     a DB-side `gen_random_uuid()` default, for the same behavior.
//   - `createdAt` uses a DB-side `defaultNow()` and `updatedAt` uses both
//     `defaultNow()` (so it's never null on insert) and `$onUpdate(...)`
//     (so every UPDATE statement refreshes it automatically) — this
//     reproduces Prisma's `@default(now())` / `@updatedAt` semantics
//     (both of which are also applied at the ORM layer, not via a DB
//     trigger) without needing application code to remember to set it by
//     hand on every write.
//   - `created_by` / `changed_by_admin_id` / `author_admin_id` are
//     required (NOT NULL) FKs with ON DELETE RESTRICT: the app has no
//     user-delete endpoint (users are blocked, not deleted), so this is
//     safe and prevents an accidental user deletion from silently
//     cascading away competitions, audit history, or notes.
//   - `reviewed_by` on corrections is nullable because a pending
//     correction genuinely has no reviewer yet; ON DELETE SET NULL for the
//     same reason.
//   - CHECK constraints (count 0..1000000, correction amount >= 0) are
//     expressed natively via drizzle-orm's `check()` (unlike Prisma, whose
//     schema DSL had no first-class syntax for these, which is why they
//     were hand-added to the generated SQL migration instead). Constraint
//     NAMES are preserved exactly as before
//     (`competition_submissions_count_range`,
//     `competition_corrections_amount_nonnegative`) because
//     src/lib/submissionService.js matches on the first one by name.

const crypto = require('node:crypto');
const {
  pgTable,
  pgEnum,
  text,
  boolean,
  integer,
  timestamp,
  date,
  primaryKey,
  uniqueIndex,
  index,
  check,
} = require('drizzle-orm/pg-core');
const { sql } = require('drizzle-orm');

function uuidPk(columnName = 'id') {
  return text(columnName)
    .primaryKey()
    .$defaultFn(() => crypto.randomUUID());
}

function createdAt(columnName = 'created_at') {
  return timestamp(columnName, { precision: 3, mode: 'date' }).notNull().defaultNow();
}

function updatedAt(columnName = 'updated_at') {
  return timestamp(columnName, { precision: 3, mode: 'date' })
    .notNull()
    .defaultNow()
    .$onUpdate(() => new Date());
}

// ---- Enums -----------------------------------------------------------

const roleEnum = pgEnum('Role', ['user', 'admin']);
const adminStateEnum = pgEnum('AdminState', ['draft', 'active', 'archived']);
const dailySubmissionLimitEnum = pgEnum('DailySubmissionLimit', ['once', 'unlimited']);
const leaderboardVisibilityEnum = pgEnum('LeaderboardVisibility', [
  'public',
  'participants_only',
  'hidden',
]);
const submissionSourceEnum = pgEnum('SubmissionSource', ['user', 'admin_adjustment']);
const correctionTypeEnum = pgEnum('CorrectionType', ['add', 'subtract']);
const correctionStatusEnum = pgEnum('CorrectionStatus', ['pending', 'approved', 'rejected']);
const blogCategoryEnum = pgEnum('BlogCategory', ['quran_hadith', 'faith', 'lifestyle', 'stories']);
const alertFrequencyEnum = pgEnum('AlertFrequency', ['once', 'daily']);
const notificationTypeEnum = pgEnum('NotificationType', [
  'competition',
  'blog',
  'correction',
  'adjustment',
  'alert',
  'announcement',
  'general',
]);

// ---- Tables ------------------------------------------------------------

const users = pgTable('users', {
  id: uuidPk(),
  phone: text('phone').notNull(),
  name: text('name').notNull(),
  passwordHash: text('password_hash').notNull(),
  role: roleEnum('role').notNull().default('user'),
  isBlocked: boolean('is_blocked').notNull().default(false),
  avatarUrl: text('avatar_url'),
  createdAt: createdAt(),
  updatedAt: updatedAt(),
}, (t) => [uniqueIndex('users_phone_key').on(t.phone)]);

const refreshTokens = pgTable('refresh_tokens', {
  id: uuidPk(),
  userId: text('user_id')
    .notNull()
    .references(() => users.id, { onDelete: 'cascade', onUpdate: 'cascade' }),
  tokenHash: text('token_hash').notNull(),
  expiresAt: timestamp('expires_at', { precision: 3, mode: 'date' }).notNull(),
  revokedAt: timestamp('revoked_at', { precision: 3, mode: 'date' }),
  createdAt: createdAt(),
}, (t) => [
  index('refresh_tokens_user_id_idx').on(t.userId),
  index('refresh_tokens_token_hash_idx').on(t.tokenHash),
]);

const passwordResetCodes = pgTable('password_reset_codes', {
  id: uuidPk(),
  userId: text('user_id')
    .notNull()
    .references(() => users.id, { onDelete: 'cascade', onUpdate: 'cascade' }),
  code: text('code').notNull(),
  expiresAt: timestamp('expires_at', { precision: 3, mode: 'date' }).notNull(),
  used: boolean('used').notNull().default(false),
  createdAt: createdAt(),
}, (t) => [index('password_reset_codes_user_id_idx').on(t.userId)]);

const competitions = pgTable('competitions', {
  id: uuidPk(),
  title: text('title').notNull(),
  description: text('description'),
  bannerImageUrl: text('banner_image_url'),
  adminState: adminStateEnum('admin_state').notNull().default('draft'),
  startDate: date('start_date', { mode: 'date' }).notNull(),
  endDate: date('end_date', { mode: 'date' }).notNull(),
  dailySubmissionLimit: dailySubmissionLimitEnum('daily_submission_limit').notNull().default('once'),
  allowLateSubmissions: boolean('allow_late_submissions').notNull().default(false),
  lateGraceDays: integer('late_grace_days').notNull().default(0),
  minCountToAppear: integer('min_count_to_appear'),
  leaderboardVisibility: leaderboardVisibilityEnum('leaderboard_visibility').notNull().default('public'),
  createdBy: text('created_by')
    .notNull()
    .references(() => users.id, { onDelete: 'restrict', onUpdate: 'cascade' }),
  createdAt: createdAt(),
  updatedAt: updatedAt(),
});

const competitionParticipants = pgTable('competition_participants', {
  competitionId: text('competition_id')
    .notNull()
    .references(() => competitions.id, { onDelete: 'cascade', onUpdate: 'cascade' }),
  userId: text('user_id')
    .notNull()
    .references(() => users.id, { onDelete: 'cascade', onUpdate: 'cascade' }),
  isBanned: boolean('is_banned').notNull().default(false),
  joinedAt: timestamp('joined_at', { precision: 3, mode: 'date' }).notNull().defaultNow(),
}, (t) => [primaryKey({ columns: [t.competitionId, t.userId] })]);

const competitionSubmissions = pgTable('competition_submissions', {
  id: uuidPk(),
  competitionId: text('competition_id')
    .notNull()
    .references(() => competitions.id, { onDelete: 'cascade', onUpdate: 'cascade' }),
  userId: text('user_id')
    .notNull()
    .references(() => users.id, { onDelete: 'cascade', onUpdate: 'cascade' }),
  epochDay: integer('epoch_day').notNull(),
  count: integer('count').notNull(),
  source: submissionSourceEnum('source').notNull().default('user'),
  clientSubmissionId: text('client_submission_id'),
  createdAt: createdAt(),
  updatedAt: updatedAt(),
}, (t) => [
  // This is the constraint that makes concurrent/retried submissions safe:
  // the service layer does a single INSERT (dailySubmissionLimit: 'once')
  // or a single upsert (dailySubmissionLimit: 'unlimited') against this
  // key, never check-then-insert. See src/lib/submissionService.js.
  uniqueIndex('competition_submissions_competition_id_user_id_epoch_day_key').on(
    t.competitionId,
    t.userId,
    t.epochDay
  ),
  index('competition_submissions_competition_id_epoch_day_idx').on(t.competitionId, t.epochDay),
  check('competition_submissions_count_range', sql`${t.count} >= 0 AND ${t.count} <= 1000000`),
]);

const submissionAuditLog = pgTable('submission_audit_log', {
  id: uuidPk(),
  submissionId: text('submission_id')
    .notNull()
    .references(() => competitionSubmissions.id, { onDelete: 'cascade', onUpdate: 'cascade' }),
  changedByAdminId: text('changed_by_admin_id')
    .notNull()
    .references(() => users.id, { onDelete: 'restrict', onUpdate: 'cascade' }),
  previousCount: integer('previous_count').notNull(),
  newCount: integer('new_count').notNull(),
  reason: text('reason'),
  createdAt: createdAt(),
}, (t) => [index('submission_audit_log_submission_id_idx').on(t.submissionId)]);

const competitionCorrections = pgTable('competition_corrections', {
  id: uuidPk(),
  competitionId: text('competition_id')
    .notNull()
    .references(() => competitions.id, { onDelete: 'cascade', onUpdate: 'cascade' }),
  userId: text('user_id')
    .notNull()
    .references(() => users.id, { onDelete: 'cascade', onUpdate: 'cascade' }),
  targetEpochDay: integer('target_epoch_day').notNull(),
  type: correctionTypeEnum('type').notNull(),
  amount: integer('amount').notNull(),
  reason: text('reason').notNull(),
  status: correctionStatusEnum('status').notNull().default('pending'),
  modifiedAmount: integer('modified_amount'),
  adminNote: text('admin_note'),
  reviewedBy: text('reviewed_by').references(() => users.id, {
    onDelete: 'set null',
    onUpdate: 'cascade',
  }),
  createdAt: createdAt(),
  reviewedAt: timestamp('reviewed_at', { precision: 3, mode: 'date' }),
}, (t) => [
  index('competition_corrections_competition_id_idx').on(t.competitionId),
  index('competition_corrections_user_id_idx').on(t.userId),
  check('competition_corrections_amount_nonnegative', sql`${t.amount} >= 0`),
]);

const competitionAnnouncements = pgTable('competition_announcements', {
  id: uuidPk(),
  competitionId: text('competition_id')
    .notNull()
    .references(() => competitions.id, { onDelete: 'cascade', onUpdate: 'cascade' }),
  title: text('title').notNull(),
  body: text('body').notNull(),
  sendPush: boolean('send_push').notNull().default(false),
  createdBy: text('created_by')
    .notNull()
    .references(() => users.id, { onDelete: 'restrict', onUpdate: 'cascade' }),
  createdAt: createdAt(),
}, (t) => [index('competition_announcements_competition_id_idx').on(t.competitionId)]);

// Admin-only internal notes about a competition — never exposed to regular users.
const competitionNotes = pgTable('competition_notes', {
  id: uuidPk(),
  competitionId: text('competition_id')
    .notNull()
    .references(() => competitions.id, { onDelete: 'cascade', onUpdate: 'cascade' }),
  authorAdminId: text('author_admin_id')
    .notNull()
    .references(() => users.id, { onDelete: 'restrict', onUpdate: 'cascade' }),
  body: text('body').notNull(),
  createdAt: createdAt(),
}, (t) => [index('competition_notes_competition_id_idx').on(t.competitionId)]);

const blogPosts = pgTable('blog_posts', {
  id: uuidPk(),
  titleEn: text('title_en').notNull(),
  titleBn: text('title_bn').notNull(),
  excerptEn: text('excerpt_en').notNull().default(''),
  excerptBn: text('excerpt_bn').notNull().default(''),
  contentEn: text('content_en').notNull().default(''),
  contentBn: text('content_bn').notNull().default(''),
  category: blogCategoryEnum('category').notNull().default('faith'),
  coverImageUrl: text('cover_image_url'),
  author: text('author').notNull().default(''),
  readTimeMinutes: integer('read_time_minutes').notNull().default(4),
  isPublished: boolean('is_published').notNull().default(true),
  likeCount: integer('like_count').notNull().default(0),
  createdBy: text('created_by')
    .notNull()
    .references(() => users.id, { onDelete: 'restrict', onUpdate: 'cascade' }),
  createdAt: createdAt(),
  updatedAt: updatedAt(),
}, (t) => [index('blog_posts_is_published_idx').on(t.isPublished)]);

const blogBookmarks = pgTable('blog_bookmarks', {
  userId: text('user_id')
    .notNull()
    .references(() => users.id, { onDelete: 'cascade', onUpdate: 'cascade' }),
  blogId: text('blog_id')
    .notNull()
    .references(() => blogPosts.id, { onDelete: 'cascade', onUpdate: 'cascade' }),
  createdAt: createdAt(),
}, (t) => [primaryKey({ columns: [t.userId, t.blogId] })]);

const alerts = pgTable('alerts', {
  id: uuidPk(),
  title: text('title'),
  message: text('message'),
  imageUrl: text('image_url'),
  frequency: alertFrequencyEnum('frequency').notNull().default('once'),
  startAt: timestamp('start_at', { precision: 3, mode: 'date' }).notNull(),
  endAt: timestamp('end_at', { precision: 3, mode: 'date' }),
  isActive: boolean('is_active').notNull().default(true),
  createdBy: text('created_by')
    .notNull()
    .references(() => users.id, { onDelete: 'restrict', onUpdate: 'cascade' }),
  createdAt: createdAt(),
  updatedAt: updatedAt(),
}, (t) => [index('alerts_is_active_idx').on(t.isActive)]);

const alertDismissals = pgTable('alert_dismissals', {
  userId: text('user_id')
    .notNull()
    .references(() => users.id, { onDelete: 'cascade', onUpdate: 'cascade' }),
  alertId: text('alert_id')
    .notNull()
    .references(() => alerts.id, { onDelete: 'cascade', onUpdate: 'cascade' }),
  lastShownEpochDay: integer('last_shown_epoch_day').notNull(),
  dismissedPermanently: boolean('dismissed_permanently').notNull().default(false),
  updatedAt: updatedAt(),
}, (t) => [primaryKey({ columns: [t.userId, t.alertId] })]);

// One row per (user, FCM token) — a user can have several registered devices at once.
const deviceTokens = pgTable('device_tokens', {
  id: uuidPk(),
  userId: text('user_id')
    .notNull()
    .references(() => users.id, { onDelete: 'cascade', onUpdate: 'cascade' }),
  token: text('token').notNull(),
  platform: text('platform').notNull().default('android'),
  createdAt: createdAt(),
  lastSeenAt: timestamp('last_seen_at', { precision: 3, mode: 'date' }).notNull().defaultNow(),
}, (t) => [
  // Unique on the token alone, not (userId, token): a token can only ever belong to one
  // app install, so re-registering it re-associates it with whoever's now logged in on
  // that device rather than creating a second row — see routes/deviceTokens.routes.js.
  uniqueIndex('device_tokens_token_key').on(t.token),
  index('device_tokens_user_id_idx').on(t.userId),
]);

const notifications = pgTable('notifications', {
  id: uuidPk(),
  // NULL = broadcast to every user. Not a foreign key to a specific "all users" row —
  // just the absence of a target.
  targetUserId: text('target_user_id').references(() => users.id, {
    onDelete: 'cascade',
    onUpdate: 'cascade',
  }),
  type: notificationTypeEnum('type').notNull().default('general'),
  titleEn: text('title_en').notNull(),
  titleBn: text('title_bn').notNull(),
  bodyEn: text('body_en').notNull(),
  bodyBn: text('body_bn').notNull(),
  // A portable reference (competition id, blog post id, ...) — never an Android route
  // string. See BACKEND_API_SPEC.md § "Notification triggers & deep-link contract".
  entityId: text('entity_id'),
  createdAt: createdAt(),
}, (t) => [
  index('notifications_target_user_id_idx').on(t.targetUserId),
  index('notifications_created_at_idx').on(t.createdAt),
]);

const notificationReads = pgTable('notification_reads', {
  userId: text('user_id')
    .notNull()
    .references(() => users.id, { onDelete: 'cascade', onUpdate: 'cascade' }),
  notificationId: text('notification_id')
    .notNull()
    .references(() => notifications.id, { onDelete: 'cascade', onUpdate: 'cascade' }),
  readAt: timestamp('read_at', { precision: 3, mode: 'date' }).notNull().defaultNow(),
}, (t) => [primaryKey({ columns: [t.userId, t.notificationId] })]);

module.exports = {
  roleEnum,
  adminStateEnum,
  dailySubmissionLimitEnum,
  leaderboardVisibilityEnum,
  submissionSourceEnum,
  correctionTypeEnum,
  correctionStatusEnum,
  blogCategoryEnum,
  alertFrequencyEnum,
  notificationTypeEnum,
  users,
  refreshTokens,
  passwordResetCodes,
  competitions,
  competitionParticipants,
  competitionSubmissions,
  submissionAuditLog,
  competitionCorrections,
  competitionAnnouncements,
  competitionNotes,
  blogPosts,
  blogBookmarks,
  alerts,
  alertDismissals,
  deviceTokens,
  notifications,
  notificationReads,
};
