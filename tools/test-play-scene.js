// Tests tools/play-scene.js without a game: node tools/test-play-scene.js [--faults]
//
// The first half asks its parts. The second, on Windows alone, plays whole runs in a made-up clone: the real tools, a
// test pack of empty jars, a Gradle that only lays jars down, and a runner that stands in for the game. It starts no
// Java and takes no turn, since its home folder is made up too. --faults plants mistakes in the clone's copy of the
// script, one by one, and each must be found.
'use strict';
const assert = require('assert');
const fs = require('fs');
const path = require('path');
const { spawn, spawnSync } = require('child_process');
const { tempDir } = require('./temp.js');
const scene = require('./play-scene.js');
const setup = require('./dev-setup.js');

const ROOT = path.resolve(__dirname, '..'), FAULTS = process.argv.includes('--faults');
let passed = 0, failed = 0;
async function test(name, fn) {
  try { await fn(); passed++; } catch (e) { failed++; process.exitCode = 1; console.error(`FAILED: ${name}\n${e.stack.split('\n').slice(0, 12).join('\n')}`); }
}
const refused = (argv, scenes) => { try { scene.parse(argv, scenes); } catch (e) { assert(e instanceof scene.Over, e.stack); assert.strictEqual(e.verdict, 'NOT RUN'); return e.message; } return assert.fail(`taken: ${argv.join(' ')}`); };

