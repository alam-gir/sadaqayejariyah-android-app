'use strict';

/**
 * AppError carries an HTTP status and a stable machine-readable `code` that
 * the centralized error handler serializes as { error: { code, message } },
 * matching docs/BACKEND_API_SPEC.md's error format exactly. Route handlers
 * throw these (or call next(err)) instead of hand-rolling res.status(...)
 * .json(...) blocks, so every error path funnels through one place.
 */
class AppError extends Error {
  constructor(status, code, message, details) {
    super(message);
    this.name = 'AppError';
    this.status = status;
    this.code = code;
    this.details = details;
  }
}

const Errors = {
  validation: (details) =>
    new AppError(400, 'VALIDATION_ERROR', 'The request body or query was invalid.', details),
  invalidCredentials: () =>
    new AppError(401, 'INVALID_CREDENTIALS', 'Phone number or password is incorrect.'),
  unauthorized: (message = 'Authentication is required.') =>
    new AppError(401, 'UNAUTHORIZED', message),
  userBlocked: () =>
    new AppError(403, 'USER_BLOCKED', 'Your account has been blocked.'),
  forbidden: (message = 'You do not have permission to perform this action.') =>
    new AppError(403, 'FORBIDDEN', message),
  notFound: (message = 'The requested resource was not found.') =>
    new AppError(404, 'NOT_FOUND', message),
  phoneTaken: () =>
    new AppError(409, 'PHONE_TAKEN', 'That phone number is already registered.'),
  notParticipant: () =>
    new AppError(403, 'NOT_PARTICIPANT', 'You must join this competition before submitting.'),
  userBanned: () =>
    new AppError(403, 'USER_BANNED', 'You have been banned from this competition.'),
  competitionNotLive: () =>
    new AppError(409, 'COMPETITION_NOT_LIVE', 'This competition is not currently accepting submissions.'),
  alreadySubmittedToday: () =>
    new AppError(
      409,
      'ALREADY_SUBMITTED_TODAY',
      'You have already submitted today. This competition allows only one submission per day.'
    ),
  rateLimited: (message = 'Too many requests. Please try again later.') =>
    new AppError(429, 'RATE_LIMITED', message),
  conflict: (code, message) => new AppError(409, code, message),
  internal: (message = 'An unexpected error occurred.') =>
    new AppError(500, 'INTERNAL_ERROR', message),
};

module.exports = { AppError, Errors };
