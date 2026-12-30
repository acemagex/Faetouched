#!/usr/bin/env node
// Mutation check for tools/test-agy.js (B-051): each mutant switches off one
// rule in a copy of the guard or the wrapper, and the tests must then fail.
//   node tools/test-agy-mutants.js
'use strict';
const fs = require('fs');
const { tempDir } = require('./temp.js');
const path = require('path');
const { spawnSync } = require('child_process');

const repo = path.resolve(__dirname, '..');
const mutants = [
  ['agy-guard.js', '/\\bcommit\\b[^\\n;&|{}]*$/i', '/\\bcommit\\b[^;&|{}]*$/i', 'a commit into main on a later line not seen'],
  ['agy-guard.js', '/\\bcommit\\b[^\\n;&|{}]*$/i', '/\\bcommit\\b[^\\n;&|]*$/i', 'a commit into main inside braces not seen'],
  ['agy-guard.js', '|[\\s;&|({"\'])(?:(', '|[\\s;&|({])(?:(', 'a cd right after a quote not seen'],
  ['agy-guard.js', '=> SKIPS_HOOK.test(t) || SKIPS_HOOK.test(', '=> SKIPS_HOOK.test(', 'commit -n inside a quoted command not seen'],
  ['agy-guard.js', "SKIPS_HOOK.test(t) || SKIPS_HOOK.test(t.replace(/\"[^\"]*\"|'[^']*'/g, '\"\"'));", 'SKIPS_HOOK.test(t);', 'commit -n after a message with a semicolon not seen'],
  ['agy-guard.js', 'f === null || mainAt(f)', 'false', 'commits into a named main folder allowed'],
  ['agy-guard.js', 'f === null || mainAt(f)', 'f !== null && mainAt(f)', 'a folder that cannot be told allowed'],
  ['agy-guard.js', 'if (!m[4] && folder) here = folder;', '', 'a change of folder forgotten'],
  ['agy-guard.js', '(at ? mainAt(at) : false)', 'false', "the command's own Cwd ignored"],
  ['agy-guard.js', 'isMain(dir), unchangedFromMain(root), isMain);', 'isMain(dir), unchangedFromMain(root), () => false);', 'the real branch of a named folder not asked'],
  ['agy-guard-run.js', "if (code !== 0) return denied(", "if (false) return denied(", 'a crashed guard\'s allow counts'],
  ['agy-guard-run.js', "catch { return denied('its answer is not JSON'); }", "catch { return { decision: 'allow' }; }", 'an unreadable answer allows'],
  ['agy-guard-run.js', '|| !DECISIONS.includes(a.decision)', '', 'an unknown decision is passed on'],
  ['agy-guard-run.js', "const timer = setTimeout(() => done(", "const timer = setTimeout(() => false && done(", 'a hung guard is waited for'],
  ['agy-guard-run.js', 'const DEADLINE = 10000;', 'const DEADLINE = 20000;', 'the runner answers too late'],
  ['agy-guard.js', "'tools/agy-guard-run.js',", '', 'the runner is not protected'],
  ['agy-guard.js', ' : readCommandProblem(args.CommandLine', ' : null && readCommandProblem(args.CommandLine', 'read runs get any command'],
  ['agy-guard.js', '  const bad = rest.find((a) => a.startsWith(\x27-\x27) && !flags.test(a));', '  const bad = null;', 'read run git flags unchecked'],
  ['agy-guard.js', 'write ? writeCommandProblem(args.CommandLine', 'write ? null && writeCommandProblem(args.CommandLine', 'write command forms off'],
  ['agy-guard.js', 'const META = { test: (s) => !SAFE.test(s) };', 'const META = { test: () => false };', 'metacharacters let through'],
  ['agy-guard.js', '      if (protectedPath(rel)) return deny(', '      if (false) return deny(', 'protected paths writable'],
  ['agy-guard.js', '  return t === r || t.startsWith(r + \'/\');', '  return true;', 'worktree containment off'],
  ['agy-guard.js', '  return deny(`the tool "${name}"', '  return { decision: \'allow\' }; deny(`the tool "${name}"', 'unknown tools allowed'],
  ['agy-guard.js', '\n    return unchanged(script) ? null : `${script} differs', '\n    return null; `${script} differs', 'changed Node pack tools runnable'],
  ['agy-guard.js', 'w.length === i + 2) return unchanged(script) ? null', 'w.length === i + 2) return null', 'changed PowerShell pack tools runnable'],
  ['agy-guard.js', "if (/--no-verify\\b|core\\.hookspath/i.test(t))", 'if (false)', 'hook skips allowed interactively'],
  ['agy-guard.js', '    if (onMain) return `${rule}', '    if (false) return `${rule}', 'commits on main allowed'],
  ['agy.js', 'if (percent >= need) return { on: true', 'if (percent > need) return { on: true', 'overflow threshold off by one'],
  ['agy.js', "['5-hour', reading.fiveHour, o.fiveHourAtLeast, reading.fiveHourResets],", '', '5-hour window ignored'],
  ['agy.js', "if (resets && now >= new Date(resets)) { notes.push", "if (false) { notes.push", 'window resets ignored'],
  ['agy.js', "if (!branch.startsWith('task/'))", 'if (false)', 'task branch check off'],
  ['agy.js', '  } catch { return `${wt}: the guard, the hooks', '  } catch { return null; return `${wt}: the guard, the hooks', 'tampered guard accepted'],
  ['agy.js', '  if (extra) return', '  if (false) return', 'untracked hook files accepted'],
  ['agy.js', '  if (file && !inside) d.problem', '  if (false) d.problem', 'runs read any file a log line names'],
  ['agy.js', "|| a === '--title' || a === '--model') out", ") out", 'value flags dropped'],
  ['agy.js', 'let brief = res.brief || res.question;', 'let brief = res.brief;', 'ask-claude question in the result file ignored'],
  ['agy.js', '  const pick = given != null && String(given).trim() ? String(given)', '  const pick = false ? String(given)', '--title ignored'],
  ['agy.js', '    if (fence) continue;\n', '', 'title: headings in code fences count'],
  ['agy.js', "FAETOUCHED_AGY_ROOT: cwd };\n\n  if (args['dry-run']) {", "FAETOUCHED_AGY_ROOT: cwd };\n\n  fs.mkdirSync(handoffs, { recursive: true }); fs.writeFileSync(briefCopy, briefText);\n  if (args['dry-run']) {", 'dry run writes the brief copy'],
  ['agy.js', "  if (!/^gemini-/.test(model)) {", '  if (false) {', 'reddit: Claude models allowed'],
  ['agy.js', "async function reddit(args) {\n  if (process.env.FAETOUCHED_DELEGATE === '1')", 'async function reddit(args) {\n  if (false)', 'reddit: no loop guard'],
  ['agy.js', 'Never invent thread titles, usernames, quotes, scores, dates or URLs, and never claim you opened a thread: you cannot. ', '', 'reddit: invented threads allowed'],
  ['agy-guard.js', "  'tools/agy-runs-pane/',\n", '', 'dropped pane path unprotected'],
  ['agy-guard.js', "if (!/^(list|read|grep|class)$/.test(w[2] || ''))", 'if (false)', 'any jar.js command allowed'],
  ['agy-guard.js', "  if (w[2] === 'class' && w.length !== 5) return", '  if (false) return', 'jar.js class takes extra words'],
  ['agy-guard.js', " && (a !== '--all' || w[2] === 'class'));", " && a !== '--all');", 'jar.js class takes --all'],
  ['agy-guard.js', '      if (kept) return deny(', '      if (false) return deny(', 'secrets files readable'],
  ['agy-guard.js', '  if (SECRET_SUFFIXES.some((s) => t.endsWith(s))) return', '  if (false) return', 'the credential files readable'],
  ['agy-guard.js', "  if (name === '.env' || name.startsWith('.env.')) return", '  if (false) return', '.env files readable'],
  ['agy-guard.js', "  try { out.push(fs.realpathSync.native(given.split('/').join(path.sep)).split(path.sep).join('/')); } catch { /* not there: judged as written */ }", '', 'a short name or a junction hides a secrets file'],
  ['agy-guard.js', '  return out.map((f) => f.toLowerCase());', '  return out;', 'a secrets file in other letter case readable'],
  ['agy-guard.js', '      if (odd) return deny(', '      if (false) return deny(', 'odd path forms accepted'],
  ['agy-guard.js', "    else return 'a device path that names no drive or share is refused in every session';", '    else s = rest;', 'device paths that name no drive accepted'],
  ['agy-guard.js', "  if (body.includes(':')) return ", '  if (false) return ', 'stream parts accepted'],
  ['agy-guard.js', "  for (const part of body.split('/')) {", '  for (const part of []) {', 'trailing dots and spaces accepted'],
  ['agy-guard.js', '    if (/^unc', '    if (false && /^unc', 'a share behind a device prefix refused'],
  ['agy-guard.js', '    else if (/^[A-Za-z]:(', '    else if (false && /^[A-Za-z]:(', 'a drive behind a device prefix refused'],
  ['agy-guard.js', ".filter(([k]) => !(name === 'view_code_item' && /^nodepath$/i.test(k)))", '.filter(() => true)', 'a symbol path taken for a file path'],
  ['agy-guard.js', ".filter(([k]) => !(name === 'view_code_item' && /^nodepath$/i.test(k)))", ".filter(([k]) => !(name === 'view_code_item' && /node/i.test(k)))", 'a file path under a key that holds node skipped'],
  ['agy-guard.js', ".filter(([k]) => !(name === 'view_code_item' && /^nodepath$/i.test(k)))", '.filter(([k]) => !/^nodepath$/i.test(k))', 'the symbol-path exception open to every tool'],
  ['agy-guard.js', '  for (let i = 0; i < s.length; i++) if (s.charCodeAt(i) < 32) return ', '  for (let i = 0; i < s.length; i++) if (false) return ', 'control characters accepted'],
  ['agy-guard.js', "      if (q.startsWith('/')) return deny(", '      if (false) return deny(', 'a rooted path with no drive accepted on a delegated run'],
  ['agy-guard.js', "      if (q.includes('%')) return deny(", '      if (false) return deny(', 'a path holding % accepted on a delegated run'],
  ['agy-guard.js', "  if (s.includes('?')) return 'a \"?\" in a path is refused in every session';", '', 'the NT prefix reaches a secrets file'],
  ['agy-guard.js', "  if (s.includes('?')) return 'a \"?\" is refused: no Windows file name holds one';", '', 'peek.js takes a path with the NT prefix'],
  ['agy.js', '  if (!readRule(root)) return ', '  if (false) return ', 'a run with no read rule is told to open main-folder files'],
  ['agy-guard.js', '      if (aliased) return deny(', '      if (false) return deny(', 'aliased names readable'],
  ['agy-guard.js', '    if (sub === \x27grep\x27 || sub === \x27ls-files\x27) return gitSearchProblem(sub, rest);\n    if (sub === \x27add\x27) {', '    if (sub === \x27grep\x27 || sub === \x27ls-files\x27) return null;\n    if (sub === \x27add\x27) {', 'write run git search flags unchecked'],
  ['agy-guard.js', "  const bad = rest.find((a) => a.startsWith('-') && !GIT_READ_FLAGS.test(a));\n  return bad ? `git ${sub} ${bad}: only plain flags are allowed` : null;", '  return null;', 'read run git log and show flags unchecked'],
  ['agy-guard.js', "  if (w.length !== need) return `tools/peek.js", '  if (false) return `tools/peek.js', 'peek.js takes extra words'],
  ['agy-guard.js', "  if (bad) return `tools/peek.js", '  if (false) return `tools/peek.js', 'peek.js options allowed'],
  ['agy-guard.js', "  return unchanged('tools/peek.js') ? null", '  return null', 'changed peek.js runnable'],
  ['agy-guard.js', "'tools/jar.js', 'tools/peek.js',", "'tools/jar.js',", 'peek.js unprotected'],
  ['peek.js', '  if (kept) throw new Error(', '  if (false) throw new Error(', 'peek.js opens a secrets file by name'],
  ['agy-guard.js', '    if (here && norm(here).toLowerCase() !== norm(root).toLowerCase()) return deny(', '    if (false) return deny(', 'commands run wherever agy stands'],
  ['agy-guard.js', '    if (Array.isArray(input.workspacePaths) && input.workspacePaths.length > 1) return deny(', '    if (false) return deny(', 'a second workspace folder accepted'],
  ['agy-guard.js', "  if (name === 'run_command' || FILE_TOOLS.has(name)) {\n    const here", "  if (name === 'run_command') {\n    const here", 'file changes allowed from another folder'],
  ['agy.js', '  const rule = write ? readRule(root) : null;', '  const rule = null;', 'a write run cannot read the main folder'],
  ['agy.js', '  const rule = write ? readRule(root) : null;', '  const rule = readRule(root);', 'a read run gets the read rule too'],
  ['agy.js', '  if (/[()]/.test(String(root))) return null;', '', 'a bracket in the folder name breaks the read rule'],
  ['agy-guard.js', '    const from = env.FAETOUCHED_AGY_ROOT || input.cwd || (Array.isArray(input.workspacePaths) && input.workspacePaths[0]) || undefined;', '    const from = env.FAETOUCHED_AGY_ROOT || undefined;', 'a relative path is judged against the hook folder'],
  ['agy.js', "String(root).split(path.sep).join('/')", 'String(root)', 'the read rule keeps backslashes'],
  ['peek.js', '  if (!inside(root, real(abs))) throw new Error(', '  if (false) throw new Error(', 'peek.js leaves the main folder'],
  ['peek.js', '  if (!inside(root, real(abs))) throw new Error(', '  if (!inside(root, abs)) throw new Error(', 'peek.js follows a junction out of the main folder'],
  ['peek.js', '    if (e.isSymbolicLink() || hidden(abs)) continue;', '    if (e.isSymbolicLink()) continue;', 'peek.js walks into secrets files'],
  ['peek.js', "    .filter((e) => e.name !== '.git' && !hidden(path.join(dir, e.name)))", '', 'peek.js lists secrets files and .git'],
  ['peek.js', '    if (e.isDirectory()) { if (!SKIP_DIRS.has(e.name)) walk(abs, each); }', '    if (e.isDirectory()) { walk(abs, each); }', 'peek.js walks .git and node_modules'],
  ['peek.js', "    if (e.name === 'local' && fs.existsSync(path.join(dir, '.git'))) continue;", '', 'peek.js walks the temporary files of the tools'],
  ['peek.js', '  const alias = aliasProblem(target);\n  if (alias) throw new Error(', '  const alias = null;\n  if (alias) throw new Error(', 'peek.js takes aliased and .git paths'],
  ['agy-guard.js', "  if (bad) return `tools/jar.js", "  if (false) return `tools/jar.js", 'jar.js options allowed'],
  ['agy-guard.js', "  return unchanged('tools/jar.js') ? null", '  return null', 'changed jar.js runnable'],
  ['agy-guard.js', "=== 'tools/jar.js') return jarProblem(w, unchanged);", "=== 'tools/jar.js') return null;", 'read run jar.js unchecked'],
  ["agy-guard.js","const SAFE = /^[A-Za-z0-9 ._/\\\\:=+-]+$/;","const SAFE = /^[A-Za-z0-9 ._/\\\\:=+,-]+$/;","leading comma let through"],
  ["agy-guard.js","const script = head === 'node' ? (w[1] || '')","const script = true ? (w[1] || '')","any program may run tools/jar.js or tools/peek.js"],
  ['agy-guard.js', ": readCommandProblem(args.CommandLine || '', unchanged);", ": readCommandProblem(args.CommandLine || '', () => true);", 'read run runs a changed jar.js'],
  ['agy.js', "if (key.startsWith('meter:') && Array.isArray(lines))", 'if (false)', 'readings in the plugin store missed'],
  ['agy.js', 'Date.parse(r.at) > Date.parse(best.at)', 'false', 'an older reading wins'],
  ['agy.js', "  p = p.replace(/^\\uFEFF?---", "  if (false) p = p.replace(/^\\uFEFF?---", 'an agent file\'s header sent as instructions'],
  ['agy.js', '  if (own) lines.push(', '  if (false) lines.push(', 'role prompt not passed'],
  ['agy.js', "  p = p.split('CLAUDE.md').join('AGENTS.md');\n", '', 'role prompt keeps CLAUDE.md'],
  ['agy.js', '  if (write) p = p.replace(', '  if (false) p = p.replace(', 'write run told not to commit'],
  ['agy-guard.js', '      if (scratch && !within(scratch, root, root) && within(scratch, p, root)) continue;', '      if (scratch && within(scratch, p, root)) continue;', 'artifact folder over the root trusted'],
  ['agy-guard.js', '      if (alias) return deny(', '      if (false) return deny(', 'Windows path aliases accepted'],
  ['agy-guard.js', '    if (args.Cwd && norm(args.Cwd, root)', '    if (false && norm(args.Cwd, root)', 'Cwd anywhere'],
  ['agy-guard.js', "'tools/secret-scan.ps1', 'tools/commit-gate.ps1',", '', 'hook scripts unprotected'],
];

