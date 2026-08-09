'use strict';

const { z } = require('zod');

// E.164-ish phone: leading + and 8-15 digits. The Android client is
// responsible for formatting via countryCode/countryIso before sending.
const phoneSchema = z
  .string()
  .trim()
  .regex(/^\+[1-9]\d{7,14}$/, 'Phone number must be in E.164 format, e.g. +8801xxxxxxxxx.');

// Registration requires a password, min 8 chars — there is no
// passwordless account-creation path anywhere in this schema set.
const passwordSchema = z.string().min(8, 'Password must be at least 8 characters.').max(200);

const registerSchema = z.object({
  name: z.string().trim().min(1).max(200),
  phone: phoneSchema,
  countryCode: z.string().trim().min(1).max(10),
  countryIso: z.string().trim().min(2).max(2),
  password: passwordSchema,
});

const loginSchema = z.object({
  phone: phoneSchema,
  password: z.string().min(1),
});

const refreshSchema = z.object({
  refreshToken: z.string().min(1),
});

const logoutSchema = z.object({
  refreshToken: z.string().min(1),
});

const updateMeSchema = z
  .object({
    name: z.string().trim().min(1).max(200).optional(),
    avatarUrl: z.string().trim().url().max(2000).nullable().optional(),
  })
  .refine((data) => data.name !== undefined || data.avatarUrl !== undefined, {
    message: 'At least one field must be provided.',
  });

const updatePhoneSchema = z.object({
  newPhone: phoneSchema,
});

const passwordResetRequestSchema = z.object({
  phone: phoneSchema,
});

const passwordResetConfirmSchema = z.object({
  phone: phoneSchema,
  code: z.string().trim().regex(/^\d{6}$/, 'Code must be 6 digits.'),
  newPassword: passwordSchema,
});

module.exports = {
  phoneSchema,
  passwordSchema,
  registerSchema,
  loginSchema,
  refreshSchema,
  logoutSchema,
  updateMeSchema,
  updatePhoneSchema,
  passwordResetRequestSchema,
  passwordResetConfirmSchema,
};
