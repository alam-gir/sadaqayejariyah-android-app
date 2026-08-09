'use strict';

const config = require('./config/env');
const logger = require('./lib/logger');
const buildApp = require('./app');
const db = require('./lib/db');
const { bootstrapAdminIfNeeded } = require('./bootstrapAdmin');

async function main() {
  await bootstrapAdminIfNeeded();

  const app = buildApp();
  const server = app.listen(config.PORT, () => {
    logger.info({ port: config.PORT, env: config.NODE_ENV }, 'Sadaqaye Jariyah backend listening');
  });

  const shutdown = async (signal) => {
    logger.info({ signal }, 'Shutting down...');
    server.close(async () => {
      await db.$client.end();
      process.exit(0);
    });
    // Force-exit if graceful shutdown hangs.
    setTimeout(() => process.exit(1), 10000).unref();
  };

  process.on('SIGTERM', () => shutdown('SIGTERM'));
  process.on('SIGINT', () => shutdown('SIGINT'));
}

main().catch((err) => {
  logger.error({ err }, 'Fatal error during startup');
  process.exit(1);
});
