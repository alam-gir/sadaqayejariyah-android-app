'use strict';

// Runs before each test file's module registry is set up, so config/env.js
// sees these values on its very first require() rather than falling back
// to (nonexistent) defaults. Tests run against a REAL Postgres database —
// see README "Running tests" for how to start one — never a mock/in-memory
// DB, because the whole point of several of these tests is proving that a
// real Postgres UNIQUE constraint + upsert behaves correctly under
// concurrency, which an in-memory fake cannot verify.
process.env.NODE_ENV = 'test';
process.env.DATABASE_URL =
  process.env.TEST_DATABASE_URL ||
  'postgresql://sadaqaye:devpassword@127.0.0.1:5544/sadaqaye_jariyah_test?schema=public';
process.env.JWT_SECRET =
  process.env.JWT_SECRET || 'test-only-jwt-secret-do-not-use-in-production-0123456789';
process.env.CORS_ORIGIN = '*';
process.env.LOG_LEVEL = 'silent';

// R2 is mocked in alerts.test.js (jest.mock('@aws-sdk/client-s3')) rather than hitting a real
// bucket — these values just need to be present and shaped correctly so lib/uploads.js's own
// "is R2 configured at all" checks pass; the mocked S3Client never actually reads them.
process.env.R2_ACCOUNT_ID = 'test-account-id';
process.env.R2_ACCESS_KEY_ID = 'test-access-key-id';
process.env.R2_SECRET_ACCESS_KEY = 'test-secret-access-key';
process.env.R2_BUCKET_NAME = 'test-bucket';
process.env.R2_PUBLIC_URL = 'https://test-bucket.example.r2.dev';

// `firebase-admin` itself is mocked wholesale (backend/__mocks__/firebase-admin.js, applied
// automatically to every test file) — this value just needs to be present and be valid base64
// of valid JSON so lib/push.js's own "is this configured at all" check passes and it reaches
// the (mocked) SDK calls; the mock never actually inspects its contents.
process.env.FIREBASE_SERVICE_ACCOUNT_BASE64 = Buffer.from(
  JSON.stringify({ project_id: 'test-project', client_email: 'test@example.com', private_key: 'test' })
).toString('base64');
