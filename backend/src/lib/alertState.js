'use strict';

/**
 * THE single source of truth for what state an alert is in — same role as
 * computeCompetitionState for competitions. Imported by both the eligibility
 * check (routes/alerts.routes.js GET /active) and every place the API
 * reports an alert's `state` (admin list/detail).
 *
 * Unlike competitions (date-only start/end), alerts compare real
 * timestamps — an alert has a time of day, not just a day — so this is a
 * plain datetime comparison, no epoch-day conversion needed.
 *
 * Mirrors docs/BACKEND_API_SPEC.md's `computeAlertState` pseudocode:
 *
 *   if !is_active: return 'inactive'
 *   if now < start_at: return 'scheduled'
 *   if end_at != null and now > end_at: return 'expired'
 *   return 'active'
 *
 * @param {{isActive: boolean, startAt: Date, endAt: Date|null}} alert
 * @param {Date} [nowUtc] defaults to the current server time
 * @returns {'inactive'|'scheduled'|'expired'|'active'}
 */
function computeAlertState(alert, nowUtc = new Date()) {
  if (!alert.isActive) return 'inactive';
  if (nowUtc < alert.startAt) return 'scheduled';
  if (alert.endAt && nowUtc > alert.endAt) return 'expired';
  return 'active';
}

module.exports = { computeAlertState };
