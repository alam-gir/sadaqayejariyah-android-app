'use strict';

const express = require('express');
const { eq, and, or, ilike, desc, sql } = require('drizzle-orm');
const db = require('../lib/db');
const { users, passwordResetCodes, competitions, competitionParticipants, competitionSubmissions, submissionAuditLog, alerts } = require('../db/schema');
const { Errors } = require('../lib/errors');
const { requireAuth, requireAdmin, requireNotBlocked } = require('../middleware/auth');
const { validateBody, validateQuery, validateParams } = require('../middleware/validate');
const { listUsersQuerySchema } = require('../schemas/admin.schemas');
const { blockUserSchema, adjustSchema, idParamSchema } = require('../schemas/competition.schemas');
// idParamSchema (just {id: uuid}) is identical in shape to alert.schemas' own —
// reusing the one already imported above rather than importing a duplicate.
const { createAlertSchema, updateAlertSchema } = require('../schemas/alert.schemas');
const { serializeUser, serializeSubmission, serializeAlert } = require('../lib/serializers');
const { deleteUploadedImage } = require('../lib/uploads');
const { notifyUser, notifyAll } = require('../lib/notifications');
const { computeAlertState } = require('../lib/alertState');

const router = express.Router();

// Every route in this file requires a real, server-verified admin JWT
// role (requireAdmin re-checks req.user.role, which itself came from a
// fresh DB lookup in requireAuth — never a client-supplied field).
router.use(requireAuth, requireNotBlocked, requireAdmin);

// GET /api/admin/users?search=&page=&pageSize=
router.get('/users', validateQuery(listUsersQuerySchema), async (req, res, next) => {
  try {
    const { search, page, pageSize } = req.query;
    const pattern = search ? `%${search}%` : null;
    const whereClause = pattern ? or(ilike(users.name, pattern), ilike(users.phone, pattern)) : undefined;

    const [userRows, [{ total }]] = await Promise.all([
      db
        .select()
        .from(users)
        .where(whereClause)
        .orderBy(desc(users.createdAt))
        .offset((page - 1) * pageSize)
        .limit(pageSize),
      db.select({ total: sql`count(*)`.mapWith(Number) }).from(users).where(whereClause),
    ]);

    res.status(200).json({
      users: userRows.map(serializeUser),
      page,
      pageSize,
      total,
      totalPages: Math.ceil(total / pageSize),
    });
  } catch (err) {
    next(err);
  }
});

// GET /api/admin/users/:id
router.get('/users/:id', validateParams(idParamSchema), async (req, res, next) => {
  try {
    const [user] = await db.select().from(users).where(eq(users.id, req.params.id));
    if (!user) throw Errors.notFound('User not found.');
    res.status(200).json(serializeUser(user));
  } catch (err) {
    next(err);
  }
});

// POST /api/admin/users/:id/block
router.post(
  '/users/:id/block',
  validateParams(idParamSchema),
  validateBody(blockUserSchema),
  async (req, res, next) => {
    try {
      const [user] = await db.select().from(users).where(eq(users.id, req.params.id));
      if (!user) throw Errors.notFound('User not found.');

      const [updated] = await db
        .update(users)
        .set({ isBlocked: req.body.blocked })
        .where(eq(users.id, req.params.id))
        .returning();
      res.status(200).json(serializeUser(updated));
    } catch (err) {
      next(err);
    }
  }
);

// GET /api/admin/users/:id/reset-codes
// This is the ONLY endpoint in the entire API where a password-reset code
// is ever readable. /api/auth/password-reset/request never returns it.
router.get('/users/:id/reset-codes', validateParams(idParamSchema), async (req, res, next) => {
  try {
    const [user] = await db.select().from(users).where(eq(users.id, req.params.id));
    if (!user) throw Errors.notFound('User not found.');

    const [resetCode] = await db
      .select()
      .from(passwordResetCodes)
      .where(and(eq(passwordResetCodes.userId, user.id), eq(passwordResetCodes.used, false)))
      .orderBy(desc(passwordResetCodes.createdAt))
      .limit(1);

    if (!resetCode) {
      throw Errors.notFound('No pending reset code for this user.');
    }

    res.status(200).json({
      code: resetCode.code,
      expiresAt: resetCode.expiresAt,
      isExpired: resetCode.expiresAt < new Date(),
      createdAt: resetCode.createdAt,
    });
  } catch (err) {
    next(err);
  }
});

