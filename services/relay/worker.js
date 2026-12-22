// Kite relay (Cloudflare Worker + Durable Object, free plan).
// Passes messages between the PC bridge and phones when they are on different networks.
// Content is end-to-end encrypted (AES-256-GCM, key in the QR code); the relay only
// forwards opaque text and can't read or store anything.
//
//   wss://<worker>/ws/<room>?role=pc     -> bridge (one per room)
//   wss://<worker>/ws/<room>?role=phone  -> phone(s)
//
// Control frames are plain JSON starting with "{": {"_":"peer","pc":true,"phones":1}
// Every other frame is encrypted data and is forwarded to the other side as is.
import { DurableObject } from 'cloudflare:workers';

const ROOM_RE = /^\/ws\/([A-Za-z0-9_-]{22,64})$/;
const MAX_PHONES = 6;
const MAX_FRAME = 8 * 1024 * 1024;

export class Room extends DurableObject {
  constructor(ctx, env) {
    super(ctx, env);
    // app-level keepalive: answered without waking the DO
    this.ctx.setWebSocketAutoResponse(new WebSocketRequestResponsePair('ping', 'pong'));
  }

  sockets(role) {
    return this.ctx.getWebSockets(role).filter((w) => w.readyState === 1);
  }

  presence(except) {
    const pc = this.sockets('pc').filter((w) => w !== except).length > 0;
    const phones = this.sockets('phone').filter((w) => w !== except).length;
    const msg = JSON.stringify({ _: 'peer', pc, phones });
    for (const w of this.ctx.getWebSockets()) if (w !== except) { try { w.send(msg); } catch (_) { /* */ } }
  }

  async fetch(request) {
    if (request.headers.get('Upgrade') !== 'websocket') return new Response('websocket bekleniyor', { status: 426 });
    const role = new URL(request.url).searchParams.get('role') === 'pc' ? 'pc' : 'phone';
    if (role === 'phone' && this.sockets('phone').length >= MAX_PHONES) return new Response('oda dolu', { status: 429 });
    const [client, server] = Object.values(new WebSocketPair());
    if (role === 'pc') for (const w of this.ctx.getWebSockets('pc')) { try { w.close(4000, 'yeni köprü bağlandı'); } catch (_) { /* */ } }
    this.ctx.acceptWebSocket(server, [role]);
    this.presence();
    return new Response(null, { status: 101, webSocket: client });
  }

  async webSocketMessage(ws, message) {
    if (typeof message !== 'string' || message.length > MAX_FRAME || message.startsWith('{')) return;
    const role = this.ctx.getTags(ws)[0];
    for (const w of this.sockets(role === 'pc' ? 'phone' : 'pc')) { try { w.send(message); } catch (_) { /* */ } }
  }

  async webSocketClose(ws, code, reason) {
    try { ws.close(code >= 1000 && code < 5000 && ![1004, 1005, 1006, 1015].includes(code) ? code : 1000, reason); } catch (_) { /* */ }
    this.presence(ws);
  }

  async webSocketError(ws) {
    this.presence(ws);
  }
}

export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    if (url.pathname === '/' || url.pathname === '/health') {
      return new Response(JSON.stringify({ app: 'kite-relay', ok: true }), { headers: { 'Content-Type': 'application/json' } });
    }
    const m = ROOM_RE.exec(url.pathname);
    if (!m) return new Response('bulunamadı', { status: 404 });
    return env.ROOM.get(env.ROOM.idFromName(m[1])).fetch(request);
  },
};
