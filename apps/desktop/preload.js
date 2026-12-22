'use strict';
const { contextBridge, ipcRenderer } = require('electron');

contextBridge.exposeInMainWorld('kite', {
  init: () => ipcRenderer.invoke('init'),
  lang: () => ipcRenderer.sendSync('lang'),
  onStatus: (fn) => ipcRenderer.on('status', (_e, s) => fn(s)),
  onNotice: (fn) => ipcRenderer.on('notice', (_e, t) => fn(t)),
  onMaximized: (fn) => ipcRenderer.on('maximized', (_e, v) => fn(v)),
  win: (cmd) => ipcRenderer.send('win', cmd),
  setting: (k, v) => ipcRenderer.send('setting', k, v),
  pref: (k, v) => ipcRenderer.send('pref', k, v),
  resetPairing: () => ipcRenderer.send('resetPairing'),
  newPin: () => ipcRenderer.send('newPin'),
  openData: () => ipcRenderer.send('openData'),
  openLogs: () => ipcRenderer.send('openLogs'),
  openUpdate: () => ipcRenderer.send('openUpdate'),
  champions: () => ipcRenderer.invoke('champions'),
  spells: () => ipcRenderer.invoke('spells'),
  runePages: () => ipcRenderer.invoke('runePages'),
  roles: () => ipcRenderer.invoke('roles'),
  perks: () => ipcRenderer.invoke('perks'),
  favorites: () => ipcRenderer.invoke('favorites'),
  launchClient: () => ipcRenderer.invoke('launchClient'),
});
