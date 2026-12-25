// Unit tests for tools/suite-server.js, for how its log is read (serverVerdicts in tools/github-twin.js), and for the
// one place that accepts Minecraft's licence. No server starts. Run with: node tools/test-suite-server.js
'use strict';

const assert = require('assert');
const fs = require('fs');
const os = require('os');
const path = require('path');
const { spawnSync } = require('child_process');
const { outsideJars } = require('./suite-server.js');
const { serverVerdicts } = require('./github-twin.js');

const ROOT = path.resolve(__dirname, '..');
let passed = 0;
function test(name, fn) {
  fn();
  passed++;
  console.log(`ok - ${name}`);
}

const SHA = 'e5d77cfd54f7cb9260479309cd9834cc6151cde6';
const PC = (...jars) => `suite: node "C:\\Some folder\\tools\\headless-test.js" run --pack "C:\\Some folder" --bare --extra-mod C:\\mods\\ldlib2-neoforge-1.21.1-2.2.51-all.jar ${jars.map((j) => `--extra-mod "C:\\Some folder\\suite\\x\\build\\libs\\${j}"`).join(' ')}`;
const GITHUB = (...jars) => `suite: node /home/runner/work/tools/headless-test.js run --pack /home/runner/work --bare --extra-mod /home/runner/work/minecraft/mods/ldlib2-neoforge-1.21.1-2.2.51-all.jar ${jars.map((j) => `--extra-mod /home/runner/work/suite/x/build/libs/${j}`).join(' ')}`;
const START = ['suite check: OK (17 jars: ...)', 'suite-server: the jars keep the rules', `suite-server: outside mod ldlib2: ${SHA}`];
const good = (server) => [
  ...START,
  server('heddle-0.25.0.jar', 'lode-0.2.0.jar'), 'PASS  The server starts: "Done" after 22 s', 'suite: every suite mod loaded on the bare dedicated server and every check passed',
  server('heddle-0.25.0.jar'), 'suite: heddle alone loaded on the bare dedicated server and every check passed',
  'suite-server: every server passed',
];
const NAMES = ['(the rules)', '(outside mod ldlib2)', 'server with heddle, lode', 'server with heddle'];
const read = (lines, exit) => serverVerdicts(lines.join('\n'), { exit });

test('one verdict per server, with the same names on both machines', () => {
  for (const server of [PC, GITHUB]) {
    const r = read(good(server), 0);
    assert.strictEqual(r.done, true);
    assert.deepStrictEqual([...r.verdicts], [[NAMES[0], 'passes'], [NAMES[1], SHA], [NAMES[2], 'passes'], [NAMES[3], 'passes']]);
  }
});

test('a server that fails is named with the checks that failed; so is a broken rule', () => {
  const cut = good(PC).slice(0, 7);
  const failed = read([...cut, 'PASS  The server starts: "Done" after 22 s', 'FAIL  No crash report: crash.txt', 'FAIL  Mods load on a bare server: x: y', 'suite: the headless run reported failed checks (exit 1); its report is above'], 1);
  assert.strictEqual(failed.done, true);
  assert.strictEqual(failed.verdicts.get('server with heddle'), 'fails: No crash report, Mods load on a bare server');
  assert.strictEqual(failed.verdicts.get('server with heddle, lode'), 'passes');
  const silent = read([...cut, 'suite: not in the server log: "Heddle 0.25.0 loaded"'], 1);
  assert.strictEqual(silent.verdicts.get('server with heddle'), 'fails: a mod did not say that it loaded');
  assert.deepStrictEqual([...read(['suite check: lode names heddle', 'suite: 1 problem(s)'], 1).verdicts], [['(the rules)', 'fails']]);
});

