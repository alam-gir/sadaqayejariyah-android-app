'use strict';

const { computeCompetitionState } = require('./competitionState');
const { computeAlertState } = require('./alertState');

/** Never spread a raw Prisma user row into a response — always go through this. */
function serializeUser(user) {
  return {
    id: user.id,
    phone: user.phone,
    name: user.name,
    role: user.role,
    isBlocked: user.isBlocked,
    avatarUrl: user.avatarUrl,
    createdAt: user.createdAt,
    updatedAt: user.updatedAt,
  };
}

function serializeCompetition(competition, nowUtc = new Date()) {
  return {
    id: competition.id,
    title: competition.title,
    description: competition.description,
    bannerImageUrl: competition.bannerImageUrl,
    adminState: competition.adminState,
    state: computeCompetitionState(competition, nowUtc),
    startDate: toDateOnly(competition.startDate),
    endDate: toDateOnly(competition.endDate),
    dailySubmissionLimit: competition.dailySubmissionLimit,
    allowLateSubmissions: competition.allowLateSubmissions,
    lateGraceDays: competition.lateGraceDays,
    minCountToAppear: competition.minCountToAppear,
    leaderboardVisibility: competition.leaderboardVisibility,
    createdBy: competition.createdBy,
    createdAt: competition.createdAt,
    updatedAt: competition.updatedAt,
  };
}

function serializeSubmission(submission) {
  return {
    id: submission.id,
    competitionId: submission.competitionId,
    userId: submission.userId,
    epochDay: submission.epochDay,
    count: submission.count,
    source: submission.source,
    clientSubmissionId: submission.clientSubmissionId,
    createdAt: submission.createdAt,
    updatedAt: submission.updatedAt,
  };
}

function serializeCorrection(correction) {
  return {
    id: correction.id,
    competitionId: correction.competitionId,
    userId: correction.userId,
    targetEpochDay: correction.targetEpochDay,
    type: correction.type,
    amount: correction.amount,
    reason: correction.reason,
    status: correction.status,
    modifiedAmount: correction.modifiedAmount,
    adminNote: correction.adminNote,
    reviewedBy: correction.reviewedBy,
    createdAt: correction.createdAt,
    reviewedAt: correction.reviewedAt,
  };
}

function serializeAnnouncement(announcement) {
  return {
    id: announcement.id,
    competitionId: announcement.competitionId,
    title: announcement.title,
    body: announcement.body,
    sendPush: announcement.sendPush,
    createdBy: announcement.createdBy,
    createdAt: announcement.createdAt,
  };
}

function serializeBlogPost(post) {
  return {
    id: post.id,
    titleEn: post.titleEn,
    titleBn: post.titleBn,
    excerptEn: post.excerptEn,
    excerptBn: post.excerptBn,
    contentEn: post.contentEn,
    contentBn: post.contentBn,
    category: post.category,
    coverImageUrl: post.coverImageUrl,
    author: post.author,
    readTimeMinutes: post.readTimeMinutes,
    isPublished: post.isPublished,
    likeCount: post.likeCount,
    createdBy: post.createdBy,
    createdAt: post.createdAt,
    updatedAt: post.updatedAt,
  };
}

function serializeAlert(alert, nowUtc = new Date()) {
  return {
    id: alert.id,
    title: alert.title,
    message: alert.message,
    imageUrl: alert.imageUrl,
    frequency: alert.frequency,
    state: computeAlertState(alert, nowUtc),
    startAt: alert.startAt,
    endAt: alert.endAt,
    isActive: alert.isActive,
    createdBy: alert.createdBy,
    createdAt: alert.createdAt,
    updatedAt: alert.updatedAt,
  };
}

/** `isRead` is computed by the caller (a join against notification_reads) and passed in — this
 * serializer doesn't query anything itself, matching every other serializer in this file. */
function serializeNotification(notification, isRead) {
  return {
    id: notification.id,
    type: notification.type,
    titleEn: notification.titleEn,
    titleBn: notification.titleBn,
    bodyEn: notification.bodyEn,
    bodyBn: notification.bodyBn,
    entityId: notification.entityId,
    isRead: Boolean(isRead),
    createdAt: notification.createdAt,
  };
}

function toDateOnly(date) {
  if (!date) return null;
  return date.toISOString().slice(0, 10);
}

module.exports = {
  serializeUser,
  serializeCompetition,
  serializeSubmission,
  serializeCorrection,
  serializeAnnouncement,
  serializeBlogPost,
  serializeAlert,
  serializeNotification,
};
