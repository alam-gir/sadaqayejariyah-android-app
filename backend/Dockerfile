# syntax=docker/dockerfile:1

# ---- Base -----------------------------------------------------------------
FROM node:20-alpine AS base
WORKDIR /app

# ---- Dependencies (cached layer) ------------------------------------------
FROM base AS deps
COPY package.json package-lock.json* ./
RUN npm install --omit=dev

# ---- Runtime image ----------------------------------------------------------
FROM base AS runtime
ENV NODE_ENV=production

# Run as a non-root user, not the default root.
RUN addgroup -S app && adduser -S app -G app

COPY --from=deps /app/node_modules ./node_modules
COPY package.json ./
COPY drizzle ./drizzle
COPY src ./src

RUN chown -R app:app /app
USER app

EXPOSE 3000

HEALTHCHECK --interval=30s --timeout=5s --start-period=15s --retries=3 \
  CMD node -e "require('http').get('http://127.0.0.1:' + (process.env.PORT || 3000) + '/health', r => process.exit(r.statusCode === 200 ? 0 : 1)).on('error', () => process.exit(1))"

# Apply pending migrations, then start the server. Safe to run on every
# container start: src/db/migrate.js (drizzle-orm's own postgres-js
# migrator, not the drizzle-kit CLI — that's a devDependency not present in
# this production image at all) is a no-op if the DB is already up to
# date, tracking applied migrations in a `drizzle.__drizzle_migrations`
# table the same way `drizzle-kit migrate` would.
CMD ["sh", "-c", "node src/db/migrate.js && node src/server.js"]
