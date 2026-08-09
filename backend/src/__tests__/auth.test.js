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

describe('POST /api/auth/password-reset/request', () => {
  test('(e) never returns the reset code in the response body, for a registered phone', async () => {
    const { user } = await createUser();

    const res = await request(app).post('/api/auth/password-reset/request').send({ phone: user.phone });

    expect(res.status).toBe(202);
    const bodyText = JSON.stringify(res.body);
    // Whatever the response contains, it must not contain the code that
    // was actually generated in the DB for this request.
    const [stored] = await db.select().from(schema.passwordResetCodes).where(eq(schema.passwordResetCodes.userId, user.id));
    expect(stored).not.toBeNull();
    expect(bodyText).not.toContain(stored.code);
    // Defensive: also assert no 6-digit-code-shaped field is present at all.
    expect(res.body.code).toBeUndefined();
  });

  test('(e) never reveals whether the phone exists — same response shape for unregistered phone', async () => {
    const res = await request(app)
      .post('/api/auth/password-reset/request')
      .send({ phone: '+8801999999999' });

    expect(res.status).toBe(202);
    expect(res.body.code).toBeUndefined();
  });

  test('the code is only ever readable via the admin-only reset-codes endpoint', async () => {
    const { user } = await createUser();
    const { accessToken: adminToken } = await createUser({ role: 'admin' });

    await request(app).post('/api/auth/password-reset/request').send({ phone: user.phone }).expect(202);

    const adminRes = await request(app)
      .get(`/api/admin/users/${user.id}/reset-codes`)
      .set('Authorization', `Bearer ${adminToken}`);

    expect(adminRes.status).toBe(200);
    expect(adminRes.body.code).toMatch(/^\d{6}$/);
  });
});

describe('POST /api/auth/register', () => {
  test('requires a password of at least 8 characters — no passwordless registration path', async () => {
    const noPassword = await request(app).post('/api/auth/register').send({
      name: 'No Password',
      phone: '+8801711111111',
      countryCode: '+880',
      countryIso: 'BD',
    });
    expect(noPassword.status).toBe(400);

    const shortPassword = await request(app).post('/api/auth/register').send({
      name: 'Short Password',
      phone: '+8801711111112',
      countryCode: '+880',
      countryIso: 'BD',
      password: 'short1',
    });
    expect(shortPassword.status).toBe(400);
  });

  test('registers successfully with a valid password and issues tokens', async () => {
    const res = await request(app).post('/api/auth/register').send({
      name: 'Valid User',
      phone: '+8801711111113',
      countryCode: '+880',
      countryIso: 'BD',
      password: 'a-valid-password',
    });
    expect(res.status).toBe(201);
    expect(res.body.user.role).toBe('user');
    expect(res.body.accessToken).toBeTruthy();
    expect(res.body.refreshToken).toBeTruthy();
    expect(res.body.user.passwordHash).toBeUndefined();
  });
});

describe('login blocked-user handling', () => {
  test('a blocked user gets 403 USER_BLOCKED at login', async () => {
    const { user } = await createUser({ isBlocked: true, password: 'password123' });
    const res = await request(app)
      .post('/api/auth/login')
      .send({ phone: user.phone, password: 'password123' });
    expect(res.status).toBe(403);
    expect(res.body.error.code).toBe('USER_BLOCKED');
  });

  test('wrong password takes priority over blocked status (never leaks block status to a guesser)', async () => {
    const { user } = await createUser({ isBlocked: true, password: 'password123' });
    const res = await request(app)
      .post('/api/auth/login')
      .send({ phone: user.phone, password: 'totally-wrong' });
    expect(res.status).toBe(401);
    expect(res.body.error.code).toBe('INVALID_CREDENTIALS');
  });
});
