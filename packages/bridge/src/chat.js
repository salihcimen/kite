'use strict';
// Follows the lobby / champ select / post-game group chats. Private messages (type "chat") are left out on purpose.

const GROUP_TYPES = new Set(['customGame', 'championSelect', 'postGame', 'lobby', 'party', 'teamBuilder']);
const MAX_MESSAGES = 80;

// Phase → preferred chat types (in order)
const PREFER = {
  ChampSelect: ['championSelect'],
  EndOfGame: ['postGame'],
  PreEndOfGame: ['postGame'],
  WaitingForStats: ['postGame'],
  Lobby: ['lobby', 'customGame', 'party'],
  Matchmaking: ['lobby', 'customGame', 'party'],
  ReadyCheck: ['lobby', 'customGame', 'party'],
};

class ChatTracker {
  constructor(bridge) {
    this.bridge = bridge;
    this.convs = new Map(); // id -> { id, type, messages: [] }
    this._timer = null;
  }

  get lcu() { return this.bridge.lcu; }

  reset() { this.convs.clear(); this._publish(); }

  async refresh() {
    try {
      const r = await this.lcu.request('GET', '/lol-chat/v1/conversations');
      if (r.status !== 200) return;
      const list = JSON.parse(r.body.toString());
      const seen = new Set();
      for (const c of list) {
        if (!GROUP_TYPES.has(c.type)) continue;
        seen.add(c.id);
        if (!this.convs.has(c.id)) {
          this.convs.set(c.id, { id: c.id, type: c.type, messages: [] });
          await this._loadMessages(c.id);
        }
      }
      for (const id of [...this.convs.keys()]) if (!seen.has(id)) this.convs.delete(id);
      this._publish();
    } catch (_) { /* chat not ready yet */ }
  }

  async _loadMessages(id) {
    try {
      const r = await this.lcu.request('GET', `/lol-chat/v1/conversations/${encodeURIComponent(id)}/messages`);
      if (r.status !== 200) return;
      const conv = this.convs.get(id);
      if (!conv) return;
      conv.messages = JSON.parse(r.body.toString()).slice(-MAX_MESSAGES).map((m) => this._msg(m));
    } catch (_) { /* */ }
  }

  _msg(m) {
    return {
      id: m.id,
      body: m.body || '',
      type: m.type || 'groupchat', // groupchat | system | celebration
      fromPuuid: m.fromPuuid || '',
      fromName: m.fromSummonerName || m.fromGameName || '',
      ts: Date.parse(m.timestamp) || Date.now(),
    };
  }

  /** LCU event: /lol-chat/v1/conversations/{id}[/messages[/{mid}]] */
  onEvent(uri, eventType, data) {
    const m = /^\/lol-chat\/v1\/conversations\/([^/]+)(\/messages(?:\/([^/]+))?)?$/.exec(uri);
    if (!m) return;
    const id = decodeURIComponent(m[1]);
    if (m[2]) {
      const conv = this.convs.get(id);
      if (!conv) { this._scheduleRefresh(); return; }
      if (eventType === 'Create' && data && data.id) {
        if (!conv.messages.some((x) => x.id === data.id)) {
          conv.messages.push(this._msg(data));
          if (conv.messages.length > MAX_MESSAGES) conv.messages.splice(0, conv.messages.length - MAX_MESSAGES);
          this._publish();
        }
      }
      return;
    }
    if (eventType === 'Delete') {
      if (this.convs.delete(id)) this._publish();
      return;
    }
    if (data && GROUP_TYPES.has(data.type) && !this.convs.has(id)) this._scheduleRefresh();
  }

  _scheduleRefresh() {
    if (this._timer) return;
    this._timer = setTimeout(() => { this._timer = null; this.refresh(); }, 300);
  }

  /** The chat for the current phase */
  active() {
    const prefer = PREFER[this.bridge.state.phase] || [];
    const list = [...this.convs.values()];
    for (const t of prefer) {
      const c = list.find((x) => x.type === t);
      if (c) return c;
    }
    return null;
  }

  _publish() {
    const c = this.active();
    const value = c ? { id: c.id, type: c.type, messages: c.messages.map((x) => ({ ...x, fromName: x.fromName || this._name(x.fromPuuid) })) } : null;
    const prev = JSON.stringify(this.bridge.state.chat);
    if (prev !== JSON.stringify(value)) this.bridge.setKey('chat', value);
  }

  /** puuid → display name (lobby members, team in champ select) */
  _name(puuid) {
    if (!puuid) return '';
    const st = this.bridge.state;
    const me = st.summoner;
    if (me && me.puuid === puuid) return me.gameName || me.displayName || 'Sen';
    const lm = st.lobby && (st.lobby.members || []).find((x) => x.puuid === puuid);
    if (lm) return lm.gameName || lm.summonerName || '';
    const tm = st.session && (st.session.myTeam || []).find((x) => x.puuid === puuid);
    if (tm && tm.gameName) return tm.gameName;
    return '';
  }

  onPhase() { this._publish(); }
}

module.exports = { ChatTracker };
