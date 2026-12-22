// Where Riot installs things on Windows, without assuming a drive letter.
'use strict';

const fs = require('fs');
const path = require('path');

const programData = () => process.env.ProgramData || process.env.PROGRAMDATA || 'C:\\ProgramData';

/** League install folders, most likely first. Reads Riot's own install metadata, then common defaults. */
function leagueDirs() {
  const dirs = [];
  for (const patchline of ['live', 'pbe']) {
    const f = path.join(programData(), 'Riot Games', 'Metadata', `league_of_legends.${patchline}`, `league_of_legends.${patchline}.product_settings.yaml`);
    try {
      const m = /product_install_full_path:\s*"?([^"\r\n]+)"?/.exec(fs.readFileSync(f, 'utf8'));
      if (m) dirs.push(path.normalize(m[1].trim()));
    } catch (_) { /* not installed */ }
  }
  try {
    // RiotClientInstalls.json keys are install folders of products that use the Riot Client
    for (const k of Object.keys(riotClientInstalls().associated_client || {})) {
      if (/league of legends/i.test(k)) dirs.push(path.normalize(k));
    }
  } catch (_) { /* */ }
  const sys = process.env.SystemDrive || 'C:';
  dirs.push(path.join(sys + '\\', 'Riot Games', 'League of Legends'));
  if (process.env.ProgramFiles) dirs.push(path.join(process.env.ProgramFiles, 'Riot Games', 'League of Legends'));
  return [...new Set(dirs.map((d) => d.replace(/[\\/]+$/, '')))];
}

function riotClientInstalls() {
  return JSON.parse(fs.readFileSync(path.join(programData(), 'Riot Games', 'RiotClientInstalls.json'), 'utf8'));
}

module.exports = { leagueDirs, riotClientInstalls };
