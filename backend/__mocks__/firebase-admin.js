'use strict';

// Automatically applied to EVERY test file by Jest's convention for manual mocks of node_modules
// packages (a __mocks__/<name>.js file adjacent to node_modules needs no per-file jest.mock()
// call) — every route that ends up calling lib/notifications.js (competitions, blog, admin) goes
// through lib/push.js -> firebase-admin, so this has to be a global mock, not something only
// notifications.test.js opts into, or every other test file would try to initialize a real
// Firebase app with fake credentials and fail.
//
// Default behavior: every send "succeeds" (no stale tokens) — good enough for test files that
// don't care about push behavior specifically. notifications.test.js overrides
// sendEachForMulticast's implementation per-test to exercise the stale-token-cleanup path.
const sendEachForMulticast = jest.fn().mockImplementation((message) =>
  Promise.resolve({
    responses: message.tokens.map(() => ({ success: true })),
  })
);

const initializeApp = jest.fn(() => ({}));
const cert = jest.fn((serviceAccount) => serviceAccount);
const messaging = jest.fn(() => ({ sendEachForMulticast }));

module.exports = {
  initializeApp,
  credential: { cert },
  messaging,
};
