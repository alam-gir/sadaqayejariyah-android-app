'use strict';

const express = require('express');
const { eq, and, ne, gte, lte, inArray, asc, desc, sql } = require('drizzle-orm');
const db = require('../lib/db');
const {
  competitions,
  competitionParticipants,
  competitionSubmissions,
  submissionAuditLog,
  competitionCorrections,
  competitionAnnouncements,
  users,
} = require('../db/schema');
const { Errors } = require('../lib/errors');
const { requireAuth, requireAdmin, requireNotBlocked } = require('../middleware/auth');
const { validateBody, validateQuery, validateParams } = require('../middleware/validate');
const {
  idParamSchema,
  competitionUserParamSchema,
  competitionCorrectionParamSchema,
  announcementParamSchema,
  createCompetitionSchema,
  updateCompetitionSchema,
  banParticipantSchema,
  submitSchema,
  leaderboardQuerySchema,
  createCorrectionSchema,
  approveCorrectionSchema,
  rejectCorrectionSchema,
  createAnnouncementSchema,
  updateAnnouncementSchema,
} = require('../schemas/competition.schemas');
const {
  serializeCompetition,
  serializeSubmission,
  serializeCorrection,
  serializeAnnouncement,
} = require('../lib/serializers');
const { acceptSubmission } = require('../lib/submissionService');
const { epochDayFromDate } = require('../lib/epochDay');
const { notifyAll, notifyUser, notifyUsers } = require('../lib/notifications');

const router = express.Router();

// requireNotBlocked is applied on every authenticated route in this file,
// not only at login — a blocked user's token stops working the moment
// they're blocked, on every route, immediately.
router.use(requireAuth, requireNotBlocked);

function parseDateOnly(str) {
  // Stored as a UTC-midnight DATE; interpreting the YYYY-MM-DD string as
  // UTC keeps start/end dates timezone-independent, consistent with
  // epoch_day being UTC-anchored elsewhere.
  return new Date(`${str}T00:00:00.000Z`);
}

async function loadCompetitionOr404(id) {
  const [competition] = await db.select().from(competitions).where(eq(competitions.id, id));
  if (!competition) throw Errors.notFound('Competition not found.');
  return competition;
}

/**
 * Non-admins never see 'draft' competitions — they haven't been published
 * yet. This is a judgment call (the spec doesn't explicitly state
 * visibility rules for drafts) but is the only reading consistent with
 * `admin_state` having a 'draft' value at all.
 */
function visibleToRole(competition, role) {
  return role === 'admin' || competition.adminState !== 'draft';
}

// ---- Competition CRUD -------------------------------------------------

// GET /api/competitions
router.get('/', async (req, res, next) => {
  try {
    const whereClause = req.user.role === 'admin' ? undefined : ne(competitions.adminState, 'draft');
    const rows = await db.select().from(competitions).where(whereClause).orderBy(desc(competitions.createdAt));
    const now = new Date();
    // Bare array — matches the Android client's `Response<List<CompetitionDto>>` exactly.
    res.status(200).json(rows.map((c) => serializeCompetition(c, now)));
  } catch (err) {
    next(err);
  }
});

// GET /api/competitions/:id
router.get('/:id', validateParams(idParamSchema), async (req, res, next) => {
  try {
    const competition = await loadCompetitionOr404(req.params.id);
    if (!visibleToRole(competition, req.user.role)) {
      throw Errors.notFound('Competition not found.');
    }
    res.status(200).json(serializeCompetition(competition));
  } catch (err) {
    next(err);
  }
});

// POST /api/competitions
router.post('/', requireAdmin, validateBody(createCompetitionSchema), async (req, res, next) => {
  try {
    const body = req.body;
    const [competition] = await db
      .insert(competitions)
      .values({
        title: body.title,
        description: body.description ?? null,
        bannerImageUrl: body.bannerImageUrl ?? null,
        startDate: parseDateOnly(body.startDate),
        endDate: parseDateOnly(body.endDate),
        ...(body.dailySubmissionLimit !== undefined ? { dailySubmissionLimit: body.dailySubmissionLimit } : {}),
        ...(body.allowLateSubmissions !== undefined ? { allowLateSubmissions: body.allowLateSubmissions } : {}),
        ...(body.lateGraceDays !== undefined ? { lateGraceDays: body.lateGraceDays } : {}),
        minCountToAppear: body.minCountToAppear ?? null,
        ...(body.leaderboardVisibility !== undefined ? { leaderboardVisibility: body.leaderboardVisibility } : {}),
        ...(body.adminState !== undefined ? { adminState: body.adminState } : {}),
        createdBy: req.user.id,
      })
      .returning();

    // Broadcast only for a competition published straight to 'active' — not one left as
    // 'draft', which by definition nobody should know about yet.
    if (competition.adminState === 'active') {
      await notifyAll({
        type: 'competition',
        titleEn: 'New competition',
        titleBn: 'নতুন প্রতিযোগিতা',
        bodyEn: competition.title,
        bodyBn: competition.title,
        entityId: competition.id,
      });
    }

    res.status(201).json(serializeCompetition(competition));
  } catch (err) {
    next(err);
  }
});

