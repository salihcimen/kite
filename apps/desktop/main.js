// Kite desktop: runs the bridge in the background, shows the status/QR window and the tray icon.
'use strict';

const { app, BrowserWindow, Tray, Menu, ipcMain, nativeImage, shell } = require('electron');
const fs = require('fs');
const path = require('path');
const crypto = require('crypto');
const QRCode = require('qrcode');

// Development-only switches (ignored in the installed app): separate data folder/port, screenshot tool
const DEV = !app.isPackaged;
if (DEV && process.env.KITE_USERDATA) app.setPath('userData', process.env.KITE_USERDATA);
else migrateOldData();

// The app was called "Rift Remote" before; carry its settings and pairing over once.
function migrateOldData() {
  const dir = app.getPath('userData');
  const old = path.join(path.dirname(dir), 'Rift Remote');
  try {
    if (fs.existsSync(path.join(dir, 'config.json')) || !fs.existsSync(path.join(old, 'config.json'))) return;
    fs.mkdirSync(dir, { recursive: true });
    for (const f of ['config.json', 'desktop.json']) if (fs.existsSync(path.join(old, f))) fs.copyFileSync(path.join(old, f), path.join(dir, f));
  } catch (_) { /* start fresh */ }
}
if (!app.requestSingleInstanceLock()) { app.quit(); process.exit(0); }

const MOCK = process.argv.includes('--mock');
const dataDir = app.getPath('userData');
const configPath = path.join(dataDir, 'config.json');
const prefsPath = path.join(dataDir, 'desktop.json');

let win = null;
let tray = null;
let bridge = null;
let lcu = null;
let quitting = false;
const logs = [];
let logSeq = 0;

// ------------------------------------------------------------------ settings
function readJson(p, def) { try { return JSON.parse(fs.readFileSync(p, 'utf8')); } catch (_) { return def; } }
const prefs = { closeToTray: true, startMinimized: false, sound: true, volume: 0.6, windowSize: '1280x720', ...readJson(prefsPath, {}) };
// Two window sizes like the League client; the UI is designed at 1280x720 and zoomed when larger
const SIZES = { '1280x720': [1280, 720], '1600x900': [1600, 900] };
const winSize = () => SIZES[prefs.windowSize] || SIZES['1280x720'];
const savePrefs = () => fs.writeFileSync(prefsPath, JSON.stringify(prefs, null, 2));
// UI language: 'tr' or 'en'; "auto" follows Windows (Turkish systems get Turkish, everything else English)
let LANG = 'tr';
const resolveLang = () => (prefs.lang === 'tr' || prefs.lang === 'en' ? prefs.lang : app.getLocale().toLowerCase().startsWith('tr') ? 'tr' : 'en');
const T = (tr, en) => (LANG === 'en' ? en : tr);

