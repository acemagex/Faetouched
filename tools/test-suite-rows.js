// Unit tests for tools/suite-rows.js: which mods and rows a call runs, and how the server's words are judged. No server
// starts and nothing is built. Run with: node tools/test-suite-rows.js
'use strict';

const assert = require('assert');
const fs = require('fs');
const os = require('os');
const path = require('path');
const { parseArgs, packJar, chooseMods, rowsOf, serverCommand, rowWords, judge, TOLERATED } = require('./suite-rows.js');
const suite = require('./suite.js');
const headless = require('./headless-test.js');

const ROOT = path.resolve(__dirname, '..');
const SUITE = path.join(ROOT, 'suite');
let passed = 0;
function test(name, fn) {
  fn();
  passed++;
  console.log(`ok - ${name}`);
}
const ids = (o) => ({ suite: o.suite.map((m) => m.id), pack: o.pack });

test('a call names a mod, and what else it is given is refused if it is not known', () => {
  assert.deepStrictEqual(parseArgs(['effluvia', '--with', 'qualia', '--with', 'c2me', '--wait', '5', '--dry-run']),
    { mod: 'effluvia', with: ['qualia', 'c2me'], list: null, wait: 5, acceptEula: false, dryRun: true });
  for (const bad of [[], ['--with', 'qualia'], ['effluvia', 'qualia'], ['effluvia', '--with'], ['effluvia', '--with', '--dry-run'], ['effluvia', '--wait', 'x'], ['effluvia', '--list', '../x.json']]) {
    assert.throws(() => parseArgs(bad), Error, bad.join(' '));
  }
});

test('a mod brings what it requires, and one from the pack is told apart', () => {
  assert.deepStrictEqual(ids(chooseMods(parseArgs(['effluvia']), suite)), { suite: ['heddle', 'effluvia'], pack: [] });
  const both = ids(chooseMods(parseArgs(['effluvia', '--with', 'c2me', '--with', 'qualia']), suite));
  assert.deepStrictEqual([both.suite.slice().sort(), both.pack], [['effluvia', 'heddle', 'qualia'], ['c2me']]);
  assert.throws(() => chooseMods(parseArgs(['c2me']), suite), /no suite mod/);
});

test("a pack mod's jar comes from the mod list, and only if it is switched on", () => {
  const list = '"name","mod_ids","version","enabled","file"\r\n"One","one; one_more","1","True","one-1.jar"\r\n"Two","two","1","False","two-1.jar.disabled"\r\n';
  assert.strictEqual(packJar(list, 'one_more'), 'one-1.jar');
  for (const id of ['two', 'three', 'on']) assert.throws(() => packJar(list, id), /neither/);
  assert.match(packJar(fs.readFileSync(path.join(ROOT, 'reference', 'modlist.csv'), 'utf8'), 'c2me'), /^c2me-.*\.jar$/);
});

test("Effluvia's rows run with their property, and its times by themselves", () => {
  const all = rowsOf(parseArgs(['effluvia']), SUITE);
  assert.deepStrictEqual([path.basename(all.list), path.basename(all.again), all.jvmProps], ['world.json', 'world-again.json', ['effluvia.test=true']]);
  const times = rowsOf(parseArgs(['effluvia', '--list', 'times.json']), SUITE);
  assert.deepStrictEqual([path.basename(times.list), times.again], ['times.json', null]);
  assert.throws(() => rowsOf(parseArgs(['effluvia', '--list', 'none.json']), SUITE), /no testing\/none\.json/);
});

test('the server takes the arguments of every mod that has rows', () => {
  let mods = 0;
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'suite-rows-test-'));
  const [a, b] = ['a.jar', 'b.jar'].map((f) => path.join(dir, f));
  for (const f of [a, b]) fs.writeFileSync(f, '');
  for (const { id } of suite.SUITE_MODS) {
    if (!fs.existsSync(path.join(SUITE, id, 'testing', 'world.json'))) continue;
    const rows = rowsOf(parseArgs([id]), SUITE);
    const args = serverCommand({ acceptEula: false }, ['x.js', 'run', '--bare', '--extra-mod', a], [b], rows);
    const read = headless.parseArgs(args.slice(1));
    assert.strictEqual(read.bare, true);
    assert.deepStrictEqual(read.extraMods.map((f) => path.basename(f)), ['a.jar', 'b.jar']);
    assert.deepStrictEqual(read.jvmProps, rows.jvmProps);
    assert.strictEqual(path.resolve(read.commands), rows.list);
    assert.strictEqual(read.then === undefined || read.then === null ? null : path.resolve(read.then), rows.again);
    assert.ok(!read.acceptEula, 'the licence is accepted by nobody here');
    mods++;
  }
  fs.rmSync(dir, { recursive: true, force: true });
  assert.ok(mods > 1);
  assert.ok(serverCommand({ acceptEula: true }, [], [], rowsOf(parseArgs(['effluvia']), SUITE)).includes('--accept-eula'));
});

const out = (...lines) => `${lines.join('\n')}\n`;
const GOOD = ['PASS  The server starts: "Done" after 9 s', 'PASS  The second start: 1 commands finished on the same world', 'console commands: all 33 finished'];
const CLIENT = `FAIL  ${TOLERATED[0]}: net.minecraft.client.Options`;

test('a run passes only if every row did, before the restart and after', () => {
  const say = (status, stdout, more = {}) => judge({ status, stdout }, { outside: false, again: true, ...more }).exit;
  assert.strictEqual(say(0, out(...GOOD)), 0);
  assert.strictEqual(say(1, out(GOOD[0], 'FAIL  The console commands run: x', 'console commands: stopped at command 4 of 33')), 1);
  assert.strictEqual(say(1, out(GOOD[0], 'FAIL  The second start: [effluvia-test] reload FAIL', GOOD[2])), 1);
  assert.strictEqual(say(0, out(GOOD[0], GOOD[2])), 1, 'nothing said of the restart');
  assert.strictEqual(say(0, out(GOOD[0], GOOD[2]), { again: false }), 0);
  assert.strictEqual(say(1, out(...GOOD)), 1, 'a failure without a name');
  assert.strictEqual(say(75, ''), 75);
  assert.strictEqual(say(1, 'something else'), 2);
  assert.strictEqual(say(null, ''), 2);
});

test("a mod from outside is forgiven its own two checks, and nothing else", () => {
  const say = (outside, ...lines) => judge({ status: 1, stdout: out(...GOOD, ...lines) }, { outside, again: true });
  assert.strictEqual(say(true, CLIENT).exit, 0);
  assert.ok(say(true, CLIENT).lines.some((l) => l.startsWith('passed over')), 'it is told');
  assert.strictEqual(say(false, CLIENT).exit, 1);
  assert.strictEqual(say(true, CLIENT, 'FAIL  No crash report: crash-1.txt').exit, 1);
});

test('the rows\' own words are taken from the console', () => {
  assert.deepStrictEqual(rowWords('[12:00:00] [Server thread/INFO] [effluvia/]: [effluvia-test] tablecost ok: 64 cells\r\n[12:00:01] other\r\n'), ['[effluvia-test] tablecost ok: 64 cells']);
});

console.log(`${passed} tests passed`);
