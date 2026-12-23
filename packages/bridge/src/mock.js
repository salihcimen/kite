// SIMULATION: a fake LCU for trying the app without a real League client.
// Imitates the lobby -> queue -> match found -> ban/pick (with bots) -> game -> post-game flow
// with the same endpoints and event shapes as the real LCU.
'use strict';

const { EventEmitter } = require('events');

// a multiplier such as MOCK_TIME=3 stretches the champ select timers (for testing)
const K = Number(process.env.MOCK_TIME || 1);
const T = {
  matchAfter: 6000,
  readyCheck: 12,
  planning: 10000 * K,
  ban: 27000 * K,
  pick: 27000 * K,
  finalization: 25000 * K,
  inGame: Number(process.env.MOCK_GAME_MS || 25000),
};

const QUEUES = {
  400: { description: 'Normal Draft', gameMode: 'CLASSIC', draft: true },
  420: { description: 'Ranked Solo/Duo', gameMode: 'CLASSIC', draft: true },
  440: { description: 'Ranked Flex', gameMode: 'CLASSIC', draft: true },
  450: { description: 'ARAM', gameMode: 'ARAM', draft: false },
  2400: { description: 'ARAM: Mayhem', gameMode: 'KIWI', draft: false },
  480: { description: 'Swiftplay', gameMode: 'SWIFTPLAY', draft: false },
  490: { description: 'Quickplay', gameMode: 'CLASSIC', draft: false },
};

const BOT_NAMES = ['Shadowstep', 'MidOrFeed', 'Northwind', 'JungleKing', 'BaronHunter', 'WardMaster', 'LostElf'];
const POSITIONS = ['top', 'jungle', 'middle', 'bottom', 'utility'];

const FALLBACK_CHAMPS = [
  [1, 'Annie', ['mage']], [22, 'Ashe', ['marksman']], [103, 'Ahri', ['mage', 'assassin']], [266, 'Aatrox', ['fighter']],
  [12, 'Alistar', ['tank', 'support']], [32, 'Amumu', ['tank']], [86, 'Garen', ['fighter', 'tank']], [64, 'Lee Sin', ['fighter']],
  [99, 'Lux', ['mage', 'support']], [21, 'Miss Fortune', ['marksman']], [25, 'Morgana', ['mage', 'support']], [11, 'Master Yi', ['assassin']],
  [157, 'Yasuo', ['fighter']], [238, 'Zed', ['assassin']], [412, 'Thresh', ['support']], [51, 'Caitlyn', ['marksman']],
  [84, 'Akali', ['assassin']], [131, 'Diana', ['fighter', 'mage']], [39, 'Irelia', ['fighter']], [222, 'Jinx', ['marksman']],
].map(([id, name, roles]) => ({ id, name, roles }));

const rnd = (a, b) => a + Math.random() * (b - a);
const pick = (arr) => arr[Math.floor(Math.random() * arr.length)];

class MockLcu extends EventEmitter {
  constructor() {
    super();
    this.connected = false;
    this.creds = { mock: true };
    this.champs = FALLBACK_CHAMPS;
    this.owned = new Set(this.champs.map((c) => c.id));
    this.summoner = {
      accountId: 1, summonerId: 1, puuid: 'local-puuid', gameName: 'Summoner', tagLine: 'KITE',
      displayName: 'Summoner', internalName: 'Summoner', summonerLevel: 187, profileIconId: 6631,
    };
    this.st = { phase: 'None', lobby: null, search: null, readyCheck: null, session: null, gameflow: null };
    this.timers = new Set();
    this.csTimers = new Set();
  }

  async start() {
    try {
      const { fetchUrl, CDRAGON } = require('./server');
      const buf = await fetchUrl(CDRAGON + '/v1/champion-summary.json');
      const list = JSON.parse(buf.toString()).filter((c) => c.id > 0 && c.id < 10000);
      if (list.length > 20) {
        this.champs = list.map((c) => ({ id: c.id, name: c.name, alias: c.alias, roles: c.roles || [] }));
        // a few champions are "not owned" so the greyed-out look gets tested too
        const notOwned = new Set(Array.from({ length: 6 }, () => pick(this.champs).id));
        this.owned = new Set(this.champs.map((c) => c.id).filter((id) => !notOwned.has(id)));
        console.log(`  Simulation: loaded ${this.champs.length} champions`);
      }
    } catch (_) {
      console.log('  Simulation: could not download the champion list, using the built-in one');
    }
    await this._loadPerks();
    setTimeout(() => {
      this._createLobby(420);
      this.connected = true;
      this.emit('connected');
    }, 300);
  }

  // ------------------------------------------------------------------ runes
  async _loadPerks() {
    this.styles = []; this.perks = []; this.pages = []; this.pageSeq = 100; this.currentPageId = 0;
    try {
      const { fetchUrl, CDRAGON } = require('./server');
      const [st, pk] = await Promise.all([fetchUrl(CDRAGON + '/v1/perkstyles.json'), fetchUrl(CDRAGON + '/v1/perks.json')]);
      this.styles = JSON.parse(st.toString()).styles.map((x) => ({ id: x.id, name: x.name, iconPath: x.iconPath, slots: x.slots, allowedSubStyles: x.allowedSubStyles || [] }));
      this.perks = JSON.parse(pk.toString()).map((x) => ({ id: x.id, name: x.name, iconPath: x.iconPath, shortDesc: x.shortDesc, longDesc: x.longDesc }));
      const mk = (name, sId, editable) => ({ ...this._buildPage(sId, false), id: this.pageSeq++, name, isEditable: editable, isDeletable: editable, isValid: true });
      this.pages = [mk('Ahri Mid', 8200, true), mk('Lee Sin Jungle', 8000, true), mk('Bullet Rain', 8000, true), mk('Auto Page', 8100, false)];
      this.currentPageId = this.pages[0].id;
      console.log(`  Simulation: loaded ${this.styles.length} rune paths`);
    } catch (e) {
      console.log('  Simulation: could not download rune data', e.message);
    }
  }

  _buildPage(primaryId, rand) {
    const pr = this.styles.find((x) => x.id === primaryId) || this.styles[0];
    const subId = rand ? pick(pr.allowedSubStyles) : pr.allowedSubStyles[0];
    const sub = this.styles.find((x) => x.id === subId);
    const ch = (arr) => (rand ? pick(arr) : arr[0]);
    const main = pr.slots.filter((x) => x.type !== 'kStatMod').slice(0, 4).map((x) => ch(x.perks));
    const subRows = sub.slots.filter((x) => x.type !== 'kStatMod' && x.type !== 'kKeyStone');
    const rows = rand ? [0, 1, 2].sort(() => Math.random() - 0.5).slice(0, 2).sort() : [0, 1];
    const subs = rows.map((r) => ch(subRows[r].perks));
    const shards = pr.slots.filter((x) => x.type === 'kStatMod').map((x) => ch(x.perks));
    return { primaryStyleId: pr.id, subStyleId: sub.id, selectedPerkIds: [...main, ...subs, ...shards] };
  }

