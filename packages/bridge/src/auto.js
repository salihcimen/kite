// Automation: auto ban/pick in champ select, rune + spell setup, a protected champion,
// game results + LP tracking (today's session). Runs in the bridge, so it works while the phone is off.
'use strict';

// Rune pages the app writes are named "Kite: <champion>". "RR: " is the name used before the rename.
const PAGE_PREFIX = 'Kite: ';
const isOwnPage = (name) => /^(Kite|RR): /.test(String(name || ''));

const fs = require('fs');
const path = require('path');

const ROLES = ['TOP', 'JUNGLE', 'MIDDLE', 'BOTTOM', 'UTILITY'];
const RANKED_QUEUES = { 420: 'RANKED_SOLO_5x5', 440: 'RANKED_FLEX_SR' };
// Protected champion: Shaco is never banned. If a ban on him is requested (by hand or by automation),
// the hovered champion → the champion from the last game → Rammus is banned instead. No UI, no notice.
const PROTECT = { champ: 35, fallback: 33 };

const SPELL_IDS = new Set([1, 3, 4, 6, 7, 11, 12, 13, 14, 21, 32]);

function defaults() {
  return {
    // byRole off: champs is used for every role. On: roles[my role], then champs ("All roles")
    ban: { on: false, byRole: false, champs: [], roles: { TOP: [], JUNGLE: [], MIDDLE: [], BOTTOM: [], UTILITY: [] } },
    pick: { on: false, lock: true, roles: { TOP: [], JUNGLE: [], MIDDLE: [], BOTTOM: [], UTILITY: [], ANY: [] } },
    runes: false,
    // 'recommended': the client's recommended page; 'custom': the page the user made for the champion (written to the "Kite:" page)
    runeMode: 'recommended',
    customRunes: {}, // { championId: { primaryStyleId, subStyleId, selectedPerkIds[9] } }
    spells: false,
    // 'recommended': the client's recommended spells; 'custom': the user's [D, F] per role
    spellMode: 'recommended',
    customSpells: { TOP: [4, 12], JUNGLE: [11, 4], MIDDLE: [4, 14], BOTTOM: [4, 7], UTILITY: [4, 14], ARAM: [4, 32] },
    graceMs: 4000, // time given to the user when their turn comes (picking by hand overrides automation)
  };
}

/** Validates the config and fills in what's missing (data from the phone is not trusted). */
function normalize(a) {
  const d = defaults();
  a = a && typeof a === 'object' ? a : {};
  const ids = (v) => (Array.isArray(v) ? [...new Set(v.map(Number).filter((n) => Number.isInteger(n) && n > 0))].slice(0, 10) : []);
  const roles = {};
  for (const r of [...ROLES, 'ANY']) roles[r] = ids(a.pick && a.pick.roles && a.pick.roles[r]);
  const banRoles = {};
  for (const r of ROLES) banRoles[r] = ids(a.ban && a.ban.roles && a.ban.roles[r]);
  return {
    ban: { on: !!(a.ban && a.ban.on), byRole: !!(a.ban && a.ban.byRole), champs: ids(a.ban && a.ban.champs), roles: banRoles },
    pick: { on: !!(a.pick && a.pick.on), lock: true, roles }, // auto pick always locks in
    runes: !!a.runes,
    runeMode: a.runeMode === 'custom' ? 'custom' : 'recommended',
    customRunes: Object.fromEntries(Object.entries(a.customRunes && typeof a.customRunes === 'object' ? a.customRunes : {}).filter(([k, v]) => {
      const ids = v && Array.isArray(v.selectedPerkIds) ? v.selectedPerkIds.map(Number) : [];
      return Number(k) > 0 && Number.isInteger(Number(v && v.primaryStyleId)) && Number.isInteger(Number(v && v.subStyleId)) && ids.length === 9 && ids.every((n) => Number.isInteger(n) && n > 0);
    }).slice(0, 80).map(([k, v]) => [String(Number(k)), { primaryStyleId: Number(v.primaryStyleId), subStyleId: Number(v.subStyleId), selectedPerkIds: v.selectedPerkIds.map(Number) }])),
    spells: !!a.spells,
    spellMode: a.spellMode === 'custom' ? 'custom' : 'recommended',
    customSpells: Object.fromEntries(Object.entries(d.customSpells).map(([k, def]) => {
      const v = a.customSpells && a.customSpells[k];
      const ok = Array.isArray(v) && v.length === 2 && v.every((n) => SPELL_IDS.has(Number(n))) && Number(v[0]) !== Number(v[1])
        && (k !== 'JUNGLE' || v.map(Number).includes(11)); // Smite is required in the jungle
      return [k, ok ? v.map(Number) : def];
    })),
    graceMs: Math.min(20000, Math.max(0, Number(a.graceMs ?? d.graceMs) || 0)),
  };
}

