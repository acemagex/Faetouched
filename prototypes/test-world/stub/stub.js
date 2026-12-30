// Stub test of the B-090 runner's flow (scheduling, timeouts, errors, rows, report, link, cut-off runs, kits).
// Usage: node prototypes/test-world/stub/stub.js [server_scripts/test_world folder]
// It fakes only what the runner touches (no Rhino, no game): it checks the runner's logic, not KubeJS's API names.
// Control: mutants.js breaks one behaviour at a time and expects this to fail on each.
'use strict';
const fs = require('fs');
const { tempDirTillExit } = require('../../../tools/temp.js');
const path = require('path');
const vm = require('vm');
const dir = process.argv[2] || path.join(__dirname, '../../../minecraft/kubejs/server_scripts/test_world');
let failures = 0;
const check = (cond, what) => { console.log((cond ? 'ok   ' : 'FAIL ') + what); if (!cond) failures++; };

function deep(name) {
  const fn = function () {};
  return new Proxy(fn, {
    get: (t, k) => (k === Symbol.toPrimitive ? () => name : k === 'toString' ? () => name : deep(name + '.' + String(k))),
    apply: () => deep(name + '()'),
    construct: () => deep('new ' + name),
  });
}

function makeServer(levelName) {
  const pd = new Map();
  const commands = [];
  const blockEntities = new Map();
  const be = (key) => {
    if (!blockEntities.has(key)) blockEntities.set(key, { items: {}, setItem(i, s) { this.items[i] = s; }, setChanged() {} });
    return blockEntities.get(key);
  };
  const level = (dim) => ({
    getDimension: () => dim,
    getSharedSpawnPos: () => ({ getX: () => 0, getY: () => -60, getZ: () => 0 }),
    getBlockEntity: (pos) => be(dim + ' ' + pos.key),
    // Chunks count as loaded from the server's tick 5 on, so a run waits a few ticks for its plots.
    getChunkSource: () => ({ getChunkNow: () => (server.tick >= 5 ? {} : null) }),
  });
  const levels = [level('minecraft:overworld'), level('minecraft:the_nether'), level('faetouched:testlab')];
  const server = {
    tick: 0, commands, blockEntities, messages: [],
    persistentData: {
      contains: (k) => pd.has(k), getString: (k) => pd.get(k), putString: (k, v) => pd.set(k, String(v)),
      putInt: (k, v) => pd.set(k, Number(v)), getInt: (k) => pd.get(k), remove: (k) => pd.delete(k), _map: pd,
    },
    getAllLevels: () => ({ iterator: () => { let i = 0; return { hasNext: () => i < levels.length, next: () => levels[i++] }; } }),
    getTickCount: () => server.tick,
    runCommandSilent: (c) => { commands.push(c); server.commandTicks.push(server.tick); return 1; },
    commandTicks: [],
    getWorldData: () => ({ getLevelName: () => levelName }),
    getServerDirectory: () => { throw new Error('Class not allowed'); },
    isDedicated: () => false,
    getPlayerList: () => ({ getPlayers: () => ({ size: () => 1, get: () => ({ sendSystemMessage: (m) => server.messages.push(m) }) }) }),
  };
  return server;
}

function text(s) {
  const o = { s: String(s), click: null, copy: null };
  ['gold', 'white', 'aqua', 'gray', 'underlined', 'green', 'red', 'yellow'].forEach((k) => { o[k] = () => o; });
  o.clickOpenFile = (p) => { o.click = p; return o; };
  o.clickCopy = (p) => { o.copy = p; return o; };
  o.clickSuggestCommand = (c) => { o.suggest = c; return o; };
  o.hover = () => o;
  return o;
}

// One script copy: its own context, its own handlers, the files evaluated in order.
const said = (m) => (m.parts || []).map((p) => p.s).join('');

