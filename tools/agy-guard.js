#!/usr/bin/env node
// Antigravity PreToolUse hook, B-051: .agents/hooks.json starts agy-guard-run.js,
// which runs this from the workspace's .agents/ folder with the tool call as JSON on stdin
// ({ toolCall: { name, args }, workspacePaths, artifactDirectoryPath, ... };
// run_command carries args.CommandLine, file tools args.Path) and reads
// {"decision": "allow" | "auto_approve" | "deny", "reason"} from stdout. This
// program must not be trusted to fail well: Antigravity may let a call through
// when its hook crashes, so agy-guard-run.js turns every failure into a deny (B-217).
//
// Delegated runs (tools/agy.js sets FAETOUCHED_DELEGATE=1, FAETOUCHED_AGY_MODE
// and FAETOUCHED_AGY_ROOT) get no permission grants, so this hook is their only
// check, and it works from allowlists, never from guessing what a shell line
// does (a review found nested commands, redirects and git's -c options slipping
// past a parser, 2026-11-23):
//   - tools: only the names in READ_TOOLS and FILE_TOOLS; any other tool,
//     run_workflow included, is denied with its name in the reason;
//   - read runs: only search commands (git grep, ls-files, status, diff, log,
//     show; plain flags, no shell syntax), node tools/jar.js list|read|grep|class
//     to read mod jars (B-056) and node tools/peek.js list|tree|grep to look
//     into the main folder's files, git-ignored ones included (B-117); file
//     changes only in agy's own artifact folder;
//   - what a run may read (B-117, the author's call, 2026-12-05: a run reads
//     what a Claude session reads): whatever agy itself lets it read, which
//     for a write run is its task worktree plus the main folder (tools/agy.js
//     passes one read rule for the session); never a secrets file
//     (secretProblem), on any run, the author's own sessions included;
//   - a delegated run's commands and file changes only while agy works in
//     that run's own single folder (the hook is told cwd and workspacePaths);
//   - write runs (best effort, the author's call, 2026-11-23: the real control
//     is the Claude session reviewing the branch before tools/task.js merges
//     it): file changes only inside the task worktree, never in PROTECTED (the
//     guard, the hooks and the scripts they run, .claude/ but its handoffs);
//     shell commands only in the exact forms of writeCommandProblem().
//   - both: command lines only from the SAFE characters (no quotes of any
//     kind, no shell syntax), run in the workspace root; paths resolved against
//     the root, with Windows aliases (streams, 8.3 names, trailing dots, device
//     names, UNC) and .git parts refused.
// Interactive sessions get "allow", which leaves a call to Antigravity's own
// permissions. Under its Turbo preset those ask almost nothing, and then this guard is the
// only check there, and a thin one: it refuses the obvious pushes, merges, history
// rewrites, hook skips and commits on main (the workspace's, or those of a folder
// the command names), as a best effort.
// Tests: node tools/test-agy.js; mutants: node tools/test-agy-mutants.js

'use strict';
const { execFileSync } = require('child_process');
const fs = require('fs');
const path = require('path');

const READ_TOOLS = new Set(['read_file', 'view_file', 'list_dir', 'list_directory', 'grep_search', 'find_by_name', 'codebase_search', 'view_code_item', 'search_web', 'read_url']);
const FILE_TOOLS = new Set(['write_file', 'edit_file']);
// The guard itself, the hooks and everything they or the allowed commands run
// (the pre-commit hook's scripts, check-knowledge.ps1's agents-rules.js, B-048's
// post-commit queue), plus .claude/ (settings, routes) but its handoffs.
// tools/agy.js refuses a worktree where any of these differs from main.
const PROTECTED = ['.agents/', '.githooks/', '.git/', '.claude/', 'tools/agy-guard.js', 'tools/agy-guard-run.js', 'tools/agy.js', 'tools/ask-claude.js',
  'tools/secret-scan.ps1', 'tools/commit-gate.ps1', 'tools/review-queue.js', 'tools/task.js', 'tools/agents-rules.js', 'tools/check-knowledge.ps1', 'tools/jar.js', 'tools/peek.js',
  '.gitattributes', '.gitmodules', '.gitignore', '.secret-scan-ignore', 'tools/kubejs-lint.js',
  // The dropped runs pane: an Antigravity plugin installed on 2026-11-23 runs
  // this path with restart "always", outside any guard. Keep it protected until
  // ~/.gemini/config/plugins/faetouched-runs/ is recycled (and for safety after).
  'tools/agy-runs-pane/',
  // Antigravity also reads customizations (hooks, skills, plugins) from these.
  '.agent/', '_agents/', '_agent/', 'plugins.json', 'skills.json'];