// PUT /api/competitions/:id
router.put(
  '/:id',
  requireAdmin,
  validateParams(idParamSchema),
  validateBody(updateCompetitionSchema),
  async (req, res, next) => {
    try {
      const existing = await loadCompetitionOr404(req.params.id);
      const body = req.body;
      const patch = {
        ...(body.title !== undefined ? { title: body.title } : {}),
        ...(body.description !== undefined ? { description: body.description } : {}),
        ...(body.bannerImageUrl !== undefined ? { bannerImageUrl: body.bannerImageUrl } : {}),
        ...(body.startDate !== undefined ? { startDate: parseDateOnly(body.startDate) } : {}),
        ...(body.endDate !== undefined ? { endDate: parseDateOnly(body.endDate) } : {}),
        ...(body.dailySubmissionLimit !== undefined
          ? { dailySubmissionLimit: body.dailySubmissionLimit }
          : {}),
        ...(body.allowLateSubmissions !== undefined
          ? { allowLateSubmissions: body.allowLateSubmissions }
          : {}),
        ...(body.lateGraceDays !== undefined ? { lateGraceDays: body.lateGraceDays } : {}),
        ...(body.minCountToAppear !== undefined ? { minCountToAppear: body.minCountToAppear } : {}),
        ...(body.leaderboardVisibility !== undefined
          ? { leaderboardVisibility: body.leaderboardVisibility }
          : {}),
        ...(body.adminState !== undefined ? { adminState: body.adminState } : {}),
      };
      // updateCompetitionSchema allows an empty `{}` body (no "at least one
      // field" refine) — an empty SET clause isn't valid SQL, so a no-op
      // patch just returns the row unchanged instead of issuing an UPDATE.
      const [competition] =
        Object.keys(patch).length > 0
          ? await db.update(competitions).set(patch).where(eq(competitions.id, req.params.id)).returning()
          : [existing];

      // Same broadcast as creation, fired on the transition INTO 'active' (the common
      // create-as-draft-then-publish workflow) — not on every edit of an already-active
      // competition, which would spam a push for every unrelated field tweak.
      if (existing.adminState !== 'active' && competition.adminState === 'active') {
        await notifyAll({
          type: 'competition',
          titleEn: 'New competition',
          titleBn: 'নতুন প্রতিযোগিতা',
          bodyEn: competition.title,
          bodyBn: competition.title,
          entityId: competition.id,
        });
      }

      res.status(200).json(serializeCompetition(competition));
    } catch (err) {
      next(err);
    }
  }
);

// POST /api/competitions/:id/archive
router.post('/:id/archive', requireAdmin, validateParams(idParamSchema), async (req, res, next) => {
  try {
    await loadCompetitionOr404(req.params.id);
    const [competition] = await db
      .update(competitions)
      .set({ adminState: 'archived' })
      .where(eq(competitions.id, req.params.id))
      .returning();
    res.status(200).json(serializeCompetition(competition));
  } catch (err) {
    next(err);
  }
});

// ---- Participation ------------------------------------------------------

// POST /api/competitions/:id/join — idempotent.
router.post('/:id/join', validateParams(idParamSchema), async (req, res, next) => {
  try {
    const competition = await loadCompetitionOr404(req.params.id);
    if (!visibleToRole(competition, req.user.role)) {
      throw Errors.notFound('Competition not found.');
    }

    // Equivalent to Prisma's upsert({ update: {} }): if already joined,
    // leave the row (including isBanned) completely untouched —
    // onConflictDoNothing() does exactly that, so joining never un-bans
    // someone. Falls back to re-reading the existing row since a skipped
    // conflict returns nothing from RETURNING.
    const [inserted] = await db
      .insert(competitionParticipants)
      .values({ competitionId: competition.id, userId: req.user.id })
      .onConflictDoNothing({
        target: [competitionParticipants.competitionId, competitionParticipants.userId],
      })
      .returning();

    let participant = inserted;
    if (!participant) {
      [participant] = await db
        .select()
        .from(competitionParticipants)
        .where(
          and(
            eq(competitionParticipants.competitionId, competition.id),
            eq(competitionParticipants.userId, req.user.id)
          )
        );
    }

    res.status(200).json({ participant: { ...participant, competitionId: competition.id } });
  } catch (err) {
    next(err);
  }
});

