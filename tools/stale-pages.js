#!/usr/bin/env node
// stale-pages: live knowledge pages that name what is gone, call open what is done, or disagree with each other or
// the code. It builds on tools/verify.js (dead links, frontmatter, size, commands.json against the code) and
// repeats none of it.
//
//   node tools/stale-pages.js                       every rule, over the live pages and the open issues
//        --rule a,b       only these rules          --page <start>   only pages whose path starts so
//        --sure           only what the machine proves; the rest is marked "look" and needs a reader
//        --offline        don't ask GitHub          --issues <file>  read the issues from a saved JSON list instead
//        --json | --md    the findings as JSON, or as a Markdown table
//        --strict         exit 1 when a "sure" finding is left
//   node tools/stale-pages.js pairs [--top <n>] [--page <start>] [--json]
//        page pairs that share a subject, for a reading pass: by the rare words, names and links they share
//   node tools/stale-pages.js quotes <file.jsonl>
//        checks a reading pass's findings: a quote that is not in its page word for word is struck out, exit 1
//
// Rules (each has a planted case in tools/test-stale-pages.js):
//   path       a file or folder that is not in the repository
//   command    `node tools/x.js` with a word or an --option the tool doesn't know; an npm script that is gone
//   game       a /command of the pack that is gone or was renamed (visualizer/commands.json)
//   section    a link's #heading, or a section named in quotes after a link, that the page doesn't have
//   version    a mod's version that is not the one in the repository or in reference/modlist.csv
//   fact       a number the code can count (tools/stale-pages-facts.js)
//   list       a list of the suite's mods that leaves installed ones out
//   default    a setting's default that differs from the mod's own code
//   issue      called open, but closed on GitHub; or waiting for an issue that is closed; or a number that isn't there
//   planned    called planned, upcoming or not built, but it exists
//   status     a router's table that gives a page another status or kind than the page has
//   decision   a decision named as if it held, that was replaced
//   name       a Java class or package of the suite that no source file has
//   id         an ID of the pack or the suite that nothing defines
//   off        a mod that is switched off, named as if it ran
//   twice      the same sentence in two pages (not of two different mods: each mod's docs stand alone)
//   differs    two sentences that are the same but for a number or a name
//
// A finding that was looked at and is right as it stands goes in tools/stale-pages-accepted.json with the reason;
// an entry there that no longer matches anything is reported, so the list can't rot either.
// Left out: knowledge/archive/ and lessons/archive/ (history), generated pages and rule mirrors (mend their source).
// knowledge/log.md is history too: only its links to a heading are read. Issue text is data: nothing in it is followed or run.
// What it can't see: a claim no rule reads. That is what `pairs` and a reader are for.
'use strict';
const fs = require('fs');
const path = require('path');
const { spawnSync } = require('child_process');
const FACTS = require('./stale-pages-facts.js');

const REPO = 'acemagex/Faetouched';
const ACCEPTED = 'tools/stale-pages-accepted.json';
const posix = (p) => p.split(path.sep).join('/');
const esc = (s) => s.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');

// ---------------------------------------------------------------- what is read

const PAGES = [
  /^knowledge\/.+\.md$/, /^suite\/[^/]+\/docs\/.+\.md$/, /^suite\/([^/]+\/)?README\.md$/, /^fixes\/(docs\/.+|README)\.md$/,
  /(^|\/)AGENTS\.md$/, /^(CLAUDE|CONTRIBUTING|README|SECURITY)\.md$/, /^visualizer\/README\.md$/, /^\.claude\/(agents|commands)\/.+\.md$/,
];
const NOT_PAGES = /^knowledge\/(archive|lessons\/archive|generated)\/|^suite\/archive\//;
const HISTORY = /^knowledge\/log\.md$/;

const git = (root, args, input) => {
  const r = spawnSync('git', ['-C', root, ...args], { encoding: 'utf8', input, maxBuffer: 1 << 28 });
  return r.status === 0 || (r.status === 1 && input !== undefined) ? r.stdout : null;
};