const PROTECTED_EXCEPT = ['.claude/handoffs/'];

// A path as Windows could alias it: an alternate data stream (file::$DATA), an
// 8.3 short name (AGY-GU~1.JS), a trailing dot or space, a device name, a
// \\?\ or UNC prefix. Such paths are refused outright rather than resolved.
function aliasProblem(p) {
  const s = String(p).replace(/\\/g, '/');
  if (/^\/\/|^\/\/\?\/|^\/\/\.\//.test(s)) return 'UNC and device paths are refused';
  if (s.includes('?')) return 'a "?" is refused: no Windows file name holds one';
  if (/:/.test(s.replace(/^[A-Za-z]:/, ''))) return 'a ":" after the drive letter (an alternate data stream) is refused';
  for (const part of s.split('/')) {
    if (part.includes('~')) return `"${part}": a "~" (8.3 short name) is refused`;
    if (/[. ]$/.test(part) && part !== '.' && part !== '..') return `"${part}": a trailing dot or space is refused`;
    if (/^(con|prn|aux|nul|com\d|lpt\d)(\..*)?$/i.test(part)) return `"${part}": a device name is refused`;
    if (/^\.git$/i.test(part)) return 'a .git path part is refused';
  }
  return null;
}
// Relative paths are resolved against the workspace root, not the hook's own
// folder (Antigravity runs hooks from .agents/).
const norm = (p, base) => path.resolve(base || '.', p).replace(/\\/g, '/').replace(/\/+$/, '');
function within(root, p, base) {
  const r = norm(root).toLowerCase();
  const t = norm(p, base || root).toLowerCase();
  return t === r || t.startsWith(r + '/');
}
function relInside(root, p) {
  return within(root, p, root) ? norm(p, root).slice(norm(root).length + 1) : null;
}
function protectedPath(rel) {
  const r = String(rel).replace(/\\/g, '/').replace(/\/{2,}/g, '/').replace(/\/(\.\/)+/g, '/').replace(/^(\.\/)+/, '').toLowerCase();
  if (PROTECTED_EXCEPT.some((x) => r.startsWith(x)) && !r.includes('/../')) return false;
  return PROTECTED.some((x) => (x.endsWith('/') ? r.startsWith(x) || r === x.slice(0, -1) : r === x));
}
// Files no Antigravity run may open, whatever folder it works in (B-117): a
// read sends the text to the model's provider. The two credential files of
// AGENTS.md ("Never commit secrets"), Claude's local settings, and any .env
// file. These are judged by NAME: a file of another name that holds a
// credential is not recognised here (the pre-commit secret scan judges
// contents; a hook that runs before every read cannot).
const SECRET_SUFFIXES = ['/minecraft/kubejs/config/web_server.json', '/minecraft/config/resourceful-config-web.json', '/.claude/settings.local.json'];
// A path is judged in two steps, in every session (B-117; four reviews each
// found a way of writing one file that an earlier, single-form version let
// through, so the odd forms are now refused and not interpreted):
//  1. oddPathProblem refuses outright the forms nothing here needs: a stream
//     part (file::$DATA, file:name), a part ending in a dot or a space (Windows
//     drops both on opening), and a device path that names neither a drive nor
//     a share (\\?\GLOBALROOT\..., \\?\Volume{...}\..., \\.\pipe\...).
//  2. pathForms then asks the file system what the path really is, so letter
//     case, an 8.3 short name, a junction, and a drive or share behind a \\?\
//     or \\.\ prefix all come out as the one file. A path that is not there is
//     judged as written.
// A "?" anywhere else is refused too. No Windows file name holds one, and \??\ is the NT way
// into the same device namespace: Windows opens such a path as written, while Node and
// path.resolve rewrite it, so the look-up in step 2 would look at another path and miss it
// (a reviewer, B-117). Step 2 looks up the path as path.resolve makes it, which is what Node
// opens; step 1 is there for what another program might open differently.
// What is still not seen through is a hard link: another name for the same data.
// In the author's own sessions all of this is best effort, as the rest of the guard is there:
// a shell command is not judged at all, and Antigravity's own prompts, where its preset asks, are the check. On a
// delegated run the guard is the only check, and aliasProblem refuses more (see below).
function oddPathProblem(p) {
  let s = String(p).split(path.sep).join('/');
  // No Windows file name holds a character below 32, and a NUL ends the name early for some programs.
  for (let i = 0; i < s.length; i++) if (s.charCodeAt(i) < 32) return 'a control character in a path is refused in every session';
  if (s.startsWith('//?/') || s.startsWith('//./')) {
    const rest = s.slice(4);
    if (/^unc\//i.test(rest)) s = '//' + rest.slice(4);
    else if (/^[A-Za-z]:(\/|$)/.test(rest)) s = rest;
    else return 'a device path that names no drive or share is refused in every session';
  }
  if (s.includes('?')) return 'a "?" in a path is refused in every session';
  const body = /^[A-Za-z]:/.test(s) ? s.slice(2) : s;
  if (body.includes(':')) return 'a ":" after the drive letter (a stream) is refused in every session';
  for (const part of body.split('/')) {
    if (/[. ]$/.test(part) && part !== '.' && part !== '..') return `"${part}": a trailing dot or space is refused in every session`;
  }
  return null;
}
function pathForms(p, base) {
  const given = norm(p, base);
  const out = [given];
  // A \\?\ path must keep its backslashes to be opened at all.
  try { out.push(fs.realpathSync.native(given.split('/').join(path.sep)).split(path.sep).join('/')); } catch { /* not there: judged as written */ }
  return out.map((f) => f.toLowerCase());
}
function secretProblem(p, base) {
  for (const t of pathForms(p, base)) {
    const name = t.slice(t.lastIndexOf('/') + 1);
    if (SECRET_SUFFIXES.some((s) => t.endsWith(s))) return 'a secrets file: no Antigravity run may open it';
    if (name === '.env' || name.startsWith('.env.')) return 'a .env file: no Antigravity run may open it';
  }
  return null;
}
function pathArgs(args) {
  return Object.entries(args || {})
    .filter(([k, v]) => typeof v === 'string' && /path|file|target|dest|source|dir|^to$|^from$/i.test(k) && !/^(Target|Replacement|Content)$/.test(k))
    .map(([, v]) => v);
}

// --- write runs: exact command forms
// Command lines may hold only these characters: no quotes of any kind (curly
// quotes included, which PowerShell honours), no $, (), {}, ;, |, &, <, >,
// wildcards or line breaks. An allowlist, so unknown characters are refused.
// No @ (PowerShell splats @name into extra arguments) and no comma: PowerShell
// strips a leading comma (its array operator), so `git diff ,--output=C:/x`
// looked like a path here but reached git as --output and wrote a file, and
// `git grep ,-Ocalc x` ran a program (a reviewer, B-056, 2026-11-24). Of the
// characters left, none is stripped or changed at the start of a word (probed
// in PowerShell 5.1: + . = : \ / _ and digits arrive as typed).
const SAFE = /^[A-Za-z0-9 ._/\\:=+-]+$/;
const META = { test: (s) => !SAFE.test(s) };
const PACK_TOOLS = [
  ['node', 'tools/jar.js', 'jar'],
  ['node', 'tools/peek.js', 'peek'],
  ['node', 'tools/agents-rules.js', ['--check']],
  ['powershell', 'tools/check-knowledge.ps1', []],
];
const GIT_READ_FLAGS = /^(--stat|--cached|--staged|--name-only|--name-status|--oneline|--short|-s|--porcelain|-n|-\d+|-U\d+|--)$/;
const GIT_GREP_FLAGS = /^(-n|-i|-l|-w|-I|-F|-E|--count|-c|-e|--untracked|--)$/;

// jar.js for both kinds of run: list, read, grep and class, which only read,
// and no further option. Its class command runs javap, which hands a word
// starting with -J to the JVM (and that can write files anywhere), so class
// takes exactly a jar and a class name, neither starting with - or @ (B-117;
// before, class was refused outright). Only while the script matches main.
function jarProblem(w, unchanged) {
  if (!/^(list|read|grep|class)$/.test(w[2] || '')) return 'tools/jar.js: only its list, read, grep and class commands';
  const bad = w.slice(3).find((a) => /^[-@]/.test(a) && (a !== '--all' || w[2] === 'class'));
  if (bad) return `tools/jar.js ${w[2]} ${bad}: no options but --all${w[2] === 'class' ? ' (and none for class)' : ''}`;
  if (w[2] === 'class' && w.length !== 5) return 'tools/jar.js class: exactly a jar and a class name';
  return unchanged('tools/jar.js') ? null : 'tools/jar.js differs from main, so a delegated run may not run it';
}

// peek.js for both kinds of run (B-117): list, tree and grep over the main
// folder, which only read and never open a secrets file. No options at all.
function peekProblem(w, unchanged) {
  const need = { list: 4, tree: 4, grep: 5 }[w[2] || ''];
  if (!need) return 'tools/peek.js: only its list, tree and grep commands';
  if (w.length !== need) return `tools/peek.js ${w[2]}: ${need === 4 ? 'exactly a folder' : 'exactly a path and a regex'}`;
  const bad = w.slice(3).find((a) => /^[-@]/.test(a));
  if (bad) return `tools/peek.js ${w[2]} ${bad}: no options`;
  return unchanged('tools/peek.js') ? null : 'tools/peek.js differs from main, so a delegated run may not run it';
}

// git grep and git ls-files, for both kinds of run: plain flags only.
function gitSearchProblem(sub, rest) {
  const flags = sub === 'grep' ? GIT_GREP_FLAGS : /^--$/;
  const bad = rest.find((a) => a.startsWith('-') && !flags.test(a));
  return bad ? `git ${sub} ${bad}: only plain flags are allowed` : null;
}

// The commands a read run may use (agy has no built-in grep): git grep,
// ls-files, status, diff, log and show, plain flags only, node tools/jar.js
// list|read|grep|class to read mod jars (B-056) and node tools/peek.js
// list|tree|grep to look into the main folder (B-117); no shell syntax.
function readCommandProblem(line, unchanged = () => false) {
  const text = String(line).trim();
  if (!text) return 'empty command';
  if (META.test(text)) return 'shell metacharacters (quotes, $, (), {}, ;, |, &, <, >, wildcards) are not allowed in a delegated run';
  const w = text.split(/\s+/);
  const head = w[0].toLowerCase().replace(/\.exe$/, '');
  const script = head === 'node' ? (w[1] || '').replace(/\\/g, '/').replace(/^\.\//, '') : '';
  if (script === 'tools/jar.js') return jarProblem(w, unchanged);
  if (script === 'tools/peek.js') return peekProblem(w, unchanged);
  if (head !== 'git') return `"${w[0]}": a read-only run may only search with git grep, git ls-files, git status, git diff, git log and git show, read mod jars with node tools/jar.js list|read|grep|class, and look into the main folder with node tools/peek.js list|tree|grep`;
  const sub = w[1] || '';
  const rest = w.slice(2);
  if (sub === 'grep' || sub === 'ls-files') return gitSearchProblem(sub, rest);
  if (!/^(status|diff|log|show)$/.test(sub)) return `git ${sub || '(nothing)'}: not on the read run's list (grep, ls-files, status, diff, log, show); git options before the subcommand are refused`;
  const bad = rest.find((a) => a.startsWith('-') && !GIT_READ_FLAGS.test(a));
  return bad ? `git ${sub} ${bad}: only plain flags are allowed` : null;
}

// Returns why a write run may not run `line`, or null if it may. `root` is the
// worktree, `unchanged(rel)` says whether a pack tool matches main.
function writeCommandProblem(line, root, unchanged) {
  const text = String(line).trim();
  if (!text) return 'empty command';
  if (META.test(text)) return 'shell metacharacters (quotes, $, (), {}, ;, |, &, <, >, wildcards) are not allowed in a delegated run';
  const w = text.split(/\s+/);
  const head = w[0].toLowerCase().replace(/\.exe$/, '');
  if (head === 'git') {
    const sub = w[1] || '';
    const rest = w.slice(2);
    const relPath = (a) => !a.startsWith('-') && !a.startsWith(':') && !/^[a-z]:|^[\\/]/i.test(a) && !a.split(/[\\/]/).includes('..') && !aliasProblem(a) && !protectedPath(a);
    if (sub === 'status' || sub === 'diff' || sub === 'log' || sub === 'show') {
      const bad = rest.find((a) => a.startsWith('-') && !GIT_READ_FLAGS.test(a));
      return bad ? `git ${sub} ${bad}: only plain flags (--stat, --cached, --oneline, -n ...) are allowed` : null;
    }
    // The read run's two search commands, since B-117: a write run reads what a read run reads.
    if (sub === 'grep' || sub === 'ls-files') return gitSearchProblem(sub, rest);
    if (sub === 'add') {
      const paths = rest.filter((a) => a !== '--');
      if (!paths.length) return 'git add needs explicit paths';
      const bad = paths.find((a) => !relPath(a) || /^(\.[\\/]?)+$/.test(a));
      return bad ? `git add ${bad}: give explicit relative paths inside the worktree, not flags, pathspec magic (":"), "." or protected files` : null;
    }
    if (sub === 'commit') {
      const ok = (rest.length === 2 || (rest.length === 3 && rest[0] === '-q')) && rest[rest.length - 2] === '-F' && /^\.claude[\\/]handoffs[\\/][\w.-]+\.txt$/.test(rest[rest.length - 1]);
      return ok ? null : 'commit with exactly: git commit -F .claude/handoffs/<name>.txt (write the message there first)';
    }
    return `git ${sub || '(nothing)'}: not on the write run's list (status, diff, log, show, grep, ls-files, add, commit -F); git options before the subcommand are refused`;
  }
  for (const [exe, script, onlyArgs] of PACK_TOOLS) {
    const isExe = head === exe || (exe === 'powershell' && head === 'pwsh');
    if (!isExe) continue;
    if (exe === 'powershell') {
      const i = w.findIndex((a) => /^-file$/i.test(a));
      const pre = w.slice(1, Math.max(i, 1));
      if (i < 1 || !pre.every((a) => /^-(noprofile|executionpolicy|noninteractive)$/i.test(a) || /^bypass$/i.test(a))) continue;
      if (w[i + 1] && w[i + 1].replace(/\\/g, '/') === script && w.length === i + 2) return unchanged(script) ? null : `${script} differs from main, so a delegated run may not run it`;
      continue;
    }
    if ((w[1] || '').replace(/\\/g, '/').replace(/^\.\//, '') !== script) continue;
    if (onlyArgs === 'jar') return jarProblem(w, unchanged);
    if (onlyArgs === 'peek') return peekProblem(w, unchanged);
    if (onlyArgs && (w.length - 2 !== onlyArgs.length || onlyArgs.some((a, k) => w[2 + k] !== a))) return `${script}: only "${[script, ...onlyArgs].join(' ')}"`;
    return unchanged(script) ? null : `${script} differs from main, so a delegated run may not run it`;
  }
  return `"${w[0]}" isn't on the write run's command list (git status/diff/log/show/grep/ls-files/add/commit -F, node tools/jar.js, node tools/peek.js, node tools/agents-rules.js --check, check-knowledge.ps1); say in your summary what you needed`;
}

// The other folders a command line would work in, as far as its text says: where
// it changes folder (cd and PowerShell's names for it), and git's own -C,
// --git-dir and --work-tree (B-217: from a task folder, git -C <main folder>
// commit was let through). One that cannot be told (a variable, GIT_DIR) is null.
// Letter case counts for git's -C only: -c is another option of git's.
const anyCase = (s) => [...s].map((c) => (/[a-z]/i.test(c) ? `[${c.toLowerCase()}${c.toUpperCase()}]` : c)).join('');
const NAMED = (() => {
  const word = String.raw`("[^"]*"|'[^']*'|[^\s;&|"']+)`;
  const cd = ['cd', 'chdir', 'sl', 'pushd', 'Set-Location', 'Push-Location'].map(anyCase).join('|');
  return new RegExp(String.raw`(?:^|[\s;&|({"'])(?:(${cd})\s+(?:(?:-\w+|/[dD])\s+)*${word}|${anyCase('cd')}([.][.][^\s;&|"']*))|\s(-C|--git-dir|--work-tree)[\s=]+${word}`, 'g');
})();
function foldersNamed(line, from) {
  const t = String(line);
  const out = [];
  let here = from || '.';
  for (const m of t.matchAll(NAMED)) {
    if (m[4] === '-C' && /\bcommit\b[^\n;&|{}]*$/i.test(t.slice(0, m.index))) continue; // commit's own -C names a commit
    const raw = (m[2] || m[3] || m[5]).replace(/^["']|["']$/g, '');
    const folder = /[$%`]/.test(raw) ? null : path.resolve(here, raw);
    if (!m[4] && folder) here = folder;
    out.push(folder);
  }
  if (/\bGIT_(DIR|WORK_TREE)\b/i.test(t)) out.push(null);
  return out;
}

// git and its own options before its command: -C <folder>, -c <setting>, --no-pager ...
const GIT_THEN = (() => {
  const value = String.raw`(?:[^\s"']|"[^"]*"|'[^']*')+`;
  const taking = '(?:-[cC]|--git-dir|--work-tree|--namespace)';
  return String.raw`\b${anyCase('git')}(?:[.]${anyCase('exe')})?["']?(?:\s+${taking}\s+${value}|\s+(?!${taking}\s)--?\w[\w-]*(?:=${value})?)*\s+`;
})();
const UPDATE_REF = new RegExp(GIT_THEN + String.raw`update-ref\b`);
const FORCE_PUSH = new RegExp(GIT_THEN + String.raw`push\b[^\n;&|]*\s(-f|--force(?:-with-lease)?|--mirror)\b`);
const PUSH_MAIN = new RegExp(GIT_THEN + String.raw`push\b[^\n;&|]*\s(?:origin\s+)?(?:refs/heads/)?(?:main|master)(?:[\s;&|"']|$)`);
// git commit -n (or -nm, -an ...; only letters that take no value may stand before
// the n) in one command of the line: asked of the text as it is, and with quoted
// parts blanked, where a message could hide the end.
const SKIPS_HOOK = new RegExp(GIT_THEN + String.raw`commit\b[^\n;&|]*\s-[aeiopqsvz]*n[a-z]*(?:[\s"';&|]|$)`);
const skipsHook = (t) => SKIPS_HOOK.test(t) || SKIPS_HOOK.test(t.replace(/"[^"]*"|'[^']*'/g, '""'));

// --- interactive sessions: universal safety guard (equal parity with Claude Code;
// blocks only destructive history/hook/secret hazards and direct commits/pushes to main).
function interactiveProblem(line, onMain, from, mainAt = () => true) {
  const t = String(line);
  if (UPDATE_REF.test(t)) return 'git update-ref rewrites branch refs directly, which is never allowed';
  if (/\breview-queue\.js["']?\s+(record|waive)\b/i.test(t)) return "a review's verdict is recorded by its reviewer only";
  if (skipsHook(t)) return 'git commit -n skips the pre-commit hook (the secret scan), which is never allowed';
  if (FORCE_PUSH.test(t)) return 'force-pushing rewrites remote history, which is never allowed';
  if (PUSH_MAIN.test(t) || (onMain && new RegExp(GIT_THEN + String.raw`push\b`).test(t))) return 'direct pushes to main are refused; push a feature branch and open a Pull Request';
  if (/\bgit\b[^\n]*\b(rebase|filter-branch|filter-repo)\b/i.test(t)) return 'rebase and history rewrites are refused here';
  if (/\bgit\b[^\n]*\breset\b[^\n]*--hard\b/i.test(t)) return 'git reset --hard discards work';
  if (/\bgit\b[^\n]*\bbranch\b[^\n]*\s-(D|M|f|-delete|--force)\b/i.test(t)) return 'forced branch deletes or moves are refused';
  if (/\bgit\b[^\n]*\b(checkout|switch)\b[^\n]*(\s-f\b|--force|--discard-changes)/i.test(t)) return 'forced checkouts discard work';
  if (/--no-verify\b|core\.hookspath/i.test(t)) return 'skipping the pre-commit hook (the secret scan) is never allowed';
  if (/\bgit\b[^\n]*\bclean\b[^\n]*\s-[a-z]*f/i.test(t)) return 'git clean -f deletes untracked work';
  if (/\bgit\b[^\n]*\b(commit|cherry-pick|revert|am)\b/i.test(t)) {
    const rule = 'commit on a feature or task branch (AGENTS.md), never directly on main';
    if (onMain) return `${rule} (your workspace, or the folder you work in, is on main)`;
    const named = foldersNamed(t, from).find((f) => f === null || mainAt(f));
    if (named !== undefined) return `${rule} (${named === null ? 'the command names a folder that cannot be told' : `the command names ${named}, which is on main or no repository`})`;
  }
  return null;
}

// decide(input, env, onMain, unchanged) -> { decision, reason? }
function decide(input, env, onMain, unchanged = () => false, mainAt = () => true) {
  const call = (input && input.toolCall) || {};
  const name = String(call.name || '');
  const args = call.args || {};
  const delegated = env.FAETOUCHED_DELEGATE === '1';
  const deny = (reason) => ({ decision: 'deny', reason: `faetouched guard: ${reason}` });

  // No run, the author's own sessions included, opens a secrets file with a file tool, or names
  // a file by a form nothing here needs (B-117).
  if (READ_TOOLS.has(name) || FILE_TOOLS.has(name)) {
    // A relative path is read against the folder agy works in, not this hook's own (.agents/).
    const from = env.FAETOUCHED_AGY_ROOT || input.cwd || (Array.isArray(input.workspacePaths) && input.workspacePaths[0]) || undefined;
    // A symbol path given to the code tool (view_code_item, NodePath: Guard::decide) is not a file path.
    for (const p of pathArgs(Object.fromEntries(Object.entries(args).filter(([k]) => !(name === 'view_code_item' && /^nodepath$/i.test(k)))))) {
      const odd = oddPathProblem(p);
      if (odd) return deny(`${p}: ${odd}`);
      const kept = secretProblem(p, from);
      if (kept) return deny(`${p}: ${kept}`);
    }
  }

  if (!delegated) {
    if (name === 'run_command') {
      const at = args.Cwd ? path.resolve(input.cwd || '.', args.Cwd) : input.cwd;
      const p = interactiveProblem(args.CommandLine || '', onMain || (at ? mainAt(at) : false), at, mainAt);
      if (p) return deny(p);
    }
    return { decision: 'allow' };
  }

  const write = env.FAETOUCHED_AGY_MODE === 'write';
  const root = env.FAETOUCHED_AGY_ROOT || '';
  const scratch = input.artifactDirectoryPath || '';

  const kind = write ? 'write run' : 'read-only run';
  if (!root) return deny(`${kind} without FAETOUCHED_AGY_ROOT`);

  // A delegated run works in one folder, its root. agy tells every hook its working folder
  // (cwd) and its workspace folders; a folder added with --add-dir comes first and becomes the
  // folder commands run in (probed 2026-12-05: with the main folder added, a worktree run's
  // "git status" answered "On branch main"). So a run that is anywhere else, or has a second
  // workspace folder, gets no command and no file change: git add and git commit would
  // otherwise act on whatever folder agy chose (a reviewer, B-117). run_command itself
  // carries no folder (no Cwd in 102 transcripts), so this is the check that counts.
  if (name === 'run_command' || FILE_TOOLS.has(name)) {
    const here = input.cwd || (Array.isArray(input.workspacePaths) && input.workspacePaths[0]) || '';
    if (here && norm(here).toLowerCase() !== norm(root).toLowerCase()) return deny(`${kind}: agy is working in ${here}, not in this run's own folder, so nothing may run or change`);
    if (Array.isArray(input.workspacePaths) && input.workspacePaths.length > 1) return deny(`${kind}: agy has ${input.workspacePaths.length} workspace folders, and a delegated run has one, so nothing may run or change`);
  }

  if (name === 'run_command') {
    // Commands run in the workspace root only: a subfolder could hold its own
    // tools/ or .git (with a gitdir pointing anywhere) for git and node to pick up.
    if (args.Cwd && norm(args.Cwd, root).toLowerCase() !== norm(root).toLowerCase()) return deny(`${kind}: commands run in the workspace root only, not ${args.Cwd}`);
    const p = write ? writeCommandProblem(args.CommandLine || '', root, unchanged) : readCommandProblem(args.CommandLine || '', unchanged);
    return p ? deny(`${kind}: ${p}`) : { decision: 'auto_approve' };
  }
  // A delegated run names a file plainly: by its drive, or relative to its own folder (a
  // drive-relative path such as C:notes is still taken, as a relative one). A path
  // that starts at the root with no drive, or holds a %, could mean another place to a tool
  // that joins it onto its folder or expands it than it does to the checks here (a reviewer,
  // B-117; every path in 107 transcripts is drive-absolute and holds no %).
  if (READ_TOOLS.has(name) || FILE_TOOLS.has(name)) {
    for (const p of pathArgs(args)) {
      const q = String(p).split(path.sep).join('/');
      if (q.startsWith('/')) return deny(`${kind}: ${p}: a path that starts at the root with no drive letter is refused`);
      if (q.includes('%')) return deny(`${kind}: ${p}: a path holding "%" is refused`);
    }
  }
  if (READ_TOOLS.has(name)) {
    // A read may reach wherever agy itself lets it (the main folder too, which tools/agy.js
    // grants a write run, B-117). An aliased name is refused outright on a delegated run, on
    // top of the two checks above, which already refuse the odd forms and find the real name of a file that exists.
    for (const p of pathArgs(args)) {
      const aliased = aliasProblem(p);
      if (aliased) return deny(`${kind}: ${p}: ${aliased}`);
    }
    return { decision: 'allow' };
  }
  if (FILE_TOOLS.has(name)) {
    const paths = pathArgs(args);
    if (!paths.length) return deny(`${name} without a path`);
    for (const p of paths) {
      const alias = aliasProblem(p);
      if (alias) return deny(`${kind}: ${p}: ${alias}`);
      // agy names its artifact folder; one that contains the root is ignored.
      if (scratch && !within(scratch, root, root) && within(scratch, p, root)) continue;
      if (!write) return deny(`read-only run: ${name} would change ${p}`);
      const rel = relInside(root, p);
      if (rel === null) return deny(`write run: ${p} is outside the task worktree`);
      if (protectedPath(rel)) return deny(`write run: ${rel} is protected (the guard, the hooks and what they run, and .claude/ stay as main has them)`);
    }
    return { decision: 'allow' };
  }
  return deny(`the tool "${name}" isn't on a delegated run's list (${[...READ_TOOLS, ...FILE_TOOLS].join(', ')}${write ? ', run_command' : ''})`);
}

function git(dir, args) {
  return execFileSync('git', ['-C', dir, ...args], { encoding: 'utf8', stdio: ['ignore', 'pipe', 'ignore'] }).trim();
}
function currentBranch(dir) {
  try { return git(dir, ['rev-parse', '--abbrev-ref', 'HEAD']); } catch { return null; }
}
// Whether a commit made in `dir` would land on main; an unknown branch counts as main: fail closed.
const isMain = (dir) => { const b = currentBranch(dir); return b === null || b === 'main' || b === 'master'; };
// A pack tool may run only while its file in the worktree equals main's.
function unchangedFromMain(root) {
  return (rel) => {
    try { execFileSync('git', ['-C', root, 'diff', '--quiet', 'main', '--', rel], { stdio: 'ignore' }); return true; } catch { return false; }
  };
}

module.exports = { decide, foldersNamed, writeCommandProblem, readCommandProblem, interactiveProblem, within, protectedPath, aliasProblem, secretProblem, oddPathProblem, PROTECTED, READ_TOOLS, FILE_TOOLS };

if (require.main === module) {
  let buf = '';
  process.stdin.on('data', (d) => { buf += d; });
  process.stdin.on('end', () => {
    let out;
    try {
      const input = JSON.parse(buf);
      const dir = (input.workspacePaths && input.workspacePaths[0]) || input.cwd || path.resolve(__dirname, '..');
      const root = process.env.FAETOUCHED_AGY_ROOT || dir;
      out = decide(input, process.env, isMain(dir), unchangedFromMain(root), isMain);
    } catch (err) {
      out = { decision: 'deny', reason: `faetouched guard: could not read the tool call (${err.message})` };
    }
    process.stdout.write(JSON.stringify(out));
  });
}
