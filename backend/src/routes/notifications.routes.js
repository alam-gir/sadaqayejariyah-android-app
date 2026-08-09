'use strict';

const express = require('express');
const { and, or, eq, isNull, desc, sql } = require('drizzle-orm');
const db = require('../lib/db');
const { notifications, notificationReads } = require('../db/schema');
const { requireAuth, requireNotBlocked } = require('../middleware/auth');
const { validateQuery, validateParams } = require('../middleware/validate');
const { Errors } = require('../lib/errors');
const { serializeNotification } = require('../lib/serializers');
const {
  listNotificationsQuerySchema,
  notificationIdParamSchema,
} = require('../schemas/notification.schemas');

const router = express.Router();

router.use(requireAuth, requireNotBlocked);

/** Own + broadcast, exactly as documented — reused by the list endpoint and mark-all-read. */
function visibleToUser(userId) {
  return or(eq(notifications.targetUserId, userId), isNull(notifications.targetUserId));
}

// GET /api/notifications?page=&pageSize=
router.get('/', validateQuery(listNotificationsQuerySchema), async (req, res, next) => {
  try {
    const { page, pageSize } = req.query;
    const where = visibleToUser(req.user.id);

    const [rows, [{ total }]] = await Promise.all([
      db
        .select({ notification: notifications, readAt: notificationReads.readAt })
        .from(notifications)
        .leftJoin(
          notificationReads,
          and(eq(notificationReads.notificationId, notifications.id), eq(notificationReads.userId, req.user.id))
        )
        .where(where)
        .orderBy(desc(notifications.createdAt))
        .limit(pageSize)
        .offset((page - 1) * pageSize),
      db.select({ total: sql`count(*)`.mapWith(Number) }).from(notifications).where(where),
    ]);

    res.status(200).json({
      notifications: rows.map((r) => serializeNotification(r.notification, r.readAt != null)),
      page,
      pageSize,
      total,
      totalPages: Math.ceil(total / pageSize),
    });
  } catch (err) {
    next(err);
  }
});

// POST /api/notifications/:id/read
router.post('/:id/read', validateParams(notificationIdParamSchema), async (req, res, next) => {
  try {
    const [notification] = await db
      .select()
      .from(notifications)
      .where(and(eq(notifications.id, req.params.id), visibleToUser(req.user.id)));
    // Same 404 whether the id doesn't exist at all or exists but isn't visible to this caller —
    // never lets a caller distinguish "not found" from "not yours" for another user's personal notification.
    if (!notification) throw Errors.notFound('Notification not found.');

    await db
      .insert(notificationReads)
      .values({ userId: req.user.id, notificationId: notification.id })
      .onConflictDoNothing();
    res.status(204).send();
  } catch (err) {
    next(err);
  }
});

// POST /api/notifications/read-all
router.post('/read-all', async (req, res, next) => {
  try {
    const visible = await db
      .select({ id: notifications.id })
      .from(notifications)
      .where(visibleToUser(req.user.id));

    if (visible.length > 0) {
      await db
        .insert(notificationReads)
        .values(visible.map((n) => ({ userId: req.user.id, notificationId: n.id })))
        .onConflictDoNothing();
    }
    res.status(204).send();
  } catch (err) {
    next(err);
  }
});

module.exports = router;
