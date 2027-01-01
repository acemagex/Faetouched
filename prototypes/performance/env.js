// Where things are, for the scripts of this folder. Nothing here is specific to one computer: the main checkout is found through
// git, Prism's folder is the one that holds the instance (or the one that tools/prism-data.js is told of, for a clone that lies elsewhere), Java is
// the one the instance is set to.
'use strict';
const fs = require('fs');
const path = require('path');
const os = require('os');
const { execFileSync } = require('child_process');
const { prismPath, VARIABLE } = require('../../tools/prism-data.js');

const repo = path.resolve(__dirname, '../..');
const common = execFileSync('git', ['-C', repo, 'rev-parse', '--path-format=absolute', '--git-common-dir'], { encoding: 'utf8' }).trim();
const main = path.dirname(common);
const prism = !process.env[VARIABLE] && path.basename(path.dirname(main)).toLowerCase() === 'instances' ? path.resolve(main, '../..') : prismPath();

function setting(key) {
  const f = path.join(main, 'instance.cfg');
  const l = fs.existsSync(f) && fs.readFileSync(f, 'utf8').split(/\r?\n/).find((x) => x.startsWith(key + '='));
  return l ? l.slice(key.length + 1).trim().replace(/^"(.*)"$/, '$1') : null; // Prism puts some values in quotes
}

function fail(text) {
  console.error('FAILED: ' + text);
  process.exit(1);
}

/** --work <folder>, or FAETOUCHED_PERF, or ~/faetouched-perf: the scratch copy of the game and every result live there. */
function work() {
  const i = process.argv.indexOf('--work');
  const w = path.resolve(i > 0 ? process.argv[i + 1] : process.env.FAETOUCHED_PERF || path.join(os.homedir(), 'faetouched-perf'));
  if (w.startsWith(path.join(main, 'minecraft'))) fail('the work folder may not be inside the game');
  fs.mkdirSync(w, { recursive: true });
  return w;
}

/** The Java version of that JDK, by its own file, or 0. */
function javaVersion() {
  const f = path.join(module.exports.jdk, 'release');
  return Number((fs.existsSync(f) && /^JAVA_VERSION="(\d+)/m.exec(fs.readFileSync(f, 'utf8')) || [])[1] || 0);
}

module.exports = {
  repo, main, prism, fail, work, setting, javaVersion,
  libraries: path.join(prism, 'libraries'),
  jdk: path.resolve(setting('JavaPath') || 'java', '../..'),
  jvmArgs: (setting('JvmArgs') || '').split(' ').filter(Boolean),
  heapMax: Number(setting('MaxMemAlloc') || 8192),
  heapMin: Number(setting('MinMemAlloc') || 512),
};
