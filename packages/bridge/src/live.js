// Live in-game data: Riot's official Live Client Data API (https://127.0.0.1:2999, read-only).
// Read every 2 s, only during a game and while a phone is connected; the phone gets a trimmed scoreboard.
'use strict';

const https = require('https');

const agent = new https.Agent({ rejectUnauthorized: false, keepAlive: true });

function getJson(url) {
  return new Promise((resolve) => {
    const req = https.get(url, { agent, timeout: 1500 }, (res) => {
      if (res.statusCode !== 200) { res.resume(); return resolve(null); }
      const chunks = [];
      res.on('data', (c) => chunks.push(c));
      res.on('end', () => { try { resolve(JSON.parse(Buffer.concat(chunks).toString())); } catch (_) { resolve(null); } });
    });
    req.on('error', () => resolve(null));
    req.on('timeout', () => { req.destroy(); resolve(null); });
  });
}

// "GeneratedTip_SummonerSpell_SummonerFlash_DisplayName" -> "SummonerFlash"
const spellKey = (s) => {
  const raw = (s && (s.rawDisplayName || '')) || '';
  const m = /SummonerSpell_(\w+?)_DisplayName/.exec(raw);
  return m ? m[1].replace(/^S\d+_/, '') : '';
};
// "game_character_displayname_MonkeyKing" -> "MonkeyKing"
const champKey = (p) => String(p.rawChampionName || '').replace(/^game_character_displayname_/, '') || p.championName || '';

function trim(d) {
  if (!d || !Array.isArray(d.allPlayers)) return null;
  const meName = d.activePlayer && (d.activePlayer.riotId || d.activePlayer.summonerName);
  const meP = d.allPlayers.find((p) => (p.riotId || p.summonerName) === meName);
  const players = d.allPlayers.map((p) => ({
    n: p.riotIdGameName || (p.riotId || p.summonerName || '').split('#')[0],
    c: champKey(p), cn: p.championName || '',
    team: p.team === 'CHAOS' ? 200 : 100,
    me: p === meP, bot: !!p.isBot,
    pos: p.position || '',
    lvl: p.level || 1,
    k: (p.scores && p.scores.kills) || 0, d: (p.scores && p.scores.deaths) || 0, a: (p.scores && p.scores.assists) || 0,
    cs: (p.scores && p.scores.creepScore) || 0, ward: Math.round((p.scores && p.scores.wardScore) || 0),
    items: (p.items || []).sort((x, y) => x.slot - y.slot).map((i) => ({ id: i.itemID, slot: i.slot })),
    s1: spellKey(p.summonerSpells && p.summonerSpells.summonerSpellOne),
    s2: spellKey(p.summonerSpells && p.summonerSpells.summonerSpellTwo),
    dead: !!p.isDead, respawn: Math.round(p.respawnTimer || 0),
  }));
  const events = ((d.events && d.events.Events) || [])
    .filter((e) => ['DragonKill', 'BaronKill', 'HeraldKill', 'GameStart', 'InhibKilled', 'InhibRespawned', 'TurretKilled', 'Ace', 'GameEnd', 'HordeKill', 'AtakhanKill'].includes(e.EventName))
    .map((e) => ({ n: e.EventName, t: Math.round(e.EventTime), k: e.KillerName || '', dt: e.DragonType || '', st: !!e.Stolen, r: e.Result || '' }));
  const gd = d.gameData || {};
  return {
    time: Math.round(gd.gameTime || 0), mode: gd.gameMode || '', map: gd.mapNumber || 0,
    myTeam: meP ? (meP.team === 'CHAOS' ? 200 : 100) : 100,
    gold: d.activePlayer ? Math.floor(d.activePlayer.currentGold || 0) : 0,
    players, events,
  };
}

class LiveGame {
  constructor(bridge) {
    this.b = bridge;
    this.timer = null;
    this.last = '';
  }

  wanted() {
    const ph = this.b.state.phase;
    const phones = this.b.clients.size + ((this.b.relay && this.b.relay.phones) || 0);
    return ph === 'InProgress' && phones > 0;
  }

  tick() {
    if (!this.wanted()) {
      if (this.b.state.live) { this.last = ''; this.b.setKey('live', null); }
      return;
    }
    if (this._busy) return;
    this._busy = true;
    const src = this.b.lcu.liveData ? this.b.lcu.liveData() : getJson('https://127.0.0.1:2999/liveclientdata/allgamedata');
    Promise.resolve(src).then((d) => {
      const v = trim(d);
      if (!v) return;
      const s = JSON.stringify(v);
      if (s !== this.last) { this.last = s; this.b.setKey('live', v); }
    }).finally(() => { this._busy = false; });
  }

  start() { if (!this.timer) this.timer = setInterval(() => this.tick(), 2000); }
}

module.exports = { LiveGame, trim };
