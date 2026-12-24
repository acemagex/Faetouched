// Tests tools/stale-pages.js in a scratch repository: for every rule a planted fault that must be found, and beside it
// look-alikes that must stay quiet. Run with: node tools/test-stale-pages.js
//   --without <rule>   leaves that rule out, to prove its case bites (the run must then fail)
'use strict';
const assert = require('assert');
const fs = require('fs');
const os = require('os');
const path = require('path');
const { spawnSync } = require('child_process');
const TOOL = path.join(__dirname, 'stale-pages.js');
const { load, run, pairs, checkQuotes, parsePage, slug, RULES } = require('./stale-pages.js');

const without = process.argv.includes('--without') ? process.argv[process.argv.indexOf('--without') + 1] : null;
if (without) { assert.ok(RULES[without], `no rule ${without}`); RULES[without] = () => []; }

let passed = 0;
const test = (name, fn) => {
  try { fn(); } catch (err) { console.error(`FAILED: ${name}`); throw err; }
  passed++;
};

const LINK = 'https://github.com/acemagex/Faetouched/issues/';
const SAME = 'The kiln keeps its heat for a whole day after the last log has burnt down, and only then begins to cool.';
const WITH = (n) => `A held tool strikes the anvil once every ${n} ticks while the smith keeps the button down and stands still.`;

