'use strict';

// R2 (Cloudflare's S3-compatible object storage) is mocked here rather than hitting a real
// bucket — these tests run in CI/local dev with no live R2 credentials, and even with real
// ones, tests shouldn't depend on an external cloud service being reachable. The mock verifies
// this app's own logic (magic-byte validation, key generation, URL construction, and that the
// right S3 calls happen at the right times) — it does not and cannot prove a real upload to a
// real bucket succeeds; that's a manual smoke test once real R2 credentials are configured.
const mockSend = jest.fn().mockResolvedValue({});
jest.mock('@aws-sdk/client-s3', () => ({
  S3Client: jest.fn().mockImplementation(() => ({ send: mockSend })),
  PutObjectCommand: jest.fn().mockImplementation((input) => ({ __type: 'PutObjectCommand', input })),
  DeleteObjectCommand: jest.fn().mockImplementation((input) => ({ __type: 'DeleteObjectCommand', input })),
}));

const request = require('supertest');
const { eq, and } = require('drizzle-orm');
const buildApp = require('../app');
const { db, schema, resetDb, createUser, createAlert } = require('./helpers');
const { epochDayFromDate } = require('../lib/epochDay');

const app = buildApp();

async function dismissalFor(userId, alertId) {
  const [row] = await db
    .select()
    .from(schema.alertDismissals)
    .where(and(eq(schema.alertDismissals.userId, userId), eq(schema.alertDismissals.alertId, alertId)));
  return row;
}

beforeEach(() => {
  mockSend.mockClear();
});

beforeEach(async () => {
  await resetDb();
});

afterAll(async () => {
  await db.$client.end();
});

describe('GET /api/alerts/active', () => {
  test('shows an active, not-yet-dismissed alert', async () => {
    const { accessToken } = await createUser();
    const alert = await createAlert();

    const res = await request(app).get('/api/alerts/active').set('Authorization', `Bearer ${accessToken}`);
    expect(res.status).toBe(200);
    expect(Array.isArray(res.body)).toBe(true);
    expect(res.body).toHaveLength(1);
    expect(res.body[0].id).toBe(alert.id);
    expect(res.body[0].state).toBe('active');
  });

  test('excludes a scheduled alert (startAt in the future)', async () => {
    const { accessToken } = await createUser();
    await createAlert({ startAt: new Date(Date.now() + 86400000) });

    const res = await request(app).get('/api/alerts/active').set('Authorization', `Bearer ${accessToken}`);
    expect(res.body).toHaveLength(0);
  });

  test('excludes an expired alert (endAt in the past)', async () => {
    const { accessToken } = await createUser();
    await createAlert({
      startAt: new Date(Date.now() - 10 * 86400000),
      endAt: new Date(Date.now() - 86400000),
    });

    const res = await request(app).get('/api/alerts/active').set('Authorization', `Bearer ${accessToken}`);
    expect(res.body).toHaveLength(0);
  });

  test('excludes an inactive alert regardless of its date window', async () => {
    const { accessToken } = await createUser();
    await createAlert({ isActive: false });

    const res = await request(app).get('/api/alerts/active').set('Authorization', `Bearer ${accessToken}`);
    expect(res.body).toHaveLength(0);
  });

  test('a blocked user is rejected, same as every other authenticated route', async () => {
    const { accessToken } = await createUser({ isBlocked: true });
    await createAlert();

    const res = await request(app).get('/api/alerts/active').set('Authorization', `Bearer ${accessToken}`);
    expect(res.status).toBe(403);
    expect(res.body.error.code).toBe('USER_BLOCKED');
  });
});