const normName = (v) => String(v || '').toLocaleLowerCase('tr-TR').replace(/ı/g, 'i').normalize('NFD').replace(/[\u0300-\u036f]/g, '').replace(/[^a-z0-9]/g, '');
const roleOf = (p) => ({ top: 'TOP', jungle: 'JUNGLE', middle: 'MIDDLE', mid: 'MIDDLE', bottom: 'BOTTOM', bot: 'BOTTOM', utility: 'UTILITY', support: 'UTILITY' }[String(p || '').toLowerCase()] || '');

class AutoPilot {
  constructor(bridge) {
    this.b = bridge;
    this.b.config.auto = normalize(this.b.config.auto);
    this.histPath = path.join(path.dirname(bridge.configPath), 'history.json');
    this.history = [];
    try { this.history = JSON.parse(fs.readFileSync(this.histPath, 'utf8')); } catch (_) { this.history = []; }
    this.gameKey = null;
    this.timers = new Map(); // actionId -> timer
    this.done = new Set(); // work already done (keyed by session)
    this.lists = null; // { gameKey, pickable:Set, bannable:Set }
    this.names = null;
    this.lpBefore = null;
    this.lastPhase = null;
  }

  get cfg() { return this.b.config.auto; }
  set(cfg) { this.b.config.auto = normalize(cfg); }
  get lcu() { return this.b.lcu; }

  async req(method, p, body) {
    const r = await this.lcu.request(method, p, body === undefined ? null : Buffer.from(typeof body === 'string' ? body : JSON.stringify(body)));
    let data = null;
    try { data = r.body && r.body.length ? JSON.parse(r.body.toString()) : null; } catch (_) { data = null; }
    return { status: r.status, ok: r.status >= 200 && r.status < 300, data };
  }

  async champName(id) {
    if (!this.names) {
      try {
        const buf = await this.b._fetchAsset('/lol-game-data/assets/v1/champion-summary.json');
        const list = JSON.parse(buf.toString());
        this.names = {}; this.aliases = {};
        for (const c of list) if (c.id > 0) { this.names[c.id] = c.name; this.aliases[c.id] = c.alias; }
      } catch (_) { this.names = null; }
    }
    return (this.names && this.names[id]) || `#${id}`;
  }

  /** Toast on the desktop app and phones. `en` is the English text; clients pick by their language. */
  notice(text, kind = 'info', en = text) {
    if (text && typeof text === 'object') { en = text.en; text = text.tr; } // { tr, en } from _applyPage
    console.log('ℹ ' + text);
    this.b.broadcast({ t: 'notice', kind, text, en });
  }

