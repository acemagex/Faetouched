#!/usr/bin/env node
// Tests for tools/agy-guard.js, tools/agy.js and tools/ask-claude.js (B-051):
//   node tools/test-agy.js          (mutants: node tools/test-agy-mutants.js)
// The worktree test makes a throwaway repository in the OS temp folder.
'use strict';
const assert = require('assert');
const { execFileSync, spawnSync } = require('child_process');
const fs = require('fs');
const os = require('os');
const path = require('path');
const { decide, secretProblem } = require('./agy-guard.js');
const { latestWeekly, readingFrom, overflowGate, worktreeProblem, runArgs } = require('./agy.js');
const peek = require('./peek.js');

let failures = 0;
// An async test's failures land after its await, so its promise is kept and
// awaited before the summary; a sync test reports at once.
const pending = [];
function test(name, fn) {
  const fail = (err) => { failures++; console.log('FAIL ' + name + ': ' + err.message); };
  try {
    const r = fn();
    if (r && typeof r.then === 'function') { pending.push(r.then(() => console.log('ok   ' + name), fail)); return; }
    console.log('ok   ' + name);
  } catch (err) { fail(err); }
}
const cmd = (line, extra = {}) => ({ toolCall: { name: 'run_command', args: { CommandLine: line, ...extra } } });
const tool = (name, args, more = {}) => ({ toolCall: { name, args }, ...more });
const yes = (r) => assert.ok(r.decision === 'allow' || r.decision === 'auto_approve', JSON.stringify(r));
const no = (r, re) => { assert.strictEqual(r.decision, 'deny', JSON.stringify(r)); if (re) assert.match(r.reason, re); };
const WT = 'C:/repo/.tasks/B-051';
const interactive = {};
const readRun = { FAETOUCHED_DELEGATE: '1', FAETOUCHED_AGY_MODE: 'read', FAETOUCHED_AGY_ROOT: 'C:/repo' };
const writeRun = { FAETOUCHED_DELEGATE: '1', FAETOUCHED_AGY_MODE: 'write', FAETOUCHED_AGY_ROOT: WT };
const same = () => true;
const changed = () => false;

// --- interactive sessions: allow, minus the best-effort refusals
test('interactive: ordinary commands are allowed, never auto-approved', () => {
  for (const line of ['git status', 'git log --oneline -5', 'node tools/jar.js list create', 'npm --prefix visualizer run build', 'git merge-base main HEAD', 'git log --no-merges']) {
    assert.strictEqual(decide(cmd(line), interactive, true).decision, 'allow', line);
  }
});
test('interactive: destructive ops, force-pushes, direct main pushes, rewrites and hook skips are refused; feature-branch pushes allowed', () => {
  for (const line of ['git push --force', 'git push -f origin feat', 'git push origin main', 'git rebase main', 'git reset --hard HEAD~1',
    'git branch -D x', 'git branch -f main HEAD~3', 'git checkout --force main',
    'git commit --no-verify -m x', 'git -c core.hooksPath=nul commit -m x', 'git clean -fd']) {
    no(decide(cmd(line), interactive, false), /guard/);
  }
  no(decide(cmd('git push'), interactive, true), /main/);
  for (const line of ['git push -u origin task/123', 'git pull', 'git merge main', 'gh pr create --fill']) {
    yes(decide(cmd(line), interactive, false), line);
  }
});
test('interactive: a commit is judged by every folder the command names, not only the workspace', () => {
  const at = path.resolve('/w/.tasks/B-1');
  const main = path.resolve('/w');
  const ask = (line, extra = {}) => decide({ toolCall: { name: 'run_command', args: { CommandLine: line, ...extra } }, cwd: at }, interactive, false, undefined, (f) => path.resolve(f) === main);
  for (const line of ['git commit -m x', 'git -C . commit -m x', 'git -C ../B-2 commit -m x', 'cd tools; git commit -m x', 'git add a; git commit -F msg.txt', 'git commit --amend --no-edit', 'git commit -am x',
    'cmd /c "cd tools && git commit -m x"', 'git -c core.autocrlf=false commit -m x', 'powershell -c "git commit -m x"', 'git commit -C HEAD', 'git commit -m x\ngit commit -C HEAD', 'cd.. ; git status']) yes(ask(line), line);
  for (const line of ['git -C ../.. commit -m x', 'git -C "' + main + '" commit -m x', "git -C '" + main + "' commit -m x", 'cd ../..; git commit -m x', 'cd ..; cd ..; git commit -m x', 'cd .. ; git -C .. commit -m x', 'Set-Location -Path ../..; git commit -m x', 'pushd ../.. && git commit -m x', 'cd /d ../.. && git commit -m x',
    'git --work-tree ../.. commit -m x', 'git --work-tree=../.. commit -m x', 'git -C $home/x commit -m x', '$env:GIT_DIR = "x"; git commit -m x', 'git -C ../.. cherry-pick abc',
    'cmd /c "cd /d ' + main + ' && git commit -m x"', 'cmd /c "cd /d ../.. && git commit -m x"', 'powershell -NoProfile -Command "cd ' + main + '; git commit -m x"', 'powershell -NoProfile -Command "Set-Location \'' + main + '\'; git commit -m x"',
    'cd..; cd..; git commit -m x', 'git commit -m "task work"\ngit -C ' + main + ' commit -m "now"', '# commit the claim on main\ngit -C ' + main + ' commit -m "now"',
    'git commit -m @\'\nWork\n\nCo-Authored-By: x\n\'@\ngit -C ' + main + ' commit -m "now"', 'if (git commit -m x) { git -C ' + main + ' commit -m y }', 'CD ../..; git commit -m x', 'git commit -m x; git -C ../.. commit -m y']) no(ask(line), /task branch/);
  no(ask('git commit -m x', { Cwd: main }), /task branch/);
  no(ask('git commit -m x', { Cwd: '../..' }), /task branch/);
  yes(ask('git commit -m x', { Cwd: '../B-2' }));
  yes(ask('git -C ../.. status'));
  no(decide({ toolCall: { name: 'run_command', args: { CommandLine: 'git commit -m x' } }, cwd: main }, interactive, false, undefined, (f) => path.resolve(f) === main), /task branch/);
  no(decide({ toolCall: { name: 'run_command', args: { CommandLine: 'git -C . commit -m x' } }, cwd: at }, interactive, true, undefined, () => false), /task branch/);
});
test('interactive: a long line is judged quickly', () => {
  const started = Date.now();
  decide(cmd('git commit -m x; cd a; '.repeat(1400)), interactive, false, undefined, () => false);
  decide(cmd('git ' + '--option '.repeat(400) + 'x'), interactive, false);
  decide(cmd('git ' + '-c --a '.repeat(400) + 'x'), interactive, false);
  assert(Date.now() - started < 3000, `${Date.now() - started} ms`);
});
test('interactive: the short and indirect ways to a refused thing are refused too', () => {
  for (const line of ['git update-ref refs/heads/main abc', 'node tools/review-queue.js record abc --verdict PASS', 'git commit -n -m x', 'git commit -nm x', 'git commit -anm x', 'git commit -m "a; b" -n', 'cmd /c "git commit -n -m x"', 'cmd /c "git commit -m x -n"', 'git commit -m x -n; git status', 'git -c a=b commit -n']) no(decide(cmd(line), interactive, false), /guard/);
  for (const line of ['node tools/task.js status', 'node tools/review-queue.js status', 'git commit -m x', 'git log -n 3', 'git commit -m "x"; git log -n 1', 'git commit -F m.txt; powershell -NoProfile -ExecutionPolicy Bypass -File tools\\recycle.ps1 m.txt',
    'git grep -n "pull"', 'git log --grep pull', 'git log --grep=commit -n 3', 'git grep commit -n', 'git commit -uno -m x', 'git commit -m "the pull and the record"', 'Select-String -Path tools/review-queue.js -Pattern record']) yes(decide(cmd(line), interactive, false));
});
test('interactive: commits on main are refused, on a task branch allowed', () => {
  no(decide(cmd('git commit -m x'), interactive, true), /task branch/);
  no(decide(cmd('git checkout task/x; git commit -m x'), interactive, true), /task branch/);
  yes(decide(cmd('git commit -m x'), interactive, false));
});

// --- delegated read runs: no shell, read tools only, writes only to agy's artifact folder
test('read run: only git search commands, plain flags, no shell syntax', () => {
  for (const line of ['git grep -n writeCommandProblem -- tools', 'git ls-files tools', 'git log --oneline -3', 'git show --stat HEAD', 'git grep -i -l overflow']) {
    assert.strictEqual(decide(cmd(line), readRun, false).decision, 'auto_approve', line);
  }
  for (const line of ['echo $(git push)', 'Get-ChildItem | Where-Object { git push }', 'echo hi 1>C:/x', 'git diff --output=C:/x', 'git grep -Oevil x',
    'git grep --open-files-in-pager=x y', 'git -c diff.external=x diff', 'git commit -m x', 'git add a', 'git grep "a b"', 'find . -delete',
    'node tools/agents-rules.js --check', 'node tools/evil.js', 'powershell -NoProfile -ExecutionPolicy Bypass -File tools/check-knowledge.ps1']) {
    no(decide(cmd(line), readRun, false, same), /read-only run/);
  }
});
test('read run: mod jars through jar.js, no options, while it matches main (B-056; class since B-117)', () => {
  for (const line of ['node tools/jar.js list create', 'node tools/jar.js read create META-INF/mods.toml', 'node tools/jar.js grep --all Steam', 'node tools\\jar.js grep create Steam', 'node ./tools/jar.js list create']) {
    assert.strictEqual(decide(cmd(line), readRun, false, same).decision, 'auto_approve', line);
  }
  for (const line of ['node tools/jar.js class mending', 'node tools/jar.js javap mending x', 'node tools/jar.js grep x -J-XX:VMOptionsFile=o.txt', 'node tools/jar.js list -X', 'node tools/jar.js', 'node tools/jar.js grep x @args.txt']) {
    no(decide(cmd(line), readRun, false, same), /read-only run: (tools\/jar\.js|shell metacharacters)/); // @ fails the character allowlist first
  }
  no(decide(cmd('node tools/jar.js list create'), readRun, false, changed), /differs from main/);
  no(decide(cmd('node tools/jar.js list create', { Cwd: 'C:/repo/minecraft' }), readRun, false, same), /workspace root only/);
  for (const line of ['cscript tools/jar.js list x', 'powershell tools/jar.js list x', 'nodejs tools/jar.js list x', 'node --require=x tools/jar.js list y']) {
    no(decide(cmd(line), readRun, false, same), /read-only run/); // only node itself, with the script second
  }
});
test('a leading comma is refused: PowerShell strips it, so ,--output would reach git as an option (B-056)', () => {
  for (const line of ['git diff ,--output=C:/x', 'git grep ,-Oevil x', 'git log ,--output=C:/x', 'node tools/jar.js list ,-X', 'git grep -n a,b']) {
    no(decide(cmd(line), readRun, false, same), /metacharacters/);
  }
  for (const line of ['git diff ,--output=C:/x', 'git add ,-f secret.txt', 'git show ,--output=C:/x HEAD']) {
    no(decide(cmd(line), writeRun, false, same), /metacharacters/);
  }
});
test('read run: read tools pass, other tools are refused by name', () => {
  for (const t of ['read_file', 'search_web', 'list_dir', 'grep_search']) yes(decide(tool(t, { Path: 'C:/repo/AGENTS.md' }), readRun, false));
  for (const t of ['run_workflow', 'copy_file', 'send_command_input', 'delete_file', 'mystery']) no(decide(tool(t, { Path: 'C:/repo/x' }), readRun, false), /isn't on a delegated run's list/);
});
test('read run: file tools only into agy\'s artifact folder', () => {
  const scratch = 'C:/Users/x/.gemini/antigravity-cli/brain/abc';
  yes(decide(tool('write_file', { Path: scratch + '/plan.md', Content: 'x' }, { artifactDirectoryPath: scratch }), readRun, false));
  no(decide(tool('write_file', { Path: 'C:/repo/x.md', Content: 'x' }, { artifactDirectoryPath: scratch }), readRun, false), /read-only/);
  no(decide(tool('edit_file', { Path: scratch + '/../../evil.md', Target: 'a', Replacement: 'b' }, { artifactDirectoryPath: scratch }), readRun, false), /read-only/);
  no(decide(tool('write_file', { Content: 'x' }), readRun, false), /without a path/);
});