function loadCopy(files, writes, textOverride) {
  const handlers = {};
  const on = (ev) => (fn) => { handlers[ev] = fn; };
  const ctx = {
    console: { info: (s) => ctx._log.push(s) }, _log: [],
    Java: { loadClass: (n) => (n === 'net.minecraft.core.BlockPos' ? function (x, y, z) { this.key = x + ',' + y + ',' + z; } : deep(n)) },
    ServerEvents: { loaded: on('loaded'), tick: on('tick'), commandRegistry: on('commands') },
    PlayerEvents: { loggedIn: on('loggedIn') },
    JsonIO: { write: (p, json) => writes.push({ p: String(p), json }) },
    Text: textOverride || { of: text, empty: () => text(''), joinSep: (sep, parts) => ({ parts }) },
    Platform: { isLoaded: () => true },
  };
  vm.createContext(ctx);
  files.forEach((f) => vm.runInContext(fs.readFileSync(f, 'utf8'), ctx, { filename: f }));
  ctx._handlers = handlers;
  return ctx;
}

const runner = path.join(dir, 'runner.js');
const synthetic = path.join(tempDirTillExit('tw-stub-'), 'synthetic-tests.js');
fs.writeFileSync(synthetic, `
var TEST_WORLD_TESTS = typeof TEST_WORLD_TESTS == 'undefined' ? {} : TEST_WORLD_TESTS
TEST_WORLD_TESTS['T1'] = { id: 'T1', run: function (t) { t.after(50, function () { t.pass('fine') }) } }
TEST_WORLD_TESTS['T2'] = { id: 'T2', run: function (t) { throw new Error('boom') } }
TEST_WORLD_TESTS['T3'] = { id: 'T3', run: function (t) { var n = 0; t.poll(10, function () { n++; if (n < 3) return false; t.row('a', 'pass'); t.row('b', 'needs your judgment', 'look'); t.fromRows('is it tolerable?'); return true }) } }
TEST_WORLD_TESTS['T4'] = { id: 'T4', timeout: 200, run: function (t) { t.after(1000, function () { t.pass('too late') }) } }
TEST_WORLD_TESTS['T5'] = { id: 'T5', run: function (t) { t.after(5, function () { t.row('r', 'fail', 'bad'); t.row('s', 'pass'); t.fromRows() }) } }
TEST_WORLD_TESTS['T6'] = { id: 'T6', requires: ['spike-b'], run: function (t) { t.pass() } }
TEST_WORLD_TESTS['T7'] = { id: 'T7', timeout: 100, cleanup: function (t) { t.cmd('say cleaned T7') }, run: function (t) { t.server.persistentData.putString('tw_stub_flag', '1') } }
TEST_WORLD_TESTS['T8'] = { id: 'T8', cleanup: function (t) { t.cmd('say cleaned T8') }, run: function (t) { t.after(3, function () { throw new Error('late boom') }) } }
var TEST_WORLD_RESTORES = typeof TEST_WORLD_RESTORES == 'undefined' ? {} : TEST_WORLD_RESTORES
TEST_WORLD_RESTORES['tw_stub_flag'] = ['say restored']
TEST_WORLD_TESTS['T9'] = { id: 'T9', title: 'a player check with no run' }
TEST_WORLD_TESTS['T10'] = { id: 'T10', kit: [{ id: 'minecraft:stone', count: 1 }], run: function (t) { t.pass() } }
TEST_WORLD_TESTS['T12'] = { id: 'T12', run: function (t) { t.after(2, function () { t.done('needs a player', 'old habit') }) } }
TEST_WORLD_TESTS['T13'] = { id: 'T13', run: function (t) { t.after(2, function () { t.row('a', 'pass'); t.row('b', 'needs a player', 'old row'); t.fromRows() }) } }
TEST_WORLD_TESTS['T14'] = { id: 'T14', title: 'far away', where: 'overworld', watch: false, visit: { dimension: 'minecraft:overworld', x: 500, y: 64, z: 0 }, expect: 120, run: function (t) { t.after(3, function () { t.pass() }) } }
var TEST_WORLD_MODULES = typeof TEST_WORLD_MODULES == 'undefined' ? {} : TEST_WORLD_MODULES
TEST_WORLD_MODULES['Q'] = { name: 'quiet', on: false, why: 'finished' }
TEST_WORLD_TESTS['Q1'] = { id: 'Q1', title: 'switched off', expect: 900, run: function (t) { t.after(2, function () { t.pass('ran') }) } }
TEST_WORLD_TESTS['T11'] = { id: 'T11', title: 'judge me', run: function (t) { t.after(7, function () { t.data({ entries: 11 }); t.judgment('Can you live with 11 lines?', { gauge: 64 }) }) } }
`);
const files = [runner, synthetic];
// What /testworld start (req 'all') and /testworld watch start (req 'watch:all') leave for the tick handler.
const request = (server, req) => server.persistentData.putString('faetouched_testworld_request', req);
const player = (sink) => ({ sendSystemMessage: (m) => sink.push(m), getGameProfile: () => ({ getName: () => 'Dev' }) });