module.exports = { planted: { in: 'tools', faults: mutants.map(([file, from, , name]) => ({ file, from, name })) } }; // for tools/check-faults.js
if (require.main !== module) return;
const work = tempDir('agy-mutants-');
let survived = 0;
// A fresh copy of everything test-agy.js loads.
function freshCopy() {
  fs.rmSync(path.join(work, 'tools'), { recursive: true, force: true });
  fs.rmSync(path.join(work, '.claude'), { recursive: true, force: true });
  fs.rmSync(path.join(work, '.agents'), { recursive: true, force: true });
  fs.mkdirSync(path.join(work, 'tools'), { recursive: true });
  fs.mkdirSync(path.join(work, '.claude'));
  fs.mkdirSync(path.join(work, '.agents'));
  // agy-live.js: agy.js loads it (B-113); the copy list missed it until B-117, so every run of this check stopped at its baseline.
  for (const n of ['agy-guard.js', 'agy.js', 'agy-live.js', 'agy-guard-run.js', 'ask-claude.js', 'peek.js', 'temp.js', 'test-agy.js']) fs.copyFileSync(path.join(repo, 'tools', n), path.join(work, 'tools', n));
  fs.copyFileSync(path.join(repo, '.claude', 'agy-routes.json'), path.join(work, '.claude', 'agy-routes.json'));
  fs.cpSync(path.join(repo, '.claude', 'agents'), path.join(work, '.claude', 'agents'), { recursive: true }); // the role prompts (B-056)
  // agy.js run refuses a read run without the guard hook's registration (the dry-run test).
  for (const n of ['hooks.json', 'guard-failed.json']) fs.copyFileSync(path.join(repo, '.agents', n), path.join(work, '.agents', n));
}
// Returns the exit code; never exits itself, so the copy is always cleaned up.
function runAll() {
  // The unmutated copy must pass, or every mutant would look killed.
  freshCopy();
  const base = spawnSync(process.execPath, [path.join(work, 'tools', 'test-agy.js')], { encoding: 'utf8' });
  if (base.status !== 0) { console.log('the unmutated copy fails its tests, so the mutants prove nothing:\n' + base.stdout.split('\n').filter((l) => !l.startsWith('ok')).join('\n')); return 2; }
  for (const [file, from, to, label] of mutants) {
    freshCopy();
    const target = path.join(work, 'tools', file);
    const text = fs.readFileSync(target, 'utf8');
    if (text.split(from).length !== 2) { console.log(`anchor for "${label}" not found exactly once in ${file}: update this mutant`); return 2; }
    fs.writeFileSync(target, text.split(from).join(to));
    const r = spawnSync(process.execPath, [path.join(work, 'tools', 'test-agy.js')], { encoding: 'utf8' });
    const killed = r.status !== 0;
    if (!killed) survived++;
    console.log(`${killed ? 'killed  ' : 'SURVIVED'} ${label}`);
  }
  if (survived) { console.log(`${survived} mutant(s) survived: the tests miss them`); return 1; }
  console.log(`all ${mutants.length} mutants killed`);
  return 0;
}
let code;
try { code = runAll(); } finally { fs.rmSync(work, { recursive: true, force: true }); }
process.exit(code);
