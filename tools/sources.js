#!/usr/bin/env node
// Source clones of the pack's mods, at the installed version (B-091).
//
// The manifest, reference/sources.json (in git), records for every enabled mod
// its public source repository (or "none found" and where we looked), the tag
// or commit matching the installed version and how that match was decided.
// The clones live in reference/source/<dir>/ (git-ignored), one shallow commit each.
//
// Usage (from the main folder; the clones are read there):
//   node tools/sources.js resolve [--all | --unsettled] [--only id,id]
//                                                         find repos and refs; writes the manifest
//                                                         (default: only entries that are new or
//                                                         whose installed version changed;
//                                                         --unsettled adds every non-exact one)
//   node tools/sources.js sync [--only id,id] [--timeout-min N]
//                                                         clone or move each clone to its manifest
//                                                         commit, one at a time, resumable
//   node tools/sources.js check [--only id,id]            no downloads: which clones are missing,
//                                                         at the wrong commit or modified; exit 1 if any
//   node tools/sources.js update                          after a mod change: resolve the changed
//                                                         entries, then sync them
//   node tools/sources.js sizes                           size on disk of every clone
//
// Safety: it writes only inside reference/source/ (every path is checked) and
// the manifest. A new clone is built in reference/source/.partial-<dir> and
// renamed into place only once its checkout is verified, so a half-cloned
// folder never looks complete; a leftover .partial-* is sent to the Recycle Bin
// (tools/recycle.ps1) on the next sync. Clones run with no hooks (empty
// template, core.hooksPath pointing at nothing), no submodules, no LFS
// downloads, no credential prompts, a stall timeout and a total timeout.
// Nothing from a clone is ever built or run. Every mod gets a line of output.
//
// Hand corrections go in an entry's "manual" object, which resolve keeps:
//   { "repo": "<url>" }  or  { "repo": null }  (no public source),
//   { "ref": "<tag, branch or commit>" }, { "dir": "<folder name>" }, plus "note" saying who decided and why.
'use strict';
const fs = require('fs');
const { placeIn } = require('./temp.js');
const path = require('path');
const { spawn, spawnSync } = require('child_process');

const ROOT = path.resolve(__dirname, '..');
// In a task folder (.tasks/B-NNN, or one made at the old .claude/worktrees/B-NNN
// before B-103) the clones still live in the main folder, where researchers read
// them: ignored files exist only there. tools/task.js knows where task folders are.
const MAIN = require('./task.js').mainOfTaskFolder(ROOT) || ROOT;
const DEFAULTS = {
  root: ROOT,
  manifest: path.join(ROOT, 'reference', 'sources.json'),
  sourceDir: path.join(MAIN, 'reference', 'source'),
  modlist: path.join(ROOT, 'reference', 'modlist.csv'),
  meta: path.join(ROOT, 'reference', 'mod-meta.json'),
  index: path.join(ROOT, 'minecraft', 'mods', '.index'),
};
const UA = 'source-index/1.0';
const FORGES = /^https?:\/\/(github\.com|gitlab\.com|codeberg\.org|bitbucket\.org|git\.sr\.ht)\//i;
// Mods that are this pack's own: no clone, the source is in this repository.
const OWN = {
  faetouched_fixes: 'own mod: fixes/ in this repository',
  heddle: 'own mod: suite/heddle/ in this repository',
  qualia: 'own mod: suite/qualia/ in this repository',
  knack: 'own mod: suite/knack/ in this repository',
  stint: 'own mod: suite/stint/ in this repository',
  cantrip: 'own mod: suite/cantrip/ in this repository',
  lode: 'own mod: suite/lode/ in this repository',
  trellis: 'own mod: suite/trellis/ in this repository',
  tendon: 'own mod: suite/tendon/ in this repository',
  instinct: 'own mod: suite/instinct/ in this repository',
  haftandhelm: 'own mod: suite/haftandhelm/ in this repository',
  anneal: 'own mod: suite/anneal/ in this repository',
  snag: 'own mod: suite/snag/ in this repository',
  cotter: 'own mod: suite/cotter/ in this repository',
  effluvia: 'own mod: suite/effluvia/ in this repository',
  handandhearth: 'own mod: suite/handandhearth/ in this repository',
  helve: 'own mod: suite/helve/ in this repository',
  nock: 'own mod: suite/nock/ in this repository',
  pollard: 'own mod: suite/pollard/ in this repository',
  gobo: 'own mod: suite/gobo/ in this repository',
  dwindle: 'own mod: suite/dwindle/ in this repository',
  wicket: 'own mod: suite/wicket/ in this repository',
};

// ---------- small helpers ----------

const BOM = String.fromCharCode(0xFEFF); // written this way: a typed escape became a raw mark (lessons, 2026-11-25)
const stripBom = (s) => (s.startsWith(BOM) ? s.slice(1) : s);
function readJson(file) { return JSON.parse(stripBom(fs.readFileSync(file, 'utf8'))); }

function parseCsv(text) {
  const rows = [];
  for (const line of stripBom(text).split(/\r?\n/)) {
    if (!line.trim()) continue;
    const cells = [];
    let cur = '', q = false;
    for (let i = 0; i < line.length; i++) {
      const c = line[i];
      if (q) {
        if (c === '"' && line[i + 1] === '"') { cur += '"'; i++; } else if (c === '"') q = false; else cur += c;
      } else if (c === '"') q = true; else if (c === ',') { cells.push(cur); cur = ''; } else cur += c;
    }
    cells.push(cur);
    rows.push(cells);
  }
  const head = rows.shift();
  return rows.map((r) => Object.fromEntries(head.map((h, i) => [h, r[i]])));
}

// Every path the tool writes or removes passes through here.
function inside(base, p) {
  const rel = path.relative(path.resolve(base), path.resolve(p));
  if (!rel || rel.startsWith('..') || path.isAbsolute(rel)) throw new Error(`refusing a path outside ${base}: ${p}`);
  return path.resolve(p);
}

// A folder name for a mod: its first mod ID, made safe.
function dirFor(id) {
  const d = String(id).toLowerCase().replace(/[^a-z0-9_.-]/g, '_');
  if (!d || d.startsWith('.')) throw new Error(`bad folder name for ${id}`);
  return d;
}

