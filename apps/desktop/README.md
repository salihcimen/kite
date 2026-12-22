# Desktop app (Windows)

Electron app that runs the bridge next to the League client, shows the pairing QR code and the automation settings, and sits in the system tray.

```sh
npm ci
npm run mock    # simulated League client, no game needed
npm start       # real client
npm run dist    # Windows installer in dist/
```

The bridge code lives in [`packages/bridge`](../../packages/bridge). `npm run sync` copies it into `bridge/` (generated, not committed) so electron-builder can package it; `start`, `mock` and `dist` run it for you.
