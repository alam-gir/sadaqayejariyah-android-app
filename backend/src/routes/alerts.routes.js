'use strict';

const express = require('express');
const { eq, and, or, isNull, gte, lte, inArray, desc, sql } = require('drizzle-orm');
const db = require('../lib/db');
const { alerts, alertDismissals } = require('../db/schema');
const { requireAuth, requireNotBlocked } = require('../middleware/auth');
const { validateBody, validateParams } = require('../middleware/validate');
const { idParamSchema, dismissAlertSchema } = require('../schemas/alert.schemas');
const { serializeAlert } = require('../lib/serializers');
const { computeAlertState } = require('../lib/alertState');
const { epochDayFromDate } = require('../lib/epochDay');

const router = express.Router();

router.use(requireAuth, requireNotBlocked);

// GET /api/alerts/active
//
// See docs/BACKEND_API_SPEC.md § "Alert eligibility and dismissal
// semantics" for the full truth table this implements. Alert counts are
// small (this is admin-authored broadcast content, not user-generated
// data), so fetching every currently-active alert plus this user's
// dismissal rows and filtering in application code is simpler than trying
// to express the whole eligibility rule as one SQL query, and is not a
// performance concern at this scale.
router.get('/active', async (req, res, next) => {
  try {
    const now = new Date();
    const today = epochDayFromDate(now);

    const candidates = await db
      .select()
      .from(alerts)
      .where(and(eq(alerts.isActive, true), lte(alerts.startAt, now), or(isNull(alerts.endAt), gte(alerts.endAt, now))))
      .orderBy(desc(alerts.createdAt));

    const dismissals =
      candidates.length > 0
        ? await db
            .select()
            .from(alertDismissals)
            .where(
              and(
                eq(alertDismissals.userId, req.user.id),
                inArray(alertDismissals.alertId, candidates.map((a) => a.id))
              )
            )
        : [];
    const dismissalByAlertId = new Map(dismissals.map((d) => [d.alertId, d]));

    const eligible = candidates.filter((alert) => {
      if (computeAlertState(alert, now) !== 'active') return false; // redundant with the query above, kept as a direct check for clarity/safety
      const dismissal = dismissalByAlertId.get(alert.id);
      if (!dismissal) return true;
      if (dismissal.dismissedPermanently) return false;
      if (alert.frequency === 'once') return false; // any non-permanent dismissal of a "once" alert still means done
      return dismissal.lastShownEpochDay < today;
    });

    res.status(200).json(eligible.map((a) => serializeAlert(a, now)));
  } catch (err) {
    next(err);
  }
});

// POST /api/alerts/:id/dismiss
router.post('/:id/dismiss', validateParams(idParamSchema), validateBody(dismissAlertSchema), async (req, res, next) => {
  try {
    const [alert] = await db.select().from(alerts).where(eq(alerts.id, req.params.id));
    if (!alert) {
      // Nothing meaningful to record a dismissal against — but this isn't
      // the caller's fault (an alert can expire/get deleted between fetch
      // and dismiss), so treat it as a successful no-op rather than a 404.
      return res.status(204).send();
    }

    const today = epochDayFromDate(new Date());
    const dismissedPermanently = req.body.dontShowAgain || alert.frequency === 'once';

    // Prisma's `dismissedPermanently: dismissedPermanently ? true : undefined`
    // meant "don't touch this column on update unless forcing it to true" —
    // an `undefined` value there just omits the key from the UPDATE SET
    // clause. The equivalent atomic upsert here uses a SQL CASE: only ever
    // flips dismissedPermanently to true, never back to false, regardless
    // of what this particular call's own value would otherwise be — so a
    // later plain dismiss can never regress an earlier permanent one.
    // Verified directly against a real Postgres instance.
    await db
      .insert(alertDismissals)
      .values({
        userId: req.user.id,
        alertId: alert.id,
        lastShownEpochDay: today,
        dismissedPermanently,
      })
      .onConflictDoUpdate({
        target: [alertDismissals.userId, alertDismissals.alertId],
        set: {
          lastShownEpochDay: today,
          dismissedPermanently: dismissedPermanently
            ? sql`true`
            : sql`${alertDismissals.dismissedPermanently}`,
        },
      });

    res.status(204).send();
  } catch (err) {
    next(err);
  }
});

module.exports = router;