// --- A plain run (/testworld start): all at once ---
{
  const server = makeServer('Test: World/1');
  const writes = [];
  const a = loadCopy(files, writes);
  a._handlers.loaded({ server });
  for (server.tick = 1; server.tick < 100; server.tick++) a._handlers.tick({ server });
  check(!server.persistentData.contains('faetouched_testworld_request') && !server.persistentData.contains('faetouched_testworld_report') && server.commands.length === 0, 'loading a test world starts nothing (the author\'s call)');
  const asked = server.tick;
  request(server, 'all');
  for (; server.tick < 500; server.tick++) a._handlers.tick({ server });
  const firstFill = server.commands.findIndex((c) => / run fill /.test(c));
  check(firstFill >= 0 && server.commandTicks[firstFill] - asked <= 6, 'with the plots loaded, the tests start within a few ticks, not after a fixed wait: ' + (server.commandTicks[firstFill] - asked) + ' ticks');
  const report = JSON.parse(server.persistentData.getString('faetouched_testworld_report'));
  const by = Object.fromEntries(report.tests.map((t) => [t.id, t]));
  check(report.finished != null, 'the run finished');
  check(by.T1.status === 'pass', 'T1 passes after its delay: ' + by.T1.status);
  check(by.T2.status === 'error' && /boom/.test(by.T2.note), 'T2 throws and is an error: ' + by.T2.status + ' ' + by.T2.note);
  check(by.T3.status === 'needs your judgment' && by.T3.rows.length === 2, 'T3 from rows with a judgment row asks for judgment: ' + by.T3.status);
  check(by.T4.status === 'fail' && /timed out/.test(by.T4.note), 'T4 times out: ' + by.T4.status + ' ' + by.T4.note);
  check(by.T5.status === 'fail', 'T5 from rows with a failed row is fail: ' + by.T5.status);
  check(by.T6.status === 'skipped' && /spike-b/.test(by.T6.note), 'T6 behind a closed gate is skipped: ' + by.T6.note);
  check(by.T9.status === 'error' && /rule 1/.test(by.T9.note) && !by.T9.auto, 'rule 1: a test with no run(t) is refused: ' + by.T9.note);
  check(by.T10.status === 'error' && /rule 1/.test(by.T10.note) && /kit/.test(by.T10.note), 'rule 1: a test with a kit is refused: ' + by.T10.note);
  check(by.T11.status === 'needs your judgment' && by.T11.note === 'Can you live with 11 lines?' && by.T11.data.entries === 11 && by.T11.data.gauge === 64, 'a judgment carries its question and its data: ' + JSON.stringify(by.T11.data));
  check(!server.commands.some((c) => /minecraft:chest replace|oak_sign/.test(c)), 'no kit chests are placed');
  check(by.T12.status === 'error' && /unknown status "needs a player"/.test(by.T12.note), 'an unknown end status becomes an error: ' + by.T12.status + ' ' + by.T12.note);
  check(by.T13.status === 'error' && by.T13.rows[1].status === 'error' && /unknown status/.test(by.T13.rows[1].note), 'an unknown row status becomes an error row, and the test an error: ' + by.T13.status);
  const ran = (s) => server.commands.filter((c) => c.endsWith('run say ' + s)).length;
  check(by.T7.status === 'fail' && ran('cleaned T7') === 1, 'cleanup runs once on a timeout: ' + ran('cleaned T7'));
  check(by.T8.status === 'error' && ran('cleaned T8') === 1, 'cleanup runs once on a throw in a later step: ' + ran('cleaned T8'));
  check(by.T1.plot && by.T2.plot && by.T1.plot.x !== by.T2.plot.x, 'each lab test gets its own plot');
  check(!server.persistentData.contains('faetouched_testworld_running'), 'the running flag is cleared');
  const latest = writes.filter((w) => w.p.endsWith('/latest.json'));
  const runs = writes.filter((w) => w.p.includes('/runs/'));
  check(latest.length > 0 && latest[0].p === 'local/test-world/Test_ World_1/latest.json', 'latest.json written under local/test-world/<world>: ' + (latest[0] || {}).p);
  check(runs.length === 1, 'one history copy written at the end: ' + runs.length);
  const texts = server.messages.map(said);
  check(texts.length > 0 && /This is a test world\. 11 tests are running, about 2 min\. Nothing needs doing/.test(texts[0]), 'the first message says what is happening and that nothing needs doing: ' + texts[0]);
  check(texts.length > 0 && !/judgment|need you/.test(texts[0]), 'the start lists no checks for the player');
  check(!server.commands.some((c) => / run tp /.test(c)) && !texts.some((t) => /Next: /.test(t)), 'a plain run moves nobody and announces no tests one by one');
  const progress = texts.filter((t) => /automatic tests done\.$/.test(t));
  check(progress.length === 11 && /11 of 11 automatic tests done/.test(progress[10]), 'one progress line per automatic test, counting up: ' + progress.length);
  check(texts.some((t) => /^\[Test world\] T4 \(\): fail\./.test(t)), 'a progress line gives the test and its status');
  const links = server.messages.filter((m) => (m.parts || []).some((p) => p.click));
  check(links.length === 1 && /All tests finished/.test(said(links[0])), 'one results link, at the end: ' + links.length);
  const judged = texts.filter((t) => /Your judgment, /.test(t));
  // Tests report in id order, as text: T11 sorts before T3.
  check(judged.length === 2 && /T11: Can you live with 11 lines\?/.test(judged[0]) && /T3: is it tolerable\?/.test(judged[1]),'the end gives each judgment waiting, with its question: ' + judged.join(' | '));
  const parts = links[0].parts;
  check(parts.some((p) => p.click === 'local/test-world/Test_ World_1/latest.json'), 'the line opens the results file');
  check(parts.some((p) => p.copy === 'minecraft/local/test-world/Test_ World_1/latest.json'), 'the copy link falls back to a relative path when the directory is hidden');
  const loads = server.commands.filter((c) => /forceload add/.test(c)).length;
  const unloads = server.commands.filter((c) => /forceload remove/.test(c)).length;
  check(loads === unloads && loads === 10,'every plot force-loaded is let go: ' + loads + ' added, ' + unloads + ' removed');
  // Join messages.
  const joined = [];
  a._handlers.loggedIn({ server, player: player(joined) });
  check(joined.length === 5 && joined[0].parts.some((p) => p.click) && /Your judgment, T11/.test(said(joined[1])) && /\/testworld start runs its 14 tests at once/.test(said(joined[3])) && /Switched off as finished: quiet \(Q\)/.test(said(joined[4])), 'a join after a run gets the link, the judgments waiting, how to start a run and what is switched off: ' + joined.map(said).join(' | '));
}