// --- delegated write runs: exact command forms, worktree files minus the protected ones
test('write run: the exact command forms are auto-approved', () => {
  for (const line of ['git status --short', 'git diff --stat', 'git log --oneline -3', 'git show --stat HEAD', 'git add minecraft/kubejs/a.js knowledge/b.md',
    'git commit -F .claude/handoffs/commit-msg.txt', 'git commit -q -F .claude/handoffs/m.txt', 'node tools/jar.js list create',
    'node tools/agents-rules.js --check', 'powershell -NoProfile -ExecutionPolicy Bypass -File tools/check-knowledge.ps1']) {
    assert.strictEqual(decide(cmd(line), writeRun, false, same).decision, 'auto_approve', line);
  }
});
test('write run: nesting, redirects, git options and everything else are refused', () => {
  for (const line of ['echo $(git push)', 'git log | head', 'git status; git push', 'git diff --output=C:/x', 'git -c diff.external=x diff',
    'git -C C:/repo commit -F x', 'git commit -m "x"', 'git commit --no-verify -F .claude/handoffs/m.txt', 'git add .', 'git add -A',
    'git add ../outside.txt', 'git add C:/x', 'git add .agents/hooks.json', 'git add tools/agy-guard.js', 'git checkout main', 'git push',
    'npm install', 'node tools/evil.js', 'node tools/agents-rules.js', 'node -e 1', 'powershell -File tools/recycle.ps1 C:/x',
    'powershell -Command "x"', 'find . -delete', 'git grep -Oevil x', 'echo hi 1>x', 'node tools/ask-claude.js q.md', 'agy -p hi']) {
    no(decide(cmd(line), writeRun, false, same), /write run/);
  }
});
test('write run: a pack tool the run changed is refused', () => {
  no(decide(cmd('node tools/jar.js list create'), writeRun, false, changed), /differs from main/);
  no(decide(cmd('node tools/agents-rules.js --check'), writeRun, false, changed), /differs from main/);
  no(decide(cmd('powershell -NoProfile -ExecutionPolicy Bypass -File tools/check-knowledge.ps1'), writeRun, false, changed), /differs from main/);
});
test('commands run in the workspace root only (no Cwd elsewhere, not even a subfolder)', () => {
  no(decide(cmd('git status', { Cwd: 'C:/repo' }), writeRun, false, same), /workspace root only/);
  no(decide(cmd('node tools/jar.js list x', { Cwd: WT + '/minecraft' }), writeRun, false, same), /workspace root only/);
  no(decide(cmd('git status', { Cwd: '..' }), writeRun, false, same), /workspace root only/);
  no(decide(cmd('git grep -n x', { Cwd: 'C:/repo/sub' }), readRun, false), /workspace root only/);
  yes(decide(cmd('git status', { Cwd: WT }), writeRun, false, same));
  yes(decide(cmd('git status', { Cwd: '.' }), writeRun, false, same));
});
test('curly quotes and other characters outside the allowlist are refused', () => {
  for (const line of ['git grep \u201c-Ocmd /c calc\u201d -e x', 'git log \u2018--output=C:/x\u2019']) no(decide(cmd(line), readRun, false), /metacharacters/);
  for (const line of ['git diff \u201c--output=C:/x\u201d HEAD', 'git add \u201c-A\u201d', 'git status\u00a0--short', 'git add caf\u00e9.txt']) no(decide(cmd(line), writeRun, false, same), /metacharacters/);
});
test('git add refuses pathspec magic, ./-prefixed protected files and .git parts', () => {
  for (const line of ['git add :/', 'git add :(glob)x', 'git add ./.agents/hooks.json', 'git add .//tools/agy-guard.js', 'git add sub/.git/config', 'git add tools/secret-scan.ps1', 'git add ./', 'git add .gitattributes']) {
    no(decide(cmd(line), writeRun, false, same), /git add|metacharacters/);
  }
});
test('Windows path aliases and relative paths are judged as the workspace sees them', () => {
  for (const p of [WT + '/tools/agy-guard.js::$DATA', WT + '/tools/AGY-GU~1.JS', WT + '/AGENTS~1/hooks.json', WT + '/.git::$DATA', WT + '/GIT~1',
    WT + '/notes/x.md.', WT + '/notes/x.md ', WT + '/notes/nul', WT + '/notes/CON.txt', '\\\\server\\share\\x', '\\\\?\\C:\\x', WT + '/sub/.git/config', WT + '/sub/.GIT/HEAD']) {
    no(decide(tool('write_file', { Path: p, Content: 'x' }), writeRun, false), /refused/);
  }
  no(decide(tool('write_file', { Path: '../B-052/tools/agy-guard.js', Content: 'x' }), writeRun, false), /outside the task worktree/);
  yes(decide(tool('write_file', { Path: 'notes/x.md', Content: 'x' }), writeRun, false));
  no(decide(tool('write_file', { Path: 'tools/agy-guard.js', Content: 'x' }), writeRun, false), /protected/);
});
test('jar.js: no options but --all, and none for class, which hands -J to the JVM', () => {
  for (const line of ['node tools/jar.js list create', 'node tools/jar.js read create META-INF/mods.toml', 'node tools/jar.js grep create Steam --all']) {
    assert.strictEqual(decide(cmd(line), writeRun, false, same).decision, 'auto_approve', line);
  }
  for (const line of ['node tools/jar.js class mending -J-Xlog:gc:file=C:/x', 'node tools/jar.js class mending x y', 'node tools/jar.js grep x -J-XX:VMOptionsFile=o.txt', 'node tools/jar.js list -X', 'node tools/jar.js']) {
    no(decide(cmd(line), writeRun, false, same), /jar\.js/);
  }
  no(decide(cmd('git status @PSVersionTable'), readRun, false), /metacharacters/);
});
test('an artifact folder that contains the workspace is not trusted', () => {
  no(decide(tool('write_file', { Path: 'C:/repo/AGENTS.md', Content: 'x' }, { artifactDirectoryPath: 'C:/' }), readRun, false), /read-only/);
});
test('the scripts the hooks and allowed commands run are protected too', () => {
  no(decide(cmd('git add tools/./agy-guard.js'), writeRun, false, same), /git add/);
  for (const rel of ['tools/secret-scan.ps1', 'tools/commit-gate.ps1', 'tools/review-queue.js', 'tools/task.js', 'tools/agents-rules.js', 'tools/check-knowledge.ps1', 'tools/jar.js', '.gitattributes', '.gitignore',
    '.secret-scan-ignore', 'tools/kubejs-lint.js', '_agents/hooks.json', '.agent/hooks.json', '_agent/x', 'plugins.json', 'skills.json']) {
    no(decide(tool('write_file', { Path: WT + '/' + rel, Content: 'x' }), writeRun, false), /protected/);
  }
  yes(decide(tool('write_file', { Path: WT + '/tools/structure-dev.js', Content: 'x' }), writeRun, false));
});
test('write run: file tools inside the worktree, never the guard, hooks or .claude/', () => {
  yes(decide(tool('write_file', { Path: WT + '/minecraft/kubejs/x.js', Content: 'x' }), writeRun, false));
  yes(decide(tool('edit_file', { Path: WT.replace(/\//g, '\\') + '\\AGENTS.md', Target: 'a', Replacement: 'b' }), writeRun, false));
  yes(decide(tool('write_file', { Path: WT + '/.claude/handoffs/commit-msg.txt', Content: 'x' }), writeRun, false));
  no(decide(tool('write_file', { Path: 'C:/repo/AGENTS.md', Content: 'x' }), writeRun, false), /outside the task worktree/);
  no(decide(tool('write_file', { Path: WT + '-evil/x', Content: 'x' }), writeRun, false), /outside/);
  no(decide(tool('write_file', { Path: WT + '/sub/../../B-052/x', Content: 'x' }), writeRun, false), /outside/);
  for (const rel of ['.agents/hooks.json', '.agents/guard-failed.json', 'tools/agy-guard.js', 'tools/agy-guard-run.js', 'tools/agy.js', '.githooks/pre-commit', '.claude/settings.json', '.AGENTS/hooks.json', '.claude/handoffs/../settings.json']) {
    no(decide(tool('write_file', { Path: WT + '/' + rel, Content: 'x' }), writeRun, false), /protected/);
  }
  no(decide(tool('write_file', { Path: WT + '/.git/config', Content: 'x' }), writeRun, false), /\.git path part/);
});

// --- what a run may read (B-117): the main folder, never a secrets file
test('no run opens a secrets file with a file tool, however the path is written (B-117)', () => {
  const secrets = ['C:/repo/minecraft/kubejs/config/web_server.json', 'minecraft/config/resourceful-config-web.json',
    'C:\\repo\\MINECRAFT\\Config\\Resourceful-Config-Web.json', 'C:/repo/.claude/settings.local.json', 'C:/repo/sub/.env', 'C:/repo/.env.local',
    WT + '/../../minecraft/kubejs/config/web_server.json', WT + '/minecraft/kubejs/config/web_server.json'];
  for (const env of [interactive, readRun, writeRun]) {
    for (const p of secrets) {
      for (const t of ['read_file', 'view_file', 'grep_search', 'list_dir', 'write_file', 'edit_file']) no(decide(tool(t, { Path: p, Content: 'x' }), env, false), /secrets file|\.env file/);
    }
    no(decide(tool('grep_search', { SearchPath: secrets[0], Query: 'x' }), env, false), /secrets file/);
  }
  // Their neighbours stay readable.
  for (const p of ['C:/repo/minecraft/kubejs/config/common.json', 'C:/repo/minecraft/config/jei/jei-client.ini', 'C:/repo/docs/env.md', 'C:/repo/.claude/settings.json']) {
    yes(decide(tool('read_file', { Path: p }), readRun, false));
    yes(decide(tool('read_file', { Path: p }), writeRun, false));
    yes(decide(tool('read_file', { Path: p }), interactive, false));
  }
});
test('a delegated read of an aliased name or a .git part is refused outright (B-117)', () => {
  for (const env of [readRun, writeRun]) {
    for (const p of ['C:/repo/minecraft/kubejs/config/WEB_SE~1.JSON', 'C:/repo/notes/a.txt::$DATA', 'C:/repo/notes/a.txt.', 'C:/repo/notes/nul',
      'C:/repo/.git/config', '\\\\?\\C:\\repo\\x']) {
      no(decide(tool('read_file', { Path: p }), env, false), /refused/);
    }
  }
});
test('a write run reads the main folder and still changes nothing there (B-117)', () => {
  for (const p of ['C:/repo/reference/source/create/README.md', 'C:/repo/minecraft/logs/latest.log', 'C:/repo/minecraft/mods/.index/create.pw.toml']) {
    yes(decide(tool('read_file', { Path: p }), writeRun, false));
    no(decide(tool('write_file', { Path: p, Content: 'x' }), writeRun, false), /outside the task worktree/);
  }
});
test('write run: the read run' + String.fromCharCode(39) + 's two search commands, plain flags only (B-117)', () => {
  for (const line of ['git grep -n runArgs -- tools', 'git ls-files tools', 'git grep -i -l overflow']) {
    assert.strictEqual(decide(cmd(line), writeRun, false, same).decision, 'auto_approve', line);
  }
  for (const line of ['git grep -Oevil x', 'git grep --open-files-in-pager=x y', 'git ls-files --others', 'git grep --no-index x']) {
    no(decide(cmd(line), writeRun, false, same), /only plain flags/);
  }
  for (const line of ['git log --output=C:/x', 'git show --output=C:/x HEAD']) no(decide(cmd(line), readRun, false, same), /only plain flags/);
});
test('jar.js class: exactly a jar and a class, no options, on both kinds of run (B-117)', () => {
  for (const env of [readRun, writeRun]) {
    yes(decide(cmd('node tools/jar.js class create com.simibubi.create.Create'), env, false, same));
    for (const line of ['node tools/jar.js class create', 'node tools/jar.js class create a.B c.D', 'node tools/jar.js class create -J-Xmx1g',
      'node tools/jar.js class -J-Xshare:dump a.B', 'node tools/jar.js class create --all', 'node tools/jar.js class create a.B -J-Xmx1g']) {
      no(decide(cmd(line), env, false, same), /jar\.js/);
    }
    no(decide(cmd('node tools/jar.js class create a.B'), env, false, changed), /differs from main/);
  }
});
test('peek.js: list, tree and grep with no options, while it matches main (B-117)', () => {
  for (const env of [readRun, writeRun]) {
    for (const line of ['node tools/peek.js list reference/source', 'node tools/peek.js tree reference/source/create', 'node tools/peek.js grep reference/source/create Steam',
      'node tools\\peek.js list minecraft/logs', 'node ./tools/peek.js grep minecraft/logs/latest.log ERROR']) {
      assert.strictEqual(decide(cmd(line), env, false, same).decision, 'auto_approve', line);
    }
    for (const line of ['node tools/peek.js', 'node tools/peek.js cat x', 'node tools/peek.js grep x', 'node tools/peek.js grep a b c', 'node tools/peek.js list -x',
      'node tools/peek.js list a b', 'node tools/peek.js tree', 'node tools/peek.js grep -e x']) {
      no(decide(cmd(line), env, false, same), /peek\.js/);
    }
    no(decide(cmd('node tools/peek.js list reference'), env, false, changed), /differs from main/);
    no(decide(cmd('nodejs tools/peek.js list reference'), env, false, same), /run/);
  }
  no(decide(tool('write_file', { Path: WT + '/tools/peek.js', Content: 'x' }), writeRun, false), /protected/);
});
test('peek.js looks only inside the main folder and never shows a secrets file, .git or node_modules (B-117)', () => {
  const base = fs.mkdtempSync(path.join(os.tmpdir(), 'peek-'));
  try {
    const put = (rel, text) => { const f = path.join(base, rel); fs.mkdirSync(path.dirname(f), { recursive: true }); fs.writeFileSync(f, text); };
    put('reference/source/mod/A.java', 'class A {\n  int steam;\n}\n');
    put('minecraft/kubejs/config/web_server.json', '{"note": "HIDDEN-steam-LINE"}');
    put('minecraft/kubejs/config/common.json', '{"steam": 1}');
    put('.git/config', 'steam');
    put('node_modules/x/steam.js', 'steam');
    put('.env', 'steam=1');
    put('big.bin', 'steam' + String.fromCharCode(0) + 'steam');
    const all = (r) => r.lines.join('\n');
    const listed = peek.list(base, 'minecraft/kubejs/config');
    assert.ok(/common\.json/.test(all(listed)) && !/web_server/.test(all(listed)), all(listed));
    assert.match(all(listed), /1 entries in minecraft\/kubejs\/config/);
    assert.ok(!/\.git|\.env/.test(all(peek.list(base, '.'))), all(peek.list(base, '.')));
    const t = all(peek.tree(base, '.'));
    assert.ok(/reference\/source\/mod\/A\.java/.test(t) && !/web_server|\.git|node_modules|\.env/.test(t), t);
    const g = peek.grep(base, '.', 'steam');
    assert.ok(g.found && /A\.java:2: int steam;/.test(all(g)) && /common\.json:1:/.test(all(g)), all(g));
    assert.ok(!/HIDDEN|web_server|node_modules|\.git|\.env|big\.bin/.test(all(g)), all(g));
    assert.match(all(g), /2 matching lines in 2 files searched under \.; 1 skipped/);
    const none = peek.grep(base, 'reference', 'zzz');
    assert.ok(!none.found && /0 matching lines in 1 files searched/.test(all(none)));
    assert.throws(() => peek.grep(base, 'minecraft/kubejs/config/web_server.json', 'x'), /secrets file/);
    assert.throws(() => peek.list(base, '../outside'), /outside the main folder/);
    assert.throws(() => peek.tree(base, 'C:/Windows'), /outside the main folder/);
    assert.throws(() => peek.grep(base, '.git/config', 'x'), /\.git path part/);
    assert.throws(() => peek.grep(base, '.env', 'x'), /\.env file/);
    assert.throws(() => peek.grep(base, '.', '('), /not a JavaScript regex/);
    assert.throws(() => peek.run(['grep', '.'], base), /usage/);
    assert.throws(() => peek.run(['list', '.', 'extra'], base), /usage/);
    assert.ok(peek.run(['tree', 'reference'], base).found);
  } finally {
    fs.rmSync(base, { recursive: true, force: true });
  }
});

test('a secrets file is refused under every name Windows gives it, in every session (B-117 reviews)', () => {
  const base = fs.realpathSync.native(fs.mkdtempSync(path.join(os.tmpdir(), 'guard-names-')));
  const BS = String.fromCharCode(92);
  const devices = [BS + BS + '?' + BS, BS + BS + '.' + BS];
  const sessions = [interactive, readRun, writeRun];
  try {
    const dir = path.join(base, 'minecraft', 'kubejs', 'config');
    fs.mkdirSync(dir, { recursive: true });
    const file = path.join(dir, 'web_server.json');
    const plain = path.join(dir, 'common.json');
    fs.writeFileSync(file, '{}');
    fs.writeFileSync(plain, '{}');
    const link = path.join(base, 'jlink');
    fs.symlinkSync(dir, link, 'junction');
    // Other names of the one file: letter case, a junction, the 8.3 short name where this drive keeps them.
    const named = [file.toUpperCase(), path.join(link, 'web_server.json')];
    const asked = spawnSync('cmd.exe', ['/d', '/s', '/c', '"for %I in ("' + file + '") do @echo %~sI"'], { encoding: 'utf8', windowsVerbatimArguments: true });
    const short = String(asked.stdout || '').trim();
    if (short && short.toLowerCase() !== file.toLowerCase() && fs.existsSync(short)) named.push(short);
    // Each again behind a device prefix, and through the drive's admin share where one answers.
    for (const p of named.slice()) for (const pre of devices) named.push(pre + p);
    const share = BS + BS + 'localhost' + BS + file[0] + '$' + file.slice(2);
    if (fs.existsSync(share)) named.push(share, BS + BS + '?' + BS + 'UNC' + share.slice(1));
    for (const p of named) {
      // No alias rule runs in the author's own sessions, so there the real name must be found.
      no(decide(tool('read_file', { Path: p }), interactive, false), /secrets file/);
      no(decide(tool('write_file', { Path: p, Content: 'x' }), interactive, false), /secrets file/);
      for (const env of [readRun, writeRun]) no(decide(tool('read_file', { Path: p }), env, false), /secrets file/);
      assert.ok(secretProblem(p), p);
    }
    // Forms nothing here needs are refused outright in every session, whatever file they name.
    for (const target of [file, plain, path.join(link, 'web_server.json')]) {
      const odd = [target + '::$DATA', target + ':stream', target + '.', target + ' ', target + '. .'];
      for (const p of odd.slice()) for (const pre of devices) odd.push(pre + p);
      for (const env of sessions) for (const p of odd) no(decide(tool('read_file', { Path: p }), env, false), /refused in every session/);
    }
    const afterDrive = file.slice(2);
    for (const p of [devices[0] + 'GLOBALROOT' + BS + 'GLOBAL??' + BS + file, devices[1] + 'GLOBALROOT' + BS + '??' + BS + file,
      devices[0] + 'Volume{00000000-0000-0000-0000-000000000000}' + afterDrive, devices[1] + 'pipe' + BS + 'x', devices[0] + 'GLOBALROOT' + BS + 'GLOBAL??' + BS + plain]) {
      for (const env of sessions) no(decide(tool('read_file', { Path: p }), env, false), /names no drive or share/);
      no(decide(tool('write_file', { Path: p, Content: 'x' }), interactive, false), /names no drive or share/);
    }
    // The real name is found under a device path too, by the secrets test alone, where this machine opens it.
    const global = devices[0] + 'GLOBALROOT' + BS + 'GLOBAL??' + BS + file;
    if (fs.existsSync(global)) assert.ok(secretProblem(global), global);
    // The NT prefix \??\ reaches the same places and Windows opens it as written, while Node and path.resolve
    // rewrite it, so no look-up would find the real name: any "?" in a path is refused, in every session.
    const nt = BS + '??' + BS;
    for (const p of [nt + file, nt + 'UNC' + BS + 'localhost' + BS + file[0] + '$' + afterDrive, nt + 'GLOBALROOT' + BS + 'Device' + BS + 'HarddiskVolume1' + afterDrive,
      nt + 'Volume{00000000-0000-0000-0000-000000000000}' + afterDrive, nt + path.join(link, 'web_server.json'), nt + plain, path.join(dir, 'web_serv?r.json')]) {
      for (const env of sessions) no(decide(tool('read_file', { Path: p }), env, false), /a "\?" in a path is refused/);
    }
    // A file path under an argument whose name merely holds "node" is still a file path.
    no(decide(tool('read_file', { NodeModulesPath: file }), interactive, false), /secrets file/);
    // Harmless files stay readable: plain, through the junction, behind a drive or share prefix, with a ~ in the name.
    for (const p of [plain, path.join(link, 'common.json'), devices[0] + plain, devices[1] + plain,
      devices[0] + 'UNC' + BS + 'srv' + BS + 'share' + BS + 'notes' + BS + 'a.txt', path.join(base, 'a~b.txt'), path.join(base, '.envrc')]) {
      yes(decide(tool('read_file', { Path: p }), interactive, false));
    }
    yes(decide(tool('read_file', { Path: plain }), writeRun, false));
    // A symbol path given to a code tool is not a file path: its "::" is no stream.
    yes(decide(tool('view_code_item', { File: plain, NodePath: 'Guard::decide' }), interactive, false));
    // A relative path is judged against the folder agy works in, not the hook's own.
    for (const rel of ['jlink/web_server.json', 'minecraft/kubejs/config/web_server.json']) {
      no(decide({ ...tool('read_file', { Path: rel }), cwd: base }, interactive, false), /secrets file/);
      no(decide({ ...tool('read_file', { Path: rel }), workspacePaths: [base] }, interactive, false), /secrets file/);
    }
    yes(decide({ ...tool('read_file', { Path: 'jlink/common.json' }), cwd: base }, interactive, false));
  } finally {
    fs.rmSync(base, { recursive: true, force: true });
  }
});
test('a delegated run runs and changes nothing unless agy works in its one folder (B-117 review)', () => {
  const MAIN = 'C:/repo';
  const at = (call, extra) => ({ ...call, ...extra });
  yes(decide(at(cmd('git status'), { cwd: WT, workspacePaths: [WT] }), writeRun, false, same));
  yes(decide(at(cmd('git status'), { cwd: WT.split('/').join(String.fromCharCode(92)) }), writeRun, false, same));
  yes(decide(at(cmd('git status'), { workspacePaths: [WT] }), writeRun, false, same));
  // agy puts an added folder first and works there: a worktree run would commit on main.
  no(decide(at(cmd('git status'), { cwd: MAIN, workspacePaths: [MAIN, WT] }), writeRun, false, same), /own folder/);
  no(decide(at(cmd('git commit -F .claude/handoffs/m.txt'), { cwd: MAIN, workspacePaths: [MAIN, WT] }), writeRun, false, same), /own folder/);
  no(decide(at(cmd('git add notes/x.md'), { workspacePaths: [MAIN, WT] }), writeRun, false, same), /own folder/);
  no(decide(at(cmd('git status'), { cwd: WT, workspacePaths: [WT, MAIN] }), writeRun, false, same), /2 workspace folders/);
  no(decide(at(tool('write_file', { Path: WT + '/notes/x.md', Content: 'x' }), { cwd: MAIN }), writeRun, false), /own folder/);
  no(decide(at(tool('edit_file', { Path: 'notes/x.md', Target: 'a', Replacement: 'b' }), { cwd: WT, workspacePaths: [WT, MAIN] }), writeRun, false), /2 workspace folders/);
  no(decide(at(cmd('git status'), { cwd: 'C:/elsewhere' }), readRun, false, same), /own folder/);
  yes(decide(at(cmd('git status'), { cwd: MAIN, workspacePaths: [MAIN] }), readRun, false, same));
  // A read is not held to it: it changes nothing wherever agy stands.
  yes(decide(at(tool('read_file', { Path: MAIN + '/AGENTS.md' }), { cwd: MAIN, workspacePaths: [MAIN, WT] }), writeRun, false));
  // The author's own sessions are not held to it either.
  yes(decide(at(cmd('git status'), { cwd: 'C:/anywhere', workspacePaths: ['C:/anywhere', 'C:/other'] }), interactive, false));
});
test('a write run gets one read rule for the main folder and no second workspace folder (B-117 review)', () => {
  const w = runArgs('p', 'gemini-x', 30, true, 'C:/repo');
  assert.strictEqual(w[w.length - 2], '--settings');
  assert.deepStrictEqual(JSON.parse(w[w.length - 1]), { permissions: { allow: ['read_file(C:/repo)'] } });
  const win = runArgs('p', 'gemini-x', 30, true, ['C:', 'repo', 'sub'].join(path.sep));
  assert.deepStrictEqual(JSON.parse(win[win.length - 1]).permissions.allow, ['read_file(C:/repo/sub)']);
  for (const a of [w, runArgs('p', 'gemini-x', 30, false, 'C:/repo')]) assert.ok(!a.includes('--add-dir'), a.join(' '));
  // A bracket in the folder's name would end the rule early: no rule, so the run reads its worktree only.
  assert.ok(!runArgs('p', 'gemini-x', 30, true, 'C:/odd (folder)').includes('--settings'));
  const r = runArgs('p', 'gemini-x', 30, false, 'C:/repo');
  // And such a run is not told to open main-folder files, which would end it; a run with the rule is.
  const told = (main) => require('./agy.js').preamble('builder', 'gemini-x', true, WT, 'task/B-1', main);
  assert.ok(/Open its files by absolute path/.test(told('C:/repo')) && /tools\/peek\.js/.test(told('C:/repo')));
  assert.ok(!/Open its files by absolute path/.test(told('C:/odd (folder)')) && /cannot open files there/.test(told('C:/odd (folder)')) && /tools\/peek\.js/.test(told('C:/odd (folder)')));
  assert.ok(!r.includes('--settings') && r.includes('accept-edits') && r.includes('30m'));
});
test('peek.js judges a junction by where it leads (B-117 review)', () => {
  const base = fs.mkdtempSync(path.join(os.tmpdir(), 'peek-links-'));
  const outside = fs.mkdtempSync(path.join(os.tmpdir(), 'peek-out-'));
  try {
    const put = (root, rel, text) => { const f = path.join(root, rel); fs.mkdirSync(path.dirname(f), { recursive: true }); fs.writeFileSync(f, text); };
    put(base, 'minecraft/kubejs/config/web_server.json', '{"note": "HIDDEN-steam-LINE"}');
    put(base, 'minecraft/kubejs/config/common.json', '{"steam": 1}');
    put(base, 'docs/a.txt', 'steam here');
    put(outside, 'far.txt', 'steam far away');
    fs.symlinkSync(outside, path.join(base, 'out'), 'junction');
    fs.symlinkSync(path.join(base, 'minecraft', 'kubejs', 'config'), path.join(base, 'jlink'), 'junction');
    const all = (r) => r.lines.join(String.fromCharCode(10));
    assert.throws(() => peek.tree(base, 'out'), /outside the main folder/);
    assert.throws(() => peek.list(base, 'out'), /outside the main folder/);
    assert.throws(() => peek.grep(base, 'out', 'steam'), /outside the main folder/);
    assert.throws(() => peek.grep(base, 'out/far.txt', 'steam'), /outside the main folder/);
    assert.throws(() => peek.grep(base, 'jlink/web_server.json', 'x'), /secrets file/);
    assert.throws(() => peek.list(base, String.fromCharCode(92) + '??' + String.fromCharCode(92) + 'x'), /is refused: no Windows file name holds one/);
    const viaLink = all(peek.grep(base, 'jlink', 'steam'));
    assert.ok(/common\.json:1:/.test(viaLink) && !/HIDDEN|web_server/.test(viaLink), viaLink);
    assert.ok(!/web_server/.test(all(peek.list(base, 'jlink'))) && !/web_server/.test(all(peek.tree(base, 'jlink'))));
    // A walk from above follows no junction: neither the far file nor a second copy of the folder shows.
    const whole = all(peek.grep(base, '.', 'steam'));
    assert.ok(/docs\/a\.txt:1:/.test(whole) && !/far\.txt|HIDDEN|jlink|out\//.test(whole), whole);
    assert.match(whole, /2 matching lines in 2 files searched/);
  } finally {
    fs.rmSync(base, { recursive: true, force: true });
    fs.rmSync(outside, { recursive: true, force: true });
  }
});

test('the passing review' + String.fromCharCode(39) + 's notes: control characters, plain paths on a delegated run, the symbol-path exception (B-117)', () => {
  const BS = String.fromCharCode(92);
  // No Windows file name holds a control character; .NET's marshaller stops at a NUL and opens what stands before it.
  for (const env of [interactive, readRun, writeRun]) {
    for (const p of ['C:/repo/minecraft/kubejs/config/web_server.json' + String.fromCharCode(0), 'C:/repo/notes/a' + String.fromCharCode(9) + '.txt', 'C:/repo/notes/a.txt' + String.fromCharCode(10)]) {
      no(decide(tool('read_file', { Path: p }), env, false), /control character/);
      no(decide(tool('write_file', { Path: p, Content: 'x' }), env, false), /control character/);
    }
  }
  // A delegated run names a file by its drive or relative to its own folder. A path that starts at the root with
  // no drive, or holds a %, could mean another place to a tool that joins or expands it than it does to this check.
  for (const env of [readRun, writeRun]) {
    for (const p of [BS + 'jlink' + BS + 'web_server.json', '/notes/a.txt', '%X%/notes/a.txt', 'C:/repo/%TEMP%/a.txt', 'notes/100%.txt']) {
      no(decide(tool('read_file', { Path: p }), env, false), /no drive letter|"%"/);
    }
    yes(decide(tool('read_file', { Path: 'C:/repo/notes/a.txt' }), env, false));
    yes(decide(tool('read_file', { Path: 'notes/a.txt' }), env, false));
  }
  no(decide(tool('read_file', { Path: '/notes/a.txt' }), readRun, false), /no drive letter/);
  no(decide(tool('read_file', { Path: 'notes/100%.txt' }), readRun, false), /"%"/);
  no(decide(tool('write_file', { Path: WT + '/%X%/a.txt', Content: 'x' }), writeRun, false), /"%"/);
  no(decide(tool('edit_file', { Path: '/notes/a.txt', Target: 'a', Replacement: 'b' }), writeRun, false), /no drive letter/);
  // The author's own sessions are not held to it: there such a path is resolved like any other.
  yes(decide(tool('read_file', { Path: '/notes/a.txt' }), interactive, false));
  yes(decide(tool('read_file', { Path: 'notes/100%.txt' }), interactive, false));
  // The symbol-path exception is for the one tool that takes a symbol path.
  yes(decide(tool('view_code_item', { File: 'C:/repo/tools/agy-guard.js', NodePath: 'Guard::decide' }), interactive, false));
  no(decide(tool('read_file', { NodePath: 'C:/repo/minecraft/kubejs/config/web_server.json' }), interactive, false), /secrets file/);
  no(decide(tool('view_file', { NodePath: 'C:/repo/notes/a.txt::$DATA' }), interactive, false), /refused in every session/);
  // And for that tool it covers the one key: a file path under another key that merely holds "node" is judged.
  no(decide(tool('view_code_item', { NodeModulesPath: 'C:/repo/minecraft/kubejs/config/web_server.json' }), interactive, false), /secrets file/);
});

// --- the weekly gate
const cfg = { overflow: { weeklyAtLeast: 95, maxReadingAgeMinutes: 90 } };
const now = new Date('2026-11-23T22:00:00Z');
test('the latest seven_day reading is found past torn and unrelated lines', () => {
  const text = [
    '{"kind":"turn","at":"2026-11-23T20:00:00Z","limits":{"five_hour":10,"seven_day":60}}',
    '{"kind":"agent","at":"2026-11-23T21:00:00Z"}',
    '{"kind":"turn","at":"2026-11-23T21:30:00Z","limits":{"five_hour":50,"seven_day":96},"resets":{"seven_day":"2026-11-25T00:00:00Z"}}',
    '{"kind":"turn","seven_day": torn',
  ].join('\n');
  assert.deepStrictEqual(latestWeekly(text), { percent: 96, at: '2026-11-23T21:30:00Z', resets: '2026-11-25T00:00:00Z', fiveHour: 50, fiveHourResets: undefined });
  assert.strictEqual(latestWeekly('{"kind":"agent"}'), null);
});
test('the newest reading wins, whether in the plugin store or an old decision log', () => {
  const base = fs.mkdtempSync(path.join(os.tmpdir(), 'agy-reading-'));
  try {
    const line = (at, seven) => JSON.stringify({ kind: 'turn', at, limits: { seven_day: seven } });
    const store = path.join(base, 'store');
    const log = path.join(base, 'log.jsonl');
    assert.strictEqual(readingFrom(base, { log, store }), null, 'nothing anywhere');
    fs.mkdirSync(store);
    fs.writeFileSync(path.join(store, 'model-router_x-1.json'), JSON.stringify({
      meterFolders: ['a'],
      'adjustments:a:why': [line('2026-11-23T23:00:00Z', 99)], // not meter lines
      'meter:a': [line('2026-11-23T19:00:00Z', 50), line('2026-11-23T20:00:00Z', 60)],
      'meter:b': [line('2026-11-23T21:00:00Z', 70), '{"kind":"agent"}'],
      'meter:c': [line('2026-11-23T18:00:00Z', 40)],
    }));
    fs.writeFileSync(path.join(store, 'model-router_x-2.json'), '{ half');
    fs.writeFileSync(path.join(store, 'companion_x-1.json'), JSON.stringify({ 'meter:a': [line('2026-11-23T22:30:00Z', 98)] }));
    assert.strictEqual(readingFrom(base, { log, store }).percent, 70);
    fs.writeFileSync(log, line('2026-11-23T20:30:00Z', 65) + '\n');
    assert.strictEqual(readingFrom(base, { log, store }).percent, 70, 'an older log line loses');
    fs.appendFileSync(log, line('2026-11-23T22:00:00Z', 80) + '\n');
    assert.strictEqual(readingFrom(base, { log, store }).percent, 80, 'a newer log line wins');
    fs.writeFileSync(log, 'x'.repeat(300000) + '\n' + line('2026-11-23T22:10:00Z', 81) + '\n');
    assert.strictEqual(readingFrom(base, { log, store }).percent, 81, 'the end of a long log is read');
    fs.writeFileSync(log, line('2026-11-23T22:20:00Z', 82) + '\n' + 'x'.repeat(300000) + '\n');
    assert.strictEqual(readingFrom(base, { log, store }).percent, 70, 'its start is not');
    const kept = process.env.FAETOUCHED_PLUGIN_STORE;
    process.env.FAETOUCHED_PLUGIN_STORE = store;
    try { assert.strictEqual(readingFrom(base, { log }).percent, 70, 'the store named by the environment'); } finally {
      if (kept === undefined) delete process.env.FAETOUCHED_PLUGIN_STORE; else process.env.FAETOUCHED_PLUGIN_STORE = kept;
    }
  } finally { fs.rmSync(base, { recursive: true, force: true }); }
});
test('the 5-hour window at 95% turns overflow on too; each window\'s own reset counts', () => {
  const c = { overflow: { weeklyAtLeast: 95, fiveHourAtLeast: 95, maxReadingAgeMinutes: 90 } };
  const r = (percent, fiveHour, fiveHourResets = '2026-11-23T23:00:00Z') => ({ percent, fiveHour, at: '2026-11-23T21:30:00Z', resets: '2026-11-25T00:00:00Z', fiveHourResets });
  assert.strictEqual(overflowGate(r(60, 95), c, now).on, true);
  assert.match(overflowGate(r(60, 97), c, now).why, /5-hour 97%/);
  assert.strictEqual(overflowGate(r(60, 94), c, now).on, false);
  assert.strictEqual(overflowGate(r(60, 99, '2026-11-23T21:45:00Z'), c, now).on, false);
  assert.strictEqual(overflowGate(r(96, 10), c, now).on, true);
  assert.strictEqual(overflowGate(r(60, null), c, now).on, false);
  const text = '{"kind":"turn","at":"2026-11-23T21:30:00Z","limits":{"five_hour":97,"seven_day":60},"resets":{"five_hour":"2026-11-23T23:00:00Z","seven_day":"2026-11-25T00:00:00Z"}}';
  assert.deepStrictEqual(latestWeekly(text), { percent: 60, at: '2026-11-23T21:30:00Z', resets: '2026-11-25T00:00:00Z', fiveHour: 97, fiveHourResets: '2026-11-23T23:00:00Z' });
});
test('overflow is on only at 95% or more, fresh and before the reset', () => {
  const r = (percent, at = '2026-11-23T21:30:00Z', resets = '2026-11-25T00:00:00Z') => ({ percent, at, resets });
  assert.strictEqual(overflowGate(r(95), cfg, now).on, true);
  assert.strictEqual(overflowGate(r(94), cfg, now).on, false);
  assert.strictEqual(overflowGate(r(99, '2026-11-23T19:00:00Z'), cfg, now).on, false);
  assert.strictEqual(overflowGate(r(99, '2026-11-23T21:30:00Z', '2026-11-23T21:45:00Z'), cfg, now).on, false);
  assert.strictEqual(overflowGate(null, cfg, now).on, false);
});

// --- runs: the run list and one run, from a fixture log and result files
test('runs lists newest first and shows a run with its brief, reply and reopen command', () => {
  const { readRuns, formatRunList, formatRun } = require('./agy.js');
  const base = fs.mkdtempSync(path.join(os.tmpdir(), 'agy-runs-'));
  try {
    fs.mkdirSync(path.join(base, '.claude', 'handoffs'), { recursive: true });
    const put = (name, obj) => fs.writeFileSync(path.join(base, '.claude', 'handoffs', name), JSON.stringify(obj));
    put('a-scout-result.json', { brief: '# old brief', result: { status: 'SUCCESS', response: 'found it\nfaetouched guard: read-only run: no', usage: { input_tokens: 100, output_tokens: 9 } } });
    put('b-ask-claude-result.json', { result: { result: 'claude says hi', is_error: false } });
    fs.writeFileSync(path.join(base, '.claude', 'handoffs', 'b-ask-claude-question.md'), '# the question');
    const lines = [
      { at: '2026-11-23T20:00:00Z', role: 'scout', model: 'claude-sonnet-5-5-low', write: false, forced: true, gate: 'weekly 60% is under 95%', status: 'SUCCESS', seconds: 9, usage: { input_tokens: 100, output_tokens: 9 }, conversation: 'conv-1', result: '.claude/handoffs/a-scout-result.json' },
      'torn line {',
      { at: '2026-11-23T21:00:00Z', role: 'ask-claude', model: 'sonnet', exit: 0, error: false, seconds: 11, usage: { input_tokens: 6, cache_read_input_tokens: 50000, output_tokens: 500 }, session: 'sess-1', result: '.claude/handoffs/b-ask-claude-result.json' },
      { at: '2026-11-23T22:00:00Z', role: 'builder', model: 'claude-sonnet-5-5-medium', write: true, branch: 'task/B-1', status: 'SUCCESS', seconds: 20, result: '.claude/handoffs/gone-result.json' },
    ];
    fs.writeFileSync(path.join(base, '.claude', 'agy-log.jsonl'), lines.map((l) => (typeof l === 'string' ? l : JSON.stringify(l))).join('\n') + '\n');
    const runs = readRuns(base);
    assert.deepStrictEqual(runs.map((r) => r.role), ['builder', 'ask-claude', 'scout']);
    const list = formatRunList(runs);
    assert.match(list, /^1 +\S+ \S+ +builder .*task\/B-1/m);
    assert.match(list, /ask-claude .*50006 in \/ 500 out/);
    assert.match(list, /scout .*forced/);
    assert.match(formatRunList(runs, 1), /2 older; --all/);
    const scout = formatRun(runs[2], 3, base);
    assert.match(scout, /--- brief\n# old brief/);
    assert.match(scout, /guard refusals quoted in the reply: 1/);
    assert.match(scout, /agy --conversation conv-1/);
    const ask = formatRun(runs[1], 2, base);
    assert.match(ask, /--- brief\n# the question/);
    assert.match(ask, /claude say(s)? hi/);
    assert.match(ask, /claude\.ps1 --resume sess-1/);
    assert.match(formatRun(runs[0], 1, base), /result file missing/);
    assert.match(formatRunList([]), /no runs logged/);
  } finally {
    fs.rmSync(base, { recursive: true, force: true });
  }
});

// --- runs: failed runs, crafted log lines, and titles
test('runs shows a failed run in full and refuses a log line naming a file outside handoffs', () => {
  const { readRuns, runDetails } = require('./agy.js');
  const base = fs.mkdtempSync(path.join(os.tmpdir(), 'agy-runs-guard-'));
  try {
    fs.mkdirSync(path.join(base, '.claude', 'handoffs'), { recursive: true });
    fs.writeFileSync(path.join(base, '.claude', 'handoffs', 'y-result.json'), JSON.stringify({ brief: 'by', spawnError: 'ETIMEDOUT timed out', stderr: 'boom', result: null }));
    fs.mkdirSync(path.join(base, 'outside'));
    fs.writeFileSync(path.join(base, 'outside', 'creds.json'), JSON.stringify({ outsideMarker: 'do-not-serve' }));
    fs.writeFileSync(path.join(base, '.claude', 'agy-log.jsonl'), [
      JSON.stringify({ at: '2026-11-23T21:00:00Z', role: 'researcher', model: 'm', exit: null, spawnError: 'ETIMEDOUT timed out', result: '.claude/handoffs/y-result.json' }),
      JSON.stringify({ at: '2026-11-23T22:00:00Z', role: 'scout', model: 'm', status: 'SUCCESS', result: '../outside/creds.json' }),
      JSON.stringify({ at: '2026-11-23T23:00:00Z', role: 'scout', model: 'm', status: 'SUCCESS', result: '.claude/handoffs/../../outside/creds.json' }),
    ].join('\n') + '\n');
    const runs = readRuns(base);
    const failed = runDetails(runs[2], 3, base);
    assert.strictEqual(failed.problem, '');
    assert.strictEqual(failed.brief, 'by');
    assert.match(failed.error, /ETIMEDOUT/);
    assert.strictEqual(failed.stderr, 'boom');
    for (const n of [1, 2]) {
      const crafted = runDetails(runs[n - 1], n, base);
      assert.match(crafted.problem, /refused/);
      assert.ok(!JSON.stringify(crafted).includes('do-not-serve'), 'a file outside handoffs was read');
    }
  } finally {
    fs.rmSync(base, { recursive: true, force: true });
  }
});
test('a run\'s title: --title, else the brief\'s first heading, one line and capped; shown by runs', () => {
  const { briefTitle, parseArgs, formatRunList, formatRun } = require('./agy.js');
  assert.strictEqual(briefTitle('﻿# Title one\nbody'), 'Title one');
  assert.strictEqual(briefTitle('some text\r\n## Find the ore tags ##\r\nmore\n# later'), 'Find the ore tags');
  assert.strictEqual(briefTitle('#   \n```bash\n# list the jars\n```\n~~~\n# not this\n~~~\n# The real one'), 'The real one');
  assert.strictEqual(briefTitle('# From the brief', 'Given  title\n'), 'Given title');
  assert.strictEqual(briefTitle('# From the brief', '  '), 'From the brief');
  assert.strictEqual(briefTitle('no heading at all\n#not a heading'), '');
  assert.strictEqual(briefTitle('# ' + 'x'.repeat(200)).length, 120);
  // Value flags keep their values (ask-claude's --model was dropped into the positionals before).
  const a = parseArgs(['q.md', '--model', 'opus', '--title', 'Second opinion', '--force']);
  assert.deepStrictEqual(a, { _: ['q.md'], model: 'opus', title: 'Second opinion', force: true });
  const run = { at: '2026-11-23T20:00:00Z', role: 'scout', title: 'Find the ore tags', model: 'm', status: 'SUCCESS' };
  assert.match(formatRunList([run]), /scout +Find the ore tags +m /);
  assert.match(formatRun(run, 1), /^run 1: "Find the ore tags", scout on m/);
  assert.match(formatRunList([{ ...run, title: undefined }]), /^1 .*scout +m /m);
});
test('a write run may not recreate the dropped runs pane, which an installed plugin still runs unguarded', () => {
  for (const f of ['main.mjs', 'index.html']) {
    no(decide(tool('write_file', { Path: WT + '/tools/agy-runs-pane/' + f, Content: 'x' }), writeRun, false), /protected/);
  }
});
test('a delegated run gets its role\'s own instructions from .claude/agents, adapted (B-056)', () => {
  const { preamble } = require('./agy.js');
  const base = fs.mkdtempSync(path.join(os.tmpdir(), 'agy-role-'));
  try {
    fs.mkdirSync(path.join(base, '.claude', 'agents'), { recursive: true });
    const agent = (name, body, nl = '\n') => fs.writeFileSync(path.join(base, '.claude', 'agents', name + '.md'), ['---', 'name: ' + name, 'model: claude-x', '---', '', body, ''].join(nl));
    agent('scout', 'Never guess an ID.', '\r\n');
    agent('builder', 'Follow CLAUDE.md exactly. Never create image or sound files. Do not commit or push. Report every file you changed.');
    const scout = preamble('scout', 'm', false, base, '', base);
    assert.match(scout, /The scout subagent's instructions, which apply to you too: Never guess an ID\./);
    const builder = preamble('builder', 'm', true, 'C:/wt', 'task/B-1', base);
    assert.match(builder, /Follow AGENTS\.md exactly\. Never create image or sound files\. Report every file you changed\./);
    assert.ok(!/CLAUDE\.md|Do not commit/.test(builder), 'CLAUDE.md or "Do not commit" left in a write run');
    assert.match(preamble('builder', 'm', false, base, '', base), /Do not commit or push\./); // a read run keeps it
    assert.ok(!/subagent's instructions/.test(preamble('analyst', 'm', false, base, '', base)), 'a role with no prompt gets none');
    assert.ok(!/subagent's instructions/.test(preamble('scout', 'm', false, base, '', path.join(base, 'nowhere'))), 'no agent file, no prompt');
    // The real file has a prompt for every role agy-routes.json routes (when present locally).
    const { loadCfg, resolveLocalClaudeFile } = require('./agy.js');
    const routesFile = resolveLocalClaudeFile(path.join(__dirname, '..'), 'agy-routes.json');
    if (fs.existsSync(routesFile)) {
      const { rolePrompt } = require('./agy.js');
      const cfg = loadCfg(path.join(__dirname, '..')).roles;
      const routed = Object.keys(cfg);
      // A route that stands in for another agent (`as`, B-115) takes that agent's prompt.
      const agentOf = (r) => cfg[r].as || r;
      for (const r of routed) assert.ok(rolePrompt(agentOf(r), false), `.claude/agents has no instructions for ${r} (agent ${agentOf(r)})`);
      // A write role's real prompt, adapted, must not forbid the commit its run makes.
      for (const r of routed.filter((x) => cfg[x].write)) {
        const p = preamble(agentOf(r), 'm', true, 'C:/wt', 'task/B-1', path.join(__dirname, '..'));
        assert.ok(!/(do not|don't|never)\s+commit/i.test(p), `the ${r} write-run preamble still forbids committing`);
        assert.match(p, new RegExp(`The ${agentOf(r)} subagent's instructions`));
      }
      // The suite's builds: a write route on Opus that reads the builder's instructions.
      assert.strictEqual(cfg['suite-builder'].as, 'builder');
      assert.strictEqual(cfg['suite-builder'].write, true);
      assert.match(cfg['suite-builder'].model, /^claude-opus-/);
    }
  } finally {
    fs.rmSync(base, { recursive: true, force: true });
  }
});
test('runs shows an ask-claude question kept in its result file, with no side file', () => {
  const { runDetails } = require('./agy.js');
  const base = fs.mkdtempSync(path.join(os.tmpdir(), 'agy-ask-q-'));
  try {
    fs.mkdirSync(path.join(base, '.claude', 'handoffs'), { recursive: true });
    fs.writeFileSync(path.join(base, '.claude', 'handoffs', 'q-ask-claude-result.json'), JSON.stringify({ question: '# Is the gate right?', result: { result: 'yes', is_error: false } }));
    const d = runDetails({ at: '2026-11-24T10:00:00Z', role: 'ask-claude', model: 'sonnet', exit: 0, error: false, result: '.claude/handoffs/q-ask-claude-result.json' }, 1, base);
    assert.strictEqual(d.brief, '# Is the gate right?');
    assert.strictEqual(d.reply, 'yes');
  } finally {
    fs.rmSync(base, { recursive: true, force: true });
  }
});
test('agy.js run --dry-run reports the title it would log', () => {
  const base = fs.mkdtempSync(path.join(os.tmpdir(), 'agy-title-'));
  try {
    const brief = path.join(base, 'brief.md');
    fs.writeFileSync(brief, '# Count the stone variants\nDo it.');
    const env = { ...process.env };
    delete env.FAETOUCHED_DELEGATE;
    const dry = (extra) => JSON.parse(spawnSync(process.execPath, [path.join(__dirname, 'agy.js'), 'run', 'scout', brief, '--force', '--dry-run', ...extra], { encoding: 'utf8', env }).stdout);
    const handoffs = path.join(__dirname, '..', '.claude', 'handoffs');
    const before = fs.existsSync(handoffs) ? fs.readdirSync(handoffs).length : 0;
    assert.strictEqual(dry([]).title, 'Count the stone variants');
    assert.strictEqual(dry(['--title', 'Stone count']).title, 'Stone count');
    // A dry run writes nothing (the brief copy once landed among the real run records).
    assert.strictEqual(fs.existsSync(handoffs) ? fs.readdirSync(handoffs).length : 0, before);
  } finally {
    fs.rmSync(base, { recursive: true, force: true });
  }
});

// --- the worktree check, on a throwaway repository
test('a write worktree must be this repo, on task/*, with the guard hook', () => {
  const base = fs.mkdtempSync(path.join(os.tmpdir(), 'agy-test-'));
  try {
    const repo = path.join(base, 'repo');
    const g = (...a) => execFileSync('git', a, { cwd: repo, stdio: 'ignore' });
    fs.mkdirSync(repo);
    g('init', '-q', '-b', 'main');
    g('config', 'core.autocrlf', 'false');
    g('-c', 'user.name=t', '-c', 'user.email=t@t', 'commit', '-q', '--allow-empty', '-m', 'root');
    g('worktree', 'add', '-q', path.join(base, 'wt-bare'), '-b', 'task/B-0');
    assert.match(worktreeProblem(path.join(base, 'wt-bare'), repo), /no \.agents\/hooks\.json/);
    // The guard files committed on main, so task branches start with them.
    fs.mkdirSync(path.join(repo, '.agents'));
    fs.mkdirSync(path.join(repo, 'tools'));
    fs.mkdirSync(path.join(repo, '.githooks'));
    fs.writeFileSync(path.join(repo, '.agents', 'hooks.json'), '{"guard":1}');
    fs.writeFileSync(path.join(repo, 'tools', 'agy-guard.js'), '// guard v1');
    fs.writeFileSync(path.join(repo, 'tools', 'secret-scan.ps1'), '# scan');
    fs.writeFileSync(path.join(repo, '.githooks', 'pre-commit'), '#!/bin/sh');
    g('add', '--', '.agents', 'tools', '.githooks');
    g('-c', 'user.name=t', '-c', 'user.email=t@t', 'commit', '-q', '-m', 'guard');
    g('worktree', 'add', '-q', path.join(base, 'wt-task'), '-b', 'task/B-1');
    g('worktree', 'add', '-q', path.join(base, 'wt-other'), '-b', 'feature/x');
    const wt = path.join(base, 'wt-task');
    assert.strictEqual(worktreeProblem(wt, repo), null);
    for (const [rel, text] of [['tools/agy-guard.js', '// tampered'], ['tools/secret-scan.ps1', '# tampered'], ['.githooks/pre-commit', 'evil']]) {
      const f = path.join(wt, rel);
      const keep = fs.readFileSync(f);
      fs.writeFileSync(f, text);
      assert.match(worktreeProblem(wt, repo), /differs from main/, rel);
      fs.writeFileSync(f, keep);
    }
    fs.writeFileSync(path.join(wt, '.githooks', 'post-commit'), 'evil');
    assert.match(worktreeProblem(wt, repo), /untracked files/);
    fs.rmSync(path.join(wt, '.githooks', 'post-commit'));
    assert.strictEqual(worktreeProblem(wt, repo), null);
    assert.match(worktreeProblem(path.join(base, 'wt-other'), repo), /not a task/);
    assert.match(worktreeProblem(repo, repo), /not a task/);
    assert.match(worktreeProblem(undefined, repo), /needs --worktree/);
    const other = path.join(base, 'other');
    fs.mkdirSync(other);
    execFileSync('git', ['init', '-q', '-b', 'task/B-2'], { cwd: other, stdio: 'ignore' });
    assert.match(worktreeProblem(other, repo), /another repository|isn't a git worktree/);
  } finally {
    fs.rmSync(base, { recursive: true, force: true });
  }
});

// --- the command-line gates, run as processes (no agy or Claude is started)
const proc = (script, args, env = {}) => spawnSync(process.execPath, [path.join(__dirname, script), ...args], { encoding: 'utf8', env: { ...process.env, ...env } });
test('agy.js and ask-claude.js refuse inside a delegated run (exit 3)', () => {
  assert.strictEqual(proc('agy.js', ['run', 'researcher', __filename], { FAETOUCHED_DELEGATE: '1' }).status, 3);
  assert.strictEqual(proc('ask-claude.js', [__filename], { FAETOUCHED_DELEGATE: '1' }).status, 3);
});
test('agy.js keeps reviewer and escalation on Claude and rejects unknown roles (exit 2)', () => {
  for (const role of ['reviewer', 'escalation', 'nobody']) {
    assert.strictEqual(proc('agy.js', ['run', role, __filename], { FAETOUCHED_DELEGATE: '' }).status, 2);
  }
});
// --- reddit (B-058)
test('reddit: the question is a file\'s text when one argument names a file, else the words given', () => {
  const { redditQuestion } = require('./agy.js');
  const files = { 'q.md': '  # Ask Reddit\nWhat about trees?\n' };
  const exists = (f) => f in files;
  const read = (f) => files[f];
  assert.strictEqual(redditQuestion(['q.md'], exists, read), '# Ask Reddit\nWhat about trees?');
  assert.strictEqual(redditQuestion(['What', 'do', 'players', 'say?'], exists, read), 'What do players say?');
  assert.strictEqual(redditQuestion(['q.md', 'extra'], exists, read), 'q.md extra'); // two words: text, not a file
  assert.strictEqual(redditQuestion([], exists, read), '');
  // With the real file check, a folder's name is text, not a file to read (it threw EISDIR).
  assert.strictEqual(redditQuestion([__dirname]), __dirname);
});
test('reddit: the preamble keeps the run on search_web, forbids invented threads and asks for the four sections', () => {
  const { redditPreamble, redditMissingSections } = require('./agy.js');
  const p = redditPreamble();
  assert.match(p, /read-only run: change no files, run no commands/);
  assert.match(p, /Use search_web only/);
  assert.match(p, /Never invent thread titles, usernames, quotes, scores, dates or URLs/);
  assert.match(p, /never claim you opened a thread/);
  assert.match(p, /\[reddit\]/);
  for (const h of ['## Answer', '## Signal', '## Gaps', '## Summary']) assert.ok(p.includes(h), h);
  assert.deepStrictEqual(redditMissingSections('## Answer\n- a\n## Signal\nx\n## Gaps\ny\n## Summary\nz'), []);
  assert.deepStrictEqual(redditMissingSections('## Answer\n- a\n## Summary\nz'), ['## Signal', '## Gaps']);
  assert.deepStrictEqual(redditMissingSections('text that mentions ## Answer inline'), ['## Answer', '## Signal', '## Gaps', '## Summary']);
});
test('reddit: the command refuses Claude models and delegated runs; its dry run is a read run on Gemini with no meter gate', () => {
  const agy = path.join(__dirname, 'agy.js');
  const go = (args, env = {}) => spawnSync(process.execPath, [agy, 'reddit', ...args], { encoding: 'utf8', env: { ...process.env, FAETOUCHED_DELEGATE: '', ...env } });
  const handoffs = path.join(__dirname, '..', '.claude', 'handoffs');
  const count = () => (fs.existsSync(handoffs) ? fs.readdirSync(handoffs).length : 0);
  const before = count();
  // A stray FAETOUCHED_AGY_MODE in the caller's environment must not reach the run.
  let r = go(['What do players say about Dynamic Trees?', '--dry-run'], { FAETOUCHED_AGY_MODE: 'write' });
  assert.strictEqual(r.status, 0, r.stdout + r.stderr);
  assert.strictEqual(count(), before, 'a dry run wrote into .claude/handoffs');
  const j = JSON.parse(r.stdout);
  assert.match(j.model, /^gemini-/);
  assert.strictEqual(j.env.FAETOUCHED_AGY_MODE, 'read');
  assert.strictEqual(j.env.FAETOUCHED_DELEGATE, '1');
  assert.strictEqual(j.title, 'What do players say about Dynamic Trees?');
  assert.ok(j.args.includes('accept-edits') && j.args.includes('json'), j.args.join(' '));
  assert.match(j.args[1], /Use search_web only[\s\S]*The question:\nWhat do players say about Dynamic Trees\?$/);
  r = go(['q', '--model', 'claude-opus-5-5-high', '--dry-run']);
  assert.strictEqual(r.status, 2); assert.match(r.stdout, /stay on Gemini/);
  r = go(['q', '--dry-run'], { FAETOUCHED_DELEGATE: '1' });
  assert.strictEqual(r.status, 3); assert.match(r.stdout, /loop guard/);
  r = go([]);
  assert.strictEqual(r.status, 2); assert.match(r.stdout, /^usage: node tools\/agy\.js reddit/);
  r = go(['q', '--timeout', '90', '--dry-run']);
  assert.strictEqual(r.status, 2); assert.match(r.stdout, /--timeout is minutes from 1 to 60/);
});
test('reddit: runs lists a Reddit run as reddit, not as forced overflow', () => {
  const { runSummary, formatRunList } = require('./agy.js');
  const run = { at: '2026-11-24T22:00:00Z', role: 'reddit', title: 'Dynamic Trees on Reddit', model: 'gemini-4-neon-medium', forced: false, status: 'SUCCESS', seconds: 60 };
  assert.strictEqual(runSummary(run, 0).why, 'reddit');
  assert.strictEqual(runSummary(run, 0).where, 'read');
  assert.match(formatRunList([run]), /reddit +Dynamic Trees on Reddit +gemini-4-neon-medium +reddit +read/);
});
test('quota: only an AGY_ERROR line with RESOURCE_EXHAUSTED or 429 is a quota stop (B-066)', () => {
  const { quotaStop, quotaMessage } = require('./agy.js');
  // The B-054 bench's real stderr (carbon-high-2, 2026-11-24), error id shortened.
  const real = 'error: Individual quota reached. Please upgrade your subscription to increase your limits. Resets in 3h30m8s. (response may be truncated)\n'
    + 'AGY_ERROR: {"short_error":"RESOURCE_EXHAUSTED (code 429): Individual quota reached. Please upgrade your subscription to increase your limits. Resets in 3h30m8s.","status":"RESOURCE_EXHAUSTED","error_code":429,"code_kind":"http","retryable":true,"error_id":"x"}\r\n';
  assert.deepStrictEqual(quotaStop(real), { reset: '3h30m8s' });
  assert.deepStrictEqual(quotaStop('AGY_ERROR: {"status":"OTHER","error_code":429}'), { reset: null });
  assert.strictEqual(quotaStop('AGY_ERROR: {"status":"UNAVAILABLE","error_code":503,"short_error":"Resets in 1h"}'), null);
  assert.strictEqual(quotaStop('the critique says RESOURCE_EXHAUSTED quota reached'), null);
  assert.strictEqual(quotaStop('AGY_ERROR: {not json RESOURCE_EXHAUSTED'), null);
  assert.strictEqual(quotaStop(''), null);
  assert.strictEqual(quotaStop(undefined), null);
  const m = quotaMessage({ reset: '3h30m8s' }, 'gemini-4-neon-xhigh');
  assert.match(m, /^QUOTA: .*gemini-4-neon-xhigh.*resets in 3h30m8s.*tell the author/);
  assert.doesNotMatch(quotaMessage({ reset: null }, 'm'), /resets in/);
});
test('creative: the preambles keep the run read-only, ask for the knowledge base and the sections (B-066)', () => {
  const { creativePreamble, creativeMissingSections } = require('./agy.js');
  for (const kind of ['writer', 'critic']) {
    const p = creativePreamble(kind);
    assert.match(p, /read-only run: change no files/);
    assert.match(p, /knowledge\/vision\/pack-vision\.md/);
    assert.match(p, /choose your own direction/);
    assert.match(p, /Never call Claude or agy/);
  }
  assert.match(creativePreamble('writer'), /"## Work"[\s\S]*"## Direction"[\s\S]*"## Summary"/);
  assert.match(creativePreamble('critic'), /"## Verdict"[\s\S]*"## Alternatives"[\s\S]*"## Questions for the author"/);
  assert.deepStrictEqual(creativeMissingSections('writer', '## Work\nx\n## Direction\ny\n## Summary\nz'), []);
  assert.deepStrictEqual(creativeMissingSections('writer', '## Work\nx'), ['## Direction', '## Summary']);
  assert.strictEqual(creativeMissingSections('critic', '').length, 6);
});
test('creative: the command runs writer and critic on Gemini Neon XHigh, read-only and not meter-gated; artist refuses until slice 2', () => {
  const os = require('os');
  const agy = path.join(__dirname, 'agy.js');
  const go = (args, env = {}) => spawnSync(process.execPath, [agy, 'creative', ...args], { encoding: 'utf8', env: { ...process.env, FAETOUCHED_DELEGATE: '', ...env } });
  const handoffs = path.join(__dirname, '..', '.claude', 'handoffs');
  const count = () => (fs.existsSync(handoffs) ? fs.readdirSync(handoffs).length : 0);
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'agy-creative-'));
  const brief = path.join(dir, 'brief.md');
  fs.writeFileSync(brief, '# The Tailor\'s dialogue\n\nWrite it.\n');
  try {
    const before = count();
    let r = go(['writer', brief, '--dry-run'], { FAETOUCHED_AGY_MODE: 'write' });
    assert.strictEqual(r.status, 0, r.stdout + r.stderr);
    assert.strictEqual(count(), before, 'a dry run wrote into .claude/handoffs');
    const j = JSON.parse(r.stdout);
    assert.strictEqual(j.model, 'gemini-4-neon-xhigh');
    assert.strictEqual(j.env.FAETOUCHED_AGY_MODE, 'read');
    assert.strictEqual(j.env.FAETOUCHED_DELEGATE, '1');
    assert.strictEqual(j.title, 'The Tailor\'s dialogue');
    assert.match(j.gate, /not gated on Claude's meter/);
    assert.ok(j.args.includes('accept-edits') && j.args.includes('json'), j.args.join(' '));
    assert.match(j.args[1], /"## Work"[\s\S]*Your task is in the file .*-writer-\d+-brief\.md/);
    r = go(['critic', brief, '--title', 'Glades: second opinion', '--dry-run']);
    assert.strictEqual(r.status, 0, r.stdout + r.stderr);
    assert.strictEqual(JSON.parse(r.stdout).title, 'Glades: second opinion');
    assert.match(JSON.parse(r.stdout).args[1], /"## Verdict"/);
    r = go(['artist', brief, '--dry-run']);
    assert.strictEqual(r.status, 2); assert.match(r.stdout, /creative artist isn't built yet/);
    r = go(['poet', brief, '--dry-run']);
    assert.strictEqual(r.status, 2); assert.match(r.stdout, /no creative kind "poet" \(have: writer, critic, artist\)/);
    r = go(['writer', path.join(dir, 'missing.md'), '--dry-run']);
    assert.strictEqual(r.status, 2); assert.match(r.stdout, /brief .* not found/);
    r = go(['writer', brief, '--dry-run'], { FAETOUCHED_DELEGATE: '1' });
    assert.strictEqual(r.status, 3); assert.match(r.stdout, /loop guard/);
    r = go(['writer', brief, '--timeout', '200', '--dry-run']);
    assert.strictEqual(r.status, 2); assert.match(r.stdout, /--timeout is minutes from 1 to 120/);
    r = go([]);
    assert.strictEqual(r.status, 2); assert.match(r.stdout, /^usage: node tools\/agy\.js creative/);
  } finally { fs.rmSync(dir, { recursive: true, force: true }); }
});
test('creative: runs lists a creative run as creative, and a quota stop as quota', () => {
  const { runSummary } = require('./agy.js');
  const run = { at: '2026-11-25T20:00:00Z', role: 'writer', creative: true, title: 'Tailor dialogue', model: 'gemini-4-neon-xhigh', forced: false, status: 'SUCCESS', seconds: 600 };
  assert.strictEqual(runSummary(run, 0).why, 'creative');
  assert.strictEqual(runSummary(run, 0).result, 'ok');
  assert.strictEqual(runSummary({ ...run, status: null, exit: 1, quota: '3h30m8s' }, 0).result, 'quota');
  assert.strictEqual(runSummary({ role: 'builder', forced: false, exit: 1, quota: true }, 0).result, 'quota');
});
test('the guard hook runs as a process and denies a force-push or direct main push', () => {
  for (const line of ['git push --force', 'git push origin main']) {
    const r = spawnSync(process.execPath, [path.join(__dirname, 'agy-guard.js')], {
      input: JSON.stringify({ toolCall: { name: 'run_command', args: { CommandLine: line } }, workspacePaths: [path.resolve(__dirname, '..')] }),
      encoding: 'utf8', env: { ...process.env, FAETOUCHED_DELEGATE: '' },
    });
    assert.strictEqual(JSON.parse(r.stdout).decision, 'deny', line);
  }
  const bad = spawnSync(process.execPath, [path.join(__dirname, 'agy-guard.js')], { input: 'not json', encoding: 'utf8' });
  assert.strictEqual(JSON.parse(bad.stdout).decision, 'deny');
});

// The guard's own failures (B-217): whatever happens, the answer is one deny.
const { run: runGuard, answerFrom, DEADLINE } = require('./agy-guard-run.js');
const HOOKS = path.join(__dirname, '..', '.agents');
const CALL = JSON.stringify({ toolCall: { name: 'run_command', args: { CommandLine: 'node x.js' } } });
test('a guard\'s answer is passed on, and anything else is a deny', () => {
  assert.deepStrictEqual(answerFrom(0, '{"decision":"allow"}'), { decision: 'allow' });
  assert.deepStrictEqual(answerFrom(0, '{"decision":"auto_approve","x":1}'), { decision: 'auto_approve' });
  assert.deepStrictEqual(answerFrom(0, '{"decision":"deny","reason":"r"}'), { decision: 'deny', reason: 'r' });
  for (const [code, out] of [[1, '{"decision":"allow"}'], [null, '{"decision":"allow"}'], [0, ''], [0, 'allow'], [0, 'null'], [0, '{}'], [0, '{"decision":"ask"}'], [0, '{"decision":"allow"}{"decision":"allow"}']]) {
    assert.strictEqual(answerFrom(code, out).decision, 'deny', `${code} ${out}`);
  }
});
test('a guard that does not load, crashes, hangs or is gone is a deny', async () => {
  const { Readable } = require('stream');
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'agy-guard-run-'));
  const ask = async (text, deadline) => {
    const f = path.join(dir, 'g.js');
    if (text === null) fs.rmSync(f, { force: true }); else fs.writeFileSync(f, text);
    return runGuard(f, Readable.from([CALL]), deadline);
  };
  try {
    const echo = "let t='';process.stdin.on('data',(d)=>{t+=d;}).on('end',()=>process.stdout.write(JSON.stringify({decision:'allow',reason:JSON.parse(t).toolCall.args.CommandLine})));";
    assert.deepStrictEqual(await ask(echo), { decision: 'allow', reason: 'node x.js' });
    const yes = "process.stdout.write('{\"decision\":\"allow\"}');";
    for (const [name, text] of [['syntax', 'const ;'], ['throws', "throw new Error('x')"], ['allow, then a crash', yes + "setTimeout(() => { throw new Error('x'); }, 20);"], ['silent', ''], ['gone', null]]) {
      assert.strictEqual((await ask(text)).decision, 'deny', name);
    }
    const started = Date.now();
    const hung = await ask(yes + 'setTimeout(() => {}, 15000);', 1200);
    assert.strictEqual(hung.decision, 'deny', 'hangs after saying allow');
    assert(Date.now() - started < 5000);
  } finally { fs.rmSync(dir, { recursive: true, force: true }); }
});
test('the runner answers well before Antigravity stops waiting for the hook', () => {
  const hook = JSON.parse(fs.readFileSync(path.join(HOOKS, 'hooks.json'), 'utf8'))['faetouched-guard'].PreToolUse[0];
  assert.strictEqual(hook.matcher, '*');
  assert(hook.hooks[0].timeout * 1000 >= DEADLINE + 45000, 'a slow start of node needs room too');
});
if (process.platform === 'win32') test('the hook\'s own command line denies when the runner or node does not start', () => {
  const command = JSON.parse(fs.readFileSync(path.join(HOOKS, 'hooks.json'), 'utf8'))['faetouched-guard'].PreToolUse[0].hooks[0].command;
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'agy-hook-line-'));
  const go = (env = process.env) => spawnSync(path.join(process.env.SystemRoot, 'System32', 'cmd.exe'), ['/c', command], { cwd: path.join(dir, '.agents'), input: CALL, encoding: 'utf8', env });
  try {
    fs.mkdirSync(path.join(dir, '.agents')); fs.mkdirSync(path.join(dir, 'tools'));
    fs.copyFileSync(path.join(HOOKS, 'guard-failed.json'), path.join(dir, '.agents', 'guard-failed.json'));
    const runner = path.join(dir, 'tools', 'agy-guard-run.js');
    const guard = path.join(dir, 'tools', 'agy-guard.js');
    fs.copyFileSync(path.join(__dirname, 'agy-guard-run.js'), runner);
    fs.copyFileSync(path.join(__dirname, 'agy-guard.js'), guard);
    assert.deepStrictEqual(JSON.parse(go().stdout), { decision: 'allow' }, 'whole');
    fs.writeFileSync(guard, 'const ;');
    assert.match(JSON.parse(go().stdout).reason, /exit code 1/, 'the guard is broken');
    fs.writeFileSync(runner, 'const ;');
    assert.match(JSON.parse(go().stdout).reason, /did not start/, 'the runner is broken');
    fs.copyFileSync(path.join(__dirname, 'agy-guard-run.js'), runner);
    const bare = Object.fromEntries(Object.entries(process.env).filter(([k]) => k.toLowerCase() !== 'path'));
    const none = go({ ...bare, Path: path.join(process.env.SystemRoot, 'System32') });
    assert.strictEqual(JSON.parse(none.stdout).decision, 'deny', 'node is not on the PATH');
    assert.match(JSON.parse(none.stdout).reason, /did not start/);
  } finally { fs.rmSync(dir, { recursive: true, force: true }); }
});

test('the guard as a process judges the folder a commit names by its real branch', () => {
  const base = fs.mkdtempSync(path.join(os.tmpdir(), 'agy-main-'));
  const git = (dir, ...a) => execFileSync('git', ['-C', dir, '-c', 'user.name=t', '-c', 'user.email=t@localhost', '-c', 'core.hooksPath=', ...a], { stdio: 'ignore' });
  try {
    const main = path.join(base, 'main'); const task = path.join(base, 'task');
    fs.mkdirSync(main);
    git(main, 'init', '-b', 'main'); git(main, 'commit', '--allow-empty', '-m', 'x'); git(main, 'worktree', 'add', '-b', 'task/B-1', task);
    const ask = (line) => JSON.parse(spawnSync(process.execPath, [path.join(__dirname, 'agy-guard.js')], { input: JSON.stringify({ toolCall: { name: 'run_command', args: { CommandLine: line } }, workspacePaths: [task], cwd: task }), encoding: 'utf8', env: { ...process.env, FAETOUCHED_DELEGATE: '' } }).stdout).decision;
    assert.deepStrictEqual(['git commit -m x', 'git -C ../main commit -m x', 'git -C ../gone commit -m x'].map(ask), ['allow', 'deny', 'deny']);
  } finally { fs.rmSync(base, { recursive: true, force: true }); }
});

Promise.all(pending).then(() => {
  if (failures) { console.log(`${failures} test(s) failed`); process.exit(1); }
  console.log('all agy tests passed');
});
