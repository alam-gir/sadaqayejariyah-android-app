'use strict';

const crypto = require('node:crypto');
const jwt = require('jsonwebtoken');
const config = require('../config/env');

/** Signs a short-lived JWT access token. Claims: {sub: userId, role}. */
function signAccessToken(user) {
  return jwt.sign({ sub: user.id, role: user.role }, config.JWT_SECRET, {
    expiresIn: config.ACCESS_TOKEN_TTL_SECONDS,
  });
}

/** Verifies an access token, throwing if invalid/expired. */
function verifyAccessToken(token) {
  return jwt.verify(token, config.JWT_SECRET);
}

/**
 * Refresh tokens are opaque random strings, NOT JWTs — they carry no
 * claims, so a role can't be smuggled in one even if it leaked. Only the
 * SHA-256 hash is ever persisted; the raw value is returned exactly once,
 * to the client, at issuance/rotation time.
 */
function generateRefreshToken() {
  return crypto.randomBytes(48).toString('base64url');
}

function hashToken(rawToken) {
  return crypto.createHash('sha256').update(rawToken).digest('hex');
}

function refreshTokenExpiry() {
  return new Date(Date.now() + config.REFRESH_TOKEN_TTL_DAYS * 24 * 60 * 60 * 1000);
}

/** 6-digit password reset code. Never returned to the requester — see auth.routes.js. */
function generateResetCode() {
  return crypto.randomInt(0, 1000000).toString().padStart(6, '0');
}

function resetCodeExpiry() {
  return new Date(Date.now() + 15 * 60 * 1000);
}

module.exports = {
  signAccessToken,
  verifyAccessToken,
  generateRefreshToken,
  hashToken,
  refreshTokenExpiry,
  generateResetCode,
  resetCodeExpiry,
};