  _pagesOut() { return this.pages.map((p) => ({ ...p, current: p.id === this.currentPageId, isActive: p.id === this.currentPageId })); }

  // ------------------------------------------------------------------ helpers
  _after(ms, fn, cs = false) {
    const set = cs ? this.csTimers : this.timers;
    const h = setTimeout(() => { set.delete(h); fn(); }, ms);
    set.add(h);
    return h;
  }
  _clear(cs) {
    const set = cs ? this.csTimers : this.timers;
    for (const h of set) { clearTimeout(h); clearInterval(h); }
    set.clear();
  }
  _every(ms, fn, cs = false) {
    const set = cs ? this.csTimers : this.timers;
    const h = setInterval(fn, ms);
    set.add(h);
    return h;
  }

  _emit(uri, data, eventType) {
    this.emit('event', { uri, eventType: eventType || (data == null ? 'Delete' : 'Update'), data: data == null ? null : JSON.parse(JSON.stringify(data)) });
  }

  _setPhase(p) { this.st.phase = p; this._emit('/lol-gameflow/v1/gameflow-phase', p); }
  _pushLobby() { this._emit('/lol-lobby/v2/lobby', this.st.lobby); }
  _pushSearch() { this._emit('/lol-matchmaking/v1/search', this.st.search); }
  _pushReady() { this._emit('/lol-matchmaking/v1/ready-check', this.st.readyCheck); }
  _pushGameflow() { this._emit('/lol-gameflow/v1/session', this.st.gameflow); }
  // ------------------------------------------------------------------ chat
  _chatReset(type) {
    this.chatSeq = this.chatSeq || 1;
    const id = `mock-${type}-${Date.now()}@sim.pvp.net`;
    if (this.chat) this._emit(`/lol-chat/v1/conversations/${encodeURIComponent(this.chat.id)}`, null);
    this.chat = { id, type, messages: [] };
    this._emit(`/lol-chat/v1/conversations/${encodeURIComponent(id)}`, { id, type });
  }
  _chatPush(m) {
    if (!this.chat) return;
    const msg = { id: `m${this.chatSeq++}`, timestamp: new Date().toISOString(), ...m };
    this.chat.messages.push(msg);
    this._emit(`/lol-chat/v1/conversations/${encodeURIComponent(this.chat.id)}/messages/${msg.id}`, msg, 'Create');
  }
  _chatSystem(body) { this._chatPush({ body, type: 'system', fromPuuid: '' }); }
  _chatSay(puuid, name, body) { this._chatPush({ body, type: 'groupchat', fromPuuid: puuid, fromSummonerName: name }); }

  _pushSession() {
    const s = this.st.session;
    if (s) s.timer.adjustedTimeLeftInPhase = Math.max(0, this.deadline - Date.now()), s.timer.internalNowInEpochMs = Date.now();
    this._emit('/lol-champ-select/v1/session', s);
  }

  // ------------------------------------------------------------------ lobby / queue
  _createLobby(queueId) {
    const q = QUEUES[queueId] || QUEUES[420];
    const me = {
      puuid: this.summoner.puuid, summonerId: 1, gameName: this.summoner.gameName, tagLine: this.summoner.tagLine,
      summonerIconId: this.summoner.profileIconId, summonerLevel: this.summoner.summonerLevel, isLeader: true,
      firstPositionPreference: q.draft ? 'MIDDLE' : 'UNSELECTED', secondPositionPreference: q.draft ? 'JUNGLE' : 'UNSELECTED',
    };
    this.st.lobby = {
      gameConfig: { queueId: Number(queueId), gameMode: q.gameMode, showPositionSelector: q.draft, isCustom: false, maxLobbySize: 5 },
      localMember: me, members: [me], canStartActivity: true,
    };
    // party members join within a few seconds (for lobby banners and chat)
    const friends = [
      { puuid: 'mock-f1', gameName: 'Kayra', tagLine: 'EUW', summonerIconId: 4568, summonerLevel: 241, firstPositionPreference: 'UTILITY', secondPositionPreference: 'BOTTOM' },
      { puuid: 'mock-f2', gameName: 'NightOwl', tagLine: 'EUW', summonerIconId: 6012, summonerLevel: 87, firstPositionPreference: 'TOP', secondPositionPreference: 'FILL' },
    ];
    this._chatReset('lobby');
    friends.forEach((f, i) => this._after(1500 + i * 2500, () => {
      if (!this.st.lobby || this.st.lobby.members.some((x) => x.puuid === f.puuid)) return;
      const fm = { ...f, summonerId: 100 + i, isLeader: false, isBot: false };
      if (!q.draft) { fm.firstPositionPreference = 'UNSELECTED'; fm.secondPositionPreference = 'UNSELECTED'; }
      this.st.lobby.members.push(fm);
      this._pushLobby();
      this._chatSystem(`${f.gameName} joined the lobby.`);
      if (i === 0) this._after(1800, () => this._chatSay('mock-f1', 'Kayra', 'hi, I can play support'));
    }));
    this.st.gameflow = { gameData: { queue: { id: Number(queueId), description: q.description, gameMode: q.gameMode }, playerChampionSelections: [] }, map: { name: q.gameMode === 'ARAM' ? 'Howling Abyss' : "Summoner's Rift" } };
    this._pushLobby();
    this._pushGameflow();
    this._setPhase('Lobby');
  }

  _startSearch() {
    if (!this.st.lobby || this.st.phase !== 'Lobby') return false;
    this._clear();
    this.st.search = { searchState: 'Searching', timeInQueue: 0, estimatedQueueTime: 94.6, isCurrentlyInQueue: true, errors: [], lowPriorityData: { penaltyTime: 0, penaltyTimeRemaining: 0 } };
    this._setPhase('Matchmaking');
    this._pushSearch();
    this._every(1000, () => { this.st.search.timeInQueue += 1; this._pushSearch(); });
    this._after(T.matchAfter + rnd(0, 3000), () => this._startReadyCheck());
    return true;
  }

  _cancelSearch() {
    this._clear();
    this.st.search = null; this.st.readyCheck = null;
    this._pushSearch(); this._pushReady();
    this._setPhase('Lobby');
  }

  _startReadyCheck() {
    this._clear();
    this.st.search.searchState = 'Found';
    this._pushSearch();
    this.st.readyCheck = { state: 'InProgress', playerResponse: 'None', timer: 0, declinerIds: [], dodgeWarning: 'None', suppressUx: false };
    this._setPhase('ReadyCheck');
    this._pushReady();
    this._every(1000, () => {
      const rc = this.st.readyCheck;
      if (!rc) return;
      rc.timer = Math.min(T.readyCheck, rc.timer + 1);
      this._pushReady();
      if (rc.timer >= T.readyCheck && rc.state === 'InProgress') {
        if (rc.playerResponse === 'Accepted') this._everyoneReady();
        else { console.log('  Simulation: match not accepted, back to the lobby'); this._cancelSearch(); }
      }
    });
  }

  _accept() {
    const rc = this.st.readyCheck;
    if (!rc || rc.state !== 'InProgress') return false;
    rc.playerResponse = 'Accepted';
    this._pushReady();
    this._after(rnd(1500, 3500), () => this._everyoneReady());
    return true;
  }

