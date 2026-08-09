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
  createDeviceToken,
} = require('./helpers');

const app = buildApp();

// The mocked firebase-admin (backend/__mocks__/firebase-admin.js) is applied automatically —
// grab its sendEachForMulticast so tests can inspect/override what it returns.
const firebaseAdmin = require('firebase-admin');
const sendEachForMulticast = firebaseAdmin.messaging().sendEachForMulticast;

beforeEach(async () => {
  sendEachForMulticast.mockClear();
  await resetDb();
});

afterAll(async () => {
  await db.$client.end();
});

describe('POST /api/device-tokens', () => {
  test('registers a token for the caller', async () => {
    const { user, accessToken } = await createUser();
    await request(app)
      .post('/api/device-tokens')
      .set('Authorization', `Bearer ${accessToken}`)
      .send({ token: 'abc-123' })
      .expect(204);

    const [row] = await db.select().from(schema.deviceTokens).where(eq(schema.deviceTokens.token, 'abc-123'));
    expect(row.userId).toBe(user.id);
    expect(row.platform).toBe('android');
  });

  test('re-registering the same token re-associates it with whoever is now logged in, not a duplicate row', async () => {
    const { accessToken: tokenA } = await createUser();
    const { user: userB, accessToken: tokenB } = await createUser();

    await request(app).post('/api/device-tokens').set('Authorization', `Bearer ${tokenA}`).send({ token: 'shared-device' }).expect(204);
    await request(app).post('/api/device-tokens').set('Authorization', `Bearer ${tokenB}`).send({ token: 'shared-device' }).expect(204);

    const rows = await db.select().from(schema.deviceTokens).where(eq(schema.deviceTokens.token, 'shared-device'));
    expect(rows).toHaveLength(1);
    expect(rows[0].userId).toBe(userB.id);
  });
});

describe('DELETE /api/device-tokens/:token', () => {
  test('removes only the caller\'s own token', async () => {
    const { user: owner, accessToken: ownerToken } = await createUser();
    const { accessToken: otherToken } = await createUser();
    await createDeviceToken(owner.id, { token: 'to-delete' });

    // Someone else can't delete it even knowing the value.
    await request(app).delete('/api/device-tokens/to-delete').set('Authorization', `Bearer ${otherToken}`).expect(204);
    let rows = await db.select().from(schema.deviceTokens).where(eq(schema.deviceTokens.token, 'to-delete'));
    expect(rows).toHaveLength(1); // untouched

    await request(app).delete('/api/device-tokens/to-delete').set('Authorization', `Bearer ${ownerToken}`).expect(204);
    rows = await db.select().from(schema.deviceTokens).where(eq(schema.deviceTokens.token, 'to-delete'));
    expect(rows).toHaveLength(0);
  });

  test('deleting an already-absent token is a silent no-op', async () => {
    const { accessToken } = await createUser();
    await request(app).delete('/api/device-tokens/never-existed').set('Authorization', `Bearer ${accessToken}`).expect(204);
  });
});

describe('GET /api/notifications', () => {
  test('sees own + broadcast notifications, not other users\' personal ones', async () => {
    const { user, accessToken } = await createUser();
    const { user: other } = await createUser();

    await db.insert(schema.notifications).values([
      { targetUserId: null, type: 'general', titleEn: 'Broadcast', titleBn: 'Broadcast', bodyEn: 'x', bodyBn: 'x' },
      { targetUserId: user.id, type: 'general', titleEn: 'Mine', titleBn: 'Mine', bodyEn: 'x', bodyBn: 'x' },
      { targetUserId: other.id, type: 'general', titleEn: 'Not mine', titleBn: 'Not mine', bodyEn: 'x', bodyBn: 'x' },
    ]);

    const res = await request(app).get('/api/notifications').set('Authorization', `Bearer ${accessToken}`);
    expect(res.status).toBe(200);
    const titles = res.body.notifications.map((n) => n.titleEn).sort();
    expect(titles).toEqual(['Broadcast', 'Mine']);
    expect(res.body.total).toBe(2);
  });

  test('isRead reflects notification_reads correctly', async () => {
    const { user, accessToken } = await createUser();
    const [n1] = await db
      .insert(schema.notifications)
      .values({ targetUserId: user.id, type: 'general', titleEn: 'A', titleBn: 'A', bodyEn: 'x', bodyBn: 'x' })
      .returning();
    await db
      .insert(schema.notifications)
      .values({ targetUserId: user.id, type: 'general', titleEn: 'B', titleBn: 'B', bodyEn: 'x', bodyBn: 'x' });
    await db.insert(schema.notificationReads).values({ userId: user.id, notificationId: n1.id });

    const res = await request(app).get('/api/notifications').set('Authorization', `Bearer ${accessToken}`);
    const byTitle = Object.fromEntries(res.body.notifications.map((n) => [n.titleEn, n.isRead]));
    expect(byTitle.A).toBe(true);
    expect(byTitle.B).toBe(false);
  });
});

