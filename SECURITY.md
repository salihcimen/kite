# Security

## Reporting a vulnerability

Please don't open a public issue. Use GitHub's private reporting instead: **Security → Report a vulnerability** on this repository. I'll reply as soon as I can.

## How the connection is protected

### Pairing

The desktop app creates a random room ID and a random 256-bit key on first start. Both are in the pairing QR code, together with the PC's local addresses. Anyone who has the QR code can control your client within the limits below, so treat it like a password: don't post screenshots of it. **Settings → Reset pairing** creates a new room and key and disconnects every paired phone.

### Messages

After pairing, every message between the phone and the PC is encrypted with AES-256-GCM using that key. This is the same on the local network (`/e2e` WebSocket) and through the relay.

Requests from the phone carry a timestamp, and each encrypted frame is accepted once. Frames older than 10 minutes and repeated frames are rejected, so a captured request can't be replayed.

### What the relay sees

The relay ([source](services/relay/worker.js)) forwards opaque encrypted text between the PC and phones in the same room. It sees:

- the room ID,
- the IP addresses of the PC and the phones,
- when messages are sent and roughly how large they are,
- how many phones are connected.

It can't read or change messages and doesn't store anything. You can [run your own](services/relay).

### What the phone can do

The bridge only forwards the League client endpoints the app uses ([list](docs/lcu-endpoints.md)). The store, loot, account settings and everything else is refused, even for a paired phone.

### Connecting with a code

"Connect with a code" (the 6-digit code on the desktop) is a fallback for phones that can't scan the QR code. It only works on the local network, it is **not encrypted**, and anyone on the same network who sees the code can use it. Failed attempts are limited to 8 per minute per address. Prefer the QR code, especially on shared networks. You can turn this mode off in **Settings → Connection → Allow connecting with a code**; QR-paired phones keep working.

### Local discovery

On the local network the desktop app announces itself every 2 seconds over UDP (port 28771) with the PC name and port, so phones can find it. It doesn't announce the key or the code. Turn it off with **Settings → Connection → Be visible on the local network**; paired phones still find the PC through the addresses in the QR code.

## What Kite connects to

- The League client on `127.0.0.1`, and Riot's Live Client Data API on `127.0.0.1:2999` during games.
- [CommunityDragon](https://communitydragon.org) for images.
- Meraki Analytics for which roles each champion is played in (once a day).
- The relay, unless you turn off connections from other networks in the desktop settings.
- GitHub's API, once per start of the desktop app, to see whether a newer release exists (nothing is downloaded automatically).