// GET /api/competitions/:id/participants
router.get(
  '/:id/participants',
  requireAdmin,
  validateParams(idParamSchema),
  async (req, res, next) => {
    try {
      await loadCompetitionOr404(req.params.id);
      const rows = await db
        .select({
          userId: competitionParticipants.userId,
          name: users.name,
          phone: users.phone,
          isBanned: competitionParticipants.isBanned,
          joinedAt: competitionParticipants.joinedAt,
        })
        .from(competitionParticipants)
        .innerJoin(users, eq(competitionParticipants.userId, users.id))
        .where(eq(competitionParticipants.competitionId, req.params.id))
        .orderBy(asc(competitionParticipants.joinedAt));
      // Bare array of flat objects — matches the Android client's ParticipantDto exactly
      // (verified against a running instance of this endpoint, not just spec prose).
      res.status(200).json(rows);
    } catch (err) {
      next(err);
    }
  }
);

// POST /api/competitions/:id/participants/:userId/ban
router.post(
  '/:id/participants/:userId/ban',
  requireAdmin,
  validateParams(competitionUserParamSchema),
  validateBody(banParticipantSchema),
  async (req, res, next) => {
    try {
      const { id: competitionId, userId } = req.params;
      await loadCompetitionOr404(competitionId);

      const [participant] = await db
        .select()
        .from(competitionParticipants)
        .where(
          and(
            eq(competitionParticipants.competitionId, competitionId),
            eq(competitionParticipants.userId, userId)
          )
        );
      if (!participant) throw Errors.notParticipant();

      const [updated] = await db
        .update(competitionParticipants)
        .set({ isBanned: req.body.banned })
        .where(
          and(
            eq(competitionParticipants.competitionId, competitionId),
            eq(competitionParticipants.userId, userId)
          )
        )
        .returning();
      res.status(200).json({ participant: updated });
    } catch (err) {
      next(err);
    }
  }
);

// ---- Submissions ----------------------------------------------------------

// POST /api/competitions/:id/submissions
router.post(
  '/:id/submissions',
  validateParams(idParamSchema),
  validateBody(submitSchema),
  async (req, res, next) => {
    try {
      const submission = await acceptSubmission({
        competitionId: req.params.id,
        userId: req.user.id,
        count: req.body.count,
        clientSubmissionId: req.body.clientSubmissionId,
      });
      res.status(200).json(serializeSubmission(submission));
    } catch (err) {
      next(err);
    }
  }
);

// GET /api/competitions/:id/submissions/me
router.get('/:id/submissions/me', validateParams(idParamSchema), async (req, res, next) => {
  try {
    await loadCompetitionOr404(req.params.id);
    const submissions = await db
      .select()
      .from(competitionSubmissions)
      .where(
        and(eq(competitionSubmissions.competitionId, req.params.id), eq(competitionSubmissions.userId, req.user.id))
      )
      .orderBy(asc(competitionSubmissions.epochDay));
    res.status(200).json(submissions.map(serializeSubmission));
  } catch (err) {
    next(err);
  }
});

// ---- Leaderboard ------------------------------------------------------

