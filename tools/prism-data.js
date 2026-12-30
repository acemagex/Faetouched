#!/usr/bin/env node
// Where Prism Launcher keeps its data: java/, libraries/, meta/ and instances/.
// Prism itself looks at PRISMLAUNCHER_DATA_DIR before its usual place (launcher/Application.cpp, 11.1.1), so every tool
// that needs one of these folders asks here, and Prism and the tools can't disagree after the data has moved.
//
//   const { prismPath } = require('./prism-data.js');
//   prismPath('java')              an absolute path; whether it exists is the caller's question
//   node tools/prism-data.js       prints the folder and why it is that one
//
// tools/mob-dump/build.ps1 does the same in PowerShell. Test: node tools/test-prism-data.js
'use strict';
const os = require('os');
const path = require('path');

const VARIABLE = 'PRISMLAUNCHER_DATA_DIR';

/** { dir, by }: Prism's data folder, and what named it. */
function prismData({ env = process.env, platform = process.platform, home = os.homedir() } = {}) {
  const p = platform === 'win32' ? path.win32 : path.posix;
  const given = (env[VARIABLE] || '').trim();
  if (given) return { dir: p.resolve(given), by: VARIABLE };
  if (platform === 'win32') {
    if (env.APPDATA) return { dir: p.join(env.APPDATA, 'PrismLauncher'), by: 'APPDATA' };
    return { dir: p.join(home, 'AppData', 'Roaming', 'PrismLauncher'), by: 'the home folder' };
  }
  if (platform === 'darwin') return { dir: p.join(home, 'Library', 'Application Support', 'PrismLauncher'), by: 'the home folder' };
  return { dir: p.join(home, '.local', 'share', 'PrismLauncher'), by: 'the home folder' };
}

const prismPath = (...parts) => path.join(prismData().dir, ...parts);

module.exports = { VARIABLE, prismData, prismPath };

if (require.main === module) {
  const { dir, by } = prismData();
  console.log(`${dir} (from ${by})`);
}
