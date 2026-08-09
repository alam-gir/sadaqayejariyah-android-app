'use strict';

const request = require('supertest');
const { eq, and } = require('drizzle-orm');
const buildApp = require('../app');
const { db, schema, resetDb, createUser, createCompetition, joinCompetition } = require('./helpers');

const app = buildApp();

async function submissionsFor(competitionId, userId) {
  return db
    .select()
    .from(schema.competitionSubmissions)
    .where(and(eq(schema.competitionSubmissions.competitionId, competitionId), eq(schema.competitionSubmissions.userId, userId)));
}

beforeEach(async () => {
  await resetDb();
});

afterAll(async () => {
  await db.$client.end();
});

describe('POST /api/competitions/:id/submissions — dailySubmissionLimit: "once"', () => {
  test(
    '(a) two concurrent submissions for the same user/competition/day converge to exactly one row — ' +
      'the winner gets 200, the loser gets 409 ALREADY_SUBMITTED_TODAY, never two rows and never a silent overwrite',
    async () => {
      const { user, accessToken } = await createUser();
      const competition = await createCompetition({ dailySubmissionLimit: 'once' });
      await joinCompetition(competition.id, user.id);

      // Fire two submissions "at the same time" for the same day. This is
      // the exact race the spec's UNIQUE(competition_id,user_id,epoch_day)
      // constraint targets: without it, this could produce two rows (no
      // unique constraint) or a lost update (check-then-insert in app
      // code). With "once", it must converge to exactly one row AND the
      // second writer must be told it lost, not silently overwritten.
      const [resA, resB] = await Promise.all([
        request(app)
          .post(`/api/competitions/${competition.id}/submissions`)
          .set('Authorization', `Bearer ${accessToken}`)
          .send({ count: 111 }),
        request(app)
          .post(`/api/competitions/${competition.id}/submissions`)
          .set('Authorization', `Bearer ${accessToken}`)
          .send({ count: 222 }),
      ]);

      const statuses = [resA.status, resB.status].sort();
      expect(statuses).toEqual([200, 409]);

      const winner = resA.status === 200 ? resA : resB;
      const loser = resA.status === 200 ? resB : resA;
      expect(loser.body.error.code).toBe('ALREADY_SUBMITTED_TODAY');

      const rows = await submissionsFor(competition.id, user.id);
      expect(rows).toHaveLength(1);
      expect(rows[0].count).toBe(winner.body.count);
    }
  );

  test('a second submission on the same day is rejected, not merged or overwritten — sequential, not raced', async () => {
    const { user, accessToken } = await createUser();
    const competition = await createCompetition({ dailySubmissionLimit: 'once' });
    await joinCompetition(competition.id, user.id);

    await request(app)
      .post(`/api/competitions/${competition.id}/submissions`)
      .set('Authorization', `Bearer ${accessToken}`)
      .send({ count: 40 })
      .expect(200);

    const second = await request(app)
      .post(`/api/competitions/${competition.id}/submissions`)
      .set('Authorization', `Bearer ${accessToken}`)
      .send({ count: 999 });
    expect(second.status).toBe(409);
    expect(second.body.error.code).toBe('ALREADY_SUBMITTED_TODAY');

    const [row] = await submissionsFor(competition.id, user.id);
    expect(row.count).toBe(40); // untouched by the rejected second attempt
  });
});

describe('POST /api/competitions/:id/submissions — dailySubmissionLimit: "unlimited"', () => {
  test('sequential same-day submissions accumulate into one row, not replace it', async () => {
    const { user, accessToken } = await createUser();
    const competition = await createCompetition({ dailySubmissionLimit: 'unlimited' });
    await joinCompetition(competition.id, user.id);

    await request(app)
      .post(`/api/competitions/${competition.id}/submissions`)
      .set('Authorization', `Bearer ${accessToken}`)
      .send({ count: 33 })
      .expect(200);
    const second = await request(app)
      .post(`/api/competitions/${competition.id}/submissions`)
      .set('Authorization', `Bearer ${accessToken}`)
      .send({ count: 33 });
    expect(second.status).toBe(200);
    expect(second.body.count).toBe(66); // accumulated, not replaced

    const rows = await submissionsFor(competition.id, user.id);
    expect(rows).toHaveLength(1); // still one row per day, count grew instead
    expect(rows[0].count).toBe(66);
  });

  test('concurrent same-day submissions both succeed and accumulate correctly — no lost update', async () => {
    const { user, accessToken } = await createUser();
    const competition = await createCompetition({ dailySubmissionLimit: 'unlimited' });
    await joinCompetition(competition.id, user.id);

    const [resA, resB] = await Promise.all([
      request(app)
        .post(`/api/competitions/${competition.id}/submissions`)
        .set('Authorization', `Bearer ${accessToken}`)
        .send({ count: 100 }),
      request(app)
        .post(`/api/competitions/${competition.id}/submissions`)
        .set('Authorization', `Bearer ${accessToken}`)
        .send({ count: 50 }),
    ]);

    expect(resA.status).toBe(200);
    expect(resB.status).toBe(200);

    const rows = await submissionsFor(competition.id, user.id);
    expect(rows).toHaveLength(1);
    // Both increments must land — 150, never 100 or 50 alone (a lost update
    // would mean Postgres's row-level increment isn't actually atomic).
    expect(rows[0].count).toBe(150);
  });

  test('accumulating past the 1,000,000 daily cap is rejected with a clean error, not a 500', async () => {
    const { user, accessToken } = await createUser();
    const competition = await createCompetition({ dailySubmissionLimit: 'unlimited' });
    await joinCompetition(competition.id, user.id);

    await request(app)
      .post(`/api/competitions/${competition.id}/submissions`)
      .set('Authorization', `Bearer ${accessToken}`)
      .send({ count: 999999 })
      .expect(200);

    const res = await request(app)
      .post(`/api/competitions/${competition.id}/submissions`)
      .set('Authorization', `Bearer ${accessToken}`)
      .send({ count: 10 });
    expect(res.status).toBe(400);
    expect(res.body.error.code).toBe('VALIDATION_ERROR');

    const [row] = await submissionsFor(competition.id, user.id);
    expect(row.count).toBe(999999); // the rejected accumulation never landed
  });
});

