'use strict';

/**
 * Central env-var loading and validation.
 *
 * This module fails fast (throws synchronously at require-time) if a
 * required secret is missing. There is intentionally NO fallback/default
 * value for JWT_SECRET or DATABASE_URL — a missing secret must be a boot
 * failure, never a silently-weak default, so this can't ship
 * mis-configured to production without noise.
 */

const path = require('node:path');
require('dotenv').config({ path: process.env.DOTENV_PATH || path.join(__dirname, '..', '..', '.env') });

function required(name) {
  const value = process.env[name];
  if (!value || !value.trim()) {
    throw new Error(
      `Missing required environment variable "${name}". Copy backend/.env.example to backend/.env and fill it in.`
    );
  }
  return value;
}

function optional(name, fallback) {
  const value = process.env[name];
  return value && value.trim() ? value : fallback;
}

function optionalInt(name, fallback) {
  const raw = process.env[name];
  if (!raw || !raw.trim()) return fallback;
  const parsed = Number.parseInt(raw, 10);
  if (Number.isNaN(parsed)) {
    throw new Error(`Environment variable "${name}" must be an integer, got "${raw}".`);
  }
  return parsed;
}

const NODE_ENV = optional('NODE_ENV', 'development');

const JWT_SECRET = required('JWT_SECRET');
if (JWT_SECRET.length < 32) {
  throw new Error(
    'JWT_SECRET is too short (must be at least 32 characters). Generate one with: ' +
      "openssl rand -base64 48"
  );
}

const RAW_DATABASE_URL = required('DATABASE_URL');

// Strip Prisma's `?schema=public` query-string convention (a Prisma-only
// way of setting the connection's search_path) before handing the URL to
// postgres-js/Drizzle, which doesn't understand it and errors on an
// unrecognized startup parameter if it's left in. Every table lives in the
// default `public` schema regardless, so dropping it changes nothing about
// where the app actually connects. Kept as a defensive strip here (rather
// than requiring every DATABASE_URL in every .env/README/compose file to
// be rewritten) so a DATABASE_URL copied from old Prisma-era docs/scripts
// still works unmodified.
const DATABASE_URL = (() => {
  try {
    const url = new URL(RAW_DATABASE_URL);
    url.searchParams.delete('schema');
    return url.toString();
  } catch {
    return RAW_DATABASE_URL;
  }
})();

const config = {
  NODE_ENV,
  isProduction: NODE_ENV === 'production',
  isTest: NODE_ENV === 'test',
  PORT: optionalInt('PORT', 3000),
  DATABASE_URL,
  JWT_SECRET,
  ACCESS_TOKEN_TTL_SECONDS: optionalInt('ACCESS_TOKEN_TTL_SECONDS', 30 * 60), // 30 min
  REFRESH_TOKEN_TTL_DAYS: optionalInt('REFRESH_TOKEN_TTL_DAYS', 30),
  BCRYPT_COST: optionalInt('BCRYPT_COST', 12),
  CORS_ORIGIN: optional('CORS_ORIGIN', '*'),
  ADMIN_BOOTSTRAP_PHONE: optional('ADMIN_BOOTSTRAP_PHONE', null),
  ADMIN_BOOTSTRAP_PASSWORD: optional('ADMIN_BOOTSTRAP_PASSWORD', null),
  TRUST_PROXY: optional('TRUST_PROXY', '1'),
  // Cloudflare R2 (S3-compatible object storage) — where every uploaded image lives
  // (alert popups today; blog covers/competition banners/avatars can move onto the
  // same endpoint later). Left optional at load time so the server still boots and
  // every non-upload route still works without R2 configured (e.g. in tests, which
  // mock the R2 client entirely rather than needing a real bucket) — but
  // lib/uploads.js fails loudly and immediately, not silently, the moment an upload
  // is actually attempted without these set. See saveUploadedImage()'s own check.
  R2_ACCOUNT_ID: optional('R2_ACCOUNT_ID', null),
  R2_ACCESS_KEY_ID: optional('R2_ACCESS_KEY_ID', null),
  R2_SECRET_ACCESS_KEY: optional('R2_SECRET_ACCESS_KEY', null),
  R2_BUCKET_NAME: optional('R2_BUCKET_NAME', null),
  // Bucket's public base URL (custom domain or the r2.dev dev URL) — no trailing
  // slash. This is what actually appears in imageUrl fields returned to clients.
  R2_PUBLIC_URL: optional('R2_PUBLIC_URL', null)?.replace(/\/+$/, '') ?? null,
  // Firebase Cloud Messaging — for push notifications. A base64-encoded Firebase
  // service-account JSON (base64 so a multi-line JSON blob survives a single .env
  // line unmangled). Left optional at load time, same reasoning as R2 above: the
  // server boots and the whole notification system still works (notifications rows
  // are written, the in-app Notification Center is fully functional) without this
  // set — lib/push.js just skips the actual FCM send with a logged warning instead
  // of failing whatever request triggered it. See lib/push.js for the lazy check.
  FIREBASE_SERVICE_ACCOUNT_BASE64: optional('FIREBASE_SERVICE_ACCOUNT_BASE64', null),
};

if (config.BCRYPT_COST < 12) {
  throw new Error('BCRYPT_COST must be >= 12.');
}

module.exports = config;
