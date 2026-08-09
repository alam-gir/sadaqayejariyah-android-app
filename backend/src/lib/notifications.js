'use strict';

const { inArray } = require('drizzle-orm');
const db = require('./db');
const { notifications, deviceTokens } = require('../db/schema');
const { sendDataMessage } = require('./push');

/**
 * The ONE place that both writes a `notifications` row and (best-effort) sends the matching FCM
 * push — see BACKEND_API_SPEC.md § "Notification triggers & deep-link contract". Every trigger
 * point (competition published, blog published, correction decided, score adjusted, alert
 * activated, competition announcement) goes through one of these three functions, never writes
 * to `notifications` directly, so the two halves can never drift apart.
 *
 * @typedef {{type: string, titleEn: string, titleBn: string, bodyEn: string, bodyBn: string, entityId?: string|null}} NotificationContent
 */

/** Personal notification to exactly one user (e.g. "your correction was approved"). */
async function notifyUser(userId, content) {
  const [row] = await db
    .insert(notifications)
    .values({ targetUserId: userId, ...pick(content) })
    .returning();
  await pushToUserIds([userId], row);
  return row;
}

/**
 * The same notification content fanned out to a specific set of users (e.g. a competition's
 * participants) — NOT a broadcast-to-everyone (see notifyAll for that). One row per user,
 * consistent with how a personal notifyUser row looks, so GET /api/notifications' query stays
 * a simple `target_user_id = me OR target_user_id IS NULL` with no separate "group" concept.
 */
async function notifyUsers(userIds, content) {
  const unique = [...new Set(userIds)];
  if (unique.length === 0) return [];

  const rows = await db
    .insert(notifications)
    .values(unique.map((userId) => ({ targetUserId: userId, ...pick(content) })))
    .returning();
  await pushToUserIds(unique, rows[0]);
  return rows;
}

/** Broadcast to every user — target_user_id NULL, one row, pushed to every registered device. */
async function notifyAll(content) {
  const [row] = await db
    .insert(notifications)
    .values({ targetUserId: null, ...pick(content) })
    .returning();

  const rows = await db.select({ token: deviceTokens.token }).from(deviceTokens);
  await sendAndCleanup(
    rows.map((r) => r.token),
    row
  );
  return row;
}

async function pushToUserIds(userIds, notificationRow) {
  const rows = await db
    .select({ token: deviceTokens.token })
    .from(deviceTokens)
    .where(inArray(deviceTokens.userId, userIds));
  await sendAndCleanup(
    rows.map((r) => r.token),
    notificationRow
  );
}

async function sendAndCleanup(tokens, notificationRow) {
  if (tokens.length === 0) return;
  const stale = await sendDataMessage(tokens, {
    type: notificationRow.type,
    titleEn: notificationRow.titleEn,
    titleBn: notificationRow.titleBn,
    bodyEn: notificationRow.bodyEn,
    bodyBn: notificationRow.bodyBn,
    entityId: notificationRow.entityId,
    notificationId: notificationRow.id,
  });
  if (stale.length > 0) {
    await db.delete(deviceTokens).where(inArray(deviceTokens.token, stale));
  }
}

function pick({ type, titleEn, titleBn, bodyEn, bodyBn, entityId }) {
  return { type, titleEn, titleBn, bodyEn, bodyBn, entityId: entityId ?? null };
}

module.exports = { notifyUser, notifyUsers, notifyAll };
