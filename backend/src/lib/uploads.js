'use strict';

const crypto = require('node:crypto');
const { S3Client, PutObjectCommand, DeleteObjectCommand } = require('@aws-sdk/client-s3');
const config = require('../config/env');

const MAX_UPLOAD_BYTES = 8 * 1024 * 1024; // 8MB, per BACKEND_API_SPEC.md § Image uploads

let _client = null;
function r2Client() {
  if (_client) return _client;
  if (!config.R2_ACCOUNT_ID || !config.R2_ACCESS_KEY_ID || !config.R2_SECRET_ACCESS_KEY) {
    throw new Error(
      'Cloudflare R2 is not configured (R2_ACCOUNT_ID / R2_ACCESS_KEY_ID / R2_SECRET_ACCESS_KEY). ' +
        'Set these in backend/.env before uploading images — see .env.example.'
    );
  }
  _client = new S3Client({
    region: 'auto',
    endpoint: `https://${config.R2_ACCOUNT_ID}.r2.cloudflarestorage.com`,
    credentials: {
      accessKeyId: config.R2_ACCESS_KEY_ID,
      secretAccessKey: config.R2_SECRET_ACCESS_KEY,
    },
  });
  return _client;
}

/**
 * Sniffs the actual file signature (magic bytes) rather than trusting the client-declared
 * Content-Type — an admin-only endpoint is lower-risk than a public one, but the spec commits to
 * "validated by content, not just declared MIME type," so this is genuinely checked, not assumed.
 * Returns {ext, contentType}, or null if the buffer isn't a recognized image format.
 */
function detectImageType(buffer) {
  if (buffer.length >= 3 && buffer[0] === 0xff && buffer[1] === 0xd8 && buffer[2] === 0xff) {
    return { ext: 'jpg', contentType: 'image/jpeg' };
  }
  if (
    buffer.length >= 8 &&
    buffer[0] === 0x89 &&
    buffer[1] === 0x50 &&
    buffer[2] === 0x4e &&
    buffer[3] === 0x47 &&
    buffer[4] === 0x0d &&
    buffer[5] === 0x0a &&
    buffer[6] === 0x1a &&
    buffer[7] === 0x0a
  ) {
    return { ext: 'png', contentType: 'image/png' };
  }
  if (
    buffer.length >= 12 &&
    buffer.toString('ascii', 0, 4) === 'RIFF' &&
    buffer.toString('ascii', 8, 12) === 'WEBP'
  ) {
    return { ext: 'webp', contentType: 'image/webp' };
  }
  return null;
}

/**
 * Validates and uploads an image buffer to the R2 bucket, returning the absolute public URL
 * it's reachable at (R2_PUBLIC_URL + key). Throws a plain Error with a `.userMessage` the route
 * can turn into a 400 if the buffer isn't a real image of an allowed type.
 */
async function saveUploadedImage(buffer) {
  const detected = detectImageType(buffer);
  if (!detected) {
    const err = new Error('Uploaded file is not a valid JPEG, PNG, or WebP image.');
    err.userMessage = err.message;
    throw err;
  }
  if (!config.R2_BUCKET_NAME || !config.R2_PUBLIC_URL) {
    const err = new Error('Image uploads are not configured on this server (R2_BUCKET_NAME / R2_PUBLIC_URL missing).');
    err.userMessage = err.message;
    throw err;
  }

  const key = `${crypto.randomUUID()}.${detected.ext}`;
  await r2Client().send(
    new PutObjectCommand({
      Bucket: config.R2_BUCKET_NAME,
      Key: key,
      Body: buffer,
      ContentType: detected.contentType,
      // A generated, content-addressed-by-uuid key is never reused, so the object
      // can be cached forever — matches the immutable Cache-Control used when this
      // was served locally.
      CacheControl: 'public, max-age=31536000, immutable',
    })
  );

  return { key, url: `${config.R2_PUBLIC_URL}/${key}` };
}

/**
 * Deletes an uploaded image from R2, given the public URL that was returned when it was
 * uploaded. Silently does nothing if the URL isn't one of ours (e.g. was never set, or points
 * somewhere else entirely) — callers should call this on every "this image is no longer
 * referenced" event (a PUT that changes/clears imageUrl, or a DELETE of the owning resource)
 * without needing to first check whether there's actually anything to clean up.
 */
async function deleteUploadedImage(url) {
  if (!url || !config.R2_PUBLIC_URL || !url.startsWith(`${config.R2_PUBLIC_URL}/`)) return;
  const key = url.slice(config.R2_PUBLIC_URL.length + 1);
  if (!key) return;

  try {
    await r2Client().send(new DeleteObjectCommand({ Bucket: config.R2_BUCKET_NAME, Key: key }));
  } catch (err) {
    // Best-effort: an orphaned R2 object is a minor storage-cost leak, not a
    // correctness problem worth failing the caller's actual request over
    // (e.g. don't fail "delete this alert" just because R2 cleanup hiccuped).
    // eslint-disable-next-line no-console
    console.error(`Failed to delete R2 object for ${url}:`, err.message);
  }
}

module.exports = { MAX_UPLOAD_BYTES, detectImageType, saveUploadedImage, deleteUploadedImage };
