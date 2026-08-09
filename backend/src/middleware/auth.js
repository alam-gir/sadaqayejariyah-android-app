'use strict';

const { eq } = require('drizzle-orm');
const { verifyAccessToken } = require('../lib/tokens');
const { Errors } = require('../lib/errors');
const db = require('../lib/db');
const { users } = require('../db/schema');

/**
 * Verifies the bearer access token and loads the current user onto
 * req.user. This is the ONLY place a request's identity is established —
 * every other middleware/route trusts req.user, never a client-supplied
 * field like a body { role } or { userId }.
 */
async function requireAuth(req, res, next) {
  try {
    const header = req.headers.authorization || '';
    const [scheme, token] = header.split(' ');
    if (scheme !== 'Bearer' || !token) {
      throw Errors.unauthorized('Missing or malformed Authorization header.');
    }

    let payload;
    try {
      payload = verifyAccessToken(token);
    } catch (err) {
      throw Errors.unauthorized('Invalid or expired access token.');
    }

    const [user] = await db.select().from(users).where(eq(users.id, payload.sub));
    if (!user) {
      throw Errors.unauthorized('The user for this token no longer exists.');
    }

    // Always re-check role/blocked status against the DB row, never the
    // JWT claim alone: a stale-but-not-yet-expired token must not keep
    // acting as admin after a demotion, and must not keep working at all
    // after a block (requireNotBlocked below enforces the latter on every
    // authenticated route, not just at login).
    req.user = user;
    req.tokenPayload = payload;
    next();
  } catch (err) {
    next(err);
  }
}

/**
 * Real, server-side admin gate. There is no client-trustable role field
 * anywhere in this codebase: req.user always comes from a fresh DB lookup
 * in requireAuth above, so this can't be bypassed by a forged JWT claim or
 * a request body field.
 */
function requireAdmin(req, res, next) {
  if (!req.user) {
    return next(Errors.unauthorized());
  }
  if (req.user.role !== 'admin') {
    return next(Errors.forbidden('Admin access is required.'));
  }
  next();
}

/**
 * Blocks a blocked user's request immediately, on EVERY authenticated
 * route (mounted alongside requireAuth, not only checked at login) — this
 * is what closes the "blocked users kept full access until manual logout"
 * bug. The client is expected to force-logout on seeing USER_BLOCKED.
 */
function requireNotBlocked(req, res, next) {
  if (!req.user) {
    return next(Errors.unauthorized());
  }
  if (req.user.isBlocked) {
    return next(Errors.userBlocked());
  }
  next();
}

module.exports = { requireAuth, requireAdmin, requireNotBlocked };
