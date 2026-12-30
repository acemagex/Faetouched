// Tests tools/prism-data.js, and that the tools which need Prism's folders ask it. Run with: node tools/test-prism-data.js
'use strict';
const assert = require('assert');
const fs = require('fs');
const os = require('os');
const path = require('path');
const { spawnSync } = require('child_process');
const { VARIABLE, prismData } = require('./prism-data.js');

let passed = 0;
function test(name, fn) {
  try { fn(); passed++; } catch (err) { console.error(`FAILED: ${name}\n${err.stack}`); process.exitCode = 1; }
}
const win = (env, home = 'C:\\Users\\someone') => prismData({ env, platform: 'win32', home });

test('the variable wins over APPDATA, as in Prism itself', () => {
  assert.deepStrictEqual(win({ [VARIABLE]: 'D:\\Games\\PrismLauncher', APPDATA: 'C:\\Roaming' }), { dir: 'D:\\Games\\PrismLauncher', by: VARIABLE });
  assert.strictEqual(win({ [VARIABLE]: 'D:/Games/PrismLauncher/' }).dir, 'D:\\Games\\PrismLauncher', 'slashes and a last slash');
});

test('an empty variable counts as none', () => {
  for (const v of ['', '  ']) assert.deepStrictEqual(win({ [VARIABLE]: v, APPDATA: 'C:\\Roaming' }), { dir: 'C:\\Roaming\\PrismLauncher', by: 'APPDATA' });
});

test('without either, the usual place of each system, always absolute', () => {
  assert.strictEqual(win({}).dir, 'C:\\Users\\someone\\AppData\\Roaming\\PrismLauncher');
  assert.strictEqual(prismData({ env: {}, platform: 'linux', home: '/home/a' }).dir, '/home/a/.local/share/PrismLauncher');
  assert.strictEqual(prismData({ env: {}, platform: 'darwin', home: '/Users/a' }).dir, '/Users/a/Library/Application Support/PrismLauncher');
  assert.strictEqual(prismData({ env: { [VARIABLE]: '/mnt/prism' }, platform: 'linux', home: '/home/a' }).dir, '/mnt/prism');
});

// A tool that builds the path itself keeps working through the link at the old place, so nothing else would show it.
test('no tool builds the path from APPDATA by itself', () => {
  const own = /(?<!LOCAL)APPDATA[^\n]{0,40}PrismLauncher|['"]AppData['"], *['"]Roaming['"], *['"]PrismLauncher/;
  const allowed = new Set(['prism-data.js', 'test-prism-data.js', 'check-repo-hygiene.js']);
  const found = [];
  const look = (dir) => {
    for (const e of fs.readdirSync(dir, { withFileTypes: true })) {
      const at = path.join(dir, e.name);
      if (e.isDirectory()) { if (e.name !== 'node_modules' && e.name !== 'build') look(at); continue; }
      if (!/\.(js|mjs|ts|ps1|py|sh)$/.test(e.name) || allowed.has(e.name) || e.name.startsWith('test-')) continue;
      fs.readFileSync(at, 'utf8').split('\n').forEach((line, i) => {
        if (own.test(line) && !line.includes(VARIABLE) && !line.includes('prism-data: ok')) found.push(`${path.relative(path.join(__dirname, '..'), at)}:${i + 1}`);
      });
    }
  };
  look(__dirname);
  look(path.join(__dirname, '..', 'visualizer', 'scripts'));
  assert.deepStrictEqual(found, [], 'use prismPath of tools/prism-data.js');
});

test('a tool that needs Java looks under the folder the variable names', () => {
  const tmp = fs.mkdtempSync(path.join(os.tmpdir(), 'prism-data-'));
  try {
    const env = { ...process.env, [VARIABLE]: tmp };
    const ask = (code) => {
      const r = spawnSync(process.execPath, ['-e', code], { cwd: __dirname, env, encoding: 'utf8' });
      assert.strictEqual(r.status, 0, r.stderr);
      return r.stdout.trim();
    };
    assert.strictEqual(ask("console.log(require('./prism-data.js').prismPath('java'))"), path.join(tmp, 'java'));
    fs.mkdirSync(path.join(tmp, 'java', 'some-jdk', 'bin'), { recursive: true });
    const homes = ask("console.log(JSON.stringify(require('./dev-setup.js').discoverJavaCandidates({ pathJavaHome: null })))");
    assert.ok(JSON.parse(homes).includes(path.join(tmp, 'java', 'some-jdk')), homes);
  } finally {
    fs.rmSync(tmp, { recursive: true, force: true });
  }
});

if (!process.exitCode) console.log(`${passed} tests passed`);