// An entry's folder: "manual.dir" when set (Multiblocked2 keeps the "multiblocked2" folder that
// concepts cite, though its mod ID is mbd2), else its mod ID.
const ownDir = (e) => dirFor((e.manual && e.manual.dir) || e.id);

// Normalizes a repository URL to https://host/owner/repo (no .git, no /issues, no /tree/...).
function normRepo(url) {
  if (!url || !FORGES.test(url)) return null;
  const u = url.trim().replace(/\.git$/i, '').replace(/[#?].*$/, '');
  const m = u.match(/^https?:\/\/([^/]+)\/([^/]+)\/([^/]+)/i);
  if (!m) return null;
  const repo = m[3].replace(/\.git$/i, '');
  if (['issues', 'wiki', 'releases'].includes(repo.toLowerCase())) return null;
  return `https://${m[1].toLowerCase()}/${m[2]}/${repo}`;
}
const ghName = (repo) => { const m = repo && repo.match(/^https:\/\/github\.com\/([^/]+\/[^/]+)$/i); return m ? m[1] : null; };

// ---------- version matching ----------

const MC = /^(mc)?1\.(1[0-9]|2[0-9])(\.\d+)?(\.x)?$/i;
const LOADER = /^(neoforge|forge|fabric|quilt|neo|nf|common|multiloader)$/i;

// The version without Minecraft or loader parts: "1.21.1-1.14" -> "1.14", "mc1.21.1-0.5.1+neoforge" -> "0.5.1".
// Only 1.20/1.21-era parts count as Minecraft here: "1.14" in "1.21.1-1.14" is the mod's own version.
function versionCore(v) {
  const all = String(v).replace(/^v(?=\d)/i, '').split(/[-+_ ]/).filter(Boolean);
  const parts = all.filter((p) => !(MC.test(p) && /^(mc)?1\.2[01](\.(\d+|x))?$/i.test(p)) && !LOADER.test(p));
  return parts.length ? parts.join('-') : all.filter((p) => !LOADER.test(p)).pop() || '';
}
const escapeRe = (s) => s.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
function containsToken(hay, needle) {
  return new RegExp(`(^|[^0-9a-z.])${escapeRe(needle.toLowerCase())}($|[^0-9a-z.])`).test(hay.toLowerCase());
}

// tags: [{ name, commit }]. Returns { level: 'exact'|'uncertain'|'none', tag, commit, note, candidates }.
function matchTag(version, tags, { loader = 'neoforge', mc = '1.21' } = {}) {
  const full = String(version || '').replace(/^v(?=\d)/i, '');
  if (!/\d/.test(full)) return { level: 'none', note: `no usable installed version ("${full}") to look for in tags` };
  const core = versionCore(full);
  const out = [];
  for (const t of tags) {
    const name = t.name;
    const bare = name.replace(/^(refs\/tags\/)?/, '').replace(/^(v|release[-/]|version[-/])(?=\d)/i, '');
    let strength = 0;
    if (bare.toLowerCase() === full.toLowerCase()) strength = 4;
    else if (core && bare.toLowerCase() === core.toLowerCase()) strength = 3;
    else if (containsToken(bare, full)) strength = 2;
    else if (core && core.length >= 3 && /\d/.test(core) && containsToken(bare, core)) strength = 1;
    if (!strength) continue;
    // Minecraft versions the tag names, once the mod's own version is taken out of it
    // ("1.21.1-1.14" names 1.21.1; "1.3.2+1.21.4" names 1.21.4, another version).
    const rest = bare.toLowerCase().split(full.toLowerCase()).join(' ').split(core ? core.toLowerCase() : full.toLowerCase()).join(' ');
    // Also the 2026 scheme ("26.1", "26.3.2"), which is never ours.
    const mcs = (rest.match(/(?:^|[^0-9.])(?:1\.(?:1[0-9]|2[0-9])(?:\.(?:\d+|x))?|2[5-9]\.\d+(?:\.\d+)?)(?![0-9])/g) || []).map((x) => x.replace(/^[^0-9]/, ''));
    const ok = (v) => v === '1.21.1' || v === '1.21' || v === '1.21.x' || full.toLowerCase().includes(v);
    if (mcs.length > 0 && !mcs.some(ok)) continue;
    const lower = bare.toLowerCase();
    const otherLoader = loader === 'neoforge'
      ? (/fabric|quilt/.test(lower) || (/(^|[^o])forge/.test(lower.replace(/neoforge/g, '')) && !/neoforge|neo/.test(lower)))
      : (loader === 'fabric' && /neoforge|forge/.test(lower));
    out.push({ name, commit: t.commit, strength, mentionsMc: mcs.some(ok), mentionsLoader: lower.includes(loader === 'neoforge' ? 'neo' : loader), otherLoader });
  }
  if (!out.length) return { level: 'none', note: `no tag names version ${full}${core && core !== full ? ` or ${core}` : ''}` };
  // Prefer: not another loader, stronger match, names our MC version, names our loader.
  const score = (c) => (c.otherLoader ? 0 : 1000) + c.strength * 100 + (c.mentionsMc ? 10 : 0) + (c.mentionsLoader ? 1 : 0);
  out.sort((a, b) => score(b) - score(a) || a.name.localeCompare(b.name));
  const best = out[0];
  const tied = out.filter((c) => score(c) === score(best));
  const commits = new Set(tied.map((c) => c.commit));
  const candidates = out.slice(0, 6).map((c) => c.name);
  if (commits.size > 1) {
    return { level: 'uncertain', tag: best.name, commit: best.commit, candidates, note: `${tied.length} tags match equally well at different commits (${tied.map((c) => c.name).join(', ')}); took ${best.name}` };
  }
  if (best.otherLoader) {
    return { level: 'uncertain', tag: best.name, commit: best.commit, candidates, note: `only tags for another loader name the version; took ${best.name}` };
  }
  if (best.strength === 1 && !best.mentionsMc && !best.mentionsLoader && out.length > 1) {
    return { level: 'uncertain', tag: best.name, commit: best.commit, candidates, note: `tag ${best.name} names only the bare version ${core}, and other tags also match` };
  }
  const how = { 4: 'equals the installed version', 3: `equals the version core ${core}`, 2: 'contains the installed version', 1: `contains the version core ${core}` }[best.strength];
  return { level: 'exact', tag: best.name, commit: best.commit, candidates, note: `tag ${best.name} ${how}` };
}

// How well a branch name fits Minecraft 1.21.1: 3 names 1.21.1, 2 names 1.21.x, 1 names bare 1.21, 0 not at all.
// "1.21.10" and "1.21.4" are other versions and score 0.
function mcBranchScore(name) {
  const n = name.toLowerCase().replace(/(^|[^a-z])mc(?=1\.)/g, '$1');
  if (/(^|[^0-9.])1\.21\.1(?![0-9])/.test(n)) return 3;
  if (/(^|[^0-9.])1\.21\.x/.test(n)) return 2;
  if (/(^|[^0-9.])1\.21(?![0-9]|\.[0-9])/.test(n)) return 1;
  return 0;
}
// A branch name naming some other Minecraft version: 1.12-1.20, 1.21.2+, or the 2026 scheme (26.1, 26.3).
const otherMcName = (n) => /(^|[^0-9.])(1\.(1[0-9]|20)|1\.21\.([2-9]|1[0-9])|2[5-9]\.[0-9]+)(?![0-9])/.test(n.toLowerCase().replace(/(^|[^a-z])(mc|neo|forge|fabric)(?=[0-9])/g, '$1 '));
const otherLoaderName = (n) => /fabric|quilt/i.test(n) || (/forge/i.test(n) && !/neo/i.test(n));

// Candidate branches in order of fit: 1.21.1-named, 1.21.x, 1.21, a branch named by the
// version's first segment ("2101" for KubeJS 2101.7.2), then the default branch.
function branchCandidates(branches, defaultBranch, version = '', loader = 'neoforge') {
  const out = [];
  const add = (b, why) => { if (b && !out.some((x) => x.branch.name === b.name)) out.push({ branch: b, why }); };
  const named = branches.map((b) => ({ b, s: mcBranchScore(b.name) })).filter((x) => x.s > 0)
    .filter((x) => loader === 'fabric' ? !/neoforge|(^|[^o])forge/i.test(x.b.name) : !otherLoaderName(x.b.name))
    .sort((a, b) => b.s - a.s || (/neo/i.test(b.b.name) - /neo/i.test(a.b.name)) || a.b.name.length - b.b.name.length);
  for (const x of named) add(x.b, `branch ${x.b.name} (named for 1.21${x.s === 3 ? '.1' : x.s === 2 ? '.x' : ''})`);
  const lead = String(version).split(/[.+-]/)[0];
  if (/^\d{3,}$/.test(lead)) add(branches.find((b) => b.name === lead), `branch ${lead} (named by the version's first segment)`);
  if (/^\d+$/.test(lead)) add(branches.find((b) => b.name === `${lead}.x`), `branch ${lead}.x (named by the version's major number)`);
  add(branches.find((b) => b.name === defaultBranch), `default branch ${defaultBranch}`);
  return out;
}
// Whether a build file's declared version is the installed one: equal, equal to its core,
// containing its core, or the installed version minus a build suffix ("2101.7.2" for "2101.7.2-build.381").
function declares(value, version) {
  const v = String(value).replace(/^v(?=\d)/i, ''), full = String(version), core = versionCore(full);
  if (!v || /[${}]/.test(v)) return false;
  if (v === full || v === core) return true;
  if (core.length >= 3 && containsToken(v, core)) return true;
  return /^\d+(\.\d+)+$/.test(v) && (full.startsWith(`${v}-build`) || full.startsWith(`${v}+build`) || core.startsWith(`${v}-build`));
}
function pickBranch(branches, defaultBranch, opts = {}) {
  const c = branchCandidates(branches, defaultBranch, opts.version, opts.loader);
  return c.length ? c[0] : null;
}

// ---------- processes ----------

const GIT_ENV = {
  GIT_TERMINAL_PROMPT: '0', GCM_INTERACTIVE: 'never', GIT_LFS_SKIP_SMUDGE: '1',
  GIT_ASKPASS: 'echo', SSH_ASKPASS: 'echo', GIT_CONFIG_NOSYSTEM: '1',
  GIT_HTTP_LOW_SPEED_LIMIT: '1000', GIT_HTTP_LOW_SPEED_TIME: '60',
};
// Settings for every git call on a clone: no hooks, no credential helper, long paths.
const NULL_HOOKS = path.join(placeIn(path.join(__dirname, '..')), 'sources-js-no-hooks-' + process.pid);
const GIT_SAFE = ['-c', `core.hooksPath=${NULL_HOOKS}`, '-c', 'credential.helper=', '-c', 'core.longpaths=true',
  '-c', 'submodule.recurse=false', '-c', 'protocol.file.allow=user', '-c', 'core.fsmonitor=false', '-c', 'advice.detachedHead=false'];

function run(cmd, args, { cwd, timeoutMs = 120000, env } = {}) {
  return new Promise((resolve) => {
    let out = '', err = '', done = false;
    const child = spawn(cmd, args, { cwd, env: { ...process.env, ...GIT_ENV, ...(env || {}) }, windowsHide: true });
    const timer = setTimeout(() => { if (!done) { done = true; try { child.kill(); } catch {} resolve({ code: -1, out, err: err + `\n(timed out after ${Math.round(timeoutMs / 1000)} s)`, timedOut: true }); } }, timeoutMs);
    child.stdout.on('data', (d) => { out += d; });
    child.stderr.on('data', (d) => { err += d; });
    child.on('error', (e) => { if (!done) { done = true; clearTimeout(timer); resolve({ code: -1, out, err: String(e) }); } });
    child.on('close', (code) => { if (!done) { done = true; clearTimeout(timer); resolve({ code, out, err }); } });
  });
}
const git = (args, opts) => run('git', [...GIT_SAFE, ...args], opts);

async function ghApi(endpoint, { timeoutMs = 60000 } = {}) {
  const r = await run('gh', ['api', '-H', 'Accept: application/vnd.github+json', endpoint], { timeoutMs });
  if (r.code !== 0) return { ok: false, status: /HTTP (\d+)/.exec(r.err)?.[1] || 'error', err: r.err.trim().split('\n')[0] };
  try { return { ok: true, data: JSON.parse(r.out) }; } catch { return { ok: false, status: 'bad json', err: r.out.slice(0, 200) }; }
}

async function httpJson(url, { timeoutMs = 30000 } = {}) {
  const ac = new AbortController();
  const t = setTimeout(() => ac.abort(), timeoutMs);
  try {
    const res = await fetch(url, { headers: { 'User-Agent': UA, Accept: 'application/json' }, signal: ac.signal });
    if (!res.ok) return { ok: false, status: res.status };
    return { ok: true, data: await res.json() };
  } catch (e) { return { ok: false, status: String(e.name || e) }; } finally { clearTimeout(t); }
}

// "git ls-remote" refs: { tags: [{name, commit}], branches: [{name, commit}], head }
async function lsRemote(repo) {
  const r = await git(['ls-remote', '--symref', repo, 'HEAD', 'refs/heads/*', 'refs/tags/*'], { timeoutMs: 90000 });
  if (r.code !== 0) return { ok: false, err: (r.err.trim().split('\n').pop() || `exit ${r.code}`) };
  const tags = new Map(), branches = [];
  let head = null;
  for (const line of r.out.split('\n')) {
    let m = line.match(/^ref: refs\/heads\/(\S+)\s+HEAD/);
    if (m) { head = m[1]; continue; }
    m = line.match(/^([0-9a-f]{40})\s+refs\/(heads|tags)\/(.+)$/);
    if (!m) continue;
    if (m[2] === 'heads') branches.push({ name: m[3], commit: m[1] });
    else if (m[3].endsWith('^{}')) tags.set(m[3].slice(0, -3), m[1]); // peeled: the commit
    else if (!tags.has(m[3])) tags.set(m[3], m[1]);
  }
  return { ok: true, tags: [...tags].map(([name, commit]) => ({ name, commit })), branches, head };
}

// ---------- inputs ----------

function loadMods(opts) {
  const rows = parseCsv(fs.readFileSync(opts.modlist, 'utf8')).filter((r) => r.enabled === 'True');
  const meta = new Map();
  if (fs.existsSync(opts.meta)) for (const m of readJson(opts.meta)) meta.set(m.file, m);
  const idx = new Map();
  if (fs.existsSync(opts.index)) {
    for (const f of fs.readdirSync(opts.index)) {
      if (!f.endsWith('.pw.toml')) continue;
      const t = fs.readFileSync(path.join(opts.index, f), 'utf8');
      const file = /^filename\s*=\s*'([^']*)'/m.exec(t)?.[1];
      if (!file) continue;
      idx.set(file, {
        mrVersion: /\[update\.modrinth\][^[]*?version\s*=\s*'([^']+)'/s.exec(t)?.[1],
        cfFile: /\[update\.curseforge\][^[]*?file-id\s*=\s*(\d+)/s.exec(t)?.[1],
        cfProject: /\[update\.curseforge\][^[]*?project-id\s*=\s*(\d+)/s.exec(t)?.[1],
      });
    }
  }
  return rows.map((r) => {
    const ids = r.mod_ids.split(/[ ;,]+/).filter(Boolean);
    const file = r.file.replace(/\.disabled$/, '');
    return { id: ids[0] || dirFor(r.name), ids, name: r.name, version: r.version, file, source: r.source, loader: r.loader === 'fabric' ? 'fabric' : 'neoforge', project: r.project_id, meta: meta.get(r.file) || meta.get(file) || null, index: idx.get(file) || {} };
  });
}

// ---------- resolve ----------

async function releaseDate(mod) {
  if (mod.index.mrVersion) {
    const r = await httpJson(`https://api.modrinth.com/v2/version/${mod.index.mrVersion}`);
    if (r.ok) return { date: r.data.date_published, number: r.data.version_number, from: 'Modrinth version' };
  }
  if (mod.index.cfProject && mod.index.cfFile) {
    for (let page = 0; page < 20; page++) {
      const r = await httpJson(`https://www.curseforge.com/api/v1/mods/${mod.index.cfProject}/files?pageSize=50&index=${page * 50}`);
      if (!r.ok || !Array.isArray(r.data.data) || !r.data.data.length) break;
      const f = r.data.data.find((x) => String(x.id) === String(mod.index.cfFile));
      if (f) return { date: f.dateCreated, number: f.displayName, from: 'CurseForge file' };
    }
  }
  return null;
}

// Candidate repository URLs in order, each with how it was found.
async function candidates(mod) {
  const c = [];
  const add = (url, how) => { const n = normRepo(url); if (n && !c.some((x) => x.repo.toLowerCase() === n.toLowerCase())) c.push({ repo: n, how }); };
  const m = mod.meta || {};
  if (m.modrinth && m.modrinth.source_url) add(m.modrinth.source_url, "Modrinth project's source link");
  if (m.issues_url) add(m.issues_url, "the jar's issue tracker URL");
  if (m.display_url) add(m.display_url, "the jar's display URL");
  if (!c.length && mod.source === 'curseforge' && m.display_url) {
    const slug = /curseforge\.com\/minecraft\/mc-mods\/([^/?#]+)/.exec(m.display_url)?.[1];
    if (slug) {
      const r = await httpJson(`https://api.modrinth.com/v2/project/${slug}`);
      if (r.ok && r.data.source_url) add(r.data.source_url, `Modrinth project "${slug}" (same slug as on CurseForge)`);
      if (r.ok && !r.data.source_url && r.data.issues_url) add(r.data.issues_url, `Modrinth project "${slug}"'s issue tracker`);
    }
  }
  return c;
}

async function checkRepo(repo) {
  const gh = ghName(repo);
  if (!gh) return { ok: true, repo, license: null, defaultBranch: null, size: null };
  const r = await ghApi(`repos/${gh}`);
  if (!r.ok) return { ok: false, why: `GitHub answered ${r.status}` };
  const d = r.data;
  if (!d.language && d.size < 200) {
    // No language: an issues-only repository, or a datapack (JSON only). Look at its top level.
    const top = await ghApi(`repos/${gh}/contents/`);
    const real = top.ok && Array.isArray(top.data) ? top.data.filter((f) => !/^(readme|license|licence|changelog|conduct|code_of_conduct|contributing|security|funding|\.github|\.gitignore|\.gitattributes|images?|screenshots?|assets_readme)/i.test(f.name)) : [];
    if (!real.length) return { ok: false, why: `${d.full_name} holds no code (issues-only: ${top.ok && Array.isArray(top.data) ? top.data.map((f) => f.name).join(', ') || 'empty' : 'top level unreadable'}, ${d.size} KB)` };
  }
  return { ok: true, repo: d.html_url, license: d.license ? (d.license.spdx_id !== 'NOASSERTION' ? d.license.spdx_id : `other (${d.license.name})`) : 'none stated', defaultBranch: d.default_branch, size: d.size, archived: d.archived, renamed: d.html_url.toLowerCase() !== repo.toLowerCase() ? d.html_url : null };
}

// Last commit on a branch at or before a date (GitHub only).
async function commitBefore(repo, branch, date) {
  const gh = ghName(repo);
  if (!gh || !date) return null;
  const until = new Date(new Date(date).getTime() + 6 * 3600e3).toISOString();
  const r = await ghApi(`repos/${gh}/commits?sha=${encodeURIComponent(branch)}&until=${until}&per_page=1`);
  if (!r.ok || !r.data.length) return null;
  return { commit: r.data[0].sha, date: r.data[0].commit.committer.date };
}

// The version a build file at that commit declares, if GitHub can show it.
async function declaredVersion(repo, commit) {
  const gh = ghName(repo);
  if (!gh) return null;
  for (const file of ['gradle.properties', 'neoforge/gradle.properties']) {
    const r = await ghApi(`repos/${gh}/contents/${file}?ref=${commit}`);
    if (!r.ok || !r.data.content) continue;
    const text = Buffer.from(r.data.content, 'base64').toString('utf8');
    const m = /^\s*(mod_version|version|modVersion|mod\.version)\s*=\s*(\S+)/m.exec(text);
    if (m) return { file, key: m[1], value: m[2] };
  }
  return null;
}

async function resolveOne(mod, prev) {
  const now = new Date().toISOString().replace(/\.\d+Z$/, 'Z');
  const base = { id: mod.id, dir: ownDir({ id: mod.id, manual: prev && prev.manual }), name: mod.name, version: mod.version, file: mod.file, resolved_at: now };
  if (prev && prev.manual) base.manual = prev.manual;
  if (OWN[mod.id]) return { ...base, repo: null, match: 'own', how: OWN[mod.id] };
  const manual = base.manual || {};
  let cands;
  if ('repo' in manual) {
    if (manual.repo === null) return { ...base, repo: null, match: 'none', how: `manual: ${manual.note || 'no public source'}` };
    cands = [{ repo: normRepo(manual.repo) || manual.repo, how: `manual: ${manual.note || 'set by hand'}` }];
  } else cands = await candidates(mod);
  const tried = [];
  let found = null;
  for (const c of cands) {
    const chk = await checkRepo(c.repo);
    if (!chk.ok) { tried.push(`${c.repo} (${c.how}): ${chk.why}`); continue; }
    const refs = await lsRemote(chk.repo || c.repo);
    if (!refs.ok) { tried.push(`${c.repo} (${c.how}): git could not list it: ${refs.err}`); continue; }
    found = { ...c, ...chk, refs };
    break;
  }
  if (!found) {
    const looked = ['Modrinth source link', "jar's issue and display URLs"];
    if (mod.source === 'curseforge') looked.push('Modrinth project by the CurseForge slug');
    return { ...base, repo: null, match: 'none', how: `none found; looked at: ${looked.join(', ')}${tried.length ? `; rejected: ${tried.join('; ')}` : ''}` };
  }
  const entry = { ...base, repo: found.repo, found_by: found.how + (found.renamed ? ` (redirects to ${found.renamed})` : ''), license: found.license, default_branch: found.defaultBranch || found.refs.head, repo_size_kb: found.size };
  if (found.archived) entry.archived = true;
  if (tried.length) entry.rejected = tried;
  const { tags, branches } = found.refs;
  const defaultBranch = entry.default_branch;

  if (manual.ref) {
    const t = tags.find((x) => x.name === manual.ref), b = branches.find((x) => x.name === manual.ref);
    const commit = t ? t.commit : b ? b.commit : /^[0-9a-f]{40}$/.test(manual.ref) ? manual.ref : null;
    if (!commit) return { ...entry, ref: manual.ref, commit: null, match: 'none', how: `manual ref ${manual.ref} not found in the repository` };
    return { ...entry, ref: manual.ref, commit, match: t ? 'exact' : 'uncertain', how: `manual: ${manual.note || 'ref set by hand'}` };
  }

  // 1. A tag naming the installed version (or Modrinth's version number).
  const rel = await releaseDate(mod);
  let tm = matchTag(mod.version, tags, { loader: mod.loader });
  if (tm.level === 'none' && rel && rel.number && rel.number !== mod.version) {
    const alt = matchTag(rel.number, tags, { loader: mod.loader });
    if (alt.level !== 'none') tm = { ...alt, note: `${alt.note} (matched the ${rel.from} number ${rel.number})` };
  }
  if (tm.level !== 'none') {
    entry.ref = tm.tag; entry.commit = tm.commit; entry.match = tm.level; entry.how = tm.note;
    if (tm.level === 'uncertain') entry.candidates = tm.candidates;
    return entry;
  }
  // 2. A branch (named for 1.21, or the default), at its last commit before the release date;
  //    of up to 5 candidates, the first whose build file declares the installed version wins.
  // With no usable installed version (the jar says ${file.jarVersion}), use the release's own number.
  const want = /\d/.test(mod.version || '') ? mod.version : (rel && rel.number) || mod.version;
  const bcands = branchCandidates(branches, defaultBranch, want, mod.loader).slice(0, 5);
  if (!bcands.length) return { ...entry, match: 'none', how: `no tag names version ${mod.version}, and no branch could be read` };
  const core = versionCore(want);
  const tries = [];
  for (const c of bcands) {
    let commit = c.branch.commit, where = `${c.why} at its head`, kind = 'branch';
    const near = rel ? await commitBefore(entry.repo, c.branch.name, rel.date) : null;
    if (near) { commit = near.commit; where = `${c.why}, last commit before the ${rel.from} date ${rel.date.slice(0, 10)} (${near.date.slice(0, 10)})`; kind = 'date'; }
    const decl = await declaredVersion(entry.repo, commit);
    // A branch named for another Minecraft version ("neo26.3", "1.20") can declare the same
    // mod version for its own port: that is not the installed code.
    const foreign = mcBranchScore(c.branch.name) === 0 && otherMcName(c.branch.name);
    const same = !!decl && declares(decl.value, want) && !foreign;
    const said = decl ? `, whose ${decl.file} says ${decl.key}=${decl.value}${same ? ' (matches)' : foreign && declares(decl.value, want) ? ' (the same number, but on a branch for another Minecraft version)' : ''}` : '';
    tries.push({ c, commit, kind: same ? `${kind}+declared` : kind, where: `${where}${said}`, same });
    if (same || !ghName(entry.repo)) break;
  }
  const win = tries.find((t) => t.same) || tries[0];
  const others = tries.filter((t) => t !== win).map((t) => t.where);
  const how = `UNCERTAIN: ${tm.note}; took ${win.where}${others.length ? `; also tried: ${others.join('; ')}` : ''}${win.same ? '' : `; no candidate declares ${want}`}`;
  return { ...entry, ref: win.c.branch.name, commit: win.commit, match: 'uncertain', match_kind: win.kind, how };
}

async function pool(items, n, fn) {
  const out = new Array(items.length);
  let next = 0;
  await Promise.all(Array.from({ length: Math.min(n, items.length) }, async () => {
    while (next < items.length) { const i = next++; out[i] = await fn(items[i], i); }
  }));
  return out;
}

function loadManifest(opts) {
  if (!fs.existsSync(opts.manifest)) return { entries: [] };
  return readJson(opts.manifest);
}
function saveManifest(opts, man) {
  man.entries.sort((a, b) => a.id.localeCompare(b.id));
  const text = JSON.stringify({
    about: 'Source repositories of the enabled mods, at the installed version (B-091). Written by tools/sources.js resolve; hand corrections go in an entry\'s "manual" object. Clones: reference/source/<dir>/ (git-ignored), made by tools/sources.js sync.',
    entries: man.entries,
  }, null, 2) + '\n';
  fs.writeFileSync(opts.manifest, text);
}

function needsResolve(mod, prev) {
  if (!prev) return 'new';
  if (prev.version !== mod.version) return `version ${prev.version} -> ${mod.version}`;
  if (prev.file !== mod.file) return 'jar changed';
  return null;
}

async function cmdResolve(opts) {
  const mods = loadMods(opts);
  const man = loadManifest(opts);
  const byId = new Map(man.entries.map((e) => [e.id, e]));
  const only = opts.only;
  const unsettled = (m) => { const e = byId.get(m.id); return !e || !['exact', 'own'].includes(e.match) || !!e.match_error; };
  const todo = mods.filter((m) => (only ? only.includes(m.id) : opts.all || needsResolve(m, byId.get(m.id)) || (opts.unsettled && unsettled(m))));
  const gone = man.entries.filter((e) => !mods.some((m) => m.id === e.id));
  for (const e of gone) console.log(`removed  ${e.id}: no longer an enabled mod (its clone, if any, stays until removed by hand)`);
  console.log(`resolve: ${todo.length} of ${mods.length} enabled mods to resolve`);
  const results = await pool(todo, opts.jobs || 4, async (m) => {
    let r;
    const prev = byId.get(m.id);
    try { r = await resolveOne(m, prev); } catch (e) {
      // Keep the previous entry (and any hand correction) rather than lose it; say it failed.
      r = prev && prev.repo !== undefined ? { ...prev, match_error: `resolve failed ${new Date().toISOString().slice(0, 10)}: ${e.message}` } : { id: m.id, dir: dirFor(m.id), name: m.name, version: '', file: m.file, repo: null, match: 'error', how: `resolve failed: ${e.message}` };
      if (prev && prev.manual) r.manual = prev.manual;
      console.log(`error    ${m.id}: ${e.message}`);
    }
    console.log(`${r.match.padEnd(9)} ${r.id} ${r.version}: ${r.repo ? `${r.repo} @ ${r.ref || '-'}` : '-'} | ${r.how}`);
    return r;
  });
  for (const r of results) byId.set(r.id, r);
  for (const e of gone) byId.delete(e.id);
  // Two mods from one repository at one commit share a folder.
  const seen = new Map();
  for (const e of [...byId.values()].sort((a, b) => a.id.localeCompare(b.id))) {
    if (!e.repo || !e.commit) { delete e.shares; continue; }
    const k = `${e.repo.toLowerCase()}@${e.commit}`;
    if (seen.has(k)) { e.dir = seen.get(k).dir; e.shares = seen.get(k).id; } else { seen.set(k, e); delete e.shares; e.dir = ownDir(e); }
  }
  man.entries = [...byId.values()];
  saveManifest(opts, man);
  summarize(man.entries);
  return results;
}

function summarize(entries) {
  const count = (f) => entries.filter(f).length;
  console.log(`manifest: ${entries.length} mods; exact ${count((e) => e.match === 'exact')}, uncertain ${count((e) => e.match === 'uncertain')}, none ${count((e) => e.match === 'none')}, own ${count((e) => e.match === 'own')}, errors ${count((e) => e.match === 'error')}`);
}

// ---------- clones ----------

async function cloneState(dir) {
  if (!fs.existsSync(dir)) return { state: 'missing' };
  if (!fs.existsSync(path.join(dir, '.git'))) return { state: 'not-a-clone' };
  const head = await git(['-C', dir, 'rev-parse', 'HEAD'], { timeoutMs: 30000 });
  if (head.code !== 0) return { state: 'broken', why: head.err.trim().split('\n')[0] };
  return { state: 'present', head: head.out.trim() };
}
async function isDirty(dir) {
  const st = await git(['-C', dir, 'status', '--porcelain', '--untracked-files=no'], { timeoutMs: 120000 });
  if (st.code !== 0) return `git status failed: ${st.err.trim().split('\n')[0]}`;
  return st.out.trim() ? `${st.out.trim().split('\n').length} modified files` : null;
}
async function originOf(dir) {
  const r = await git(['-C', dir, 'remote', 'get-url', 'origin'], { timeoutMs: 15000 });
  return r.code === 0 ? r.out.trim().replace(/\.git$/i, '') : null;
}
const sameRepo = (a, b) => !!a && !!b && a.toLowerCase().replace(/\.git$/, '') === b.toLowerCase().replace(/\.git$/, '');

function recycle(opts, p) {
  inside(opts.sourceDir, p);
  const r = spawnSync('powershell', ['-NoProfile', '-ExecutionPolicy', 'Bypass', '-File', path.join(opts.root, 'tools', 'recycle.ps1'), p], { encoding: 'utf8' });
  if (r.status !== 0) throw new Error(`recycle.ps1 failed on ${p}: ${(r.stderr || r.stdout).trim()}`);
}

// Fetches one commit into an initialized repository and checks it out.
async function fetchCheckout(dir, e, timeoutMs) {
  let f = await git(['-C', dir, 'fetch', '--depth', '1', '--no-tags', '--no-recurse-submodules', 'origin', e.commit], { timeoutMs });
  if (f.code !== 0 && e.ref && !/^[0-9a-f]{40}$/.test(e.ref)) {
    const kind = e.match === 'exact' || e.match_kind === undefined ? 'tags' : 'heads';
    f = await git(['-C', dir, 'fetch', '--depth', '1', '--no-tags', '--no-recurse-submodules', 'origin', `refs/${kind}/${e.ref}`], { timeoutMs });
  }
  if (f.code !== 0) return `fetch failed: ${f.err.trim().split('\n').slice(-2).join(' ')}`;
  const fh = await git(['-C', dir, 'rev-parse', 'FETCH_HEAD^{commit}'], { timeoutMs: 30000 });
  if (fh.code !== 0 || fh.out.trim() !== e.commit) return `fetched ${fh.out.trim() || 'nothing'}, expected ${e.commit}`;
  const co = await git(['-C', dir, 'checkout', '--detach', '--force', e.commit], { timeoutMs });
  if (co.code !== 0) return `checkout failed: ${co.err.trim().split('\n').slice(-2).join(' ')}`;
  const head = await git(['-C', dir, 'rev-parse', 'HEAD'], { timeoutMs: 30000 });
  if (head.out.trim() !== e.commit) return `HEAD is ${head.out.trim()} after checkout, expected ${e.commit}`;
  return null;
}

async function syncOne(opts, e, timeoutMs) {
  const dir = inside(opts.sourceDir, path.join(opts.sourceDir, e.dir));
  const st = await cloneState(dir);
  if (st.state === 'present' && st.head === e.commit) return { status: 'ok', note: 'already at its commit' };
  if (st.state === 'not-a-clone') return { status: 'failed', note: `${e.dir} exists but is not a git clone; left alone` };
  if (st.state === 'broken') return { status: 'failed', note: `${e.dir} is a broken clone (${st.why}); left alone` };
  if (st.state === 'present') {
    const origin = await originOf(dir);
    if (!sameRepo(origin, e.repo)) return { status: 'failed', note: `${e.dir} is a clone of ${origin}, not ${e.repo}; left alone` };
    const dirty = await isDirty(dir);
    if (dirty) return { status: 'failed', note: `${e.dir} has local changes (${dirty}); left alone` };
    const err = await fetchCheckout(dir, e, timeoutMs);
    return err ? { status: 'failed', note: `update failed, clone left at ${st.head.slice(0, 10)}: ${err}` } : { status: 'updated', note: `${st.head.slice(0, 10)} -> ${e.commit.slice(0, 10)}` };
  }
  // Missing: build in .partial-<dir>, rename when verified.
  const partial = inside(opts.sourceDir, path.join(opts.sourceDir, `.partial-${e.dir}`));
  if (fs.existsSync(partial)) recycle(opts, partial);
  const init = await run('git', ['init', '--quiet', '--template=', partial], { timeoutMs: 30000 });
  if (init.code !== 0) return { status: 'failed', note: `git init failed: ${init.err.trim()}` };
  for (const [k, v] of [['core.hooksPath', NULL_HOOKS], ['core.longpaths', 'true'], ['credential.helper', ''], ['submodule.recurse', 'false']]) {
    await git(['-C', partial, 'config', k, v], { timeoutMs: 15000 });
  }
  await git(['-C', partial, 'remote', 'add', 'origin', e.repo], { timeoutMs: 15000 });
  const err = await fetchCheckout(partial, e, timeoutMs);
  if (err) return { status: 'failed', note: `${err} (partial folder .partial-${e.dir} left, removed on the next sync)` };
  fs.renameSync(partial, dir);
  return { status: 'cloned', note: `at ${e.commit.slice(0, 10)}` };
}

function selected(opts, man) {
  let es = man.entries.filter((e) => e.repo && e.commit && !e.shares);
  if (opts.only) es = es.filter((e) => opts.only.includes(e.id) || opts.only.includes(e.dir));
  if (opts.order) {
    const rank = (e) => { const i = opts.order.findIndex((o) => (o.endsWith('_') ? e.id.startsWith(o) : e.id === o)); return i < 0 ? 1e6 : i; };
    es.sort((a, b) => rank(a) - rank(b) || a.id.localeCompare(b.id));
  }
  return es;
}

// Clone order when time or space is short: the author's priority list (B-091).
const PRIORITY = ['create', 'kubejs', 'jade', 'bettercombat', 'sophisticatedcore', 'sophisticatedbackpacks', 'effortlessbuilding', 'terrastorage', 'zbb', 'tooltipoverhaul', 'create_', 'createaddition', 'dynamictrees', 'ftbquests'];

async function cmdSync(opts) {
  const man = loadManifest(opts);
  fs.mkdirSync(opts.sourceDir, { recursive: true });
  const es = selected({ ...opts, order: PRIORITY }, man);
  const timeoutMs = (opts.timeoutMin || 15) * 60000;
  const tally = {};
  console.log(`sync: ${es.length} clones to check`);
  for (const e of es) {
    let r;
    try { r = await syncOne(opts, e, timeoutMs); } catch (err) { r = { status: 'failed', note: err.message }; }
    tally[r.status] = (tally[r.status] || 0) + 1;
    console.log(`${r.status.padEnd(8)} ${e.dir} (${e.match}${e.ref ? ` ${e.ref}` : ''}): ${r.note}`);
  }
  for (const e of man.entries.filter((x) => x.shares && (!opts.only || opts.only.includes(x.id)))) console.log(`shared   ${e.id}: same repository and commit as ${e.shares}, in ${e.dir}`);
  for (const e of man.entries.filter((x) => !x.repo || !x.commit)) if (!opts.only || opts.only.includes(e.id)) console.log(`skipped  ${e.id}: ${e.match} (${e.how.slice(0, 140)})`);
  console.log(`sync done: ${Object.entries(tally).map(([k, v]) => `${k} ${v}`).join(', ') || 'nothing to do'}`);
  return tally.failed ? 1 : 0;
}

async function cmdCheck(opts) {
  const mods = loadMods(opts);
  const man = loadManifest(opts);
  const byId = new Map(man.entries.map((e) => [e.id, e]));
  let problems = 0;
  for (const m of mods) {
    if (opts.only && !opts.only.includes(m.id)) continue;
    const why = needsResolve(m, byId.get(m.id));
    if (why) { problems++; console.log(`stale    ${m.id}: manifest out of date (${why}): run node tools/sources.js update`); }
  }
  for (const e of selected(opts, man)) {
    const dir = inside(opts.sourceDir, path.join(opts.sourceDir, e.dir));
    const st = await cloneState(dir);
    let line;
    if (st.state === 'present' && st.head === e.commit) {
      const dirty = opts.dirty ? await isDirty(dir) : null;
      line = dirty ? `modified ${e.dir}: ${dirty}` : null;
    } else if (st.state === 'present') line = `wrong    ${e.dir}: at ${st.head.slice(0, 10)}, manifest says ${e.commit.slice(0, 10)} (${e.ref})`;
    else line = `${st.state.padEnd(8)} ${e.dir}${st.why ? `: ${st.why}` : ''}`;
    if (line) { problems++; console.log(line); } else if (opts.verbose) console.log(`ok       ${e.dir} (${e.match} ${e.ref})`);
  }
  if (fs.existsSync(opts.sourceDir)) {
    for (const d of fs.readdirSync(opts.sourceDir)) if (d.startsWith('.partial-')) { problems++; console.log(`partial  ${d}: an unfinished clone; the next sync removes it`); }
  }
  const n = selected(opts, man).length;
  console.log(problems ? `check: ${problems} problem(s) among ${n} clones` : `check: all ${n} clones at their manifest commits`);
  return problems ? 1 : 0;
}

async function cmdUpdate(opts) {
  const results = await cmdResolve(opts);
  if (!results.length) { console.log('update: no installed version changed'); return cmdCheck(opts); }
  const ids = results.map((r) => r.id);
  return cmdSync({ ...opts, only: ids });
}

function dirSize(p) {
  let total = 0;
  const stack = [p];
  while (stack.length) {
    const d = stack.pop();
    let ents;
    try { ents = fs.readdirSync(d, { withFileTypes: true }); } catch { continue; }
    for (const ent of ents) {
      const f = path.join(d, ent.name);
      if (ent.isDirectory()) stack.push(f); else { try { total += fs.lstatSync(f).size; } catch {} }
    }
  }
  return total;
}
function cmdSizes(opts) {
  const rows = [];
  for (const d of fs.existsSync(opts.sourceDir) ? fs.readdirSync(opts.sourceDir) : []) rows.push([d, dirSize(path.join(opts.sourceDir, d))]);
  rows.sort((a, b) => b[1] - a[1]);
  const mb = (n) => (n / 1048576).toFixed(1).padStart(8) + ' MB';
  for (const [d, n] of rows) console.log(`${mb(n)}  ${d}`);
  console.log(`${mb(rows.reduce((s, r) => s + r[1], 0))}  total in ${rows.length} folders`);
  return 0;
}

// ---------- CLI ----------

function parseArgs(argv) {
  const opts = { ...DEFAULTS };
  const args = [...argv];
  opts.cmd = args.shift();
  while (args.length) {
    const a = args.shift();
    if (a === '--all') opts.all = true;
    else if (a === '--unsettled') opts.unsettled = true;
    else if (a === '--only') opts.only = args.shift().split(',').map((s) => s.trim()).filter(Boolean);
    else if (a === '--timeout-min') opts.timeoutMin = Number(args.shift());
    else if (a === '--jobs') opts.jobs = Number(args.shift());
    else if (a === '--dirty') opts.dirty = true;
    else if (a === '--verbose') opts.verbose = true;
    else if (a === '--root') { const r = path.resolve(args.shift()); Object.assign(opts, { root: r, manifest: path.join(r, 'reference', 'sources.json'), sourceDir: path.join(r, 'reference', 'source'), modlist: path.join(r, 'reference', 'modlist.csv'), meta: path.join(r, 'reference', 'mod-meta.json'), index: path.join(r, 'minecraft', 'mods', '.index') }); }
    else throw new Error(`unknown option ${a}`);
  }
  return opts;
}

async function main(argv) {
  const opts = parseArgs(argv);
  fs.mkdirSync(NULL_HOOKS, { recursive: true });
  switch (opts.cmd) {
    case 'resolve': await cmdResolve(opts); return 0;
    case 'sync': return cmdSync(opts);
    case 'check': return cmdCheck(opts);
    case 'update': return cmdUpdate(opts);
    case 'sizes': return cmdSizes(opts);
    default:
      console.log('usage: node tools/sources.js resolve|sync|check|update|sizes [--only id,id] [--all] [--timeout-min N] [--dirty] [--verbose]');
      return opts.cmd ? 2 : 0;
  }
}

module.exports = { versionCore, matchTag, pickBranch, branchCandidates, mcBranchScore, otherMcName, declares, normRepo, inside, dirFor, parseCsv, needsResolve, syncOne, cloneState, cmdCheck, main };
if (require.main === module) main(process.argv.slice(2)).then((c) => process.exit(c), (e) => { console.error(`sources: ${e.stack || e.message}`); process.exit(1); });