  _decline() {
    const rc = this.st.readyCheck;
    if (!rc || rc.state !== 'InProgress') return false;
    rc.playerResponse = 'Declined';
    this._pushReady();
    this._after(800, () => this._cancelSearch());
    return true;
  }

  _everyoneReady() {
    if (!this.st.readyCheck || this.st.readyCheck.state !== 'InProgress') return;
    this._clear();
    this.st.readyCheck.state = 'EveryoneReady';
    this._pushReady();
    this._after(1200, () => {
      this.st.readyCheck = null; this.st.search = null;
      this._pushReady(); this._pushSearch();
      this._startChampSelect();
    });
  }

  // ------------------------------------------------------------------ champ select
  _startChampSelect() {
    const queueId = this.st.lobby ? this.st.lobby.gameConfig.queueId : 420;
    const draft = (QUEUES[queueId] || QUEUES[420]).draft;
    const local = process.env.MOCK_CELL ? Number(process.env.MOCK_CELL) : Math.floor(Math.random() * 5);
    const names = [...BOT_NAMES].sort(() => Math.random() - 0.5);
    const myTeam = POSITIONS.map((pos, i) => ({
      cellId: i, championId: 0, championPickIntent: 0, assignedPosition: draft ? pos : '',
      summonerId: i === local ? 1 : 1000 + i, puuid: i === local ? this.summoner.puuid : `ally-${i}`,
      gameName: i === local ? this.summoner.gameName : names[i], tagLine: i === local ? this.summoner.tagLine : 'TR1',
      team: 1, spell1Id: 4, spell2Id: pos === 'jungle' ? 11 : pos === 'utility' ? 3 : 14, selectedSkinId: 0,
      nameVisibilityType: 'VISIBLE', entitledFeatureType: 'NONE',
    }));
    const theirTeam = draft ? POSITIONS.map((_, i) => ({
      cellId: 5 + i, championId: 0, championPickIntent: 0, assignedPosition: '', summonerId: 0, puuid: '',
      gameName: '', tagLine: '', team: 2, spell1Id: 0, spell2Id: 0, selectedSkinId: 0, nameVisibilityType: 'HIDDEN',
    })) : [];

    let id = 1;
    const act = (cell, type) => ({ id: id++, actorCellId: cell, championId: 0, completed: false, isAllyAction: cell < 5, isInProgress: false, pickTurn: 0, type });
    let actions;
    if (draft) {
      actions = [
        [0, 1, 2, 3, 4, 5, 6, 7, 8, 9].map((c) => act(c, 'ban')),
        [act(-1, 'ten_bans_reveal')],
        [act(0, 'pick')], [act(5, 'pick'), act(6, 'pick')], [act(1, 'pick'), act(2, 'pick')],
        [act(7, 'pick'), act(8, 'pick')], [act(3, 'pick'), act(4, 'pick')], [act(9, 'pick')],
      ];
      actions[1][0].isAllyAction = false;
    } else {
      actions = [[0, 1, 2, 3, 4].map((c) => act(c, 'pick'))];
    }
    const offers = () => [0, 1, 2, 3, 4].filter((c) => c !== local).map((c) => ({ id: 100 + c, cellId: c, state: 'INVALID' }));

    this.hidden = {}; // enemy bans stay hidden until revealed
    this.st.session = {
      gameId: 7000000000 + Math.floor(Math.random() * 1e6), localPlayerCellId: local, isSpectating: false,
      myTeam, theirTeam, actions,
      bans: { myTeamBans: [], theirTeamBans: [], numBans: draft ? 10 : 0 },
      timer: { phase: 'PLANNING', adjustedTimeLeftInPhase: 0, totalTimeInPhase: 0, internalNowInEpochMs: Date.now(), isInfinite: false },
      trades: offers(), pickOrderSwaps: offers().map((o) => ({ ...o, id: 200 + o.cellId })),
      positionSwaps: offers().map((o) => ({ ...o, id: 300 + o.cellId })),
      benchEnabled: false, benchChampions: [], allowRerolling: false, rerollsRemaining: 0,
      hasSimultaneousBans: true, hasSimultaneousPicks: !draft, skipChampionSelect: false, allowBattleBoost: false,
      chatDetails: { multiUserChatId: 'mock-chat' },
    };
    this.draft = draft;
    this.groupIndex = -1;
    this._setPhase('ChampSelect');
    this._chatReset('championSelect');
    this._after(4000, () => this._chatSystem('You joined the champ select chat.'));
    this._after(9000, () => this._chatSay('mock-f1', 'Kayra', 'I am taking support, what do you play?'));
    if (draft) this._beginPlanning();
    else this._nextGroup();
  }

  get s() { return this.st.session; }
  _local() { return this.s.localPlayerCellId; }
  _member(cell) { return [...this.s.myTeam, ...this.s.theirTeam].find((m) => m.cellId === cell); }
  _allActions() { return this.s.actions.flat(); }

  _setTimer(phase, ms) {
    this.deadline = Date.now() + ms;
    this.s.timer = { phase, adjustedTimeLeftInPhase: ms, totalTimeInPhase: ms, internalNowInEpochMs: Date.now(), isInfinite: false };
    if (this.phaseTimer) clearTimeout(this.phaseTimer);
    this.phaseTimer = this._after(ms, () => this._onTimeout(), true);
  }

  _unavailable(exceptCell) {
    const out = new Set([...this.s.bans.myTeamBans, ...this.s.bans.theirTeamBans]);
    for (const a of this._allActions()) {
      if (a.type === 'ban' && a.completed && a.championId) out.add(a.championId);
      if (this.hidden[a.id]) out.add(this.hidden[a.id]);
      if (a.type === 'pick' && a.championId && a.actorCellId !== exceptCell && (a.completed || a.isAllyAction)) out.add(a.championId);
    }
    return out;
  }

  _randomChamp(cell) {
    const bad = this._unavailable(cell);
    const local = this.s.myTeam.find((m) => m.cellId === this._local());
    if (local) { bad.add(local.championId); bad.add(local.championPickIntent); }
    const pool = this.champs.filter((c) => !bad.has(c.id));
    return pick(pool).id;
  }

  _beginPlanning() {
    this._setTimer('PLANNING', T.planning);
    this._updateOffers();
    for (const m of this.s.myTeam) {
      if (m.cellId === this._local()) continue;
      this._after(rnd(1000, 7000), () => { m.championPickIntent = this._randomChamp(m.cellId); this._pushSession(); }, true);
    }
    // a teammate asks for a role swap
    this._after(3500, () => this._incoming('positionSwaps', 7000), true);
    this._pushSession();
  }