// --- A watched run (/testworld watch start): one at a time, players taken to each ---
{
  const server = makeServer('w6');
  const writes = [];
  const a = loadCopy(files, writes);
  request(server, 'watch:all');
  const mid = [];
  for (server.tick = 1; server.tick < 3000; server.tick++) {
    a._handlers.tick({ server });
    if (server.tick === 300) a._handlers.loggedIn({ server, player: player(mid) });
  }
  const report = JSON.parse(server.persistentData.getString('faetouched_testworld_report'));
  const texts = server.messages.map(said);
  check(report.finished != null && report.watch === true, 'the watched run finishes and is marked as watched');
  check(/This is a test world\. 11 tests run one after another, about \d+ min in all\. You are taken to each one's setup before it starts, to watch; nothing needs doing/.test(texts[0]), 'its first message says so: ' + texts[0]);
  const order = texts.map((t) => { const s = t.match(/^\[Test world\] Next: (\S+)/); const e = t.match(/^\[Test world\] (T\d+) \(/); return s ? 'start ' + s[1] : e ? 'end ' + e[1] : null }).filter(Boolean);
  const autos = report.tests.filter((t) => t.auto).map((t) => t.id);
  const expected = [].concat(...autos.map((id) => ['start ' + id, 'end ' + id]));
  check(JSON.stringify(order) === JSON.stringify(expected), 'tests run one at a time in id order, each announced before it starts and ended before the next: ' + order.join(', '));
  const tps = server.commands.filter((c) => / run tp @a /.test(c));
  const T1 = report.tests.find((t) => t.id === 'T1');
  check(tps.length === autos.length, 'everyone is taken somewhere before every test: ' + tps.length + ' of ' + autos.length);
  check(tps.includes('execute in faetouched:testlab run tp @a ' + (T1.plot.x + 8.5) + ' -60 14.5 180 20'), 'a lab test\'s watch spot is its plot\'s floor, facing the rig');
  check(tps.includes('execute in minecraft:overworld run tp @a 0.5 -60 0.5') && texts.some((t) => /Next: T14 .*needs nobody near it, so you wait at spawn: about 2 min/.test(t)), 'a test with watch: false keeps players at spawn and says why');
  check(mid.length === 2 && /Switched off as finished/.test(said(mid[1])) && /tests are done; the rest run one after another/.test(said(mid[0])) && server.commands.some((c) => / run tp Dev /.test(c)), 'joining mid-run gives progress and takes the player to the test that is on: ' + said(mid[0] || {}));
}

// --- A run cut off by a reload: the old copy stops ticking, a new copy notices ---
{
  const server = makeServer('w');
  const writes = [];
  const a = loadCopy(files, writes);
  request(server, 'T7');
  // Past the start delay (40 ticks), so T7 has set its restore flag before the cut.
  for (server.tick = 1; server.tick < 50; server.tick++) a._handlers.tick({ server });
  const b = loadCopy(files, writes);
  for (; server.tick < 200; server.tick++) b._handlers.tick({ server });
  const report = JSON.parse(server.persistentData.getString('faetouched_testworld_report'));
  check(report.finished != null && report.tests.some((t) => /cut off/.test(t.note)), 'a cut-off run is closed with its running tests marked');
  check(!server.persistentData.contains('faetouched_testworld_running'), 'and its running flag cleared');
  check(server.commands.includes('say restored') && !server.persistentData.contains('tw_stub_flag'), 'and the cut-off test\'s restore list is applied at once');
}

// --- A run cut off by a new run: the running tests' cleanups run ---
{
  const server = makeServer('w3');
  const writes = [];
  const a = loadCopy(files, writes);
  request(server, 'T7');
  for (server.tick = 1; server.tick < 45; server.tick++) a._handlers.tick({ server });
  server.persistentData.putString('faetouched_testworld_request', 'all');
  a._handlers.tick({ server });
  const cleaned = server.commands.filter((c) => c.endsWith('run say cleaned T7')).length;
  check(cleaned === 1, 'a test cut off by a new run is cleaned up: ' + cleaned);
}

// --- Two copies ticking at once must not run tests twice ---
{
  const server = makeServer('w2');
  const writes = [];
  const a = loadCopy(files, writes);
  const b = loadCopy(files, writes);
  request(server, 'all');
  for (server.tick = 1; server.tick < 400; server.tick++) { a._handlers.tick({ server }); b._handlers.tick({ server }); }
  const starts = a._log.concat(b._log).filter((l) => /starting/.test(l)).length;
  const cut = a._log.concat(b._log).filter((l) => /cut off/.test(l)).length;
  check(starts === 1 && cut === 0, 'with two ticking copies one run starts and none is called cut off: ' + starts + ' starts, ' + cut + ' cut off');
}

// --- Joining mid-run: told what is happening and how far along it is ---
{
  const server = makeServer('w4');
  const writes = [];
  const a = loadCopy(files, writes);
  const early = [];
  a._handlers.loaded({ server });
  a._handlers.loggedIn({ server, player: player(early) });
  check(early.length === 2 && /This is a test world\. \/testworld start runs its 14 tests at once \(about 2 min\); \/testworld watch start runs them one after another/.test(said(early[0])), 'a join with no run on is told the two commands, counting only modules that are on: ' + said(early[0] || {}));
  check(early.length === 2 && early[0].parts.some((p) => p.s === '/testworld watch start'), 'the commands are their own parts, to click');
  check(early.length === 2 && /Switched off as finished: quiet \(Q\)\. To run one anyway: \/testworld start Q/.test(said(early[1])) && early[1].parts.some((p) => p.suggest === '/testworld start Q'), 'and one line names the switched-off modules and how to run one: ' + said(early[1] || {}));
  request(server, 'all');
  for (server.tick = 1; server.tick < 120; server.tick++) a._handlers.tick({ server });
  const mid = [];
  a._handlers.loggedIn({ server, player: player(mid) });
  check(mid.length === 2 && /\d+ of 11 tests are done; the rest are running/.test(said(mid[0])) && !server.commands.some((c) => / run tp /.test(c)), 'a join mid-run (plain) gets progress and is not moved: ' + said(mid[0]));
}

// --- A chat message that fails to build must not stop the run ---
{
  const server = makeServer('w5');
  const writes = [];
  const broken = { of: text, empty: () => text(''), joinSep: () => { throw new Error('chat broke'); } };
  const a = loadCopy(files, writes, broken);
  request(server, 'watch:all');
  for (server.tick = 1; server.tick < 3000; server.tick++) a._handlers.tick({ server });
  const report = JSON.parse(server.persistentData.getString('faetouched_testworld_report'));
  check(report.finished != null && a._log.some((l) => /a chat message failed/.test(l)), 'with chat broken a watched run still finishes, and the failure is logged');
}

// --- A watched run whose watch spot can't be found: that test is an error and the run goes on to the end ---
{
  const server = makeServer('w7');
  const it = server.getAllLevels().iterator();
  while (it.hasNext()) { const l = it.next(); if (l.getDimension() === 'minecraft:overworld') l.getSharedSpawnPos = () => { throw new Error('no spawn'); }; }
  const writes = [];
  const a = loadCopy(files, writes);
  // T14 sorts before T5 (ids sort as text), so T5 is queued behind the failed setup and must still start and end.
  request(server, 'watch:T14,T5');
  for (server.tick = 1; server.tick < 600; server.tick++) a._handlers.tick({ server });
  const report = JSON.parse(server.persistentData.getString('faetouched_testworld_report'));
  const by = Object.fromEntries(report.tests.map((t) => [t.id, t]));
  check(by.T14.status === 'error' && /could not set it up for watching/.test(by.T14.note) && by.T5.started && by.T5.status === 'fail' && report.finished != null, 'a watch setup that throws ends that test as an error and the next queued test still runs: ' + by.T14.status + ', ' + by.T5.status);
}

// --- Modules (rule 4): an off module stays out of a plain run; naming its id or its module runs it ---
{
  const runWith = (req) => {
    const server = makeServer('m-' + req);
    const writes = [];
    const a = loadCopy(files, writes);
    request(server, req);
    for (server.tick = 1; server.tick < 3000; server.tick++) a._handlers.tick({ server });
    return { server, report: JSON.parse(server.persistentData.getString('faetouched_testworld_report')) };
  };
  const plain = runWith('all');
  const plainIds = plain.report.tests.map((t) => t.id);
  check(!plainIds.includes('Q1') && plainIds.includes('T1'), 'a plain run leaves out the switched-off module and keeps a test with no module line: ' + plainIds.join(','));
  check(plain.report.off.length === 1 && plain.report.off[0].module === 'Q' && plain.report.off[0].why === 'finished', 'the results file names the switched-off module once, with why: ' + JSON.stringify(plain.report.off));
  check(plain.server.messages.map(said).some((t) => /Switched off as finished: quiet \(Q\)/.test(t)), 'the start message names it once');
  check(!plain.server.messages.map(said).some((t) => /Q1/.test(t)), 'and never lists its tests one by one');
  const byId = runWith('Q1');
  check(byId.report.tests.length === 1 && byId.report.tests[0].id === 'Q1' && byId.report.tests[0].status === 'pass' && byId.report.off.length === 0, 'naming a test id runs it even when its module is off');
  const byModule = runWith('Q');
  check(byModule.report.tests.length === 1 && byModule.report.tests[0].status === 'pass', 'naming a module runs its tests even when it is off');
}

// --- A plain run whose every test is skipped at once still names the switched-off modules ---
{
  const only = path.join(path.dirname(synthetic), 'gated-only.js');
  fs.writeFileSync(only, `
var TEST_WORLD_TESTS = {}
var TEST_WORLD_MODULES = typeof TEST_WORLD_MODULES == 'undefined' ? {} : TEST_WORLD_MODULES
TEST_WORLD_MODULES['Q'] = { name: 'quiet', on: false, why: 'finished' }
TEST_WORLD_TESTS['Q1'] = { id: 'Q1', run: function (t) { t.pass() } }
TEST_WORLD_TESTS['G1'] = { id: 'G1', requires: ['spike-b'], run: function (t) { t.pass() } }
`);
  const server = makeServer('gated');
  const writes = [];
  const a = loadCopy([runner, only], writes);
  request(server, 'all');
  for (server.tick = 1; server.tick < 20; server.tick++) a._handlers.tick({ server });
  const texts = server.messages.map(said);
  check(texts.some((t) => /All tests finished \(1 skipped\)/.test(t)) && texts.some((t) => /Switched off as finished: quiet \(Q\)/.test(t)), 'a run that ends at once still names the switched-off modules: ' + texts.join(' | '));
  check(a._log.some((l) => /starting \(all\).*switched off: Q/.test(l)), 'and the log line says which modules a run left out');
}

// --- A normal world: nothing happens ---
{
  const server = makeServer('normal');
  server.getAllLevels = () => ({ iterator: () => { const ls = [{ getDimension: () => 'minecraft:overworld' }]; let i = 0; return { hasNext: () => i < ls.length, next: () => ls[i++] }; } });
  const writes = [];
  const a = loadCopy(files, writes);
  a._handlers.loaded({ server });
  for (server.tick = 1; server.tick < 100; server.tick++) a._handlers.tick({ server });
  a._handlers.loggedIn({ server, player: { sendSystemMessage: () => server.messages.push('x') } });
  check(server.commands.length === 0 && writes.length === 0 && server.messages.length === 0 && server.persistentData._map.size === 0, 'a normal world: no command, file, message or saved data');
}

console.log(failures ? failures + ' FAILED' : 'all passed');
process.exit(failures ? 1 : 0);
