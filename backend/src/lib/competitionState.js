'use strict';

const { epochDayFromDate, epochDayFromSqlDate } = require('./epochDay');

/**
 * THE single source of truth for what state a competition is in.
 *
 * This is imported by BOTH the submission-acceptance path
 * (routes/competitions.routes.js) and every place the API reports a
 * competition's `state` field (list/detail/leaderboard/sync). Do not
 * reimplement this logic anywhere else — the whole point of centralizing it
 * is that "submissions accepted after the competition ended" (one of the
 * bugs this backend fixes) becomes structurally impossible: there is only
 * one function that can answer "is it live," and both gating and display
 * call it.
 *
 * Mirrors docs/BACKEND_API_SPEC.md's `computeCompetitionState` pseudocode:
 *
 *   if admin_state == 'draft': return 'draft'
 *   if admin_state == 'archived': return 'archived'
 *   if now.date < start_date: return 'upcoming'
 *   cutoff = end_date + (allow_late_submissions ? late_grace_days : 0) days
 *   if now.date > cutoff: return 'ended'
 *   return 'live'
 *
 * @param {{adminState: string, startDate: Date, endDate: Date, allowLateSubmissions: boolean, lateGraceDays: number}} competition
 * @param {Date} [nowUtc] defaults to the current server time
 * @returns {'draft'|'archived'|'upcoming'|'ended'|'live'}
 */
function computeCompetitionState(competition, nowUtc = new Date()) {
  if (competition.adminState === 'draft') return 'draft';
  if (competition.adminState === 'archived') return 'archived';

  const nowEpochDay = epochDayFromDate(nowUtc);
  const startEpochDay = epochDayFromSqlDate(competition.startDate);
  const endEpochDay = epochDayFromSqlDate(competition.endDate);

  if (nowEpochDay < startEpochDay) return 'upcoming';

  const graceDays = competition.allowLateSubmissions ? competition.lateGraceDays || 0 : 0;
  const cutoffEpochDay = endEpochDay + graceDays;

  if (nowEpochDay > cutoffEpochDay) return 'ended';

  return 'live';
}

/** Whether submissions may be accepted right now. Per spec: state == 'live' is the only gate. */
function isSubmittable(competition, nowUtc = new Date()) {
  return computeCompetitionState(competition, nowUtc) === 'live';
}

module.exports = { computeCompetitionState, isSubmittable };
