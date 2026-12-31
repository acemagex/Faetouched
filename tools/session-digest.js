#!/usr/bin/env node
// session-digest.js: cuts Claude Code session transcripts down to the parts that can hold
// knowledge, and ranks sessions by how likely they are to hold knowledge nobody wrote down.
// Steps 1-2 of the session audit (B-063); no model reads anything here.
//
// Usage:
//   node tools/session-digest.js [run] [--root <projects dir>] [--out <dir>] [--new] [--with-reserve]
//       Writes one markdown digest per session to <out>/digests/<project>/<date>-<id8>.md,
//       <out>/index.csv and <out>/index.json (risk signals per session, highest risk first)
//       and <out>/state.json (the newest session read). With --new, reads only sessions that
//       ended after the watermark. --with-reserve also reads D--Modding-reserve-runner
//       (the scheduled reserve runs).
//   node tools/session-digest.js mark [--out <dir>]
//       Moves the watermark (<out>/watermark.json) to the newest session of the last run:
//       run it once the audit of that run's digests is finished.
//   node tools/session-digest.js status [--out <dir>]
//
// Defaults: --root is ~/.claude/projects; --out is reference/sessions/ in the main checkout
// (found through git's common dir, so a task worktree writes there too). That folder is
// git-ignored: digests can hold text the author pasted, so they never go into git.
//
// What a digest keeps (from the measured 2026-11-24 breakdown): the author's own words (long
// pastes cut), briefs from a parent session or a scheduled task, each turn's closing assistant
// message, the wrap-up recaps, the first line of each failed tool call, compaction summaries,
// commits seen in tool output, and short lines for subagent reports and session notes.
// It skips tool inputs and successful tool results, hook output, reminders and subagents/.
'use strict';
const fs = require('fs');
const os = require('os');
const path = require('path');
const { execFileSync } = require('child_process');

// Claude names a history folder after the project's path, so the pack and claude-mods have two each: before and after a move.
const DEFAULT_DIRS = /^((C--Users-Ace-AppData-Roaming|D--Modding)-PrismLauncher-instances-Faetouched(--claude-worktrees-.*)?|D--(Modding|Programming)-claude-mods)$/;
const RESERVE_DIR = /^D--Modding-reserve-runner$/;

// Cut lengths, in characters.
const CUT = {
  author: 4000, paste: 400, brief: 3000, closing: 3000, recap: 600, compact: 6000,
  report: 500, note: 300, error: 240,
};

