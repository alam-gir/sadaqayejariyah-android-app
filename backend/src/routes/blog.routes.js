'use strict';

const express = require('express');
const { eq, and, desc } = require('drizzle-orm');
const db = require('../lib/db');
const { blogPosts, blogBookmarks } = require('../db/schema');
const { Errors } = require('../lib/errors');
const { requireAuth, requireAdmin, requireNotBlocked } = require('../middleware/auth');
const { validateBody, validateParams } = require('../middleware/validate');
const { idParamSchema, createBlogPostSchema, updateBlogPostSchema } = require('../schemas/blog.schemas');
const { serializeBlogPost } = require('../lib/serializers');
const { notifyAll } = require('../lib/notifications');

const router = express.Router();

// Same pattern as competitions.routes.js: every route in this file requires
// a valid, non-blocked session — a blocked user's token stops working here
// immediately too, not just on competition routes.
router.use(requireAuth, requireNotBlocked);

async function loadPostOr404(id) {
  const [post] = await db.select().from(blogPosts).where(eq(blogPosts.id, id));
  if (!post) throw Errors.notFound('Blog post not found.');
  return post;
}

// Same visibility rule as competitions: an unpublished post doesn't exist
// as far as a non-admin caller can tell — 404, not 403, so drafts aren't
// even confirmed to exist.
function visibleToRole(post, role) {
  return role === 'admin' || post.isPublished;
}

// ---- Posts ---------------------------------------------------------------

// GET /api/blog
router.get('/', async (req, res, next) => {
  try {
    const whereClause = req.user.role === 'admin' ? undefined : eq(blogPosts.isPublished, true);
    const posts = await db.select().from(blogPosts).where(whereClause).orderBy(desc(blogPosts.createdAt));
    res.status(200).json(posts.map(serializeBlogPost));
  } catch (err) {
    next(err);
  }
});

// GET /api/blog/bookmarks — registered BEFORE "/:id" on purpose: Express
// matches routes in registration order, and "bookmarks" would otherwise be
// captured by "/:id" first and rejected by idParamSchema's UUID check
// (400) instead of ever reaching this handler.
router.get('/bookmarks', async (req, res, next) => {
  try {
    const bookmarks = await db
      .select({ blogId: blogBookmarks.blogId })
      .from(blogBookmarks)
      .where(eq(blogBookmarks.userId, req.user.id));
    res.status(200).json(bookmarks.map((b) => b.blogId));
  } catch (err) {
    next(err);
  }
});

// GET /api/blog/:id
router.get('/:id', validateParams(idParamSchema), async (req, res, next) => {
  try {
    const post = await loadPostOr404(req.params.id);
    if (!visibleToRole(post, req.user.role)) {
      throw Errors.notFound('Blog post not found.');
    }
    res.status(200).json(serializeBlogPost(post));
  } catch (err) {
    next(err);
  }
});

// POST /api/blog
router.post('/', requireAdmin, validateBody(createBlogPostSchema), async (req, res, next) => {
  try {
    const body = req.body;
    const [post] = await db
      .insert(blogPosts)
      .values({
        titleEn: body.titleEn,
        titleBn: body.titleBn,
        ...(body.excerptEn !== undefined ? { excerptEn: body.excerptEn } : {}),
        ...(body.excerptBn !== undefined ? { excerptBn: body.excerptBn } : {}),
        ...(body.contentEn !== undefined ? { contentEn: body.contentEn } : {}),
        ...(body.contentBn !== undefined ? { contentBn: body.contentBn } : {}),
        ...(body.category !== undefined ? { category: body.category } : {}),
        coverImageUrl: body.coverImageUrl ?? null,
        ...(body.author !== undefined ? { author: body.author } : {}),
        ...(body.readTimeMinutes !== undefined ? { readTimeMinutes: body.readTimeMinutes } : {}),
        ...(body.isPublished !== undefined ? { isPublished: body.isPublished } : {}),
        createdBy: req.user.id,
      })
      .returning();

    // isPublished defaults to true at the schema level, so a create call that never mentions
    // it at all is still an immediate publish — check the FINAL row, not just whether the
    // caller's body happened to include the field.
    if (post.isPublished) {
      await notifyAll({
        type: 'blog',
        titleEn: 'New blog post',
        titleBn: 'নতুন ব্লগ পোস্ট',
        bodyEn: post.titleEn,
        bodyBn: post.titleBn,
        entityId: post.id,
      });
    }

    res.status(201).json(serializeBlogPost(post));
  } catch (err) {
    next(err);
  }
});

