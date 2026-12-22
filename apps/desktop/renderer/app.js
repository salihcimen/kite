'use strict';
/* Kite desktop UI: routing, sounds, live status, profile */
const $ = (s, r = document) => r.querySelector(s);
const $$ = (s, r = document) => [...r.querySelectorAll(s)];
const esc = (v) => String(v ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
const LOC = LANG === 'en' ? 'en-US' : 'tr-TR';
const upTR = (v) => String(v || '').toLocaleUpperCase(LOC);

let S = null; // latest status
let updateShown = false;
const PREFS = { sound: true, volume: 0.6 };

// ================================================================== texts
const PHASES = Lmap({
  None: ['ANA EKRAN', 'İstemci hazır', 'Telefonundan kuyruk seçip lobi kurabilirsin.'],
  Lobby: ['LOBİ', 'Lobidesin', 'Rolleri, sohbeti ve kuyruğu telefonundan da yönetebilirsin.'],
  Matchmaking: ['KUYRUKTA', 'Maç aranıyor', 'Maç bulunduğunda telefonuna bildirim gelir.'],
  ReadyCheck: ['MAÇ BULUNDU', 'Maç bulundu!', 'Telefonundan ya da istemciden kabul et.'],
  ChampSelect: ['ŞAMPİYON SEÇİMİ', 'Şampiyon seçimi', 'Yasakla, seç; rünlerini ve büyülerini telefonundan ayarla.'],
  GameStart: ['YÜKLENİYOR', 'Oyun başlıyor', 'İyi şanslar, Sihirdar.'],
  InProgress: ['OYUNDA', 'Oyundasın', 'Maç bitince sonuç ekranı telefonuna da gelir.'],
  Reconnect: ['YENİDEN BAĞLAN', 'Oyun devam ediyor', 'Oyuna geri dönmen gerekiyor.'],
  WaitingForStats: ['MAÇ SONU', 'İstatistikler bekleniyor', ''],
  PreEndOfGame: ['MAÇ SONU', 'Maç bitti', ''],
  EndOfGame: ['MAÇ SONU', 'Maç bitti', 'Maç sonu sohbeti telefonunda da görünür.'],
});
const STATUS_TEXT = Lmap({ Lobby: 'Lobide', Matchmaking: 'Kuyrukta', ReadyCheck: 'Maç bulundu', ChampSelect: 'Şampiyon seçiminde', GameStart: 'Oyun yükleniyor', InProgress: 'Oyunda', Reconnect: 'Oyunda', EndOfGame: 'Maç sonu', PreEndOfGame: 'Maç sonu', WaitingForStats: 'Maç sonu' });
const POS = Lmap({ TOP: 'Üst', JUNGLE: 'Orman', MIDDLE: 'Orta', BOTTOM: 'Alt', UTILITY: 'Destek', FILL: 'Fark etmez', UNSELECTED: '', top: 'Üst', jungle: 'Orman', middle: 'Orta', bottom: 'Alt', utility: 'Destek' });
const TIERS = Lmap({ IRON: 'Demir', BRONZE: 'Bronz', SILVER: 'Gümüş', GOLD: 'Altın', PLATINUM: 'Platin', EMERALD: 'Zümrüt', DIAMOND: 'Elmas', MASTER: 'Usta', GRANDMASTER: 'Büyükusta', CHALLENGER: 'Şampiyon' });
const APEX = ['MASTER', 'GRANDMASTER', 'CHALLENGER'];
const QUEUES = Lmap({ 0: 'Özel Oyun', 400: 'Seçmeli Normal', 420: 'Dereceli Tek/Çift', 430: 'Kapalı Seçim', 440: 'Dereceli Esnek', 450: 'ARAM', 480: 'Tam Gaz', 490: 'Hızlı Oyun', 700: 'Clash', 720: 'ARAM Clash', 830: 'Yapay Zekâ', 840: 'Yapay Zekâ', 850: 'Yapay Zekâ', 870: 'Yapay Zekâ', 880: 'Yapay Zekâ', 890: 'Yapay Zekâ', 900: 'ARURF', 1020: 'Hepsi Bir', 1300: 'Nexus Kuşatması', 1400: 'Nihai Büyü Kitabı', 1700: 'Arena', 1710: 'Arena', 1810: 'Swarm', 1900: 'URF', 2300: 'Brawl', 2400: 'ARAM: Şamata', 3140: 'Antrenman', 3100: 'Özel Oyun' });
const tierText = (tier, div) => (tier && tier !== 'NONE' ? upTR((TIERS[tier] || tier) + (APEX.includes(tier) ? '' : ' ' + (div || ''))) : L('DERECESİZ'));

// ================================================================== addresses
const fe = (p) => (S ? `${S.base}/fe/${p}?t=${S.pin}` : '');
const ga = (p) => (S ? `${S.base}/asset${p.startsWith('/lol-game-data') ? p : '/lol-game-data/assets/v1/' + p}?t=${S.pin}` : '');
const profileIcon = (id) => ga(`profile-icons/${id || 29}.jpg`);
const champIcon = (id) => ga(`champion-icons/${id}.png`);
const splash = (skin) => ga(`champion-splashes/${Math.floor(skin / 1000)}/${skin}.jpg`);

// ================================================================== fonts (the client's own)
let fontsLoaded = false;
function loadFonts() {
  if (fontsLoaded || !S) return;
  fontsLoaded = true;
  const faces = [
    ['LoL Display', 'beaufort/BeaufortForLoL-Regular.otf', 400], ['LoL Display', 'beaufort/BeaufortForLoL-Medium.otf', 500],
    ['LoL Display', 'beaufort/BeaufortForLoL-Bold.otf', 700], ['LoL Display', 'beaufort/BeaufortForLoL-Heavy.otf', 900],
    ['LoL Display', 'beaufort/BeaufortForLoL-BoldItalic.otf', 700, 'italic'],
    ['LoL Body', 'spiegel/Spiegel-Regular.otf', 400], ['LoL Body', 'spiegel/Spiegel-SemiBold.otf', 600], ['LoL Body', 'spiegel/Spiegel-Bold.otf', 700],
  ];
  for (const [fam, file, weight, style] of faces) {
    const f = new FontFace(fam, `url(${fe('lol-typekit/fonts/' + file)})`, { weight: String(weight), style: style || 'normal' });
    f.load().then((x) => document.fonts.add(x)).catch(() => {});
  }
}

// ================================================================== sounds (the client's own UI sounds)
const SFX = {
  playHover: 'lol-postgame/sfx-nav-button-play-hover.ogg', playClick: 'lol-postgame/sfx-nav-button-play-click.ogg',
  goldHover: 'lol-uikit/sfx-uikit-button-gold-hover.ogg', goldClick: 'lol-uikit/sfx-uikit-button-gold-click.ogg',
  navClick: 'lol-uikit/sfx-nav-button-text-click.ogg', small: 'lol-static-assets/sounds/sfx-uikit-text-click-small.ogg',
  gridHover: 'lol-static-assets/sounds/sfx-uikit-grid-hover.ogg', gridClick: 'lol-static-assets/sounds/sfx-uikit-grid-click.ogg',
  check: 'lol-uikit/sfx-uikit-checkbox-click.ogg', slide: 'lol-uikit/sfx-uikit-click-and-slide.ogg',
  open: 'lol-navigation/sfx-soc-ui-chatwindow-open.ogg', close: 'lol-uikit/sfx-uikit-button-flyout-close-click.ogg',
  generic: 'lol-navigation/sfx-soc-ui-click-generic.ogg', toast: 'lol-uikit/sfx-uikit-generic-click-small.ogg',
};
const audioPool = {};
const lastPlay = {};
function pool(name) {
  if (!audioPool[name]) audioPool[name] = { i: 0, list: [0, 1, 2].map(() => { const a = new Audio(fe(SFX[name])); a.preload = 'auto'; return a; }) };
  return audioPool[name];
}
function sfx(name) {
  if (!PREFS.sound || !S || !SFX[name]) return;
  const now = performance.now();
  if (lastPlay[name] && now - lastPlay[name] < 70) return;
  lastPlay[name] = now;
  const p = pool(name);
  const a = p.list[p.i++ % p.list.length];
  try { a.volume = Math.max(0, Math.min(1, PREFS.volume)); a.currentTime = 0; a.play().catch(() => {}); } catch (_) { /* */ }
}
const HOVER = { play: 'playHover', gold: 'goldHover', grid: 'gridHover' };
const CLICK = { play: 'playClick', gold: 'goldClick', grid: 'gridClick', small: 'small', generic: 'generic' };
document.addEventListener('mouseover', (e) => {
  const el = e.target.closest('[data-sfx]');
  if (!el || (e.relatedTarget && el.contains(e.relatedTarget)) || el.disabled) return;
  const h = HOVER[el.dataset.sfx];
  if (h) sfx(h);
});
document.addEventListener('click', (e) => {
  const el = e.target.closest('[data-sfx]');
  if (el && !el.disabled) { const c = CLICK[el.dataset.sfx]; if (c) sfx(c); }
}, true);

// ================================================================== routing
let route = { page: '' };
function go(path) {
  let [page] = String(path || 'home').split('/');
  if (page === 'auto') page = 'home'; // automation lives on the home page now
  const prev = route.page;
  route.page = page;
  if (page !== prev) {
    const out = prev && $(`.page[data-page="${prev}"]`);
    if (out) { out.classList.remove('show'); out.classList.add('leave'); setTimeout(() => out.classList.remove('leave'), 170); }
    const inn = $(`.page[data-page="${page}"]`);
    if (inn) { inn.classList.remove('show'); void inn.offsetWidth; inn.classList.add('show'); }
  }
  $$('#nav button').forEach((b) => b.classList.toggle('active', b.dataset.go === page));
  $('#homeBtn').classList.toggle('active', page === 'home');
  movePointer();
  if (S) renderHome(S, (S.localPhones || 0) + (S.relay.phones || 0));
  updateBackdrop();
}
window.__go = go;
function movePointer() {
  const p = $('#navPointer');
  const b = $('#nav button.active');
  if (!b) { p.classList.remove('on'); return; }
  p.style.transform = `translateX(${b.offsetLeft + b.offsetWidth / 2 - 11}px)`;
  p.classList.add('on');
}
document.addEventListener('click', (e) => {
  const el = e.target.closest('[data-go]');
  if (!el) return;
  if (el.closest('#nav') && el.dataset.go !== route.page) sfx('navClick');
  go(el.dataset.go);
});

// ================================================================== window buttons
$$('#winctl [data-w]').forEach((b) => b.addEventListener('click', () => window.kite.win(b.dataset.w)));
window.kite.onMaximized((v) => document.body.classList.toggle('max', v));
document.addEventListener('dblclick', (e) => { if (e.target.classList.contains('drag')) window.kite.win('max'); });

// ================================================================== modals (settings, help, confirm)
const layer = $('#modalLayer');
function openModal(name) {
  $$('.modal').forEach((m) => m.classList.toggle('show', m.dataset.modal === name));
  layer.classList.remove('hide'); layer.classList.add('show');
  sfx('open');
}
function closeModal() {
  if (!layer.classList.contains('show')) return;
  sfx('close');
  layer.classList.add('hide');
  setTimeout(() => { layer.classList.remove('show', 'hide'); $$('.modal').forEach((m) => m.classList.remove('show')); }, 170);
}
window.__modal = (n) => (n === "picker" ? openPicker("ban") : openModal(n));
document.addEventListener('click', (e) => {
  const o = e.target.closest('[data-modal]:not(.modal)');
  if (o) { openModal(o.dataset.modal); return; }
  if (e.target.closest('[data-close]') || e.target === layer) closeModal();
});
document.addEventListener('keydown', (e) => { if (e.key === 'Escape') closeModal(); });
$$('.m-menu button').forEach((b) => b.addEventListener('click', () => {
  sfx('small');
  $$('.m-menu button').forEach((x) => x.classList.toggle('active', x === b));
  $$('.cat').forEach((c) => c.classList.toggle('show', c.dataset.cat === b.dataset.cat));
  $('#mCrumb').textContent = b.textContent;
}));
$('.cat[data-cat="general"]').classList.add('show');
let confirmFn = null;
function confirmBox(title, text, yes, fn) {
  $('#cfTitle').textContent = L(title); $('#cfText').textContent = L(text); $('#cfYes').textContent = L(yes); confirmFn = fn;
  openModal('confirm');
}
$('#cfYes').addEventListener('click', () => { const f = confirmFn; confirmFn = null; closeModal(); if (f) f(); });

// ================================================================== toast
function toast(msg) {
  const t = document.createElement('div');
  t.className = 'toast'; t.innerHTML = `<span>${esc(L(msg))}</span>`;
  $('#toasts').appendChild(t);
  setTimeout(() => { t.classList.add('out'); setTimeout(() => t.remove(), 260); }, 2600);
}

// ================================================================== controls
function bindCheck(sel, fn) { $(sel).addEventListener('change', (e) => { sfx('check'); fn(e.target.checked); }); }
bindCheck('#autoAccept', (v) => { window.kite.setting('autoAccept', v); });
bindCheck('#openAtLogin', (v) => window.kite.pref('openAtLogin', v));
bindCheck('#closeToTray', (v) => window.kite.pref('closeToTray', v));
bindCheck('#minInGame', (v) => window.kite.pref('minimizeInGame', v));
$('#wlSkip').addEventListener('click', () => window.kite.pref('phoneSkip', true));
document.querySelectorAll('input[name=lang]').forEach((r) => r.addEventListener('change', (e) => { if (e.target.checked) { sfx('check'); window.kite.pref('lang', e.target.value); } }));
document.querySelectorAll('input[name=winSize]').forEach((r) => r.addEventListener('change', (e) => { if (e.target.checked) { sfx('check'); window.kite.pref('windowSize', e.target.value); } }));
bindCheck('#relayOn', (v) => { window.kite.setting('relay', v); });
bindCheck('#pinOn', (v) => { window.kite.setting('allowPin', v); });
bindCheck('#discoveryOn', (v) => { window.kite.setting('discovery', v); });
$('#relayHost').addEventListener('change', (e) => { window.kite.setting('relayHost', e.target.value); });
$('#relayHost').addEventListener('keydown', (e) => { if (e.key === 'Enter') e.target.blur(); });
bindCheck('#soundOn', (v) => { PREFS.sound = v; window.kite.pref('sound', v); $('#volBox').classList.toggle('off', !v); });

function rangeFill(el) { el.style.setProperty('--p', ((el.value - el.min) / (el.max - el.min) * 100) + '%'); }
const fmtDelay = (ms) => (ms / 1000).toLocaleString(LOC, { maximumFractionDigits: 2 }) + (LANG === 'en' ? ' s' : ' sn');
const vol = $('#volume');
vol.addEventListener('input', () => { $('#volVal').textContent = vol.value; rangeFill(vol); PREFS.volume = vol.value / 100; });
vol.addEventListener('change', () => { window.kite.pref('volume', PREFS.volume); sfx('slide'); });

$('#updLink').addEventListener('click', (e) => { e.preventDefault(); window.kite.openUpdate(); });
$('#btnNewPin').addEventListener('click', () => confirmBox('YENİ KOD', 'Yeni bir eşleşme kodu oluşturulsun mu? Yeni telefonlar yeni kodu okutur.', 'OLUŞTUR', () => { window.kite.newPin(); toast('Yeni kod oluşturuldu'); }));
$('#btnReset').addEventListener('click', () => confirmBox('EŞLEŞMEYİ SIFIRLA', 'Daha önce bağlanan tüm telefonların bağlantısı kesilir ve yeni kodu okutmaları gerekir.', 'SIFIRLA', () => { window.kite.resetPairing(); toast('Eşleşme sıfırlandı'); }));
$('#btnAdv').addEventListener('click', () => $('#adv').classList.toggle('open'));
$('#btnLogs').addEventListener('click', () => window.kite.openLogs());
$('#btnData').addEventListener('click', () => window.kite.openData());
let launchingAt = 0;
async function launchClient() {
  launchingAt = Date.now();
  if (S) render(S);
  const r = await window.kite.launchClient().catch((e) => ({ ok: false, error: e.message }));
  if (!r || !r.ok) { launchingAt = 0; toast((r && r.error) || 'İstemci başlatılamadı'); if (S) render(S); return; }
  setTimeout(() => { launchingAt = 0; if (S) render(S); }, 90000);
}
$('#heroCta').addEventListener('click', () => { if (!launchingAt) launchClient(); });

// ================================================================== helpers
function setText(el, v) { el = typeof el === 'string' ? $(el) : el; v = L(v); if (el && el.textContent !== String(v)) el.textContent = v; }
function setImg(el, src) { el = typeof el === 'string' ? $(el) : el; if (el && src && el.getAttribute('src') !== src) el.src = src; }

// two-layer crossfade
function crossfade(a, b, src) {
  const want = src || '';
  if (a.dataset.want === want) return;
  a.dataset.want = want;
  const cur = a.classList.contains('on') ? a : b.classList.contains('on') ? b : null;
  if (!want) { a.classList.remove('on'); b.classList.remove('on'); return; }
  if (cur && cur.dataset.src === want) return;
  const next = cur === a ? b : a;
  const img = new Image();
  img.onload = () => {
    if (a.dataset.want !== want) return;
    next.dataset.src = want; next.style.backgroundImage = `url("${want}")`;
    next.classList.remove('on'); void next.offsetWidth; next.classList.add('on');
    if (cur) cur.classList.remove('on');
  };
  img.src = want;
}

const ICONS = {
  lcu: '<svg viewBox="0 0 32 32"><path d="M16 3l11 6.5v13L16 29 5 22.5v-13z" fill="#010A13" stroke="COL" stroke-width="1.8"/><path d="M16 9.5l5.5 6.5-5.5 6.5-5.5-6.5z" fill="COL"/></svg>',
  phone: '<svg viewBox="0 0 32 32" fill="none" stroke="COL" stroke-width="1.8" stroke-linecap="round"><rect x="10" y="4" width="12" height="24" rx="2.5"/><path d="M14 24h4"/></svg>',
  net: '<svg viewBox="0 0 32 32" fill="none" stroke="COL" stroke-width="1.8"><circle cx="16" cy="16" r="11"/><path d="M5 16h22M16 5c3.4 3.1 5 6.8 5 11s-1.6 7.9-5 11c-3.4-3.1-5-6.8-5-11s1.6-7.9 5-11z"/></svg>',
  auto: '<svg viewBox="0 0 32 32" fill="none" stroke="COL" stroke-width="1.8" stroke-linejoin="round"><path d="M17.5 3.5L7 18h8l-1.5 10.5L24 14h-8z"/></svg>',
};
const icon = (k, on) => ICONS[k].replace(/COL/g, on ? '#0AC8B9' : '#785A28');
const PHONE_SVG = '<svg viewBox="0 0 24 24"><rect x="7" y="2.5" width="10" height="19" rx="2"/><path d="M10.5 18.5h3"/></svg>';

// ================================================================== live status
function render(s) {
  if (window.__fake) s = { ...s, ...window.__fake, prefs: { ...s.prefs, ...(window.__fake.prefs || {}) } }; // development: fake status
  const first = !S;
  S = s;
  if (first) {
    loadFonts();
    PREFS.sound = s.prefs.sound !== false; PREFS.volume = typeof s.prefs.volume === 'number' ? s.prefs.volume : 0.6;
    $('#soundOn').checked = PREFS.sound; vol.value = Math.round(PREFS.volume * 100); $('#volVal').textContent = vol.value; rangeFill(vol);
    $('#volBox').classList.toggle('off', !PREFS.sound);
    for (const k of ['playHover', 'goldHover', 'gridHover', 'navClick', 'goldClick', 'small', 'check', 'open', 'close']) pool(k);
    setTimeout(() => document.body.classList.remove('booting'), 80);
    go('home');
  }
  $$('img[data-fe]').forEach((i) => setImg(i, fe(i.dataset.fe))); // the client's own icons
  $$('img[data-ga]').forEach((i) => setImg(i, ga(i.dataset.ga)));
  $$('i[data-mask-fe],i[data-mask-ga]').forEach((i) => { // single-color icons (cards share one color)
    const u = i.dataset.maskFe ? fe(i.dataset.maskFe) : ga(i.dataset.maskGa);
    if (u && i.dataset.u !== u) { i.dataset.u = u; i.style.webkitMaskImage = i.style.maskImage = `url("${u}")`; }
  });
  const lcu = s.lcu;
  const phase = s.phase || 'None';
  document.body.classList.toggle('ingame', !!s.lcu && ['GameStart', 'InProgress', 'Reconnect'].includes(phase));
  const phones = (s.localPhones || 0) + (s.relay.phones || 0);
  const live = s.live || {};
  const sum = live.summoner;

  // --- top bar
  setText('#phoneCount', phones);
  $('#pillPhones').classList.toggle('on', phones > 0);
  $('#pillPhones').classList.toggle('off', phones === 0);
  setText('#netState', !s.relay.enabled ? 'KAPALI' : s.relay.connected ? 'HAZIR' : 'BAĞLANIYOR');
  $('#pillNet').classList.toggle('on', s.relay.connected);
  $('#pillNet').classList.toggle('off', !s.relay.enabled);

  // --- profile corner
  $('#meIcon').classList.toggle('empty', !(sum && lcu));
  if (sum && lcu) {
    setText('#sumName', upTR(sum.name));
    setText('#sumLvl', sum.level);
    setImg('#sumIcon', profileIcon(sum.icon));
    $('#xpRing').style.strokeDashoffset = String(226 - 226 * Math.min(100, sum.pct || 0) / 100);
  } else {
    setText('#sumName', 'SİHİRDAR');
    setText('#sumLvl', '–');
    $('#sumIcon').removeAttribute('src');
    $('#xpRing').style.strokeDashoffset = '226';
  }
  const st = $('#sumStatus');
  st.className = 'status ' + (!lcu ? 'away' : STATUS_TEXT[phase] ? 'game on' : 'on');
  setText($('span', st), !lcu ? 'İstemci kapalı' : s.mock ? 'Simülasyon' : STATUS_TEXT[phase] || 'Çevrimiçi');
  setText('#ver', s.version || '');
  setText('#verAbout', s.version || '');
  $('#updRow').hidden = !s.update;
  if (s.update) {
    setText('#updLink', `${s.update.version} · ${L('İNDİR')}`);
    if (!updateShown) { updateShown = true; toast(`${L('Yeni sürüm var:')} ${s.update.version}`); }
  }

  renderSide(s, phones);
  renderHome(s, phones);
  renderPhone(s);

  // --- settings
  $('#autoAccept').checked = !!s.autoAccept;
  if (AUTO) drawAuto();
  $('#openAtLogin').checked = !!s.prefs.openAtLogin;
  $('#closeToTray').checked = !!s.prefs.closeToTray;
  $('#minInGame').checked = s.prefs.minimizeInGame !== false;
  document.querySelectorAll('input[name=lang]').forEach((r) => { r.checked = r.value === (s.prefs.lang || 'auto'); });
  document.querySelectorAll('input[name=winSize]').forEach((r) => { r.checked = r.value === (s.prefs.windowSize || '1280x720'); });
  $('#relayOn').checked = !!s.relay.enabled;
  $('#pinOn').checked = s.allowPin !== false;
  $('#discoveryOn').checked = s.discovery !== false;
  if (document.activeElement !== $('#relayHost')) $('#relayHost').value = s.relay.host || '';

  renderToday(s);
  renderAuto(s);
  updateBackdrop();
}

// --- side panel
const openGroups = { phones: true, lobby: true, team: true };
function group(id, title, body) {
  return `<div class="grp ${openGroups[id] ? 'open' : ''}" data-g="${id}"><button class="grp-h" data-sfx="generic">${esc(title)}</button><div class="grp-b">${body}</div></div>`;
}
function renderSide(s, phones) {
  const live = s.live || {};
  let html = '';
  const ph = [];
  for (let i = 0; i < (s.localPhones || 0); i++) ph.push(`<div class="fr"><div class="av">${PHONE_SVG}</div><div class="ft"><div class="fn">${L('Telefon')} ${ph.length + 1}</div><div class="fs">${L('Yerel ağ üzerinden')}</div></div></div>`);
  for (let i = 0; i < (s.relay.phones || 0); i++) ph.push(`<div class="fr blue"><div class="av">${PHONE_SVG}</div><div class="ft"><div class="fn">${L('Telefon')} ${ph.length + 1}</div><div class="fs">${L('İnternet üzerinden')}</div></div></div>`);
  html += group('phones', `${L('TELEFONLAR')} (${phones})`, ph.length ? ph.join('') : `<div class="side-empty">${L('Henüz bağlı telefon yok. Eşleştirmek için ana sayfadaki kodu okut.')}</div>`);
  if (s.lcu && live.lobby && !live.team) {
    const m = live.lobby.members;
    html += group('lobby', `${L('LOBİ')} (${m.length}/${live.lobby.max})`, m.map((x) => {
      const pos = [POS[x.p1], POS[x.p2]].filter(Boolean).join(' · ');
      return `<div class="fr"><div class="av" style="background-image:url('${profileIcon(x.icon)}')"></div><div class="ft"><div class="fn">${esc(x.name || L(x.bot ? 'Bot' : 'Oyuncu'))}${x.leader ? ' ♛' : ''}</div><div class="fs">${esc(pos || L(live.lobby.custom ? 'Özel oyun' : 'Lobide'))}</div></div></div>`;
    }).join(''));
  }
  if (s.lcu && live.team) {
    html += group('team', L('TAKIMIN'), live.team.map((t) => `<div class="fr ${t.champ ? '' : 'idle'}"><div class="av" style="${t.champ ? `background-image:url('${champIcon(t.champ)}')` : ''}"></div><div class="ft"><div class="fn">${esc(t.me ? L('Sen') : t.name || POS[t.pos] || L('Takım arkadaşı'))}</div><div class="fs">${esc(t.champ ? (t.champName || '') + (t.intent ? L(' (niyet)') : '') : L('Seçiyor…'))}</div></div></div>`).join(''));
  }
  const list = $('#sideList');
  if (list.dataset.h !== html) { list.innerHTML = html; list.dataset.h = html; }
}
$('#sideList').addEventListener('click', (e) => {
  const h = e.target.closest('.grp-h'); if (!h) return;
  const g = h.parentElement; g.classList.toggle('open'); openGroups[g.dataset.g] = g.classList.contains('open');
});

// --- home
function heroImage(s) {
  const live = s.live || {};
  const last = s.today && s.today.games && s.today.games[0];
  const lastSplash = last && last.champ ? splash(last.champ * 1000) : '';
  if (!s.lcu) return lastSplash;
  if (live.champ && live.champ.id > 0 && ['ChampSelect', 'GameStart', 'InProgress', 'Reconnect'].includes(s.phase)) return splash(live.champ.id * 1000);
  if (live.bgSkin) return splash(live.bgSkin);
  return lastSplash;
}
function renderHome(s, phones) {
  const lcu = s.lcu;
  const phase = s.phase || 'None';
  const live = s.live || {};
  // welcome: while the client is closed or no phone is connected yet
  const setup = !lcu || (phones === 0 && !s.prefs.phoneSkip);
  $('.page[data-page="home"]').classList.toggle('setup', setup);
  $('#main').dataset.dim = route.page === 'home' && setup ? '0' : '1';

  const launching = !lcu && launchingAt > 0;
  if (lcu) launchingAt = 0;
  $('#wlClient').classList.toggle('done', !!lcu);
  $('#wlPhone').classList.toggle('done', phones > 0);
  const ico = $('#wlClient .wl-ico'); const ih = icon('lcu', !!lcu);
  if (ico.dataset.k !== ih) { ico.innerHTML = ih; ico.dataset.k = ih; }
  const cta = $('#heroCta');
  cta.classList.toggle('busy', launching);
  setText(cta, launching ? 'AÇILIYOR…' : 'İSTEMCİYİ AÇ');
  setText('#wlClientTxt', lcu ? (s.mock ? 'Simülasyon istemcisi bağlı.' : 'İstemci açık ve bağlı.') : launching ? 'Riot Client üzerinden açılıyor; hazır olunca kendiliğinden bağlanırım.' : 'Buradan açabilirsin; açılınca kendiliğinden bağlanırım.');
  setImg('#wlQr', s.qr);
  $('#wlSkip').hidden = !lcu || phones > 0;
  crossfade($('#heroA'), $('#heroB'), setup ? heroImage(s) : '');

  // automation header: the current state
  let [eyebrow, title, sub] = lcu ? (PHASES[phase] || [upTR(phase), phase, '']) : ['', '', ''];
  if (lcu && live.champ && live.champ.name && ['ChampSelect', 'GameStart', 'InProgress'].includes(phase)) {
    title = live.champ.name;
    if (phase === 'ChampSelect') sub = (live.champ.position ? POS[live.champ.position] + ' · ' : '') + L('Şampiyon seçimi sürüyor');
  }
  if (lcu && phase === 'Lobby' && live.lobby) sub = `${QUEUES[live.lobby.queueId] || L('Lobi')} · ${live.lobby.members.length}/${live.lobby.max} ${L('oyuncu')}`;
  if (lcu && ['Matchmaking', 'InProgress', 'GameStart'].includes(phase) && live.queueId) sub = (QUEUES[live.queueId] || live.queue || '') + (phase === 'Matchmaking' ? L(' · maç aranıyor') : '');
  if (lcu && phase === 'None') sub = '';
  setText('#heroEyebrow', eyebrow); setText('#heroTitle', title); setText('#heroSub', sub);
}

// --- phone
function renderPhone(s) {
  const q = $('#qrImg');
  if (s.qr && q.getAttribute('src') !== s.qr) { q.classList.remove('on'); q.onload = () => q.classList.add('on'); q.src = s.qr; }
  const rows = [];
  for (let i = 0; i < (s.localPhones || 0); i++) rows.push([L('Telefon') + ' ' + (rows.length + 1), L('Bağlı · yerel ağ')]);
  for (let i = 0; i < (s.relay.phones || 0); i++) rows.push([L('Telefon') + ' ' + (rows.length + 1), L('Bağlı · internet')]);
  const html = rows.length
    ? rows.map(([n, t]) => `<div class="dev"><div class="di">${PHONE_SVG}</div><div><b>${esc(n)}</b><span>${esc(t)}</span></div></div>`).join('')
    : `<div class="dev none"><div class="di">${PHONE_SVG}</div><div><b>${L('Bağlı telefon yok')}</b><span>${L('Kodu okuttuğunda burada görünür')}</span></div></div>`;
  const d = $('#devices'); if (d.dataset.h !== html) { d.innerHTML = html; d.dataset.h = html; }
  setText('#pcName', s.name || '—');
  setText('#lanAddr', (s.ips || []).map((ip) => `${ip}:${s.port}`).join(', ') || '—');
  setText('#pinVal', s.pin || '—');
}

// --- background (profile skin per page)
function updateBackdrop() {
  if (!S) return;
  const live = S.live || {};
  const setup = $('.page[data-page="home"]').classList.contains('setup');
  const src = S.lcu && live.bgSkin && !(route.page === 'home' && setup) ? splash(live.bgSkin) : '';
  crossfade($('#bdA'), $('#bdB'), src);
}

// ================================================================== today (session + LP tracking)
const timeTR = (t) => new Date(t).toLocaleTimeString(LOC, { hour: '2-digit', minute: '2-digit' });
function renderToday(s) {
  const d = s.today || { wins: 0, losses: 0, lp: 0, ranked: false, games: [] };
  setText('#tdDate', upTR(new Date().toLocaleDateString(LOC, { day: 'numeric', month: 'long' })));
  setText('#tdW', d.wins); setText('#tdL', d.losses);
  const lpEl = $('#tdLp');
  setText(lpEl, d.ranked ? `${d.lp > 0 ? '+' : ''}${d.lp} LP` : '');
  lpEl.className = 'td-lp ' + (d.lp > 0 ? 'up' : d.lp < 0 ? 'down' : '');
  const tot = d.wins + d.losses;
  $('#tdBar').style.width = tot ? `${Math.round(d.wins / tot * 100)}%` : '0%';
  $('#today').classList.toggle('empty', !tot);
  const html = tot ? d.games.map((g) => {
    const lp = typeof g.lpDelta === 'number' ? `<em class="${g.lpDelta >= 0 ? 'up' : 'down'}">${g.lpDelta > 0 ? '+' : ''}${g.lpDelta} LP</em>` : g.promo ? `<em class="up">${esc(tierText(g.tier, g.division))}</em>` : '';
    return `<div class="tg ${g.win ? 'w' : 'l'}"><img src="${champIcon(g.champ)}" alt=""><div class="tg-t"><b>${L(g.win ? 'ZAFER' : 'BOZGUN')}</b><span>${esc(QUEUES[g.queueId] || L('Oyun'))} · ${timeTR(g.t)}</span></div><div class="tg-r"><b>${g.k} / ${g.d} / ${g.a}</b>${lp}</div></div>`;
  }).join('') : `<div class="td-empty">${L('Bugün henüz maç yok.')}<br>${L('Maçların bittikçe sonuç ve LP değişimi burada görünür.')}</div>`;
  const list = $('#tdList'); if (list.dataset.h !== html) { list.innerHTML = html; list.dataset.h = html; }
}

// ================================================================== automation
let AUTO = null; // local copy (while editing)
let champs = []; // [{id,name,alias}]
const champById = new Map();
let role = 'TOP';
let champsLoading = null;
function ensureChamps() {
  if (champs.length) return Promise.resolve(champs);
  if (champsLoading) return champsLoading;
  champsLoading = window.kite.champions().then((list) => {
    if (Array.isArray(list) && list.length) {
      champs = list.slice().sort((a, b) => a.name.localeCompare(b.name, 'tr'));
      champs.forEach((c) => champById.set(c.id, c));
      if (AUTO) drawAuto();
    }
    return champs;
  }).finally(() => { champsLoading = null; });
  return champsLoading;
}
const cname = (id) => (champById.get(id) || {}).name || '…';

function chipList(el, ids, kind) {
  const html = ids.map((id, i) => `<div class="cc" draggable="true" data-i="${i}"><span class="n">${i + 1}</span><img src="${champIcon(id)}" alt=""><span class="cn">${esc(cname(id))}</span><button class="x" data-x="${i}" title="${L('Kaldır')}" data-sfx="small"><svg viewBox="0 0 12 12"><path d="M3 3l6 6M9 3L3 9"/></svg></button></div>`).join('')
    + (ids.length < 10 ? `<button class="cc add" data-add="${kind}" data-sfx="small" title="${L('Şampiyon ekle')}"><svg viewBox="0 0 12 12"><path d="M6 2v8M2 6h8"/></svg><span>${L('EKLE')}</span></button>` : '')
    + '<div class="cc empty"></div>'.repeat(Math.max(0, 4 - ids.length));
  if (el.dataset.h !== html) { el.innerHTML = html; el.dataset.h = html; }
}
let banRole = 'ALL';
// The "All roles" tab is the list used in every role; role tabs are tried first in that role (empty → all roles)
const banIsRole = () => banRole !== 'ALL';
function listFor(kind) {
  if (kind === 'ban') return banIsRole() ? AUTO.ban.roles[banRole] : AUTO.ban.champs;
  return AUTO.pick.roles[role];
}
function drawAuto() {
  if (!AUTO) return;
  $('#banOn').checked = AUTO.ban.on;
  $('#pickOn').checked = AUTO.pick.on;
  $('#runesOn').checked = AUTO.runes;
  $('#spellsOn').checked = AUTO.spells;
  const lbl = L(banRole === 'ALL' ? 'TÜM ROLLER' : { TOP: 'ÜST', JUNGLE: 'ORMAN', MIDDLE: 'ORTA', BOTTOM: 'ALT', UTILITY: 'DESTEK' }[banRole]);
  $$('#cardBan .row-l').forEach((e) => { e.textContent = lbl; });
  $('#cardBan').classList.toggle('on', AUTO.ban.on);
  $('#cardPick').classList.toggle('on', AUTO.pick.on);
  $('#cardRunes').classList.toggle('on', AUTO.runes);
  $('#cardSpells').classList.toggle('on', AUTO.spells);
  drawSpells();
  drawRunes();
  $('#cardAccept').classList.toggle('on', !!(S && S.autoAccept));
  setText('#autoCount', `${[S && S.autoAccept, AUTO.ban.on, AUTO.pick.on, AUTO.runes, AUTO.spells].filter(Boolean).length}/5`);
  $$('.bantabs button').forEach((b) => {
    b.classList.toggle('active', b.dataset.role === banRole);
    b.dataset.count = (b.dataset.role === 'ALL' ? AUTO.ban.champs : AUTO.ban.roles[b.dataset.role]).length || '';
  });

  chipList($('#banList'), listFor('ban'), 'ban');
  chipList($('#pickList'), AUTO.pick.roles[role], 'pick');
  $$('#roleTabs button').forEach((b) => {
    b.classList.toggle('active', b.dataset.role === role);
    b.dataset.count = AUTO.pick.roles[b.dataset.role].length || '';
  });
  const g = $('#grace');
  if (document.activeElement !== g) { g.value = AUTO.graceMs; setText('#graceVal', fmtDelay(AUTO.graceMs)); rangeFill(g); }
}
let autoEditedAt = 0;
function renderAuto(s) {
  if (!s.auto) return;
  // don't let an older status overwrite our own edit while it saves
  if (!AUTO || Date.now() - autoEditedAt > 1500) AUTO = JSON.parse(JSON.stringify(s.auto));
  if (!champs.length && s.lcu !== undefined) ensureChamps();
  drawAuto();
}
function edit(fn) { fn(AUTO); autoEditedAt = Date.now(); window.kite.setting('auto', AUTO); drawAuto(); }
const autoChk = (sel, fn, msg) => bindCheck(sel, (v) => { edit((a) => fn(a, v)); if (msg) toast(msg(v)); });
autoChk('#banOn', (a, v) => { a.ban.on = v; });
autoChk('#pickOn', (a, v) => { a.pick.on = v; });
autoChk('#runesOn', (a, v) => { a.runes = v; });
autoChk('#spellsOn', (a, v) => { a.spells = v; });
$$('.bantabs button').forEach((b) => b.addEventListener('click', () => {
  if (banRole === b.dataset.role) return;
  banRole = b.dataset.role;
  // picking a role tab turns on the role lists; an empty role list falls back to "all roles"
  if (banRole !== 'ALL' && !AUTO.ban.byRole) edit((a) => { a.ban.byRole = true; }); else drawAuto();
}));
const grace = $('#grace');
grace.addEventListener('input', () => { setText('#graceVal', fmtDelay(grace.value)); rangeFill(grace); });
grace.addEventListener('change', () => { sfx('slide'); edit((a) => { a.graceMs = Number(grace.value); }); });
$$('#roleTabs button').forEach((b) => b.addEventListener('click', () => { if (role !== b.dataset.role) { sfx('small'); role = b.dataset.role; drawAuto(); } }));

// ------------------------------------------------------------------ my own spells
const SPELLS_SR = [4, 14, 12, 11, 7, 3, 6, 21, 1];
const SPELLS_ARAM = [4, 32, 14, 7, 3, 6, 21, 1, 13];
let spells = new Map(); // id -> {name, icon}
let spellRole = 'TOP';
let spellSlot = -1; // open picker (0 = D, 1 = F)
function ensureSpells() {
  if (spells.size) return;
  window.kite.spells().then((list) => { if (Array.isArray(list) && list.length) { spells = new Map(list.map((x) => [x.id, x])); drawSpells(); } }).catch(() => {});
}
const spellIcon = (id) => { const x = spells.get(id); return x && x.icon ? ga(x.icon) : ''; };
function drawSpells() {
  if (!AUTO) return;
  ensureSpells();
  const custom = AUTO.spellMode === 'custom';
  const card = $('#cardSpells');
  card.classList.toggle('is-custom', custom);
  setText('#spellNote', custom ? '' : 'İstemcinin önerdiği sihirdar büyülerini seçer. Sihirdar Atılışı her zamanki tuşunda kalır.');
  $$('#spellMode button').forEach((b) => b.classList.toggle('active', b.dataset.mode === AUTO.spellMode));
  $$('#spellTabs button').forEach((b) => b.classList.toggle('active', b.dataset.role === spellRole));
  const pair = AUTO.customSpells[spellRole] || [4, 14];
  $$('#spellCustom .sslot').forEach((b, i) => {
    setImg($('img', b), spellIcon(pair[i]));
    b.classList.toggle('open', spellSlot === i);
    b.title = (spells.get(pair[i]) || {}).name || '';
  });
  const g = $('#spellGrid');
  // Smite is fixed in the jungle: its slot can't change and the other slot isn't offered Smite
  let pool = spellRole === 'ARAM' ? SPELLS_ARAM : SPELLS_SR;
  if (spellRole === 'JUNGLE') pool = pool.filter((id) => id !== 11);
  const html = spellSlot < 0 ? '' : pool.map((id) => `<button class="sp ${pair[spellSlot] === id ? 'cur' : ''}" data-id="${id}" data-sfx="grid" title="${esc((spells.get(id) || {}).name || '')}"><img src="${spellIcon(id)}" alt=""></button>`).join('');
  if (g.dataset.h !== html) { g.innerHTML = html; g.dataset.h = html; }
  g.classList.toggle('open', spellSlot >= 0);
  $$('#spellCustom .sslot').forEach((b, i) => b.classList.toggle('fixed', spellRole === 'JUNGLE' && pair[i] === 11));
}
$$('#spellMode button').forEach((b) => b.addEventListener('click', () => { spellSlot = -1; edit((a) => { a.spellMode = b.dataset.mode; }); }));
$$('#spellTabs button').forEach((b) => b.addEventListener('click', () => { spellRole = b.dataset.role; spellSlot = -1; drawSpells(); }));
$$('#spellCustom .sslot').forEach((b) => b.addEventListener('click', () => {
  if (b.classList.contains('fixed')) { toast('Ormanda Çarp zorunludur'); return; }
  const i = Number(b.dataset.slot); spellSlot = spellSlot === i ? -1 : i; drawSpells();
}));
$('#spellGrid').addEventListener('click', (e) => {
  const b = e.target.closest('.sp'); if (!b || spellSlot < 0) return;
  const id = Number(b.dataset.id); const slot = spellSlot;
  spellSlot = -1;
  edit((a) => {
    const pair = (a.customSpells[spellRole] || [4, 14]).slice();
    if (pair[1 - slot] === id) pair[1 - slot] = pair[slot]; // same spell on the other key: swap them
    pair[slot] = id;
    if (spellRole === 'JUNGLE' && !pair.includes(11)) pair[1 - slot] = 11;
    a.customSpells[spellRole] = pair;
  });
});

// ------------------------------------------------------------------ per-champion rune pages
let perkStyles = null; const perkById = new Map();
let perksReq = null;
function ensurePerks() {
  if (perkStyles) return Promise.resolve();
  if (perksReq) return perksReq; // don't open another while a request is running
  perksReq = window.kite.perks().then((d) => {
    if (d && Array.isArray(d.styles) && d.styles.length) {
      perkStyles = d.styles.slice().sort((a, b) => a.id - b.id);
      (d.perks || []).forEach((p) => perkById.set(p.id, p));
      drawRunes();
    }
  }).catch(() => {}).finally(() => { perksReq = null; });
  return perksReq;
}
const perkIcon = (id) => { const p = perkById.get(id) || (perkStyles || []).find((x) => x.id === id); return p && p.iconPath ? ga(p.iconPath) : ''; };
function drawRunes() {
  if (!AUTO) return;
  const custom = AUTO.runeMode === 'custom';
  $('#cardRunes').classList.toggle('is-custom', custom);
  $$('#runeMode button').forEach((b) => b.classList.toggle('active', b.dataset.mode === AUTO.runeMode));
  setText('#runeNote', custom
    ? 'Şampiyonun için kendi hazırladığın sayfa kullanılır. Sayfası olmayan şampiyonlarda önerilen sayfa kurulur.'
    : 'İstemcinin şampiyonun için önerdiği hazır rün sayfasını kullanır.');
  let html = '';
  if (custom) {
    if (Object.keys(AUTO.customRunes || {}).length) ensurePerks();
    html = Object.entries(AUTO.customRunes || {}).map(([id, pg]) => `<div class="cc rp" data-champ="${id}" title="${L('Düzenle')}"><img src="${champIcon(id)}" alt=""><i class="ks" style="background-image:url('${perkIcon(pg.selectedPerkIds[0])}')"></i><span class="cn">${esc(cname(Number(id)))}</span><button class="x" data-rx="${id}" title="${L('Kaldır')}" data-sfx="small"><svg viewBox="0 0 12 12"><path d="M3 3l6 6M9 3L3 9"/></svg></button></div>`).join('')
      + `<button class="cc add" data-add="rune" data-sfx="small" title="${L('Şampiyon ekle')}"><svg viewBox="0 0 12 12"><path d="M6 2v8M2 6h8"/></svg><span>${L('EKLE')}</span></button>`;
  }
  const el = $('#runeList'); if (el.dataset.h !== html) { el.innerHTML = html; el.dataset.h = html; }
}
$$('#runeMode button').forEach((b) => b.addEventListener('click', () => edit((a) => { a.runeMode = b.dataset.mode; })));
$('#runeList').addEventListener('click', (e) => {
  const x = e.target.closest('[data-rx]');
  if (x) { e.stopPropagation(); edit((a) => { delete a.customRunes[x.dataset.rx]; }); return; }
  if (e.target.closest('[data-add]')) { openPicker('rune'); return; }
  const c = e.target.closest('[data-champ]'); if (c) openRuneEditor(Number(c.dataset.champ));
});

// rune editor (as in the client: primary path, keystone, 3 rows; secondary path 2 runes; 3 stat shards)
let RE = null;
const slotsOf = (st, type) => (st ? st.slots.filter((x) => (type === 'stat' ? x.type === 'kStatMod' : x.type !== 'kStatMod')) : []);
const styleById = (id) => (perkStyles || []).find((x) => x.id === id);
async function openRuneEditor(champ) {
  await ensurePerks();
  if (!perkStyles) { toast('Rün bilgileri istemciden alınamadı'); return; }
  const ex = AUTO.customRunes[champ];
  if (ex) {
    const ids = ex.selectedPerkIds;
    RE = { champ, primary: ex.primaryStyleId, sub: ex.subStyleId, main: ids.slice(0, 4), sec: ids.slice(4, 6), shards: ids.slice(6, 9), exists: true };
  } else {
    const p = perkStyles[0], q = perkStyles[1];
    RE = { champ, primary: p.id, sub: q.id, main: slotsOf(p).map((sl) => sl.perks[0]), sec: slotsOf(q).slice(1, 3).map((sl) => sl.perks[0]), shards: slotsOf(p, 'stat').map((sl) => sl.perks[0]), exists: false };
  }
  setImg('#reChamp', champIcon(champ));
  setText('#reTitle', `${upTR(cname(champ))} · ${L('RÜN SAYFASI')}`);
  $('#reDel').hidden = !RE.exists;
  drawRuneEditor();
  openModal('runes');
}
function perkBtn(id, on, size, data) {
  const p = perkById.get(id) || {};
  return `<button class="pk-perk ${size} ${on ? 'on' : ''}" ${data} title="${esc(p.name || '')}" data-sfx="small"><img src="${perkIcon(id)}" alt=""></button>`;
}
function drawRuneEditor() {
  const P = styleById(RE.primary), Q = styleById(RE.sub);
  const styleRow = (cur, kind, skip) => `<div class="re-styles">${perkStyles.filter((x) => x.id !== skip).map((x) => `<button class="re-style ${x.id === cur ? 'on' : ''}" data-${kind}="${x.id}" title="${esc(x.name)}" data-sfx="small"><img src="${perkIcon(x.id)}" alt=""></button>`).join('')}</div>`;
  const main = slotsOf(P).map((sl, r) => `<div class="re-row ${r === 0 ? 'ks' : ''}">${sl.perks.map((id) => perkBtn(id, RE.main[r] === id, r === 0 ? 'big' : '', `data-main="${r}" data-id="${id}"`)).join('')}</div>`).join('');
  const sec = slotsOf(Q).slice(1).map((sl) => `<div class="re-row">${sl.perks.map((id) => perkBtn(id, RE.sec.includes(id), '', `data-sec="${id}"`)).join('')}</div>`).join('');
  const sh = slotsOf(P, 'stat').map((sl, r) => `<div class="re-row sh">${sl.perks.map((id) => perkBtn(id, RE.shards[r] === id, 'tiny', `data-sh="${r}" data-id="${id}"`)).join('')}</div>`).join('');
  $('#reBody').innerHTML = `
    <div class="re-col"><div class="re-cap">${esc(P ? P.name : '')}</div>${styleRow(RE.primary, 'p')}${main}</div>
    <div class="re-col"><div class="re-cap">${esc(Q ? Q.name : '')}</div>${styleRow(RE.sub, 'q', RE.primary)}${sec}<div class="re-cap sm">İSTATİSTİK PARÇALARI</div>${sh}</div>`;
  $('#reBody').dataset.style = RE.primary;
}
$('#reBody').addEventListener('click', (e) => {
  const b = e.target.closest('button'); if (!b) return;
  const d = b.dataset;
  if (d.p) {
    const id = Number(d.p); if (id === RE.primary) return;
    const P = styleById(id);
    RE.primary = id; RE.main = slotsOf(P).map((sl) => sl.perks[0]);
    RE.shards = slotsOf(P, 'stat').map((sl, r) => (sl.perks.includes(RE.shards[r]) ? RE.shards[r] : sl.perks[0]));
    if (RE.sub === id) { const q = perkStyles.find((x) => x.id !== id); RE.sub = q.id; RE.sec = slotsOf(q).slice(1, 3).map((sl) => sl.perks[0]); }
  } else if (d.q) {
    const id = Number(d.q); if (id === RE.sub) return;
    RE.sub = id; RE.sec = slotsOf(styleById(id)).slice(1, 3).map((sl) => sl.perks[0]);
  } else if (d.main) { RE.main[Number(d.main)] = Number(d.id); }
  else if (d.sh) { RE.shards[Number(d.sh)] = Number(d.id); }
  else if (d.sec) {
    const id = Number(d.sec); if (RE.sec.includes(id)) return;
    const rows = slotsOf(styleById(RE.sub)).slice(1);
    const rowOf = (x) => rows.findIndex((sl) => sl.perks.includes(x));
    const same = RE.sec.findIndex((x) => rowOf(x) === rowOf(id));
    if (same >= 0) RE.sec[same] = id; else { RE.sec.shift(); RE.sec.push(id); } // the oldest choice drops out, as in the client
  }
  drawRuneEditor();
});
$('#reSave').addEventListener('click', () => {
  const page = { primaryStyleId: RE.primary, subStyleId: RE.sub, selectedPerkIds: [...RE.main, ...RE.sec, ...RE.shards] };
  const champ = RE.champ;
  edit((a) => { a.customRunes[champ] = page; });
  closeModal();
});
$('#reDel').addEventListener('click', () => { const champ = RE.champ; edit((a) => { delete a.customRunes[champ]; }); closeModal(); });

// list editing: remove, add, drag-and-drop ordering
for (const el of [$('#banList'), $('#pickList')]) {
  const kind = el.dataset.list;
  el.addEventListener('click', (e) => {
    const x = e.target.closest('[data-x]');
    if (x) { edit(() => { listFor(kind).splice(Number(x.dataset.x), 1); }); return; }
    if (e.target.closest('[data-add]')) openPicker(kind);
  });
  let from = -1;
  el.addEventListener('dragstart', (e) => { const c = e.target.closest('.cc[data-i]'); if (!c) return; from = Number(c.dataset.i); c.classList.add('drag'); e.dataTransfer.effectAllowed = 'move'; });
  el.addEventListener('dragend', () => { from = -1; $$('.cc', el).forEach((c) => c.classList.remove('drag', 'over')); });
  el.addEventListener('dragover', (e) => { const c = e.target.closest('.cc[data-i]'); if (from < 0 || !c) return; e.preventDefault(); $$('.cc', el).forEach((x) => x.classList.toggle('over', x === c)); });
  el.addEventListener('drop', (e) => {
    const c = e.target.closest('.cc[data-i]'); if (from < 0 || !c) return;
    e.preventDefault();
    const to = Number(c.dataset.i);
    if (to !== from) { sfx('slide'); edit(() => { const l = listFor(kind); const [v] = l.splice(from, 1); l.splice(to, 0, v); }); }
  });
}

// champion picker
let pickerKind = 'ban';
let pkRole = 'ALL'; let pkFav = false;
let champRoles = {}; let lolFavs = {};
function loadPickerData() {
  if (!Object.keys(champRoles).length) window.kite.roles().then((r) => { champRoles = r || {}; drawPicker(); }).catch(() => {});
  window.kite.favorites().then((f) => { lolFavs = f || {}; drawPicker(); }).catch(() => {});
}
const favSet = () => new Set(pkRole === 'ALL' ? Object.values(lolFavs).flat() : lolFavs[pkRole] || []);
$$('#pkRoles button').forEach((b) => b.addEventListener('click', () => { pkRole = b.dataset.role; drawPicker(); }));
$('#pkFav').addEventListener('click', () => { pkFav = !pkFav; drawPicker(); });
const norm = (v) => String(v || '').toLocaleLowerCase('tr-TR').replace(/ı/g, 'i').normalize('NFD').replace(/[\u0300-\u036f]/g, '').replace(/[^a-z0-9]/g, '');
async function openPicker(kind) {
  pickerKind = kind;
  pkRole = kind === 'pick' ? role : kind === 'ban' && banIsRole() ? banRole : 'ALL';
  pkFav = false;
  loadPickerData();
  setText('#pkTitle', kind === 'rune' ? L('RÜN SAYFASI HAZIRLANACAK ŞAMPİYON') : kind === 'ban'
    ? (banIsRole() ? `${$('.bantabs button.active').dataset.name} · ${L('YASAKLANACAK ŞAMPİYON')}` : L('YASAKLANACAK ŞAMPİYON'))
    : `${$('#roleTabs button.active').dataset.name} · ${L('ŞAMPİYON EKLE')}`);
  $('#pkQ').value = '';
  openModal('picker');
  drawPicker();
  await ensureChamps();
  drawPicker();
  setTimeout(() => $('#pkQ').focus(), 60);
}
function drawPicker() {
  const q = norm($('#pkQ').value);
  const used = new Set(pickerKind === 'rune' ? Object.keys(AUTO.customRunes || {}).map(Number) : listFor(pickerKind));
  const favs = favSet();
  $$('#pkRoles button').forEach((b) => b.classList.toggle('active', b.dataset.role === pkRole));
  $('#pkFav').classList.toggle('on', pkFav);
  const hasRoles = Object.keys(champRoles).length > 0;
  let list = champs.filter((c) => (!q || norm(c.name).includes(q) || norm(c.alias).includes(q))
    && (q || pkRole === 'ALL' || !hasRoles || (champRoles[c.id] || []).includes(pkRole) || favs.has(c.id))
    && (!pkFav || favs.has(c.id)));
  list = list.slice().sort((a, b) => (favs.has(b.id) - favs.has(a.id)));
  $('#pkGrid').innerHTML = list.length
    ? list.map((c) => `<button class="pk ${used.has(c.id) ? 'used' : ''} ${favs.has(c.id) ? 'fav' : ''}" data-id="${c.id}" data-sfx="grid"><img loading="lazy" src="${champIcon(c.id)}" alt=""><span>${esc(c.name)}</span></button>`).join('')
    : `<div class="pk-none">${L(champs.length ? 'Sonuç yok' : 'Şampiyon listesi yükleniyor…')}</div>`;
}
$('#pkQ').addEventListener('input', drawPicker);
$('#pkQ').addEventListener('keydown', (e) => { if (e.key === 'Enter') { const f = $('#pkGrid .pk:not(.used)'); if (f) f.click(); } });
$('#pkGrid').addEventListener('click', (e) => {
  const b = e.target.closest('.pk'); if (!b || b.classList.contains('used')) return;
  const id = Number(b.dataset.id);
  if (pickerKind === 'rune') { closeModal(); setTimeout(() => openRuneEditor(id), 180); return; }
  edit(() => { const l = listFor(pickerKind); if (l.length < 10 && !l.includes(id)) l.push(id); });
  closeModal();
});

// ================================================================== start
window.kite.onStatus(render);
window.kite.onNotice((t) => { toast(t); sfx('toast'); });
window.kite.init();
window.addEventListener('resize', movePointer);