describe('POST /api/notifications/:id/read', () => {
  test('marks it read, idempotently', async () => {
    const { user, accessToken } = await createUser();
    const [n] = await db
      .insert(schema.notifications)
      .values({ targetUserId: user.id, type: 'general', titleEn: 'A', titleBn: 'A', bodyEn: 'x', bodyBn: 'x' })
      .returning();

    await request(app).post(`/api/notifications/${n.id}/read`).set('Authorization', `Bearer ${accessToken}`).expect(204);
    await request(app).post(`/api/notifications/${n.id}/read`).set('Authorization', `Bearer ${accessToken}`).expect(204);

    const rows = await db
      .select()
      .from(schema.notificationReads)
      .where(and(eq(schema.notificationReads.userId, user.id), eq(schema.notificationReads.notificationId, n.id)));
    expect(rows).toHaveLength(1);
  });

  test('404s for another user\'s personal notification (not distinguishable from not-found)', async () => {
    const { accessToken } = await createUser();
    const { user: owner } = await createUser();
    const [n] = await db
      .insert(schema.notifications)
      .values({ targetUserId: owner.id, type: 'general', titleEn: 'A', titleBn: 'A', bodyEn: 'x', bodyBn: 'x' })
      .returning();

    const res = await request(app).post(`/api/notifications/${n.id}/read`).set('Authorization', `Bearer ${accessToken}`);
    expect(res.status).toBe(404);
  });
});

describe('POST /api/notifications/read-all', () => {
  test('marks every visible notification read in one call', async () => {
    const { user, accessToken } = await createUser();
    await db.insert(schema.notifications).values([
      { targetUserId: user.id, type: 'general', titleEn: 'A', titleBn: 'A', bodyEn: 'x', bodyBn: 'x' },
      { targetUserId: null, type: 'general', titleEn: 'B', titleBn: 'B', bodyEn: 'x', bodyBn: 'x' },
    ]);

    await request(app).post('/api/notifications/read-all').set('Authorization', `Bearer ${accessToken}`).expect(204);

    const res = await request(app).get('/api/notifications').set('Authorization', `Bearer ${accessToken}`);
    expect(res.body.notifications.every((n) => n.isRead)).toBe(true);
  });
});

describe('lib/push.js data payload + stale-token cleanup', () => {
  test('sends a data-only payload carrying both languages, and removes tokens FCM reports as stale', async () => {
    const { user, accessToken } = await createUser();
    await createDeviceToken(user.id, { token: 'good-token' });
    await createDeviceToken(user.id, { token: 'stale-token' });

    sendEachForMulticast.mockImplementationOnce((message) =>
      Promise.resolve({
        responses: message.tokens.map((t) =>
          t === 'stale-token'
            ? { success: false, error: { code: 'messaging/registration-token-not-registered' } }
            : { success: true }
        ),
      })
    );

    const admin = await createUser({ role: 'admin' });
    await request(app)
      .post('/api/admin/alerts')
      .set('Authorization', `Bearer ${admin.accessToken}`)
      .send({ message: 'push test', frequency: 'once', startAt: new Date(Date.now() - 1000).toISOString() })
      .expect(201);

    expect(sendEachForMulticast).toHaveBeenCalledTimes(1);
    const sentMessage = sendEachForMulticast.mock.calls[0][0];
    expect(sentMessage.tokens.sort()).toEqual(['good-token', 'stale-token'].sort());
    expect(sentMessage.data.titleEn).toBeDefined();
    expect(sentMessage.data.titleBn).toBeDefined();
    expect(sentMessage.data.type).toBe('alert');

    const remaining = await db.select().from(schema.deviceTokens).where(eq(schema.deviceTokens.userId, user.id));
    expect(remaining.map((r) => r.token)).toEqual(['good-token']); // stale one removed
  });

  test('with no device tokens at all, a broadcast still writes the notification row and never calls FCM', async () => {
    const admin = await createUser({ role: 'admin' });
    const res = await request(app)
      .post('/api/blog')
      .set('Authorization', `Bearer ${admin.accessToken}`)
      .send({ titleEn: 'T', titleBn: 'T', isPublished: true });
    expect(res.status).toBe(201);
    expect(sendEachForMulticast).not.toHaveBeenCalled();

    const rows = await db.select().from(schema.notifications).where(eq(schema.notifications.entityId, res.body.id));
    expect(rows).toHaveLength(1);
    expect(rows[0].type).toBe('blog');
  });
});