// POST /api/admin/competitions/:id/adjust
router.post(
  '/competitions/:id/adjust',
  validateParams(idParamSchema),
  validateBody(adjustSchema),
  async (req, res, next) => {
    try {
      const competitionId = req.params.id;
      const { userId, epochDay, newCount, reason } = req.body;

      const [competition] = await db.select().from(competitions).where(eq(competitions.id, competitionId));
      if (!competition) throw Errors.notFound('Competition not found.');

      const [participant] = await db
        .select()
        .from(competitionParticipants)
        .where(
          and(
            eq(competitionParticipants.competitionId, competitionId),
            eq(competitionParticipants.userId, userId)
          )
        );
      if (!participant) throw Errors.notParticipant();

      const result = await db.transaction(async (tx) => {
        const [existing] = await tx
          .select()
          .from(competitionSubmissions)
          .where(
            and(
              eq(competitionSubmissions.competitionId, competitionId),
              eq(competitionSubmissions.userId, userId),
              eq(competitionSubmissions.epochDay, epochDay)
            )
          );
        const previousCount = existing ? existing.count : 0;

        const [submission] = await tx
          .insert(competitionSubmissions)
          .values({
            competitionId,
            userId,
            epochDay,
            count: newCount,
            source: 'admin_adjustment',
          })
          .onConflictDoUpdate({
            target: [
              competitionSubmissions.competitionId,
              competitionSubmissions.userId,
              competitionSubmissions.epochDay,
            ],
            set: {
              count: newCount,
              source: 'admin_adjustment',
            },
          })
          .returning();

        // Every admin score override writes an audit row: previous value,
        // new value, which admin did it, and why. No override can bypass
        // this — it happens in the same transaction as the write.
        await tx.insert(submissionAuditLog).values({
          submissionId: submission.id,
          changedByAdminId: req.user.id,
          previousCount,
          newCount,
          reason,
        });

        return submission;
      });

      await notifyUser(userId, {
        type: 'adjustment',
        titleEn: 'Your score was adjusted',
        titleBn: 'আপনার স্কোর সমন্বয় করা হয়েছে',
        bodyEn: reason && reason.trim() ? reason : 'An admin adjusted one of your submission counts.',
        bodyBn: reason && reason.trim() ? reason : 'একজন অ্যাডমিন আপনার জমার সংখ্যা সমন্বয় করেছেন।',
        entityId: competitionId,
      });

      res.status(200).json(serializeSubmission(result));
    } catch (err) {
      next(err);
    }
  }
);

// ---- Alerts (admin: full CRUD + history; see routes/alerts.routes.js for the
// user-facing GET /api/alerts/active + POST /api/alerts/:id/dismiss) --------

// GET /api/admin/alerts — full history, newest first, each with computed state.
router.get('/alerts', async (req, res, next) => {
  try {
    const alertRows = await db.select().from(alerts).orderBy(desc(alerts.createdAt));
    const now = new Date();
    res.status(200).json(alertRows.map((a) => serializeAlert(a, now)));
  } catch (err) {
    next(err);
  }
});

// GET /api/admin/alerts/:id
router.get('/alerts/:id', validateParams(idParamSchema), async (req, res, next) => {
  try {
    const [alert] = await db.select().from(alerts).where(eq(alerts.id, req.params.id));
    if (!alert) throw Errors.notFound('Alert not found.');
    res.status(200).json(serializeAlert(alert));
  } catch (err) {
    next(err);
  }
});

