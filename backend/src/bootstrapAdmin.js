'use strict';

const bcrypt = require('bcryptjs');
const { eq, sql } = require('drizzle-orm');
const db = require('./lib/db');
const { users } = require('./db/schema');
const config = require('./config/env');
const logger = require('./lib/logger');

/**
 * The ONLY way an admin account can ever come to exist in this system.
 *
 * There is no seed script, no hardcoded account, and no "make me admin"
 * endpoint. On every startup:
 *
 *   1. Count existing admins.
 *   2. If (and only if) that count is zero AND both ADMIN_BOOTSTRAP_PHONE
 *      and ADMIN_BOOTSTRAP_PASSWORD are set, create exactly one admin from
 *      them.
 *   3. Otherwise, do nothing.
 *
 * Critically, the gate is "zero admins exist," not "env var is present" —
 * so this is safe to leave the bootstrap variables set indefinitely in
 * the deployed .env; it will never create a second admin or reset the
 * first one's password. This directly replaces the old hardcoded
 * demo-admin backdoor that used to ship inside the client APK.
 */
async function bootstrapAdminIfNeeded() {
  const [{ adminCount }] = await db
    .select({ adminCount: sql`count(*)`.mapWith(Number) })
    .from(users)
    .where(eq(users.role, 'admin'));
  if (adminCount > 0) {
    logger.info({ adminCount }, 'Admin bootstrap skipped: admin user(s) already exist.');
    return;
  }

  if (!config.ADMIN_BOOTSTRAP_PHONE || !config.ADMIN_BOOTSTRAP_PASSWORD) {
    logger.warn(
      'No admin users exist and ADMIN_BOOTSTRAP_PHONE/ADMIN_BOOTSTRAP_PASSWORD are not set — ' +
        'the system has no admin. Set both env vars and restart to bootstrap one.'
    );
    return;
  }

  if (config.ADMIN_BOOTSTRAP_PASSWORD.length < 8) {
    logger.error('ADMIN_BOOTSTRAP_PASSWORD must be at least 8 characters. Skipping admin bootstrap.');
    return;
  }

  const passwordHash = await bcrypt.hash(config.ADMIN_BOOTSTRAP_PASSWORD, config.BCRYPT_COST);

  // Equivalent to Prisma's upsert({ update: {} }): if a user with this
  // phone already exists, do NOT silently promote or repassword them —
  // onConflictDoNothing() leaves the existing row completely untouched and
  // returns nothing, so we fall back to reading whatever is actually
  // there.
  const [inserted] = await db
    .insert(users)
    .values({
      phone: config.ADMIN_BOOTSTRAP_PHONE,
      name: 'Admin',
      passwordHash,
      role: 'admin',
    })
    .onConflictDoNothing({ target: users.phone })
    .returning();

  let admin = inserted;
  if (!admin) {
    [admin] = await db.select().from(users).where(eq(users.phone, config.ADMIN_BOOTSTRAP_PHONE));
  }

  if (admin.role !== 'admin') {
    // The phone number was already registered as a regular user before
    // bootstrap ran. We deliberately do not overwrite an existing
    // account's role/password here — that would be a silent privilege
    // escalation path. Surface this loudly so a human decides.
    logger.error(
      { phone: config.ADMIN_BOOTSTRAP_PHONE },
      'ADMIN_BOOTSTRAP_PHONE belongs to an existing non-admin user; refusing to auto-promote. ' +
        'Promote manually via direct DB access if that is really intended.'
    );
    return;
  }

  logger.info({ userId: admin.id, phone: admin.phone }, 'Bootstrapped initial admin user.');
}

module.exports = { bootstrapAdminIfNeeded };
