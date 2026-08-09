'use strict';

const request = require('supertest');
const { eq, and } = require('drizzle-orm');
const buildApp = require('../app');
const {
  db,
  schema,
  resetDb,
  createUser,
  createCompetition,
  joinCompetition,
} = require('./helpers');
const { epochDayFromDate } = require('../lib/epochDay');

const app = buildApp();

beforeEach(async () => {
  await resetDb();
});

afterAll(async () => {
  await db.$client.end();
});

describe('POST /api/competitions/:id/corrections/:cid/approve', () => {
  test(
    '(d) approving a correction with a target_epoch_day different from today modifies THAT day\'s row, ' +
      'not today\'s row',
    async () => {
      const { user: admin, accessToken: adminToken } = await createUser({ role: 'admin' });
      const { user, accessToken: userToken } = await createUser();
      const competition = await createCompetition({ creator: admin });
      await joinCompetition(competition.id, user.id);

      const today = epochDayFromDate(new Date());
      const targetDay = today - 5; // a day in the past, distinct from today

      // Seed an existing submission for both today and the target day, so
      // we can prove only the target day's row moves.
      await db.insert(schema.competitionSubmissions).values({
        competitionId: competition.id,
        userId: user.id,
        epochDay: today,
        count: 100,
        source: 'user',
      });
      await db.insert(schema.competitionSubmissions).values({
        competitionId: competition.id,
        userId: user.id,
        epochDay: targetDay,
        count: 40,
        source: 'user',
      });

      const createRes = await request(app)
        .post(`/api/competitions/${competition.id}/corrections`)
        .set('Authorization', `Bearer ${userToken}`)
        .send({ targetEpochDay: targetDay, type: 'add', amount: 25, reason: 'Missed logging a session' });
      expect(createRes.status).toBe(201);
      const correctionId = createRes.body.id;

      const approveRes = await request(app)
        .post(`/api/competitions/${competition.id}/corrections/${correctionId}/approve`)
        .set('Authorization', `Bearer ${adminToken}`)
        .send({});
      expect(approveRes.status).toBe(200);
      expect(approveRes.body.status).toBe('approved');
      // The corrected submission itself isn't in this response (the client refetches
      // submissions/leaderboard after any admin action) — proven directly against the
      // DB below instead, which is the stronger assertion anyway.

      const [todayRow] = await db
        .select()
        .from(schema.competitionSubmissions)
        .where(
          and(
            eq(schema.competitionSubmissions.competitionId, competition.id),
            eq(schema.competitionSubmissions.userId, user.id),
            eq(schema.competitionSubmissions.epochDay, today)
          )
        );
      const [targetRow] = await db
        .select()
        .from(schema.competitionSubmissions)
        .where(
          and(
            eq(schema.competitionSubmissions.competitionId, competition.id),
            eq(schema.competitionSubmissions.userId, user.id),
            eq(schema.competitionSubmissions.epochDay, targetDay)
          )
        );

      // Today's row must be completely untouched by a correction that was
      // about a different day — this is exactly the bug the spec calls
      // out ("correction approval always misapplied the delta to today").
      expect(todayRow.count).toBe(100);
      expect(targetRow.count).toBe(65);

      // Audit trail: the audit log entry is attached to the target day's
      // submission, not today's.
      const auditRows = await db
        .select()
        .from(schema.submissionAuditLog)
        .where(eq(schema.submissionAuditLog.submissionId, targetRow.id));
      expect(auditRows).toHaveLength(1);
      expect(auditRows[0].previousCount).toBe(40);
      expect(auditRows[0].newCount).toBe(65);
      expect(auditRows[0].changedByAdminId).toBe(admin.id);
    }
  );

  test('an already-reviewed correction cannot be approved again', async () => {
    const { user: admin, accessToken: adminToken } = await createUser({ role: 'admin' });
    const { user, accessToken: userToken } = await createUser();
    const competition = await createCompetition({ creator: admin });
    await joinCompetition(competition.id, user.id);

    const targetDay = epochDayFromDate(new Date()) - 1;
    const createRes = await request(app)
      .post(`/api/competitions/${competition.id}/corrections`)
      .set('Authorization', `Bearer ${userToken}`)
      .send({ targetEpochDay: targetDay, type: 'add', amount: 10, reason: 'reason' });

    const correctionId = createRes.body.id;

    await request(app)
      .post(`/api/competitions/${competition.id}/corrections/${correctionId}/approve`)
      .set('Authorization', `Bearer ${adminToken}`)
      .send({})
      .expect(200);

    const secondApprove = await request(app)
      .post(`/api/competitions/${competition.id}/corrections/${correctionId}/approve`)
      .set('Authorization', `Bearer ${adminToken}`)
      .send({});
    expect(secondApprove.status).toBe(409);
  });
});

describe('POST /api/admin/competitions/:id/adjust', () => {
  test('writes a submission_audit_log row with previous value, new value, admin id, and reason', async () => {
    const { user: admin, accessToken: adminToken } = await createUser({ role: 'admin' });
    const { user } = await createUser();
    const competition = await createCompetition({ creator: admin });
    await joinCompetition(competition.id, user.id);

    const epochDay = epochDayFromDate(new Date());
    await db.insert(schema.competitionSubmissions).values({
      competitionId: competition.id,
      userId: user.id,
      epochDay,
      count: 30,
      source: 'user',
    });

    const res = await request(app)
      .post(`/api/admin/competitions/${competition.id}/adjust`)
      .set('Authorization', `Bearer ${adminToken}`)
      .send({ userId: user.id, epochDay, newCount: 99, reason: 'Verified with paper log' });

    expect(res.status).toBe(200);
    expect(res.body.count).toBe(99);

    const auditRows = await db
      .select()
      .from(schema.submissionAuditLog)
      .where(eq(schema.submissionAuditLog.submissionId, res.body.id));
    expect(auditRows).toHaveLength(1);
    expect(auditRows[0].previousCount).toBe(30);
    expect(auditRows[0].newCount).toBe(99);
    expect(auditRows[0].changedByAdminId).toBe(admin.id);
    expect(auditRows[0].reason).toBe('Verified with paper log');
  });
});
