// The project's own folder for temporary files: local/temp, git-ignored, beside the tools that are run. A task
// worktree has its own. Nothing empties it but the tools themselves, so whoever makes a folder here removes it.
//   const { tempDir } = require('./temp.js');  const dir = tempDir('jar-test-');
// Test, which also names every place that still uses the system's folder, with its reason: node tools/test-temp.js
'use strict';
const fs = require('fs');
const os = require('os');
const path = require('path');

const placeIn = (root) => path.join(path.resolve(root), 'local', 'temp');

// The folder itself, made if it is missing. It lies inside this repository, so git would find our repository from any
// folder in it that is none: this process and those it starts are told not to look further up than here.
function tempRoot(root = path.join(__dirname, '..')) {
  const place = placeIn(root);
  fs.mkdirSync(place, { recursive: true });
  const up = place.split(path.sep).join('/');
  const known = (process.env.GIT_CEILING_DIRECTORIES || '').split(path.delimiter).filter(Boolean);
  if (!known.includes(up)) process.env.GIT_CEILING_DIRECTORIES = [...known, up].join(path.delimiter);
  return place;
}

// A new folder of its own in there, its name beginning with prefix.
const tempDir = (prefix, root) => fs.mkdtempSync(path.join(tempRoot(root), prefix));

// The same, removed when this process ends.
function tempDirTillExit(prefix) {
  const dir = tempDir(prefix);
  process.on('exit', () => {
    try { fs.rmSync(dir, { recursive: true, force: true, maxRetries: 5, retryDelay: 200 }); } catch (e) { console.error(`note: could not remove ${dir}: ${e.message}`); }
  });
  return dir;
}

// For the few tests that hand tools/headless-test.js a scratch folder: it refuses one inside the pack, since it writes and
// deletes there. So this one is in the system's folder, and whoever makes it removes it.
const tempOutside = (prefix) => fs.mkdtempSync(path.join(os.tmpdir(), prefix));

module.exports = { placeIn, tempRoot, tempDir, tempDirTillExit, tempOutside };
