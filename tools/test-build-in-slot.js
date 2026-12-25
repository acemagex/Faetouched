// Tests for tools/build-in-slot.js as suite.js and fixes.js use it: the real tools run in a throwaway repository, with a
// stand-in for the wait, Gradle and Java (STAND_IN, loaded before the tool), so that a merge can land in the folder during
// the wait or during the build.
//   node tools/test-build-in-slot.js [<folder with other copies of suite.js and fixes.js, to try them instead>]
'use strict';
const assert = require('assert');
const fs = require('fs');
const os = require('os');
const path = require('path');
const { spawnSync } = require('child_process');
const { SUITE_MODS, jarStamp } = require('./suite.js');
const fixes = require('./fixes.js');
const { rulesWatch, movedReason, IN_SLOT } = require('./build-in-slot.js');

let passed = 0;
function test(name, fn) {
  try {
    fn();
    passed++;
  } catch (e) {
    console.error(`FAIL ${name}\n  ${e.stack}`);
    process.exitCode = 1;
  }
}

// WAIT_CHANGES and BUILD_CHANGES: [[<file>, <text>], ...], written once, while the tool waits and while Gradle runs.
const STAND_IN = `
const fs = require('fs');
const path = require('path');
const child = require('child_process');
const root = process.env.STAND_IN_ROOT;
const real = child.spawnSync;
function land(name) {
  const mark = path.join(root, '..', name);
  if (!process.env[name] || fs.existsSync(mark)) return;
  fs.writeFileSync(mark, '');
  for (const [f, text] of JSON.parse(process.env[name])) fs.writeFileSync(path.join(root, f), text);
}
child.spawnSync = (exe, args, opts) => {
  if (args && args[0] === '-version') return { status: 0, stderr: 'openjdk version "21.0.1"' };
  const line = [exe, ...(args || [])].join(' ');
  const m = /-PsourceTree=([a-z0-9]+)/.exec(line);
  if (!m) return real(exe, args, opts);
  const { zipFiles } = require(path.join(root, 'tools', 'testpack.js'));
  const seen = [];
  for (const dir of [opts.cwd, ...fs.readdirSync(opts.cwd).map((d) => path.join(opts.cwd, d))]) {
    const props = path.join(dir, 'gradle.properties');
    if (!fs.existsSync(props)) continue;
    const id = /mod_id=(.+)/.exec(fs.readFileSync(props, 'utf8'))[1];
    fs.mkdirSync(path.join(dir, 'build', 'libs'), { recursive: true });
    const key = opts.cwd.endsWith('fixes') ? 'Fixes-Source-Tree' : 'Suite-Source-Tree';
    fs.writeFileSync(path.join(dir, 'build', 'libs', id + '-1.0.0.jar'), zipFiles([
      ['META-INF/MANIFEST.MF', Buffer.from('Manifest-Version: 1.0\\n' + (process.env.STAMP_KEY || key) + ': ' + m[1] + '\\n')],
      ['source.txt', fs.readFileSync(path.join(opts.cwd, 'source.txt'))]]));
  }
  land('BUILD_CHANGES');
  return { status: Number(process.env.GRADLE_EXIT || 0) };
};
const slots = require(path.join(root, 'tools', 'headless-slots.js'));
slots.withBuildSlot = (what, fn) => {
  land('WAIT_CHANGES');
  return fn([]);
};
`;