describe('POST /api/alerts/:id/dismiss — "once" semantics', () => {
  test('any dismissal of a "once" alert — checkbox or not — means never again', async () => {
    const { user, accessToken } = await createUser();
    const alert = await createAlert({ frequency: 'once' });

    await request(app)
      .post(`/api/alerts/${alert.id}/dismiss`)
      .set('Authorization', `Bearer ${accessToken}`)
      .send({ dontShowAgain: false }) // explicitly NOT checked
      .expect(204);

    const dismissal = await dismissalFor(user.id, alert.id);
    expect(dismissal.dismissedPermanently).toBe(true); // server forces this for 'once', regardless of the client's flag

    const res = await request(app).get('/api/alerts/active').set('Authorization', `Bearer ${accessToken}`);
    expect(res.body).toHaveLength(0);
  });
});

describe('POST /api/alerts/:id/dismiss — "daily" semantics', () => {
  test('a plain dismiss (no "don\'t show again") suppresses only for today, not permanently', async () => {
    const { user, accessToken } = await createUser();
    const alert = await createAlert({ frequency: 'daily' });

    await request(app)
      .post(`/api/alerts/${alert.id}/dismiss`)
      .set('Authorization', `Bearer ${accessToken}`)
      .send({ dontShowAgain: false })
      .expect(204);

    // Not eligible again today.
    const today = await request(app).get('/api/alerts/active').set('Authorization', `Bearer ${accessToken}`);
    expect(today.body).toHaveLength(0);

    // Simulate the next day by backdating the dismissal row directly —
    // deterministic, no need to wait for real time to pass or mock Date.
    await db
      .update(schema.alertDismissals)
      .set({ lastShownEpochDay: epochDayFromDate(new Date()) - 1 })
      .where(and(eq(schema.alertDismissals.userId, user.id), eq(schema.alertDismissals.alertId, alert.id)));

    const tomorrow = await request(app).get('/api/alerts/active').set('Authorization', `Bearer ${accessToken}`);
    expect(tomorrow.body).toHaveLength(1);
  });

  test('"don\'t show again" makes a daily alert permanently dismissed', async () => {
    const { user, accessToken } = await createUser();
    const alert = await createAlert({ frequency: 'daily' });

    await request(app)
      .post(`/api/alerts/${alert.id}/dismiss`)
      .set('Authorization', `Bearer ${accessToken}`)
      .send({ dontShowAgain: true })
      .expect(204);

    // Backdate as if a day passed — should STILL be excluded, unlike the plain-dismiss case above.
    await db
      .update(schema.alertDismissals)
      .set({ lastShownEpochDay: epochDayFromDate(new Date()) - 1 })
      .where(and(eq(schema.alertDismissals.userId, user.id), eq(schema.alertDismissals.alertId, alert.id)));

    const res = await request(app).get('/api/alerts/active').set('Authorization', `Bearer ${accessToken}`);
    expect(res.body).toHaveLength(0);
  });

  test('a later plain dismiss never un-sets an earlier permanent dismissal', async () => {
    const { user, accessToken } = await createUser();
    const alert = await createAlert({ frequency: 'daily' });

    await request(app)
      .post(`/api/alerts/${alert.id}/dismiss`)
      .set('Authorization', `Bearer ${accessToken}`)
      .send({ dontShowAgain: true })
      .expect(204);

    // This shouldn't normally be reachable (the alert wouldn't be shown
    // again to prompt a second dismiss), but the endpoint must still
    // behave safely if called anyway — never regress a permanent
    // dismissal back to non-permanent.
    await request(app)
      .post(`/api/alerts/${alert.id}/dismiss`)
      .set('Authorization', `Bearer ${accessToken}`)
      .send({ dontShowAgain: false })
      .expect(204);

    const dismissal = await dismissalFor(user.id, alert.id);
    expect(dismissal.dismissedPermanently).toBe(true);
  });
});