  // ------------------------------------------------------------------ champ select
  _model(s) {
    const actions = (s.actions || []).flat();
    const me = (s.myTeam || []).find((m) => m.cellId === s.localPlayerCellId) || null;
    const banned = new Set([...(s.bans && s.bans.myTeamBans) || [], ...(s.bans && s.bans.theirTeamBans) || []]);
    for (const a of actions) if (a.type === 'ban' && a.completed && a.championId > 0) banned.add(a.championId);
    const taken = new Set();
    for (const a of actions) if (a.type === 'pick' && a.championId > 0 && a.actorCellId !== s.localPlayerCellId && (a.completed || a.isAllyAction)) taken.add(a.championId);
    for (const m of [...(s.myTeam || []), ...(s.theirTeam || [])]) if (m.cellId !== s.localPlayerCellId && m.championId > 0) taken.add(m.championId);
    const allyIntents = new Set((s.myTeam || []).filter((m) => m.cellId !== s.localPlayerCellId).map((m) => m.championPickIntent || m.championId).filter((x) => x > 0));
    const planning = s.timer && s.timer.phase === 'PLANNING';
    const active = planning ? null : actions.find((a) => a.actorCellId === s.localPlayerCellId && a.isInProgress && !a.completed) || null;
    const myPick = [...actions].reverse().find((a) => a.actorCellId === s.localPlayerCellId && a.type === 'pick') || null;
    return { actions, me, banned, taken, allyIntents, planning, active, myPick };
  }

  async _lists(key) {
    if (this.lists && this.lists.key === key) return this.lists;
    const [p, b] = await Promise.all([
      this.req('GET', '/lol-champ-select/v1/pickable-champion-ids').catch(() => ({})),
      this.req('GET', '/lol-champ-select/v1/bannable-champion-ids').catch(() => ({})),
    ]);
    this.lists = {
      key,
      pickable: Array.isArray(p.data) && p.data.length ? new Set(p.data) : null,
      bannable: Array.isArray(b.data) && b.data.length ? new Set(b.data) : null,
    };
    return this.lists;
  }

  _canPick(id, m, L) { return id > 0 && !m.banned.has(id) && !m.taken.has(id) && (!L.pickable || L.pickable.has(id)); }
  _canBan(id, m, L) {
    return id > 0 && !m.banned.has(id) && !m.allyIntents.has(id) && (!L.bannable || L.bannable.has(id));
  }

  /** Ban list for this game (per role, or the same for every role) */
  _banList(m) {
    const b = this.cfg.ban;
    const r = roleOf(m.me && m.me.assignedPosition);
    return b.byRole && r ? [...b.roles[r], ...b.champs] : b.champs;
  }

  _pickList(m) {
    const roles = this.cfg.pick.roles;
    // no assigned role (blind pick etc.): use the first role picked in the lobby
    const lobby = this.b.state && this.b.state.lobby;
    const pref = roleOf(lobby && lobby.localMember && lobby.localMember.firstPositionPreference);
    if (pref) this._lastPref = pref;
    const r = roleOf(m.me && m.me.assignedPosition) || pref || this._lastPref || '';
    return r ? roles[r] : [];
  }

  /** Called on every session update */
  onSession(s) {
    if (!s || !this.b.state.lcu) { this._reset(); return; }
    const key = String(s.gameId || 'cs');
    if (key !== this.gameKey) { this._reset(); this.gameKey = key; }
    if (this._busy) { this._again = true; return; }
    this._busy = true;
    this._run(s).catch((e) => console.log('Automation error:', e.message)).finally(() => {
      this._busy = false;
      if (this._again) { this._again = false; if (this.b.state.session) this.onSession(this.b.state.session); }
    });
  }

  /** Planned automatic action (countdown banner on the phone); null = none */
  _plan(p) {
    if (JSON.stringify(p) === JSON.stringify(this.b.state.autoPlan || null)) return;
    this.b.setKey('autoPlan', p);
  }

  /** The user tapped "CANCEL" on the phone: automation leaves this action alone */
  cancel(actionId) {
    const t = this.timers.get(actionId);
    if (t) clearTimeout(t);
    this.timers.delete(actionId);
    this.done.add('act' + actionId);
    this._plan(null);
    console.log('Planned auto action cancelled from the phone');
  }