// ------------------------------------------------------------------ log
function pushLog(level, args) {
  const text = args.map((a) => (typeof a === 'string' ? a : a instanceof Error ? a.message : JSON.stringify(a))).join(' ')
    // terminal color codes and box lines are noise in the log
    .replace(/\x1b\[[0-9;]*m/g, '').replace(/[╔╗╚╝═]/g, '').trim();
  if (!text.trim()) return;
  const line = { id: ++logSeq, t: Date.now(), level, text };
  logs.push(line);
  if (logs.length > 400) logs.shift();
  // written to disk for support (not shown in the UI)
  try {
    const f = path.join(dataDir, 'logs', 'kite.log');
    fs.mkdirSync(path.dirname(f), { recursive: true });
    if (fs.existsSync(f) && fs.statSync(f).size > 2e6) fs.renameSync(f, f + '.old');
    fs.appendFileSync(f, `${new Date(line.t).toISOString()} [${level}] ${text}\n`);
  } catch (_) { /* */ }
}
for (const level of ['log', 'warn', 'error']) {
  const orig = console[level].bind(console);
  console[level] = (...a) => { orig(...a); pushLog(level, a); };
}

// ------------------------------------------------------------------ bridge
function startBridge() {
  const { LcuConnector } = require('./bridge/lcu');
  const { MockLcu } = require('./bridge/mock');
  const { Bridge } = require('./bridge/server');
  const { loadConfig } = require('./bridge/config');
  const config = loadConfig(configPath);
  if (DEV && process.env.KITE_PORT) config.port = Number(process.env.KITE_PORT);
  lcu = MOCK ? new MockLcu() : new LcuConnector({ lockfiles: config.lockfiles });
  bridge = new Bridge({ lcu, config, configPath, mock: MOCK });
  bridge.quiet = true; // no terminal QR; it's shown in the window
  bridge.emitStatus = () => sendStatus();
  bridge.attachLcu();
  bridge.start();
  lcu.start();
  // pass status changes to the window
  const setKey = bridge.setKey.bind(bridge);
  bridge.setKey = (k, v) => { setKey(k, v); if (k === 'phase' || k === 'lcu' || k === 'summoner' || k === 'lobby' || k === 'session') sendStatus(); };
  // show automation notices in the window too
  const bcast = bridge.broadcast.bind(bridge);
  bridge.broadcast = (msg) => {
    bcast(msg);
    if (msg && msg.t === 'notice' && win && !win.isDestroyed()) win.webContents.send('notice', LANG === 'en' ? msg.en || msg.text : msg.text);
  };
  const onClient = bridge._onClient.bind(bridge);
  bridge._onClient = (ws, req) => { onClient(ws, req); sendStatus(); ws.on('close', () => setTimeout(sendStatus, 50)); };
}

let lastQr = { uri: '', data: '' };
async function qrFor(uri) {
  if (lastQr.uri === uri) return lastQr.data;
  const data = await QRCode.toDataURL(uri, { errorCorrectionLevel: 'M', margin: 1, width: 360, color: { dark: '#010A13', light: '#F0E6D2' } });
  lastQr = { uri, data };
  return data;
}

let bgSkin = null; // profile background (the profile skin in the client)
let bgFetching = false;
function fetchProfileBg() {
  if (bgFetching || bgSkin !== null || !bridge.state.lcu) return;
  bgFetching = true;
  lcu.request('GET', '/lol-summoner/v1/current-summoner/summoner-profile')
    .then((r) => { if (r.status === 200) bgSkin = JSON.parse(r.body.toString()).backgroundSkinId || 0; })
    .catch(() => {}).finally(() => { bgFetching = false; if (bgSkin !== null) sendStatus(); });
}

let champNames = null; // id -> name (in the client's language)
let namesFetching = false;
function fetchChampNames() {
  if (namesFetching || champNames || !bridge.state.lcu) return;
  namesFetching = true;
  // the bridge's image/data path: from the client, else CommunityDragon (works in simulation too)
  fetch(`http://127.0.0.1:${bridge.config.port}/asset/lol-game-data/assets/v1/champion-summary.json?t=${bridge.config.pin}`)
    .then((r) => (r.ok ? r.json() : null))
    .then((list) => {
      if (!Array.isArray(list)) return;
      champNames = {};
      for (const c of list) if (c.id > 0) champNames[c.id] = c.name;
    })
    .catch(() => {}).finally(() => { namesFetching = false; if (champNames) sendStatus(); });
}

function liveInfo() {
  const st = bridge.state;
  const sum = st.summoner;
  const s = st.session;
  let champ = null;
  let team = null;
  if (s && Array.isArray(s.myTeam)) {
    const me = s.myTeam.find((m) => m.cellId === s.localPlayerCellId);
    if (me) champ = { id: me.championId || me.championPickIntent || 0, position: me.assignedPosition || '', spell1: me.spell1Id, spell2: me.spell2Id };
    team = s.myTeam.map((m) => ({
      me: m.cellId === s.localPlayerCellId,
      champ: m.championId || m.championPickIntent || 0,
      intent: !m.championId && !!m.championPickIntent,
      pos: m.assignedPosition || '',
      name: m.gameName || '',
    }));
  }
  let lobby = null;
  if (st.lobby && st.lobby.gameConfig) {
    const gc = st.lobby.gameConfig;
    lobby = {
      queueId: gc.queueId, custom: !!gc.isCustom, max: gc.maxLobbySize || 5,
      members: (st.lobby.members || []).map((m) => ({
        name: m.gameName || m.summonerName || '', icon: m.summonerIconId || 0, leader: !!m.isLeader, bot: !!m.isBot,
        p1: m.firstPositionPreference || '', p2: m.secondPositionPreference || '',
        me: sum ? m.puuid === sum.puuid : false,
      })),
    };
  }
  if (!st.lcu) bgSkin = null; else { fetchProfileBg(); fetchChampNames(); }
  if (champ && champ.id > 0 && champNames) champ.name = champNames[champ.id] || '';
  if (team && champNames) for (const t of team) t.champName = champNames[t.champ] || '';
  return {
    bgSkin,
    summoner: sum ? { name: sum.gameName || sum.displayName || '', tag: sum.tagLine || '', level: sum.summonerLevel || 0, icon: sum.profileIconId || 0, pct: sum.percentCompleteForNextLevel || 0, puuid: sum.puuid || '' } : null,
    champ, lobby, team,
    queue: st.gameflow && st.gameflow.gameData && st.gameflow.gameData.queue ? st.gameflow.gameData.queue.description : '',
    queueId: st.gameflow && st.gameflow.gameData && st.gameflow.gameData.queue ? st.gameflow.gameData.queue.id : 0,
  };
}

// Lower the priority of every Kite process during a game so the game gets the CPU and doesn't stutter
let gameLow = null;
function setGamePriority(low) {
  if (gameLow === low) return;
  gameLow = low;
  const os = require('os');
  const pr = low ? os.constants.priority.PRIORITY_BELOW_NORMAL : os.constants.priority.PRIORITY_NORMAL;
  for (const m of app.getAppMetrics()) { try { os.setPriority(m.pid, pr); } catch (_) { /* skip if not allowed */ } }
  console.log(low ? 'Game started: Kite runs at low priority' : 'Game over: priority back to normal');
}

let statusTimer = null;
let wasInGame = false;
function sendStatus() {
  if (!bridge || !win || win.isDestroyed()) return;
  clearTimeout(statusTimer);
  statusTimer = setTimeout(async () => {
    const s = bridge.status();
    const inGame = !!s.lcu && ['GameStart', 'InProgress', 'Reconnect'].includes(s.phase);
    setGamePriority(inGame);
    // minimize once when a game starts (if the user brings it back, don't minimize again in the same game)
    if (inGame && !wasInGame && prefs.minimizeInGame !== false && win.isVisible() && !win.isMinimized()) win.minimize();
    wasInGame = inGame;
    s.qr = await qrFor(s.pairing);
    s.live = liveInfo();
    s.prefs = { ...prefs, openAtLogin: app.getLoginItemSettings().openAtLogin };
    s.auto = bridge.config.auto;
    s.today = bridge.auto.today();
    s.version = app.getVersion();
    s.update = update;
    s.base = `http://127.0.0.1:${bridge.config.port}`; // image/sound path (this computer only)
    s.pin = String(bridge.config.pin);
    if (win && !win.isDestroyed()) win.webContents.send('status', s);
    updateTray(s);
  }, 60);
}

// ------------------------------------------------------------------ window
function createWindow() {
  win = new BrowserWindow({
    width: winSize()[0], height: winSize()[1], minWidth: Math.round(winSize()[0] * 0.86), minHeight: Math.round(winSize()[1] * 0.89),
    frame: false, backgroundColor: '#010A13', show: false,
    title: 'Kite',
    icon: path.join(__dirname, 'build', 'icon.png'),
    webPreferences: { preload: path.join(__dirname, 'preload.js'), contextIsolation: true, nodeIntegration: false, sandbox: true },
  });
  win.loadFile(path.join(__dirname, 'renderer', 'index.html'));
  win.webContents.on('did-finish-load', () => win.webContents.setZoomFactor(winSize()[0] / 1280));
  win.once('ready-to-show', () => { if (!(prefs.startMinimized && process.argv.includes('--hidden'))) win.show(); sendStatus(); });
  // development: KITE_SHOTS=folder → saves a screenshot of each tab (for design comparison)
  //   dropping a "shoot" file into the KITE_SHOTS folder takes them again
  if (DEV && process.env.KITE_SHOTS) {
    const dir = process.env.KITE_SHOTS;
    win.webContents.on('console-message', (e) => { const m = e.message || ''; if (/error|Error|Uncaught/.test(m) || (e.level === 'error' || e.level === 3)) process.stdout.write('[renderer] ' + m + ' @' + (e.lineNumber || '') + '\n'); });
    const shoot = async () => {
      const list = (process.env.KITE_SHOTS_PAGES || 'home,phone,modal:settings').split(process.env.KITE_SHOTS_PAGES && process.env.KITE_SHOTS_PAGES.includes('|') ? '|' : ',');
      for (const page of list) {
        if (page.startsWith('js:')) { const r = await win.webContents.executeJavaScript(page.slice(3)).catch((e) => 'ERR ' + e.message); if (typeof r === 'string') console.log('[js] ' + r); continue; }
        if (page.startsWith('modal:')) await win.webContents.executeJavaScript(`window.__modal(${JSON.stringify(page.slice(6))})`);
        else await win.webContents.executeJavaScript(`window.__go && window.__go(${JSON.stringify(page.split('#')[0])})`);
        await new Promise((r) => setTimeout(r, Number(process.env.KITE_SHOTS_WAIT || 1600)));
        const img = await win.webContents.capturePage();
        fs.writeFileSync(path.join(dir, `desk-${page.replace(/[/:#]/g, '-')}.png`), img.toPNG());
        if (page.startsWith('modal:')) await win.webContents.executeJavaScript(`document.querySelector('.modal.show [data-close]').click()`);
      }
      await win.webContents.executeJavaScript(`window.__go && window.__go('home')`);
      fs.writeFileSync(path.join(dir, 'desk-done'), '1');
    };
    win.webContents.once('did-finish-load', () => setTimeout(shoot, Number(process.env.KITE_SHOTS_DELAY || 6000)));
    setInterval(() => { const f = path.join(dir, 'shoot'); if (fs.existsSync(f)) { fs.unlinkSync(f); shoot(); } }, 500);
  }
  win.on('close', (e) => {
    if (!quitting && prefs.closeToTray) { e.preventDefault(); win.hide(); }
  });
  win.on('maximize', () => win.webContents.send('maximized', true));
  win.on('unmaximize', () => win.webContents.send('maximized', false));
  // external links open in the browser
  win.webContents.setWindowOpenHandler(({ url }) => { if (/^https:\/\//.test(url)) shell.openExternal(url); return { action: 'deny' }; });
}

function showWindow() {
  if (!win) return;
  if (win.isMinimized()) win.restore();
  win.show();
  win.focus();
}

let trayAuto = null;
function updateTray(s) {
  if (!tray) return;
  if (trayAuto !== !!s.autoAccept) { trayAuto = !!s.autoAccept; tray.setContextMenu(trayMenu()); } // keep the checkbox in sync
  const phones = (s.localPhones || 0) + ((s.relay && s.relay.phones) || 0);
  tray.setToolTip(`Kite — ${s.lcu ? T('İstemci bağlı', 'Client connected') : T('İstemci bekleniyor', 'Waiting for the client')} · ${phones} ${T('telefon', phones === 1 ? 'phone' : 'phones')}`);
}

function trayMenu() {
  return Menu.buildFromTemplate([
    { label: T('Kite’ı aç', 'Open Kite'), click: showWindow },
    { type: 'separator' },
    { label: T('Otomatik kabul', 'Auto accept'), type: 'checkbox', checked: !!(bridge && bridge.config.autoAccept), click: (m) => setSetting('autoAccept', m.checked) },
    { type: 'separator' },
    { label: T('Çıkış', 'Quit'), click: () => { quitting = true; app.quit(); } },
  ]);
}

function createTray() {
  // tray.png + tray@2x.png: small-size version of the mark (Electron picks @2x on high-DPI screens)
  const iconPath = path.join(__dirname, 'build', 'tray.png');
  const img = fs.existsSync(iconPath) ? nativeImage.createFromPath(iconPath) : nativeImage.createEmpty();
  tray = new Tray(img);
  tray.setToolTip('Kite');
  tray.setContextMenu(trayMenu());
  tray.on('click', showWindow);
}

function setSetting(key, value) {
  if (!bridge) return;
  if (key === 'autoAccept') bridge.config.autoAccept = !!value;
  if (key === 'relay') bridge.config.relay.enabled = !!value;
  if (key === 'allowPin') bridge.config.allowPin = !!value;
  if (key === 'discovery') bridge.config.discovery = !!value;
  if (key === 'relayHost') {
    const { DEFAULT_RELAY } = require('./bridge/relay');
    const host = String(value || '').trim().toLowerCase().replace(/^wss?:\/\/|^https?:\/\//, '').replace(/\/.*$/, '');
    if (host && !/^[a-z0-9-]+(\.[a-z0-9-]+)+(:\d{1,5})?$/.test(host)) return sendStatus(); // ignore invalid input
    bridge.config.relay.host = host || DEFAULT_RELAY;
  }
  if (key === 'auto') bridge.auto.set(value);
  bridge.saveConfig();
  bridge.broadcast({ t: 'settings', value: bridge.publicSettings() });
  if (key === 'autoAccept') bridge._maybeAutoAccept();
  if (key === 'relay' || key === 'relayHost') bridge.relay.restart();
  sendStatus();
}

// ------------------------------------------------------------------ update check
// Asks GitHub once per start whether a newer release exists. Nothing is downloaded or installed;
// the window only shows a link to the release page.
const RELEASES = 'https://github.com/salihcimen/kite/releases/latest';
let update = null; // { version, url } when a newer release exists
const newer = (a, b) => {
  const x = String(a).replace(/^v/, '').split('.').map(Number), y = String(b).split('.').map(Number);
  for (let i = 0; i < 3; i++) if ((x[i] || 0) !== (y[i] || 0)) return (x[i] || 0) > (y[i] || 0);
  return false;
};
function checkForUpdate() {
  if (DEV || prefs.updateCheck === false) return;
  const req = require('https').get('https://api.github.com/repos/salihcimen/kite/releases/latest',
    { headers: { 'User-Agent': 'kite-desktop', Accept: 'application/vnd.github+json' }, timeout: 10000 }, (res) => {
      let body = '';
      res.on('data', (c) => { body += c; if (body.length > 1e6) req.destroy(); });
      res.on('end', () => {
        try {
          const r = JSON.parse(body);
          if (res.statusCode === 200 && r.tag_name && newer(r.tag_name, app.getVersion())) {
            update = { version: String(r.tag_name).replace(/^v/, ''), url: RELEASES };
            console.log(`Update available: ${update.version}`);
            sendStatus();
          }
        } catch (_) { /* offline or rate limited: try again next start */ }
      });
    });
  req.on('error', () => {});
  req.on('timeout', () => req.destroy());
}

// ------------------------------------------------------------------ IPC
ipcMain.handle('init', () => ({ logs, mock: MOCK }));
ipcMain.on('lang', (e) => { e.returnValue = LANG; });
ipcMain.on('win', (_e, cmd) => {
  if (!win) return;
  if (cmd === 'min') win.minimize();
  else if (cmd === 'max') (win.isMaximized() ? win.unmaximize() : win.maximize());
  else if (cmd === 'close') win.close();
});
ipcMain.on('setting', (_e, key, value) => setSetting(key, value));
ipcMain.handle('launchClient', () => (bridge ? bridge.launchClient() : { ok: false, error: T('Köprü hazır değil', 'Bridge is not ready') }));
function applyWindowSize() {
  if (!win) return;
  const [w, h] = winSize();
  if (win.isMaximized()) win.unmaximize();
  win.setMinimumSize(Math.round(w * 0.86), Math.round(h * 0.89));
  win.setSize(w, h, false);
  win.center();
  win.webContents.setZoomFactor(w / 1280);
}
ipcMain.on('pref', (_e, key, value) => {
  if (key === 'openAtLogin') app.setLoginItemSettings({ openAtLogin: !!value, args: ['--hidden'] });
  else { prefs[key] = value; savePrefs(); }
  if (key === 'windowSize') applyWindowSize();
  if (key === 'lang' && resolveLang() !== LANG) {
    LANG = resolveLang();
    if (tray) tray.setContextMenu(trayMenu());
    if (win && !win.isDestroyed()) win.webContents.reload();
  }
  sendStatus();
});
ipcMain.on('resetPairing', () => {
  if (!bridge) return;
  const { ensurePairing } = require('./bridge/relay');
  delete bridge.config.relay.room;
  delete bridge.config.relay.key;
  ensurePairing(bridge.config);
  bridge.saveConfig();
  bridge.relay.restart();
  console.log('🔑 Pairing reset: old phones must scan the QR code again.');
  sendStatus();
});
ipcMain.on('newPin', () => {
  if (!bridge) return;
  bridge.config.pin = String(crypto.randomInt(100000, 1000000));
  bridge.saveConfig();
  console.log('🔑 New PIN created.');
  sendStatus();
});
ipcMain.on('openData', () => shell.openPath(dataDir));
ipcMain.on('openUpdate', () => { if (update) shell.openExternal(update.url); });
ipcMain.on('openLogs', () => shell.openPath(path.join(dataDir, 'logs')));
// Champion list for the automation lists (in the client's language)
let champList = null;
ipcMain.handle('champions', async () => {
  if (champList) return champList;
  if (!bridge) return [];
  try {
    const r = await fetch(`http://127.0.0.1:${bridge.config.port}/asset/lol-game-data/assets/v1/champion-summary.json?t=${bridge.config.pin}`);
    const list = r.ok ? await r.json() : null;
    if (Array.isArray(list) && list.length > 20) champList = list.filter((c) => c.id > 0 && c.id < 3000).map((c) => ({ id: c.id, name: c.name, alias: c.alias }));
  } catch (_) { /* */ }
  return champList || [];
});

ipcMain.handle('runePages', async () => {
  if (!bridge || !bridge.state.lcu) return [];
  try {
    const r = await lcu.request('GET', '/lol-perks/v1/pages');
    const list = JSON.parse(r.body.toString());
    return Array.isArray(list) ? list.filter((p) => p.isEditable && !/^(Kite|RR): /.test(String(p.name || ''))).map((p) => ({ id: p.id, name: p.name, style: p.primaryStyleId })) : [];
  } catch (_) { return []; }
});

const bridgeGet = async (p) => { const r = await fetch(`http://127.0.0.1:${bridge.config.port}${p}${p.includes('?') ? '&' : '?'}t=${bridge.config.pin}`); return r.ok ? r.json() : null; };
ipcMain.handle('roles', async () => { try { return (bridge && await bridgeGet('/api/roles')) || {}; } catch (_) { return {}; } });
ipcMain.handle('favorites', async () => { try { return (bridge && await bridgeGet('/api/favorites')) || {}; } catch (_) { return {}; } });

ipcMain.handle('perks', async () => {
  if (!bridge || !bridge.state.lcu) return null;
  try {
    const [a, b] = await Promise.all([lcu.request('GET', '/lol-perks/v1/styles'), lcu.request('GET', '/lol-perks/v1/perks')]);
    return { styles: JSON.parse(a.body.toString()), perks: JSON.parse(b.body.toString()).map((p) => ({ id: p.id, name: p.name, iconPath: p.iconPath })) };
  } catch (_) { return null; }
});

let spellList = null;
ipcMain.handle('spells', async () => {
  if (spellList) return spellList;
  if (!bridge) return [];
  try {
    const r = await fetch(`http://127.0.0.1:${bridge.config.port}/asset/lol-game-data/assets/v1/summoner-spells.json?t=${bridge.config.pin}`);
    const list = r.ok ? await r.json() : null;
    if (Array.isArray(list) && list.length) spellList = list.map((x) => ({ id: x.id, name: x.name, icon: x.iconPath, modes: x.gameModes || [] }));
  } catch (_) { /* */ }
  return spellList || [];
});

// ------------------------------------------------------------------ lifecycle
app.on('second-instance', showWindow);
app.whenReady().then(() => {
  app.setAppUserModelId('io.github.salihcimen.kite');
  LANG = resolveLang();
  startBridge();
  createWindow();
  createTray();
  setTimeout(checkForUpdate, 5000);
  setInterval(sendStatus, 3000); // for changes without an event, like the relay or the clock
});
app.on('before-quit', () => { quitting = true; try { bridge && bridge.relay.stop(); } catch (_) { /* */ } });
app.on('window-all-closed', (e) => { if (!quitting) e.preventDefault(); });
process.on('uncaughtException', (e) => console.error('Error:', e.message));
process.on('unhandledRejection', (e) => console.error('Error:', e && e.message));
