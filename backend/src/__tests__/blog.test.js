'use strict';

const request = require('supertest');
const { eq } = require('drizzle-orm');
const buildApp = require('../app');
const { db, schema, resetDb, createUser, createBlogPost } = require('./helpers');

const app = buildApp();

beforeEach(async () => {
  await resetDb();
});

afterAll(async () => {
  await db.$client.end();
});

describe('GET /api/blog', () => {
  test('a regular user sees only published posts; an admin sees drafts too', async () => {
    const { user: admin, accessToken: adminToken } = await createUser({ role: 'admin' });
    const { accessToken: userToken } = await createUser();
    await createBlogPost({ creator: admin, titleEn: 'Published', isPublished: true });
    await createBlogPost({ creator: admin, titleEn: 'Draft', isPublished: false });

    const asUser = await request(app).get('/api/blog').set('Authorization', `Bearer ${userToken}`);
    expect(asUser.status).toBe(200);
    expect(Array.isArray(asUser.body)).toBe(true);
    expect(asUser.body).toHaveLength(1);
    expect(asUser.body[0].titleEn).toBe('Published');

    const asAdmin = await request(app).get('/api/blog').set('Authorization', `Bearer ${adminToken}`);
    expect(asAdmin.status).toBe(200);
    expect(asAdmin.body).toHaveLength(2);
  });
});

describe('GET /api/blog/:id', () => {
  test('a draft post 404s for a regular user (not 403 — it should look like it doesn\'t exist)', async () => {
    const { user: admin } = await createUser({ role: 'admin' });
    const { accessToken: userToken } = await createUser();
    const post = await createBlogPost({ creator: admin, isPublished: false });

    const res = await request(app).get(`/api/blog/${post.id}`).set('Authorization', `Bearer ${userToken}`);
    expect(res.status).toBe(404);
  });
});

describe('POST /api/blog', () => {
  test('a non-admin cannot create a post', async () => {
    const { accessToken: userToken } = await createUser();
    const res = await request(app)
      .post('/api/blog')
      .set('Authorization', `Bearer ${userToken}`)
      .send({ titleEn: 'Hello', titleBn: 'হ্যালো' });
    expect(res.status).toBe(403);
    expect(res.body.error.code).toBe('FORBIDDEN');
  });

  test('an admin can create a post and the response is the bare post object', async () => {
    const { accessToken: adminToken } = await createUser({ role: 'admin' });
    const res = await request(app)
      .post('/api/blog')
      .set('Authorization', `Bearer ${adminToken}`)
      .send({ titleEn: 'Hello', titleBn: 'হ্যালো', category: 'stories' });
    expect(res.status).toBe(201);
    expect(res.body.titleEn).toBe('Hello');
    expect(res.body.category).toBe('stories');
    expect(res.body.isPublished).toBe(true); // default
    expect(res.body.post).toBeUndefined(); // bare, not wrapped
  });
});

describe('PUT /api/blog/:id', () => {
  test('partial update only changes the given fields', async () => {
    const { user: admin, accessToken: adminToken } = await createUser({ role: 'admin' });
    const post = await createBlogPost({ creator: admin, titleEn: 'Original' });

    const res = await request(app)
      .put(`/api/blog/${post.id}`)
      .set('Authorization', `Bearer ${adminToken}`)
      .send({ isPublished: false });
    expect(res.status).toBe(200);
    expect(res.body.isPublished).toBe(false);
    expect(res.body.titleEn).toBe('Original'); // untouched
  });
});

describe('DELETE /api/blog/:id', () => {
  test('an admin can hard-delete a post', async () => {
    const { user: admin, accessToken: adminToken } = await createUser({ role: 'admin' });
    const post = await createBlogPost({ creator: admin });

    const res = await request(app).delete(`/api/blog/${post.id}`).set('Authorization', `Bearer ${adminToken}`);
    expect(res.status).toBe(204);

    const [stillThere] = await db.select().from(schema.blogPosts).where(eq(schema.blogPosts.id, post.id));
    expect(stillThere).toBeUndefined();
  });
});

describe('Bookmarks', () => {
  test('add, list, and remove are idempotent and scoped per-user', async () => {
    const { user: admin } = await createUser({ role: 'admin' });
    const { accessToken: userToken } = await createUser();
    const { accessToken: otherUserToken } = await createUser();
    const post = await createBlogPost({ creator: admin });

    // Add twice — idempotent, no error, no duplicate row.
    await request(app).post(`/api/blog/${post.id}/bookmark`).set('Authorization', `Bearer ${userToken}`).expect(204);
    await request(app).post(`/api/blog/${post.id}/bookmark`).set('Authorization', `Bearer ${userToken}`).expect(204);

    const list = await request(app).get('/api/blog/bookmarks').set('Authorization', `Bearer ${userToken}`);
    expect(list.status).toBe(200);
    expect(list.body).toEqual([post.id]);

    // A different user has no bookmarks of their own.
    const otherList = await request(app)
      .get('/api/blog/bookmarks')
      .set('Authorization', `Bearer ${otherUserToken}`);
    expect(otherList.body).toEqual([]);

    // Remove twice — idempotent, no error either time.
    await request(app)
      .delete(`/api/blog/${post.id}/bookmark`)
      .set('Authorization', `Bearer ${userToken}`)
      .expect(204);
    await request(app)
      .delete(`/api/blog/${post.id}/bookmark`)
      .set('Authorization', `Bearer ${userToken}`)
      .expect(204);

    const listAfter = await request(app).get('/api/blog/bookmarks').set('Authorization', `Bearer ${userToken}`);
    expect(listAfter.body).toEqual([]);
  });
});