// PUT /api/blog/:id
router.put(
  '/:id',
  requireAdmin,
  validateParams(idParamSchema),
  validateBody(updateBlogPostSchema),
  async (req, res, next) => {
    try {
      const existing = await loadPostOr404(req.params.id);
      const body = req.body;
      const patch = {
        ...(body.titleEn !== undefined ? { titleEn: body.titleEn } : {}),
        ...(body.titleBn !== undefined ? { titleBn: body.titleBn } : {}),
        ...(body.excerptEn !== undefined ? { excerptEn: body.excerptEn } : {}),
        ...(body.excerptBn !== undefined ? { excerptBn: body.excerptBn } : {}),
        ...(body.contentEn !== undefined ? { contentEn: body.contentEn } : {}),
        ...(body.contentBn !== undefined ? { contentBn: body.contentBn } : {}),
        ...(body.category !== undefined ? { category: body.category } : {}),
        ...(body.coverImageUrl !== undefined ? { coverImageUrl: body.coverImageUrl } : {}),
        ...(body.author !== undefined ? { author: body.author } : {}),
        ...(body.readTimeMinutes !== undefined ? { readTimeMinutes: body.readTimeMinutes } : {}),
        ...(body.isPublished !== undefined ? { isPublished: body.isPublished } : {}),
      };
      // updateBlogPostSchema allows an empty `{}` body — skip the UPDATE
      // (which would otherwise have an empty, invalid SET clause) and
      // return the row unchanged.
      const [post] =
        Object.keys(patch).length > 0
          ? await db.update(blogPosts).set(patch).where(eq(blogPosts.id, req.params.id)).returning()
          : [existing];

      // Same create-as-draft-then-publish transition guard as competitions: only the
      // moment it FIRST becomes published, not every subsequent edit of a published post.
      if (!existing.isPublished && post.isPublished) {
        await notifyAll({
          type: 'blog',
          titleEn: 'New blog post',
          titleBn: 'নতুন ব্লগ পোস্ট',
          bodyEn: post.titleEn,
          bodyBn: post.titleBn,
          entityId: post.id,
        });
      }

      res.status(200).json(serializeBlogPost(post));
    } catch (err) {
      next(err);
    }
  }
);

// DELETE /api/blog/:id
router.delete('/:id', requireAdmin, validateParams(idParamSchema), async (req, res, next) => {
  try {
    await loadPostOr404(req.params.id);
    // Hard delete, matching the original local-only app's behavior — no
    // archive/soft-delete concept exists for blog posts (unlike
    // competitions, which are archived, never deleted).
    await db.delete(blogPosts).where(eq(blogPosts.id, req.params.id));
    res.status(204).send();
  } catch (err) {
    next(err);
  }
});

// ---- Bookmarks (per-post actions) -----------------------------------------

// POST /api/blog/:id/bookmark — idempotent add.
router.post('/:id/bookmark', validateParams(idParamSchema), async (req, res, next) => {
  try {
    await loadPostOr404(req.params.id);
    // Idempotent add: onConflictDoNothing is a genuine no-op if already
    // bookmarked (there's nothing else on this row to touch anyway).
    await db
      .insert(blogBookmarks)
      .values({ userId: req.user.id, blogId: req.params.id })
      .onConflictDoNothing({ target: [blogBookmarks.userId, blogBookmarks.blogId] });
    res.status(204).send();
  } catch (err) {
    next(err);
  }
});

// DELETE /api/blog/:id/bookmark — idempotent remove.
router.delete('/:id/bookmark', validateParams(idParamSchema), async (req, res, next) => {
  try {
    // Deleting an already-absent bookmark is a silent no-op — Drizzle's
    // delete() (like Prisma's deleteMany) doesn't throw when zero rows
    // match, so no try/catch is needed just to ignore that case.
    await db
      .delete(blogBookmarks)
      .where(and(eq(blogBookmarks.userId, req.user.id), eq(blogBookmarks.blogId, req.params.id)));
    res.status(204).send();
  } catch (err) {
    next(err);
  }
});

module.exports = router;
