'use strict';

const { Errors } = require('../lib/errors');

/**
 * Validates req.body (or req.query) against a zod schema and replaces it
 * with the parsed/coerced result. Every route that accepts input uses
 * this — there is no route that trusts a raw client payload unvalidated.
 */
function validateBody(schema) {
  return (req, res, next) => {
    const result = schema.safeParse(req.body);
    if (!result.success) {
      return next(Errors.validation(result.error.flatten()));
    }
    req.body = result.data;
    next();
  };
}

function validateQuery(schema) {
  return (req, res, next) => {
    const result = schema.safeParse(req.query);
    if (!result.success) {
      return next(Errors.validation(result.error.flatten()));
    }
    req.query = result.data;
    next();
  };
}

function validateParams(schema) {
  return (req, res, next) => {
    const result = schema.safeParse(req.params);
    if (!result.success) {
      return next(Errors.validation(result.error.flatten()));
    }
    req.params = result.data;
    next();
  };
}

module.exports = { validateBody, validateQuery, validateParams };
