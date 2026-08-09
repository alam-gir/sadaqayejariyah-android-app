'use strict';

const bcrypt = require('bcryptjs');
const db = require('../lib/db');
const schema = require('../db/schema');
const config = require('../config/env');
const { signAccessToken } = require('../lib/tokens');

async function resetDb() {
  // Order matters for FK constraints; children before parents. Fast
  // enough for a small test schema and keeps every test independent.
  await db.delete(schema.submissionAuditLog);
  await db.delete(schema.competitionCorrections);
  await db.delete(schema.competitionSubmissions);
  await db.delete(schema.competitionAnnouncements);
  await db.delete(schema.competitionNotes);
  await db.delete(schema.competitionParticipants);
  await db.delete(schema.competitions);
  await db.delete(schema.blogBookmarks);
  await db.delete(schema.blogPosts);
  await db.delete(schema.alertDismissals);
  await db.delete(schema.alerts);
  await db.delete(schema.notificationReads);
  await db.delete(schema.notifications);
  await db.delete(schema.deviceTokens);
  await db.delete(schema.passwordResetCodes);
  await db.delete(schema.refreshTokens);
  await db.delete(schema.users);
}

let phoneCounter = 1000000;
function nextPhone() {
  phoneCounter += 1;
  return `+8801${phoneCounter}`;
}

async function createUser({ role = 'user', isBlocked = false, password = 'password123' } = {}) {
  const passwordHash = await bcrypt.hash(password, 4); // low cost in tests only, for speed
  const [user] = await db
    .insert(schema.users)
    .values({
      phone: nextPhone(),
      name: role === 'admin' ? 'Test Admin' : 'Test User',
      passwordHash,
      role,
      isBlocked,
    })
    .returning();
  const accessToken = signAccessToken(user);
  return { user, accessToken };
}

async function createCompetition(overrides = {}) {
  const { user: creator } = overrides.creator ? { user: overrides.creator } : await createUser({ role: 'admin' });
  const now = new Date();
  const startDate = overrides.startDate || new Date(now.getTime() - 2 * 86400000);
  const endDate = overrides.endDate || new Date(now.getTime() + 2 * 86400000);

  const [competition] = await db
    .insert(schema.competitions)
    .values({
      title: overrides.title || 'Test Competition',
      description: overrides.description ?? null,
      adminState: overrides.adminState || 'active',
      startDate,
      endDate,
      dailySubmissionLimit: overrides.dailySubmissionLimit || 'once',
      allowLateSubmissions: overrides.allowLateSubmissions ?? false,
      lateGraceDays: overrides.lateGraceDays ?? 0,
      minCountToAppear: overrides.minCountToAppear ?? null,
      leaderboardVisibility: overrides.leaderboardVisibility || 'public',
      createdBy: creator.id,
    })
    .returning();
  return competition;
}

async function joinCompetition(competitionId, userId, isBanned = false) {
  const [participant] = await db
    .insert(schema.competitionParticipants)
    .values({ competitionId, userId, isBanned })
    .returning();
  return participant;
}

async function createBlogPost(overrides = {}) {
  const { user: creator } = overrides.creator ? { user: overrides.creator } : await createUser({ role: 'admin' });
  const [post] = await db
    .insert(schema.blogPosts)
    .values({
      titleEn: overrides.titleEn || 'Test Post',
      titleBn: overrides.titleBn || 'পরীক্ষা পোস্ট',
      category: overrides.category || 'faith',
      isPublished: overrides.isPublished ?? true,
      createdBy: creator.id,
    })
    .returning();
  return post;
}

async function createAlert(overrides = {}) {
  const { user: creator } = overrides.creator ? { user: overrides.creator } : await createUser({ role: 'admin' });
  const [alert] = await db
    .insert(schema.alerts)
    .values({
      title: overrides.title ?? 'Test Alert',
      message: overrides.message !== undefined ? overrides.message : 'Test message',
      imageUrl: overrides.imageUrl ?? null,
      frequency: overrides.frequency || 'once',
      startAt: overrides.startAt || new Date(Date.now() - 86400000),
      endAt: overrides.endAt !== undefined ? overrides.endAt : new Date(Date.now() + 86400000),
      isActive: overrides.isActive ?? true,
      createdBy: creator.id,
    })
    .returning();
  return alert;
}

async function createDeviceToken(userId, overrides = {}) {
  const [row] = await db
    .insert(schema.deviceTokens)
    .values({
      userId,
      token: overrides.token || `test-token-${Math.random().toString(36).slice(2)}`,
      platform: overrides.platform || 'android',
    })
    .returning();
  return row;
}

module.exports = {
  db,
  schema,
  config,
  resetDb,
  createUser,
  createCompetition,
  joinCompetition,
  createBlogPost,
  createAlert,
  createDeviceToken,
  nextPhone,
};
