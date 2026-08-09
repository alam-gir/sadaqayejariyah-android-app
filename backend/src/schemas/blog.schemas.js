'use strict';

const { z } = require('zod');

const uuidSchema = z.string().uuid();
const idParamSchema = z.object({ id: uuidSchema });

const createBlogPostSchema = z.object({
  titleEn: z.string().trim().min(1).max(300),
  titleBn: z.string().trim().min(1).max(300),
  excerptEn: z.string().trim().max(2000).optional(),
  excerptBn: z.string().trim().max(2000).optional(),
  contentEn: z.string().max(200000).optional(),
  contentBn: z.string().max(200000).optional(),
  category: z.enum(['quran_hadith', 'faith', 'lifestyle', 'stories']).optional(),
  coverImageUrl: z.string().trim().url().max(2000).nullable().optional(),
  author: z.string().trim().max(200).optional(),
  readTimeMinutes: z.number().int().min(1).max(999).optional(),
  isPublished: z.boolean().optional(),
});

const updateBlogPostSchema = createBlogPostSchema.partial();

module.exports = { idParamSchema, createBlogPostSchema, updateBlogPostSchema };