  _nextGroup() {
    this.groupIndex += 1;
    const group = this.s.actions[this.groupIndex];
    if (!group) return this._beginFinalization();
    if (group[0].type === 'ten_bans_reveal') {
      group[0].completed = true;
      for (const a of this.s.actions[0]) {
        if (this.hidden[a.id]) { a.championId = this.hidden[a.id]; delete this.hidden[a.id]; }
      }
      this.s.bans.theirTeamBans = this.s.actions[0].filter((a) => !a.isAllyAction && a.championId).map((a) => a.championId);
      this.s.bans.myTeamBans = this.s.actions[0].filter((a) => a.isAllyAction && a.championId).map((a) => a.championId);
      return this._nextGroup();
    }
    const isBan = group[0].type === 'ban';
    this._setTimer('BAN_PICK', isBan ? T.ban : T.pick);
    for (const a of group) {
      a.isInProgress = true;
      const m = this._member(a.actorCellId);
      if (a.actorCellId === this._local()) {
        // the intent set during planning is hovered automatically
        if (!isBan && m && m.championPickIntent && !this._unavailable(a.actorCellId).has(m.championPickIntent)) {
          a.championId = m.championPickIntent; m.championId = m.championPickIntent;
        }
        continue;
      }
      this._scheduleBot(a, isBan);
    }
    this._updateOffers();
    if (!isBan && this.groupIndex >= 4) this._after(2500, () => this._incoming('pickOrderSwaps', 6000), true);
    this._pushSession();
  }

  _scheduleBot(a, isBan) {
    const m = this._member(a.actorCellId);
    const hoverAt = rnd(1200, 4000);
    this._after(hoverAt, () => {
      if (a.completed || !a.isInProgress) return;
      let champ = !isBan && m.championPickIntent && !this._unavailable(a.actorCellId).has(m.championPickIntent)
        ? m.championPickIntent : this._randomChamp(a.actorCellId);
      if (a.isAllyAction) { a.championId = champ; if (!isBan) m.championId = champ; }
      else a._intent = champ;
      this._pushSession();
      this._after(rnd(1500, 4500), () => {
        if (a.completed || !a.isInProgress) return;
        if (this._unavailable(a.actorCellId).has(champ)) champ = this._randomChamp(a.actorCellId);
        this._complete(a, champ);
      }, true);
    }, true);
  }

  _complete(a, champ) {
    a.isInProgress = false;
    a.completed = true;
    if (a.type === 'ban' && !a.isAllyAction) { this.hidden[a.id] = champ; a.championId = 0; }
    else a.championId = champ;
    if (a.type === 'pick') {
      const m = this._member(a.actorCellId);
      if (m) m.championId = champ;
    }
    if (a.type === 'ban' && a.isAllyAction && champ) this.s.bans.myTeamBans.push(champ);
    this._updateOffers();
    this._pushSession();
    const group = this.s.actions[this.groupIndex];
    if (group && group.every((x) => x.completed)) {
      if (this.phaseTimer) clearTimeout(this.phaseTimer);
      this._after(700, () => this._nextGroup(), true);
    }
  }

  _onTimeout() {
    const phase = this.s.timer.phase;
    if (phase === 'PLANNING') return this._nextGroup();
    if (phase === 'FINALIZATION') return this._startGame();
    const group = this.s.actions[this.groupIndex] || [];
    for (const a of group) {
      if (a.completed) continue;
      if (a.type === 'pick' && a.actorCellId === this._local()) {
        console.log('  Simulation: champ select timer ran out (dodge)');
        return this._dodge();
      }
      this._complete(a, a.type === 'ban' ? (a.championId || 0) : this._randomChamp(a.actorCellId));
    }
  }

  _dodge() {
    this._clear(true);
    this.st.session = null;
    this._emit('/lol-champ-select/v1/session', null);
    this._setPhase('Lobby');
  }

  _beginFinalization() {
    this._setTimer('FINALIZATION', T.finalization);
    this._updateOffers();
    this._after(5000, () => this._incoming('trades', 9000), true);
    this._pushSession();
  }

  _startGame() {
    this.s.timer.phase = 'GAME_STARTING';
    this._pushSession();
    this._clear(true);
    const selections = this.s.myTeam.map((m) => ({ championId: m.championId, puuid: m.puuid }));
    this._lastTeams = { my: this.s.myTeam.map((m) => ({ ...m })), their: this.s.theirTeam.map((m) => ({ ...m })) };
    this._after(2500, () => {
      this.st.session = null;
      this._emit('/lol-champ-select/v1/session', null);
      this.st.gameflow.gameData.playerChampionSelections = selections;
      this._pushGameflow();
      this._setPhase('GameStart');
      this._after(3000, () => { this._beginLive(); this._setPhase('InProgress'); });
      this._after(3000 + T.inGame, () => {
        this._finishGame();
        this._setPhase('WaitingForStats');
        this._after(3000, () => {
          this._setPhase('EndOfGame');
          this._chatReset('postGame');
          this._after(2000, () => this._chatSay('mock-f1', 'Kayra', 'gg wp'));
          this._after(40000, () => { if (this.st.phase === 'EndOfGame') this._createLobby(this.st.lobby.gameConfig.queueId); });
        });
      });
    });
  }

  // ------------------------------------------------------------------ in game (Live Client Data imitation)
  _beginLive() {
    const s = this.st.session || this._lastSession;
    const ours = (this._lastTeams && this._lastTeams.my) || [];
    const theirs = (this._lastTeams && this._lastTeams.their) || [];
    const alias = (id) => { const c = this.champs.find((x) => x.id === id); return c ? (c.alias || c.name.replace(/[^A-Za-z]/g, '')) : 'Annie'; };
    const nameOf = (id) => { const c = this.champs.find((x) => x.id === id); return c ? c.name : 'Annie'; };
    const spells = [['SummonerFlash', 'SummonerTeleport'], ['SummonerFlash', 'SummonerSmite'], ['SummonerFlash', 'SummonerDot'], ['SummonerFlash', 'SummonerHeal'], ['SummonerFlash', 'SummonerExhaust']];
    const pos = ['TOP', 'JUNGLE', 'MIDDLE', 'BOTTOM', 'UTILITY'];
    const mk = (m, i, team) => ({ name: team === 100 ? (m.gameName || this.summoner.gameName) : BOT_NAMES[i % BOT_NAMES.length], champ: m.championId || this._randomFree(), team, i,
      me: m.puuid === this.summoner.puuid, spells: spells[i], pos: pos[i] });
    const enemyChamps = theirs.length ? theirs.map((m) => ({ championId: m.championId })) : [0, 1, 2, 3, 4].map(() => ({ championId: 0 }));
    this.live = { start: Date.now() - 6 * 60000, players: [...ours.map((m, i) => mk(m, i, 100)), ...enemyChamps.map((m, i) => mk(m, i, 200))].map((p) => ({ ...p, alias: alias(p.champ), cn: nameOf(p.champ) })) };
    void s;
  }

  _randomFree() { return pick(this.champs).id; }