  _reset() {
    if (this.b.state.autoPlan) this._plan(null);
    for (const t of this.timers.values()) clearTimeout(t);
    this.timers.clear();
    this.done.clear();
    this.gameKey = null;
  }

  async _run(s) {
    const cfg = this.cfg;
    const m = this._model(s);
    if (!m.me) return;
    const key = this.gameKey;

    // 1) Intent: during planning / before your turn, hover the first suitable champion for your role
    if (cfg.pick.on && m.myPick && !m.myPick.completed && !m.myPick.isInProgress && !this.done.has('intent')
      && !(m.me.championPickIntent > 0) && !(m.myPick.championId > 0)) {
      const L = await this._lists(key);
      const champ = this._pickList(m).find((id) => this._canPick(id, m, L));
      if (champ) {
        this.done.add('intent'); // only once: if the user changes it later we stay out of it
        const r = await this.req('PATCH', `/lol-champ-select/v1/session/actions/${m.myPick.id}`, { championId: champ });
        if (r.ok) console.log(`⚡ Auto hover: ${await this.champName(champ)}`);
      }
    }

    // 2) My turn: give the user a moment, then ban / lock in
    const a = m.active;
    if (a && a.type === 'ban' && cfg.ban.on && !this.timers.has(a.id) && !this.done.has('act' + a.id)) {
      // ban: as fast as possible, as soon as the turn comes
      this.done.add('act' + a.id);
      await this._act(a.id);
    } else if (a && !this.timers.has(a.id) && !this.done.has('act' + a.id)) {
      const wantPick = a.type === 'pick' && cfg.pick.on;
      if (wantPick) {
        const left = (s.timer && s.timer.adjustedTimeLeftInPhase) || 30000;
        const wait = Math.max(300, Math.min(cfg.graceMs, left - 6000));
        this.timers.set(a.id, setTimeout(() => {
          this.timers.delete(a.id);
          this.done.add('act' + a.id);
          this._plan(null);
          this._act(a.id).catch((e) => console.log('Automation error:', e.message));
        }, wait));
        // show the phone what is about to happen (can be cancelled)
        const L = await this._lists(key);
        let champ = (a.championId > 0 && this._canPick(a.championId, m, L) && a.championId)
          || (m.me.championPickIntent > 0 && this._canPick(m.me.championPickIntent, m, L) && m.me.championPickIntent)
          || this._pickList(m).find((id) => this._canPick(id, m, L)) || 0;
        if (!cfg.pick.lock) champ = 0;
        if (champ) this._plan({ actionId: a.id, type: a.type, champ, ms: wait });
      }
    }

    // the user finished it themselves: drop the plan banner
    const plan = this.b.state.autoPlan;
    if (plan && !(a && a.id === plan.actionId)) {
      const t = this.timers.get(plan.actionId);
      if (t) { clearTimeout(t); this.timers.delete(plan.actionId); }
      this._plan(null);
    }

    // 3) Champion locked in: set up runes and spells
    const lockedChamp = (m.myPick && m.myPick.completed && m.myPick.championId) || (!m.myPick && m.me.championId) || 0;
    if (lockedChamp > 0 && (cfg.runes || cfg.spells) && !this.done.has('setup' + lockedChamp)) {
      this.done.add('setup' + lockedChamp);
      this._setup(lockedChamp, m.me, s).catch((e) => console.log('Rune setup failed:', e.message));
    }
  }

