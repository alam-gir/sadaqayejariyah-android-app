'use strict';

const express = require('express');
const { eq, and } = require('drizzle-orm');
const db = require('../lib/db');
const { deviceTokens } = require('../db/schema');
const { requireAuth, requireNotBlocked } = require('../middleware/auth');
const { validateBody, validateParams } = require('../middleware/validate');
const { registerDeviceTokenSchema, tokenParamSchema } = require('../schemas/notification.schemas');

const router = express.Router();

router.use(requireAuth, requireNotBlocked);

// POST /api/device-tokens
//
// Upserts by `token` alone (unique across the whole table, not per-user) — a token only ever
// belongs to one app install, so re-registering the same token re-associates it with whoever's
// currently logged in on that device (e.g. a shared/handed-down device, or simply a re-login)
// rather than creating a duplicate row. Call this on every app start and whenever FCM reports a
// new/rotated token.
router.post('/', validateBody(registerDeviceTokenSchema), async (req, res, next) => {
  try {
    await db
      .insert(deviceTokens)
      .values({
        userId: req.user.id,
        token: req.body.token,
        platform: req.body.platform ?? 'android',
      })
      .onConflictDoUpdate({
        target: deviceTokens.token,
        set: {
          userId: req.user.id,
          platform: req.body.platform ?? 'android',
          lastSeenAt: new Date(),
        },
      });
    res.status(204).send();
  } catch (err) {
    next(err);
  }
});

// DELETE /api/device-tokens/:token — call on logout so a signed-out device stops receiving
// pushes meant for that account. Idempotent: removing an already-absent token is a silent no-op.
// Scoped to the caller's own token (WHERE token = ? AND userId = ?), not just by token value —
// an authenticated user should never be able to remove someone else's registration even if they
// somehow knew its value.
router.delete('/:token', validateParams(tokenParamSchema), async (req, res, next) => {
  try {
    await db
      .delete(deviceTokens)
      .where(and(eq(deviceTokens.token, req.params.token), eq(deviceTokens.userId, req.user.id)));
    res.status(204).send();
  } catch (err) {
    next(err);
  }
});

module.exports = router;