  liveData() {
    const L = this.live;
    if (!L || this.st.phase !== 'InProgress') return null;
    const t = (Date.now() - L.start) / 1000;
    const items = [[3078, 3071, 3047, 6333, 3053], [6692, 3071, 3111, 3814], [6655, 3089, 3020, 4645, 3135], [6672, 3031, 3006, 3094], [3190, 3107, 3117, 3860]];
    const seed = (i, k) => Math.abs(Math.sin(i * 12.9898 + k * 78.233)) % 1;
    const allPlayers = L.players.map((p, idx) => {
      const lv = Math.min(18, Math.floor(3 + t / 75 + seed(idx, 1) * 2));
      const own = items[idx % 5].slice(0, Math.min(items[idx % 5].length, 1 + Math.floor(t / 240)));
      return {
        riotId: `${p.name}#TR1`, riotIdGameName: p.name, summonerName: `${p.name}#TR1`, championName: p.cn, rawChampionName: `game_character_displayname_${p.alias}`,
        team: p.team === 100 ? 'ORDER' : 'CHAOS', level: lv, position: p.pos, isBot: false, isDead: seed(idx, Math.floor(t / 20)) > 0.86, respawnTimer: 12.4,
        scores: { kills: Math.floor(seed(idx, 2) * t / 90), deaths: Math.floor(seed(idx, 3) * t / 120), assists: Math.floor(seed(idx, 4) * t / 60), creepScore: Math.floor((p.pos === 'UTILITY' ? 1.2 : p.pos === 'JUNGLE' ? 5.5 : 7) * t / 60), wardScore: t / 60 * (p.pos === 'UTILITY' ? 1.6 : 0.5) },
        items: [...own.map((id, slot) => ({ itemID: id, slot })), { itemID: p.pos === 'UTILITY' ? 3364 : 3340, slot: 6 }],
        summonerSpells: { summonerSpellOne: { rawDisplayName: `GeneratedTip_SummonerSpell_${p.spells[0]}_DisplayName` }, summonerSpellTwo: { rawDisplayName: `GeneratedTip_SummonerSpell_${p.spells[1]}_DisplayName` } },
      };
    });
    const me = allPlayers[L.players.findIndex((p) => p.me)] || allPlayers[0];
    const ev = [{ EventName: 'GameStart', EventTime: 0 }];
    if (t > 5 * 60 + 40) ev.push({ EventName: 'DragonKill', EventTime: 5 * 60 + 40, KillerName: allPlayers[1].riotIdGameName, DragonType: 'Fire', Stolen: 'False' });
    if (t > 7 * 60 + 10) ev.push({ EventName: 'TurretKilled', EventTime: 7 * 60 + 10, KillerName: allPlayers[7].riotIdGameName });
    return { activePlayer: { riotId: me.riotId, summonerName: me.summonerName, currentGold: 300 + (t * 7) % 1500 }, allPlayers, events: { Events: ev }, gameData: { gameMode: 'CLASSIC', gameTime: t, mapNumber: 11 } };
  }

  _finishGame() {
    const L = this.live;
    this.live = null;
    const win = Math.random() < 0.55;
    const qid = this.st.lobby ? this.st.lobby.gameConfig.queueId : 420;
    const me = L && L.players.find((p) => p.me);
    const champ = me ? me.champ : 1;
    const gameId = 8000000000 + Math.floor(Math.random() * 1e6);
    const stats = { CHAMPIONS_KILLED: Math.floor(rnd(2, 12)), NUM_DEATHS: Math.floor(rnd(1, 8)), ASSISTS: Math.floor(rnd(3, 15)), MINIONS_KILLED: Math.floor(rnd(120, 220)), NEUTRAL_MINIONS_KILLED: Math.floor(rnd(0, 20)) };
    this.eog = { gameId, queueId: qid, gameMode: 'CLASSIC', gameLength: Math.floor(rnd(1500, 2100)), gameEndedInEarlySurrender: false,
      localPlayer: { puuid: this.summoner.puuid, summonerId: 1, championId: champ, stats },
      teams: [{ teamId: 100, isWinningTeam: win, players: [{ puuid: this.summoner.puuid }] }, { teamId: 200, isWinningTeam: !win, players: [] }] };
    this.matches = this.matches || [];
    this.matches.unshift({ gameId, queueId: qid, gameCreation: Date.now() - 1800000, gameDuration: this.eog.gameLength, gameMode: 'CLASSIC', participants: [{ championId: champ, stats: { win, kills: stats.CHAMPIONS_KILLED, deaths: stats.NUM_DEATHS, assists: stats.ASSISTS } }] });
    const qt = qid === 440 ? 'RANKED_FLEX_SR' : qid === 420 ? 'RANKED_SOLO_5x5' : null;
    if (qt) {
      const q = this._rankedQ(qt);
      setTimeout(() => { q.leaguePoints = Math.max(0, q.leaguePoints + (win ? 21 : -18)); if (win) q.wins++; else q.losses++; }, 4000);
    }
  }

  /** Fake but consistent full match (10 players); seeded from gameId */
  _fullGame(gameId, queueId, myChamp, win, created, myStats) {
    let seed = gameId * 9301 + 49297;
    const rnd = (a, b) => { seed = (seed * 9301 + 49297) % 233280; return a + Math.floor((seed / 233280) * (b - a + 1)); };
    const aram = queueId === 450 || queueId === 2400;
    const champs = [64, 238, 103, 157, 21, 222, 412, 86, 555, 99, 122, 145, 117, 266, 25, 875, 89, 711, 202, 54].filter((c) => c !== myChamp);
    const items = [3031, 3006, 6672, 3036, 3094, 3071, 3153, 3047, 6653, 3157, 3089, 3020, 6692, 3814, 3142, 3111, 6610, 3053, 3065, 3742];
    const names = ['Shadowstep', 'MidOrFeed', 'Northwind', 'JungleKing', 'BaronHunter', 'WardMaster', 'LostElf', 'Kayra', 'NightOwl'];
    const dur = aram ? rnd(900, 1400) : rnd(1500, 2300);
    const keystones = [8005, 8010, 8112, 8128, 8214, 8229, 8437, 8439, 8351, 9923];
    const parts = []; const ids = [];
    for (let i = 0; i < 10; i++) {
      const me = i === 0;
      const team = i < 5 ? 100 : 200;
      const won = (team === 100) === win;
      const k = me && myStats ? myStats.kills : rnd(0, won ? 14 : 9), d = me && myStats ? myStats.deaths : rnd(1, won ? 7 : 11), a = me && myStats ? myStats.assists : rnd(2, aram ? 30 : 18);
      const st = { win: won, kills: k, deaths: d, assists: a, champLevel: aram ? 18 : rnd(12, 18), goldEarned: rnd(8000, 16000),
        totalMinionsKilled: aram ? rnd(30, 70) : (i % 5 === 1 ? rnd(20, 50) : (i % 5 === 4 ? rnd(15, 40) : rnd(150, 260))), neutralMinionsKilled: i % 5 === 1 ? rnd(120, 190) : rnd(0, 12),
        totalDamageDealtToChampions: rnd(9000, 42000), visionScore: rnd(8, 60), perk0: keystones[rnd(0, keystones.length - 1)], perkSubStyle: [8000, 8100, 8200, 8300, 8400][rnd(0, 4)],
        gameEndedInEarlySurrender: false };
      for (let s2 = 0; s2 < 6; s2++) st['item' + s2] = rnd(0, 7) === 0 ? 0 : items[rnd(0, items.length - 1)];
      st.item6 = aram ? 2052 : [3340, 3364, 3363][rnd(0, 2)];
      parts.push({ participantId: i + 1, teamId: team, championId: me ? myChamp : champs[(i * 3 + gameId) % champs.length], spell1Id: aram ? 32 : [11, 14, 12, 3, 7][i % 5], spell2Id: 4, stats: st });
      ids.push({ participantId: i + 1, player: me ? { gameName: this.summoner.gameName, tagLine: this.summoner.tagLine, puuid: this.summoner.puuid, profileIcon: this.summoner.profileIconId }
        : { gameName: names[(i + gameId) % names.length], tagLine: 'EUW', puuid: 'mock-p' + i, profileIcon: 4568 + i } });
    }
    const team = (tid) => { const w = (tid === 100) === win; return { teamId: tid, win: w ? 'Win' : 'Fail', towerKills: w ? rnd(6, 11) : rnd(0, 5), inhibitorKills: w ? rnd(1, 3) : rnd(0, 1),
      dragonKills: aram ? 0 : (w ? rnd(2, 4) : rnd(0, 2)), baronKills: aram ? 0 : (w ? rnd(0, 2) : rnd(0, 1)), riftHeraldKills: 0, hordeKills: aram ? 0 : rnd(0, 3), bans: [] }; };
    return { gameId, queueId, mapId: aram ? 12 : 11, gameMode: aram ? 'ARAM' : 'CLASSIC', gameType: 'MATCHED_GAME', gameCreation: created, gameDuration: dur, gameVersion: '16.24.1',
      participants: parts, participantIdentities: ids, teams: [team(100), team(200)], _me: 1 };
  }