async function parts(tmp) {
  await test('the list: each row whole, its commands scripts of this repository', () => {
    const rows = scene.readList(), names = rows.map((r) => r.name);
    assert.strictEqual(new Set(names).size, names.length, 'a name twice');
    for (const must of ['start', 'fresh-world', 'small-trellis', 'small-wicket-door', 'pack-door']) assert(names.includes(must), must);
    for (const r of rows) {
      assert.deepStrictEqual(scene.parse([r.name, ...(r.pack === false ? [] : ['--pack', 'p'])], rows).scene, r);
      assert(r.plays && r.passed && r.minutes > 0 && r.minutes <= 60 && r.keep.length, r.name);
      for (const s of scene.commands(r, { work: 'W', memory: 1 })) {
        assert(/^(prototypes|tools)[\\/]/.test(path.relative(ROOT, s[0])) && fs.existsSync(s[0]), `${r.name}: ${s[0]}`);
        assert(!s.some((a) => /[{}]/.test(a)), `${r.name}: a place was not filled in: ${s}`);
        assert(!s.some((a) => /accept/.test(a)), `${r.name}: nobody is answered for`);
        for (const a of s.slice(1)) if (a.startsWith('prototypes/')) assert(fs.existsSync(path.join(ROOT, a)), a);
      }
      assert(r.render === undefined || (r.memory && Number.isInteger(r.render) && r.render >= 4 && r.render <= 16), `${r.name}: render`);
      // a runner that asks for a turn asks only where the PC has a line, or the scene can't be played anywhere else (small-tiny, 2027-01-01)
      for (const s of r.steps.filter((x) => x[0].startsWith('prototypes/'))) {
        const text = fs.readFileSync(path.join(ROOT, s[0]), 'utf8');
        assert(!/WHOLE_ENV|FAETOUCHED_WHOLE_TURN/.test(text) || text.includes("'.faetouched-headless'"), `${r.name}: asks for a turn without a look whether this PC has a line`);
      }
      // a runner that lends a castle needs a server, and the row must say so
      const lends = r.steps.some((s) => /wicket-(title|doorway)|lobby-door/.test(s[0]) && !s.includes('others-alone-shaded'));
      assert.strictEqual(!!r.castle, lends, `${r.name}: castle`);
      // no time is judged there, and the row says so
      if (r.castle) assert(r.steps.at(-1).includes('--times-told') && /How long/.test(r.not), `${r.name}: times`);
      // a small client may share the computer, and then says how much it takes; a scene of the whole pack plays alone
      assert.strictEqual(r.gb === undefined, r.memory !== undefined, `${r.name}: gb or memory`);
      if (r.gb !== undefined) assert(r.name.startsWith('small-') && r.gb >= 2 && r.gb <= 12, `${r.name}: gb`);
      // a small runner that can play with the pack's shaders names their folder. Whether this row does, somebody read in it: true or false
      const canShade = r.gb !== undefined && r.steps.some((s) => s[0].startsWith('prototypes/') && fs.readFileSync(path.join(ROOT, s[0]), 'utf8').includes("'shaderpacks'"));
      assert(!canShade || typeof r.shaders === 'boolean', `${r.name}: shaders, true or false`);
    }
  });
  await test('a castle\'s scene tells its times and fails on everything else', () => {
    const { TIMES, onlyLate } = require('../prototypes/wicket-title/times.js'), src = path.join(ROOT, 'prototypes/wicket-title/mod/src/wicketlook');
    const java = fs.readdirSync(src).filter((f) => f.endsWith('.java')).map((f) => fs.readFileSync(path.join(src, f), 'utf8')).join('\n');
    for (const t of TIMES) assert(java.includes(`${t}"`), `no fact of the test mod ends with: ${t}`);
    const late = (name, detail, ok = false) => onlyLate({ name, ok, detail });
    assert(late('door, the way out: back within 5 s', '8435 ms') && late('waiting: unseen, the world goes on', '22 ticks of 40') && late('in the castle: the world goes on, and they live in it', '31 ticks of 60, and they 30'));
    assert(!late('waiting: unseen, the world goes on', '0 ticks of 40') && !late('in the castle: the world goes on, and they live in it', '31 ticks of 60, and they 0'), 'a world that stands still is no slow one');
    assert(!late('door: within a second', '-4 ms') && !late('door: it answers at once', 'NOTHING') && !late('door, the way out: back within 5 s', '8435 ms', true));
  });
  await test('the castle\'s switch: that line alone, and the line ends stay', () => {
    const castle = require('./castle-switch.js'), text = '#Whether castle = true\r\ncastle = true\r\nheap_mb = 2560\r\n', off = text.replace('\ncastle = true', '\ncastle = false');
    assert.deepStrictEqual([castle.set(text, false), castle.set(off, true), castle.set(off, false)], [off, text, off]);
    assert.deepStrictEqual([castle.set('', false), castle.set('heap_mb = 1\n', true)], ['castle = false\n', 'castle = true\nheap_mb = 1\n']);
    assert.deepStrictEqual([text, off, '', 'castle = true # yes'].map(castle.isOn), [true, false, false, true]);
    const file = path.join(tmp, 'wicket-client.toml');
    assert.strictEqual(castle.off(file), false);
    assert(!fs.existsSync(file), 'a game without Wicket gets no file of it');
    fs.writeFileSync(file, text);
    assert.deepStrictEqual([castle.off(file), fs.readFileSync(file, 'utf8'), castle.off(file)], [true, off, false]);
  });
  await test('a request brings no command', () => {
    for (const bad of [[], [''], ['../x'], ['start;calc'], ['start calc'], ['Start'], ['start\n'], ['-start'], ['start-'], ['a'.repeat(41)], ['constructor'], ['toString'], ['--pack', 'p']]) refused(bad);
    for (const bad of [['--run', 'x'], ['--pack'], ['--pack', '--memory'], ['--pack', 'a', '--pack', 'b'], ['x', '--pack'], ['--pack', 'p', '--memory', '6144;calc'], ['--pack', 'p', '--memory', '1024'], ['--pack', 'p', '--memory', '99999'],
      ['--pack', 'p', '--java', '-XX:OnError=calc'], ['--pack', 'p', '--java', 'toString'], ['--memory', '6144']]) refused(['start', ...bad]);
    for (const bad of ['3000', '4095', '12289']) assert(/4096 to 12288/.test(refused(['start', '--pack', 'p', '--memory', bad])), bad);
    const small = scene.parse(['small-photon', '--pack', 'p', '--memory', '6144', '--java', 'zgc']);
    assert.deepStrictEqual([small.memory, small.java], [null, null], 'a small client keeps its own, and the fixed command still works');
    const got = scene.parse(['start', '--memory', '4096', '--java', 'zgc', '--pack', 'p']);
    assert.deepStrictEqual([got.memory, got.java, got.pack], [4096, 'zgc', path.resolve('p')]);
  });
  await test('the commit names the scene', () => {
    const file = path.join(tmp, 'play.txt'), rows = scene.readList(), ask = () => scene.parse(['--pack', 'p', '--memory', '5000'], rows, file);
    assert.throws(ask, /no trials\/play\.txt/);
    for (const text of ['start', '# why\r\n\r\n  start \r\n', String.fromCharCode(0xfeff) + 'start\n']) { fs.writeFileSync(file, text); assert.deepStrictEqual([ask().scene.name, ask().memory], ['start', 5000]); }
    for (const [text, why] of [['', /names 0/], ['start\nfresh-world', /names 2/], ['start --pack x', /small letters/], ['../start', /small letters/], ['nothing', /no scene of that name/]]) { fs.writeFileSync(file, text); assert.throws(ask, why); }
  });
  await test('as much memory as the game may take must be free', () => {
    assert.throws(() => scene.checkFree(6144, 6143 * 2 ** 20), /only 6143 MB/);
    scene.checkFree(6144, 6144 * 2 ** 20);
  });
  await test('texts lose names and folders, however they are written', () => {
    const w = scene.cleaner({ folders: { clone: 'C:\\Users\\mira.k\\test clone', home: 'C:\\Users\\mira.k' }, names: ['mira.k', 'DESK-77', 'ab'] });
    const same = (from, to) => { assert.strictEqual(w.clean(from), to); assert(!w.left(w.clean(from)), from); };
    same('at C:\\Users\\mira.k\\test clone\\suite\\a.txt', 'at <clone>\\suite\\a.txt');
    same('file:///C:/Users/mira.k/test%20clone/x', 'file:///<clone>/x');
    same('"C:\\\\Users\\\\mira.k\\\\test clone\\\\x"', '"<clone>\\\\x"');
    same('c:/users/MIRA.K/other', '<home>/other');
    same('C:\\Users\\MIRA~1.K\\AppData\\x', '<home>\\AppData\\x');
    same('user mira.k on desk-77, and ab stays', 'user <name> on <name>, and ab stays');
    same('D:\\Games\\Prism\\libraries\\a.jar and C:\\Program Files\\Java\\bin\\java.exe', '<path>/a.jar and <path>/java.exe');
    same('D:\\Kowalski Stuff\\jdk 21\\bin\\java.exe is', '<path>/java.exe is');
    same('a\\nE:\\\\Secret\\\\Place', 'a\\n<path>/Place');
    same('\\\\SOMEBODYS-GAMIN\\Memory\\Free,x', '<machine>\\Memory\\Free,x');
    same('waiting: build-1 by pid 77 (a name)\nnext', '<a line about other work on this PC>\nnext');
    same('NOT STARTED, too big to measure beside: Diary.exe 4 GB', 'NOT STARTED, too big to measure beside: <a program>');
    assert.strictEqual(scene.cleaner({ folders: { prism: 'D:\\' } }).clean('D:\\Secret\\Place'), '<path>/Place', 'a whole drive is no folder to name');
    same('https://aka.ms/x 12:30:05 minecraft:stone admira.kind', 'https://aka.ms/x 12:30:05 minecraft:stone admira.kind');
    same('java --accessToken eyAbC.12 --uuid=77-a --version x', 'java --accessToken <left out> --uuid=<left out> --version x');
    same('["--accessToken", "abc"] bearer eyJhbGciOiJIUzI1.eyJ4IjoxfQ.a-b_c!', '["--accessToken", "<left out>"] bearer <left out>!');
    assert(w.left('E:\\x') && w.left('by MIRA.K') && !w.left('https://x.y/z'));
  });
  await test('only texts and the scene\'s own pictures, within the limit', () => {
    const from = path.join(tmp, 'from'), to = path.join(tmp, 'to'), png = Buffer.concat([Buffer.from([0x89, 0x50, 0x4e, 0x47, 13, 10, 26, 10]), Buffer.alloc(1000)]);
    const put = (f, data) => { const at = path.join(from, f); fs.mkdirSync(path.dirname(at), { recursive: true }); fs.writeFileSync(at, data); };
    put('a.txt', 'by mira'); put('run/logs/latest.log', 'x'); put('run/results.jsonl', '{}'); put('run/run.json', '{}'); put('run/phases.csv', 'x'); put('run/frames.bin', png); put('run/other.bin', png); put('run/programs.csv', 'Diary.exe'); put('run/kubejs/server.log', 'x'); put('run/kubejs/server_scripts/a.txt', 'x'); put('run/shots/1.png', png); put('run/look/shots/deep/2.png', png);
    put('run/shots/false.png', 'MZ no picture'); put('run/icon.png', png); put('run/shots/cast.spellfx', 'x'); put('run/mods/a.txt', 'x'); put('run/mods/a.jar', 'x'); put('run/kubejs/assets/shots/3.png', png);
    put('run/saves/w/level.dat', 'x'); put('run/options.txt', 'x'); put('run/usercache.json', '[]'); put('run/dump.hprof', 'x'); put('.cache/a.txt', 'x');
    const words = scene.cleaner({ names: ['mira'] });
    const stayed = scene.gather([{ dir: from, as: 'r' }, { dir: path.join(tmp, 'missing'), as: 'm' }], to, words);
    const got = fs.readdirSync(to, { recursive: true }).filter((f) => fs.statSync(path.join(to, f)).isFile()).map((f) => f.split(path.sep).join('/')).sort();
    assert.deepStrictEqual(got, ['r/a.txt', 'r/run/frames.bin', 'r/run/kubejs/server.log.txt', 'r/run/logs/latest.log.txt', 'r/run/look/shots/deep/2.png', 'r/run/phases.csv', 'r/run/results.jsonl.txt', 'r/run/run.json.txt', 'r/run/shots/1.png']);
    assert.strictEqual(fs.readFileSync(path.join(to, 'r/a.txt'), 'utf8'), 'by <name>');
    assert.deepStrictEqual(stayed, ['r/run/shots/false.png: no picture']);
    const small = scene.gather([{ dir: from, as: 'r' }], path.join(tmp, 'small'), words, 1100);
    assert(small.some((s) => /2\.png: over/.test(s) || /1\.png: over/.test(s)) && ['r/a.txt', 'r/run/frames.bin'].every((f) => fs.existsSync(path.join(tmp, 'small', f))), 'the texts and the numbers go first');
    const stubborn = { clean: (t) => t, left: () => true };
    assert(/still named/.test(scene.gather([{ dir: path.join(from, 'run/logs'), as: 'l' }], path.join(tmp, 'none'), stubborn)[0]) && !fs.existsSync(path.join(tmp, 'none')));
    assert(scene.shortened('a'.repeat(50) + 'b'.repeat(50), 20).startsWith('a'.repeat(10) + '\n') && scene.shortened('a'.repeat(50) + 'b'.repeat(50), 20).endsWith('\n' + 'b'.repeat(10)));
  });
  await test('the pack\'s scenes are judged by what they left', () => {
    const dir = path.join(tmp, 'judge'), want = scene.readList().find((r) => r.name === 'fresh-world').judge;
    const settled = '[x] SETTLED after 3 s, C: 900/12696 D: 12', state = (n) => `[x] STATE s client pos=(${n}.5, 185.0, 0.5) dim=x`;
    const lay = ({ run = {}, log = [], phases = ['start', 'still', 'flynew', 'flymade'], crash } = {}) => {
      fs.rmSync(dir, { recursive: true, force: true });
      fs.mkdirSync(path.join(dir, crash ? 'crash-reports' : ''), { recursive: true });
      fs.writeFileSync(path.join(dir, 'run.json'), JSON.stringify({ exit: 0, stopped: '', failed: 0, ...run }));
      fs.writeFileSync(path.join(dir, 'latest.log'), log.join('\r\n'));
      fs.writeFileSync(path.join(dir, 'phases.csv'), ['id,name,startNs,startMs', ...phases.map((p, i) => `${i},${p},1,1`)].join('\r\n'));
      return scene.judgePack(dir, want);
    };
    const good = [...Array(9).fill(settled), state(1), state(2), state(3)];
    assert.deepStrictEqual(lay({ log: good }), { verdict: 'PASSED', why: '' });
    const bad = (o, r, verdict = 'FAILED') => { const got = lay({ log: good, ...o }); assert.strictEqual(got.verdict, verdict, got.why); assert(r.test(got.why), got.why); };
    bad({ run: { exit: 1 } }, /exit code 1/);
    bad({ run: { exit: null, stopped: 'over 20 minutes' } }, /over 20/);
    bad({ run: { stopped: 'the author started the game (x)' } }, /disturbed/, 'NOT RUN');
    bad({ run: { stopped: 'opened beside the run: x' } }, /disturbed/, 'NOT RUN');
    bad({ run: { failed: 2 }, log: ['[x] STEP FAILED no world after 7 min', ...good] }, /2 steps failed, the first: no world/);
    bad({ crash: true }, /crashed/);
    bad({ phases: ['start', 'still'] }, /flynew, flymade/);
    bad({ log: good.slice(1) }, /8 times, not 9/);
    bad({ log: [...good.slice(1), settled.replace('12696', '300')] }, /8 times, not 9/);
    bad({ log: [...good.slice(0, 9), state(1), state(1), state(1)] }, /did not fly/);
    assert(/no record/.test(scene.judgePack(path.join(tmp, 'nothing'), want).why));
  });
  await test('a runner\'s own words', () => {
    assert.strictEqual(scene.judgeRunner(0, '').verdict, 'PASSED');
    for (const c of [6, 7, 75]) assert.deepStrictEqual(scene.judgeRunner(c, 'a\nNOT STARTED, 3 GB free, wants 7.5\nb\n'), { verdict: 'NOT RUN', why: 'NOT STARTED, 3 GB free, wants 7.5' });
    assert(/2 facts don't hold, the first: the door opens/.test(scene.judgeRunner(1, 'ok   x\nFAIL the door opens\nFAIL y\n1 of 3 facts hold').why));
    assert(/1 facts don't hold, the first: .*the ring turns/.test(scene.judgeRunner(1, '{"check":"a","ok":true}\n{"check":"the ring turns","ok":false}\nhidden desktop: 8 looks\n').why));
    assert(/2 checks, 0 failed; IT DID/.test(scene.judgeRunner(1, 'exit 0 after 3 s; 2 checks, 0 failed; IT DID NOT REACH THE END\nhidden desktop: 8 looks\n').why));
    assert(/exit code 1: FAILED: javac failed/.test(scene.judgeRunner(1, 'FAILED: javac failed\nmore\n').why));
    assert.deepStrictEqual(scene.judgeRunner(null, ''), { verdict: 'FAILED', why: 'exit code null: it said nothing' });
    const [p, f, n] = ['PASSED', 'FAILED', 'NOT RUN'].map((verdict) => ({ verdict }));
    assert.deepStrictEqual([[p, n, f], [p, n], [p, p], []].map((x) => scene.together(x).verdict), ['FAILED', 'NOT RUN', 'PASSED', 'FAILED']);
  });
  await test('only a program that is still the noted one is ended', () => {
    const killed = [], processes = () => [{ pid: 1, born: 10 }, { pid: 2, born: 99 }];
    assert.strictEqual(scene.endNoted([{ pid: 1, born: 10 }, { pid: 2, born: 20 }, { pid: 3, born: 30 }], { processes, kill: (pid) => killed.push(pid) }).length, 1);
    assert.deepStrictEqual(killed, [1]);
    assert.deepStrictEqual(scene.endNoted([], { processes: () => assert.fail('no look for nothing') }), []);
  });
  await test('an answer to the terms is only looked for', () => {
    const at = path.join(tmp, 'server/eula.txt');
    fs.mkdirSync(path.dirname(at), { recursive: true });
    assert.strictEqual(scene.termsAccepted(tmp), false);
    assert(!fs.existsSync(at), 'looking writes nothing');
    for (const [text, is] of [['eula=false\n', false], ['#eula=true\n', false], ['# x\r\neula=true\r\n', true]]) { fs.writeFileSync(at, text); assert.strictEqual(scene.termsAccepted(tmp), is, text); }
  });
  await test('a note can\'t lead out of the clone', () => {
    const root = path.join(tmp, 'note');
    fs.mkdirSync(root);
    fs.writeFileSync(path.join(tmp, 'precious.txt'), 'x');
    scene.writeNote(root, { scene: 'x', laid: ['../precious.txt'] });
    assert.throws(() => scene.restore(root), /outside the clone/);
    assert(fs.existsSync(path.join(tmp, 'precious.txt')));
  });
}

// ---------------------------------------------------------------- whole runs

/** What stands in for a game: it does what its argument says. */
const RUNNER = `'use strict';
const fs = require('fs'), path = require('path'), os = require('os'), { spawn } = require('child_process');
const [what, , work] = process.argv.slice(2), root = path.resolve(__dirname, '../..'), run = path.join(work, 'runs/one');
fs.mkdirSync(path.join(run, 'shots'), { recursive: true });
const mods = path.join(root, 'minecraft/mods'), jars = fs.existsSync(mods) ? fs.readdirSync(mods).filter((f) => f.endsWith('.jar')) : [];
fs.writeFileSync(path.join(run, 'seen.json'), JSON.stringify({ jars: jars.length, own: jars.filter((f) => fs.readFileSync(path.join(mods, f), 'utf8') === 'ours').length, options: fs.existsSync(path.join(root, 'minecraft/options.txt')) && fs.readFileSync(path.join(root, 'minecraft/options.txt'), 'utf8'), toml: fs.existsSync(path.join(root, 'minecraft/config/wicket-client.toml')) && fs.readFileSync(path.join(root, 'minecraft/config/wicket-client.toml'), 'utf8'), cfg: fs.existsSync(path.join(root, 'instance.cfg')) && fs.readFileSync(path.join(root, 'instance.cfg'), 'utf8'),
  prism: require('../performance/env.js').prism, castle: ['wicket-client.toml', 'immersive_portals.json'].every((f) => fs.existsSync(path.join(root, 'minecraft/config', f))) }));
fs.writeFileSync(path.join(run, 'shots/a.png'), Buffer.concat([Buffer.from([0x89, 0x50, 0x4e, 0x47, 13, 10, 26, 10]), Buffer.alloc(100)]));
console.log('I am ' + os.userInfo().username + ' in ' + root + ' with ' + process.argv.length);
if (what === 'ok') console.log('TOLD back within 5 s  (8435 ms) in ' + root);
if (what === 'bad') { console.log('FAIL the door opens in ' + root); process.exit(1); }
if (what === 'full') { console.log('NOT STARTED, 1.0 GB free, wants 7.5'); process.exit(7); }
if (what === 'touch') fs.appendFileSync(process.env.TEST_PACK_FILE, 'x');
if (what === 'hang') { fs.writeFileSync(process.env.TEST_PIDS, [process.pid, spawn(process.execPath, ['-e', 'setInterval(() => {}, 1000)'], { stdio: 'ignore' }).pid].join(' ')); setInterval(() => {}, 1000); }
`;
const FAKE_GRADLE = `'use strict';
const fs = require('fs'), path = require('path'), root = path.resolve(__dirname, '..');
if (process.env.TEST_NO_BUILD === 'net') { console.log('> Could not GET x'); process.exit(1); }
if (process.env.TEST_NO_BUILD) { console.log('a.java:1: error: cannot find symbol in ' + root); process.exit(1); }
const stamp = /^-PsourceTree=[0-9a-f]{40}$/;
if (!stamp.test(process.argv.filter((a) => a.startsWith('-PsourceTree=')).pop())) { console.log('error: unstamped'); process.exit(1); }
for (const j of require(path.join(root, 'tools/dev-setup.js')).expectedCustomJars(root)) if (j.src.startsWith(process.cwd() + path.sep)) { fs.mkdirSync(path.dirname(j.src), { recursive: true }); fs.writeFileSync(j.src, 'ours'); }
`;
const row = (name, steps, more) => ({ name, plays: 'x', passed: 'x', minutes: 1, steps: steps.map((s) => ['prototypes/stand-in/run.js', s, '--work', '{work}']), keep: ['{work}/runs'], ...more });
const SCENES = [row('good', ['ok'], { memory: 5000, render: 7 }), row('bad', ['bad', 'ok']), row('on', ['bad', 'ok'], { goOn: true }), row('full', ['full']), row('touch', ['touch']), row('hang', ['hang'], { pack: false, minutes: 0.15 }),
  row('cut', ['hang'], { pack: false, minutes: 5 }), row('castle', ['ok'], { castle: true, pack: false }), row('bare', ['ok'], { pack: false }), row('shaded', ['ok'], { shaders: true })];

/** A clone with the tools as they are here, and beside it a launcher's folder with a test pack. */
function world(tmp, change = (text) => text) {
  const clone = path.join(tmp, 'the clone'), prism = path.join(tmp, 'Launcher'), pack = path.join(prism, 'instances/Test pack'), home = path.join(tmp, 'home');
  const git = (...a) => { const r = spawnSync('git', ['-C', clone, ...a], { encoding: 'utf8' }); assert.strictEqual(r.status, 0, r.stderr); return r.stdout; };
  const put = (at, text) => { fs.mkdirSync(path.dirname(at), { recursive: true }); fs.writeFileSync(at, text); };
  fs.mkdirSync(home, { recursive: true });
  const take = (rel) => fs.cpSync(path.join(ROOT, rel), path.join(clone, rel), { recursive: true });
  for (const f of fs.readdirSync(__dirname)) if (/\.(js|json|cs)$/.test(f)) take(`tools/${f}`);
  for (const f of ['.gitignore', 'mmc-pack.json', 'reference/modlist.csv', 'fixes/gradle.properties', 'prototypes/performance/env.js', 'minecraft/config/iris.properties', ...fs.readdirSync(path.join(ROOT, 'suite')).map((m) => `suite/${m}/gradle.properties`).filter((f) => fs.existsSync(path.join(ROOT, f)))]) take(f);
  put(path.join(clone, 'tools/play-scenes.json'), JSON.stringify({ scenes: SCENES }));
  put(path.join(clone, 'tools/play-scene.js'), change(fs.readFileSync(path.join(__dirname, 'play-scene.js'), 'utf8')));
  put(path.join(clone, 'prototypes/stand-in/run.js'), RUNNER);
  for (const d of ['fixes', 'suite']) { put(path.join(clone, d, 'gradlew.bat'), '@node "%~dp0stand-in.js" %*\r\n'); put(path.join(clone, d, 'stand-in.js'), FAKE_GRADLE); }
  put(path.join(clone, 'minecraft/mods/.index/a.pw.toml'), '');
  put(path.join(clone, 'minecraft/config/x.toml'), '');
  git('init', '-q', '-b', 'main');
  git('add', '-A');
  git('-c', 'user.name=t', '-c', 'user.email=t@example.invalid', '-c', 'core.hooksPath=none', 'commit', '-q', '-m', 'x');
  const { thirdParty } = setup.readEnabledMods(clone), { neoforge } = setup.readMmcVersions(clone);
  for (const f of thirdParty) put(path.join(pack, 'minecraft/mods', f), 'theirs');
  put(path.join(pack, 'minecraft/mods/wicket-0.0.1.jar'), 'old');
  put(path.join(pack, 'minecraft/options.txt'), 'lastServer:secret');
  for (const f of ['assets/indexes/17.json', 'meta/net.minecraft/1.21.1.json', `libraries/net/neoforged/neoforge/${neoforge}/x`]) put(path.join(prism, f), '{}');
  const env = { ...process.env, USERPROFILE: home, HOME: home, JAVA_HOME: setup.findJdk21({ root: ROOT }).home, TEST_PACK_FILE: path.join(pack, 'minecraft/options.txt'), TEST_PIDS: path.join(tmp, 'pids.txt') };
  for (const k of Object.keys(env)) if (/^FAETOUCHED_/.test(k) || k === 'PRISMLAUNCHER_DATA_DIR') delete env[k];
  const args = (name, more = []) => [path.join(clone, 'tools/play-scene.js'), ...(name ? [name] : []), ...(['hang', 'cut', 'castle', 'bare', 'restore'].includes(name) ? [] : ['--pack', pack]), ...more];
  const out = (name) => path.join(clone, 'local/temp/play-scene-results', name);
  return { clone, pack, prism, home, env, git, put, thirdParty, args, out,
    play: (name, more, extra = {}) => { const r = spawnSync(process.execPath, args(name, more), { encoding: 'utf8', env: { ...env, ...extra }, timeout: 120000 }); return { code: r.status, text: r.stdout, err: r.stderr, last: r.stdout.trim().split(/\r?\n/).pop() }; },
    result: (name) => JSON.parse(fs.readFileSync(path.join(out(name), 'result.txt'), 'utf8')),
    /** The clone as it was: nothing of a run is left in it. */
    clean: () => { assert.strictEqual(git('status', '--porcelain'), ''); for (const f of ['instance.cfg', 'minecraft/options.txt', 'minecraft/local', 'minecraft/shaderpacks', 'local/temp/play-scene/begun.json', 'local/temp/play-scene/work']) assert(!fs.existsSync(path.join(clone, f)), `${f} is left`); assert.deepStrictEqual(fs.readdirSync(path.join(clone, 'minecraft/mods')), ['.index']); } };
}
const alive = (pid) => { try { process.kill(pid, 0); return true; } catch { return false; } };
const pids = (w) => fs.readFileSync(w.env.TEST_PIDS, 'utf8').split(' ').map(Number);
const allText = (dir) => fs.readdirSync(dir, { recursive: true }).filter((f) => /\.(txt|json|log)$/.test(f)).map((f) => fs.readFileSync(path.join(dir, f), 'utf8')).join('\n');

const RUNS = {
  'a good run': (w) => {
    const r = w.play('good', ['--memory', '4500', '--java', 'zgc']);
    assert.strictEqual(r.last, 'PASSED good', r.text + r.err);
    assert.strictEqual(r.code, 0);
    assert(/^BEGAN good$/m.test(r.text));
    const seen = JSON.parse(fs.readFileSync(path.join(w.out('good'), 'runs/one/seen.json.txt'), 'utf8')), ours = setup.expectedCustomJars(w.clone).length;
    assert.deepStrictEqual([seen.jars, seen.own], [w.thirdParty.length + ours, ours], 'the pack\'s jars, and ours in place of its old ones');
    assert(/^MaxMemAlloc=4500$/m.test(seen.cfg) && /^JvmArgs="-XX:\+UseZGC -XX:\+ZGenerational"$/m.test(seen.cfg) && seen.castle, seen.cfg);
    assert(/^renderDistance:7$/m.test(seen.options) && /^soundCategory_master:0\.0$/m.test(seen.options), seen.options);
    assert.strictEqual(seen.prism, '<prism>', 'the runners find the launcher of the test pack');
    assert(fs.existsSync(path.join(w.out('good'), 'runs/one/shots/a.png')));
    const text = allText(w.out('good')) + r.text, me = require('os').userInfo().username;
    assert(!text.toLowerCase().includes(w.clone.split('\\').join('/').toLowerCase()) && !/[A-Z]:[\\/]/i.test(text.replace(/https?:/g, '')), 'a folder in what is handed back');
    assert(!new RegExp(`I am ${me} `, 'i').test(text) && /I am <name> in <clone>/.test(text), 'a name in what is handed back');
    const res = w.result('good');
    assert.deepStrictEqual([res.verdict, res.commit, res.memory, res.java, res.testPackChanged, res.notHandedBack], ['PASSED', w.git('rev-parse', 'HEAD').trim(), 4500, 'zgc', 0, []]);
    assert.deepStrictEqual(res.told, ['back within 5 s  (8435 ms) in <clone>'], 'what is told fails nothing');
    assert(res.memoryGb.leastFree > 0 && res.memoryGb.leastFree <= res.memoryGb.freeAtTheStart && res.memoryGb.heldByTheScene >= 0, JSON.stringify(res.memoryGb));
    assert.deepStrictEqual([...new Set(Object.values(res.sha256OfOurJars))], [require('crypto').createHash('sha256').update('ours').digest('hex')]);
    assert.strictEqual(Object.keys(res.sha256OfOurJars).length, ours);
    assert.deepStrictEqual(Object.values(res.sourceStamps).map((s) => s.length), [40, 40]);
    w.clean();
  },
  'what fails and what never began': (w) => {
    let r = w.play('bad');
    assert.strictEqual(r.last, "FAILED bad: 1 facts don't hold, the first: the door opens in <clone>");
    assert.strictEqual(r.code, 1);
    assert.strictEqual(fs.readdirSync(path.join(w.out('bad'), 'texts')).filter((f) => /^[12]-/.test(f)).length, 1, 'it ends with the first step that fails');
    r = w.play('on');
    assert(/^FAILED on: /.test(r.last));
    assert.strictEqual(fs.readdirSync(path.join(w.out('on'), 'texts')).filter((f) => /^[12]-/.test(f)).length, 2, 'here it goes on');
    r = w.play('full');
    assert.deepStrictEqual([r.last, r.code], ['NOT RUN full: NOT STARTED, 1.0 GB free, wants 7.5', 3]);
    r = w.play('good', [], { TEST_NO_BUILD: 'net' });
    assert(/^NOT RUN good: .*is this PC online/.test(r.last), r.last);
    r = w.play('good', [], { TEST_NO_BUILD: 'yes' });
    assert(/^FAILED good: the Fixes did not build with 21: a\.java:1: error: cannot find symbol in <clone>$/.test(r.last) && !/BEGAN/.test(r.text), r.last);
    w.clean();
  },
  'the scene that the commit names': (w) => {
    let r = w.play('', ['--memory', '4096']);
    assert(/^NOT RUN: no scene was named/.test(r.last) && r.code === 3, r.text);
    w.put(path.join(w.clone, 'trials/play.txt'), 'bare\n');
    r = w.play('', ['--memory', '4096']);
    assert(/^NOT RUN bare: the clone differs/.test(r.last), 'only as a part of the commit');
    w.git('add', 'trials');
    w.git('-c', 'user.name=t', '-c', 'user.email=t@example.invalid', '-c', 'core.hooksPath=none', 'commit', '-q', '-m', 'y');
    assert.strictEqual(w.play('', ['--memory', '4096']).last, 'PASSED bare');
    w.clean();
  },
  'no castle, whatever the commit says': (w) => {
    const file = path.join(w.clone, 'minecraft/config/wicket-client.toml'), text = '#The castle\r\ncastle = true\r\nheap_mb = 2560\r\n';
    const commit = () => { w.git('add', '-A', 'minecraft/config'); w.git('-c', 'user.name=t', '-c', 'user.email=t@example.invalid', '-c', 'core.hooksPath=none', 'commit', '-q', '-m', 'z'); };
    const toml = () => JSON.parse(fs.readFileSync(path.join(w.out('good'), 'runs/one/seen.json.txt'), 'utf8')).toml;
    assert.strictEqual(w.play('good').last, 'PASSED good');
    assert.strictEqual(toml(), 'castle = false\n', 'a commit without the setting');
    w.put(file, text);
    commit();
    assert.strictEqual(w.play('good').last, 'PASSED good');
    assert.strictEqual(toml(), text.replace('true', 'false'), 'a commit that wants it');
    assert.strictEqual(fs.readFileSync(file, 'utf8'), text, 'the commit\'s own is back');
    w.clean();
    fs.rmSync(file);
    commit();
  },
  'the test pack is only read, and a change in it is told': (w) => {
    const r = w.play('touch');
    assert(/^NOTE 1 files of the test pack changed.*options\.txt$/m.test(r.text), r.text);
    assert.strictEqual(w.result('touch').testPackChanged, 1);
  },
  'over its time': (w) => {
    const r = w.play('hang');
    assert.strictEqual(r.last, 'FAILED hang: it was not over after 0.15 minutes', r.text + r.err);
    assert.deepStrictEqual(pids(w).filter(alive), [], 'its programs are gone');
    w.clean();
  },
  'cut off, and cleared by the next one': async (w) => {
    fs.rmSync(w.env.TEST_PIDS, { force: true });
    const p = spawn(process.execPath, w.args('cut'), { env: w.env, stdio: ['ignore', 'pipe', 'ignore'] });
    let text = '';
    p.stdout.on('data', (d) => { text += d; });
    const until = async (is, what) => { for (let i = 0; i < 300; i++) { if (is()) return; await new Promise((r) => setTimeout(r, 200)); } assert.fail(what); };
    const note = path.join(w.clone, 'local/temp/play-scene/begun.json');
    await until(() => fs.existsSync(w.env.TEST_PIDS) && (JSON.parse(fs.readFileSync(note, 'utf8')).programs || []).length >= 3, 'its programs were never noted');
    const beside = w.play('bare');
    assert(/^NOT RUN bare: the scene cut is being played/.test(beside.last), beside.last);
    const tidy = w.play('restore');
    assert(/^left alone: the scene cut is being played/.test(tidy.last) && fs.existsSync(note), tidy.text);
    const gone = new Promise((r) => p.on('exit', r));
    p.kill(); // by force: no exit handler runs
    await gone;
    assert(/^BEGAN cut$/m.test(text) && !/PASSED|FAILED|NOT RUN/.test(text));
    const r = w.play('bare');
    assert(/^cleared what a cut-off run of cut had left/m.test(r.text), r.text);
    assert.strictEqual(r.last, 'PASSED bare');
    assert.deepStrictEqual(pids(w).filter(alive), [], 'the cut-off run\'s programs are gone');
    w.clean();
  },
  'it refuses what it can\'t answer for': (w) => {
    const no = (r, why) => { assert(r.last.startsWith('NOT RUN') && why.test(r.last) && r.code === 3 && !/BEGAN/.test(r.text), r.text + r.err); };
    no(w.play('good;calc'), /small letters/);
    no(w.play('castle'), /accepted Minecraft's terms/);
    w.put(path.join(w.home, 'faetouched-headless/server/eula.txt'), 'eula=true\n');
    no(w.play('castle'), /test server here is not NeoForge/);
    w.put(path.join(w.home, 'faetouched-headless/server/libraries/net/neoforged/neoforge', setup.readMmcVersions(w.clone).neoforge, 'x'), 'x');
    assert.strictEqual(w.play('castle').last, 'PASSED castle');
    no(w.play('shaded'), /shader pack .*zip, which the test pack/);
    assert.strictEqual(w.result('shaded').verdict, 'NOT RUN', 'the results say it too');
    const shader = /^shaderPack=(.+)$/m.exec(fs.readFileSync(path.join(w.clone, 'minecraft/config/iris.properties'), 'utf8'))[1].trim();
    w.put(path.join(w.pack, 'minecraft/shaderpacks', shader), 'x');
    assert.strictEqual(w.play('shaded').last, 'PASSED shaded');
    assert.strictEqual(w.result('shaded').shaderPack, true);
    const jar = path.join(w.pack, 'minecraft/mods', w.thirdParty[0]), aside = jar + '.aside';
    fs.renameSync(jar, aside);
    no(w.play('good'), /lacks 1 jars of this commit/);
    fs.renameSync(aside, jar);
    w.put(path.join(w.clone, 'tools/extra.js'), 'x');
    no(w.play('bare'), /differs from its commit/);
    fs.rmSync(path.join(w.clone, 'tools/extra.js'));
    w.put(path.join(w.clone, 'instance.cfg'), '[General]\n');
    no(w.play('bare'), /somebody plays in it/);
    assert(fs.existsSync(path.join(w.clone, 'instance.cfg')), 'and it stays');
    fs.rmSync(path.join(w.clone, 'instance.cfg'));
    w.put(path.join(w.clone, 'minecraft/mods/mine.jar'), 'x');
    no(w.play('bare'), /mod jars already/);
    assert(fs.existsSync(path.join(w.clone, 'minecraft/mods/mine.jar')), 'and it stays');
    fs.rmSync(path.join(w.clone, 'minecraft/mods/mine.jar'));
    w.clean();
  },
};

/** Mistakes in the script, each with the run that must find it. */
const PLANTED = [
  ['the jars stay', "...[...theirs, ...ours.map((j) => path.basename(j.src))].map((f) => `minecraft/mods/${f}`)", '...[]', 'a good run'],
  ['the memory is not passed on', '`MaxMemAlloc=${memory || 4096}`', '`MaxMemAlloc=4096`', 'a good run'],
  ['the launcher is not named', 'if (prism) process.env[PRISM] = prism;', '', 'a good run'],
  ['our jars are not laid over', 'for (const j of ours) { fs.copyFileSync(j.src', 'for (const j of []) { fs.copyFileSync(j.src', 'a good run'],
  ['the commit\'s castle stays on', 'castle.set(text, false));', 'text);', 'no castle, whatever the commit says'],
  ['the commit\'s setting is not put back', 'began: new Date(began).toISOString(), was, laid:', 'began: new Date(began).toISOString(), laid:', 'no castle, whatever the commit says'],
  ['names are not taken out', 'names: [os.userInfo().username, os.hostname(), process.env.COMPUTERNAME]', 'names: []', 'a good run'],
  ['a failed step is passed over', 'if (late || (code !== 0 && !job.goOn)) break;', 'if (late) break;', 'what fails and what never began'],
  ['a failed build is played', "if (status !== 0) throw new Over('FAILED'", "if (status === 99) throw new Over('FAILED'", 'what fails and what never began'],
  ['the pack is not looked at again', 'const touched = seen ?', 'const touched = false ?', 'the test pack is only read, and a change in it is told'],
  ['no end by itself', 'late = true; note(); endTree(now.pid);', 'late = true; note();', 'over its time'],
  ['what hung counts as ended', 'e.late ?', 'false ?', 'over its time'],
  ['a cut-off run is not cleared', 'const cleared = restore();', 'const cleared = null;', 'cut off, and cleared by the next one'],
  ['two at once', 'if (busy) notRun(', 'if (false) notRun(', 'cut off, and cleared by the next one'],
  ['the terms are not asked for', 'if (scene.castle && !termsAccepted())', 'if (false)', "it refuses what it can't answer for"],
  ['a missing jar is passed over', 'if (missing.length) notRun(`the test pack', 'if (false) notRun(`the test pack', "it refuses what it can't answer for"],
  ['a changed clone is played', "if (odd) notRun(", "if (false) notRun(", "it refuses what it can't answer for"],
];

/** rmSync gives up while a program that has just ended still holds its folder. */
const away = (dir) => fs.rmSync(dir, { recursive: true, force: true, maxRetries: 20, retryDelay: 250 });

(async () => {
  const tmp = tempDir('play-scene-test-');
  try {
    await parts(tmp);
    if (process.platform !== 'win32') console.log('whole runs: Windows only, left out');
    else if (!FAULTS) {
      const w = world(path.join(tmp, 'w'));
      for (const [name, fn] of Object.entries(RUNS)) await test(name, () => fn(w));
    } else {
      let found = 0;
      for (const [i, [what, from, to, by]] of PLANTED.entries()) {
        const at = path.join(tmp, `f${i}`);
        const w = world(at, (text) => { assert.strictEqual(text.split(from).length, 2, `the place of "${what}" is not there once`); return text.split(from).join(to); });
        let caught = '';
        try { await RUNS[by](w); } catch (e) { caught = e.message.split('\n')[0].slice(0, 100); }
        if (fs.existsSync(w.env.TEST_PIDS)) for (const p of pids(w).filter(alive)) process.kill(p); // our own, and left by the planted mistake
        console.log(`${caught ? 'found ' : 'MISSED'} ${what}${caught ? `  (${caught})` : ''}`);
        if (caught) found++;
        else process.exitCode = 1;
        away(at);
      }
      console.log(`${found} of ${PLANTED.length} planted mistakes found`);
    }
  } finally {
    away(tmp);
  }
  console.log(`play-scene: ${passed} passed, ${failed} failed`);
})().catch((e) => { console.error(e.stack); process.exitCode = 1; });
