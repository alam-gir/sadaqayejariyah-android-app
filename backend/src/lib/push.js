'use strict';

const admin = require('firebase-admin');
const config = require('../config/env');
const logger = require('./logger');

let _app = null;
let _warnedOnce = false;

const STALE_TOKEN_ERROR_CODES = new Set([
  'messaging/invalid-registration-token',
  'messaging/registration-token-not-registered',
]);

function firebaseApp() {
  if (_app) return _app;
  if (!config.FIREBASE_SERVICE_ACCOUNT_BASE64) return null;

  const serviceAccount = JSON.parse(
    Buffer.from(config.FIREBASE_SERVICE_ACCOUNT_BASE64, 'base64').toString('utf8')
  );
  _app = admin.initializeApp({ credential: admin.credential.cert(serviceAccount) });
  return _app;
}

/**
 * Sends a data-only FCM message (deliberately no `notification` block — see
 * BACKEND_API_SPEC.md § "Notification triggers & deep-link contract": a data-only payload
 * always reaches the Android client's FirebaseMessagingService, in every app state
 * (foreground/background/killed), so the client has full, consistent control over how the
 * system notification is built and what it deep-links to. A hybrid notification+data payload
 * would let the OS handle background delivery itself, skipping the client's own code and losing
 * that control.
 *
 * Best-effort by design: never throws for "no Firebase configured" or "some tokens failed" —
 * callers (lib/notifications.js) always succeed at writing the notification row regardless of
 * whether push delivery itself worked. Returns the subset of `tokens` FCM reported as
 * invalid/unregistered, so the caller can delete them from device_tokens.
 *
 * Carries BOTH languages (titleEn/titleBn/bodyEn/bodyBn), not a single pre-picked string — the
 * backend has no per-user language preference to pick with (that's a local, on-device setting,
 * see core/localization/Lang on the Android side), so the client itself chooses which to display
 * when it builds the system notification, exactly like the in-app Notification Center already
 * does for the same content.
 *
 * @param {string[]} tokens
 * @param {{type: string, titleEn: string, titleBn: string, bodyEn: string, bodyBn: string, entityId?: string|null, notificationId: string}} data
 * @returns {Promise<string[]>} tokens to remove (stale/unregistered)
 */
async function sendDataMessage(tokens, data) {
  if (tokens.length === 0) return [];

  const app = firebaseApp();
  if (!app) {
    if (!_warnedOnce) {
      logger.warn(
        'FIREBASE_SERVICE_ACCOUNT_BASE64 is not configured — notifications are being recorded ' +
          'but no push will be sent. See backend/README.md to set up a Firebase project.'
      );
      _warnedOnce = true;
    }
    return [];
  }

  const message = {
    tokens,
    data: {
      type: data.type,
      titleEn: data.titleEn,
      titleBn: data.titleBn,
      bodyEn: data.bodyEn,
      bodyBn: data.bodyBn,
      entityId: data.entityId ?? '',
      notificationId: data.notificationId,
    },
    android: { priority: 'high' },
  };

  let response;
  try {
    response = await admin.messaging(app).sendEachForMulticast(message);
  } catch (err) {
    logger.error({ err }, 'FCM sendEachForMulticast failed');
    return [];
  }

  const staleTokens = [];
  response.responses.forEach((r, i) => {
    if (!r.success && STALE_TOKEN_ERROR_CODES.has(r.error?.code)) {
      staleTokens.push(tokens[i]);
    }
  });
  return staleTokens;
}

module.exports = { sendDataMessage };
