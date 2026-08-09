'use strict';

const express = require('express');
const multer = require('multer');
const { requireAuth, requireAdmin, requireNotBlocked } = require('../middleware/auth');
const { Errors } = require('../lib/errors');
const { MAX_UPLOAD_BYTES, saveUploadedImage } = require('../lib/uploads');

const router = express.Router();

router.use(requireAuth, requireNotBlocked, requireAdmin);

// Memory storage: files are small (8MB cap) and need their bytes inspected
// (real magic-byte check, not the client-declared Content-Type) before
// they're trusted enough to write to disk — buffering first is simpler and
// safer here than streaming straight to a file we might then have to
// delete because it turned out not to be an image at all.
const upload = multer({
  storage: multer.memoryStorage(),
  limits: { fileSize: MAX_UPLOAD_BYTES, files: 1 },
});

// POST /api/admin/uploads/image
router.post('/image', (req, res, next) => {
  upload.single('image')(req, res, async (err) => {
    if (err instanceof multer.MulterError) {
      if (err.code === 'LIMIT_FILE_SIZE') {
        return next(Errors.validation({ image: [`File exceeds the ${MAX_UPLOAD_BYTES / (1024 * 1024)}MB limit.`] }));
      }
      return next(Errors.validation({ image: [err.message] }));
    }
    if (err) return next(err);

    if (!req.file) {
      return next(Errors.validation({ image: ['No image file was provided (expected multipart field "image").'] }));
    }

    try {
      const { url } = await saveUploadedImage(req.file.buffer);
      res.status(201).json({ url });
    } catch (saveErr) {
      if (saveErr.userMessage) {
        return next(Errors.validation({ image: [saveErr.userMessage] }));
      }
      next(saveErr);
    }
  });
});

module.exports = router;
