'use strict';

const rateLimit = require('express-rate-limit');
const { Errors } = require('../lib/errors');

/** Shared handler: emits the spec's RATE_LIMITED error shape instead of express-rate-limit's default text body. */
function rateLimitHandler(req, res, next) {
  next(Errors.rateLimited());
}

/**
 * Keys by normalized phone number when present (so one abusive phone
 * number can't be worked around by rotating IPs against a single
 * account), falling back to IP for requests with no phone in the body
 * (e.g. malformed payloads) — those still get caught by the IP-based
 * registration limiter.
 */
function phoneKey(req) {
  const phone = typeof req.body?.phone === 'string' ? req.body.phone.trim().toLowerCase() : null;
  return phone || req.ip;
}

// POST /api/auth/login — 5 requests per minute per phone, per spec.
const loginLimiter = rateLimit({
  windowMs: 60 * 1000,
  limit: 5,
  standardHeaders: true,
  legacyHeaders: false,
  keyGenerator: phoneKey,
  handler: rateLimitHandler,
});

// POST /api/auth/password-reset/request — 3 requests per hour per phone, per spec.
const passwordResetRequestLimiter = rateLimit({
  windowMs: 60 * 60 * 1000,
  limit: 3,
  standardHeaders: true,
  legacyHeaders: false,
  keyGenerator: phoneKey,
  handler: rateLimitHandler,
});

// POST /api/auth/password-reset/confirm — generous but bounded, to slow down code-guessing.
const passwordResetConfirmLimiter = rateLimit({
  windowMs: 60 * 60 * 1000,
  limit: 10,
  standardHeaders: true,
  legacyHeaders: false,
  keyGenerator: phoneKey,
  handler: rateLimitHandler,
});

// POST /api/auth/register — per spec "rate-limited"; IP-based since there's no existing account yet.
const registerLimiter = rateLimit({
  windowMs: 60 * 60 * 1000,
  limit: 20,
  standardHeaders: true,
  legacyHeaders: false,
  handler: rateLimitHandler,
});

// General fallback limiter applied to the whole /api surface, as defense in depth.
const globalLimiter = rateLimit({
  windowMs: 60 * 1000,
  limit: 300,
  standardHeaders: true,
  legacyHeaders: false,
  handler: rateLimitHandler,
});

module.exports = {
  loginLimiter,
  passwordResetRequestLimiter,
  passwordResetConfirmLimiter,
  registerLimiter,
  globalLimiter,
};
