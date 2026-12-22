# Architecture

```mermaid
flowchart LR
  subgraph PC
    LCU[League client<br/>LCU API, 127.0.0.1]
    LIVE[Live Client Data API<br/>127.0.0.1:2999]
    BR[Bridge<br/>packages/bridge]
    UI[Desktop window<br/>apps/desktop]
  end
  PHONE[Phone app<br/>apps/mobile]
  RELAY[Relay<br/>services/relay]

  BR <-->|HTTPS + WAMP| LCU
  BR -->|read only, in game| LIVE
  UI --- BR
  PHONE <-->|same Wi-Fi: ws /e2e, encrypted| BR
  PHONE <-->|elsewhere: wss, encrypted| RELAY
  RELAY <-->|wss, encrypted| BR
```

## Pieces

| Piece | What it does |
|---|---|
| **Bridge** (`packages/bridge`) | Finds the League client (lockfile or process command line), keeps a WAMP subscription open, condenses client events into a small state object and pushes changes to phones. Runs the automation (auto accept, ban, pick, runes, spells), the champ select chat follower and the in-game scoreboard reader. Serves phones over HTTP/WebSocket on port 28770 and announces itself on UDP 28771. |
| **Desktop app** (`apps/desktop`) | Electron shell around the bridge: status window, QR code, automation settings, tray icon. The bridge sources are copied in at build time (`npm run sync`). |
| **Phone app** (`apps/mobile`) | Kotlin + Compose UI that mirrors the client screens: lobby, ready check, champ select, runes, live scoreboard, profile. |
| **Relay** (`services/relay`) | Cloudflare Worker + Durable Object. One room per paired PC; forwards opaque encrypted frames between the PC and its phones. |

## State flow

1. The bridge subscribes to LCU events (gameflow, lobby, matchmaking, champ select, chat…).
2. Each event updates one key of the bridge state (`phase`, `lobby`, `readyCheck`, `session`, `chat`, `live`, `autoPlan`…).
3. Changed keys go out as `{"t":"update","key":…,"value":…}`; a new connection gets a full `{"t":"snapshot"}` first.
4. The phone keeps one merged state object and renders the screen for the current phase.

## Commands

The phone doesn't talk to the client directly. It sends HTTP requests to the bridge:

- `/lcu/<path>` is proxied to the client, but only for endpoints on the [allowlist](lcu-endpoints.md).
- `/api/...` are the bridge's own endpoints (settings, champion roles, favorites, launch the client, cancel a planned auto action).
- `/asset/...` and `/fe/...` serve images and UI sounds from the client or the local install, cached on disk.

Over the encrypted channels (local `/e2e` and the relay) the same requests are wrapped in sealed `req`/`res` frames; see [protocol.md](protocol.md). The bridge runs them through the same handler, so there is a single code path.

## Automation

Automation lives in the bridge (`src/auto.js`), so it keeps working while the phone is locked or off. Before acting in champ select it publishes an `autoPlan` (what it is about to ban or pick and when), which the phone shows as a countdown with a cancel button. Rune pages it writes are named `Kite: <champion>`; the user's own pages are never changed.
