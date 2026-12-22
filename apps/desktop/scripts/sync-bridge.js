// Copies the bridge sources (packages/bridge/src) into the app; electron-builder packages this copy.
// The copy is generated and not committed: edit packages/bridge, then run `npm run sync`.
const fs = require('fs');
const path = require('path');
const src = path.join(__dirname, '..', '..', '..', 'packages', 'bridge', 'src');
const dst = path.join(__dirname, '..', 'bridge');
fs.rmSync(dst, { recursive: true, force: true });
fs.mkdirSync(dst, { recursive: true });
for (const f of fs.readdirSync(src)) if (f.endsWith('.js')) fs.copyFileSync(path.join(src, f), path.join(dst, f));
console.log('köprü kopyalandı ->', dst);