test('no result: no slot, a server that was killed, the network, a stop between servers, a pass that shows too little', () => {
  const cut = good(PC).slice(0, 7);
  assert.match(read(cut, 75).why, /exit code 75/);
  const other = read([...cut, 'FAIL  No crash report: crash.txt'], 2);
  assert.deepStrictEqual([other.done, other.why], [false, 'exit code 2']);
  assert.match(read([...cut, 'FAIL  The server starts: it never reported "Done" (over)', 'FAIL  The server stops cleanly: it was killed: over 25 minutes'], 1).why, /killed/);
  assert.match(read(['Could not resolve all files'], 1).why, /Could not resolve/);
  assert.match(read(good(PC).slice(0, 6), 1).why, /between two servers/);
  assert.strictEqual(read(good(PC).slice(0, -1), 0).done, false);
});

test("Gradle's download stands in for the pack's jar, under the pack's name; a missing one is an error", () => {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'suite-server-'));
  try {
    const file = path.join(dir, 'PROJ', 'VER', 'abc', 'PROJ-VER.jar');
    fs.mkdirSync(path.dirname(file), { recursive: true });
    fs.writeFileSync(file, 'x');
    const given = {
      properties: 'other_modrinth_coord=maven.modrinth:A:B\r\nldlib2_modrinth_coord=maven.modrinth:PROJ:VER\r\n',
      modlist: '"name","mod_ids","version","enabled","loader","side","source","project_id","file"\r\n"Old","ldlib2","1","False","neoforge","","modrinth","PROJ","old.jar"\r\n"LDLib2","ldlib2","2","True","neoforge","","modrinth","PROJ","ldlib2-2.jar"\r\n',
      cache: dir,
    };
    assert.deepStrictEqual(outsideJars(['ldlib2'], given), [{ id: 'ldlib2', from: file, name: 'ldlib2-2.jar' }]);
    assert.throws(() => outsideJars(['other'], given), /Gradle has not downloaded A-B\.jar/);
    assert.throws(() => outsideJars(['third'], given), /names no third_modrinth_coord/);
  } finally {
    fs.rmSync(dir, { recursive: true, force: true });
  }
});

test('this repository names a download for every outside mod a suite mod requires', () => {
  const { SUITE_MODS } = require('./suite.js');
  const properties = fs.readFileSync(path.join(ROOT, 'suite', 'gradle.properties'), 'utf8');
  const ids = SUITE_MODS.flatMap((m) => Object.keys(m.requiresOutside || {}));
  assert.ok(ids.length > 0);
  for (const id of ids) assert.match(properties, new RegExp(`^${id}_modrinth_coord=maven\\.modrinth:`, 'm'));
});

test("only the twin workflow's server jobs accept Minecraft's licence, and nothing passes it on", () => {
  const code = (file) => fs.readFileSync(path.join(ROOT, file), 'utf8').split(/\r?\n/).filter((l) => !/^\s*(#|\/\/)/.test(l)).join('\n');
  const steps = code('.github/workflows/twin.yml').split(/\n(?= +- (?:name|uses):)/);
  const accepts = steps.filter((s) => /eula/i.test(s));
  assert.strictEqual(accepts.length, 1);
  assert.match(accepts[0], /\n +if: inputs\.job == 'suite-server' \|\| startsWith\(inputs\.job, 'faults-'\) \|\| startsWith\(inputs\.job, 'rows-'\)\n/);
  assert.match(accepts[0], /echo "eula=true" > "\$HOME\/faetouched-headless\/server\/eula\.txt"/);
  const r = spawnSync('git', ['grep', '-ilE', 'accept-eula|eula *= *true', '--', '.github', 'tools'], { cwd: ROOT, encoding: 'utf8' });
  assert.strictEqual(r.status, 0, r.stderr);
  for (const f of r.stdout.trim().split('\n').filter((x) => /^\.github\//.test(x))) assert.strictEqual(f, '.github/workflows/twin.yml');
  for (const f of ['tools/suite-server.js', 'tools/jobs.js', 'tools/github-twin.js']) assert.doesNotMatch(code(f), /eula/i, f);
});

console.log(`suite-server: ${passed} tests passed`);
