// LCU endpoints the phone may reach through the bridge's /lcu/* proxy.
// Anything not listed here is rejected with 403, so a leaked pairing can't touch the store, loot,
// account settings or anything else the app doesn't need.
'use strict';

const ID = '\\d+';
const ANY = '[^/?]+';

// [methods, path regex (without query string)]
const RULES = [
  // ready check / queue / lobby
  [['POST'], '/lol-matchmaking/v1/ready-check/(accept|decline)'],
  [['POST', 'DELETE'], '/lol-lobby/v2/lobby/matchmaking/search'],
  [['GET', 'POST', 'DELETE'], '/lol-lobby/v2/lobby'],
  [['PUT'], '/lol-lobby/v2/lobby/members/localMember/position-preferences'],
  [['POST'], '/lol-lobby/v2/lobby/team/TEAM(1|2|100|200)'],
  [['POST'], '/lol-lobby/v2/play-again'],
  [['GET'], '/lol-lobby/v2/lobby/custom/available-bots'],
  [['POST'], '/lol-lobby/v1/lobby/custom/bots'],
  [['DELETE'], `/lol-lobby/v1/lobby/custom/bots/${ANY}/${ANY}/(100|200)`],
  [['POST'], '/lol-lobby/v1/lobby/custom/start-champ-select'],
  [['POST'], '/lol-gameflow/v1/reconnect'],

  // champ select
  [['GET'], '/lol-champ-select/v1/pickable-champion-ids'],
  [['PATCH'], '/lol-champ-select/v1/session/my-selection'],
  [['PATCH'], `/lol-champ-select/v1/session/actions/${ID}`],
  [['POST'], `/lol-champ-select/v1/session/actions/${ID}/complete`],
  [['POST'], `/lol-champ-select/v1/session/(champion-swaps|pick-order-swaps|position-swaps)/${ID}/(request|accept|decline|cancel)`],

  // runes
  [['GET'], '/lol-perks/v1/(styles|perks|inventory|currentpage)'],
  [['GET', 'POST'], '/lol-perks/v1/pages'],
  [['PUT', 'DELETE'], `/lol-perks/v1/pages/${ID}`],
  [['PUT'], '/lol-perks/v1/currentpage'],
  [['GET'], `/lol-perks/v1/recommended-pages/champion/${ID}/position/${ANY}/map/${ID}`],

  // group chat (lobby / champ select / post game only, see chat.js)
  [['POST'], `/lol-chat/v1/conversations/${ANY}/messages`],

  // read-only profile data
  [['GET'], '/lol-summoner/v1/current-summoner/summoner-profile'],
  [['GET'], '/lol-regalia/v2/current-summoner/regalia'],
  [['GET'], `/lol-regalia/v2/summoners/${ANY}/regalia`],
  [['GET'], '/lol-ranked/v1/current-ranked-stats'],
  [['GET'], `/lol-ranked/v1/ranked-stats/${ANY}`],
  [['GET'], '/lol-honor-v2/v1/profile'],
  [['GET'], '/lol-challenges/v1/summary-player-data/local-player'],
  [['GET'], '/lol-champion-mastery/v1/local-player/(champion-mastery|champion-mastery-score)'],
  [['GET'], '/lol-match-history/v1/products/lol/current-summoner/matches'],
  [['GET'], `/lol-match-history/v1/games/${ID}`],

  // static game data (icons, champions, spells)
  [['GET'], '/lol-game-data/assets/.+'],
].map(([methods, re]) => ({ methods: new Set(methods), re: new RegExp(`^${re}$`) }));

/** true if the phone may send `method` to `path` (path may include a query string) */
function lcuAllowed(method, path) {
  const p = String(path).split('?')[0];
  if (p.includes('..') || p.includes('//')) return false;
  let decoded;
  try { decoded = decodeURIComponent(p); } catch (_) { return false; }
  if (decoded.includes('..')) return false;
  return RULES.some((r) => r.methods.has(method) && r.re.test(p));
}

module.exports = { lcuAllowed };
