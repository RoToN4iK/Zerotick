const angular = require('angular-eslint');
const { defineConfig } = require('eslint/config');
const tseslint = require('typescript-eslint');

module.exports = defineConfig({
  files: ['src/**/*.ts'],
  extends: [tseslint.configs.base],
  plugins: { '@angular-eslint': angular.tsPlugin },
  languageOptions: { parserOptions: { projectService: true } },
  rules: {
    '@angular-eslint/no-uncalled-signals': 'error',
    '@angular-eslint/reactive-context-must-read-signal': 'error',
    '@typescript-eslint/no-unnecessary-condition': 'error',
    '@typescript-eslint/restrict-template-expressions': ['error', { allowNumber: true }],
  },
});
