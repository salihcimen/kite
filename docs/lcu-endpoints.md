# LCU endpoints

The League client API (LCU) runs on `127.0.0.1` only. Kite reaches it in two ways.

## What the phone may call

Phones send requests to the bridge's `/lcu/<path>` proxy. Only the endpoints below get through; everything else is answered with `403` before it reaches the client. The list lives in [`packages/bridge/src/lcu-allow.js`](../packages/bridge/src/lcu-allow.js) and is covered by [`test/lcu-allow.test.js`](../packages/bridge/test/lcu-allow.test.js). Paths with `..`, `//` or broken encoding are refused.

| Method | Path (regular expression) |
|---|---|
| **ready check / queue / lobby** | |
| POST | `/lol-matchmaking/v1/ready-check/(accept\|decline)` |
| POST DELETE | `/lol-lobby/v2/lobby/matchmaking/search` |
| GET POST DELETE | `/lol-lobby/v2/lobby` |
| PUT | `/lol-lobby/v2/lobby/members/localMember/position-preferences` |
| POST | `/lol-lobby/v2/lobby/team/TEAM(1\|2\|100\|200)` |
| POST | `/lol-lobby/v2/play-again` |
| GET | `/lol-lobby/v2/lobby/custom/available-bots` |
| POST | `/lol-lobby/v1/lobby/custom/bots` |
| DELETE | `/lol-lobby/v1/lobby/custom/bots/{…}/{…}/(100\|200)` |
| POST | `/lol-lobby/v1/lobby/custom/start-champ-select` |
| POST | `/lol-gameflow/v1/reconnect` |

| **champ select** | |
| GET | `/lol-champ-select/v1/pickable-champion-ids` |
| PATCH | `/lol-champ-select/v1/session/my-selection` |
| PATCH | `/lol-champ-select/v1/session/actions/{id}` |
| POST | `/lol-champ-select/v1/session/actions/{id}/complete` |
| POST | `/lol-champ-select/v1/session/(champion-swaps\|pick-order-swaps\|position-swaps)/{id}/(request\|accept\|decline\|cancel)` |

| **runes** | |
| GET | `/lol-perks/v1/(styles\|perks\|inventory\|currentpage)` |
| GET POST | `/lol-perks/v1/pages` |
| PUT DELETE | `/lol-perks/v1/pages/{id}` |
| PUT | `/lol-perks/v1/currentpage` |
| GET | `/lol-perks/v1/recommended-pages/champion/{id}/position/{…}/map/{id}` |

| **group chat (lobby / champ select / post game only, see chat.js)** | |
| POST | `/lol-chat/v1/conversations/{…}/messages` |

| **read-only profile data** | |
| GET | `/lol-summoner/v1/current-summoner/summoner-profile` |
| GET | `/lol-regalia/v2/current-summoner/regalia` |
| GET | `/lol-regalia/v2/summoners/{…}/regalia` |
| GET | `/lol-ranked/v1/current-ranked-stats` |
| GET | `/lol-ranked/v1/ranked-stats/{…}` |
| GET | `/lol-honor-v2/v1/profile` |
| GET | `/lol-challenges/v1/summary-player-data/local-player` |
| GET | `/lol-champion-mastery/v1/local-player/(champion-mastery\|champion-mastery-score)` |
| GET | `/lol-match-history/v1/products/lol/current-summoner/matches` |
| GET | `/lol-match-history/v1/games/{id}` |

| **static game data (icons, champions, spells)** | |
| GET | `/lol-game-data/assets/.+` |

So a leaked pairing still can't reach the store, loot, friends, account settings or private messages.

## What the bridge itself uses

- **Events (WAMP):** gameflow phase and session, ready check, matchmaking search, champ select session, lobby, current summoner, chat conversations (group chats only are forwarded, see `src/chat.js`).
- **Automation** (`src/auto.js`): champ select actions, `my-selection` (spells), rune pages and recommended pages, the ready check accept.
- **Desktop window:** summoner profile, ranked stats, profile background skin, champion list, favorite champions.
- **Live Client Data API** (`https://127.0.0.1:2999/liveclientdata/allgamedata`, Riot's official read-only in-game API): the scoreboard, only during a game and only while a phone is connected.
- **Launching the client:** `RiotClientServices.exe --launch-product=league_of_legends`, or the Riot Client's local API when it is already open.

Riot documents the LCU as unofficial and unsupported; endpoints can change with any client patch.
