# Relay (optional)

Cloudflare Worker + Durable Object that passes encrypted frames between the desktop app and the phone when they're on different networks. It can't read them: frames are AES-256-GCM encrypted with a key that only exists in the pairing QR code. It stores nothing.

Phones on the same Wi-Fi don't need it.

## Self-hosting

Runs on the Cloudflare Workers free plan.

```sh
npx wrangler login
npx wrangler deploy
```

Then point the desktop app at it: **Settings → Connection → Relay address**, enter your worker's host name (for example `kite-relay.<your-subdomain>.workers.dev`) and scan the new QR code with your phone. Leaving the field empty goes back to the default relay. (Headless bridge: set `relay.host` in its `config.json`.)
