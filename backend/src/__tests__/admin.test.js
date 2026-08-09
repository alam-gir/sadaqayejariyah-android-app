'use strict';

const request = require('supertest');
const { eq } = require('drizzle-orm');
const buildApp = require('../app');
const { db, schema, resetDb, createUser } = require('./helpers');

const app = buildApp();

beforeEach(async () => {
  await resetDb();
});

afterAll(async () => {
  await db.$client.end();
});

describe('requireAdmin', () => {
  test('(f) a non-admin calling an admin-only route gets 403 FORBIDDEN', async () => {
    const { accessToken } = await createUser({ role: 'user' });

    const res = await request(app)
      .get('/api/admin/users?page=1')
      .set('Authorization', `Bearer ${accessToken}`);

    expect(res.status).toBe(403);
    expect(res.body.error.code).toBe('FORBIDDEN');
  });

  test('(f) a non-admin cannot create a competition (admin-only competition route)', async () => {
    const { accessToken } = await createUser({ role: 'user' });

    const res = await request(app)
      .post('/api/competitions')
      .set('Authorization', `Bearer ${accessToken}`)
      .send({ title: 'Should not be allowed', startDate: '2026-01-01', endDate: '2026-01-31' });

    expect(res.status).toBe(403);
    expect(res.body.error.code).toBe('FORBIDDEN');
  });

  test('(f) a non-admin cannot block another user', async () => {
    const { accessToken } = await createUser({ role: 'user' });
    const { user: victim } = await createUser({ role: 'user' });

    const res = await request(app)
      .post(`/api/admin/users/${victim.id}/block`)
      .set('Authorization', `Bearer ${accessToken}`)
      .send({ blocked: true });

    expect(res.status).toBe(403);
    const [victimAfter] = await db.select().from(schema.users).where(eq(schema.users.id, victim.id));
    expect(victimAfter.isBlocked).toBe(false);
  });

  test('an admin can access admin-only routes', async () => {
    const { accessToken } = await createUser({ role: 'admin' });
    const res = await request(app)
      .get('/api/admin/users?page=1')
      .set('Authorization', `Bearer ${accessToken}`);
    expect(res.status).toBe(200);
  });

  test('a request with no token at all is rejected as unauthorized, not admin-checked', async () => {
    const res = await request(app).get('/api/admin/users?page=1');
    expect(res.status).toBe(401);
  });
});

describe('requireNotBlocked applies to every authenticated route', () => {
  test('a freshly-blocked user is locked out immediately, without needing to log out/in', async () => {
    const { user, accessToken } = await createUser({ role: 'user', isBlocked: false });

    // Sanity: works before being blocked.
    await request(app).get('/api/auth/me').set('Authorization', `Bearer ${accessToken}`).expect(200);

    await db.update(schema.users).set({ isBlocked: true }).where(eq(schema.users.id, user.id));

    // Same still-valid access token, now rejected everywhere.
    const res = await request(app).get('/api/auth/me').set('Authorization', `Bearer ${accessToken}`);
    expect(res.status).toBe(403);
    expect(res.body.error.code).toBe('USER_BLOCKED');
  });
});

describe('admin bootstrap invariant', () => {
  test('there is no endpoint that lets a regular user promote themselves to admin', async () => {
    const { user, accessToken } = await createUser({ role: 'user' });

    // Attempting to smuggle a role via profile update must not work.
    await request(app)
      .put('/api/auth/me')
      .set('Authorization', `Bearer ${accessToken}`)
      .send({ name: 'Sneaky', role: 'admin' })
      .expect(200);

    const [after] = await db.select().from(schema.users).where(eq(schema.users.id, user.id));
    expect(after.role).toBe('user');
  });
});