// GET /api/competitions/:id/leaderboard?period=daily|weekly|all_time
router.get(
  '/:id/leaderboard',
  validateParams(idParamSchema),
  validateQuery(leaderboardQuerySchema),
  async (req, res, next) => {
    try {
      const competition = await loadCompetitionOr404(req.params.id);
      if (!visibleToRole(competition, req.user.role)) {
        throw Errors.notFound('Competition not found.');
      }

      if (competition.leaderboardVisibility === 'hidden' && req.user.role !== 'admin') {
        throw Errors.forbidden('The leaderboard for this competition is hidden.');
      }

      if (competition.leaderboardVisibility === 'participants_only' && req.user.role !== 'admin') {
        const [participant] = await db
          .select()
          .from(competitionParticipants)
          .where(
            and(
              eq(competitionParticipants.competitionId, competition.id),
              eq(competitionParticipants.userId, req.user.id)
            )
          );
        if (!participant) throw Errors.notParticipant();
      }

      const { period } = req.query;
      const now = new Date();
      const todayEpochDay = epochDayFromDate(now);

      let epochDayFilter;
      if (period === 'daily') {
        epochDayFilter = eq(competitionSubmissions.epochDay, todayEpochDay);
      } else if (period === 'weekly') {
        epochDayFilter = and(
          gte(competitionSubmissions.epochDay, todayEpochDay - 6),
          lte(competitionSubmissions.epochDay, todayEpochDay)
        );
      } else {
        epochDayFilter = undefined; // all_time
      }

      // Banned participants are excluded from every leaderboard query, by
      // construction: we resolve the non-banned participant id set first
      // and filter submissions down to it before aggregating.
      const nonBannedParticipants = await db
        .select({ userId: competitionParticipants.userId })
        .from(competitionParticipants)
        .where(
          and(eq(competitionParticipants.competitionId, competition.id), eq(competitionParticipants.isBanned, false))
        );
      const eligibleUserIds = nonBannedParticipants.map((p) => p.userId);

      if (eligibleUserIds.length === 0) {
        return res.status(200).json([]);
      }

      const grouped = await db
        .select({
          userId: competitionSubmissions.userId,
          total: sql`sum(${competitionSubmissions.count})`.mapWith(Number).as('total'),
        })
        .from(competitionSubmissions)
        .where(
          and(
            eq(competitionSubmissions.competitionId, competition.id),
            inArray(competitionSubmissions.userId, eligibleUserIds),
            epochDayFilter
          )
        )
        .groupBy(competitionSubmissions.userId);

      const minCount = competition.minCountToAppear ?? 0;
      const filtered = grouped
        .map((g) => ({ userId: g.userId, total: g.total ?? 0 }))
        .filter((g) => g.total >= minCount)
        .sort((a, b) => b.total - a.total);

      const userRows =
        filtered.length > 0
          ? await db.select().from(users).where(inArray(users.id, filtered.map((f) => f.userId)))
          : [];
      const usersById = new Map(userRows.map((u) => [u.id, u]));

      const leaderboard = filtered.map((entry, index) => {
        const user = usersById.get(entry.userId);
        return {
          rank: index + 1,
          userId: entry.userId,
          name: user ? user.name : null,
          avatarUrl: user ? user.avatarUrl : null,
          total: entry.total,
        };
      });

      // Bare array — matches the Android client's `Response<List<LeaderboardEntryDto>>`
      // exactly (the client already knows which `period` it asked for).
      res.status(200).json(leaderboard);
    } catch (err) {
      next(err);
    }
  }
);

// ---- Corrections ------------------------------------------------------

// GET /api/competitions/:id/corrections — user: own only; admin: all.
router.get('/:id/corrections', validateParams(idParamSchema), async (req, res, next) => {
  try {
    await loadCompetitionOr404(req.params.id);
    const whereClause =
      req.user.role === 'admin'
        ? eq(competitionCorrections.competitionId, req.params.id)
        : and(eq(competitionCorrections.competitionId, req.params.id), eq(competitionCorrections.userId, req.user.id));

    const corrections = await db
      .select()
      .from(competitionCorrections)
      .where(whereClause)
      .orderBy(desc(competitionCorrections.createdAt));
    res.status(200).json(corrections.map(serializeCorrection));
  } catch (err) {
    next(err);
  }
});

// POST /api/competitions/:id/corrections — user creates.
router.post(
  '/:id/corrections',
  validateParams(idParamSchema),
  validateBody(createCorrectionSchema),
  async (req, res, next) => {
    try {
      const competitionId = req.params.id;
      await loadCompetitionOr404(competitionId);

      const [participant] = await db
        .select()
        .from(competitionParticipants)
        .where(
          and(eq(competitionParticipants.competitionId, competitionId), eq(competitionParticipants.userId, req.user.id))
        );
      if (!participant) throw Errors.notParticipant();

      const [correction] = await db
        .insert(competitionCorrections)
        .values({
          competitionId,
          userId: req.user.id,
          targetEpochDay: req.body.targetEpochDay,
          type: req.body.type,
          amount: req.body.amount,
          reason: req.body.reason,
        })
        .returning();
      res.status(201).json(serializeCorrection(correction));
    } catch (err) {
      next(err);
    }
  }
);