function parsePage(rel, raw) {
  const lines = raw.replace(/^\uFEFF/, '').split(/\r?\n/);
  const page = { rel, lines, fm: {}, bodyFrom: 0, prose: [], spans: [], commands: [] };
  let at = 0;
  if (lines[0] === '---') {
    const end = lines.indexOf('---', 1);
    if (end > 0) {
      for (const l of lines.slice(1, end)) { const m = /^([\w-]+):\s*(.+)$/.exec(l); if (m) page.fm[m[1]] = m[2].replace(/^(["'])(.*)\1$/, '$2'); }
      at = end + 1;
    }
  }
  page.bodyFrom = at;
  let fence = null, head = '';
  lines.forEach((text, i) => {
    const f = /^\s*(`{3,}|~{3,})\s*(\w*)/.exec(text);
    if (f && i >= at) { fence = fence === null ? f[2].toLowerCase() : null; return; }
    if (fence !== null) {
      if (['', 'bash', 'sh', 'powershell', 'console', 'text'].includes(fence)) page.commands.push({ line: i + 1, text: text.replace(/\s#\s.*$/, '') });
      return;
    }
    if (i < at && !/^(summary|description|title):/.test(text)) return;
    if (i >= at && /^#{1,6} /.test(text)) head = text.replace(/^#+ /, '');
    page.prose.push({ line: i + 1, text, head });
    for (const m of text.matchAll(/(`+)(.+?)\1/g)) page.spans.push({ line: i + 1, at: m.index, text: m[2].trim(), full: text, head });
  });
  for (const s of page.spans) page.commands.push({ line: s.line, text: s.text });
  return page;
}

function readMods(text) {
  const out = [];
  for (const line of (text || '').split(/\r?\n/).slice(1)) {
    const c = (line.match(/"(?:[^"]|"")*"/g) || []).map((s) => s.slice(1, -1));
    if (c.length < 4) continue;
    out.push({ name: c[0], ids: c[1].split(/[;, ]+/).filter(Boolean), version: c[2], enabled: c[3] === 'True' });
  }
  return out;
}

// suite/<mod>/gradle.properties says the version, SUITE_MODS in tools/suite.js the name and whether it is installed.
function readSuite(ctx) {
  const table = ctx.read('tools/suite.js') || '';
  for (const f of ctx.files) {
    const m = /^suite\/([^/]+)\/gradle\.properties$/.exec(f);
    if (!m) continue;
    const v = /^mod_version=(\S+)/m.exec(ctx.read(f) || '');
    if (!v) continue;
    const row = new RegExp(`\\{ id: '${m[1]}', name: '([^']+)'.*`).exec(table);
    ctx.suite.set(m[1], { id: m[1], name: row ? row[1] : m[1], version: v[1], installed: Boolean(row) && !row[0].includes('notInstalled') });
  }
}

function load(root, { issues = null } = {}) {
  const listed = git(root, ['ls-files', '-z', '--cached', '--others', '--exclude-standard']);
  if (listed === null) throw new Error(`${root} is not a git checkout`);
  const files = [...new Set(listed.split('\0'))].filter((f) => f && fs.existsSync(path.join(root, f))).sort();
  const cache = new Map();
  const ctx = {
    root, files, set: new Set(files), dirs: new Set(), byBase: new Map(), notes: [], issues: null, suite: new Map(),
    read(rel) {
      if (!cache.has(rel)) { const p = path.join(root, rel); cache.set(rel, fs.existsSync(p) && fs.statSync(p).isFile() ? fs.readFileSync(p, 'utf8') : null); }
      return cache.get(rel);
    },
  };
  for (const f of files) {
    for (let d = path.posix.dirname(f); d !== '.' && !ctx.dirs.has(d); d = path.posix.dirname(d)) ctx.dirs.add(d);
    const b = path.posix.basename(f);
    if (!ctx.byBase.has(b)) ctx.byBase.set(b, []);
    ctx.byBase.get(b).push(f);
  }
  ctx.mods = readMods(ctx.read('reference/modlist.csv'));
  readSuite(ctx);
  for (const m of ctx.mods) m.own = m.ids.some((id) => ctx.suite.has(id) || id === 'faetouched_fixes');
  // What was once here: a path the page names may have been moved or deleted. A shallow clone knows less.
  ctx.gone = new Map();
  for (const l of (git(root, ['log', '--diff-filter=DR', '-M', '--name-status', '--format=']) || '').split('\n')) {
    const c = l.split('\t');
    if (/^[DR]/.test(c[0]) && !ctx.gone.has(c[1])) ctx.gone.set(c[1], c[2] || null);
  }
  ctx.pages = files.filter((f) => PAGES.some((re) => re.test(f)) && !NOT_PAGES.test(f)).map((f) => Object.assign(parsePage(f, ctx.read(f)), { history: HISTORY.test(f) }));
  if (issues) {
    ctx.issues = new Map(issues.map((i) => [i.number, { number: i.number, title: i.title, open: String(i.state).toLowerCase() === 'open', pr: Boolean(i.pull_request), body: i.body || '' }]));
    ctx.legacy = new Map([...ctx.issues.values()].flatMap((i) => { const m = /\[(B-\d+)\]/.exec(i.title); return m && !i.pr ? [[m[1], i.number]] : []; }));
    for (const i of ctx.issues.values()) if (i.open && !i.pr) ctx.pages.push(Object.assign(parsePage(`issue #${i.number}`, i.body), { issue: i }));
  }
  return ctx;
}

// REST, page by page: GitHub's `gh issue list` speaks GraphQL, which a cloud session may not use, and --paginate can stop early.
function fetchIssues(root) {
  const all = [];
  for (let page = 1; page <= 20; page++) {
    const r = spawnSync('gh', ['api', `repos/${REPO}/issues?state=all&per_page=100&page=${page}`], { cwd: root, encoding: 'utf8', maxBuffer: 1 << 28, timeout: 20000 });
    if (r.status !== 0) throw new Error((r.stderr || (r.error && r.error.message) || 'gh failed').trim().split('\n')[0]);
    const got = JSON.parse(r.stdout);
    all.push(...got);
    if (got.length < 100) return all;
  }
  return all;
}

// ---------------------------------------------------------------- small helpers

// A sentence that tells of the past may name what is gone.
const PAST = /\b(retired?|remov(?:ed|es)|delet(?:ed|es)|dropped|archived?|no longer|formerly|renamed|superseded?s?|replaced|replaces|gone|used to|set aside|legacy|became|moved|migrated|refactored|split|reworked|never made|not in git|git-ignored|stub|parked)\b/i;
// The sentence or table cell around a place in a line.
function around(text, at) {
  const cut = /[.;|](?=\s|$)|\s[—–-]\s/g;
  let from = 0, to = text.length, m;
  while ((m = cut.exec(text))) { if (m.index < at) from = m.index + 1; else { to = m.index; break; } }
  return text.slice(from, to);
}
// Only the words count: `tools/split.js` or a link into archive/ says nothing about when.
const wordsOnly = (text) => text.replace(/`[^`]*`|\]\([^)]*\)/g, (x) => ' '.repeat(x.length));
const isPast = (text, at) => PAST.test(around(wordsOnly(text), at));
// A sentence that tells someone to make a thing, or says that it isn't there, may name what isn't there.
const TO_MAKE = /\b(not there yet|do(?:es)? not exist|there is no|new file|a new|will|planned|proposed|untested|overrid\w*|create[sd]?|add|save|put|place|writes?|written|make|export|install(?:ed)?|optional)\b/i;
const NOT_HERE = /\b(do(?:es)? not exist|don't exist|there is no|no duplicate\w*|never|(?:is|are|currently) empty)\b/i;
const FOOTER = /\b(sources?|change ?log|history|shipped|evidence|provenance)\b/i;
const cap = (s, n = 200) => (s.length > n ? s.slice(0, n - 1) + '…' : s);
const NUMBERS = ['zero', 'one', 'two', 'three', 'four', 'five', 'six', 'seven', 'eight', 'nine', 'ten', 'eleven', 'twelve', 'thirteen', 'fourteen', 'fifteen', 'sixteen', 'seventeen', 'eighteen', 'nineteen', 'twenty'];
const asNumber = (s) => { const i = NUMBERS.indexOf(s.toLowerCase()); return i >= 0 ? i : /^\d+(\.\d+)*$/.test(s) ? s : null; };
// a tag in a heading is not in its anchor, but `<name>` inside a code span is text
const slug = (h) => h.trim().toLowerCase().replace(/(`+)(.*?)\1|<[^>]+>/g, (all, tick, code) => (tick ? code : '')).replace(/\[([^\]]*)\]\([^)]*\)/g, '$1').replace(/[^\p{L}\p{N}\s_-]/gu, '').replace(/\s/g, '-');
const plain = (s) => s.toLowerCase().replace(/[`*_"“”‘’']/g, '').replace(/\s+/g, ' ').trim();

function linkTarget(page, href) {
  const p = href.split('#')[0].split('?')[0];
  if (page.issue || /^[a-z][a-z0-9+.-]*:/i.test(href)) return null;
  if (!p) return page.rel;
  return path.posix.normalize(p.startsWith('/') ? 'knowledge' + p : path.posix.join(path.posix.dirname(page.rel), p));
}

// ---------------------------------------------------------------- rules: each returns findings { page, line, sure, quote, truth, mend }

const RULES = {};

RULES.path = (ctx) => {
  const out = [];
  const top = new Set(ctx.files.filter((f) => f.includes('/')).map((f) => f.split('/')[0]));
  const EXT = /\.(js|mjs|md|ps1|json|java|toml|csv|py|tsx?|bbmodel|casc|snbt|nbt|gradle|properties|yml|sh)$/;
  const BASE = /^[\w-]+(\.[\w-]+)*\.(js|mjs|ps1|md)$/;
  const wanted = [];
  const kept = new Set((ctx.read('.gitignore') || '').split(/\r?\n/).filter((l) => l.startsWith('!/')).map((l) => l.slice(2).replace(/\/+$/, '')));
  for (const page of ctx.pages) {
    if (page.history) continue;
    const mod = /^suite\/([^/]+)\//.exec(page.rel);
    for (const s of page.spans) {
      if (page.fm.status === 'draft' || page.fm.kind === 'proposal' || /\b(art|sounds?|textures?|assets) .*\b(needed|list|owed|to make|missing)|\b(needed|required|missing|owed) (art|sounds?|assets)|^art\b/i.test(s.head)) continue; // names files still to be made
      for (const raw of s.text.replace(/<[^>]*>/g, '*').split(/\s+/)) {
        const cited = raw.replace(/\\/g, '/').replace(/^(\.\/)+/, '').replace(/^["'(]+|["'),;:]+$/g, '').replace(/#.*$/, '').replace(/:\d+(-\d+)?$/, '');
        if (/^(https?:|[a-z]:\/|\/|~|\.\.\/|@|\$)/i.test(cited) || /[=%…:]|\.\.\./.test(cited)) continue;
        const parts = cited.split('/').filter(Boolean);
        const rooted = parts.length > 1 && top.has(parts[0]);
        if (!rooted && !(parts.length > 1 ? EXT.test(cited) : BASE.test(cited))) continue;
        if (!/^[\w.@<>{}*,+/#?-]+$/.test(cited)) continue;
        if (/^config\//.test(cited) || (rooted && kept.has(cited.replace(/\/+$/, '')))) continue; // written by the game at run time, or a folder .gitignore lets in
        if (exists(ctx, cited.replace(/\/+$/, ''), rooted, page.rel, mod && mod[1])) continue;
        wanted.push({ page, s, cited, rooted });
      }
    }
  }
  // What git ignores exists on the maintainer's PC only, so its absence here proves nothing.
  const probe = (t) => t.replace(/<[^>]*>|\*+/g, 'x').replace(/\{([^,}]*)[^}]*\}/g, '$1');
  const forms = (w) => [w.cited, `minecraft/${w.cited}`, `minecraft/kubejs/${w.cited}`].map(probe).flatMap((f) => [f, f.replace(/\/*$/, '/')]);
  const ignored = new Set((git(ctx.root, ['check-ignore', '--no-index', '--stdin'], [...new Set(wanted.flatMap(forms))].join('\n')) || '').split('\n'));
  for (const w of wanted) {
    const { page, s, cited } = w;
    if (forms(w).slice(0, w.rooted ? 2 : 6).some((f) => ignored.has(f)) || isPast(s.full, s.at)) continue;
    const clean = cited.replace(/\/+$/, '');
    const pattern = /[<*{?]/.test(clean);
    const like = pattern && new RegExp((w.rooted ? '^' : '(^|/)') + globRe(clean) + '(/|$)');
    if (/^suite\//.test(page.rel) && /^kubejs\//.test(clean)) continue; // a suite page speaks to any pack, and means that pack's folder
    const old = [...ctx.gone.keys()].find((g) => (pattern ? like.test(g) : g === clean || g.endsWith('/' + clean) || g.startsWith(clean + '/')));
    // Never here: a pattern or a "put it in ..." is then an instruction. Once here: only a sentence that rules it out may name it.
    const said = around(s.full, s.at);
    if (NOT_HERE.test(said) || (!old && (pattern || TO_MAKE.test(said)))) continue;
    const base = path.posix.basename(clean);
    const to = old && ctx.gone.get(old);
    const now = to && old === clean && ctx.set.has(to) ? [to] : to && old.startsWith(clean + '/') ? [path.posix.dirname(to) + '/'] : (ctx.byBase.get(base) || []).filter((f) => f !== page.rel).slice(0, 3);
    out.push({
      page, line: s.line, sure: Boolean(old) || w.rooted, quote: cited,
      truth: now.length ? `not there; ${to ? 'moved to' : 'a file of that name is'} ${now.join(' , ')}` : old ? 'was in the repository and is gone' : 'nothing in the repository has this name',
      mend: !now.length ? 'drop it, or name what took its place' : to ? `write ${now[0]}` : `name what took its place (is it ${now[0]}?)`,
    });
  }
  return out;
};

const globs = new Map();
function globRe(g) {
  if (!globs.has(g)) {
    let re = '';
    for (const part of g.replace(/<[^>]*>/g, '*').split(/(\*\*\/?|\*|\?|\{[^}]*\})/)) {
      if (part.startsWith('**')) re += '.*'; else if (part === '*') re += '[^/]*'; else if (part === '?') re += '[^/]';
      else if (part.startsWith('{')) re += '(?:' + part.slice(1, -1).split(',').map((x) => esc(x.trim()).replace(/\\\*/g, '[^/]*')).join('|') + ')';
      else re += esc(part);
    }
    globs.set(g, re);
  }
  return globs.get(g);
}

function exists(ctx, cited, rooted, from, mod) {
  if (ctx.set.has(cited) || ctx.dirs.has(cited)) return true;
  const here = path.posix.dirname(from);
  if (/[<*{?]/.test(cited)) {
    const re = new RegExp((rooted ? '^' : '(^|/)') + globRe(cited) + '(/|$)');
    if (ctx.files.some((f) => re.test(f))) return true;
    return rooted && mod ? ctx.files.some((f) => new RegExp('(^|/)' + globRe(cited) + '(/|$)').test(f)) : false;
  }
  // Pages shorten paths: from their own folder, their mod's folder, or any tail of the full path.
  for (const b of [here, mod && `suite/${mod}`, 'knowledge', 'minecraft', 'minecraft/kubejs']) if (b && (ctx.set.has(`${b}/${cited}`) || ctx.dirs.has(`${b}/${cited}`))) return true;
  const base = path.posix.basename(cited);
  if ((ctx.byBase.get(base) || []).some((f) => f === cited || f.endsWith('/' + cited)) && !(rooted && /^(knowledge|tools|suite)\//.test(cited))) return true;
  return !rooted && [...ctx.dirs].some((d) => d.endsWith('/' + cited));
}

// The text of a tool and of the tools it loads or starts, so an option it hands on counts as known.
function toolText(ctx, rel, seen = new Set()) {
  if (seen.has(rel)) return '';
  seen.add(rel);
  const text = ctx.read(rel) || '';
  let all = text;
  for (const m of text.matchAll(/require\(\s*['"]\.\/([\w./-]+)['"]\s*\)|['"](?:tools\/)?([\w-]+\.m?js)['"]/g)) {
    const f = 'tools/' + (m[1] || m[2]).replace(/(\.m?js)?$/, (e) => e || '.js');
    if (ctx.set.has(f)) all += '\n' + toolText(ctx, f, seen);
  }
  return all;
}

RULES.command = (ctx) => {
  const out = [];
  const texts = new Map();
  const text = (rel) => { if (!texts.has(rel)) texts.set(rel, toolText(ctx, rel)); return texts.get(rel); };
  const scripts = new Set();
  for (const f of ctx.files.filter((x) => /(^|\/)package\.json$/.test(x))) { try { for (const k of Object.keys(JSON.parse(ctx.read(f)).scripts || {})) scripts.add(k); } catch { /* not ours to judge here */ } }
  for (const page of ctx.pages) {
    if (page.history) continue;
    for (const c of page.commands) {
      const past = () => isPast(page.lines[c.line - 1], Math.max(0, page.lines[c.line - 1].indexOf(c.text)));
      for (const m of c.text.matchAll(/(?:^|[\s;&(])(?:node\s+)?(?:\.[\\/]|\.\.\/)?(tools[\\/][\w-]+\.(?:m?js|ps1))((?:\s+[^\s;&|]+)*)/g)) {
        const rel = m[1].replace(/\\/g, '/');
        if (!ctx.set.has(rel)) continue; // the path rule's
        const src = text(rel);
        const args = m[2].split(/\s+--(?=\s|$)/)[0].trim().split(/\s+/).filter(Boolean);
        const ps = rel.endsWith('.ps1');
        for (const a of args) {
          const flag = (ps ? /^[`[(]*(-[A-Z][A-Za-z]+)/ : /^[`[(]*(--[a-z][\w-]*)/).exec(a);
          if (!flag) continue;
          const known = ps ? new RegExp(`\\$${flag[1].slice(1)}\\b`, 'i').test(src) : src.includes(flag[1]);
          if (!known && !past()) out.push({ page, line: c.line, sure: true, quote: `${rel} ${flag[1]}`, truth: `${rel} has no option ${flag[1]}`, mend: `see \`${rel}\`'s own usage text and write the option it has` });
        }
        // A first word is judged only for a tool whose usage text lists words of its own.
        const words = new Set([...(ctx.read(rel) || '').matchAll(new RegExp(`${esc(path.posix.basename(rel))} ([a-z][a-z-]+)\\b`, 'g'))].map((x) => x[1]));
        const w = args[0] && /^[a-z][a-z-]+$/.test(args[0]) ? args[0] : null;
        if (w && words.size > 1 && !words.has(w) && !new RegExp(`['"\`]${esc(w)}['"\`]|\\b${esc(w)}:`).test(src) && !past()) {
          out.push({ page, line: c.line, sure: true, quote: `${rel} ${w}`, truth: `${rel} knows no "${w}"; it knows ${[...words].slice(0, 12).join(', ')}`, mend: 'write the word it has now' });
        }
      }
      for (const m of c.text.matchAll(/\bnpm (?:--prefix \S+ )?run ([\w:-]+)/g)) {
        if (scripts.size && !scripts.has(m[1]) && !past()) out.push({ page, line: c.line, sure: true, quote: `npm run ${m[1]}`, truth: `no package.json has the script "${m[1]}"`, mend: `use one of ${[...scripts].join(', ')}` });
      }
    }
  }
  return out;
};