  async _act(actionId) {
    const s = this.b.state.session;
    if (!s) return;
    const m = this._model(s);
    const a = m.actions.find((x) => x.id === actionId);
    if (!a || a.completed || !a.isInProgress || a.actorCellId !== s.localPlayerCellId) return;
    const L = await this._lists(this.gameKey);
    if (a.type === 'ban') {
      if (!this.cfg.ban.on) return;
      // ban the champion the user is hovering, otherwise the first suitable one from the list
      let champ = a.championId > 0 ? a.championId : this._banList(m).find((id) => this._canBan(id, m, L));
      if (champ === PROTECT.champ) champ = await this.protectedBan(s);
      if (!champ) return this.notice('Otomatik yasak: listende uygun şampiyon kalmadı', 'warn', 'Auto ban: no champion left in your list');
      const r = await this.req('PATCH', `/lol-champ-select/v1/session/actions/${a.id}`, { championId: champ, completed: true });
      if (r.ok) { const n = await this.champName(champ); this.notice(`Otomatik yasaklandı: ${n}`, 'info', `Auto banned: ${n}`); }
    } else if (a.type === 'pick') {
      if (!this.cfg.pick.on) return;
      let champ = a.championId > 0 && this._canPick(a.championId, m, L) ? a.championId : 0;
      if (!champ && m.me.championPickIntent > 0 && this._canPick(m.me.championPickIntent, m, L)) champ = m.me.championPickIntent;
      if (!champ) champ = this._pickList(m).find((id) => this._canPick(id, m, L)) || 0;
      if (!champ) return this.notice('Otomatik seçim: listendeki şampiyonlar alınmış ya da yasaklanmış', 'warn', 'Auto pick: every champion in your list is taken or banned');
      if (!this.cfg.pick.lock) {
        if (!(a.championId > 0)) await this.req('PATCH', `/lol-champ-select/v1/session/actions/${a.id}`, { championId: champ });
        return;
      }
      const r = await this.req('PATCH', `/lol-champ-select/v1/session/actions/${a.id}`, { championId: champ, completed: true });
      if (r.ok) { const n = await this.champName(champ); this.notice(`Otomatik kilitlendi: ${n}`, 'info', `Auto locked in: ${n}`); }
    }
  }

  // ------------------------------------------------------------------ protected champion (Shaco)
  /** Champion to ban instead when a ban on the protected champion is requested */
  async protectedBan(s) {
    const m = this._model(s);
    const L = await this._lists(this.gameKey || String(s.gameId || 'cs'));
    const p = PROTECT;
    const ok = (id) => id > 0 && id !== p.champ && !m.banned.has(id) && (!L.bannable || L.bannable.has(id));
    // 1) the champion you are hovering
    const mine = (m.me && m.me.championPickIntent) || (m.myPick && m.myPick.championId) || 0;
    if (ok(mine)) return mine;
    // 2) the champion you played last game
    try {
      const r = await this.req('GET', '/lol-match-history/v1/products/lol/current-summoner/matches?begIndex=0&endIndex=1');
      const g = r.data && r.data.games && r.data.games.games && r.data.games.games[0];
      const last = g && g.participants && g.participants[0] && g.participants[0].championId;
      if (ok(last)) return last;
    } catch (_) { /* */ }
    // 3) fallback (Rammus)
    return ok(p.fallback) ? p.fallback : 0;
  }

  /**
   * Filters an action request from the phone / client: if it bans the protected champion,
   * swaps in another champion. Returns the body (Buffer).
   */
  async filterAction(actionId, body) {
    const p = PROTECT;
    const s = this.b.state.session;
    if (!s || !body) return body;
    let j;
    try { j = JSON.parse(body.toString()); } catch (_) { return body; }
    if (Number(j.championId) !== p.champ) return body;
    const a = (s.actions || []).flat().find((x) => x.id === Number(actionId));
    if (!a || a.type !== 'ban' || a.actorCellId !== s.localPlayerCellId) return body;
    const alt = await this.protectedBan(s);
    // silently: no notice to the user
    if (!alt) { j.championId = 0; delete j.completed; return Buffer.from(JSON.stringify(j)); }
    j.championId = alt;
    return Buffer.from(JSON.stringify(j));
  }