describe('Admin alert CRUD', () => {
  test('a non-admin cannot create an alert', async () => {
    const { accessToken } = await createUser();
    const res = await request(app)
      .post('/api/admin/alerts')
      .set('Authorization', `Bearer ${accessToken}`)
      .send({ message: 'hi', startAt: new Date().toISOString() });
    expect(res.status).toBe(403);
    expect(res.body.error.code).toBe('FORBIDDEN');
  });

  test('creating an alert with neither message nor imageUrl is rejected', async () => {
    const { accessToken } = await createUser({ role: 'admin' });
    const res = await request(app)
      .post('/api/admin/alerts')
      .set('Authorization', `Bearer ${accessToken}`)
      .send({ startAt: new Date().toISOString(), frequency: 'once' });
    expect(res.status).toBe(400);
    expect(res.body.error.code).toBe('VALIDATION_ERROR');
  });

  test('an admin can create, update, deactivate, and delete an alert; response is always bare', async () => {
    const { accessToken } = await createUser({ role: 'admin' });

    const created = await request(app)
      .post('/api/admin/alerts')
      .set('Authorization', `Bearer ${accessToken}`)
      .send({ message: 'Ramadan Mubarak', frequency: 'daily', startAt: new Date().toISOString() });
    expect(created.status).toBe(201);
    expect(created.body.message).toBe('Ramadan Mubarak');
    expect(created.body.alert).toBeUndefined(); // bare, not wrapped

    const updated = await request(app)
      .put(`/api/admin/alerts/${created.body.id}`)
      .set('Authorization', `Bearer ${accessToken}`)
      .send({ title: 'Eid Mubarak' });
    expect(updated.status).toBe(200);
    expect(updated.body.title).toBe('Eid Mubarak');
    expect(updated.body.message).toBe('Ramadan Mubarak'); // untouched by the partial update

    const deactivated = await request(app)
      .post(`/api/admin/alerts/${created.body.id}/deactivate`)
      .set('Authorization', `Bearer ${accessToken}`);
    expect(deactivated.status).toBe(200);
    expect(deactivated.body.isActive).toBe(false);
    expect(deactivated.body.state).toBe('inactive');

    const deleted = await request(app)
      .delete(`/api/admin/alerts/${created.body.id}`)
      .set('Authorization', `Bearer ${accessToken}`);
    expect(deleted.status).toBe(204);

    const [gone] = await db.select().from(schema.alerts).where(eq(schema.alerts.id, created.body.id));
    expect(gone).toBeUndefined();
  });

  test('admin list includes every alert with a correctly computed state, newest first', async () => {
    const { user: admin, accessToken } = await createUser({ role: 'admin' });
    const active = await createAlert({ creator: admin, title: 'Active' });
    const scheduled = await createAlert({ creator: admin, title: 'Scheduled', startAt: new Date(Date.now() + 86400000) });
    const inactive = await createAlert({ creator: admin, title: 'Inactive', isActive: false });

    const res = await request(app).get('/api/admin/alerts').set('Authorization', `Bearer ${accessToken}`);
    expect(res.status).toBe(200);
    expect(res.body).toHaveLength(3);

    const byId = Object.fromEntries(res.body.map((a) => [a.id, a]));
    expect(byId[active.id].state).toBe('active');
    expect(byId[scheduled.id].state).toBe('scheduled');
    expect(byId[inactive.id].state).toBe('inactive');
  });
});