RULES.game = (ctx) => {
  const raw = ctx.read('visualizer/commands.json');
  if (!raw) return [];
  const src = JSON.parse(raw.replace(/^\uFEFF/, ''));
  const words = new Map(Object.keys(src.roots).map((r) => [r, new Set()]));
  for (const c of src.groups.flatMap((g) => g.commands)) {
    const r = /^\/([a-z0-9_]+)/.exec(c.cmd);
    if (r && words.has(r[1])) for (const w of [...(c.cmd.match(/[A-Za-z_][\w-]*/g) || []), ...(c.also || [])]) words.get(r[1]).add(w);
  }
  const out = [];
  for (const page of ctx.pages) {
    if (page.history) continue;
    for (const s of page.spans) {
      const m = /^\/([a-z0-9_]+)(?:\s+([a-z][a-z_]*)(?=\s|$|[|/]))?/.exec(s.text);
      if (!m || isPast(s.full, s.at)) continue;
      const alias = src.aliases && src.aliases[m[1]];
      if (alias) out.push({ page, line: s.line, sure: true, quote: s.text, truth: `/${m[1]} is the old name of /${alias}`, mend: `write /${alias}` });
      else if (words.has(m[1]) && m[2] && !words.get(m[1]).has(m[2]) && !takesFree(src, m[1])) out.push({ page, line: s.line, sure: true, quote: s.text, truth: `/${m[1]} has no "${m[2]}" (COMMANDS.md)`, mend: 'write the command as COMMANDS.md has it, or drop it' });
    }
  }
  return out;
};
const takesFree = (src, root) => src.groups.flatMap((g) => g.commands).some((c) => new RegExp(`^/${root} [<\\[]`).test(c.cmd));

