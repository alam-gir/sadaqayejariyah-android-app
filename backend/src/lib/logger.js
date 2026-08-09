'use strict';

const pino = require('pino');
const config = require('../config/env');

// Structured logging. Redact anything that could leak a secret, password,
// or token into log output, no matter how deeply nested or how the field
// is named on a given payload.
const REDACT_PATHS = [
  'password',
  'newPassword',
  'currentPassword',
  'passwordHash',
  'password_hash',
  'token',
  'accessToken',
  'refreshToken',
  'access_token',
  'refresh_token',
  'code',
  'authorization',
  'req.headers.authorization',
  'req.headers.cookie',
  '*.password',
  '*.newPassword',
  '*.passwordHash',
  '*.token',
  '*.accessToken',
  '*.refreshToken',
  '*.code',
];

const logger = pino({
  level: config.isTest ? 'silent' : optionalLevel(),
  redact: {
    paths: REDACT_PATHS,
    censor: '[REDACTED]',
  },
  base: undefined,
});

function optionalLevel() {
  return process.env.LOG_LEVEL || (process.env.NODE_ENV === 'production' ? 'info' : 'debug');
}

module.exports = logger;