const other = process.argv[2];
// Runs tools/<tool>.js <command> in a new repository; jars: what each built jar says of itself.
function run(tool, command, { wait, during, gradleExit, inSlot, rules } = {}) {
  const base = fs.mkdtempSync(path.join(os.tmpdir(), 'build-in-slot-'));
  try {
    const root = path.join(base, 'repo');
    const put = (rel, text) => {
      fs.mkdirSync(path.dirname(path.join(root, rel)), { recursive: true });
      fs.writeFileSync(path.join(root, rel), text);
    };
    fs.mkdirSync(path.join(root, 'tools'), { recursive: true });
    for (const f of fs.readdirSync(__dirname)) if (f.endsWith('.js') && !f.startsWith('test-')) fs.copyFileSync(path.join(__dirname, f), path.join(root, 'tools', f));
    if (other) for (const f of ['suite.js', 'fixes.js']) fs.copyFileSync(path.join(other, f), path.join(root, 'tools', f));
    // The rules on made-up jars: only what this test is about.
    const rulesFile = path.join(root, 'tools', `${tool}.js`);
    const rulesText = fs.readFileSync(rulesFile, 'utf8');
    const name = tool === 'suite' ? 'checkJars' : 'checkJar';
    const withRules = (says) => {
      assert.strictEqual(rulesText.split(`function ${name}(`).length, 2);
      return rulesText.split(`function ${name}(`).join(`function ${name}() { console.log('${says}'); return ${says === 'new rules' ? '[]' : "['refused by the old rules']"}; }\nfunction ${name}Real(`);
    };
    if (command === 'check') fs.writeFileSync(rulesFile, withRules(rules === 'fine' ? 'new rules' : 'old rules'));
    put('.gitignore', 'build/\n');
    for (const m of SUITE_MODS) put(`suite/${m.id}/gradle.properties`, `mod_id=${m.id}\nmod_version=1.0.0\n`);
    put('suite/source.txt', 'old');
    put('suite/gradle.properties', 'mod_id=none\nmod_license=x\n');
    put('fixes/gradle.properties', `mod_id=${fixes.MOD_ID}\nmod_version=1.0.0\n`);
    put('fixes/source.txt', 'old');
    for (const f of ['java', 'javac', 'java.exe', 'javac.exe']) put(`jdk/bin/${f}`, '');
    const git = (...args) => {
      const r = spawnSync('git', ['-C', root, '-c', 'user.name=t', '-c', 'user.email=t@t', '-c', 'core.autocrlf=false', ...args], { encoding: 'utf8' });
      assert.strictEqual(r.status, 0, r.stderr);
    };
    git('init', '-q');
    git('add', '-A');
    git('commit', '-q', '-m', 'x');
    const changes = (list) => JSON.stringify(list.map((c) => (c === 'rules' ? [`tools/${tool}.js`, withRules('new rules')] : [`${tool}/source.txt`, 'new'])));
    fs.writeFileSync(path.join(base, 'stand-in.js'), STAND_IN);
    const env = { ...process.env, STAND_IN_ROOT: root, GRADLE_EXIT: String(gradleExit || 0), STAMP_KEY: tool === 'suite' ? 'Suite-Source-Tree' : fixes.STAMP_KEY };
    delete env[IN_SLOT];
    if (wait) env.WAIT_CHANGES = changes(wait);
    if (during) env.BUILD_CHANGES = changes(during);
    if (inSlot) env[IN_SLOT] = '1';
    const r = spawnSync(process.execPath, ['--require', path.join(base, 'stand-in.js'), path.join(root, 'tools', `${tool}.js`), command, '--java', path.join(root, 'jdk')], { cwd: root, env, encoding: 'utf8' });
    const dirs = tool === 'suite' ? SUITE_MODS.map((m) => [`suite/${m.id}`, m.id]) : [['fixes', fixes.MOD_ID]];
    const files = dirs.map(([d, id]) => path.join(root, d, 'build', 'libs', `${id}-1.0.0.jar`)).filter((f) => fs.existsSync(f));
    const readStamp = tool === 'suite' ? jarStamp : fixes.jarStamp;
    const now = tool === 'suite' ? require('./suite.js').sourceTree(root) : fixes.sourceTree(root);
    return { code: r.status, out: r.stdout + r.stderr, jars: files.length, all: dirs.length, current: files.every((f) => readStamp(fs.readFileSync(f)) === now) };
  } finally {
    fs.rmSync(base, { recursive: true, force: true });
  }
}

