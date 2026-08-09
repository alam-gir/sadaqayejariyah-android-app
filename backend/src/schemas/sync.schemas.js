'use strict';

const { z } = require('zod');

const batchSubmissionItemSchema = z.object({
  competitionId: z.string().uuid(),
  epochDayLocal: z.number().int().optional(),
  count: z.number().int().min(0).max(1000000),
  clientSubmissionId: z.string().uuid(),
});

const batchSubmissionsSchema = z.object({
  submissions: z.array(batchSubmissionItemSchema).min(1).max(500),
});

const syncCompetitionsQuerySchema = z.object({
  since: z.string().datetime({ offset: true }).optional(),
});

module.exports = { batchSubmissionsSchema, syncCompetitionsQuerySchema };
