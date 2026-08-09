'use strict';

const express = require('express');
const helmet = require('helmet');
const cors = require('cors');
const pinoHttp = require('pino-http');
const config = require('./config/env');
const logger = require('./lib/logger');
const apiRoutes = require('./routes');
const { globalLimiter } = require('./middleware/rateLimiters');
const { errorHandler, notFoundHandler } = require('./middleware/errorHandler');

function buildApp() {
  const app = express();

  // Behind Nginx in production — needed for correct req.ip (used by rate
  // limiters) and secure-cookie/proto detection.
  app.set('trust proxy', config.TRUST_PROXY);

  app.use(helmet());

  const corsOrigins = config.CORS_ORIGIN === '*' ? '*' : config.CORS_ORIGIN.split(',').map((o) => o.trim());
  app.use(cors({ origin: corsOrigins }));

  app.use(express.json({ limit: '1mb' }));

  app.use(
    pinoHttp({
      logger,
      // Never log Authorization headers, cookies, or bodies (which may
      // contain passwords/tokens/reset codes) — logger redaction in
      // lib/logger.js is defense in depth, but we also just don't
      // serialize the raw request/response bodies at all here.
      serializers: {
        req(req) {
          return { method: req.method, url: req.url, id: req.id };
        },
        res(res) {
          return { statusCode: res.statusCode };
        },
      },
      autoLogging: !config.isTest,
    })
  );

  app.use('/api', globalLimiter);

  app.get('/health', (req, res) => {
    res.status(200).json({ status: 'ok', time: new Date().toISOString() });
  });

  app.use('/api', apiRoutes);

  app.use(notFoundHandler);
  app.use(errorHandler);

  return app;
}

module.exports = buildApp;