for (const tool of ['suite', 'fixes']) {
  test(`${tool}.js: control, nothing changes: the jars are built and the check passes`, () => {
    const b = run(tool, 'build');
    assert.deepStrictEqual([b.code, b.jars, b.current], [0, b.all, true], b.out);
    const c = run(tool, 'check', { rules: 'fine' });
    assert.strictEqual(c.code, 0, c.out);
  });

  test(`${tool}.js: control, what the rules refuse still fails with exit 1`, () => {
    const c = run(tool, 'check');
    assert.strictEqual(c.code, 1, c.out);
    assert.match(c.out, /refused by the old rules/);
  });

  test(`${tool}.js: a merge during the wait: the jars carry the stamp of what they hold`, () => {
    const b = run(tool, 'build', { wait: ['source'] });
    assert.deepStrictEqual([b.code, b.jars, b.current], [0, b.all, true], b.out);
  });

  test(`${tool}.js: new rules merged during the wait judge the new code`, () => {
    const c = run(tool, 'check', { wait: ['source', 'rules'] });
    assert.strictEqual(c.code, 0, c.out);
    assert.match(c.out, /new rules/);
    assert.doesNotMatch(c.out, /old rules/);
  });

  test(`${tool}.js: control, the same merge without a new process (it is told it has the slot) is refused`, () => {
    const c = run(tool, 'build', { wait: ['source'], inSlot: true });
    assert.deepStrictEqual([c.code, c.jars], [2, 0], c.out);
    assert.match(c.out, /changed meanwhile/);
  });

  test(`${tool}.js: source changed during the build: refused with the reason, and no jar is left`, () => {
    for (const command of ['build', 'check']) {
      const b = run(tool, command, { during: ['source'], rules: 'fine' });
      assert.deepStrictEqual([b.code, b.jars], [2, 0], b.out);
      assert.match(b.out, new RegExp(`refused and removed.*: ${tool}/ changed meanwhile \\(tree [0-9a-f]{40} when the build began, [0-9a-f]{40} now\\)`));
    }
  });

  test(`${tool}.js: rules changed during the build: no verdict, and the jars stay`, () => {
    const c = run(tool, 'check', { during: ['rules'] });
    assert.deepStrictEqual([c.code, c.jars], [2, c.all], c.out);
    assert.match(c.out, new RegExp(`no verdict: the rules changed meanwhile \\(tools/${tool}\\.js\\)`));
  });

  test(`${tool}.js: a failed build says whether the source changed under it`, () => {
    const alone = run(tool, 'build', { gradleExit: 1 });
    assert.strictEqual(alone.code, 1, alone.out);
    assert.doesNotMatch(alone.out, /changed meanwhile/);
    const b = run(tool, 'build', { gradleExit: 1, during: ['source'] });
    assert.strictEqual(b.code, 2, b.out);
    assert.match(b.out, /failed \(exit 1\).*changed meanwhile/);
  });
}

test('rulesWatch names a changed and a missing file; movedReason is null when nothing moved', () => {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'rules-watch-'));
  try {
    const files = ['a.js', 'b.js', 'c.js'].map((f) => path.join(dir, f));
    for (const f of files) fs.writeFileSync(f, 'x');
    const changed = rulesWatch(files);
    assert.deepStrictEqual(changed(), []);
    fs.writeFileSync(files[0], 'y');
    fs.rmSync(files[2]);
    assert.deepStrictEqual(changed(), ['a.js', 'c.js']);
  } finally {
    fs.rmSync(dir, { recursive: true, force: true });
  }
  assert.strictEqual(movedReason('suite/', 'a', 'a', []), null);
});

// Each mutant is planted in the copy that the clean run tested, never in a new one of the folder, and is taken out again.
test('the mutant tools copy suite/ once, before the clean run, and put each file back', () => {
  for (const id of ['anneal', 'cantrip', 'handandhearth', 'knack', 'stint', 'trellis']) {
    const text = fs.readFileSync(path.join(__dirname, `${id}-mutants.js`), 'utf8');
    const copies = [...text.matchAll(/^ +copySuite\(.*\);/gm)];
    assert.strictEqual(copies.length, 1, `${id} copies once`);
    const clean = text.indexOf('the clean copy passes');
    assert.ok(copies[0].index < clean, `${id} copies before the clean run`);
    const [, planted, back] = /fs\.writeFileSync\(file, (\w+)\b[^\n]*\.join\(m\.to\)\);[^]*?fs\.writeFileSync\(file, (\w+)\);/.exec(text) || [];
    assert.ok(planted && planted === back, `${id} puts the clean text back`);
  }
});

if (!process.exitCode) console.log(`test-build-in-slot: ${passed} passed`);
