// Reads League client frontend assets (sounds, images) straight from the user's
// local install (Plugins/<plugin>/*.wad) so nothing from Riot is bundled with the app.
const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

// ---- xxhash64 (seed 0), BigInt ----
const M = (1n << 64n) - 1n;
const P1 = 11400714785074694791n, P2 = 14029467366897019727n, P3 = 1609587929392839161n,
  P4 = 9650029242287828579n, P5 = 2870177450012600261n;
const rotl = (x, r) => ((x << BigInt(r)) | (x >> BigInt(64 - r))) & M;
const round = (acc, v) => (rotl((acc + v * P2) & M, 31) * P1) & M;
const merge = (acc, v) => ((acc ^ round(0n, v)) * P1 + P4) & M;
function xxh64(str) {
  const b = Buffer.from(str, 'utf8'); const n = b.length; let i = 0, h;
  if (n >= 32) {
    let v1 = (P1 + P2) & M, v2 = P2, v3 = 0n, v4 = (M + 1n - P1) & M;
    while (i <= n - 32) {
      v1 = round(v1, b.readBigUInt64LE(i)); v2 = round(v2, b.readBigUInt64LE(i + 8));
      v3 = round(v3, b.readBigUInt64LE(i + 16)); v4 = round(v4, b.readBigUInt64LE(i + 24)); i += 32;
    }
    h = (rotl(v1, 1) + rotl(v2, 7) + rotl(v3, 12) + rotl(v4, 18)) & M;
    h = merge(h, v1); h = merge(h, v2); h = merge(h, v3); h = merge(h, v4);
  } else h = P5;
  h = (h + BigInt(n)) & M;
  while (i + 8 <= n) { h = (rotl(h ^ round(0n, b.readBigUInt64LE(i)), 27) * P1 + P4) & M; i += 8; }
  if (i + 4 <= n) { h = (rotl(h ^ ((BigInt(b.readUInt32LE(i)) * P1) & M), 23) * P2 + P3) & M; i += 4; }
  while (i < n) { h = (rotl(h ^ ((BigInt(b[i]) * P5) & M), 11) * P1) & M; i++; }
  h ^= h >> 33n; h = (h * P2) & M; h ^= h >> 29n; h = (h * P3) & M; h ^= h >> 32n;
  return h;
}

// ---- WAD index ----
class Wad {
  constructor(file) {
    this.file = file;
    this.fd = fs.openSync(file, 'r');
    const head = Buffer.alloc(272);
    fs.readSync(this.fd, head, 0, 272, 0);
    if (head.toString('latin1', 0, 2) !== 'RW') throw new Error('not a wad: ' + file);
    const count = head.readUInt32LE(268);
    const tbl = Buffer.alloc(count * 32);
    fs.readSync(this.fd, tbl, 0, tbl.length, 272);
    this.entries = new Map();
    for (let i = 0; i < count; i++) {
      const o = i * 32;
      this.entries.set(tbl.readBigUInt64LE(o), {
        off: tbl.readUInt32LE(o + 8), csize: tbl.readUInt32LE(o + 12),
        size: tbl.readUInt32LE(o + 16), type: tbl[o + 20] & 0x0f,
      });
    }
  }
  has(h) { return this.entries.has(h); }
  read(h) {
    const e = this.entries.get(h);
    if (!e) return null;
    const raw = Buffer.alloc(e.csize);
    fs.readSync(this.fd, raw, 0, e.csize, e.off);
    if (e.type === 0) return raw;
    if (e.type === 1) return zlib.gunzipSync(raw);
    if (e.type === 3 || e.type === 4) return zlib.zstdDecompressSync(raw);
    return null;
  }
}

const MIME = {
  ogg: 'audio/ogg', png: 'image/png', jpg: 'image/jpeg', jpeg: 'image/jpeg', svg: 'image/svg+xml',
  webm: 'video/webm', webp: 'image/webp', json: 'application/json', css: 'text/css', js: 'text/javascript',
  otf: 'font/otf', ttf: 'font/ttf', woff: 'font/woff', woff2: 'font/woff2',
};

class LolAssets {
  constructor() { this.root = null; this.wads = new Map(); this.cache = new Map(); }
  setRoot(dir) {
    if (!dir || dir === this.root) return;
    if (!fs.existsSync(path.join(dir, 'Plugins'))) return;
    this.root = dir; this.wads.clear(); this.cache.clear();
  }
  _wads(plugin) {
    if (this.wads.has(plugin)) return this.wads.get(plugin);
    const dir = path.join(this.root, 'Plugins', plugin);
    let list = [];
    try {
      list = fs.readdirSync(dir).filter((f) => f.endsWith('.wad')).map((f) => new Wad(path.join(dir, f)));
    } catch { /* plugin missing */ }
    this.wads.set(plugin, list);
    return list;
  }
  // url form: "<plugin-short>/<path>", e.g. "lol-uikit/sfx-uikit-click-generic.ogg"
  get(rel) {
    if (!this.root) return null;
    rel = decodeURIComponent(rel).replace(/^\/+/, '').replace(/^fe\//, '');
    if (this.cache.has(rel)) return this.cache.get(rel);
    const slash = rel.indexOf('/');
    if (slash < 0) return null;
    const short = rel.slice(0, slash), file = rel.slice(slash + 1);
    const plugin = short.startsWith('rcp-') ? short : 'rcp-fe-' + short;
    let data = null;
    for (const loc of ['default', 'en_us']) {
      const h = xxh64(`plugins/${plugin}/global/${loc}/${file}`.toLowerCase());
      for (const w of this._wads(plugin)) {
        if (w.has(h)) { try { data = w.read(h); } catch { data = null; } break; }
      }
      if (data) break;
    }
    const ext = (file.split('.').pop() || '').toLowerCase();
    const res = data ? { data, mime: MIME[ext] || 'application/octet-stream' } : null;
    if (this.cache.size > 400) this.cache.clear();
    this.cache.set(rel, res);
    return res;
  }
}

module.exports = { LolAssets, xxh64, Wad };