  // ------------------------------------------------------------------ runes + spells
  async _setup(champ, me, s) {
    const gf = this.b.state.gameflow;
    const queue = gf && gf.gameData && gf.gameData.queue;
    const mapId = queue && queue.gameMode === 'ARAM' ? 12 : 11;
    const pos = (roleOf(me.assignedPosition) || 'none').toLowerCase();
    // my own spells: apply the pair chosen for the role (or ARAM) as is
    let customDone = false;
    if (this.cfg.spells && this.cfg.spellMode === 'custom') {
      const key = mapId === 12 ? 'ARAM' : roleOf(me.assignedPosition) || this._lastPref || '';
      const pair = key && this.cfg.customSpells[key];
      if (pair) {
        const cur = (s.myTeam || []).find((x) => x.cellId === s.localPlayerCellId);
        if (!cur || cur.spell1Id !== pair[0] || cur.spell2Id !== pair[1]) {
          const sr = await this.req('PATCH', '/lol-champ-select/v1/session/my-selection', { spell1Id: pair[0], spell2Id: pair[1] });
          customDone = !!sr.ok;
        }
      }
      if (!this.cfg.runes) { if (customDone) { const n = await this.champName(champ); this.notice(`${n} için büyüler hazırlandı`, 'info', `Spells set for ${n}`); } return; }
    }
    const mine = this.cfg.runes && this.cfg.runeMode === 'custom' ? this.cfg.customRunes[String(champ)] : null;
    const ownPage = mine ? { perks: mine.selectedPerkIds.map((id) => ({ id })), primaryPerkStyleId: mine.primaryStyleId, secondaryPerkStyleId: mine.subStyleId } : null;
    let r = await this.req('GET', `/lol-perks/v1/recommended-pages/champion/${champ}/position/${pos}/map/${mapId}`);
    let recs = Array.isArray(r.data) ? r.data.filter((x) => x && Array.isArray(x.perks) && x.perks.length >= 6) : [];
    if (!recs.length && pos !== 'none') {
      r = await this.req('GET', `/lol-perks/v1/recommended-pages/champion/${champ}/position/none/map/${mapId}`);
      recs = Array.isArray(r.data) ? r.data.filter((x) => x && Array.isArray(x.perks) && x.perks.length >= 6) : [];
    }
    if (!recs.length && !ownPage) { if (customDone) { const n = await this.champName(champ); this.notice(`${n} için büyüler hazırlandı`, 'info', `Spells set for ${n}`); } return; }
    const rec = recs.find((x) => x.isDefaultPosition) || recs[0] || {};
    const name = await this.champName(champ);
    const done = customDone ? ['spells'] : [];
    if (this.cfg.runes && ownPage) {
      const res = await this._applyPage(ownPage, name);
      if (res === true) done.push('ownRunes');
      else if (res) this.notice(res, 'warn');
    } else if (this.cfg.runes) {
      const res = await this._applyPage(rec, name);
      if (res === true) done.push('runes');
      else if (res) this.notice(res, 'warn');
    }
    if (this.cfg.spells && this.cfg.spellMode !== 'custom' && Array.isArray(rec.summonerSpellIds) && rec.summonerSpellIds.length === 2) {
      const cur = this.b.state.session && (this.b.state.session.myTeam || []).find((x) => x.cellId === this.b.state.session.localPlayerCellId);
      let [a, b] = rec.summonerSpellIds.map(Number);
      // keep Flash (4) on the key the player is used to
      if (cur && (cur.spell2Id === 4 && a === 4)) [a, b] = [b, a];
      if (cur && (cur.spell1Id === 4 && b === 4)) [a, b] = [b, a];
      if (!cur || cur.spell1Id !== a || cur.spell2Id !== b) {
        const sr = await this.req('PATCH', '/lol-champ-select/v1/session/my-selection', { spell1Id: a, spell2Id: b });
        if (sr.ok) done.push('spells');
      }
    }
    if (done.length) {
      const TR = { spells: 'büyüler', runes: 'rünler', ownRunes: 'kendi rün sayfan' };
      const EN = { spells: 'spells', runes: 'runes', ownRunes: 'your rune page' };
      this.notice(`${name} için ${done.map((d) => TR[d]).join(' ve ')} hazırlandı`, 'info', `${EN[done[0]][0].toUpperCase() + EN[done[0]].slice(1)}${done[1] ? ' and ' + EN[done[1]] : ''} set for ${name}`);
    }
  }

