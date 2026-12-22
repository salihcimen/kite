// ESLint flat config for the JavaScript parts: bridge, desktop app, relay.
const js = require('@eslint/js');
const globals = require('globals');

module.exports = [
  { ignores: ['**/node_modules/**', 'apps/desktop/dist/**', 'apps/desktop/bridge/**', 'apps/mobile/**', 'services/relay/dist/**', 'branding/**', 'video/**', 'assets/**'] },
  js.configs.recommended,
  {
    languageOptions: { ecmaVersion: 2023, sourceType: 'commonjs', globals: { ...globals.node } },
    rules: {
      'no-unused-vars': ['warn', { args: 'none', caughtErrors: 'none', varsIgnorePattern: '^_' }],
      'no-empty': ['error', { allowEmptyCatch: true }],
      'no-control-regex': 'off',
    },
  },
  {
    files: ['apps/desktop/renderer/**/*.js'],
    ignores: ['apps/desktop/renderer/i18n.js'],
    languageOptions: { sourceType: 'script', globals: { ...globals.browser, LANG: 'readonly', L: 'readonly', Lmap: 'readonly', EN: 'readonly' } },
  },
  {
    files: ['apps/desktop/renderer/i18n.js'],
    languageOptions: { sourceType: 'script', globals: { ...globals.browser } },
    rules: { 'no-unused-vars': 'off' }, // its functions are used by app.js
  },
  {
    files: ['services/relay/**/*.js'],
    languageOptions: { sourceType: 'module', globals: { ...globals.serviceworker, WebSocketPair: 'readonly', WebSocketRequestResponsePair: 'readonly' } },
  },
];
