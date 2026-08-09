CREATE TYPE "public"."Role" AS ENUM('user', 'admin');--> statement-breakpoint
CREATE TYPE "public"."AdminState" AS ENUM('draft', 'active', 'archived');--> statement-breakpoint
CREATE TYPE "public"."DailySubmissionLimit" AS ENUM('once', 'unlimited');--> statement-breakpoint
CREATE TYPE "public"."LeaderboardVisibility" AS ENUM('public', 'participants_only', 'hidden');--> statement-breakpoint
CREATE TYPE "public"."SubmissionSource" AS ENUM('user', 'admin_adjustment');--> statement-breakpoint
CREATE TYPE "public"."CorrectionType" AS ENUM('add', 'subtract');--> statement-breakpoint
CREATE TYPE "public"."CorrectionStatus" AS ENUM('pending', 'approved', 'rejected');--> statement-breakpoint
CREATE TYPE "public"."BlogCategory" AS ENUM('quran_hadith', 'faith', 'lifestyle', 'stories');--> statement-breakpoint
CREATE TYPE "public"."AlertFrequency" AS ENUM('once', 'daily');--> statement-breakpoint
CREATE TABLE "users" (
	"id" text PRIMARY KEY NOT NULL,
	"phone" text NOT NULL,
	"name" text NOT NULL,
	"password_hash" text NOT NULL,
	"role" "Role" DEFAULT 'user' NOT NULL,
	"is_blocked" boolean DEFAULT false NOT NULL,
	"avatar_url" text,
	"created_at" timestamp (3) DEFAULT now() NOT NULL,
	"updated_at" timestamp (3) DEFAULT now() NOT NULL
);
--> statement-breakpoint
CREATE TABLE "refresh_tokens" (
	"id" text PRIMARY KEY NOT NULL,
	"user_id" text NOT NULL,
	"token_hash" text NOT NULL,
	"expires_at" timestamp (3) NOT NULL,
	"revoked_at" timestamp (3),
	"created_at" timestamp (3) DEFAULT now() NOT NULL
);
--> statement-breakpoint
CREATE TABLE "password_reset_codes" (
	"id" text PRIMARY KEY NOT NULL,
	"user_id" text NOT NULL,
	"code" text NOT NULL,
	"expires_at" timestamp (3) NOT NULL,
	"used" boolean DEFAULT false NOT NULL,
	"created_at" timestamp (3) DEFAULT now() NOT NULL
);
--> statement-breakpoint
CREATE TABLE "competitions" (
	"id" text PRIMARY KEY NOT NULL,
	"title" text NOT NULL,
	"description" text,
	"banner_image_url" text,
	"admin_state" "AdminState" DEFAULT 'draft' NOT NULL,
	"start_date" date NOT NULL,
	"end_date" date NOT NULL,
	"daily_submission_limit" "DailySubmissionLimit" DEFAULT 'once' NOT NULL,
	"allow_late_submissions" boolean DEFAULT false NOT NULL,
	"late_grace_days" integer DEFAULT 0 NOT NULL,
	"min_count_to_appear" integer,
	"leaderboard_visibility" "LeaderboardVisibility" DEFAULT 'public' NOT NULL,
	"created_by" text NOT NULL,
	"created_at" timestamp (3) DEFAULT now() NOT NULL,
	"updated_at" timestamp (3) DEFAULT now() NOT NULL
);
--> statement-breakpoint
CREATE TABLE "competition_participants" (
	"competition_id" text NOT NULL,
	"user_id" text NOT NULL,
	"is_banned" boolean DEFAULT false NOT NULL,
	"joined_at" timestamp (3) DEFAULT now() NOT NULL,
	CONSTRAINT "competition_participants_competition_id_user_id_pk" PRIMARY KEY("competition_id","user_id")
);
--> statement-breakpoint
CREATE TABLE "competition_submissions" (
	"id" text PRIMARY KEY NOT NULL,
	"competition_id" text NOT NULL,
	"user_id" text NOT NULL,
	"epoch_day" integer NOT NULL,
	"count" integer NOT NULL,
	"source" "SubmissionSource" DEFAULT 'user' NOT NULL,
	"client_submission_id" text,
	"created_at" timestamp (3) DEFAULT now() NOT NULL,
	"updated_at" timestamp (3) DEFAULT now() NOT NULL,
	CONSTRAINT "competition_submissions_count_range" CHECK ("competition_submissions"."count" >= 0 AND "competition_submissions"."count" <= 1000000)
);
--> statement-breakpoint
CREATE TABLE "submission_audit_log" (
	"id" text PRIMARY KEY NOT NULL,
	"submission_id" text NOT NULL,
	"changed_by_admin_id" text NOT NULL,
	"previous_count" integer NOT NULL,
	"new_count" integer NOT NULL,
	"reason" text,
	"created_at" timestamp (3) DEFAULT now() NOT NULL
);
--> statement-breakpoint
CREATE TABLE "competition_corrections" (
	"id" text PRIMARY KEY NOT NULL,
	"competition_id" text NOT NULL,
	"user_id" text NOT NULL,
	"target_epoch_day" integer NOT NULL,
	"type" "CorrectionType" NOT NULL,
	"amount" integer NOT NULL,
	"reason" text NOT NULL,
	"status" "CorrectionStatus" DEFAULT 'pending' NOT NULL,
	"modified_amount" integer,
	"admin_note" text,
	"reviewed_by" text,
	"created_at" timestamp (3) DEFAULT now() NOT NULL,
	"reviewed_at" timestamp (3),
	CONSTRAINT "competition_corrections_amount_nonnegative" CHECK ("competition_corrections"."amount" >= 0)
);
--> statement-breakpoint
CREATE TABLE "competition_announcements" (
	"id" text PRIMARY KEY NOT NULL,
	"competition_id" text NOT NULL,
	"title" text NOT NULL,
	"body" text NOT NULL,
	"send_push" boolean DEFAULT false NOT NULL,
	"created_by" text NOT NULL,
	"created_at" timestamp (3) DEFAULT now() NOT NULL
);
--> statement-breakpoint
CREATE TABLE "competition_notes" (
	"id" text PRIMARY KEY NOT NULL,
	"competition_id" text NOT NULL,
	"author_admin_id" text NOT NULL,
	"body" text NOT NULL,
	"created_at" timestamp (3) DEFAULT now() NOT NULL
);
--> statement-breakpoint
CREATE TABLE "blog_posts" (
	"id" text PRIMARY KEY NOT NULL,
	"title_en" text NOT NULL,
	"title_bn" text NOT NULL,
	"excerpt_en" text DEFAULT '' NOT NULL,
	"excerpt_bn" text DEFAULT '' NOT NULL,
	"content_en" text DEFAULT '' NOT NULL,
	"content_bn" text DEFAULT '' NOT NULL,
	"category" "BlogCategory" DEFAULT 'faith' NOT NULL,
	"cover_image_url" text,
	"author" text DEFAULT '' NOT NULL,
	"read_time_minutes" integer DEFAULT 4 NOT NULL,
	"is_published" boolean DEFAULT true NOT NULL,
	"like_count" integer DEFAULT 0 NOT NULL,
	"created_by" text NOT NULL,
	"created_at" timestamp (3) DEFAULT now() NOT NULL,
	"updated_at" timestamp (3) DEFAULT now() NOT NULL
);
--> statement-breakpoint
CREATE TABLE "blog_bookmarks" (
	"user_id" text NOT NULL,
	"blog_id" text NOT NULL,
	"created_at" timestamp (3) DEFAULT now() NOT NULL,
	CONSTRAINT "blog_bookmarks_user_id_blog_id_pk" PRIMARY KEY("user_id","blog_id")
);
--> statement-breakpoint
CREATE TABLE "alerts" (
	"id" text PRIMARY KEY NOT NULL,
	"title" text,
	"message" text,
	"image_url" text,
	"frequency" "AlertFrequency" DEFAULT 'once' NOT NULL,
	"start_at" timestamp (3) NOT NULL,
	"end_at" timestamp (3),
	"is_active" boolean DEFAULT true NOT NULL,
	"created_by" text NOT NULL,
	"created_at" timestamp (3) DEFAULT now() NOT NULL,
	"updated_at" timestamp (3) DEFAULT now() NOT NULL
);
--> statement-breakpoint
CREATE TABLE "alert_dismissals" (
	"user_id" text NOT NULL,
	"alert_id" text NOT NULL,
	"last_shown_epoch_day" integer NOT NULL,
	"dismissed_permanently" boolean DEFAULT false NOT NULL,
	"updated_at" timestamp (3) DEFAULT now() NOT NULL,
	CONSTRAINT "alert_dismissals_user_id_alert_id_pk" PRIMARY KEY("user_id","alert_id")
);
--> statement-breakpoint
ALTER TABLE "refresh_tokens" ADD CONSTRAINT "refresh_tokens_user_id_users_id_fk" FOREIGN KEY ("user_id") REFERENCES "public"."users"("id") ON DELETE cascade ON UPDATE cascade;--> statement-breakpoint
ALTER TABLE "password_reset_codes" ADD CONSTRAINT "password_reset_codes_user_id_users_id_fk" FOREIGN KEY ("user_id") REFERENCES "public"."users"("id") ON DELETE cascade ON UPDATE cascade;--> statement-breakpoint
ALTER TABLE "competitions" ADD CONSTRAINT "competitions_created_by_users_id_fk" FOREIGN KEY ("created_by") REFERENCES "public"."users"("id") ON DELETE restrict ON UPDATE cascade;--> statement-breakpoint
ALTER TABLE "competition_participants" ADD CONSTRAINT "competition_participants_competition_id_competitions_id_fk" FOREIGN KEY ("competition_id") REFERENCES "public"."competitions"("id") ON DELETE cascade ON UPDATE cascade;--> statement-breakpoint
ALTER TABLE "competition_participants" ADD CONSTRAINT "competition_participants_user_id_users_id_fk" FOREIGN KEY ("user_id") REFERENCES "public"."users"("id") ON DELETE cascade ON UPDATE cascade;--> statement-breakpoint
ALTER TABLE "competition_submissions" ADD CONSTRAINT "competition_submissions_competition_id_competitions_id_fk" FOREIGN KEY ("competition_id") REFERENCES "public"."competitions"("id") ON DELETE cascade ON UPDATE cascade;--> statement-breakpoint
ALTER TABLE "competition_submissions" ADD CONSTRAINT "competition_submissions_user_id_users_id_fk" FOREIGN KEY ("user_id") REFERENCES "public"."users"("id") ON DELETE cascade ON UPDATE cascade;--> statement-breakpoint
ALTER TABLE "submission_audit_log" ADD CONSTRAINT "submission_audit_log_submission_id_competition_submissions_id_fk" FOREIGN KEY ("submission_id") REFERENCES "public"."competition_submissions"("id") ON DELETE cascade ON UPDATE cascade;--> statement-breakpoint
ALTER TABLE "submission_audit_log" ADD CONSTRAINT "submission_audit_log_changed_by_admin_id_users_id_fk" FOREIGN KEY ("changed_by_admin_id") REFERENCES "public"."users"("id") ON DELETE restrict ON UPDATE cascade;--> statement-breakpoint
ALTER TABLE "competition_corrections" ADD CONSTRAINT "competition_corrections_competition_id_competitions_id_fk" FOREIGN KEY ("competition_id") REFERENCES "public"."competitions"("id") ON DELETE cascade ON UPDATE cascade;--> statement-breakpoint
ALTER TABLE "competition_corrections" ADD CONSTRAINT "competition_corrections_user_id_users_id_fk" FOREIGN KEY ("user_id") REFERENCES "public"."users"("id") ON DELETE cascade ON UPDATE cascade;--> statement-breakpoint
ALTER TABLE "competition_corrections" ADD CONSTRAINT "competition_corrections_reviewed_by_users_id_fk" FOREIGN KEY ("reviewed_by") REFERENCES "public"."users"("id") ON DELETE set null ON UPDATE cascade;--> statement-breakpoint
ALTER TABLE "competition_announcements" ADD CONSTRAINT "competition_announcements_competition_id_competitions_id_fk" FOREIGN KEY ("competition_id") REFERENCES "public"."competitions"("id") ON DELETE cascade ON UPDATE cascade;--> statement-breakpoint
ALTER TABLE "competition_announcements" ADD CONSTRAINT "competition_announcements_created_by_users_id_fk" FOREIGN KEY ("created_by") REFERENCES "public"."users"("id") ON DELETE restrict ON UPDATE cascade;--> statement-breakpoint
ALTER TABLE "competition_notes" ADD CONSTRAINT "competition_notes_competition_id_competitions_id_fk" FOREIGN KEY ("competition_id") REFERENCES "public"."competitions"("id") ON DELETE cascade ON UPDATE cascade;--> statement-breakpoint
ALTER TABLE "competition_notes" ADD CONSTRAINT "competition_notes_author_admin_id_users_id_fk" FOREIGN KEY ("author_admin_id") REFERENCES "public"."users"("id") ON DELETE restrict ON UPDATE cascade;--> statement-breakpoint
ALTER TABLE "blog_posts" ADD CONSTRAINT "blog_posts_created_by_users_id_fk" FOREIGN KEY ("created_by") REFERENCES "public"."users"("id") ON DELETE restrict ON UPDATE cascade;--> statement-breakpoint
ALTER TABLE "blog_bookmarks" ADD CONSTRAINT "blog_bookmarks_user_id_users_id_fk" FOREIGN KEY ("user_id") REFERENCES "public"."users"("id") ON DELETE cascade ON UPDATE cascade;--> statement-breakpoint
ALTER TABLE "blog_bookmarks" ADD CONSTRAINT "blog_bookmarks_blog_id_blog_posts_id_fk" FOREIGN KEY ("blog_id") REFERENCES "public"."blog_posts"("id") ON DELETE cascade ON UPDATE cascade;--> statement-breakpoint
ALTER TABLE "alerts" ADD CONSTRAINT "alerts_created_by_users_id_fk" FOREIGN KEY ("created_by") REFERENCES "public"."users"("id") ON DELETE restrict ON UPDATE cascade;--> statement-breakpoint
ALTER TABLE "alert_dismissals" ADD CONSTRAINT "alert_dismissals_user_id_users_id_fk" FOREIGN KEY ("user_id") REFERENCES "public"."users"("id") ON DELETE cascade ON UPDATE cascade;--> statement-breakpoint
ALTER TABLE "alert_dismissals" ADD CONSTRAINT "alert_dismissals_alert_id_alerts_id_fk" FOREIGN KEY ("alert_id") REFERENCES "public"."alerts"("id") ON DELETE cascade ON UPDATE cascade;--> statement-breakpoint
CREATE UNIQUE INDEX "users_phone_key" ON "users" USING btree ("phone");--> statement-breakpoint
CREATE INDEX "refresh_tokens_user_id_idx" ON "refresh_tokens" USING btree ("user_id");--> statement-breakpoint
CREATE INDEX "refresh_tokens_token_hash_idx" ON "refresh_tokens" USING btree ("token_hash");--> statement-breakpoint
CREATE INDEX "password_reset_codes_user_id_idx" ON "password_reset_codes" USING btree ("user_id");--> statement-breakpoint
CREATE UNIQUE INDEX "competition_submissions_competition_id_user_id_epoch_day_key" ON "competition_submissions" USING btree ("competition_id","user_id","epoch_day");--> statement-breakpoint
CREATE INDEX "competition_submissions_competition_id_epoch_day_idx" ON "competition_submissions" USING btree ("competition_id","epoch_day");--> statement-breakpoint
CREATE INDEX "submission_audit_log_submission_id_idx" ON "submission_audit_log" USING btree ("submission_id");--> statement-breakpoint
CREATE INDEX "competition_corrections_competition_id_idx" ON "competition_corrections" USING btree ("competition_id");--> statement-breakpoint
CREATE INDEX "competition_corrections_user_id_idx" ON "competition_corrections" USING btree ("user_id");--> statement-breakpoint
CREATE INDEX "competition_announcements_competition_id_idx" ON "competition_announcements" USING btree ("competition_id");--> statement-breakpoint
CREATE INDEX "competition_notes_competition_id_idx" ON "competition_notes" USING btree ("competition_id");--> statement-breakpoint
CREATE INDEX "blog_posts_is_published_idx" ON "blog_posts" USING btree ("is_published");--> statement-breakpoint
CREATE INDEX "alerts_is_active_idx" ON "alerts" USING btree ("is_active");