// Words that suggest the author is correcting the session. A heuristic: it counts messages, not meaning.
const CORRECTION_START = /^(no\b|nope\b|wrong\b|not quite\b|that'?s not\b|actually\b|stop\b|wait\b|hold on\b|undo\b|revert\b)/i;
// Tuned on a sample of 70 of the author's messages (2026-11-24): the author seldom says "no";
// corrections read as "actually, I have realized", "I don't want", "did you account for".
const CORRECTION_ANY = /\b(you forgot|i said|i told you|not what i|didn'?t work|doesn'?t work|still (broken|not|doesn'?t|isn'?t|fails?)|that'?s wrong|is wrong|you missed|why did you|shouldn'?t have|not like that|i didn'?t ask|i don'?t want|i didn'?t mean|i meant|i (have )?realized|changed my mind|did you (account|forget|check|miss)|(not|isn'?t|wasn'?t) supposed to|rather than|instead of)\b/i;

// Opening tags of user entries that are not the author's own words.
const SYSTEM_OPENERS = {
  'task-notification': 'notification',
  'side-sessions-event': 'note',
  'cross-session-message': 'note',
  'scheduled-task': 'brief',
  'local-command-caveat': 'skip',
  'local-command-stdout': 'skip',
};

function cut(text, max, what = 'cut') {
  if (text.length <= max) return text;
  return text.slice(0, max).trimEnd() + ' [' + what + ': ' + (text.length - max) + ' more characters]';
}

function stripReminders(text) {
  return text.replace(/<system-reminder>[\s\S]*?<\/system-reminder>/g, '').trim();
}

// Cut each pasted block to CUT.paste, keeping a marker with the paste's length.
function cutPastes(text) {
  return text.replace(/<pasted_content[^>]*>([\s\S]*?)<\/pasted_content>/g, (m, body) => {
    const b = body.trim();
    return '[paste, ' + b.length + ' characters] ' + cut(b, CUT.paste, 'paste cut');
  });
}

function textsOf(content) {
  if (typeof content === 'string') return [content];
  if (!Array.isArray(content)) return [];
  return content.filter(c => c && c.type === 'text' && typeof c.text === 'string').map(c => c.text);
}

function resultText(content) {
  if (typeof content === 'string') return content;
  if (Array.isArray(content)) return content.map(c => (c && typeof c.text === 'string' ? c.text : '')).join('\n');
  return '';
}

// First informative line of a failed tool result: skips a bare "Exit code N" line but keeps the code.
function firstErrorLine(text) {
  const lines = text.replace(/<\/?tool_use_error>/g, '').split(/\r?\n/).map(l => l.trim()).filter(Boolean);
  if (!lines.length) return '(empty)';
  let code = '';
  if (/^Exit code \d+$/.test(lines[0])) { code = lines.shift() + ': '; }
  return cut(code + (lines[0] || ''), CUT.error);
}

// Classify one user entry's text: { kind, text }. Kinds: author, command, interrupt, brief,
// notification, note, report, hook, compact, skip.
function classifyUser(o, isFirstText) {
  const raw = textsOf(o.message && o.message.content).join('\n');
  if (o.isCompactSummary) return { kind: 'compact', text: raw.trim() };
  const text = stripReminders(raw);
  if (!text) return { kind: 'skip', text: '' };
  const origin = o.origin || {};
  if (origin.kind === 'peer') return { kind: 'report', text, from: origin.name || '' };
  if (o.isMeta) return { kind: /^Stop hook feedback/.test(text) ? 'hook' : 'skip', text };
  if (origin.kind === 'task-notification') {
    return { kind: origin.subkind === 'scheduled-trigger' ? 'brief' : 'notification', text };
  }
  const opener = (text.match(/^<([a-z][\w-]*)/) || [])[1];
  if (opener && SYSTEM_OPENERS[opener]) return { kind: SYSTEM_OPENERS[opener], text };
  if (opener === 'command-name' || opener === 'command-message') {
    const name = (text.match(/<command-name>([\s\S]*?)<\/command-name>/) || [])[1] || '';
    const args = (text.match(/<command-args>([\s\S]*?)<\/command-args>/) || [])[1] || '';
    return { kind: 'command', text: (name.trim() + ' ' + args.trim()).trim() };
  }
  if (/^\[Request interrupted by user/.test(text)) return { kind: 'interrupt', text };
  if (o.turnOrigin === 'host_synthetic' || o.turnOrigin === 'peer' ||
      (isFirstText && /^(Background|Task) \(from the session that started this one\)/.test(text))) {
    return { kind: 'brief', text };
  }
  if (origin.kind === 'human' || o.promptSource === 'sdk' || o.promptSource === undefined) {
    return { kind: 'author', text };
  }
  return { kind: 'skip', text };
}

function isCorrection(text) {
  const t = text.replace(/<pasted_content[\s\S]*?<\/pasted_content>/g, '').trim();
  return CORRECTION_START.test(t) || CORRECTION_ANY.test(t);
}

const COMMIT_LINE = /^\[([^\]\s]+) ([0-9a-f]{7,40})\] (.+)$/gm;
const KB_PATH = /(^|\/)(knowledge\/|\.claude\/rules\/|AGENTS\.md$|CLAUDE\.md$)/;
const WRITE_TOOLS = new Set(['Write', 'Edit', 'MultiEdit', 'NotebookEdit']);

function projectOf(dirName) {
  if (/^D--(Modding|Programming)-claude-mods$/.test(dirName)) return 'claude-mods';
  if (/^D--Modding-reserve-runner$/.test(dirName)) return 'reserve-runner';
  const wt = dirName.match(/--claude-worktrees-(.+)$/);
  if (wt) return 'Faetouched-wt-' + wt[1];
  if (/Faetouched$/.test(dirName)) return 'Faetouched';
  return dirName;
}

// Commands that may commit (git commit itself, or the pack's commit scripts and helpers).
const COMMIT_CMD = /git(\s+-c\s+\S+)*\s+commit\b|commit[\w-]*\.(js|ps1|sh)|claim[\w-]*\.(js|ps1)|task\.js\s+merge/;
const HEX = /\b[0-9a-f]{7,40}\b/g;

// Known commits of the repositories, for confirming hashes seen in quiet commit output:
// Map of 7-character prefix to [{ hash, time (ms), subject, repo }].
function loadKnownCommits(repos) {
  const map = new Map();
  for (const repo of repos) {
    let out;
    try { out = execFileSync('git', ['-C', repo, 'log', '--all', '--format=%H %ct %s'], { encoding: 'utf8', maxBuffer: 64 * 1024 * 1024, stdio: ['ignore', 'pipe', 'ignore'] }); } catch { console.error('session-digest: no git history read from ' + repo); continue; }
    for (const line of out.split('\n')) {
      const m = line.match(/^([0-9a-f]{40}) (\d+) (.*)$/);
      if (!m) continue;
      const k = m[1].slice(0, 7);
      if (!map.has(k)) map.set(k, []);
      map.get(k).push({ hash: m[1], time: Number(m[2]) * 1000, subject: m[3], repo: path.basename(repo) });
    }
  }
  return map;
}

// The lines of a text, one at a time.
function* textLines(text) {
  for (let pos = 0; pos < text.length;) {
    let nl = text.indexOf('\n', pos);
    if (nl < 0) nl = text.length;
    yield text.slice(pos, nl);
    pos = nl + 1;
  }
}

// The lines of a file, one at a time, never the whole file: a transcript can outgrow the longest text Node can hold
// (512 MB). It cuts at the newline byte, which is never part of another character in UTF-8.
function* fileLines(file, partBytes = 4 * 1024 * 1024) {
  const fd = fs.openSync(file, 'r');
  try {
    const buf = Buffer.allocUnsafe(partBytes);
    let begun = []; // the pieces of a line that began in an earlier part
    for (;;) {
      const part = buf.subarray(0, fs.readSync(fd, buf, 0, buf.length, null));
      if (!part.length) break;
      let from = 0;
      for (let nl; (nl = part.indexOf(10, from)) >= 0; from = nl + 1) {
        const end = part.subarray(from, nl);
        yield (begun.length ? Buffer.concat([...begun, end]) : end).toString('utf8');
        begun = [];
      }
      if (from < part.length) begun.push(Buffer.from(part.subarray(from)));
    }
    if (begun.length) yield Buffer.concat(begun).toString('utf8');
  } finally { fs.closeSync(fd); }
}

// Parse one transcript (its text, or its lines: fileLines) into a session summary. opts.seen: a Set of message uuids
// already read in earlier sessions (a forked session copies its parent's history: those
// records are skipped and counted as inherited). opts.known: loadKnownCommits() output.
// opts.times: an array that receives the timestamp of every record of the session's own (histogram.js).
function parseSession(source, id, project, opts = {}) {
  const seen = opts.seen || new Set();
  const known = opts.known || null;
  const s = {
    id, project, title: '', start: '', end: '', branches: new Set(), relocated: 0, inherited: 0,
    commits: [], kbWrites: new Set(), lessonsWrites: 0, rulesWrites: 0,
    errors: [], compactions: [], recaps: [], entries: [], wrapUps: 0,
    authorMessages: 0, authorChars: 0, corrections: 0, interrupts: 0,
    notifications: 0, reports: 0, hooks: 0, cutOff: null, lastTurnWrapped: false,
  };
  const toolNames = new Map();
  const commitUses = new Set();
  const kbPending = new Map();
  const seenCommits = new Set();
  let turn = null; // { closing: [], afterTool: [], wrapped }
  let sawText = false;
  const closeTurn = () => {
    if (!turn) return;
    const tail = turn.afterTool.length ? turn.afterTool : turn.lastText ? [turn.lastText] : [];
    const msg = tail.join('\n\n').trim();
    if (msg) s.entries.push({ kind: 'closing', at: turn.at, text: cut(msg, CUT.closing) });
    s.lastTurnWrapped = turn.wrapped;
    turn = null;
  };
  for (const line of typeof source === 'string' ? textLines(source) : source) {
    if (line.length < 2 || line.charCodeAt(0) !== 123) continue;
    // Cheap prefilter: skip record types we never read without parsing them.
    if (/^\{"type":"(api-request|api-request-blob|api-request-shape|queue-operation|file-history|data-flow|bridge-session|cost-state|atis-latch|tools-used|mode|last-prompt|agent-name|derived-from)/.test(line)) continue;
    let o;
    try { o = JSON.parse(line); } catch { continue; }
    if (o.type === 'relocated') { s.relocated++; continue; }
    if (o.type === 'custom-title' && o.customTitle) { s.title = o.customTitle; continue; }
    if (o.type !== 'user' && o.type !== 'assistant') continue;
    if (o.isSidechain) continue;
    if (o.uuid) {
      if (seen.has(o.uuid)) { s.inherited++; continue; }
      seen.add(o.uuid);
    }
    if (o.timestamp) {
      if (!s.start || o.timestamp < s.start) s.start = o.timestamp;
      if (o.timestamp > s.end) s.end = o.timestamp;
      if (opts.times) opts.times.push(o.timestamp);
    }
    if (o.gitBranch) s.branches.add(o.gitBranch);
    const content = o.message && o.message.content;
    if (o.type === 'assistant') {
      if (!Array.isArray(content)) continue;
      if (!turn) turn = { at: o.timestamp, afterTool: [], lastText: '', wrapped: false };
      for (const c of content) {
        if (c.type === 'text' && c.text && c.text.trim()) {
          turn.afterTool.push(c.text.trim());
          turn.lastText = c.text.trim();
        } else if (c.type === 'tool_use') {
          toolNames.set(c.id, c.name);
          turn.afterTool = [];
          const inp = c.input || {};
          if ((c.name === 'Bash' || c.name === 'PowerShell') && COMMIT_CMD.test(String(inp.command || ''))) commitUses.add(c.id);
          if (c.name === 'mcp__ccd_turn__wrap_up') {
            s.wrapUps++;
            turn.wrapped = true;
            if (inp.recap) s.recaps.push({ at: o.timestamp, text: cut(String(inp.recap), CUT.recap) + (inp.ask ? ' (asked: ' + cut(String(inp.ask), 200) + ')' : '') });
          }
          if (WRITE_TOOLS.has(c.name)) {
            // Counted when its result comes back without an error (a failed Edit wrote nothing).
            const p = String(inp.file_path || inp.notebook_path || '').split(String.fromCharCode(92)).join('/');
            if (KB_PATH.test(p)) kbPending.set(c.id, p);
          }
        }
      }
      continue;
    }
    // user entry
    if (Array.isArray(content) && content.some(c => c && c.type === 'tool_result')) {
      for (const c of content) {
        if (!c || c.type !== 'tool_result') continue;
        const t = resultText(c.content);
        if (c.is_error) s.errors.push({ at: o.timestamp, tool: toolNames.get(c.tool_use_id) || '?', line: firstErrorLine(t) });
        const kp = kbPending.get(c.tool_use_id);
        if (kp && !c.is_error) {
          s.kbWrites.add(kp.replace(/^.*?(knowledge\/|\.claude\/rules\/|AGENTS\.md$|CLAUDE\.md$)/, '$1'));
          if (/knowledge\/lessons\.md$/.test(kp)) s.lessonsWrites++;
          if (/\.claude\/rules\//.test(kp)) s.rulesWrites++;
        }
        COMMIT_LINE.lastIndex = 0;
        let m;
        while ((m = COMMIT_LINE.exec(t))) {
          if (seenCommits.has(m[2].slice(0, 7))) continue;
          seenCommits.add(m[2].slice(0, 7));
          s.commits.push({ branch: m[1], hash: m[2], subject: cut(m[3].trim(), 160) });
        }
        // Quiet commits (-q, private-index scripts) print only a hash from a later git log:
        // count the newest hash a commit command printed, if it is a known commit made within 15
        // minutes. Only the newest: a git log in the same output also shows the parent and
        // parallel sessions' commits (a gases commit showed up in a biome session).
        if (known && commitUses.has(c.tool_use_id) && !c.is_error && o.timestamp) {
          const when = Date.parse(o.timestamp);
          let best = null;
          for (const h of t.match(HEX) || []) {
            const k = h.slice(0, 7);
            if (!known.has(k)) continue;
            const hit = known.get(k).find(x => x.hash.startsWith(h) && x.time <= when + 60000 && x.time >= when - 15 * 60000);
            if (hit && (!best || hit.time > best.time)) best = hit;
          }
          if (best && !seenCommits.has(best.hash.slice(0, 7))) {
            seenCommits.add(best.hash.slice(0, 7));
            s.commits.push({ branch: best.repo, hash: best.hash, subject: cut(best.subject, 160) });
          }
        }
      }
      continue;
    }
    const isFirst = !sawText;
    const k = classifyUser(o, isFirst);
    if (k.kind === 'skip') continue;
    sawText = true;
    // A hook's feedback or a background subagent's report wakes the session: a new turn.
    if (k.kind === 'hook' || k.kind === 'report') closeTurn();
    if (k.kind === 'hook') { s.hooks++; continue; }
    if (k.kind === 'report') {
      s.reports++;
      const body = k.text.replace(/^\[Subagent hand-back\][\s\S]*?The report follows:\s*/, '');
      s.entries.push({ kind: 'report', at: o.timestamp, text: (k.from ? k.from + ': ' : '') + cut(body.replace(/\s+/g, ' ').trim(), CUT.report) });
      continue;
    }
    if (k.kind === 'compact') {
      s.compactions.push({ at: o.timestamp, text: cut(k.text, CUT.compact) });
      continue;
    }
    // Every other kind starts a new turn.
    closeTurn();
    if (k.kind === 'notification') { s.notifications++; continue; }
    if (k.kind === 'note') { s.entries.push({ kind: 'note', at: o.timestamp, text: cut(k.text.replace(/\s+/g, ' '), CUT.note) }); continue; }
    if (k.kind === 'brief') { s.entries.push({ kind: 'brief', at: o.timestamp, text: cut(cutPastes(k.text), CUT.brief) }); continue; }
    if (k.kind === 'interrupt') { s.interrupts++; s.entries.push({ kind: 'interrupt', at: o.timestamp, text: '(the author interrupted)' }); continue; }
    if (k.kind === 'command') { s.entries.push({ kind: 'author', at: o.timestamp, text: k.text }); continue; }
    // author
    s.authorMessages++;
    s.authorChars += k.text.length;
    const corr = isCorrection(k.text);
    if (corr) s.corrections++;
    s.entries.push({ kind: 'author', at: o.timestamp, text: cut(cutPastes(k.text), CUT.author), correction: corr });
  }
  closeTurn();
  // Cut off: the session uses wrap-ups but its last turn has none (null when it never used one).
  s.cutOff = s.wrapUps ? !s.lastTurnWrapped : null;
  return s;
}

// Risk that a session holds knowledge nobody wrote down. Weights are a first guess (B-063 step 2).
function riskScore(s) {
  let r = Math.min(s.authorChars / 1000, 10);           // how much the author said
  r += 3 * Math.min(s.corrections, 8);                    // corrections often carry a rule or preference
  r += 4 * s.compactions.length;                          // detail lost to compaction
  if (s.relocated) r += 5;                                // no mods: no ID guard, command checks or gate
  r += Math.min(s.errors.length, 40) / 5;                 // failures that may have taught something
  if (s.cutOff) r += 3;                                   // ended without a wrap-up
  if (s.kbWrites.size === 0) r += s.commits.length ? 6 : (s.authorMessages >= 3 ? 3 : 0);
  if (s.authorMessages === 0) r *= 0.3;                   // briefed or scheduled runs, no author words
  return Math.round(r * 10) / 10;
}

function indexRow(s, digestRel) {
  return {
    id: s.id, project: s.project, title: s.title, start: s.start, end: s.end,
    branches: [...s.branches].join(' '), authorMessages: s.authorMessages, authorChars: s.authorChars,
    corrections: s.corrections, interrupts: s.interrupts, commits: s.commits.length,
    kbWrites: s.kbWrites.size, lessonsWrites: s.lessonsWrites, rulesWrites: s.rulesWrites,
    relocated: s.relocated > 0, compactions: s.compactions.length, errors: s.errors.length,
    wrapUps: s.wrapUps, cutOff: s.cutOff, reports: s.reports, inherited: s.inherited, risk: riskScore(s), digest: digestRel,
  };
}

const fmtAt = t => (t ? t.slice(0, 16).replace('T', ' ') : '?');

function renderDigest(s) {
  const out = [];
  out.push('# Session ' + s.id + (s.title ? ': ' + s.title : ''), '');
  out.push('- Project: ' + s.project);
  out.push('- Dates: ' + fmtAt(s.start) + ' to ' + fmtAt(s.end) + ' UTC');
  out.push('- Branches: ' + ([...s.branches].join(', ') || '?'));
  out.push('- Risk: ' + riskScore(s) + ' (author messages ' + s.authorMessages + ', corrections ' + s.corrections +
    ', compactions ' + s.compactions.length + ', errors ' + s.errors.length + ', relocated ' + (s.relocated > 0 ? 'yes' : 'no') +
    ', cut off ' + (s.cutOff === null ? 'unknown' : s.cutOff ? 'yes' : 'no') + ')');
  if (s.inherited) out.push('- Forked: ' + s.inherited + ' records copied from an earlier session are left out');
  out.push('- Knowledge-base writes: ' +(s.kbWrites.size ? [...s.kbWrites].sort().join(', ') : 'none'));
  out.push('', '## Commits', '');
  if (s.commits.length) for (const c of s.commits) out.push('- `' + c.hash.slice(0, 7) + '` (' + c.branch + ') ' + c.subject);
  else out.push('None seen.');
  out.push('', '## Conversation', '');
  const label = { author: 'Author', closing: 'Claude', brief: 'Brief', note: 'Session note', report: 'Subagent report', interrupt: 'Interrupt' };
  for (const e of s.entries) {
    const head = '**' + label[e.kind] + (e.correction ? ' (correction?)' : '') + '** ' + fmtAt(e.at);
    if (e.kind === 'note' || e.kind === 'report' || e.kind === 'interrupt') out.push('- ' + head + ': ' + e.text);
    else out.push('', head, '', e.text.split('\n').map(l => '> ' + l).join('\n'), '');
  }
  out.push('', '## Recaps', '');
  if (s.recaps.length) for (const r of s.recaps) out.push('- ' + fmtAt(r.at) + ': ' + r.text.replace(/\s+/g, ' '));
  else out.push('None.');
  out.push('', '## Errors', '');
  if (s.errors.length) for (const e of s.errors) out.push('- ' + fmtAt(e.at) + ' ' + e.tool + ': ' + e.line.replace(/\s+/g, ' '));
  else out.push('None.');
  if (s.compactions.length) {
    out.push('', '## Compaction summaries', '');
    for (const c of s.compactions) out.push('### ' + fmtAt(c.at), '', c.text, '');
  }
  return out.join('\n') + '\n';
}

function csvCell(v) {
  const t = v === null || v === undefined ? '' : String(v);
  return /[",\n]/.test(t) ? '"' + t.replace(/"/g, '""') + '"' : t;
}

// The first 64 KB of a file: enough for its first timestamp without reading it twice.
function readHead(file) {
  const fd = fs.openSync(file, 'r');
  try {
    const buf = Buffer.alloc(65536);
    const n = fs.readSync(fd, buf, 0, buf.length, 0);
    return buf.toString('utf8', 0, n);
  } finally { fs.closeSync(fd); }
}

// The main checkout (not a task worktree), found through git's common dir.
function mainCheckout() {
  try {
    const common = execFileSync('git', ['rev-parse', '--path-format=absolute', '--git-common-dir'], { cwd: __dirname, encoding: 'utf8', stdio: ['ignore', 'pipe', 'ignore'] }).trim();
    return path.dirname(common);
  } catch {
    return path.join(__dirname, '..');
  }
}

function defaultOut() {
  return path.join(mainCheckout(), 'reference', 'sessions');
}

function readJson(file, fallback) {
  try { return JSON.parse(fs.readFileSync(file, 'utf8')); } catch { return fallback; }
}

function parseArgs(argv) {
  const a = { cmd: 'run', root: path.join(os.homedir(), '.claude', 'projects'), out: null, newOnly: false, reserve: false, repos: null };
  const rest = argv.slice();
  if (rest[0] && !rest[0].startsWith('--')) a.cmd = rest.shift();
  for (let i = 0; i < rest.length; i++) {
    const k = rest[i];
    if (k === '--root') a.root = rest[++i];
    else if (k === '--out') a.out = rest[++i];
    else if (k === '--new') a.newOnly = true;
    else if (k === '--with-reserve') a.reserve = true;
    else if (k === '--repos') a.repos = rest[++i].split(',');
    else throw new Error('unknown argument: ' + k);
  }
  if (!['run', 'mark', 'status'].includes(a.cmd)) throw new Error('unknown command: ' + a.cmd);
  if (!a.out) a.out = defaultOut();
  // Repositories whose history confirms quiet commits: the main checkout and claude-mods.
  if (!a.repos) a.repos = [mainCheckout(), 'D:/Programming/claude-mods'].filter(r => fs.existsSync(r));
  return a;
}

function run(a, log = console.log) {
  const watermark = readJson(path.join(a.out, 'watermark.json'), null);
  const dirs = fs.readdirSync(a.root).filter(d => DEFAULT_DIRS.test(d) || (a.reserve && RESERVE_DIR.test(d)));
  if (!dirs.length) throw new Error('no session folders under ' + a.root);
  const rows = [];
  let bytesIn = 0, bytesOut = 0, skippedOld = 0, empty = 0;
  // Oldest first, so a forked session's copied history is skipped in the fork, not the parent.
  // A fork's file starts with its parent's records, so both often share their first timestamp:
  // ties go by the file's creation time (a fork's file is always made after its parent's), then
  // name. Every session is parsed even with --new, so forks of audited sessions stay deduplicated.
  const files = [];
  for (const d of dirs) {
    for (const f of fs.readdirSync(path.join(a.root, d)).filter(f => f.endsWith('.jsonl'))) {
      const full = path.join(a.root, d, f);
      const head = readHead(full).match(/"timestamp":"([^"]+)"/);
      files.push({ full, f, project: projectOf(d), first: head ? head[1] : '9999', born: fs.statSync(full).birthtimeMs });
    }
  }
  files.sort((x, y) => (x.first < y.first ? -1 : x.first > y.first ? 1 : x.born - y.born || (x.f < y.f ? -1 : x.f > y.f ? 1 : 0)));
  const seen = new Set();
  const known = a.known || loadKnownCommits(a.repos);
  for (const { full, f, project } of files) {
    {
      bytesIn += fs.statSync(full).size;
      const s = parseSession(fileLines(full), f.replace(/\.jsonl$/, ''), project, { seen, known });
      if (!s.start) { empty++; continue; } // no conversation of its own
      if (a.newOnly && watermark && s.end <= watermark.end) { skippedOld++; continue; }
      const rel = path.join('digests', project, s.start.slice(0, 10) + '-' + s.id.slice(0, 8) + '.md').split(path.sep).join('/');
      const md = renderDigest(s);
      fs.mkdirSync(path.join(a.out, path.dirname(rel)), { recursive: true });
      fs.writeFileSync(path.join(a.out, rel), md);
      bytesOut += Buffer.byteLength(md);
      rows.push(indexRow(s, rel));
    }
  }
  rows.sort((x, y) => y.risk - x.risk || (x.start < y.start ? -1 : 1));
  const cols = Object.keys(rows[0] || indexRow(parseSession('', 'x', 'x'), ''));
  fs.mkdirSync(a.out, { recursive: true });
  fs.writeFileSync(path.join(a.out, 'index.csv'), [cols.join(',')].concat(rows.map(r => cols.map(c => csvCell(r[c])).join(','))).join('\n') + '\n');
  fs.writeFileSync(path.join(a.out, 'index.json'), JSON.stringify(rows, null, 1) + '\n');
  const newest = rows.reduce((m, r) => (!m || r.end > m.end ? r : m), null);
  const state = { at: new Date().toISOString(), sessions: rows.length, newOnly: a.newOnly, newest: newest ? { id: newest.id, end: newest.end } : null, bytesIn, bytesOut };
  fs.writeFileSync(path.join(a.out, 'state.json'), JSON.stringify(state, null, 1) + '\n');
  log('session-digest: ' + rows.length + ' sessions from ' + dirs.length + ' folders' + (a.newOnly ? ' (' + skippedOld + ' older than the watermark skipped)' : '') +
    (empty ? ', ' + empty + ' with no conversation of their own' : '') + ', ' + known.size + ' known commit prefixes' +
    '; read ' + (bytesIn / 1e6).toFixed(1) + ' MB, wrote ' + (bytesOut / 1e6).toFixed(2) + ' MB of digests to ' + a.out);
  if (watermark) log('watermark: ' + watermark.id + ' (' + watermark.end + ')'); else log('watermark: none yet (run "mark" once these digests are audited)');
  return { rows, state };
}

function mark(a, log = console.log) {
  const state = readJson(path.join(a.out, 'state.json'), null);
  if (!state || !state.newest) throw new Error('no run to mark: run session-digest first');
  const wm = { id: state.newest.id, end: state.newest.end, markedAt: new Date().toISOString() };
  fs.writeFileSync(path.join(a.out, 'watermark.json'), JSON.stringify(wm, null, 1) + '\n');
  log('watermark moved to ' + wm.id + ' (' + wm.end + ')');
  return wm;
}

function status(a, log = console.log) {
  const state = readJson(path.join(a.out, 'state.json'), null);
  const wm = readJson(path.join(a.out, 'watermark.json'), null);
  log('last run: ' + (state ? state.at + ', ' + state.sessions + ' sessions, newest ' + (state.newest ? state.newest.end : '?') : 'none'));
  log('watermark: ' + (wm ? wm.id + ' (' + wm.end + ')' : 'none'));
  return { state, wm };
}

function main(argv) {
  const a = parseArgs(argv);
  if (a.cmd === 'mark') return mark(a);
  if (a.cmd === 'status') return status(a);
  return run(a);
}

module.exports = { loadKnownCommits, parseSession, fileLines, classifyUser, isCorrection, riskScore, renderDigest, firstErrorLine, cutPastes, projectOf, parseArgs, run, mark, status, CUT };

if (require.main === module) {
  try { main(process.argv.slice(2)); } catch (e) { console.error('session-digest: ' + e.message); process.exit(1); }
}