// POST /api/competitions/:id/corrections/:cid/approve
router.post(
  '/:id/corrections/:cid/approve',
  requireAdmin,
  validateParams(competitionCorrectionParamSchema),
  validateBody(approveCorrectionSchema),
  async (req, res, next) => {
    try {
      const { id: competitionId, cid } = req.params;
      const [correction] = await db.select().from(competitionCorrections).where(eq(competitionCorrections.id, cid));
      if (!correction || correction.competitionId !== competitionId) {
        throw Errors.notFound('Correction not found.');
      }
      if (correction.status !== 'pending') {
        throw Errors.conflict('CORRECTION_ALREADY_REVIEWED', 'This correction has already been reviewed.');
      }

      const appliedAmount = req.body.modifiedAmount ?? correction.amount;
      const delta = correction.type === 'add' ? appliedAmount : -appliedAmount;
      // The delta is applied to `target_epoch_day` — the day the
      // correction is actually about — never to "today." This is the
      // exact bug the spec calls out: corrections used to always land on
      // today's row regardless of which day they were correcting.
      const targetEpochDay = correction.targetEpochDay;

      const result = await db.transaction(async (tx) => {
        const [existing] = await tx
          .select()
          .from(competitionSubmissions)
          .where(
            and(
              eq(competitionSubmissions.competitionId, competitionId),
              eq(competitionSubmissions.userId, correction.userId),
              eq(competitionSubmissions.epochDay, targetEpochDay)
            )
          );
        const previousCount = existing ? existing.count : 0;
        const newCount = previousCount + delta;

        if (newCount < 0) {
          throw Errors.conflict(
            'CORRECTION_WOULD_UNDERFLOW',
            `Applying this correction would make the day's count negative (${previousCount} ${
              delta >= 0 ? '+' : ''
            }${delta}).`
          );
        }

        const [submission] = await tx
          .insert(competitionSubmissions)
          .values({
            competitionId,
            userId: correction.userId,
            epochDay: targetEpochDay,
            count: newCount,
            source: 'admin_adjustment',
          })
          .onConflictDoUpdate({
            target: [
              competitionSubmissions.competitionId,
              competitionSubmissions.userId,
              competitionSubmissions.epochDay,
            ],
            set: {
              count: newCount,
              source: 'admin_adjustment',
            },
          })
          .returning();

        // A correction approval is also an admin score override in
        // substance, so it gets the same audit trail as /admin/.../adjust.
        await tx.insert(submissionAuditLog).values({
          submissionId: submission.id,
          changedByAdminId: req.user.id,
          previousCount,
          newCount,
          reason: `Correction ${correction.id} approved: ${correction.reason}`,
        });

        const [updatedCorrection] = await tx
          .update(competitionCorrections)
          .set({
            status: 'approved',
            modifiedAmount: req.body.modifiedAmount ?? null,
            reviewedBy: req.user.id,
            reviewedAt: new Date(),
          })
          .where(eq(competitionCorrections.id, correction.id))
          .returning();

        return { submission, correction: updatedCorrection };
      });

      await notifyUser(correction.userId, {
        type: 'correction',
        titleEn: 'Correction approved',
        titleBn: 'সংশোধন অনুমোদিত',
        bodyEn: 'Your submission correction was approved.',
        bodyBn: 'আপনার জমার সংশোধন অনুমোদিত হয়েছে।',
        entityId: competitionId,
      });

      // Bare correction object — matches the Android client's `Response<CorrectionDto>`.
      // The corrected submission itself isn't returned here; the client refreshes
      // submissions/leaderboard separately after an approval, same as any other admin action.
      res.status(200).json(serializeCorrection(result.correction));
    } catch (err) {
      next(err);
    }
  }
);

// POST /api/competitions/:id/corrections/:cid/reject
router.post(
  '/:id/corrections/:cid/reject',
  requireAdmin,
  validateParams(competitionCorrectionParamSchema),
  validateBody(rejectCorrectionSchema),
  async (req, res, next) => {
    try {
      const { id: competitionId, cid } = req.params;
      const [correction] = await db.select().from(competitionCorrections).where(eq(competitionCorrections.id, cid));
      if (!correction || correction.competitionId !== competitionId) {
        throw Errors.notFound('Correction not found.');
      }
      if (correction.status !== 'pending') {
        throw Errors.conflict('CORRECTION_ALREADY_REVIEWED', 'This correction has already been reviewed.');
      }

      const [updated] = await db
        .update(competitionCorrections)
        .set({
          status: 'rejected',
          adminNote: req.body.reason,
          reviewedBy: req.user.id,
          reviewedAt: new Date(),
        })
        .where(eq(competitionCorrections.id, correction.id))
        .returning();

      await notifyUser(correction.userId, {
        type: 'correction',
        titleEn: 'Correction rejected',
        titleBn: 'সংশোধন প্রত্যাখ্যাত',
        bodyEn: 'Your submission correction was rejected.',
        bodyBn: 'আপনার জমার সংশোধন প্রত্যাখ্যান করা হয়েছে।',
        entityId: competitionId,
      });

      res.status(200).json(serializeCorrection(updated));
    } catch (err) {
      next(err);
    }
  }
);

