'use strict';

module.exports = {
  testEnvironment: 'node',
  testMatch: ['**/src/__tests__/**/*.test.js'],
  setupFiles: ['<rootDir>/src/__tests__/env.setup.js'],
  testTimeout: 30000,
};
