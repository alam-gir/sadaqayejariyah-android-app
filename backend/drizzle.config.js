'use strict';

// drizzle-kit configuration. Used only for `npm run db:generate` (authoring
// new migrations) and `npm run db:studio` (local DB browser) — it is NOT
// used at runtime by the app itself (see src/lib/db.js for the runtime
// client, src/db/migrate.js for the production migration runner).
const path = require('node:path');
require('dotenv').config({ path: path.join(__dirname, '.env') });

/** @type {import('drizzle-kit').Config} */
module.exports = {
  schema: './src/db/schema.js',
  out: './drizzle',
  dialect: 'postgresql',
  dbCredentials: {
    url: process.env.DATABASE_URL || 'postgresql://sadaqaye:devpassword@127.0.0.1:5544/sadaqaye_jariyah_test?schema=public',
  },
  verbose: true,
  strict: true,
};
