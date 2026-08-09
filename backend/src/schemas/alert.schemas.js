'use strict';

const { z } = require('zod');

const uuidSchema = z.string().uuid();
const idParamSchema = z.object({ id: uuidSchema });

// Full ISO 8601 timestamp — date AND time, unlike competitions' date-only
// start/end. z.coerce.date() accepts both `Z` and offset forms and
// produces a real Date, which is what Prisma's DateTime fields need.
const isoDateTimeSchema = z.coerce.date();

const baseAlertFields = {
  title: z.string().trim().max(200).nullable().optional(),
  message: z.string().trim().max(5000).nullable().optional(),
  imageUrl: z.string().trim().url().max(2000).nullable().optional(),
  frequency: z.enum(['once', 'daily']).optional(),
  startAt: isoDateTimeSchema.optional(),
  endAt: isoDateTimeSchema.nullable().optional(),
  isActive: z.boolean().optional(),
};

const createAlertSchema = z
  .object({
    ...baseAlertFields,
    startAt: isoDateTimeSchema, // required on create, optional on update
  })
  .refine((body) => (body.message && body.message.length > 0) || (body.imageUrl && body.imageUrl.length > 0), {
    message: 'An alert needs at least a message or an image.',
    path: ['message'],
  });

const updateAlertSchema = z.object(baseAlertFields).refine(
  (body) => {
    // Only enforce "at least one of message/imageUrl" on update if the caller is touching
    // either field — a PUT that only changes, say, isActive shouldn't have to re-satisfy this.
    if (body.message === undefined && body.imageUrl === undefined) return true;
    return (body.message && body.message.length > 0) || (body.imageUrl && body.imageUrl.length > 0);
  },
  { message: 'An alert needs at least a message or an image.', path: ['message'] }
);

const dismissAlertSchema = z.object({
  dontShowAgain: z.boolean().optional().default(false),
});

module.exports = { idParamSchema, createAlertSchema, updateAlertSchema, dismissAlertSchema };