// POST /api/admin/alerts
router.post('/alerts', validateBody(createAlertSchema), async (req, res, next) => {
  try {
    const body = req.body;
    const [alert] = await db
      .insert(alerts)
      .values({
        title: body.title ?? null,
        message: body.message ?? null,
        imageUrl: body.imageUrl ?? null,
        ...(body.frequency !== undefined ? { frequency: body.frequency } : {}),
        startAt: body.startAt,
        endAt: body.endAt ?? null,
        ...(body.isActive !== undefined ? { isActive: body.isActive } : {}),
        createdBy: req.user.id,
      })
      .returning();

    // Only push if the alert is usable RIGHT NOW (computeAlertState === 'active') — not one
    // scheduled for later (startAt in the future) or left inactive. A scheduled alert doesn't
    // get a push at creation time at all in this pass; it'll just start showing via the normal
    // GET /api/alerts/active polling once its startAt arrives. Tapping the push just opens the
    // app (entityId: null) — the popup itself is what GET /active + the existing AlertPopupHost
    // polling flow shows, there's no separate alert-detail screen to deep-link to.
    if (computeAlertState(alert) === 'active') {
      await notifyAll({
        type: 'alert',
        titleEn: alert.title || 'New announcement',
        titleBn: alert.title || 'নতুন ঘোষণা',
        bodyEn: alert.message || '',
        bodyBn: alert.message || '',
        entityId: null,
      });
    }

    res.status(201).json(serializeAlert(alert));
  } catch (err) {
    next(err);
  }
});

// PUT /api/admin/alerts/:id
router.put(
  '/alerts/:id',
  validateParams(idParamSchema),
  validateBody(updateAlertSchema),
  async (req, res, next) => {
    try {
      const [existing] = await db.select().from(alerts).where(eq(alerts.id, req.params.id));
      if (!existing) throw Errors.notFound('Alert not found.');

      const body = req.body;
      const patch = {
        ...(body.title !== undefined ? { title: body.title } : {}),
        ...(body.message !== undefined ? { message: body.message } : {}),
        ...(body.imageUrl !== undefined ? { imageUrl: body.imageUrl } : {}),
        ...(body.frequency !== undefined ? { frequency: body.frequency } : {}),
        ...(body.startAt !== undefined ? { startAt: body.startAt } : {}),
        ...(body.endAt !== undefined ? { endAt: body.endAt } : {}),
        ...(body.isActive !== undefined ? { isActive: body.isActive } : {}),
      };
      // A PUT whose body validated but touches none of the updatable
      // fields (e.g. `{}`) is a no-op — issuing an UPDATE with an empty
      // SET clause isn't valid SQL, so skip straight to returning the
      // unchanged row instead.
      const [alert] =
        Object.keys(patch).length > 0
          ? await db.update(alerts).set(patch).where(eq(alerts.id, req.params.id)).returning()
          : [existing];

      // Clean up the old R2 object once it's no longer referenced by anything —
      // only after the update itself has succeeded, and only if the image
      // actually changed (an update that leaves imageUrl untouched, or that
      // sets it to the same value, must not delete the still-in-use object).
      if (body.imageUrl !== undefined && existing.imageUrl && existing.imageUrl !== alert.imageUrl) {
        await deleteUploadedImage(existing.imageUrl);
      }

      res.status(200).json(serializeAlert(alert));
    } catch (err) {
      next(err);
    }
  }
);

// POST /api/admin/alerts/:id/deactivate — the normal way to "stop" an alert;
// history is preserved (unlike DELETE below).
router.post('/alerts/:id/deactivate', validateParams(idParamSchema), async (req, res, next) => {
  try {
    const [existing] = await db.select().from(alerts).where(eq(alerts.id, req.params.id));
    if (!existing) throw Errors.notFound('Alert not found.');

    const [alert] = await db
      .update(alerts)
      .set({ isActive: false })
      .where(eq(alerts.id, req.params.id))
      .returning();
    res.status(200).json(serializeAlert(alert));
  } catch (err) {
    next(err);
  }
});

// DELETE /api/admin/alerts/:id — real cleanup (typos, test alerts), not the
// normal stop-an-alert action.
router.delete('/alerts/:id', validateParams(idParamSchema), async (req, res, next) => {
  try {
    const [existing] = await db.select().from(alerts).where(eq(alerts.id, req.params.id));
    if (!existing) throw Errors.notFound('Alert not found.');

    await db.delete(alerts).where(eq(alerts.id, req.params.id));
    // Delete the DB row first, R2 cleanup second: if cleanup fails partway
    // (network hiccup, R2 outage), the alert is still gone from the app —
    // worst case is one orphaned object, never a stuck "can't delete" alert.
    if (existing.imageUrl) await deleteUploadedImage(existing.imageUrl);
    res.status(204).send();
  } catch (err) {
    next(err);
  }
});

module.exports = router;
