'use strict';

const express = require('express');
const { eq, and, ne, gt, asc } = require('drizzle-orm');
const db = require('../lib/db');
const { competitions, competitionParticipants, competitionAnnouncements } = require('../db/schema');
const { AppError } = require('../lib/errors');
const { requireAuth, requireNotBlocked } = require('../middleware/auth');
const { validateBody, validateQuery } = require('../middleware/validate');
const { batchSubmissionsSchema, syncCompetitionsQuerySchema } = require('../schemas/sync.schemas');
const { acceptSubmission } = require('../lib/submissionService');
const { serializeCompetition, serializeAnnouncement } = require('../lib/serializers');

const router = express.Router();

router.use(requireAuth, requireNotBlocked);

// POST /api/sync/submissions/batch
//
// Each item is processed independently through the exact same
// acceptSubmission() used by the interactive submit endpoint, so offline
// syncing can never accept something the live endpoint would reject (or
// vice versa). One item failing does not fail the batch — the client
// clears only the accepted clientSubmissionIds from its local outbox and
// keeps retrying/surfacing the rest.
router.post('/submissions/batch', validateBody(batchSubmissionsSchema), async (req, res, next) => {
  try {
    const results = [];
    for (const item of req.body.submissions) {
      try {
        await acceptSubmission({
          competitionId: item.competitionId,
          userId: req.user.id,
          count: item.count,
          clientSubmissionId: item.clientSubmissionId,
        });
        results.push({ clientSubmissionId: item.clientSubmissionId, status: 'accepted' });
      } catch (err) {
        const code = err instanceof AppError ? err.code : 'INTERNAL_ERROR';
        const reason = err instanceof AppError ? err.message : 'Unexpected error processing this item.';
        results.push({ clientSubmissionId: item.clientSubmissionId, status: 'rejected', reason, code });
      }
    }
    res.status(200).json({ results });
  } catch (err) {
    next(err);
  }
});

// GET /api/sync/competitions?since=<ISO timestamp>
//
// Cheap incremental pull for the background sync worker: competitions
// updated since `since`, this user's participant rows created since
// `since`, and announcements posted since `since`.
//
// Known limitation: competition_participants has no updated_at column in
// the spec's data model (only joined_at), so a ban/unban toggle on an
// existing participant row does not bump anything this endpoint can see.
// Full participant state is always available via
// GET /api/competitions/:id/participants (admin) — this endpoint is only
// a cheap delta, not a source of truth for ban status.
router.get('/competitions', validateQuery(syncCompetitionsQuerySchema), async (req, res, next) => {
  try {
    const since = req.query.since ? new Date(req.query.since) : new Date(0);
    const now = new Date();

    const competitionWhere =
      req.user.role === 'admin'
        ? gt(competitions.updatedAt, since)
        : and(gt(competitions.updatedAt, since), ne(competitions.adminState, 'draft'));

    const [competitionRows, participations, announcements] = await Promise.all([
      db.select().from(competitions).where(competitionWhere).orderBy(asc(competitions.updatedAt)),
      db
        .select()
        .from(competitionParticipants)
        .where(and(eq(competitionParticipants.userId, req.user.id), gt(competitionParticipants.joinedAt, since)))
        .orderBy(asc(competitionParticipants.joinedAt)),
      db
        .select()
        .from(competitionAnnouncements)
        .where(gt(competitionAnnouncements.createdAt, since))
        .orderBy(asc(competitionAnnouncements.createdAt)),
    ]);

    res.status(200).json({
      serverTime: now.toISOString(),
      competitions: competitionRows.map((c) => serializeCompetition(c, now)),
      participants: participations.map((p) => ({
        competitionId: p.competitionId,
        userId: p.userId,
        isBanned: p.isBanned,
        joinedAt: p.joinedAt,
      })),
      announcements: announcements.map(serializeAnnouncement),
    });
  } catch (err) {
    next(err);
  }
});

module.exports = router;
