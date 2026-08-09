'use strict';

const express = require('express');
const authRoutes = require('./auth.routes');
const adminRoutes = require('./admin.routes');
const competitionsRoutes = require('./competitions.routes');
const blogRoutes = require('./blog.routes');
const alertsRoutes = require('./alerts.routes');
const uploadsRoutes = require('./uploads.routes');
const deviceTokensRoutes = require('./deviceTokens.routes');
const notificationsRoutes = require('./notifications.routes');
const syncRoutes = require('./sync.routes');

const router = express.Router();

router.use('/auth', authRoutes);
router.use('/admin/uploads', uploadsRoutes);
router.use('/admin', adminRoutes);
router.use('/competitions', competitionsRoutes);
router.use('/blog', blogRoutes);
router.use('/alerts', alertsRoutes);
router.use('/device-tokens', deviceTokensRoutes);
router.use('/notifications', notificationsRoutes);
router.use('/sync', syncRoutes);

module.exports = router;
