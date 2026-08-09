'use strict';

const express = require('express');
const bcrypt = require('bcryptjs');
const { eq, and, desc, isNull } = require('drizzle-orm');
const db = require('../lib/db');
const { users, refreshTokens, passwordResetCodes } = require('../db/schema');
const config = require('../config/env');
const logger = require('../lib/logger');
const { Errors, AppError } = require('../lib/errors');
const { requireAuth, requireNotBlocked } = require('../middleware/auth');
const { validateBody } = require('../middleware/validate');
const {
  loginLimiter,
  registerLimiter,
  passwordResetRequestLimiter,
  passwordResetConfirmLimiter,
} = require('../middleware/rateLimiters');
const {
  registerSchema,
  loginSchema,
  refreshSchema,
  logoutSchema,
  updateMeSchema,
  updatePhoneSchema,
  passwordResetRequestSchema,
  passwordResetConfirmSchema,
} = require('../schemas/auth.schemas');
const { serializeUser } = require('../lib/serializers');
const {
  signAccessToken,
  generateRefreshToken,
  hashToken,
  refreshTokenExpiry,
  generateResetCode,
  resetCodeExpiry,
} = require('../lib/tokens');

const router = express.Router();

async function issueTokenPair(user) {
  const accessToken = signAccessToken(user);
  const refreshTokenRaw = generateRefreshToken();
  await db.insert(refreshTokens).values({
    userId: user.id,
    tokenHash: hashToken(refreshTokenRaw),
    expiresAt: refreshTokenExpiry(),
  });
  return { accessToken, refreshToken: refreshTokenRaw };
}

// POST /api/auth/register
router.post('/register', registerLimiter, validateBody(registerSchema), async (req, res, next) => {
  try {
    const { name, phone, password } = req.body;

    const [existing] = await db.select().from(users).where(eq(users.phone, phone));
    if (existing) {
      throw Errors.phoneTaken();
    }

    const passwordHash = await bcrypt.hash(password, config.BCRYPT_COST);
    const [user] = await db
      .insert(users)
      .values({ name, phone, passwordHash, role: 'user' })
      .returning();

    const tokens = await issueTokenPair(user);
    res.status(201).json({ user: serializeUser(user), ...tokens });
  } catch (err) {
    next(err);
  }
});

// POST /api/auth/login
router.post('/login', loginLimiter, validateBody(loginSchema), async (req, res, next) => {
  try {
    const { phone, password } = req.body;

    const [user] = await db.select().from(users).where(eq(users.phone, phone));
    // Constant-shape response whether or not the phone exists: still run
    // bcrypt.compare against a dummy hash so timing doesn't reveal
    // account existence, and always return the same error.
    const passwordMatches = user
      ? await bcrypt.compare(password, user.passwordHash)
      : await bcrypt.compare(password, '$2b$12$invalidsaltinvalidsaltinvalidsaltinvalidsalu');

    if (!user || !passwordMatches) {
      throw Errors.invalidCredentials();
    }

    // Credential check happens BEFORE the blocked check so that an
    // unauthenticated guesser without the right password can never learn
    // whether an account is blocked.
    if (user.isBlocked) {
      throw Errors.userBlocked();
    }

    const tokens = await issueTokenPair(user);
    res.status(200).json({ user: serializeUser(user), ...tokens });
  } catch (err) {
    next(err);
  }
});

// POST /api/auth/refresh
router.post('/refresh', validateBody(refreshSchema), async (req, res, next) => {
  try {
    const { refreshToken } = req.body;
    const tokenHash = hashToken(refreshToken);

    const [stored] = await db.select().from(refreshTokens).where(eq(refreshTokens.tokenHash, tokenHash));
    if (!stored || stored.revokedAt || stored.expiresAt < new Date()) {
      throw Errors.unauthorized('Refresh token is invalid, revoked, or expired.');
    }

    const [user] = await db.select().from(users).where(eq(users.id, stored.userId));
    if (!user) {
      throw Errors.unauthorized('The user for this token no longer exists.');
    }
    if (user.isBlocked) {
      throw Errors.userBlocked();
    }

    // Rotate: revoke the used token and issue a brand new one. If a
    // revoked token is ever presented again, that's a signal of theft/
    // replay — we don't try to auto-revoke the whole family here (out of
    // scope for v1) but rotation at least limits a leaked token's window.
    await db.update(refreshTokens).set({ revokedAt: new Date() }).where(eq(refreshTokens.id, stored.id));

    const tokens = await issueTokenPair(user);
    res.status(200).json(tokens);
  } catch (err) {
    next(err);
  }
});