// Per rule: the page the lines go on, faults (a line, and what the finding must say), and look-alikes.
const CASES = {
  path: {
    bad: [
      ['Run `tools/old.js` first.', /was in the repository and is gone/],
      ['The rules stand in `knowledge/moved.md`.', /moved to knowledge\/guides\/new-home\.md/],
      ['Its data lies in `suite/alder/nowhere/`.', /nothing in the repository/],
      ['Create it as in `tools/old.js`.', /gone/], // "create" excuses only what was never here
    ],
    fine: [
      'Run `tools/here.js`, or `node tools/here.js go`.', '`tools/old.js` was removed in March.', 'Create `tools/coming.js` for it.', 'There is no `tools/old.js` any more.', '`suite/alder/drawer/` is empty.',
      'Its settings lie in `config/some-mod.toml`.', 'Copy it to `secret/key.json`, which git ignores.', 'Name it `data/<ns>/thing/<name>.json`.', 'See `guides/new-home.md` and `Alder.java:12`.',
    ],
  },
  command: {
    bad: [['`node tools/here.js --gone`', /no option --gone/], ['`node tools/here.js jump`', /knows no "jump"/], ['`npm run fly`', /no package\.json has the script "fly"/]],
    fine: ['`node tools/here.js go --fast`', '`node tools/here.js stop -- --anything`', '`npm run dev`', 'The option `node tools/here.js --gone` was removed.', '`node tools/here.js <word>`'],
  },
  game: {
    bad: [['Type `/alder fall` now.', /\/alder has no "fall"/], ['Type `/oldalder grow` now.', /old name of \/alder/]],
    fine: ['Type `/alder grow` now.', 'Type `/time set day`.', '`/alder fall` was removed.', 'The path `/alder/docs`.', '`/say hello`'],
  },
  section: {
    bad: [['See [there](new-home.md#not-there).', /no heading for #not-there/], ['See [there](new-home.md), "A Lost Part".', /holds no "A Lost Part"/], ['See [there](section.md#second-part-020).', /no heading/, /stands in knowledge\/guides\/new-home\.md#second-part-030/]],
    fine: ['See [there](new-home.md#first-part).', 'See [there](new-home.md), "First Part".', 'See [there](new-home.md#first-part-1).', '`[x](new-home.md#not-there)`', 'See [line](new-home.md#L4) and [out](https://a.invalid/x.md#no).', 'See [here](#trial).'],
  },
  version: {
    bad: [['Alder 0.2.0 is in the pack.', /Alder is 0\.3\.1/], ['| Big Machines | 2.0.1 |', /Big Machines is 2\.1\.0/], ['Alder 0.9.0 adds saws.', /Alder is 0\.3\.1/]],
    fine: ['Alder 0.3.1 is in the pack.', 'Alder 0.3 is in the pack.', 'Since Alder 0.2.0 it saws.', 'Alder 0.2.0+ saws.', 'It needs Big Machines 2.0.1.', 'Big Machines 2.0.1 or later does it.', 'Fixed in Big Machines 2.0.1.', 'Alder 0.2.0 was measured on 2026-01-02.', 'With Alder 0.75 ms were lost.', 'Bear Mod 9.9.9 is out.'],
  },
  fact: {
    bad: [['`node tools/verify.js` is a 9-check run.', /checks in verify\.js: 4/], ['The seven suite mods are ours.', /9 in suite\/, 8 of them installed/], ['The pack has 250 enabled mods.', /enabled mods: 10/]],
    fine: ['`node tools/verify.js` is a 4-check run.', 'The eight suite mods are ours.', 'All nine suite mods are ours.', 'On 2026-01-02 all seven suite mods were ours.', 'Two suite mods share it.'],
  },
  list: {
    bad: [['The suite is Alder, Birch, Cedar, Dogwood, Elm and Fir.', /leaves out Hazel, Ivy/]],
    fine: ['The suite is Alder, Birch, Cedar, Dogwood, Elm, Fir, Hazel and Ivy.', 'Alder, Birch, Cedar and Dogwood share it.', 'Alder, Birch, Cedar, Dogwood, Elm and Fir were renamed.'],
  },
  default: {
    page: 'suite/alder/docs/default',
    bad: [['`reach` (default 9) is how far it saws.', /default for reach is 4/], ['`noisy` is on by default.', /default for noisy is false/], ['`per_day` (default `10`) limits it.', /default for per_day is 2000/]],
    fine: ['`reach` (default 4) is how far it saws.', '`noisy` is off by default.', '`per_day` (default `2000`) limits it.', '`other` (default 7) is not in the code.', '`reach` saws; the default is the usual one.'],
  },
  issue: {
    bad: [[`This waits for [#5](${LINK}5).`, /#5 "\[B-005\] Saw" is closed/], [`Still open: [#5](${LINK}5).`, /is closed/], ['Tracked in B-005.', /is closed/], [`See [#99](${LINK}99).`, /no issue or pull request 99/]],
    fine: [`This waits for [#6](${LINK}6).`, `Built in [#5](${LINK}5).`, 'Tracked in B-006.', '(2026-01-02, B-005 audit, not yet merged)'],
  },
  planned: {
    bad: [['The planned Alder mod saws.', /Alder is built/], ['Birch (planned mod) digs.', /Birch is built/], ['Cedar is not yet built.', /Cedar is built/], ['The upcoming `knowledge/guides/` holds it.', /exists/]],
    fine: ['The planned Gorse pricks.', 'Alder has a planned saw.', 'A planned Alder add-on that saws.', 'The upcoming `knowledge/songs/` holds it.', 'Alder saws; a fair is planned.'],
  },
  status: {
    page: 'knowledge/guides/status',
    head: ['| Page | Kind | Status |', '|---|---|---|'],
    bad: [['| [Home](new-home.md) | guide | draft |', /status: active/], ['| [Home](new-home.md) | mechanic | active |', /kind: guide/]],
    fine: ['| [Home](new-home.md) | guide | active |', '| [Home](new-home.md) | Guide | Active, but short |', '| [Out](https://a.invalid) | guide | draft |'],
  },
  decision: {
    bad: [['ADR 0001 rules it.', /decision 0001 was replaced/], ['Decision 0009 rules it.', /no decision 0009/]],
    fine: ['ADR 0002 rules it.', 'ADR 0002 superseded ADR 0001.', '[ADR 0001](../archive/decisions/0001-old.md) told why.', 'In 0001 seconds.'],
  },
  name: {
    page: 'suite/alder/docs/name',
    bad: [['`SawBladeTest` proves it.', /no source file/], ['`SawTooth` turns.', /no source file/], ['`dev.acemagex.alder.Lost` turns.', /no source file has this class/]],
    fine: ['`AlderSaw` turns.', '`AlderSaw.turn()` turns.', '`dev.acemagex.alder.AlderSaw` turns.', '`dev.acemagex.alder` is its package.', 'Minecraft\'s `BlockEntityTicker` ticks.', '`SawTooth` was renamed.', '`BreakSpeedEvent` is the game\'s.'],
  },
  id: {
    bad: [['Give `faetouched:lost_saw` to a player.', /no data file/], ['The event `alder:sawn_off` fires.', /no data file/]],
    fine: ['Give `faetouched:found_saw` to a player.', 'The event `alder:sawn` fires.', 'The event `alder:felled` fires.', 'The planned `faetouched:lost_saw`.', '`minecraft:anything_goes`', '`faetouched:layer_1..8`'],
  },
  off: {
    bad: [['Bear Mod adds the bears.', /switched off/], ['Bears come from `bearmod:bear`.', /switched off/]],
    fine: ['Bear Mod is disabled.', 'Big Machines adds the bears.', 'Without Bear Mod there are no bears.', 'Bear Modern things.'],
  },
  twice: { bad: [[SAME, /same sentence/]], fine: ['The kiln keeps its heat.', 'The oven keeps no heat for a day, and the last log that has burnt down leaves it cold within the hour.'], other: SAME },
  differs: { bad: [[WITH(20), /"20" here and "40" there|"40" here and "20" there/]], fine: [WITH('twenty or so odd')], other: WITH(40) },
};

const MODS = ['Alder', 'Birch', 'Cedar', 'Dogwood', 'Elm', 'Fir', 'Hazel', 'Ivy', 'Gorse'];
const ISSUES = [
  { number: 5, title: '[B-005] Saw', state: 'closed', body: '' },
  { number: 6, title: '[B-006] Dig', state: 'open', body: 'It waits for #5.\n\nRun `tools/old.js`.\n' },
  { number: 7, title: 'A pull request', state: 'open', body: 'Run `tools/old.js`.', pull_request: {} },
];

const top = fs.realpathSync.native(fs.mkdtempSync(path.join(os.tmpdir(), 'stale-pages-')));
try {
  const repo = path.join(top, 'repo');
  const env = Object.fromEntries(Object.entries(process.env).filter(([k]) => !/^(GIT_|GITHUB_|CLAUDE)/.test(k)));
  for (const k of Object.keys(process.env)) if (/^GIT_/.test(k)) delete process.env[k]; // a hook's own git folder must not reach the scratch repository
  const git = (...a) => {
    const r = spawnSync('git', ['-C', repo, '-c', 'user.name=t', '-c', 'user.email=t@example.invalid', '-c', 'core.hooksPath=none', '-c', 'core.autocrlf=false', '-c', 'commit.gpgsign=false', ...a], { env, encoding: 'utf8' });
    assert.strictEqual(r.status, 0, `git ${a.join(' ')}: ${r.stderr}`);
  };
  const write = (f, s) => { fs.mkdirSync(path.dirname(path.join(repo, f)), { recursive: true }); fs.writeFileSync(path.join(repo, f), s); };
  const page = (lines, title = 'T', kind = 'guide') => `---\ntitle: ${title}\nsummary: A page.\nkind: ${kind}\nstatus: active\n---\n\n# ${title}\n\n${lines.join('\n\n')}\n`;
  const accept = (list) => write('tools/stale-pages-accepted.json', JSON.stringify({ accepted: list }));

  // What was once here: one file deleted, one page moved.
  write('.gitignore', '/secret/\n');
  write('tools/old.js', '// old\n');
  write('knowledge/moved.md', page(['## First Part', 'One.', '## First Part', 'Two.', '## Second Part (0.3.0)', 'Three.'], 'Home'));
  git('init', '-q', '-b', 'main');
  git('add', '-A'); git('commit', '-q', '-m', 'one');
  fs.rmSync(path.join(repo, 'tools/old.js'));
  fs.mkdirSync(path.join(repo, 'knowledge/guides'), { recursive: true });
  fs.renameSync(path.join(repo, 'knowledge/moved.md'), path.join(repo, 'knowledge/guides/new-home.md'));

  write('tools/here.js', "// node tools/here.js go [--fast]\n// node tools/here.js stop\nif (process.argv.includes('--fast')) {}\n");
  write('tools/verify.js', [1, 2, 3, 4].map((n) => `    script: 'tools/check-${n}.js',\n`).join(''));
  write('tools/suite.js', MODS.map((n) => `  { id: '${n.toLowerCase()}', name: '${n}'${n === 'Gorse' ? ', notInstalled: true' : ''} },\n`).join(''));
  for (const n of MODS) write(`suite/${n.toLowerCase()}/gradle.properties`, `mod_version=${n === 'Alder' ? '0.3.1' : '1.0.0'}\n`);
  write('suite/alder/src/main/java/dev/acemagex/alder/AlderSaw.java', [
    'package dev.acemagex.alder;', 'class AlderSaw {', '  private static final int PER_DAY = 2_000;', '  int turn() { return 1; }',
    '  void c(B b) { b.defineInRange("reach", 4, 0, 9); b.define("noisy", false); b.defineInRange("per_day", PER_DAY, 0, 9000); fire("sawn"); }', '}', ''].join('\n'));
  write('suite/alder/schemas/event.schema.json', '{ "pattern": "^(alder:)?(sawn|felled)$" }\n');
  write('minecraft/kubejs/startup_scripts/items.js', "event.create('faetouched:found_saw')\n");
  write('visualizer/package.json', '{ "scripts": { "dev": "vite" } }\n');
  write('visualizer/commands.json', JSON.stringify({ roots: { alder: {}, say: {} }, aliases: { oldalder: 'alder' }, groups: [{ commands: [{ cmd: '/alder grow <n>' }, { cmd: '/say <text>' }] }] }));
  write('reference/modlist.csv', ['"Name","ID","Version","Enabled"', ...MODS.slice(0, 8).map((n) => `"${n}","${n.toLowerCase()}","1.0.0","True"`), '"Big Machines","bigmachines","2.1.0+mc1.21.1","True"', '"Small Lib","smalllib","1.0","True"', '"Bear Mod","bearmod","9.0.0","False"', ''].join('\r\n'));
  write('knowledge/decisions/0002-new.md', page(['It holds.'], 'New', 'decision'));
  write('knowledge/archive/decisions/0001-old.md', page(['`tools/old.js` rules it. ADR 0001. Alder 0.2.0.'], 'Old', 'decision'));
  write('knowledge/log.md', page(['Built `tools/old.js`, for Alder 0.2.0. ADR 0001.'], 'Log'));
  const at = (rule) => CASES[rule].page || `knowledge/guides/${rule}`;
  for (const [rule, c] of Object.entries(CASES)) {
    const body = (lines) => (c.head ? `---\ntitle: T\nsummary: A page.\nkind: guide\nstatus: active\n---\n\n${c.head.concat(lines).join('\n')}\n` : page(lines, 'Trial'));
    write(`${at(rule)}.md`, body(c.bad.map((b) => b[0])));
    write(`${at(rule)}-fine.md`, body(c.fine));
    if (c.other) write(`${at(rule)}-other.md`, page([c.other]));
  }
  git('add', '-A'); git('commit', '-q', '-m', 'two');

  const ctx = load(repo, { issues: ISSUES });
  const all = run(ctx).findings;
  const of = (rule, file) => all.filter((f) => f.rule === rule && f.file === file);

  test('every rule has a planted case', () => assert.deepStrictEqual(Object.keys(CASES).sort(), Object.keys(RULES).sort()));
  for (const [rule, c] of Object.entries(CASES)) {
    test(`${rule}: each planted fault is found once, on its line, with the truth and a mend`, () => {
      const file = `${at(rule)}.md`;
      const lines = fs.readFileSync(path.join(repo, file), 'utf8').split('\n');
      const got = c.other ? all.filter((f) => f.rule === rule && [f.file, f.other.file].includes(file)) : of(rule, file);
      assert.strictEqual(got.length, c.bad.length, JSON.stringify(got, null, 1));
      for (const [text, truth, mend] of c.bad) {
        const f = got.find((x) => [x.line, x.file === file ? 0 : x.other && x.other.line].some((n) => lines[n - 1] === text));
        assert.ok(f, `${rule} missed: ${text}\n${JSON.stringify(got, null, 1)}`);
        assert.match(f.truth, truth);
        assert.ok(f.mend && f.quote, 'a mend and a quote');
        if (mend) assert.match(f.mend, mend);
      }
    });
    test(`${rule}: the look-alikes stay quiet`, () => assert.deepStrictEqual(of(rule, `${at(rule)}-fine.md`), []));
  }

  test('an open issue\'s own text is read; a closed one\'s and a pull request\'s are not', () => {
    if (!without) assert.deepStrictEqual(all.filter((f) => f.file.startsWith('issue')).map((f) => `${f.file} ${f.rule}`).sort(), ['issue #6 issue', 'issue #6 path']);
  });
  test('the archive and the log are history', () => assert.deepStrictEqual(all.filter((f) => /archive|log\.md/.test(f.file)), []));
  test('a rule that isn\'t there is an error, and --sure and --page narrow the list', () => {
    assert.throws(() => run(ctx, { rules: ['nope'] }), /no rule "nope"; the rules are path/);
    if (without) return;
    const sure = run(ctx, { sure: true }).findings;
    assert.ok(sure.length && sure.length < all.length && sure.every((f) => f.sure));
    assert.ok(run(ctx, { start: 'suite/' }).findings.every((f) => f.file.startsWith('suite/')));
  });
  test('three pages with three numbers fill in the same form', () => {
    write('knowledge/guides/differs-third.md', page([WITH(60)]));
    assert.deepStrictEqual(run(load(repo), { rules: ['differs'] }).findings, []);
    fs.rmSync(path.join(repo, 'knowledge/guides/differs-third.md'));
  });
  test('the docs of two mods may say the same; two pages of one mod may not', () => {
    if (without) return;
    const line = 'Whoever hangs a lantern under the northern eaves before the first snow falls finds the porch swept by unseen hands at dawn, and owes a saucer of cream.';
    const told = (mod) => { write('suite/alder/docs/told-a.md', page([line])); write(`suite/${mod}/docs/told-b.md`, page([line])); const n = run(load(repo), { rules: ['twice'], start: 'suite/' }).findings.filter((f) => /told-/.test(f.file) && /told-/.test(f.other.file)).length; fs.rmSync(path.join(repo, `suite/${mod}/docs/told-b.md`)); return n; };
    assert.deepStrictEqual([told('alder'), told('birch')], [1, 0]);
    fs.rmSync(path.join(repo, 'suite/alder/docs/told-a.md'));
  });
  test('a fact its owner no longer shows is said to be unchecked, never passed', () => {
    const was = fs.readFileSync(path.join(repo, 'tools/verify.js'), 'utf8');
    write('tools/verify.js', '// rewritten\n');
    assert.ok(run(load(repo), { rules: ['fact'] }).notes.some((n) => /"checks in verify\.js" could not be read/.test(n)));
    write('tools/verify.js', was);
  });
  test('an accepted finding is left out, and an entry that meets nothing is reported', () => {
    if (without) return;
    accept([{ rule: 'path', file: 'knowledge/guides/path.md', quote: 'suite/alder/nowhere', why: 'a trial' }, { rule: 'path', file: 'knowledge/guides/path.md', quote: 'mended/long/ago', why: 'a trial' }]);
    const r = run(load(repo, { issues: ISSUES }));
    assert.strictEqual(r.accepted, 1);
    assert.ok(!r.findings.some((f) => f.quote.includes('suite/alder/nowhere')));
    assert.deepStrictEqual(r.findings.filter((f) => f.rule === 'accepted').map((f) => f.quote), ['path knowledge/guides/path.md: mended/long/ago']);
    accept([{ rule: 'name', file: 'suite/alder/docs/name.md', quote: 'SawTooth', why: 'SawBladeTest too' }]);
    assert.strictEqual(run(load(repo, { issues: ISSUES }), { rules: ['name'] }).findings.length, 2, 'the list\'s own words define nothing');
    assert.ok(!run(load(repo, { issues: ISSUES }), { rules: ['path'] }).findings.some((f) => f.rule === 'accepted'), 'not judged when only some rules ran');
    fs.rmSync(path.join(repo, 'tools/stale-pages-accepted.json'));
  });
  test('a page is parsed: frontmatter, fenced commands, spans, and CRLF or a byte-order mark make no difference', () => {
    const text = '---\ntitle: "A"\n---\n# H\nUse `x y`.\n```bash\nnode a.js # why\n```\n```js\nnode b.js\n```\n';
    const p = parsePage('a.md', text);
    assert.strictEqual(p.fm.title, 'A');
    assert.deepStrictEqual(p.commands.map((c) => c.text), ['node a.js', 'x y']);
    assert.deepStrictEqual(parsePage('a.md', String.fromCharCode(0xFEFF) + text.replace(/\n/g, '\r\n')), p);
    assert.strictEqual(slug('Clock: a `clock` over *several* steps (0.8.0)'), 'clock-a-clock-over-several-steps-080');
    assert.strictEqual(slug('A file: `data/<namespace>/<path>.json` <a id="x"></a>'), 'a-file-datanamespacepathjson-');
  });
  test('pairs: the two pages that share rare words come first, and --page keeps to pages that start so', () => {
    write('knowledge/guides/kiln-a.md', page(['The glazing kiln fires crackled stoneware with celadon.']));
    write('suite/alder/docs/kiln-b.md', page(['Celadon and crackled stoneware need a glazing kiln.']));
    const c = load(repo);
    const list = pairs(c, { top: 500, each: 50 });
    const kiln = list.findIndex((p) => /kiln-a/.test(p.a) && /kiln-b/.test(p.b));
    assert.ok(kiln >= 0 && kiln < 5, `place ${kiln}`);
    assert.ok(list[kiln].shared.includes('celadon'));
    assert.ok(pairs(c, { top: 9, start: 'suite/alder/' }).every((p) => p.a.startsWith('suite/alder/') || p.b.startsWith('suite/alder/')));
    fs.rmSync(path.join(repo, 'knowledge/guides/kiln-a.md')); fs.rmSync(path.join(repo, 'suite/alder/docs/kiln-b.md'));
  });

  // ---------------------------------------------------------------- the command itself

  const issuesFile = path.join(top, 'issues.json');
  fs.writeFileSync(issuesFile, JSON.stringify(ISSUES));
  // A stand-in for gh, loaded before the tool: a fake gh on PATH isn't found on Windows.
  const fake = path.join(top, 'fake-gh.js');
  fs.writeFileSync(fake, `const c = require('child_process'); const real = c.spawnSync;
c.spawnSync = (cmd, args, o) => { if (cmd !== 'gh') return real(cmd, args, o); if (process.env.GH_FAILS) return { status: 1, stdout: '', stderr: 'HTTP 503\\nmore' };
  const p = Number(/&page=(\\d+)/.exec(args[1])[1]); const all = JSON.parse(require('fs').readFileSync(${JSON.stringify(issuesFile)}, 'utf8'));
  const filler = Array.from({ length: 100 }, () => ({ number: 1, title: 'f', state: 'closed', body: '' }));
  return { status: 0, stdout: JSON.stringify(p === 1 ? filler : all), stderr: '' }; };\n`);
  const cli = (args, extra = {}) => {
    const r = spawnSync(process.execPath, ['--require', fake, TOOL, ...args, '--root', repo], { env: { ...env, ...extra }, encoding: 'utf8' });
    return { code: r.status, out: r.stdout, err: r.stderr };
  };
  if (!without) {
    test('GitHub is read page by page, and --issues gives the same', () => {
      const a = JSON.parse(cli(['--json', '--rule', 'path,issue']).out);
      const b = JSON.parse(cli(['--json', '--rule', 'path,issue', '--issues', issuesFile]).out);
      assert.ok(a.findings.some((f) => f.file === 'issue #6'));
      assert.deepStrictEqual(a, b);
    });
    test('without GitHub the run goes on and says what was not checked; --offline doesn\'t ask', () => {
      const r = cli(['--rule', 'issue,path'], { GH_FAILS: '1' });
      assert.strictEqual(r.code, 0);
      assert.match(r.err, /GitHub gave no issues \(HTTP 503\).*NOT checked/);
      assert.match(r.out, /knowledge\/guides\/path\.md/);
      assert.strictEqual(cli(['--rule', 'issue,path', '--offline'], { GH_FAILS: '1' }).err, '');
    });
    test('--strict fails on a sure finding only; unknown words and options are refused', () => {
      assert.strictEqual(cli(['--offline', '--strict']).code, 1);
      assert.strictEqual(cli(['--offline', '--strict', '--rule', 'planned']).code, 0, 'findings, none of them sure');
      assert.strictEqual(cli(['--offline']).code, 0);
      for (const a of [['--nope'], ['nope'], ['--rule', 'nope', '--offline'], ['quotes'], ['--issues', 'nowhere.json']]) assert.strictEqual(cli(a).code, 2, a.join(' '));
    });
    test('text and Markdown name the page, the line, the quote, the truth and the mend', () => {
      const text = cli(['--offline', '--rule', 'decision']).out;
      assert.match(text, /SURE knowledge\/guides\/decision\.md:10 {2}"ADR 0001"\n +decision 0001 was replaced.*Mend: name the decision/);
      assert.match(text, /stale-pages: \d+ pages read, 2 findings \(2 sure, 0 to look at\), 0 accepted before/);
      assert.match(cli(['--offline', '--md', '--rule', 'decision']).out, /^\| Rule[\s\S]*\| decision \| sure \| knowledge\/guides\/decision\.md:10 \| ADR 0001 \|/);
      assert.match(cli(['--offline', '--rule', 'default']).out, /compared 6 defaults/, 'an empty result is not mistaken for a check');
    });
    test('issue text can\'t give GitHub Actions a command', () => {
      const evil = path.join(top, 'evil.json');
      fs.writeFileSync(evil, JSON.stringify([{ number: 5, title: 'x\n::error::boo', state: 'closed', body: '' }]));
      const out = cli(['--issues', evil, '--rule', 'issue']).out;
      assert.match(out, /boo/);
      assert.doesNotMatch(out, /::/);
    });
    test('pairs as a command', () => assert.match(cli(['pairs', '--top', '3']).out, /^(\d\.\d\d {2}\S+ {2}\| {2}\S+ {2}\(.*\)\n){3}$/));
  }
  test('quotes: a reader\'s finding stands only when both quotes are in their files word for word', () => {
    const f = (a, b) => JSON.stringify({ rule: 'contradict', a: { file: 'knowledge/guides/path.md', quote: a }, b, claim: 'c', mend: 'm' });
    const b = { file: 'tools/here.js', quote: 'tools/here.js   stop' };
    const text = [f('Run `tools/old.js` first.', b), f('Run `tools/old.js` last.', b), f('Run `tools/old.js` first.', { file: 'tools/lost.js', quote: 'x' }), f('Run `tools/old.js` first.', { file: '../issues.json', quote: '[B-005] Saw' }), f('Run `tools/old.js` first.'), 'not json', f('Run `tools', b), f('Run `tools/o', b), ''].join('\r\n');
    const r = checkQuotes(repo, text);
    assert.strictEqual(r.good.length, 2);
    assert.strictEqual(r.good[0].a.line, 10);
    assert.match(r.bad[5].why, /^a: the quote is under 12 characters$/);
    assert.deepStrictEqual(r.bad.map((x) => [x.at, /^[^:]*/.exec(x.why)[0]]), [[2, 'a'], [3, 'b'], [4, 'b'], [5, 'b has no file or quote'], [6, 'not JSON'], [7, 'a']]);
    fs.writeFileSync(path.join(top, 'f.jsonl'), text);
    if (!without) { const c = cli(['quotes', path.join(top, 'f.jsonl')]); assert.strictEqual(c.code, 1); assert.match(c.out, /quotes: 2 findings hold, 6 struck out/); }
  });
} finally {
  fs.rmSync(top, { recursive: true, force: true, maxRetries: 5, retryDelay: 200 });
}
console.log(`test-stale-pages: ${passed} passed`);
