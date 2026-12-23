#!/usr/bin/env node
// Writes Antigravity's rule twins in .agents/rules/ from their sources, so the
// lessons and topic rules exist once and both tools load them (B-049).
//
//   node tools/agents-rules.js          write or refresh every twin
//   node tools/agents-rules.js --check  compare only; exit 1 and name each
//                                       twin that is missing, stale or orphaned
//
// Each twin is frontmatter plus one include line, @[title](path), which
// Antigravity replaces with the source's text (its frontmatter stripped).
// Sources: knowledge/lessons/*.md (`load: always` ones always on) and every .claude/rules/*.md.
// A topic rule's twin is `model_decision`: only its description (title, source
// path and the source's `paths:` list) sits in every prompt, and the agent
// reads the source when it works on a matching file. `trigger: glob` was tried
// first and never loaded in `agy -p` runs on Windows, neither when a matching
// file was viewed nor when it was @-mentioned (agy 1.5.15, 2026-11-23), while
// a model_decision twin was followed. A rules file with no `paths:` (which
// Claude Code loads in every session) gets an always_on twin. One more twin,
// command-checks.md, is written out in full from .claude/knowledge.json.
//
// Antigravity truncates a rule file past 24,000 bytes after expanding includes,
// so --check also warns when an always-on source (or AGENTS.md) nears that.
// Lines starting "warning:" are warnings; every other output line is a problem.
// Tests: node tools/test-agents-rules.js

'use strict';
const fs = require('fs');
const path = require('path');

const HAND_WRITTEN = new Set(['antigravity.md']);
const RESERVED = new Set(['lessons.md', 'command-checks.md', ...HAND_WRITTEN]);
const TRUNCATE_BYTES = 24000;
const WARN_BYTES = 22000;

// The byte-order mark is tested by char code, never written as a string escape
// (the tools have turned such an escape into the raw character before).
const stripBom = (t) => (t.charCodeAt(0) === 0xfeff ? t.slice(1) : t);
const read = (file) => stripBom(fs.readFileSync(file, 'utf8')).replace(/\r\n/g, '\n');

function frontmatter(text) {
  const m = /^---\n([\s\S]*?)\n---\n/.exec(text);
  return m ? { fm: m[1], body: text.slice(m[0].length) } : null;
}