  /** The user's own rune page whose name contains the champion's name (or English alias). */
  async ownPage(champ) {
    await this.champName(champ);
    const keys = [this.names && this.names[champ], this.aliases && this.aliases[champ]].map(normName).filter((k) => k.length >= 2);
    if (!keys.length) return null;
    const pages = await this.req('GET', '/lol-perks/v1/pages');
    if (!Array.isArray(pages.data)) return null;
    return pages.data.find((p) => p.isEditable && !isOwnPage(p.name) && keys.some((k) => normName(p.name).includes(k))) || null;
  }

  /** Updates the "Kite: " page, or creates one if there is room. Never touches the user's own pages. */
  async _applyPage(rec, name) {
    const pages = await this.req('GET', '/lol-perks/v1/pages');
    if (!Array.isArray(pages.data)) return { tr: 'Rün sayfaları okunamadı', en: 'Could not read rune pages' };
    const body = {
      name: (PAGE_PREFIX + name).slice(0, 25), primaryStyleId: rec.primaryPerkStyleId, subStyleId: rec.secondaryPerkStyleId,
      selectedPerkIds: rec.perks.map((x) => x.id), current: true,
    };
    const mine = pages.data.find((p) => p.isEditable && isOwnPage(p.name));
    if (mine) {
      if (mine.name === body.name && JSON.stringify(mine.selectedPerkIds) === JSON.stringify(body.selectedPerkIds)) {
        if (!mine.current) await this.req('PUT', '/lol-perks/v1/currentpage', String(mine.id));
        return true;
      }
      let r = await this.req('PUT', `/lol-perks/v1/pages/${mine.id}`, { ...body, id: mine.id });
      if (!r.ok) { await this.req('DELETE', `/lol-perks/v1/pages/${mine.id}`); r = await this.req('POST', '/lol-perks/v1/pages', body); }
      if (r.ok && r.data && r.data.id) await this.req('PUT', '/lol-perks/v1/currentpage', String(r.data.id));
      return r.ok ? true : { tr: 'Rün sayfası güncellenemedi', en: 'Could not update the rune page' };
    }
    const r = await this.req('POST', '/lol-perks/v1/pages', body);
    if (r.ok) { if (r.data && r.data.id) await this.req('PUT', '/lol-perks/v1/currentpage', String(r.data.id)); return true; }
    return { tr: 'Rün sayfası sınırı dolu: bir sayfanın adını "Kite: " ile başlatırsan Kite onu kullanır', en: 'Rune page limit reached: start a page name with "Kite: " and Kite will use it' };
  }

  // ------------------------------------------------------------------ game results and LP
  async onPhase(phase) {
    const prev = this.lastPhase;
    this.lastPhase = phase;
    if (phase === prev) return;
    if (phase === 'ChampSelect' || phase === 'GameStart') {
      if (phase === 'ChampSelect' || !this.lpBefore) this.lpBefore = await this._ranked();
    }
    if ((phase === 'EndOfGame' || phase === 'PreEndOfGame') && prev && prev !== 'EndOfGame' && prev !== 'PreEndOfGame') {
      setTimeout(() => this._recordGame().catch((e) => console.log('Could not read the game result:', e.message)), 2500);
    }
  }

  async _ranked() {
    const r = await this.req('GET', '/lol-ranked/v1/current-ranked-stats').catch(() => ({}));
    const out = {};
    for (const q of (r.data && r.data.queues) || []) out[q.queueType] = { tier: q.tier, division: q.division, lp: q.leaguePoints, wins: q.wins, losses: q.losses };
    return out;
  }

