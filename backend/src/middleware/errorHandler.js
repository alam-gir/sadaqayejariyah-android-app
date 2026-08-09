'use strict';

const { AppError } = require('../lib/errors');
const logger = require('../lib/logger');

/**
 * Centralized error handler. Every error path in the app — thrown
 * AppErrors, zod failures (wrapped as AppError in middleware/validate.js),
 * raw Postgres driver errors, and unexpected exceptions — funnels through
 * here and always emits the { error: { code, message } } shape from the
 * spec. Nothing upstream should ever call res.status().json({...})
 * directly for an error.
 */
// eslint-disable-next-line no-unused-vars
function errorHandler(err, req, res, next) {
  if (err instanceof AppError) {
    if (err.status >= 500) {
      logger.error({ err, path: req.path }, 'Request failed with server error');
    }
    return res.status(err.status).json({
      error: {
        code: err.code,
        message: err.message,
        ...(err.details ? { details: err.details } : {}),
      },
    });
  }

  // The `postgres` driver (via drizzle-orm's postgres-js adapter) wraps the
  // real Postgres error in `err.cause`, with the Postgres error code at
  // `err.cause.code` — verified directly against a real Postgres instance.
  // This is a safety net only: every route that can hit a unique
  // constraint via user input handles it explicitly (see
  // submissionService.js for the one that matters most); this exists for
  // any constraint violation that reaches all the way up here unhandled.
  const pgCode = err.cause && err.cause.code;
  if (pgCode === '23505') {
    return res.status(409).json({
      error: { code: 'DUPLICATE', message: 'A record with the same unique value already exists.' },
    });
  }

  logger.error({ err, path: req.path }, 'Unhandled error');
  return res.status(500).json({
    error: { code: 'INTERNAL_ERROR', message: 'An unexpected error occurred.' },
  });
}

function notFoundHandler(req, res) {
  res.status(404).json({ error: { code: 'NOT_FOUND', message: 'No route matches this request.' } });
}

module.exports = { errorHandler, notFoundHandler };