RULES.section = (ctx) => {
  const out = [];
  const known = new Map();
  const headings = (rel) => {
    if (!known.has(rel)) {
      const text = ctx.read(rel) || '';
      const seen = new Map();
      const slugs = new Set([...text.matchAll(/<a (?:id|name)="([^"]+)"/g)].map((m) => m[1]));
      let fence = false;
      for (const l of text.split(/\r?\n/)) {
        if (/^\s*(```|~~~)/.test(l)) fence = !fence;
        const h = !fence && /^#{1,6}\s+(.+?)\s*#*$/.exec(l);
        if (!h) continue;
        const s = slug(h[1]);
        slugs.add(seen.has(s) ? `${s}-${seen.get(s)}` : s);
        seen.set(s, (seen.get(s) || 0) + 1);
      }
      known.set(rel, { slugs, text: plain(text) });
    }
    return known.get(rel);
  };
  // Pages get split: the heading may stand in another page of the same folder, with or without its version mark.
  const bare = (s) => s.replace(/-0\d{1,3}$/, '');
  const moved = (rel, anchor) => {
    const dir = path.posix.dirname(rel) + '/';
    const hit = ctx.files.filter((f) => f.startsWith(dir) && f.endsWith('.md')).flatMap((f) => [...headings(f).slugs].filter((s) => bare(s) === bare(anchor)).map((s) => `${f}#${s}`));
    return hit.length ? `the heading stands in ${hit.slice(0, 2).join(' , ')}` : null;
  };
  for (const page of ctx.pages) {
    for (const l of page.prose) {
      for (const m of l.text.replace(/`[^`]*`/g, (x) => ' '.repeat(x.length)).matchAll(/\[[^\]]*\]\(([^)\s]+)\)(?:,?\s+(?:section\s+)?["“]([^"”]{3,80})["”])?/g)) {
        const rel = linkTarget(page, m[1]);
        if (!rel || !rel.endsWith('.md') || !ctx.set.has(rel)) continue;
        const h = headings(rel);
        const anchor = m[1].includes('#') ? decodeURIComponent(m[1].split('#')[1]) : null;
        if (anchor && !/^L\d+(-L\d+)?$/.test(anchor) && !h.slugs.has(anchor.toLowerCase())) out.push({ page, line: l.line, sure: true, quote: m[1], truth: `${rel} has no heading for #${anchor}`, mend: moved(rel, anchor) || `point it at one of the page's headings: ${closest(anchor, [...h.slugs]).join(', ')}` });
        if (m[2] && !h.text.includes(plain(m[2]))) out.push({ page, line: l.line, sure: false, quote: `${m[1]}, "${m[2]}"`, truth: `${rel} holds no "${m[2]}"`, mend: 'name the section as the page has it now' });
      }
    }
  }
  return out;
};
const closest = (want, have) => { const w = new Set(want.split('-')); return have.map((h) => [h.split('-').filter((x) => w.has(x)).length, h]).sort((a, b) => b[0] - a[0]).slice(0, 3).map((x) => x[1]); };

// "since 0.5.0", ">= 0.21", "0.5.0+", "fixed in 1.0.20": a version of the past or a bound, not a claim about now.
const BOUND = /(?:>=|<=|≥|≤|>|<|~|\b(?:since|from|before|until|till|after|above|below|at least|older than|newer than|\w+ed in|starting in|against|requires?|required by|needs?|up to|by|than|was|to|pre)\b)[\s`*(]*$/i;
RULES.version = (ctx) => {
  const out = [];
  const names = new Map();
  const pins = ctx.files.filter((f) => /^fixes\/src\/.*\.java$/.test(f)).map((f) => ctx.read(f)).join('\n');
  const pinned = (v) => pins.includes(`"${v}`);
  const add = (key, m) => { if (key.length > 2 && !names.has(key)) names.set(key, m); };
  for (const m of ctx.suite.values()) for (const k of [m.name, m.id]) add(k, { ...m, suite: true });
  // Another mod's id is often a plain word ("highlight"), so only its written name counts.
  for (const m of ctx.mods.filter((x) => x.enabled && x.version && !x.own)) for (const k of [m.name, ...(ALSO[m.ids[0]] || [])]) add(k, m);
  if (!names.size) return out;
  const re = new RegExp('(?<![\\w/.-])(' + [...names.keys()].sort((a, b) => b.length - a.length).map(esc).join('|') + ')(?![\\w/-])([`*\\])]{0,4}(?:\\([^()|]{0,60}\\))?[`*\\s(,|]{1,8}(?:`[a-z_]+`[\\s,|]+)?(?:version )?[`v]{0,2})(\\d+\\.\\d+(?:\\.\\d+)*)(?!\\.?\\d)([`+.x*]*)', 'g');
  for (const page of ctx.pages) {
    if (page.history) continue;
    for (const l of page.prose) {
      for (const m of l.text.matchAll(re)) {
        const mod = names.get(m[1]);
        const at = m.index + m[0].length;
        const says = m[3];
        if (FOOTER.test(l.head) || l.text.includes(mod.version)) continue; // what was read that day, or the line has today's too
        if (/^\s*(?:vs\b|%|m?s\b|[KMG]B\b|px\b|x\b)/.test(l.text.slice(at))) continue; // a measurement
        if (/^fixes\//.test(page.rel) && pinned(says)) continue; // the version a fix is written for
        if (sameVersion(says, mod.version) || /\+|x/.test(m[4]) || BOUND.test(l.text.slice(0, m.index)) || BOUND.test(l.text.slice(0, at - m[4].length - says.length))) continue;
        if (/^[\w.`-]*\s*(?:and (?:later|up|newer|older)|or (?:later|newer)|to\b|onwards?)/i.test(l.text.slice(at))) continue;
        if (says === '1.21.1' || says === '1.21' || (says.split('.').length < 3 && says.split('.').length < mod.version.split(/[-+]/)[0].split('.').length && !mod.suite)) continue;
        // The mod's name and version alone in a cell, a bracket or a "version X" say what is current.
        const states = /version [`v]*$/i.test(m[2]) || (/[|(]/.test(m[2]) && /^[`*)\s]*(?:[|,)]|$)/.test(m[4] + l.text.slice(at))) || l.line <= page.bodyFrom || /^#/.test(l.text);
        const ahead = mod.suite && newer(says, mod.version);
        const past = isPast(l.text, m.index) || /\b(?:19|20)\d\d-\d\d-\d\d\b|\b(?:checked|audit\w*|verified|confirmed|measured|tested|reconciled)\b/i.test(around(l.text, m.index));
        // In the suite's own docs, and in the short form "0.21", an older version says since when.
        const since = mod.suite && (says.split('.').length < 3 || (/^suite\//.test(page.rel) && !/version [`v]*$/i.test(m[2])));
        if ((past || since) && !ahead) continue;
        out.push({ page, line: l.line, sure: Boolean(states || ahead), quote: m[0].trim(), truth: `${mod.name} is ${mod.version} (${mod.suite ? `suite/${mod.id}/gradle.properties` : 'reference/modlist.csv'})`, mend: page.issue ? 'look whether what the issue asks for has shipped: close it then, or say what is left' : `write ${mod.version}, or no version at all when the sentence doesn't need one` });
      }
    }
  }
  return out;
};
// Names a page uses for a mod whose own name is longer.
const ALSO = { ldlib2: ['LDLib2'], geckolib: ['GeckoLib'], mbd2: ['Multiblocked2', 'MBD2'], c2me: ['C2ME'], biomeswevegone: ["BWG"], dynamictrees: ['Dynamic Trees'], iris: ['Iris'] };
const sameVersion = (says, has) => has === says || has.split(/[-+_ ]/).some((p) => { const v = p.replace(/^v/i, ''); return v === says || v.startsWith(says + '.') || says.startsWith(v + '.') && v.split('.').length > 2; });
const newer = (a, b) => { const x = a.split('.').map(Number), y = b.split('.').map(Number); for (let i = 0; i < 3; i++) if ((x[i] || 0) !== (y[i] || 0)) return (x[i] || 0) > (y[i] || 0); return false; };

RULES.fact = (ctx) => {
  const out = [];
  for (const f of FACTS) {
    let right = f.read(ctx);
    if (right === null || right === undefined) { ctx.notes.push(`fact "${f.id}" could not be read from ${f.owner}, so it was not checked`); continue; }
    right = [].concat(right).map(String);
    for (const page of ctx.pages) {
      if (page.history) continue;
      const lines = page.prose.concat(page.commands.filter((c) => !page.prose.some((p) => p.line === c.line)).map((c) => ({ line: c.line, text: page.lines[c.line - 1] })));
      for (const l of lines) {
        for (const re of f.says) {
          re.lastIndex = 0;
          for (const m of l.text.matchAll(re)) {
            const v = asNumber(m.groups.v);
            if (v === null || Number(v) < 3 || right.some((r) => (f.same ? f.same(String(v), r) : String(v) === r))) continue;
            const before = l.text.slice(0, m.index + m[0].indexOf(m.groups.v));
            const rough = f.near && (/(?:~|\babout |\baround |\broughly )$/i.test(before) || /^\+/.test(m[0].slice(m[0].indexOf(m.groups.v) + m.groups.v.length)));
            if (rough && right.some((r) => Math.abs(v - r) / r <= f.near)) continue;
            if (/\d{4}-\d\d-\d\d/.test(/\/lessons\//.test(page.rel) ? l.text : around(l.text, m.index))) continue; // a dated number was right that day
            if (!out.some((o) => o.page === page && o.line === l.line && o.fact === f.id)) out.push({ page, line: l.line, sure: f.sure !== false, fact: f.id, quote: m[0], truth: `${f.id}: ${f.means ? f.means(right) : right.join(' or ')} (${f.owner})`, mend: `write ${right.join(' or ')}, or leave the number out and link its owner` });
          }
        }
      }
    }
  }
  return out;
};

RULES.list = (ctx) => {
  const out = [];
  const mods = [...ctx.suite.values()].filter((m) => m.installed);
  if (mods.length < 6) return out;
  for (const page of ctx.pages) {
    if (page.history || page.issue || FOOTER.test(page.fm.title || '')) continue;
    for (const l of page.prose) {
      const has = mods.filter((m) => new RegExp(`(?<![\\w/:.-])(${esc(m.name)}|${esc(m.id)})(?![\\w/:-]|\\.\\w)`).test(l.text));
      if (has.length < 6 || has.length === mods.length || isPast(l.text, 0)) continue;
      const not = mods.filter((m) => !has.includes(m)).map((m) => m.name);
      out.push({ page, line: l.line, sure: false, quote: cap(has.map((m) => m.name).join(', ')), truth: `${mods.length} mods of the suite are installed; the line leaves out ${not.join(', ')}`, mend: 'add them, or link suite/README.md instead of listing' });
    }
  }
  return out;
};

RULES.default = (ctx) => {
  const out = [];
  for (const mod of [...ctx.suite.keys(), 'fixes']) {
    const src = mod === 'fixes' ? 'fixes/src/main/' : `suite/${mod}/src/main/`;
    const docs = mod === 'fixes' ? 'fixes/' : `suite/${mod}/`;
    const has = new Map();
    for (const f of ctx.files.filter((x) => x.startsWith(src) && x.endsWith('.java'))) {
      const text = ctx.read(f);
      const constant = (v) => { const m = new RegExp(`static final \\w+ ${esc(v)} = ([^;]+);`).exec(text); return m ? m[1].trim() : v; };
      for (const m of text.matchAll(/\.define(InRange|Enum)?\(\s*"(\w+)",\s*([^,()]+?)\s*(?=[,)])(?:,\s*(-?[\d._]+),\s*(-?[\d._]+)\s*\))?/g)) {
        const v = literal(/^[A-Z_]+$/.test(m[3]) ? constant(m[3]) : m[3]);
        if (v === null) continue; // read from a record or a list: not judged
        if (!has.has(m[2])) has.set(m[2], []);
        has.get(m[2]).push({ value: v, file: f });
      }
    }
    if (!has.size) continue;
    for (const page of ctx.pages.filter((p) => p.rel.startsWith(docs))) {
      for (const l of page.prose) {
        for (const m of l.text.matchAll(/`(\w+)`[^`|;.]{0,40}?(?:\b(on|off) by default\b|\bdefaults?(?: is| to|:)? (`?)("?-?[\w.-]+"?)`?)/g)) {
          const defs = has.get(m[1]);
          const v = !defs ? null : m[2] ? String(m[2] === 'on') : literal(m[4].replace(/\.$/, ''));
          if (v === null || (typeof v === 'string' && !m[2] && !m[3] && !/^(true|false)$/.test(v))) continue; // a word that isn't marked as a value
          ctx.compared = (ctx.compared || 0) + 1;
          if (defs.some((d) => String(d.value).toLowerCase() === String(v).toLowerCase())) continue;
          out.push({ page, line: l.line, sure: true, quote: m[0], truth: `the code's default for ${m[1]} is ${defs.map((d) => d.value).join(' or ')} (${defs[0].file})`, mend: `write ${defs[0].value}` });
        }
      }
    }
  }
  return out;
};
function literal(s) {
  const t = s.trim();
  if (/^-?[\d_]+(\.\d+)?[fFdDlL]?$/.test(t)) return Number(t.replace(/_|[fFdDlL]$/g, ''));
  if (/^".*"$/.test(t)) return t.slice(1, -1);
  if (t === 'true' || t === 'false') return t;
  const e = /^[A-Z]\w*\.([A-Z_]+)$/.exec(t);
  return e ? e[1].toLowerCase() : /^[a-z_]+$/.test(t) && !/^(the|a|an|is|for|and|to|of|none|off|on)$/.test(t) ? t : null;
}

RULES.issue = (ctx) => {
  if (!ctx.issues) return [];
  const out = [];
  const top = Math.max(0, ...ctx.issues.keys());
  const OPEN = /\b(in build|in progress|being built|still open|open issue|tracked (?:in|by)|to be built|not (?:yet )?(?:built|merged|done)|upcoming|planned|waits? (?:for|on)|waiting (?:for|on)|unmerged|until .{0,20}(?:lands|merges|is merged)|once .{0,20}(?:lands|merges|is merged))\b/i;
  const WAITS = /\b(waits? (?:for|on)|waiting (?:for|on)|blocked by|after|depends on|needs)\s*:?\s*$/i;
  const LINK = /https:\/\/github\.com\/acemagex\/faetouched\/(?:issues|pull)\/(\d+)/gi;
  for (const page of ctx.pages) {
    if (page.history) continue;
    for (const l of page.prose) {
      const seen = new Set();
      const refs = [...l.text.matchAll(LINK)].map((m) => ({ n: Number(m[1]), at: m.index, text: '#' + m[1] }));
      for (const m of l.text.matchAll(/\bB-(\d{3})\b/g)) if (ctx.legacy.has(m[0])) refs.push({ n: ctx.legacy.get(m[0]), at: m.index, text: m[0] });
      if (page.issue || /\bpull requests? \d+/i.test(l.text)) for (const m of l.text.matchAll(/(?:(?<![\w#&])#|\b(?:issue|pull request) )(\d+)\b/gi)) refs.push({ n: Number(m[1]), at: m.index, text: m[0] });
      for (const r of refs) {
        if (seen.has(r.n) || (page.issue && r.n === page.issue.number)) continue;
        seen.add(r.n);
        const i = ctx.issues.get(r.n);
        if (!i) { if (r.n > 0 && r.n <= top + 400) out.push({ page, line: l.line, sure: r.n > top, quote: r.text, truth: `there is no issue or pull request ${r.n} here`, mend: 'name the right one' }); continue; }
        const piece = around(l.text, r.at);
        if (/\d{4}-\d\d-\d\d/.test(piece)) continue; // a dated note names the issue it came from
        const before = l.text.slice(0, r.at).replace(/\[[^\]]*\]?\(?$|\[$/, '');
        if (!i.open && WAITS.test(before)) out.push({ page, line: l.line, sure: false, quote: cap(piece.trim(), 140), truth: `#${r.n} "${i.title}" is closed`, mend: 'say what it waits for now, or that the way is clear' });
        else if (!i.open && OPEN.test(l.text.slice(Math.max(0, r.at - 60), r.at + r.text.length + 60).replace(LINK, '')) && !/found by|audit|see\b/i.test(before.slice(-30))) out.push({ page, line: l.line, sure: false, quote: cap(piece.trim(), 140), truth: `#${r.n} "${i.title}" is closed`, mend: 'say what is so now, in the present tense' });
      }
    }
  }
  return out;
};

RULES.planned = (ctx) => {
  const out = [];
  const SAYS = /\b(planned|upcoming|unbuilt|not (?:yet )?(?:built|made|written)|to be (?:built|made|written)|does(?:n't| not) exist yet|future)\b/gi;
  const mods = [...ctx.suite.values()].filter((m) => m.installed);
  for (const page of ctx.pages) {
    if (page.history || page.issue) continue;
    for (const l of page.prose) {
      for (const m of l.text.matchAll(SAYS)) {
        const cell = around(l.text, m.index);
        const after = l.text.slice(m.index + m[0].length);
        // "planned Haft and Helm", "Haft and Helm (Planned ...", "Haft and Helm is not built"
        for (const mod of mods) {
          const name = `(?:\\[?[\`*]*(?:${esc(mod.name)}|\`${esc(mod.id)}\`)[\`*]*)`;
          const hit = new RegExp(`^[\\s*]*(?:mods? )?\\(?${name}(?! (?!mod\\b|is\\b|and\\b|or\\b|as\\b|for\\b|in\\b)[a-z])`).test(after) || new RegExp(`${name}(?:\\]\\([^)]*\\))?(?: \\(\`?\\w+\`?\\))?[\\s*]*(?:\\(|is |:\\*{0,2} )[^.|]{0,12}$`, 'i').test(l.text.slice(0, m.index));
          if (hit) out.push({ page, line: l.line, sure: false, quote: cap(cell.trim(), 140), truth: `${mod.name} is built and installed (${mod.version}, suite/${mod.id}/)`, mend: 'say what is built and what is left' });
        }
        // "upcoming `vision/`": the thing right after the word exists
        const next = /^\s*\(?`([\w./-]+\/[\w./-]*|[\w-]+\.(?:js|md|ps1|json))`/.exec(after);
        if (next && exists(ctx, next[1].replace(/\/$/, ''), false, page.rel, null)) out.push({ page, line: l.line, sure: false, quote: cap(cell.trim(), 140), truth: `${next[1]} exists`, mend: 'drop the word, and write the sentence for today' });
      }
    }
  }
  return out;
};

RULES.status = (ctx) => {
  const out = [];
  const byRel = new Map(ctx.pages.map((p) => [p.rel, p]));
  for (const page of ctx.pages) {
    let head = null;
    page.prose.forEach((l, i) => {
      if (!/^\s*\|/.test(l.text)) { head = null; return; }
      const cells = l.text.replace(/\\\|/g, '\u0001').split('|').slice(1, -1).map((c) => c.trim());
      if (!head) { head = cells.map((c) => c.toLowerCase()); return; }
      if (cells.every((c) => /^:?-+:?$/.test(c))) return;
      const link = /\]\(([^)#\s]+\.md)/.exec(cells[0] || '');
      const target = link && byRel.get(linkTarget(page, link[1]));
      if (!target) return;
      for (const key of ['status', 'kind']) {
        const at = head.indexOf(key);
        const says = at >= 0 && cells[at] ? cells[at].replace(/[`*]/g, '').toLowerCase() : null;
        const has = target.fm[key];
        if (says && has && /^[a-z]+$/.test(says) && says !== has) out.push({ page, line: l.line, sure: true, quote: `${link[1]}: ${key} ${says}`, truth: `the page itself says ${key}: ${has}`, mend: `write ${has}, or change the page` });
      }
    });
  }
  return out;
};

RULES.decision = (ctx) => {
  const out = [];
  const live = new Set(ctx.files.map((f) => /^knowledge\/decisions\/(\d{4})-/.exec(f)).filter(Boolean).map((m) => m[1]));
  const old = new Map(ctx.files.map((f) => /^knowledge\/archive\/decisions\/((\d{4})-.+)$/.exec(f)).filter(Boolean).map((m) => [m[2], m[0]]));
  if (!live.size) return out;
  for (const page of ctx.pages) {
    if (page.history) continue;
    for (const l of page.prose) {
      for (const m of l.text.matchAll(/\b(?:ADRs?|[Dd]ecisions?) `?\[?(\d{4})\b/g)) {
        if (live.has(m[1]) || /archive\/decisions/.test(l.text.slice(m.index, m.index + 120)) || isPast(l.text, m.index)) continue;
        out.push({ page, line: l.line, sure: true, quote: m[0], truth: old.has(m[1]) ? `decision ${m[1]} was replaced (${old.get(m[1])})` : `there is no decision ${m[1]}`, mend: 'name the decision that holds now' });
      }
    }
  }
  return out;
};

const SELF = /^tools\/(test-)?stale-pages/; // names the lost names itself
RULES.name = (ctx) => {
  const out = [];
  const java = ctx.files.filter((f) => /^(suite|fixes)\/.*\.java$/.test(f));
  if (!java.length) return out;
  const fqn = new Set(), words = new Set();
  const others = new RegExp('\\b(' + ['Minecraft', 'NeoForge', 'vanilla', 'Rhino', 'game\'s', 'MBD2', 'LDLib2', ...ctx.mods.filter((m) => !m.own && m.name.length > 3).map((m) => esc(m.name))].join('|') + ')\\b');
  for (const f of java) {
    const m = /\/java\/(.+)\.java$/.exec(f);
    if (m) { const n = m[1].replace(/\//g, '.'); fqn.add(n); for (let p = n; p.includes('.'); p = p.slice(0, p.lastIndexOf('.'))) fqn.add(p); }
  }
  for (const f of ctx.files.filter((x) => /^(suite|fixes|tools|minecraft\/kubejs|mbd2|prototypes)\/.*\.(java|js|ts|json|toml|gradle|properties)$/.test(x) && !SELF.test(x))) for (const w of (ctx.read(f) || '').match(/[A-Za-z_]\w{3,}/g) || []) words.add(w);
  const classes = [...new Set(java.map((f) => path.posix.basename(f, '.java')))].map((n) => ({ n, parts: n.match(/[A-Z][a-z0-9]+/g) || [] }));
  const alike = (name) => {
    const parts = name.match(/[A-Z][a-z0-9]+/g);
    const near = classes.filter((c) => c.parts[0] === parts[0] && c.parts[c.parts.length - 1] === parts[parts.length - 1]).slice(0, 3).map((c) => c.n);
    return near.length ? ` (perhaps ${near.join(', ')})` : '';
  };
  for (const page of ctx.pages) {
    if (page.history || !/^(suite|knowledge\/technical\/suite-bridges)\//.test(page.rel)) continue;
    for (const s of page.spans) {
      if (isPast(s.full, s.at)) continue;
      const full = /^(dev\.acemagex\.[\w.]+)/.exec(s.text);
      if (full) {
        let n = full[1].replace(/\.$/, '');
        while (n.split('.').length > 3 && !fqn.has(n) && fqn.has(n.slice(0, n.lastIndexOf('.'))) && (ctx.read(java.find((f) => f.endsWith('/' + n.slice(0, n.lastIndexOf('.')).replace(/\./g, '/') + '.java')) || '') || '').includes(n.slice(n.lastIndexOf('.') + 1))) n = n.slice(0, n.lastIndexOf('.'));
        if (!fqn.has(n)) out.push({ page, line: s.line, sure: true, quote: full[1], truth: 'no source file has this class or package', mend: 'write the name the code has now' });
        continue;
      }
      const one = /^([A-Z][a-z0-9]+(?:[A-Z][a-z0-9]+)+)(?:\.(\w+))?(?:\(.*\))?$/.exec(s.text);
      const ours = one && /Tests?$/.test(one[1]); // no other code's tests are named here
      if (one && !words.has(one[1]) && (ours || !(others.test(around(s.full, s.at)) || /(Exception|Error|Event|Mixin\w*)$|^Mixin/.test(one[1])))) out.push({ page, line: s.line, sure: ours, quote: s.text, truth: `"${one[1]}" is in no source file of the suite, the fixes, the tools or the pack's scripts`, mend: `write the name the code has now${alike(one[1])}; leave it when it is another mod's or the game's` });
    }
  }
  return out;
};

RULES.id = (ctx) => {
  const out = [];
  const own = new Set([...ctx.suite.keys(), 'faetouched']);
  const seen = new Set();
  const FULL = new RegExp(`\\b(${[...own].map(esc).join('|')}):([a-z0-9_./-]+)`, 'g');
  for (const f of ctx.files) {
    const d = /\/(?:data|assets)\/([a-z0-9_]+)\/(.+)\.[a-z0-9]+$/.exec(f);
    if (d && own.has(d[1])) { const parts = d[2].split('/'); for (let i = 1; i <= parts.length; i++) seen.add(`${d[1]}:${parts.slice(-i).join('/')}`); }
    if (!/^(suite|fixes|minecraft\/kubejs|minecraft\/config|mbd2|tools|reference\/dumps|visualizer\/src)\/.*\.(java|js|mjs|ts|tsx|json|toml|txt|properties|snbt)$/.test(f) || SELF.test(f)) continue;
    const text = ctx.read(f) || '';
    for (const m of text.matchAll(FULL)) seen.add(`${m[1]}:${m[2].replace(/[./-]+$/, '')}`);
    const mod = /^suite\/([^/]+)\/src\//.exec(f);
    if (mod && f.endsWith('.java')) for (const m of text.matchAll(/"([a-z0-9_./-]+)"/g)) seen.add(`${mod[1]}:${m[1]}`);
    const schema = /^suite\/([^/]+)\/schemas\//.exec(f); // "^(cantrip:)?(cast|hit|died)$"
    if (schema) for (const m of text.matchAll(/\(((?:[a-z0-9_]+\|)+[a-z0-9_]+)\)/g)) for (const w of m[1].split('|')) seen.add(`${schema[1]}:${w}`);
  }
  for (const page of ctx.pages) {
    if (page.history) continue;
    for (const s of page.spans) {
      const m = /^#?(([a-z0-9_]+):([a-z0-9_./-]+))$/.exec(s.text);
      if (!m || m[1].includes('..') || !own.has(m[2]) || seen.has(m[1]) || seen.has(m[1].replace(/\/$/, '')) || isPast(s.full, s.at)) continue;
      if (/^(suite|fixes)\//.test(page.rel) && m[2] === 'faetouched') continue; // check-knowledge-v2's
      if (/\b(planned|upcoming|example|will|would|could|might|suggest\w*|propos\w*|placeholder|design)\b/i.test(around(s.full, s.at)) || page.fm.kind === 'proposal' || page.fm.status === 'draft') continue;
      out.push({ page, line: s.line, sure: false, quote: s.text, truth: 'no data file, script, class or dump has this ID', mend: 'write the ID that is defined, or say that it is planned' });
    }
  }
  return out;
};

RULES.off = (ctx) => {
  const out = [];
  const off = ctx.mods.filter((m) => !m.enabled && m.name.length > 4);
  if (!off.length) return out;
  const OK = /\b(disabled?|off|not installed|isn't installed|without|if (?:ever )?(?:enabled|installed)|switched|uninstalled|candidates?|rejected|re-?enabled?|instead of|once had|out of the pack|incompatible|crash\w*|conflicts?|not in the pack|no longer)\b/i;
  for (const page of ctx.pages) {
    if (page.history || page.issue || /\/(candidates|roster-and-spawns)\.md$/.test(page.rel)) continue;
    const pageSays = OK.test(`${page.fm.summary || ''} ${page.fm.title || ''}`);
    for (const l of page.prose) {
      for (const mod of off) {
        const m = new RegExp(`(?<![\\w-])(${[mod.name, ...mod.ids.map((i) => i + '(?=:)')].map((x, i) => (i ? x : esc(x))).join('|')})(?![\\w-])`).exec(l.text);
        if (!m || pageSays || OK.test(l.text) || PAST.test(l.text)) continue;
        if (!mod.name.includes(' ') && !/[`*\]|][^\w]*$/.test(l.text.slice(0, m.index)) && !/^:/.test(l.text.slice(m.index + m[0].length))) continue;
        out.push({ page, line: l.line, sure: false, quote: cap(around(l.text, m.index).trim(), 140), truth: `${mod.name} is switched off (reference/modlist.csv)`, mend: 'say that it is off, or drop it' });
      }
    }
  }
  return out;
};

// ---------------------------------------------------------------- the same thing told twice

// Sentences long enough to be a statement of their own, as words; code and links count by their text.
function sentences(ctx) {
  const out = [];
  for (const page of ctx.pages) {
    if (page.history || page.issue || page.rel === 'knowledge/reserve.md' || /^\.claude\//.test(page.rel)) continue;
    for (const l of page.prose) {
      if (l.line <= page.bodyFrom || /^#|^\s*>/.test(l.text)) continue;
      const cells = /^\s*\|/.test(l.text) ? l.text.split(/(?<!\\)\|/) : [l.text];
      for (const cell of cells) for (const s of cell.replace(/!?\[([^\]]*)\]\([^)]*\)/g, '$1').split(/(?<=[.!?:;])\s+(?=[A-Z`*"])/)) {
        const words = s.toLowerCase().match(/[a-z0-9_./#:-]*[a-z0-9_]/g) || [];
        if (words.length >= 12) out.push({ page, line: l.line, text: s.replace(/^[\s*|-]+/, '').trim(), words });
      }
    }
  }
  return out;
}

function twins(ctx) {
  if (ctx.twins) return ctx.twins;
  const all = sentences(ctx);
  const grams = new Map();
  all.forEach((s, i) => {
    s.grams = new Set();
    for (let k = 0; k + 4 <= s.words.length; k++) s.grams.add(s.words.slice(k, k + 4).map((w) => (/\d/.test(w) ? '#' : w)).join(' '));
    for (const g of s.grams) { if (!grams.has(g)) grams.set(g, []); grams.get(g).push(i); }
  });
  const shared = new Map();
  for (const at of grams.values()) {
    if (at.length < 2 || at.length > 25) continue;
    for (let a = 0; a < at.length; a++) for (let b = a + 1; b < at.length; b++) if (all[at[a]].page !== all[at[b]].page) { const k = at[a] * 1e6 + at[b]; shared.set(k, (shared.get(k) || 0) + 1); }
  }
  ctx.twins = [];
  for (const [k, n] of shared) {
    const a = all[Math.floor(k / 1e6)], b = all[k % 1e6];
    const like = n / (a.grams.size + b.grams.size - n);
    if (like >= 0.6) ctx.twins.push({ a, b, like });
  }
  const met = new Map();
  for (const t of ctx.twins) for (const [x, y] of [[t.a, t.b], [t.b, t.a]]) { if (!met.has(x)) met.set(x, new Set()); met.get(x).add(y.page.rel); }
  ctx.twins = ctx.twins.filter((t) => met.get(t.a).size < 3 && met.get(t.b).size < 3); // a form
  for (const t of ctx.twins) t.form = met.get(t.a).size > 1 || met.get(t.b).size > 1; // three pages with three numbers fill in the same line
  ctx.twins.sort((x, y) => y.like - x.like);
  return ctx.twins;
}
const minus = (a, b) => { const left = [...b]; return a.filter((w) => { const i = left.indexOf(w); if (i < 0) return true; left.splice(i, 1); return false; }); };
const VALUE = /^[~<>=]*\d[\d.,/%x-]*[a-z]{0,3}$/;

function pairFinding(t, extra) {
  return { page: t.a.page, line: t.a.line, quote: cap(t.a.text), other: { file: t.b.page.rel, line: t.b.line, quote: cap(t.b.text) }, ...extra };
}
RULES.differs = (ctx) => twins(ctx).flatMap((t) => {
  const x = minus(t.a.words, t.b.words), y = minus(t.b.words, t.a.words);
  if (t.form || !x.length || !y.length || x.length > 3 || y.length > 3 || !x.some((w) => VALUE.test(w)) || !y.some((w) => VALUE.test(w))) return [];
  return [pairFinding(t, { sure: false, truth: `the same sentence, but "${x.join(' ')}" here and "${y.join(' ')}" there`, mend: 'find out which is right, and keep the number in one home' })];
});
RULES.twice = (ctx) => {
  const differ = new Set(RULES.differs(ctx).map((f) => `${f.page.rel}:${f.line}:${f.other.file}:${f.other.line}`));
  const pair = new Map();
  for (const t of twins(ctx)) {
    if (t.like < 0.75 || differ.has(`${t.a.page.rel}:${t.a.line}:${t.b.page.rel}:${t.b.line}`) || (t.form && minus(t.a.words, t.b.words).some((w) => VALUE.test(w)))) continue;
    const [a, b] = [t.a.page.rel, t.b.page.rel];
    // A mod's one-line description stands in the suite's table, its README and its index by design (tools/suite-new.js).
    if ([a, b].every((p) => /^suite\/(README|[^/]+\/(README|docs\/index))\.md$/.test(p)) || /^["“]/.test(t.a.text)) continue;
    // The docs of two mods stand alone: a pack may have only one of them.
    const [ma, mb] = [a, b].map((p) => (/^suite\/([^/]+)\//.exec(p) || [])[1]);
    if (ma && mb && ma !== mb) continue;
    const k = `${a}|${b}`;
    if (!pair.has(k)) pair.set(k, []);
    pair.get(k).push(t);
  }
  // One short sentence that two pages need is no second home; a long one is, and so are two.
  return [...pair.values()].filter((list) => list.length > 1 || list[0].a.words.length >= 20).map((list) => {
    const t = list.sort((x, y) => y.a.words.length - x.a.words.length)[0];
    return pairFinding(t, { sure: false, truth: list.length > 1 ? `${list.length} sentences stand in both pages, this the longest` : `${Math.round(t.like * 100)}% the same sentence`, mend: 'keep it in its home, and link there from the other' });
  });
};

// ---------------------------------------------------------------- run, accept, print

function readAccepted(ctx) {
  const raw = ctx.read(ACCEPTED);
  return raw ? JSON.parse(raw).accepted : [];
}

function run(ctx, { rules = Object.keys(RULES), start = '', sure = false } = {}) {
  const found = [];
  for (const r of rules) {
    if (!RULES[r]) throw new Error(`no rule "${r}"; the rules are ${Object.keys(RULES).join(', ')}`);
    const seen = new Set();
    for (const f of RULES[r](ctx)) {
      const { page, ...rest } = f;
      const item = { rule: r, file: page.rel, ...rest };
      const key = `${item.file}:${item.line}:${item.quote}`;
      if (!seen.has(key)) { seen.add(key); found.push(item); }
    }
  }
  const accepted = readAccepted(ctx);
  const used = new Set();
  const left = found.filter((f) => {
    const i = accepted.findIndex((a) => a.rule === f.rule && a.file === f.file && f.quote.includes(a.quote));
    if (i >= 0) used.add(i);
    return i < 0;
  });
  // With every rule run, an accepted entry that met nothing is itself out of date.
  if (rules.length === Object.keys(RULES).length && ctx.issues) accepted.forEach((a, i) => { if (!used.has(i)) left.push({ rule: 'accepted', file: ACCEPTED, line: 1, sure: true, quote: `${a.rule} ${a.file}: ${a.quote}`, truth: 'matches no finding any more', mend: 'take the entry out' }); });
  return { findings: left.filter((f) => f.file.startsWith(start) && (!sure || f.sure)), accepted: used.size, notes: ctx.notes, compared: rules.includes('default') ? ctx.compared || 0 : undefined };
}

const clean = (s) => String(s).replace(/[\u0000-\u0008\u000b-\u001f\u007f]/g, ' ').replace(/::/g, ': :'); // issue text can come from strangers
function print(res, pages) {
  const by = new Map();
  for (const f of res.findings) { if (!by.has(f.rule)) by.set(f.rule, []); by.get(f.rule).push(f); }
  for (const [rule, list] of by) {
    console.log(`\n${rule}: ${list.length} (${list.filter((f) => f.sure).length} sure)`);
    for (const f of list) {
      console.log(clean(`  ${f.sure ? 'SURE' : 'look'} ${f.file}:${f.line}  "${f.quote}"`));
      if (f.other) console.log(clean(`       ${f.other.file}:${f.other.line}  "${f.other.quote}"`));
      console.log(clean(`       ${f.truth}. Mend: ${f.mend}`));
    }
  }
  for (const n of res.notes) console.log(`note: ${n}`);
  if (res.compared !== undefined) console.log(`note: the rule "default" compared ${res.compared} defaults with the code`);
  const sure = res.findings.filter((f) => f.sure).length;
  console.log(`\nstale-pages: ${pages} pages read, ${res.findings.length} findings (${sure} sure, ${res.findings.length - sure} to look at), ${res.accepted} accepted before`);
}
const cell = (s) => clean(s).replace(/\|/g, '\\|').replace(/\n/g, ' ');
function markdown(res) {
  const out = ['| Rule | Grade | Where | It says | What is so | Mend |', '|---|---|---|---|---|---|'];
  for (const f of res.findings) out.push(`| ${f.rule} | ${f.sure ? 'sure' : 'look'} | ${f.file}:${f.line}${f.other ? ` and ${f.other.file}:${f.other.line}` : ''} | ${cell(f.quote)} | ${cell(f.truth)} | ${cell(f.mend)} |`);
  return out.join('\n');
}

// ---------------------------------------------------------------- pairs for a reading pass

const COMMON = new Set('about after again also because been before being both could does done each from have here into just more most much must never only other over same should since some such than that their them then there these they this those through under until very want were what when where which while will with would your page pages knowledge docs index file files name names data'.split(' '));
function pairs(ctx, { top = 60, start = '', each = 4 } = {}) {
  const pages = ctx.pages.filter((p) => !p.issue && !p.history && p.rel.endsWith('.md') && !/\/index\.md$|^knowledge\/(backlog|reserve|ideas|now)\.md$|^\.claude\/|\/folklore\//.test(p.rel));
  const sets = pages.map((p) => new Set((p.prose.map((l) => l.text).join('\n').toLowerCase().replace(/\]\([^)]*\)/g, ']').match(/[a-z][a-z0-9_:.-]{2,}[a-z0-9]/g) || []).filter((w) => !COMMON.has(w))));
  const df = new Map();
  for (const s of sets) for (const w of s) df.set(w, (df.get(w) || 0) + 1);
  const idf = (w) => Math.log(pages.length / df.get(w));
  const size = sets.map((s) => Math.sqrt([...s].reduce((n, w) => n + idf(w) ** 2, 0)));
  const scores = [];
  for (let i = 0; i < pages.length; i++) {
    for (let j = i + 1; j < pages.length; j++) {
      const shared = [...sets[i]].filter((w) => sets[j].has(w) && df.get(w) > 1);
      let score = shared.reduce((n, w) => n + idf(w) ** 2, 0) / (size[i] * size[j]);
      const linked = pages[i].lines.concat().some((l) => l.includes(path.posix.basename(pages[j].rel))) || pages[j].lines.some((l) => l.includes(path.posix.basename(pages[i].rel)));
      if (linked) score *= 1.3;
      scores.push({ a: pages[i].rel, b: pages[j].rel, score: Number(score.toFixed(3)), linked, shared: shared.sort((x, y) => idf(y) - idf(x)).slice(0, 8) });
    }
  }
  scores.sort((x, y) => y.score - x.score);
  const used = new Map();
  const out = [];
  for (const s of scores) {
    if (out.length >= top) break;
    if (!(s.a.startsWith(start) || s.b.startsWith(start)) || (used.get(s.a) || 0) >= each || (used.get(s.b) || 0) >= each) continue;
    for (const p of [s.a, s.b]) used.set(p, (used.get(p) || 0) + 1);
    out.push(s);
  }
  return out;
}

// A reader's findings, one JSON object a line: { rule, a: { file, quote }, b: { file, quote }, claim, mend }.
// b may be a code file. A quote that is not in its file word for word (white space aside) was made up or misread, and
// one under 12 characters proves nothing: it would stand in many files.
const QUOTE_MIN = 12;
function checkQuotes(root, text) {
  const squash = (s) => s.replace(/\s+/g, ' ').trim();
  const cache = new Map();
  const read = (f) => { if (!cache.has(f)) { const p = path.resolve(root, f); cache.set(f, p.startsWith(path.resolve(root) + path.sep) && fs.existsSync(p) && fs.statSync(p).isFile() ? fs.readFileSync(p, 'utf8') : null); } return cache.get(f); };
  const good = [], bad = [];
  text.split(/\r?\n/).forEach((l, i) => {
    if (!l.trim()) return;
    let f;
    try { f = JSON.parse(l); } catch { bad.push({ at: i + 1, why: 'not JSON' }); return; }
    const why = [];
    for (const side of ['a', 'b']) {
      const q = f[side];
      if (!q || !q.file || !q.quote) { why.push(`${side} has no file or quote`); continue; }
      const body = read(q.file);
      if (body === null) { why.push(`${side}: ${q.file} is not a file here`); continue; }
      if (!squash(body).includes(squash(q.quote))) { why.push(`${side}: the quote is not in ${q.file}`); continue; }
      if (squash(q.quote).length < QUOTE_MIN) { why.push(`${side}: the quote is under ${QUOTE_MIN} characters`); continue; }
      const lead = squash(q.quote).slice(0, 40);
      q.line = body.split(/\r?\n/).findIndex((x) => squash(x).includes(lead)) + 1 || undefined;
    }
    (why.length ? bad : good).push(why.length ? { at: i + 1, why: why.join('; '), claim: f.claim } : f);
  });
  return { good, bad };
}

function main(argv) {
  const flag = (n) => argv.includes(n);
  const opt = (n, d) => { const i = argv.indexOf(n); return i >= 0 && argv[i + 1] !== undefined ? argv[i + 1] : d; };
  const takes = ['--rule', '--page', '--issues', '--top', '--root'];
  const known = new Set([...takes, '--sure', '--offline', '--json', '--md', '--strict']);
  const words = argv.filter((a, i) => !a.startsWith('--') && !takes.includes(argv[i - 1]));
  const strange = argv.filter((a) => a.startsWith('--') && !known.has(a));
  if (strange.length || (words[0] && !['pairs', 'quotes'].includes(words[0]))) { console.error(`stale-pages: I don't know ${strange[0] || `"${words[0]}"`}; the usage is at the top of tools/stale-pages.js`); return 2; }
  const root = path.resolve(opt('--root', path.join(__dirname, '..')));
  if (words[0] === 'quotes') {
    if (!words[1]) { console.error('stale-pages: quotes needs a file'); return 2; }
    const r = checkQuotes(root, fs.readFileSync(words[1], 'utf8'));
    if (flag('--json')) console.log(JSON.stringify(r, null, 1));
    else { for (const b of r.bad) console.log(clean(`line ${b.at}: ${b.why}`)); console.log(`quotes: ${r.good.length} findings hold, ${r.bad.length} struck out`); }
    return r.bad.length ? 1 : 0;
  }
  let issues = null;
  if (words[0] !== 'pairs' && !flag('--offline')) {
    try { issues = opt('--issues') ? JSON.parse(fs.readFileSync(opt('--issues'), 'utf8')) : fetchIssues(root); } catch (e) {
      if (opt('--issues')) { console.error(`stale-pages: could not read ${opt('--issues')}: ${e.message}`); return 2; }
      console.error(`stale-pages: GitHub gave no issues (${e.message}); the rule "issue" and the open issues' own text were NOT checked`);
    }
  }
  const ctx = load(root, { issues });
  if (words[0] === 'pairs') {
    const list = pairs(ctx, { top: Number(opt('--top', 60)), start: opt('--page', '') });
    if (flag('--json')) console.log(JSON.stringify(list, null, 1));
    else for (const p of list) console.log(`${p.score.toFixed(2)}  ${p.a}  |  ${p.b}  (${p.shared.join(', ')})`);
    return 0;
  }
  let res;
  try { res = run(ctx, { rules: opt('--rule') ? opt('--rule').split(',') : undefined, start: opt('--page', ''), sure: flag('--sure') }); } catch (e) { console.error(`stale-pages: ${e.message}`); return 2; }
  if (flag('--json')) console.log(JSON.stringify({ pages: ctx.pages.length, ...res }, null, 1));
  else if (flag('--md')) console.log(markdown(res));
  else print(res, ctx.pages.length);
  return flag('--strict') && res.findings.some((f) => f.sure) ? 1 : 0;
}

if (require.main === module) process.exitCode = main(process.argv.slice(2));

module.exports = { load, run, pairs, checkQuotes, parsePage, slug, RULES, PAGES, NOT_PAGES };