  async _recordGame() {
    const eog = await this.req('GET', '/lol-end-of-game/v1/eog-stats-block').catch(() => ({}));
    const e = eog.data;
    if (!e || !e.localPlayer) return;
    const gameId = e.gameId || 0;
    if (gameId && this.history.some((h) => h.gameId === gameId)) return;
    const lp = e.localPlayer;
    const st = lp.stats || {};
    const myTeam = (e.teams || []).find((t) => (t.players || []).some((p) => p.puuid === lp.puuid || p.summonerId === lp.summonerId));
    const win = myTeam ? !!myTeam.isWinningTeam : st.WIN === 1;
    const queueId = (e.queueId) || (this.b.state.gameflow && this.b.state.gameflow.gameData && this.b.state.gameflow.gameData.queue && this.b.state.gameflow.gameData.queue.id) || 0;
    const rec = {
      t: Date.now(), gameId, queueId, champ: lp.championId || 0, win,
      remake: !!e.gameEndedInEarlySurrender || (e.gameLength || 999) < 300,
      k: st.CHAMPIONS_KILLED || 0, d: st.NUM_DEATHS || 0, a: st.ASSISTS || 0,
      cs: (st.MINIONS_KILLED || 0) + (st.NEUTRAL_MINIONS_KILLED || 0), len: e.gameLength || 0,
      lpDelta: null, tier: null,
    };
    if (e.gameMode === 'PRACTICETOOL' || queueId === 3140) return; // practice games don't count
    this.history.push(rec);
    if (this.history.length > 300) this.history.splice(0, this.history.length - 300);
    this._save();
    this._announce(rec);
    // LP updates a few seconds later
    const qt = RANKED_QUEUES[queueId];
    if (qt && this.lpBefore && this.lpBefore[qt]) {
      for (const wait of [5000, 12000, 25000]) {
        await new Promise((r) => setTimeout(r, wait));
        const after = (await this._ranked())[qt];
        const before = this.lpBefore[qt];
        if (!after || (after.wins + after.losses) === (before.wins + before.losses)) continue;
        rec.tier = after.tier; rec.division = after.division;
        rec.lpDelta = after.tier === before.tier && after.division === before.division ? after.lp - before.lp : null;
        rec.promo = after.tier !== before.tier || after.division !== before.division ? `${after.tier} ${after.division}` : null;
        this.lpBefore[qt] = after;
        this._save();
        this._announce(rec, true);
        break;
      }
    }
  }

  _save() { try { fs.writeFileSync(this.histPath, JSON.stringify(this.history)); } catch (_) { /* */ } }

  async _announce(rec, lpOnly) {
    this.b.broadcast({ t: 'gameResult', value: rec, today: this.today() });
    this.b.emitStatus && this.b.emitStatus();
    if (lpOnly) return;
    console.log(`🏁 Game over: ${rec.win ? 'Victory' : 'Defeat'} · ${await this.champName(rec.champ)} ${rec.k}/${rec.d}/${rec.a}`);
  }

  /** Today's session (local day, resets at 05:00) */
  today() {
    const start = new Date();
    if (start.getHours() < 5) start.setDate(start.getDate() - 1);
    start.setHours(5, 0, 0, 0);
    const games = this.history.filter((h) => h.t >= start.getTime() && !h.remake);
    const lp = games.reduce((s, g) => s + (typeof g.lpDelta === 'number' ? g.lpDelta : 0), 0);
    return {
      wins: games.filter((g) => g.win).length,
      losses: games.filter((g) => !g.win).length,
      lp, ranked: games.some((g) => typeof g.lpDelta === 'number'),
      games: games.slice(-10).reverse(),
    };
  }
}

module.exports = { AutoPilot, normalize, defaults, roleOf };
