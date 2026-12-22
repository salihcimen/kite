// Loads the bridge config (port, PIN, pairing keys, automation) and fills in defaults.
// Shared by the desktop app and the headless bridge.
'use strict';

const fs = require('fs');
const path = require('path');
const crypto = require('crypto');

const newPin = () => String(crypto.randomInt(100000, 1000000));

function loadConfig(configPath) {
  let saved = {};
  try { saved = JSON.parse(fs.readFileSync(configPath, 'utf8')); } catch (e) {
    // keep a copy of an unreadable file instead of silently losing the pairing
    if (e.code !== 'ENOENT') try { fs.copyFileSync(configPath, configPath + '.broken'); console.error('Could not read the config file, kept a copy: ' + configPath + '.broken'); } catch (_) { /* */ }
  }
  const config = { port: 28770, pin: newPin(), autoAccept: false, lockfiles: [], ...saved };
  delete config.autoAcceptDelayMs; // removed setting
  fs.mkdirSync(path.dirname(configPath), { recursive: true });
  fs.writeFileSync(configPath, JSON.stringify(config, null, 2));
  return config;
}

module.exports = { loadConfig, newPin };
