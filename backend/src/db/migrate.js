'use strict';

// Standalone production migration runner. Applies every pending migration
// under backend/drizzle/ using drizzle-orm's own postgres-js migrator
// (rather than shelling out to the drizzle-kit CLI) — this is the
// recommended approach for "run once on container start" deployments,
// since it doesn't need the drizzle-kit CLI (a dev dependency) present in
// the production image at all. Tracks applied migrations in Postgres in
// the `drizzle.__drizzle_migrations` table, same as `drizzle-kit migrate`
// would, so it's safe to run on every container start — a no-op if the DB
// is already up to date. See Dockerfile's CMD.
const path = require('node:path');
const postgres = require('postgres');
const { drizzle } = require('drizzle-orm/postgres-js');
const { migrate } = require('drizzle-orm/postgres-js/migrator');
const config = require('../config/env');
const logger = require('../lib/logger');

async function runMigrations() {
  // A dedicated, single-connection client for the migration run — separate
  // from the app's normal pooled client in lib/db.js, and closed
  // immediately afterward rather than kept open for the app's lifetime.
  const migrationClient = postgres(config.DATABASE_URL, { max: 1 });
  const db = drizzle(migrationClient);

  try {
    await migrate(db, { migrationsFolder: path.join(__dirname, '..', '..', 'drizzle') });
    logger.info('Database migrations applied (or already up to date).');
  } finally {
    await migrationClient.end();
  }
}

if (require.main === module) {
  runMigrations().catch((err) => {
    logger.error({ err }, 'Database migration failed');
    process.exit(1);
  });
}

module.exports = { runMigrations };