describe('Notification triggers create the right row (type / target / entityId)', () => {
  test('competition published (created active) -> broadcast', async () => {
    const admin = await createUser({ role: 'admin' });
    const res = await request(app)
      .post('/api/competitions')
      .set('Authorization', `Bearer ${admin.accessToken}`)
      .send({ title: 'Comp', startDate: '2020-01-01', endDate: '2099-01-01', adminState: 'active' });

    const [row] = await db.select().from(schema.notifications).where(eq(schema.notifications.entityId, res.body.id));
    expect(row.type).toBe('competition');
    expect(row.targetUserId).toBeNull();
  });

  test('competition draft -> active via PUT -> broadcast (but creating as draft does not)', async () => {
    const admin = await createUser({ role: 'admin' });
    const created = await request(app)
      .post('/api/competitions')
      .set('Authorization', `Bearer ${admin.accessToken}`)
      .send({ title: 'Draft Comp', startDate: '2020-01-01', endDate: '2099-01-01', adminState: 'draft' });

    let rows = await db.select().from(schema.notifications).where(eq(schema.notifications.entityId, created.body.id));
    expect(rows).toHaveLength(0);

    await request(app)
      .put(`/api/competitions/${created.body.id}`)
      .set('Authorization', `Bearer ${admin.accessToken}`)
      .send({ adminState: 'active' })
      .expect(200);

    rows = await db.select().from(schema.notifications).where(eq(schema.notifications.entityId, created.body.id));
    expect(rows).toHaveLength(1);
    expect(rows[0].type).toBe('competition');
  });

  test('admin score adjustment -> personal notification to the adjusted user', async () => {
    const admin = await createUser({ role: 'admin' });
    const { user } = await createUser();
    const competition = await createCompetition({ creator: admin.user });
    await joinCompetition(competition.id, user.id);

    await request(app)
      .post(`/api/admin/competitions/${competition.id}/adjust`)
      .set('Authorization', `Bearer ${admin.accessToken}`)
      .send({ userId: user.id, epochDay: 20000, newCount: 50, reason: 'test' })
      .expect(200);

    const rows = await db
      .select()
      .from(schema.notifications)
      .where(and(eq(schema.notifications.targetUserId, user.id), eq(schema.notifications.type, 'adjustment')));
    expect(rows).toHaveLength(1);
    expect(rows[0].entityId).toBe(competition.id);
  });

  test('competition announcement with sendPush -> only participants, not everyone', async () => {
    const admin = await createUser({ role: 'admin' });
    const { user: participant } = await createUser();
    const { user: nonParticipant } = await createUser();
    const competition = await createCompetition({ creator: admin.user });
    await joinCompetition(competition.id, participant.id);

    await request(app)
      .post(`/api/competitions/${competition.id}/announcements`)
      .set('Authorization', `Bearer ${admin.accessToken}`)
      .send({ title: 'Heads up', body: 'body', sendPush: true })
      .expect(201);

    const rows = await db
      .select()
      .from(schema.notifications)
      .where(eq(schema.notifications.type, 'announcement'));
    expect(rows).toHaveLength(1);
    expect(rows[0].targetUserId).toBe(participant.id);
    expect(rows.some((r) => r.targetUserId === nonParticipant.id)).toBe(false);
  });

  test('competition announcement WITHOUT sendPush -> no notification at all', async () => {
    const admin = await createUser({ role: 'admin' });
    const competition = await createCompetition({ creator: admin.user });

    await request(app)
      .post(`/api/competitions/${competition.id}/announcements`)
      .set('Authorization', `Bearer ${admin.accessToken}`)
      .send({ title: 'Quiet update', body: 'body', sendPush: false })
      .expect(201);

    const rows = await db.select().from(schema.notifications).where(eq(schema.notifications.type, 'announcement'));
    expect(rows).toHaveLength(0);
  });
});