describe('POST /api/admin/uploads/image', () => {
  const PNG_1PX_TRANSPARENT = Buffer.from(
    'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII=',
    'base64'
  );

  test('a non-admin cannot upload', async () => {
    const { accessToken } = await createUser();
    const res = await request(app)
      .post('/api/admin/uploads/image')
      .set('Authorization', `Bearer ${accessToken}`)
      .attach('image', PNG_1PX_TRANSPARENT, 'x.png');
    expect(res.status).toBe(403);
  });

  test('an admin uploading a real PNG gets back a URL under R2_PUBLIC_URL, via a real PutObjectCommand', async () => {
    const { accessToken } = await createUser({ role: 'admin' });
    const res = await request(app)
      .post('/api/admin/uploads/image')
      .set('Authorization', `Bearer ${accessToken}`)
      .attach('image', PNG_1PX_TRANSPARENT, 'x.png');
    expect(res.status).toBe(201);
    expect(res.body.url).toMatch(/^https:\/\/test-bucket\.example\.r2\.dev\/[\w-]+\.png$/);

    expect(mockSend).toHaveBeenCalledTimes(1);
    const command = mockSend.mock.calls[0][0];
    expect(command.__type).toBe('PutObjectCommand');
    expect(command.input.Bucket).toBe('test-bucket');
    expect(command.input.ContentType).toBe('image/png');
    expect(command.input.Body).toStrictEqual(PNG_1PX_TRANSPARENT); // same bytes, different Buffer instance (multer re-parses it)
  });

  test('content that is not actually an image is rejected even with an image/* field name, and never reaches R2', async () => {
    const { accessToken } = await createUser({ role: 'admin' });
    const res = await request(app)
      .post('/api/admin/uploads/image')
      .set('Authorization', `Bearer ${accessToken}`)
      .attach('image', Buffer.from('this is not an image, just text pretending to be one'), 'x.png');
    expect(res.status).toBe(400);
    expect(res.body.error.code).toBe('VALIDATION_ERROR');
    expect(mockSend).not.toHaveBeenCalled();
  });
});

describe('R2 cleanup on update/delete', () => {
  test('PUT that replaces imageUrl deletes the old R2 object, not the new one', async () => {
    const { user: admin, accessToken } = await createUser({ role: 'admin' });
    const oldUrl = 'https://test-bucket.example.r2.dev/old-image.png';
    const alert = await createAlert({ creator: admin, imageUrl: oldUrl });

    const res = await request(app)
      .put(`/api/admin/alerts/${alert.id}`)
      .set('Authorization', `Bearer ${accessToken}`)
      .send({ imageUrl: 'https://test-bucket.example.r2.dev/new-image.png' });
    expect(res.status).toBe(200);

    expect(mockSend).toHaveBeenCalledTimes(1);
    const command = mockSend.mock.calls[0][0];
    expect(command.__type).toBe('DeleteObjectCommand');
    expect(command.input.Key).toBe('old-image.png'); // the OLD key, not the new one
  });

  test('PUT that leaves imageUrl untouched does not delete anything', async () => {
    const { user: admin, accessToken } = await createUser({ role: 'admin' });
    const alert = await createAlert({ creator: admin, imageUrl: 'https://test-bucket.example.r2.dev/keep-me.png' });

    await request(app)
      .put(`/api/admin/alerts/${alert.id}`)
      .set('Authorization', `Bearer ${accessToken}`)
      .send({ title: 'New title, image untouched' })
      .expect(200);

    expect(mockSend).not.toHaveBeenCalled();
  });

  test('DELETE-ing an alert deletes its R2 image too', async () => {
    const { user: admin, accessToken } = await createUser({ role: 'admin' });
    const alert = await createAlert({ creator: admin, imageUrl: 'https://test-bucket.example.r2.dev/goes-away.png' });

    await request(app)
      .delete(`/api/admin/alerts/${alert.id}`)
      .set('Authorization', `Bearer ${accessToken}`)
      .expect(204);

    expect(mockSend).toHaveBeenCalledTimes(1);
    const command = mockSend.mock.calls[0][0];
    expect(command.__type).toBe('DeleteObjectCommand');
    expect(command.input.Key).toBe('goes-away.png');
  });

  test('DELETE-ing an alert with no image never calls R2 at all', async () => {
    const { user: admin, accessToken } = await createUser({ role: 'admin' });
    const alert = await createAlert({ creator: admin, imageUrl: null });

    await request(app)
      .delete(`/api/admin/alerts/${alert.id}`)
      .set('Authorization', `Bearer ${accessToken}`)
      .expect(204);

    expect(mockSend).not.toHaveBeenCalled();
  });
});
