'use strict';
const test = require('node:test');
const assert = require('node:assert');
const { lcuAllowed } = require('../src/lcu-allow');

test('allows the endpoints the phone uses', () => {
  for (const [m, p] of [
    ['POST', '/lol-matchmaking/v1/ready-check/accept'],
    ['PATCH', '/lol-champ-select/v1/session/actions/3'],
    ['PATCH', '/lol-champ-select/v1/session/my-selection'],
    ['POST', '/lol-champ-select/v1/session/champion-swaps/12/accept'],
    ['PUT', '/lol-perks/v1/pages/55'],
    ['GET', '/lol-perks/v1/recommended-pages/champion/64/position/jungle/map/11'],
    ['POST', '/lol-chat/v1/conversations/abc%40champ-select.pvp.net/messages'],
    ['GET', '/lol-match-history/v1/products/lol/current-summoner/matches?begIndex=0&endIndex=19'],
    ['GET', '/lol-game-data/assets/v1/summoner-spells.json'],
    ['POST', '/lol-lobby/v2/lobby/team/TEAM2'],
    ['DELETE', '/lol-lobby/v1/lobby/custom/bots/bot/uuid-1/200'],
  ]) assert.ok(lcuAllowed(m, p), `${m} ${p}`);
});

test('blocks store, loot, settings and unknown endpoints', () => {
  for (const [m, p] of [
    ['POST', '/lol-purchase-widget/v1/purchaseItems'],
    ['POST', '/lol-store/v1/purchase'],
    ['POST', '/lol-loot/v1/recipes/CHAMPION_RENTAL_disenchant/craft'],
    ['PATCH', '/lol-settings/v2/account/LCUPreferences/lol-champ-select'],
    ['POST', '/lol-chat/v1/conversations/x/messages/../../friends'],
    ['GET', '/riotclient/auth-token'],
    ['DELETE', '/lol-perks/v1/pages'],
    ['POST', '/lol-matchmaking/v1/ready-check/accept/extra'],
    ['GET', '/lol-game-data/assets/../../riotclient'],
  ]) assert.ok(!lcuAllowed(m, p), `${m} ${p}`);
});
