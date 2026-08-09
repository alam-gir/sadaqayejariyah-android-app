'use strict';

const MS_PER_DAY = 86400000;

/**
 * Computes the UTC-anchored "epoch day" for a given instant, exactly as
 * specified: floor(unix_ms / 86400000). This is always derived from the
 * server clock — callers must never accept an epoch_day (or a client-local
 * date that could act as one) directly from the client as authoritative.
 *
 * @param {Date} [date] defaults to now
 * @returns {number} integer day count since the Unix epoch, UTC
 */
function epochDayFromDate(date = new Date()) {
  return Math.floor(date.getTime() / MS_PER_DAY);
}

/**
 * Converts a SQL DATE column value (stored as a UTC midnight Date by
 * Prisma for @db.Date fields) into an epoch day integer, for comparison
 * against submission epoch_day values.
 */
function epochDayFromSqlDate(date) {
  return Math.floor(Date.UTC(date.getUTCFullYear(), date.getUTCMonth(), date.getUTCDate()) / MS_PER_DAY);
}

function dateFromEpochDay(epochDay) {
  return new Date(epochDay * MS_PER_DAY);
}

module.exports = { MS_PER_DAY, epochDayFromDate, epochDayFromSqlDate, dateFromEpochDay };
