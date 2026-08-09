'use strict';

const { eq, and, sql } = require('drizzle-orm');
const db = require('./db');
const { competitions, competitionParticipants, competitionSubmissions } = require('../db/schema');
const { Errors } = require('./errors');
const { computeCompetitionState } = require('./competitionState');
const { epochDayFromDate } = require('./epochDay');

/**
 * Core submission-acceptance logic, shared by the interactive
 * POST /api/competitions/:id/submissions route and the offline
 * POST /api/sync/submissions/batch route, so the two can never drift
 * apart on what makes a submission valid.
 *
 * Enforces, in order:
 *   - competition exists
 *   - caller is a participant (join first)
 *   - caller is not banned from this competition
 *   - computeCompetitionState(...) === 'live' (the ONLY state that gates
 *     submission acceptance, per spec — nothing else does)
 *
 * The epoch_day is always computed here, from the server's own UTC clock,
 * via epochDayFromDate(). Any client-supplied "local day" is accepted only
 * as an optional debugging hint on the request schema and is never used
 * for the authoritative day-of-record.
 *
 * `daily_submission_limit` changes what a second same-day submission does:
 *   - 'once': the FIRST submission for a day wins; every subsequent one is
 *     rejected with ALREADY_SUBMITTED_TODAY, not silently accepted or
 *     merged. Implemented as a plain INSERT (not upsert) — Postgres's real
 *     unique constraint on (competitionId, userId, epochDay) is what makes
 *     this atomic under concurrency: two simultaneous "first" submissions
 *     for the same day can't both succeed, the loser gets a unique
 *     violation (Postgres error code 23505, surfaced by the `postgres`
 *     driver as `err.cause.code` — verified directly against a real
 *     Postgres instance, not assumed from the driver's TypeScript types),
 *     which is translated to the 409 below. There is no check-then-insert
 *     race here — the constraint itself is the guard.
 *   - 'unlimited': every submission ADDS to that day's running total, via
 *     an atomic `INSERT ... ON CONFLICT (...) DO UPDATE SET count =
 *     competition_submissions.count + excluded.count` — safe even under
 *     two simultaneous submissions, Postgres serializes the row-level
 *     update. Matches how tallying dhikr across multiple sessions in a day
 *     naturally works — submit 33 in the morning, 33 more in the evening,
 *     the day shows 66 — not "last value wins." Still exactly one row per
 *     (competition, user, day); the count inside it accumulates instead of
 *     the row count growing, so every other query (leaderboard, audit)
 *     keeps working unchanged.
 */
async function acceptSubmission({ competitionId, userId, count, clientSubmissionId, now = new Date() }) {
  const [competition] = await db.select().from(competitions).where(eq(competitions.id, competitionId));
  if (!competition) {
    throw Errors.notFound('Competition not found.');
  }

  const [participant] = await db
    .select()
    .from(competitionParticipants)
    .where(
      and(
        eq(competitionParticipants.competitionId, competitionId),
        eq(competitionParticipants.userId, userId)
      )
    );
  if (!participant) {
    throw Errors.notParticipant();
  }
  if (participant.isBanned) {
    throw Errors.userBanned();
  }

  const state = computeCompetitionState(competition, now);
  if (state !== 'live') {
    throw Errors.competitionNotLive();
  }

  const epochDay = epochDayFromDate(now);

  if (competition.dailySubmissionLimit === 'once') {
    try {
      const [submission] = await db
        .insert(competitionSubmissions)
        .values({
          competitionId,
          userId,
          epochDay,
          count,
          source: 'user',
          clientSubmissionId: clientSubmissionId ?? null,
        })
        .returning();
      return submission;
    } catch (err) {
      if (err.cause && err.cause.code === '23505') {
        throw Errors.alreadySubmittedToday();
      }
      throw err;
    }
  }

  try {
    const [submission] = await db
      .insert(competitionSubmissions)
      .values({
        competitionId,
        userId,
        epochDay,
        count,
        source: 'user',
        clientSubmissionId: clientSubmissionId ?? null,
      })
      .onConflictDoUpdate({
        target: [
          competitionSubmissions.competitionId,
          competitionSubmissions.userId,
          competitionSubmissions.epochDay,
        ],
        set: {
          count: sql`${competitionSubmissions.count} + excluded.count`,
          source: sql`excluded.source`,
          clientSubmissionId: sql`excluded.client_submission_id`,
        },
      })
      .returning();
    return submission;
  } catch (err) {
    // The count <= 1,000,000 CHECK constraint (see drizzle/ migrations)
    // failing during an atomic increment surfaces as a plain Postgres
    // check_violation (error code 23514) on the driver's wrapped error at
    // `err.cause` — verified directly against a real Postgres instance,
    // not assumed. Matching on the constraint name (kept identical to the
    // original hand-added Prisma-era constraint,
    // `competition_submissions_count_range`) is the most precise signal
    // available, so an unrelated check violation elsewhere can't be
    // mis-translated into this specific message. Accumulation is exactly
    // what makes this reachable through ordinary use now, not just a
    // single huge input, so it needs a real 400 instead of a bare 500.
    if (
      err.cause &&
      err.cause.code === '23514' &&
      err.cause.constraint_name === 'competition_submissions_count_range'
    ) {
      throw Errors.validation({ count: ["Today's total would exceed the maximum allowed count."] });
    }
    throw err;
  }
}

module.exports = { acceptSubmission };