  _rankedQ(qt) {
    this.ranked = this.ranked || [
      { queueType: 'RANKED_SOLO_5x5', tier: 'GOLD', division: 'II', leaguePoints: 47, wins: 31, losses: 28 },
      { queueType: 'RANKED_FLEX_SR', tier: 'PLATINUM', division: 'IV', leaguePoints: 12, wins: 14, losses: 11 },
    ];
    return this.ranked.find((q) => q.queueType === qt);
  }

  // ------------------------------------------------------------------ swaps
  _updateOffers() {
    const s = this.s;
    if (!s) return;
    const local = this._local();
    const phase = s.timer.phase;
    const pickAction = (cell) => this._allActions().find((a) => a.type === 'pick' && a.actorCellId === cell);
    const myPick = pickAction(local);
    for (const o of s.positionSwaps) {
      if (['SENT', 'RECEIVED'].includes(o.state)) continue;
      o.state = this.draft && phase === 'PLANNING' ? 'AVAILABLE' : 'INVALID';
    }
    for (const o of s.pickOrderSwaps) {
      if (['SENT', 'RECEIVED'].includes(o.state)) continue;
      const theirs = pickAction(o.cellId);
      o.state = this.draft && phase === 'BAN_PICK' && myPick && theirs && !myPick.completed && !theirs.completed
        && !myPick.isInProgress && !theirs.isInProgress ? 'AVAILABLE' : 'INVALID';
    }
    for (const o of s.trades) {
      if (['SENT', 'RECEIVED'].includes(o.state)) continue;
      const theirs = this._member(o.cellId);
      const mine = this._member(local);
      o.state = phase === 'FINALIZATION' && theirs.championId && mine.championId
        && this.owned.has(theirs.championId) ? 'AVAILABLE' : 'INVALID';
    }
  }

  _applySwap(kind, cell) {
    const local = this._local();
    const me = this._member(local);
    const other = this._member(cell);
    if (kind === 'trades') {
      [me.championId, other.championId] = [other.championId, me.championId];
      for (const a of this._allActions()) {
        if (a.type !== 'pick') continue;
        if (a.actorCellId === local) a.championId = me.championId;
        else if (a.actorCellId === cell) a.championId = other.championId;
      }
    } else if (kind === 'pickOrderSwaps') {
      for (const a of this._allActions()) {
        if (a.type !== 'pick') continue;
        if (a.actorCellId === local) a.actorCellId = cell;
        else if (a.actorCellId === cell) a.actorCellId = local;
      }
    } else if (kind === 'positionSwaps') {
      [me.assignedPosition, other.assignedPosition] = [other.assignedPosition, me.assignedPosition];
    }
  }

  _incoming(kind, ttl) {
    if (!this.s) return;
    const avail = this.s[kind].filter((o) => o.state === 'AVAILABLE');
    if (!avail.length) return;
    const o = pick(avail);
    o.state = 'RECEIVED';
    this._pushSession();
    this._after(ttl, () => {
      if (o.state === 'RECEIVED') { o.state = 'AVAILABLE'; this._updateOffers(); this._pushSession(); }
    }, true);
  }

  _swapAction(kind, id, verb) {
    if (!this.s) return 404;
    const o = this.s[kind].find((x) => x.id === id);
    if (!o) return 404;
    if (verb === 'request') {
      if (o.state !== 'AVAILABLE') return 400;
      o.state = 'SENT';
      this._after(rnd(1500, 3500), () => {
        if (o.state !== 'SENT') return;
        if (Math.random() < 0.8) this._applySwap(kind, o.cellId);
        o.state = 'AVAILABLE';
        this._updateOffers();
        this._pushSession();
      }, true);
    } else if (verb === 'accept') {
      if (o.state !== 'RECEIVED') return 400;
      this._applySwap(kind, o.cellId);
      o.state = 'AVAILABLE';
      this._updateOffers();
    } else if (verb === 'decline' || verb === 'cancel') {
      o.state = 'AVAILABLE';
      this._updateOffers();
    }
    this._pushSession();
    return 204;
  }

  // ------------------------------------------------------------------ HTTP imitation
  _res(status, data) {
    const body = data === undefined ? Buffer.alloc(0) : Buffer.from(JSON.stringify(data));
    return { status, headers: { 'content-type': 'application/json' }, body };
  }