describe('POST /api/competitions/:id/submissions — shared rules regardless of daily limit', () => {
  test('(b) a banned participant cannot submit', async () => {
    const { user, accessToken } = await createUser();
    const competition = await createCompetition();
    await joinCompetition(competition.id, user.id, true /* isBanned */);

    const res = await request(app)
      .post(`/api/competitions/${competition.id}/submissions`)
      .set('Authorization', `Bearer ${accessToken}`)
      .send({ count: 50 });

    expect(res.status).toBe(403);
    expect(res.body.error.code).toBe('USER_BANNED');

    const rows = await submissionsFor(competition.id, user.id);
    expect(rows).toHaveLength(0);
  });

  test('(b) a banned participant is excluded from the leaderboard even with prior submissions', async () => {
    const { user, accessToken } = await createUser();
    const competition = await createCompetition();
    await joinCompetition(competition.id, user.id, false);

    // Submit while still allowed, then get banned afterwards.
    await request(app)
      .post(`/api/competitions/${competition.id}/submissions`)
      .set('Authorization', `Bearer ${accessToken}`)
      .send({ count: 500 })
      .expect(200);

    await db
      .update(schema.competitionParticipants)
      .set({ isBanned: true })
      .where(
        and(
          eq(schema.competitionParticipants.competitionId, competition.id),
          eq(schema.competitionParticipants.userId, user.id)
        )
      );

    const lb = await request(app)
      .get(`/api/competitions/${competition.id}/leaderboard?period=all_time`)
      .set('Authorization', `Bearer ${accessToken}`);

    expect(lb.status).toBe(200);
    expect(lb.body.find((e) => e.userId === user.id)).toBeUndefined();
  });

  test('(c) a submission after the competition end date is rejected with no late-submission grace', async () => {
    const { user, accessToken } = await createUser();
    const competition = await createCompetition({
      startDate: new Date(Date.now() - 10 * 86400000),
      endDate: new Date(Date.now() - 3 * 86400000), // ended 3 days ago
      allowLateSubmissions: false,
      lateGraceDays: 0,
    });
    await joinCompetition(competition.id, user.id);

    const res = await request(app)
      .post(`/api/competitions/${competition.id}/submissions`)
      .set('Authorization', `Bearer ${accessToken}`)
      .send({ count: 10 });

    expect(res.status).toBe(409);
    expect(res.body.error.code).toBe('COMPETITION_NOT_LIVE');

    const rows = await submissionsFor(competition.id, user.id);
    expect(rows).toHaveLength(0);
  });

  test('a submission is accepted within an explicit late-submission grace window', async () => {
    const { user, accessToken } = await createUser();
    const competition = await createCompetition({
      startDate: new Date(Date.now() - 10 * 86400000),
      endDate: new Date(Date.now() - 1 * 86400000), // ended yesterday
      allowLateSubmissions: true,
      lateGraceDays: 3,
    });
    await joinCompetition(competition.id, user.id);

    const res = await request(app)
      .post(`/api/competitions/${competition.id}/submissions`)
      .set('Authorization', `Bearer ${accessToken}`)
      .send({ count: 10 });

    expect(res.status).toBe(200);
  });

  test('a non-participant cannot submit', async () => {
    const { accessToken } = await createUser();
    const competition = await createCompetition();

    const res = await request(app)
      .post(`/api/competitions/${competition.id}/submissions`)
      .set('Authorization', `Bearer ${accessToken}`)
      .send({ count: 5 });

    expect(res.status).toBe(403);
    expect(res.body.error.code).toBe('NOT_PARTICIPANT');
  });

  test('a blocked user is rejected on every authenticated route, not just at login', async () => {
    const { user, accessToken } = await createUser({ isBlocked: true });
    const competition = await createCompetition();
    await joinCompetition(competition.id, user.id);

    const res = await request(app)
      .post(`/api/competitions/${competition.id}/submissions`)
      .set('Authorization', `Bearer ${accessToken}`)
      .send({ count: 5 });

    expect(res.status).toBe(403);
    expect(res.body.error.code).toBe('USER_BLOCKED');
  });
});
