'use strict';

const { z } = require('zod');

const uuidSchema = z.string().uuid();

const idParamSchema = z.object({ id: uuidSchema });
const competitionUserParamSchema = z.object({ id: uuidSchema, userId: uuidSchema });
const competitionCorrectionParamSchema = z.object({ id: uuidSchema, cid: uuidSchema });

const dateOnlySchema = z
  .string()
  .regex(/^\d{4}-\d{2}-\d{2}$/, 'Date must be in YYYY-MM-DD format.');

const createCompetitionSchema = z.object({
  title: z.string().trim().min(1).max(300),
  description: z.string().trim().max(5000).nullable().optional(),
  bannerImageUrl: z.string().trim().url().max(2000).nullable().optional(),
  startDate: dateOnlySchema,
  endDate: dateOnlySchema,
  dailySubmissionLimit: z.enum(['once', 'unlimited']).optional(),
  allowLateSubmissions: z.boolean().optional(),
  lateGraceDays: z.number().int().min(0).max(365).optional(),
  minCountToAppear: z.number().int().min(0).nullable().optional(),
  leaderboardVisibility: z.enum(['public', 'participants_only', 'hidden']).optional(),
  adminState: z.enum(['draft', 'active', 'archived']).optional(),
});

const updateCompetitionSchema = createCompetitionSchema.partial();

const archiveCompetitionSchema = z.object({}).optional();

const banParticipantSchema = z.object({
  banned: z.boolean(),
});

const blockUserSchema = z.object({
  blocked: z.boolean(),
});

const submitSchema = z.object({
  count: z.number().int().min(0).max(1000000),
  clientSubmissionId: z.string().uuid().optional(),
  // Accepted for client bookkeeping/debugging only — the server always
  // computes the authoritative epoch_day from its own UTC clock; this
  // value is never trusted as the day of record.
  epochDayLocal: z.number().int().optional(),
});

const leaderboardQuerySchema = z.object({
  period: z.enum(['daily', 'weekly', 'all_time']).optional().default('all_time'),
});

const createCorrectionSchema = z.object({
  targetEpochDay: z.number().int(),
  type: z.enum(['add', 'subtract']),
  amount: z.number().int().min(0),
  reason: z.string().trim().min(1).max(2000),
});

const approveCorrectionSchema = z.object({
  modifiedAmount: z.number().int().min(0).optional(),
});

const rejectCorrectionSchema = z.object({
  reason: z.string().trim().min(1).max(2000),
});

const adjustSchema = z.object({
  userId: uuidSchema,
  epochDay: z.number().int(),
  newCount: z.number().int().min(0).max(1000000),
  reason: z.string().trim().min(1).max(2000),
});

const createAnnouncementSchema = z.object({
  title: z.string().trim().min(1).max(300),
  body: z.string().trim().min(1).max(10000),
  sendPush: z.boolean().optional(),
});

const updateAnnouncementSchema = createAnnouncementSchema.partial();

const announcementParamSchema = z.object({ id: uuidSchema, announcementId: uuidSchema });

module.exports = {
  uuidSchema,
  idParamSchema,
  competitionUserParamSchema,
  competitionCorrectionParamSchema,
  announcementParamSchema,
  createCompetitionSchema,
  updateCompetitionSchema,
  archiveCompetitionSchema,
  banParticipantSchema,
  blockUserSchema,
  submitSchema,
  leaderboardQuerySchema,
  createCorrectionSchema,
  approveCorrectionSchema,
  rejectCorrectionSchema,
  adjustSchema,
  createAnnouncementSchema,
  updateAnnouncementSchema,
};
