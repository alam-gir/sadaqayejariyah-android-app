'use strict';

const postgres = require('postgres');
const { drizzle } = require('drizzle-orm/postgres-js');
const config = require('../config/env');
const schema = require('../db/schema');

// Single shared postgres-js connection pool + Drizzle instance (same
// rationale as the old single shared PrismaClient — creating one per
// request exhausts DB connections). The underlying postgres-js client is
// reachable at `db.$client` (drizzle exposes it under that name) for
// graceful shutdown — see server.js.
const queryClient = postgres(config.DATABASE_URL, {
  // Keep the pool modest; this is a small API, not a high-throughput service.
  max: config.isTest ? 5 : 10,
});

const db = drizzle(queryClient, { schema });

module.exports = db;