// The `paths:` or `covers:` block list, or null when the frontmatter has no matching key.
// Blank and comment lines inside the list are skipped; the list ends at the
// next key. An inline value (`paths: [...]` or `paths: x`) is an error rather
// than a guess, so a topic rule never turns into an always-on one unnoticed.
function listOf(fm, rel, keyName) {
  const lines = fm.split('\n');
  const start = lines.findIndex((l) => new RegExp(`^${keyName}:`).test(l));
  if (start < 0) return null;
  if (!new RegExp(`^${keyName}:\\s*(#.*)?$`).test(lines[start])) {
    throw new Error(`${rel}: write "${keyName}:" as a block list (one "  - <glob>" per line), not an inline value`);
  }
  const out = [];
  for (const l of lines.slice(start + 1)) {
    if (/^\s*(#.*)?$/.test(l)) continue;
    const m = /^\s+-\s+(?:"([^"]*)"|'([^']*)'|([^\s#][^#]*?))\s*(?:#.*)?$/.exec(l);
    if (!m) break;
    out.push(m[1] ?? m[2] ?? m[3]);
  }
  if (!out.length) throw new Error(`${rel}: "${keyName}:" list is empty`);
  return out;
}

const pathsOf = (fm, rel) => listOf(fm, rel, 'paths');
const coversOf = (fm, rel) => listOf(fm, rel, 'covers');
const scalarOf = (fm, keyName) => {
  const m = new RegExp(`^${keyName}:\\s*(?:"([^"]*)"|'([^']*)'|([^\\s#][^#]*?))\\s*(?:#.*)?$`, 'm').exec(fm);
  return m ? (m[1] ?? m[2] ?? m[3]).trim() : null;
};

function titleOf(text, fallback) {
  const m = /^#\s+(.+)$/m.exec(text);
  return m ? m[1].trim() : fallback;
}

function twin(trigger, description, title, sourceRel) {
  const include = path.posix.relative('.agents/rules', sourceRel);
  return [
    '---',
    `trigger: ${trigger}`,
    // Quoted: a plain YAML value can't hold ": ", and Antigravity silently
    // discards a rule whose frontmatter doesn't parse.
    `description: ${JSON.stringify(description)}`,
    '---',
    '',
    `@[${title}](${include})`,
    '',
  ].join('\n');
}

const note = '(twin written by tools/agents-rules.js; edit the source instead)';

// Returns { wanted: Map(name -> text), claudeWanted: Map|null, warnings: [] } for the repo at `root`.
function build(root) {
  const wanted = new Map();
  let claudeWanted = null;
  const warnings = [];
  const sizeCheck = (rel, body) => {
    const bytes = Buffer.byteLength(body, 'utf8');
    if (bytes > WARN_BYTES) {
      warnings.push(`warning: ${rel}: ${bytes} bytes; Antigravity truncates an always-on rule past ${TRUNCATE_BYTES}, so trim it or split it`);
    }
  };

  const agentsFile = path.join(root, 'AGENTS.md');
  if (fs.existsSync(agentsFile)) sizeCheck('AGENTS.md', read(agentsFile));

  // Categorized lessons folder (Knowledge v2) takes precedence over legacy monolithic knowledge/lessons.md.
  const lessonsDir = path.join(root, 'knowledge', 'lessons');
  const hasLessonsFolder = fs.existsSync(path.join(lessonsDir, 'index.md'));
  if (hasLessonsFolder) {
    claudeWanted = new Map();
    const files = fs.readdirSync(lessonsDir, { withFileTypes: true })
      .filter((e) => e.isFile() && e.name.endsWith('.md') && e.name !== 'index.md')
      .map((e) => e.name)
      .sort();
    for (const name of files) {
      const rel = `knowledge/lessons/${name}`;
      const text = read(path.join(lessonsDir, name));
      const parsed = frontmatter(text);
      const title = titleOf(text, name);
      const loadMode = parsed ? scalarOf(parsed.fm, 'load') : null;
      const globs = parsed ? coversOf(parsed.fm, rel) : null;
      if (loadMode === 'always') {
        const twinName = `lessons-${name}`;
        sizeCheck(rel, parsed ? parsed.body : text);
        wanted.set(twinName, twin('always_on', `${title} ${note}`, title, rel));
      } else if (globs) {
        wanted.set(name, twin('model_decision',
          `${title}. Read ${rel} before reading or editing files matching: ${globs.join(', ')} ${note}`,
          title, rel));
        // Keep .claude/rules/<name> synced so Claude Code's native path-scoped Read loader stays automatic.
        const bodyText = parsed ? parsed.body.trimStart() : text;
        const claudeMirror = [
          '---',
          'paths:',
          ...globs.map((g) => `  - ${JSON.stringify(g)}`),
          '---',
          '',
          `<!-- Generated from ${rel} by tools/agents-rules.js; edit ${rel} instead. -->`,
          '',
          bodyText.trimEnd(),
          '',
        ].join('\n');
        claudeWanted.set(name, claudeMirror);
      }
    }
  } else {
    const lessonsRel = 'knowledge/lessons.md';
    const lessons = read(path.join(root, lessonsRel));
    const lessonsTitle = titleOf(lessons, 'Lessons');
    sizeCheck(lessonsRel, (frontmatter(lessons) || { body: lessons }).body);
    wanted.set('lessons.md', twin('always_on', `${lessonsTitle} ${note}`, lessonsTitle, lessonsRel));
  }

  // Claude's command checks (okf-knowledge) never run in Antigravity, and the
  // lessons they replaced are gone from lessons, so their messages become
  // an always-on rule. This twin holds the text itself (an include can't pick
  // fields out of JSON); --check still catches it going stale.
  const checksRel = '.claude/knowledge.json';
  const checksFile = path.join(root, checksRel);
  if (fs.existsSync(checksFile)) {
    let parsed;
    try { parsed = JSON.parse(read(checksFile)); } catch (err) { throw new Error(`${checksRel}: not valid JSON (${err.message})`); }
    const checks = (parsed.commandChecks || []).filter((c) => c && c.id && c.message);
    if (checks.length) {
      const body = [
        '---',
        'trigger: always_on',
        `description: ${JSON.stringify(`Command checks: what Claude's command checks block or warn about, which nothing enforces here ${note}`)}`,
        '---',
        '',
        '# Command checks',
        '',
        `Claude Code runs these checks (from \`${checksRel}\`) on every command and blocks or warns; none of them runs for you, so follow each by hand before running a matching command.`,
        '',
        ...checks.map((c) => `- **${c.id}** (${c.action || 'block'}): ${c.message.replace(/\s*\n\s*/g, ' ')}`),
        '',
      ].join('\n');
      sizeCheck('.agents/rules/command-checks.md', body);
      wanted.set('command-checks.md', body);
    }
  }

  if (!hasLessonsFolder) {
    const claudeRules = path.join(root, '.claude', 'rules');
    const entries = fs.existsSync(claudeRules) ? fs.readdirSync(claudeRules, { withFileTypes: true }) : [];
    for (const e of entries) {
      if (e.isDirectory()) {
        throw new Error(`.claude/rules/${e.name}/: Claude Code loads rules from subfolders, but Antigravity reads only files directly in .agents/rules/; move its files up a level`);
      }
    }
    for (const name of entries.filter((e) => e.isFile() && e.name.endsWith('.md')).map((e) => e.name).sort()) {
      const rel = `.claude/rules/${name}`;
      if (RESERVED.has(name)) {
        throw new Error(`${rel}: its twin's name is taken by another .agents/rules file; rename it`);
      }
      const text = read(path.join(claudeRules, name));
      const parsed = frontmatter(text);
      const globs = parsed ? pathsOf(parsed.fm, rel) : null;
      const title = titleOf(text, name);
      if (globs) {
        wanted.set(name, twin('model_decision',
          `${title}. Read ${rel} before reading or editing files matching: ${globs.join(', ')} ${note}`,
          title, rel));
      } else {
        sizeCheck(rel, parsed ? parsed.body : text);
        wanted.set(name, twin('always_on', `${title} ${note}`, title, rel));
      }
    }
  }
  return { wanted, claudeWanted, warnings };
}

// Compares (or, without check, writes) the twins; returns output lines.
function run(root, check) {
  const agentRules = path.join(root, '.agents', 'rules');
  const claudeRules = path.join(root, '.claude', 'rules');
  const { wanted, claudeWanted, warnings } = build(root);
  const problems = [];
  const written = [];
  if (!check) fs.mkdirSync(agentRules, { recursive: true });
  for (const [name, body] of wanted) {
    const file = path.join(agentRules, name);
    const have = fs.existsSync(file) ? read(file) : null;
    if (have === body) continue;
    if (check) problems.push(`.agents/rules/${name}: ${have === null ? 'missing' : 'out of date'}`);
    else { fs.writeFileSync(file, body); written.push(`wrote .agents/rules/${name}`); }
  }
  if (fs.existsSync(agentRules)) {
    for (const name of fs.readdirSync(agentRules).filter((n) => n.endsWith('.md'))) {
      if (!wanted.has(name) && !HAND_WRITTEN.has(name)) {
        const where = name === 'command-checks.md' ? 'no command checks left in .claude/knowledge.json' : 'no source in knowledge/lessons/ or .claude/rules/';
        problems.push(`.agents/rules/${name}: ${where} (remove it, or list it in HAND_WRITTEN)`);
      }
    }
  }
  if (claudeWanted) {
    if (!check) fs.mkdirSync(claudeRules, { recursive: true });
    for (const [name, body] of claudeWanted) {
      const file = path.join(claudeRules, name);
      const have = fs.existsSync(file) ? read(file) : null;
      if (have === body) continue;
      if (check) problems.push(`.claude/rules/${name}: ${have === null ? 'missing' : 'out of date'}`);
      else { fs.writeFileSync(file, body); written.push(`wrote .claude/rules/${name}`); }
    }
    if (fs.existsSync(claudeRules)) {
      for (const name of fs.readdirSync(claudeRules).filter((n) => n.endsWith('.md'))) {
        if (!claudeWanted.has(name)) {
          problems.push(`.claude/rules/${name}: no matching source in knowledge/lessons/ (remove it)`);
        }
      }
    }
  }
  return { ok: problems.length === 0, lines: [...written, ...warnings, ...problems], count: wanted.size };
}

module.exports = { build, run, pathsOf };

if (require.main === module) {
  const check = process.argv.includes('--check');
  const root = path.resolve(__dirname, '..');
  let result;
  try {
    result = run(root, check);
  } catch (err) {
    console.log(err.message); // stdout, so tools/check-knowledge.ps1 reports the cause
    process.exit(1);
  }
  for (const l of result.lines) console.log(l);
  if (!result.ok) {
    if (check) console.log('run: node tools/agents-rules.js');
    process.exit(1);
  }
  console.log(check ? `agents rules OK (${result.count} twins)` : `agents rules written (${result.count} twins)`);
}
