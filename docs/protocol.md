# Pairing and encryption

## The QR code

The desktop app shows a QR code with a link of the form

```
kite://pair?d=<base64url(JSON)>
```

| Field | Meaning |
|---|---|
| `v` | Format version (1) |
| `n` | Computer name |
| `r` | Relay room id (random) |
| `k` | 256-bit AES key, base64url |
| `w` | Relay host |
| `l` | Local IP addresses of the PC |
| `p` | Bridge port (28770) |
| `pin` | 6-digit code, used internally by the bridge |

The key never leaves the PC and the phone except inside this QR code. **Reset pairing** in the desktop settings makes a new room and key; old phones can no longer connect.

## Sealed frames

Every frame on an encrypted channel is

```
base64( IV (12 bytes) || AES-256-GCM ciphertext || tag (16 bytes) )
```

with a fresh random IV per frame. The plaintext is JSON:

| Phone → PC | PC → phone |
|---|---|
| `{"t":"hello"}` | `{"t":"snapshot","state":…,"settings":…}` |
| `{"t":"ping"}` | `{"t":"pong"}` |
| `{"t":"req","id":…,"m":"GET","u":"/lcu/…","h":{…},"b":<base64 body>,"ts":<ms>}` | `{"t":"res","id":…,"s":<status>,"ct":<content type>,"b":<base64 body>}` |
| | `{"t":"update","key":…,"value":…}`, `{"t":"notice","text":…,"en":…}`, `{"t":"gameResult",…}` |

The same format is checked by tests on both sides: `packages/bridge/test/relay.test.js` and `apps/mobile/app/src/test/.../RelayTest.kt` (which uses vectors produced by the bridge).

## Replay protection

Whoever carries the frames (the relay, or someone on the Wi-Fi) can't read them but could resend a captured one. So every `req` carries the phone's clock (`ts`). The bridge rejects requests older than 10 minutes and accepts each IV only once within that window.

## Channels

| Channel | When | How |
|---|---|---|
| Local encrypted | Phone and PC on the same network | `ws://<pc-ip>:28770/e2e`. A socket only joins after its first frame decrypts with the pairing key; a wrong key is disconnected and counted towards a lockout. |
| Relay | Anywhere else | `wss://<relay>/ws/<room>?role=phone`. The relay forwards sealed frames between the PC and phones in the room. Its only plaintext messages are presence frames (`{"_":"peer","pc":true,"phones":1}`). |
| Code (PIN) | Phones that can't scan the QR | Plain HTTP/WebSocket with the 6-digit PIN, local network only, **not encrypted**. Can be turned off in the desktop settings. |

## What the relay can see

The room id, when the PC and phones connect, and the size and timing of frames. It can't read the content and stores nothing. See [SECURITY.md](../SECURITY.md) for the full threat model.
