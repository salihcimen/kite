# Bridge

Node.js code that connects to the League client API (LCU) on `127.0.0.1` and serves the phone: state over WebSocket, commands over HTTP, either directly on the local network or through the relay. Both the desktop app and the headless mode below use it.

```sh
npm ci
npm test        # unit and integration tests (simulated client)
npm run mock    # headless bridge with a simulated client
npm start       # headless bridge with the real client
```

| File | What it does |
|---|---|
| `src/server.js` | HTTP/WebSocket server, state, LCU proxy |
| `src/lcu.js` | Finds and connects to the League client |
| `src/lcu-allow.js` | Which LCU endpoints the phone may call |
| `src/relay.js` | Pairing, encryption, relay connection |
| `src/auto.js` | Automation (accept, ban, pick, runes, spells) |
| `src/live.js` | In-game data from Riot's Live Client Data API |
| `src/chat.js` | Lobby / champ select / post-game chat |
| `src/mock.js` | Simulated client for development and tests |