// POST /api/auth/logout
router.post(
  '/logout',
  requireAuth,
  requireNotBlocked,
  validateBody(logoutSchema),
  async (req, res, next) => {
    try {
      const { refreshToken } = req.body;
      const tokenHash = hashToken(refreshToken);
      await db
        .update(refreshTokens)
        .set({ revokedAt: new Date() })
        .where(
          and(
            eq(refreshTokens.tokenHash, tokenHash),
            eq(refreshTokens.userId, req.user.id),
            isNull(refreshTokens.revokedAt)
          )
        );
      res.status(204).send();
    } catch (err) {
      next(err);
    }
  }
);

// GET /api/auth/me
router.get('/me', requireAuth, requireNotBlocked, async (req, res) => {
  res.status(200).json(serializeUser(req.user));
});

// PUT /api/auth/me
router.put(
  '/me',
  requireAuth,
  requireNotBlocked,
  validateBody(updateMeSchema),
  async (req, res, next) => {
    try {
      const { name, avatarUrl } = req.body;
      // updateMeSchema.refine(...) guarantees at least one of these is
      // present, so this is never an empty SET clause.
      const [user] = await db
        .update(users)
        .set({
          ...(name !== undefined ? { name } : {}),
          ...(avatarUrl !== undefined ? { avatarUrl } : {}),
        })
        .where(eq(users.id, req.user.id))
        .returning();
      res.status(200).json(serializeUser(user));
    } catch (err) {
      next(err);
    }
  }
);

// PUT /api/auth/me/phone
router.put(
  '/me/phone',
  requireAuth,
  requireNotBlocked,
  validateBody(updatePhoneSchema),
  async (req, res, next) => {
    try {
      const { newPhone } = req.body;
      const [existing] = await db.select().from(users).where(eq(users.phone, newPhone));
      if (existing && existing.id !== req.user.id) {
        throw Errors.phoneTaken();
      }
      const [user] = await db
        .update(users)
        .set({ phone: newPhone })
        .where(eq(users.id, req.user.id))
        .returning();
      res.status(200).json(serializeUser(user));
    } catch (err) {
      next(err);
    }
  }
);

// POST /api/auth/password-reset/request
router.post(
  '/password-reset/request',
  passwordResetRequestLimiter,
  validateBody(passwordResetRequestSchema),
  async (req, res, next) => {
    try {
      const { phone } = req.body;
      const [user] = await db.select().from(users).where(eq(users.phone, phone));

      if (user) {
        const code = generateResetCode();
        await db.insert(passwordResetCodes).values({
          userId: user.id,
          code,
          expiresAt: resetCodeExpiry(),
        });
        logger.info({ userId: user.id }, 'Password reset code generated.'); // never logs the code itself
      }

      // Always 202, always the same body, regardless of whether the phone
      // is registered — this is what stops the endpoint being usable to
      // enumerate accounts. The code is NEVER included in this response;
      // it is only ever readable via GET /api/admin/users/:id/reset-codes.
      res.status(202).json({
        message: 'If that phone number is registered, a reset code has been generated for admin relay.',
      });
    } catch (err) {
      next(err);
    }
  }
);

// POST /api/auth/password-reset/confirm
router.post(
  '/password-reset/confirm',
  passwordResetConfirmLimiter,
  validateBody(passwordResetConfirmSchema),
  async (req, res, next) => {
    try {
      const { phone, code, newPassword } = req.body;

      const [user] = await db.select().from(users).where(eq(users.phone, phone));
      if (!user) {
        throw Errors.invalidCredentials();
      }

      const [resetCode] = await db
        .select()
        .from(passwordResetCodes)
        .where(
          and(
            eq(passwordResetCodes.userId, user.id),
            eq(passwordResetCodes.code, code),
            eq(passwordResetCodes.used, false)
          )
        )
        .orderBy(desc(passwordResetCodes.createdAt))
        .limit(1);

      if (!resetCode || resetCode.expiresAt < new Date()) {
        throw new AppError(400, 'INVALID_RESET_CODE', 'That reset code is invalid or has expired.');
      }

      const passwordHash = await bcrypt.hash(newPassword, config.BCRYPT_COST);

      await db.transaction(async (tx) => {
        await tx.update(users).set({ passwordHash }).where(eq(users.id, user.id));
        await tx.update(passwordResetCodes).set({ used: true }).where(eq(passwordResetCodes.id, resetCode.id));
        // Revoke all existing refresh tokens on password reset — a
        // password change should end every other logged-in session.
        await tx
          .update(refreshTokens)
          .set({ revokedAt: new Date() })
          .where(and(eq(refreshTokens.userId, user.id), isNull(refreshTokens.revokedAt)));
      });

      res.status(200).json({ message: 'Password has been reset.' });
    } catch (err) {
      next(err);
    }
  }
);

module.exports = router;