// ---- Announcements ------------------------------------------------------

// GET /api/competitions/:id/announcements
router.get('/:id/announcements', validateParams(idParamSchema), async (req, res, next) => {
  try {
    await loadCompetitionOr404(req.params.id);
    const announcements = await db
      .select()
      .from(competitionAnnouncements)
      .where(eq(competitionAnnouncements.competitionId, req.params.id))
      .orderBy(desc(competitionAnnouncements.createdAt));
    res.status(200).json(announcements.map(serializeAnnouncement));
  } catch (err) {
    next(err);
  }
});

// POST /api/competitions/:id/announcements
router.post(
  '/:id/announcements',
  requireAdmin,
  validateParams(idParamSchema),
  validateBody(createAnnouncementSchema),
  async (req, res, next) => {
    try {
      await loadCompetitionOr404(req.params.id);
      const [announcement] = await db
        .insert(competitionAnnouncements)
        .values({
          competitionId: req.params.id,
          title: req.body.title,
          body: req.body.body,
          sendPush: req.body.sendPush ?? false,
          createdBy: req.user.id,
        })
        .returning();

      // Only the competition's own participants get this — not every user, unlike a new
      // competition or blog post — and only when the admin actually asked for a push, not
      // every announcement (some are just informational text on the competition page).
      if (announcement.sendPush) {
        const participants = await db
          .select({ userId: competitionParticipants.userId })
          .from(competitionParticipants)
          .where(eq(competitionParticipants.competitionId, req.params.id));
        await notifyUsers(
          participants.map((p) => p.userId),
          {
            type: 'announcement',
            titleEn: announcement.title,
            titleBn: announcement.title,
            bodyEn: announcement.body,
            bodyBn: announcement.body,
            entityId: req.params.id,
          }
        );
      }

      res.status(201).json(serializeAnnouncement(announcement));
    } catch (err) {
      next(err);
    }
  }
);

// PUT /api/competitions/:id/announcements/:announcementId
router.put(
  '/:id/announcements/:announcementId',
  requireAdmin,
  validateParams(announcementParamSchema),
  validateBody(updateAnnouncementSchema),
  async (req, res, next) => {
    try {
      const { id: competitionId, announcementId } = req.params;
      const [existing] = await db
        .select()
        .from(competitionAnnouncements)
        .where(eq(competitionAnnouncements.id, announcementId));
      if (!existing || existing.competitionId !== competitionId) {
        throw Errors.notFound('Announcement not found.');
      }
      const patch = {
        ...(req.body.title !== undefined ? { title: req.body.title } : {}),
        ...(req.body.body !== undefined ? { body: req.body.body } : {}),
        ...(req.body.sendPush !== undefined ? { sendPush: req.body.sendPush } : {}),
      };
      // updateAnnouncementSchema allows an empty `{}` body — skip the
      // UPDATE (which would otherwise have an empty, invalid SET clause)
      // and return the row unchanged.
      const [updated] =
        Object.keys(patch).length > 0
          ? await db
              .update(competitionAnnouncements)
              .set(patch)
              .where(eq(competitionAnnouncements.id, announcementId))
              .returning()
          : [existing];
      res.status(200).json({ announcement: serializeAnnouncement(updated) });
    } catch (err) {
      next(err);
    }
  }
);

// DELETE /api/competitions/:id/announcements/:announcementId
router.delete(
  '/:id/announcements/:announcementId',
  requireAdmin,
  validateParams(announcementParamSchema),
  async (req, res, next) => {
    try {
      const { id: competitionId, announcementId } = req.params;
      const [existing] = await db
        .select()
        .from(competitionAnnouncements)
        .where(eq(competitionAnnouncements.id, announcementId));
      if (!existing || existing.competitionId !== competitionId) {
        throw Errors.notFound('Announcement not found.');
      }
      await db.delete(competitionAnnouncements).where(eq(competitionAnnouncements.id, announcementId));
      res.status(204).send();
    } catch (err) {
      next(err);
    }
  }
);

module.exports = router;
