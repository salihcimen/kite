'use strict';

const path = require('path');
const { LcuConnector } = require('./lcu');
const { MockLcu } = require('./mock');
const { Bridge } = require('./server');
const { loadConfig } = require('./config');

const args = process.argv.slice(2);
const mock = args.includes('--mock');
const baseDir = process.pkg ? path.dirname(process.execPath) : path.join(__dirname, '..');
const configPath = path.join(baseDir, 'config.json');

const config = loadConfig(configPath);

const lcu = mock ? new MockLcu() : new LcuConnector({ lockfiles: config.lockfiles });
const bridge = new Bridge({ lcu, config, configPath, mock });
bridge.attachLcu();
bridge.start();
lcu.start();

process.on('uncaughtException', (e) => console.error('Hata:', e.message));
process.on('unhandledRejection', (e) => console.error('Hata:', e && e.message));
