'use strict';

const { z } = require('zod');

const registerDeviceTokenSchema = z.object({
  token: z.string().trim().min(1).max(4096),
  platform: z.enum(['android', 'ios']).optional(),
});

const tokenParamSchema = z.object({
  // The FCM token itself, not a UUID — passed as a path segment for DELETE /api/device-tokens/:token.
  token: z.string().trim().min(1).max(4096),
});

const listNotificationsQuerySchema = z.object({
  page: z.coerce.number().int().min(1).optional().default(1),
  pageSize: z.coerce.number().int().min(1).max(100).optional().default(20),
});

const notificationIdParamSchema = z.object({ id: z.string().uuid() });

module.exports = {
  registerDeviceTokenSchema,
  tokenParamSchema,
  listNotificationsQuerySchema,
  notificationIdParamSchema,
};