  async request(method, path, rawBody) {
    let body = null;
    try { body = rawBody && rawBody.length ? JSON.parse(rawBody.toString()) : null; } catch (_) { /* */ }
    const p = path.split('?')[0];
    const M = (m, re) => method === m && re.exec(p);
    let m;
    const st = this.st;
    const notFound = () => this._res(404, { errorCode: 'RPC_ERROR', httpStatus: 404, message: 'Not found' });

    if (M('GET', /^\/lol-summoner\/v1\/current-summoner$/)) return this._res(200, this.summoner);
    if (M('GET', /^\/lol-gameflow\/v1\/gameflow-phase$/)) return this._res(200, st.phase);
    if (M('GET', /^\/lol-gameflow\/v1\/session$/)) return st.gameflow ? this._res(200, st.gameflow) : notFound();
    if (M('GET', /^\/lol-lobby\/v2\/lobby$/)) return st.lobby ? this._res(200, st.lobby) : notFound();
    if (M('GET', /^\/lol-matchmaking\/v1\/search$/)) return st.search ? this._res(200, st.search) : notFound();
    if (M('GET', /^\/lol-matchmaking\/v1\/ready-check$/)) return st.readyCheck ? this._res(200, st.readyCheck) : notFound();
    if (M('GET', /^\/lol-champ-select\/v1\/session$/)) {
      if (!this.s) return notFound();
      this.s.timer.adjustedTimeLeftInPhase = Math.max(0, this.deadline - Date.now());
      return this._res(200, this.s);
    }

    if (M('POST', /^\/lol-lobby\/v2\/lobby$/)) {
      if (['Matchmaking', 'ReadyCheck', 'ChampSelect', 'InProgress', 'GameStart'].includes(st.phase)) return this._res(400, { message: 'Lobby cannot be changed now' });
      this._createLobby((body && body.queueId) || 420);
      return this._res(200, st.lobby);
    }
    if (M('DELETE', /^\/lol-lobby\/v2\/lobby$/)) {
      this._clear();
      st.lobby = null; this._pushLobby(); this._setPhase('None');
      return this._res(204);
    }
    if (M('POST', /^\/lol-lobby\/v2\/lobby\/matchmaking\/search$/)) return this._startSearch() ? this._res(204) : this._res(400, { message: 'Not in a lobby' });
    if (M('DELETE', /^\/lol-lobby\/v2\/lobby\/matchmaking\/search$/)) { this._cancelSearch(); return this._res(204); }
    if (M('POST', /^\/lol-lobby\/v2\/play-again$/)) { this._createLobby(st.lobby ? st.lobby.gameConfig.queueId : 420); return this._res(204); }
    if (M('POST', /^\/lol-matchmaking\/v1\/ready-check\/accept$/)) return this._accept() ? this._res(204) : this._res(400, { message: 'No ready check' });
    if (M('POST', /^\/lol-matchmaking\/v1\/ready-check\/decline$/)) return this._decline() ? this._res(204) : this._res(400, { message: 'No ready check' });

    if (M('GET', /^\/lol-champ-select\/v1\/(pickable|bannable)-champion-ids$/)) {
      return this._res(200, p.includes('pickable') ? [...this.owned] : this.champs.map((c) => c.id));
    }

    if ((m = M('PATCH', /^\/lol-champ-select\/v1\/session\/actions\/(\d+)$/))) {
      if (!this.s) return notFound();
      const a = this._allActions().find((x) => x.id === Number(m[1]));
      if (!a || a.actorCellId !== this._local()) return this._res(400, { message: 'Not your action' });
      if (a.completed) return this._res(400, { message: 'Action already completed' });
      const champ = Number(body && body.championId) || 0;
      if (champ && this._unavailable(a.actorCellId).has(champ)) return this._res(400, { message: 'Champion not available' });
      if (a.type === 'pick' && champ && !this.owned.has(champ)) return this._res(400, { message: 'Champion not owned' });
      const me = this._member(this._local());
      if (this.s.timer.phase === 'PLANNING') {
        if (a.type !== 'pick') return this._res(400, { message: 'Only pick intent during planning' });
        me.championPickIntent = champ;
      } else if (!a.isInProgress) {
        // as in the real client: touching the pick action before your turn declares an intent
        if (a.type !== 'pick') return this._res(400, { message: 'Not your turn' });
        me.championPickIntent = champ; a.championId = champ;
      } else {
        a.championId = champ;
        if (a.type === 'pick') me.championId = champ;
        if (body && body.completed && champ) { this._complete(a, champ); return this._res(204); }
      }
      this._pushSession();
      return this._res(204);
    }
    if ((m = M('POST', /^\/lol-champ-select\/v1\/session\/actions\/(\d+)\/complete$/))) {
      if (!this.s) return notFound();
      const a = this._allActions().find((x) => x.id === Number(m[1]));
      if (!a || a.actorCellId !== this._local() || !a.isInProgress) return this._res(400, { message: 'Not your turn' });
      if (!a.championId) return this._res(400, { message: 'No champion selected' });
      this._complete(a, a.championId);
      return this._res(204);
    }
    if ((m = M('POST', /^\/lol-champ-select\/v1\/session\/(trades|champion-swaps|pick-order-swaps|position-swaps)\/(\d+)\/(request|accept|decline|cancel)$/))) {
      const kind = { trades: 'trades', 'champion-swaps': 'trades', 'pick-order-swaps': 'pickOrderSwaps', 'position-swaps': 'positionSwaps' }[m[1]];
      const code = this._swapAction(kind, Number(m[2]), m[3]);
      return code === 204 ? this._res(204) : this._res(code, { message: 'Swap not possible' });
    }
    if (M('PATCH', /^\/lol-champ-select\/v1\/session\/my-selection$/)) {
      if (!this.s) return notFound();
      const me = this._member(this._local());
      if (body) for (const k of ['spell1Id', 'spell2Id', 'selectedSkinId']) if (body[k] !== undefined) me[k] = body[k];
      this._pushSession();
      return this._res(204);
    }
    if (M('GET', /^\/lol-champ-select\/v1\/skin-carousel-skins$/)) {
      const me = this.s && this._member(this._local());
      if (!me || !me.championId) return this._res(200, []);
      const c = me.championId;
      return this._res(200, [0, 1, 2, 3].map((n) => ({ id: c * 1000 + n, championId: c, name: n === 0 ? 'Default' : `Skin ${n}`, unlocked: n < 3, disabled: false, ownership: { owned: n < 3 } })));
    }
    // lobby role preference
    if (M('PUT', /^\/lol-lobby\/v2\/lobby\/members\/localMember\/position-preferences$/)) {
      if (!st.lobby) return notFound();
      st.lobby.localMember.firstPositionPreference = (body && body.firstPreference) || 'UNSELECTED';
      st.lobby.localMember.secondPositionPreference = (body && body.secondPreference) || 'UNSELECTED';
      this._pushLobby();
      return this._res(201);
    }
    // chat
    if (M('GET', /^\/lol-chat\/v1\/conversations$/)) return this._res(200, this.chat ? [{ id: this.chat.id, type: this.chat.type }] : []);
    if ((m = M('GET', /^\/lol-chat\/v1\/conversations\/([^/]+)\/messages$/))) {
      return this.chat && decodeURIComponent(m[1]) === this.chat.id ? this._res(200, this.chat.messages) : notFound();
    }
    if ((m = M('POST', /^\/lol-chat\/v1\/conversations\/([^/]+)\/messages$/))) {
      if (!this.chat || decodeURIComponent(m[1]) !== this.chat.id) return notFound();
      this._chatSay(this.summoner.puuid, this.summoner.gameName, String((body && body.body) || ''));
      if (Math.random() < 0.6) this._after(1500 + rnd(0, 1500), () => this._chatSay('mock-f1', 'Kayra', pick(['ok', 'sure 👍', "let's go", 'gg'])));
      return this._res(200, this.chat.messages[this.chat.messages.length - 1]);
    }
    if (M('GET', /^\/lol-game-data\/assets\/v1\/items\.json$/)) {
      try {
        if (!this.items) { const { fetchUrl, CDRAGON } = require('./server'); this.items = JSON.parse((await fetchUrl(CDRAGON + '/v1/items.json')).toString()); }
        return this._res(200, this.items);
      } catch (_) { return this._res(503, { message: 'Could not load item data' }); }
    }
    // game data: spells
    if (M('GET', /^\/lol-settings\/v2\/account\/LCUPreferences\/lol-champ-select$/)) {
      return this._res(200, { data: { championFilterPreferenceKey: 'favorite', favorites: { top: [86, 122, 157], jungle: [64, 59, 121], middle: [103, 157, 238], bottom: [222, 51, 145], utility: [412, 117, 89] } }, schemaVersion: 0 });
    }
    if (M('GET', /^\/lol-game-data\/assets\/v1\/summoner-spells\.json$/)) {
      try {
        if (!this.spells) { const { fetchUrl, CDRAGON } = require('./server'); this.spells = JSON.parse((await fetchUrl(CDRAGON + '/v1/summoner-spells.json')).toString()); }
        return this._res(200, this.spells);
      } catch (_) { return this._res(503, { message: 'Could not load spell data' }); }
    }
    if ((m = M('GET', /^\/lol-regalia\/v2\/summoners\/(\d+)\/regalia$/))) {
      const r = { 1: ['lastSeasonHighestRank', 'GOLD'], 100: ['lastSeasonHighestRank', 'EMERALD'], 101: ['blank', 'SILVER'] }[m[1]] || ['blank', 'UNRANKED'];
      return this._res(200, { bannerType: r[0], crestType: 'prestige', lastSeasonHighestRank: r[1], selectedPrestigeCrest: 5 });
    }
    if (M('GET', /^\/lol-end-of-game\/v1\/eog-stats-block$/)) return this.eog ? this._res(200, this.eog) : notFound();
    if (M('GET', /^\/lol-ranked\/v1\/current-ranked-stats$/)) { this._rankedQ('RANKED_SOLO_5x5'); return this._res(200, { queues: this.ranked }); }
    if (M('GET', /^\/lol-match-history\/v1\/products\/lol\/current-summoner\/matches$/)) {
      const base = [
        [1001, 420, 64, true], [1002, 420, 238, false], [1003, 450, 103, true], [1004, 440, 64, true], [1005, 400, 157, false], [1006, 2400, 21, true],
      ].map(([id, q, c, w], i) => this._fullGame(id, q, c, w, Date.now() - (i + 1) * 5400000));
      const games = [...(this.matches || []).map((g) => this._fullGame(g.gameId, g.queueId, g.participants[0].championId, g.participants[0].stats.win, g.gameCreation, g.participants[0].stats)), ...base]
        .map((g) => ({ ...g, participants: [g.participants.find((p) => p.participantId === g._me)], participantIdentities: undefined }));
      return this._res(200, { games: { games } });
    }
    if ((m = M('GET', /^\/lol-match-history\/v1\/games\/(\d+)$/))) {
      const id = Number(m[1]);
      const own = (this.matches || []).find((g) => g.gameId === id);
      const def = { 1001: [420, 64, true], 1002: [420, 238, false], 1003: [450, 103, true], 1004: [440, 64, true], 1005: [400, 157, false], 1006: [2400, 21, true] }[id];
      if (!own && !def) return notFound();
      const g = own ? this._fullGame(id, own.queueId, own.participants[0].championId, own.participants[0].stats.win, own.gameCreation, own.participants[0].stats) : this._fullGame(id, def[0], def[1], def[2], Date.now() - 5400000);
      return this._res(200, g);
    }
    // runes
    if (M('GET', /^\/lol-perks\/v1\/styles$/)) return this._res(200, this.styles);
    if (M('GET', /^\/lol-perks\/v1\/perks$/)) return this._res(200, this.perks);
    if (M('GET', /^\/lol-perks\/v1\/pages$/)) return this._res(200, this._pagesOut());
    if (M('GET', /^\/lol-perks\/v1\/inventory$/)) { const own = this.pages.filter((p) => p.isEditable).length; return this._res(200, { ownedPageCount: 5, canAddCustomPage: own < 5 }); }
    if (M('GET', /^\/lol-perks\/v1\/currentpage$/)) { const c = this._pagesOut().find((p) => p.current); return c ? this._res(200, c) : notFound(); }
    if (M('PUT', /^\/lol-perks\/v1\/currentpage$/)) {
      const id = Number(body);
      if (!this.pages.some((p) => p.id === id)) return this._res(404, { message: 'Sayfa yok' });
      this.currentPageId = id; return this._res(204);
    }
    if (M('POST', /^\/lol-perks\/v1\/pages$/)) {
      if (this.pages.filter((p) => p.isEditable).length >= 5) return this._res(400, { message: 'Rune page limit reached' });
      const p = { id: this.pageSeq++, name: body.name, primaryStyleId: body.primaryStyleId, subStyleId: body.subStyleId, selectedPerkIds: body.selectedPerkIds, isEditable: true, isDeletable: true, isValid: true };
      this.pages.push(p);
      if (body.current) this.currentPageId = p.id;
      return this._res(200, this._pagesOut().find((x) => x.id === p.id));
    }
    if ((m = M('PUT', /^\/lol-perks\/v1\/pages\/(\d+)$/))) {
      const p = this.pages.find((x) => x.id === Number(m[1]));
      if (!p || !p.isEditable) return this._res(400, { message: 'Not editable' });
      Object.assign(p, { name: body.name, primaryStyleId: body.primaryStyleId, subStyleId: body.subStyleId, selectedPerkIds: body.selectedPerkIds });
      if (body.current) this.currentPageId = p.id;
      return this._res(200, this._pagesOut().find((x) => x.id === p.id));
    }
    if ((m = M('DELETE', /^\/lol-perks\/v1\/pages\/(\d+)$/))) {
      this.pages = this.pages.filter((x) => x.id !== Number(m[1]) || !x.isDeletable);
      if (!this.pages.some((x) => x.id === this.currentPageId)) this.currentPageId = this.pages[0] ? this.pages[0].id : 0;
      return this._res(204);
    }
    if ((m = M('GET', /^\/lol-perks\/v1\/recommended-pages\/champion\/(\d+)\/position\/(\w+)\/map\/(\d+)$/))) {
      if (!this.styles.length) return this._res(200, []);
      const out = [8000, 8100, 8200, 8400, 8300].sort(() => Math.random() - 0.5).slice(0, 3).map((sid, i) => {
        const pg = this._buildPage(sid, true);
        return { primaryPerkStyleId: pg.primaryStyleId, secondaryPerkStyleId: pg.subStyleId, perks: pg.selectedPerkIds.map((id) => this.perks.find((p) => p.id === id) || { id }), summonerSpellIds: [4, m[2] === 'jungle' ? 11 : m[2] === 'utility' ? 3 : 14],
          position: m[2] === 'none' ? '' : m[2].toUpperCase(), isDefaultPosition: i === 0, isRecommendationOverride: false };
      });
      return this._res(200, out);
    }
    return notFound();
  }
}

module.exports = { MockLcu };
