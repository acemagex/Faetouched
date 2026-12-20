#!/usr/bin/env node
'use strict'
// Mod scout (B-076): finds Modrinth mods that became available for Minecraft 1.21.1 on NeoForge,
// scores them without AI, and leaves the shortlist for Claude's verdict lines (the rules are in
// knowledge/maintainer/mod-scout.md). "New for our version" means a new project, or an older one
// whose FIRST 1.21.1 NeoForge build landed in the window (a port); plain updates are dropped.
//
//   node tools/mod-scout.js window --since 2026-09-28 --until 2026-10-28 [--label 2026-10]
//   node tools/mod-scout.js daily               the scheduled run: everything since the last daily run
//   node tools/mod-scout.js score --label <run>  rescore a run offline (after a config change)
//   node tools/mod-scout.js shortlist --label <run> [--all]   mods that need a verdict, as JSON
//   node tools/mod-scout.js page --label <run>   check the run's verdicts and write the page's data
//   node tools/mod-scout.js runs                 list the runs
//
// Options: --state <dir> (default: minecraft/local/mod-scout in the main folder, git-ignored),
// --config <file> (default: tools/mod-scout.json), --fresh (refetch the project listing).
// Network: Modrinth's public API only, with a generic User-Agent. Caches in the state folder
// (listing, versions, details, authors) make later runs and offline rescoring cheap.
const fs = require('node:fs')
const path = require('node:path')
const { execFileSync } = require('node:child_process')

const ROOT = path.resolve(__dirname, '..')
const API = 'https://api.modrinth.com/v2'
const UA = 'mod-survey-script/0.1' // generic on purpose: never the pack's or the author's name
const DAY = 86400000
const CREATE_ID = 'LNytGWDc'
const KUBEJS_ID = 'umyGl7zF'
const CHECKPOINTS = [7, 14, 30]
const OVERLAP_MS = 6 * 3600000
// Version summaries are stamped with their format: 2 takes each dependency's type from the newest
// build that names it; unstamped entries let "required" win across builds (all but a few fetched
// before 2026-11-28; the few fetched by the newest-build rule before the stamp are refetched once).
const VERSIONS_FMT = 2
const REPORTED_KEEP_DAYS = 60
const BOM = String.fromCharCode(0xfeff)
const FACETS = JSON.stringify([['versions:1.21.1'], ['categories:neoforge'], ['project_type:mod']])

// ---------- small helpers ----------

function parseArgs(argv) {
  const o = { _: [] }
  for (let i = 0; i < argv.length; i++) {
    const a = argv[i]
    if (a.startsWith('--')) {
      const k = a.slice(2)
      const next = argv[i + 1]
      o[k] = next !== undefined && !next.startsWith('--') ? argv[++i] : true
    } else o._.push(a)
  }
  return o
}
const readJson = (f) => {
  const s = fs.readFileSync(f, 'utf8')
  return JSON.parse(s.startsWith(BOM) ? s.slice(1) : s)
}
function writeJson(f, v) {
  fs.mkdirSync(path.dirname(f), { recursive: true })
  const tmp = `${f}.tmp`
  fs.writeFileSync(tmp, JSON.stringify(v, null, 1) + '\n')
  fs.renameSync(tmp, f)
}
const sleep = (ms) => new Promise((r) => setTimeout(r, ms))
const enc = encodeURIComponent
const log = (...a) => console.error(...a)
const iso = (t) => new Date(t).toISOString()
const parseDate = (s, name) => {
  const t = Date.parse(s)
  if (!Number.isFinite(t)) throw new Error(`--${name} <YYYY-MM-DD> is required`)
  return t
}

function mainFolder() {
  try {
    const common = execFileSync('git', ['rev-parse', '--git-common-dir'], { cwd: ROOT, encoding: 'utf8' }).trim()
    return path.dirname(path.resolve(ROOT, common))
  } catch {
    return ROOT
  }
}
const stateDir = (o) => path.resolve(o.state || path.join(mainFolder(), 'minecraft/local/mod-scout'))
const loadConfig = (o) => readJson(o.config ? path.resolve(o.config) : path.join(ROOT, 'tools/mod-scout.json'))
const cacheFile = (st, name) => path.join(st, 'cache', name)
const loadCache = (st, name) => (fs.existsSync(cacheFile(st, name)) ? readJson(cacheFile(st, name)) : {})
const saveCache = (st, name, v) => writeJson(cacheFile(st, name), v)
const runDir = (st, label) => path.join(st, 'runs', label)

let calls = 0
async function get(url, tries = 6) {
  for (let t = 0; t < tries; t++) {
    let res
    try {
      res = await fetch(url, { headers: { 'User-Agent': UA } })
    } catch {
      await sleep(2000 * (t + 1))
      continue
    }
    calls++
    if (res.status === 429) {
      const reset = Number(res.headers.get('x-ratelimit-reset') || 10)
      log(`429, waiting ${reset}s`)
      await sleep((reset + 1) * 1000)
      continue
    }
    if (res.status >= 500) {
      await sleep(2000 * (t + 1))
      continue
    }
    if (res.status === 404) return null
    if (!res.ok) throw new Error(`${res.status} ${url}`)
    const remaining = Number(res.headers.get('x-ratelimit-remaining'))
    if (Number.isFinite(remaining) && remaining < 15) {
      const reset = Number(res.headers.get('x-ratelimit-reset') || 5)
      await sleep((reset + 1) * 1000)
    }
    return res.json()
  }
  throw new Error(`gave up after ${tries} tries: ${url}`)
}

async function pool(items, n, fn) {
  let i = 0
  await Promise.all(
    Array.from({ length: n }, async () => {
      while (i < items.length) {
        const k = i++
        await fn(items[k], k)
      }
    }),
  )
}

// ---------- the pack ----------

function parseCsvLine(line) {
  const out = []
  let cur = ''
  let q = false
  for (let i = 0; i < line.length; i++) {
    const ch = line[i]
    if (q) {
      if (ch === '"' && line[i + 1] === '"') {
        cur += '"'
        i++
      } else if (ch === '"') q = false
      else cur += ch
    } else if (ch === '"') q = true
    else if (ch === ',') {
      out.push(cur)
      cur = ''
    } else cur += ch
  }
  out.push(cur)
  return out
}
const norm = (s) => String(s || '').toLowerCase().replace(/[^a-z0-9]/g, '')

function loadPack(repo) {
  const text = fs.readFileSync(path.join(repo, 'reference/modlist.csv'), 'utf8')
  const lines = (text.startsWith(BOM) ? text.slice(1) : text).split(/\r?\n/).filter(Boolean)
  const head = parseCsvLine(lines[0])
  const mods = lines.slice(1).map((l) => Object.fromEntries(parseCsvLine(l).map((v, i) => [head[i], v])))
  const meta = readJson(path.join(repo, 'reference/mod-meta.json'))
  const libProjects = new Set(meta.filter((m) => m.modrinth && (m.modrinth.categories || []).includes('library')).map((m) => m.project_id))
  const byProject = new Map()
  const byKey = new Map()
  for (const m of mods) {
    const rec = { name: m.name, enabled: m.enabled === 'True', library: libProjects.has(m.project_id) }
    if (m.source === 'modrinth' && m.project_id) byProject.set(m.project_id, rec)
    byKey.set(norm(m.name), rec)
    for (const id of m.mod_ids.split(/[;| ]+/).filter(Boolean)) byKey.set(norm(id), rec)
  }
  for (const m of meta) {
    const rec = { name: m.name, enabled: !!m.enabled }
    if (m.modrinth && m.modrinth.slug) byKey.set(norm(m.modrinth.slug), rec)
    if (m.modrinth && m.modrinth.title) byKey.set(norm(m.modrinth.title), rec)
  }
  return { byProject, byKey, count: mods.length }
}
function matchInstalled(c, pack) {
  return pack.byProject.get(c.project_id) || pack.byKey.get(norm(c.slug)) || pack.byKey.get(norm(c.title)) || null
}

// ---------- fetching, with caches ----------

const slimHit = (h) => ({
  project_id: h.project_id, slug: h.slug, title: h.title, author: h.author, author_id: h.author_id,
  description: h.description, categories: h.categories || [], client_side: h.client_side, server_side: h.server_side,
  downloads: h.downloads, follows: h.follows, icon_url: h.icon_url, date_created: h.date_created,
  date_modified: h.date_modified, license: h.license, disclosure_types: h.disclosure_types || [],
  gallery_count: (h.gallery || []).length,
})

// Every mod with a 1.21.1 build and a NeoForge build (not necessarily the same build), newest first.
async function listing(st, maxAgeHours) {
  const f = cacheFile(st, 'projects.json')
  if (fs.existsSync(f)) {
    const j = readJson(f)
    if (Date.now() - Date.parse(j.fetched) < maxAgeHours * 3600000) return j
  }
  const byId = new Map()
  let total = Infinity
  for (let offset = 0; offset < total; offset += 100) {
    const j = await get(`${API}/search?facets=${enc(FACETS)}&index=newest&limit=100&offset=${offset}`)
    if (!j || !Array.isArray(j.hits)) throw new Error(`search failed at offset ${offset}`)
    total = j.total_hits
    for (const h of j.hits) byId.set(h.project_id, slimHit(h))
    if (offset % 5000 === 0) log(`  listing ${offset}/${total}`)
    if (j.hits.length < 100) break
  }
  if (byId.size < total * 0.98) throw new Error(`listing incomplete: ${byId.size} of ${total}`)
  const out = { fetched: iso(Date.now()), total, hits: [...byId.values()] }
  writeJson(f, out)
  return out
}

// A cached entry holds while it was fetched after the project last changed.
const freshFor = (entry, hit) => !!entry && Date.parse(entry.at) >= Date.parse(hit.date_modified)

function summarizeVersions(vs) {
  if (!vs || !vs.length) return { count: 0 }
  const sorted = [...vs].sort((a, b) => Date.parse(a.date_published) - Date.parse(b.date_published))
  const latest = sorted[sorted.length - 1]
  // Each dependency takes its type from the newest build that names it (a dependency dropped from
  // the newest build keeps its type from the last build that named it).
  const deps = new Map()
  for (const v of [...sorted].reverse()) for (const d of v.dependencies || []) if (d.project_id && !deps.has(d.project_id)) deps.set(d.project_id, d.dependency_type)
  return {
    count: vs.length,
    first: sorted[0].date_published,
    latest: latest.date_published,
    latest_name: latest.version_number,
    latest_type: latest.version_type,
    deps: [...deps].map(([project_id, type]) => ({ project_id, type })),
  }
}

async function versionsFor(st, hits, force = new Set()) {
  const cache = loadCache(st, 'versions.json')
  const todo = hits.filter((h) => force.has(h.project_id) || !freshFor(cache[h.project_id], h))
  log(`versions: ${hits.length - todo.length} cached, ${todo.length} to fetch`)
  const vq = `loaders=${enc('["neoforge"]')}&game_versions=${enc('["1.21.1"]')}`
  let n = 0
  await pool(todo, 6, async (h) => {
    const at = iso(Date.now())
    cache[h.project_id] = { at, fmt: VERSIONS_FMT, v: summarizeVersions(await get(`${API}/project/${h.project_id}/version?${vq}`)) }
    if (++n % 500 === 0) {
      saveCache(st, 'versions.json', cache)
      log(`  versions ${n}/${todo.length}`)
    }
  })
  saveCache(st, 'versions.json', cache)
  return cache
}

const slimProject = (p) => ({
  body_len: (p.body || '').length, body: (p.body || '').slice(0, 6000), gallery: (p.gallery || []).length,
  source_url: p.source_url, issues_url: p.issues_url, wiki_url: p.wiki_url, license: p.license && p.license.id,
  game_versions: (p.game_versions || []).length, loaders: p.loaders, versions_total: (p.versions || []).length,
})

async function detailsFor(st, hits) {
  const cache = loadCache(st, 'details.json')
  const todo = hits.filter((h) => !freshFor(cache[h.project_id], h))
  log(`details: ${hits.length - todo.length} cached, ${todo.length} to fetch`)
  for (let i = 0; i < todo.length; i += 80) {
    const chunk = todo.slice(i, i + 80)
    const at = iso(Date.now())
    const ps = await get(`${API}/projects?ids=${enc(JSON.stringify(chunk.map((c) => c.project_id)))}`)
    for (const p of ps || []) cache[p.id] = { at, p: slimProject(p) }
  }
  saveCache(st, 'details.json', cache)
  return cache
}

async function depNamesFor(st, ids) {
  const cache = loadCache(st, 'depnames.json')
  const todo = ids.filter((id) => !cache[id] || Date.now() - Date.parse(cache[id].at) > 30 * DAY)
  for (let i = 0; i < todo.length; i += 80) {
    const at = iso(Date.now())
    const ps = await get(`${API}/projects?ids=${enc(JSON.stringify(todo.slice(i, i + 80)))}`)
    for (const p of ps || []) cache[p.id] = { at, title: p.title, slug: p.slug, categories: p.categories }
  }
  saveCache(st, 'depnames.json', cache)
  return cache
}

async function authorsFor(st, ids) {
  const cache = loadCache(st, 'authors.json')
  const todo = ids.filter((id) => !cache[id] || Date.now() - Date.parse(cache[id].at) > 7 * DAY)
  log(`authors: ${ids.length - todo.length} cached, ${todo.length} to fetch`)
  await pool(todo, 6, async (id) => {
    const at = iso(Date.now())
    const ps = await get(`${API}/user/${id}/projects`)
    cache[id] = { at, list: (ps || []).map((p) => ({ id: p.id, downloads: p.downloads })) }
  })
  saveCache(st, 'authors.json', cache)
  return cache
}

// ---------- the window ----------

// Sorts listing hits into candidates for [since, until): new projects, and older ones above the
// port floor that may have had their first 1.21.1 NeoForge build in the window.
function windowCandidates(hits, since, until, portFloor) {
  const out = []
  for (const h of hits) {
    const created = Date.parse(h.date_created)
    if (created >= since && created < until) out.push({ ...h, lane: 'new' })
    else if (created < since && h.downloads >= portFloor) out.push({ ...h, lane: 'port?' })
  }
  return out
}

// Decides each candidate with its version summary: kept (lane fixed) or dropped with a reason.
function classify(c, v, since, until) {
  if (!v || !v.count) return { drop: 'no build for 1.21.1 + NeoForge together' }
  if (c.lane === 'new') return { lane: 'new' }
  const first = Date.parse(v.first)
  if (first < since) return { drop: 'update only (already on 1.21.1 NeoForge before the window)' }
  if (first >= until) return { drop: 'first 1.21.1 NeoForge build came after the window' }
  return { lane: 'port' }
}

// Fetches what scoring needs for the kept candidates and writes the run.
async function enrichRun(st, label, meta, cands, cfg) {
  const pack = loadPack(ROOT)
  const drops = { ...(meta.drops || {}) }
  const drop = (why) => (drops[why] = (drops[why] || 0) + 1)
  const vcache = await versionsFor(st, cands)
  const live = []
  for (const c of cands) {
    const r = classify(c, vcache[c.project_id] && vcache[c.project_id].v, meta.since_t, meta.until_t)
    if (r.drop) drop(r.drop)
    else live.push({ ...c, lane: r.lane, v: vcache[c.project_id].v })
  }
  // Old-format summaries let "required" win across builds; 7 of 300 sampled projects read
  // differently by the newest build (all required -> optional). Only a required dependency can
  // differ, so refetch just the kept mods that have one.
  const old = live.filter((c) => vcache[c.project_id].fmt !== VERSIONS_FMT && (c.v.deps || []).some((d) => d.type === 'required'))
  if (old.length) {
    const fresh = await versionsFor(st, old, new Set(old.map((c) => c.project_id)))
    for (const c of old) c.v = fresh[c.project_id].v
    // A project deleted or emptied mid-run has no builds left: drop it rather than score nothing.
    for (let i = live.length - 1; i >= 0; i--) if (!live[i].v.count) {
      drop('no build for 1.21.1 + NeoForge together')
      live.splice(i, 1)
    }
  }
  const dcache = await detailsFor(st, live)
  for (const c of live) c.p = dcache[c.project_id] ? dcache[c.project_id].p : null
  const depIds = new Set()
  for (const c of live) for (const d of c.v.deps || []) if (!pack.byProject.has(d.project_id)) depIds.add(d.project_id)
  const names = await depNamesFor(st, [...depIds])
  const acache = await authorsFor(st, [...new Set(live.map((c) => c.author_id).filter(Boolean))])
  const depNames = {}
  for (const id of depIds) if (names[id]) depNames[id] = { title: names[id].title, slug: names[id].slug, categories: names[id].categories }
  const authors = {}
  for (const c of live) if (c.author_id && acache[c.author_id]) authors[c.author_id] = acache[c.author_id].list
  const { since_t, until_t, ...rest } = meta
  const run = { ...rest, label, made: iso(Date.now()), port_floor: cfg.port_min_downloads, drops, mods: live, depNames, authors }
  writeJson(path.join(runDir(st, label), 'run.json'), run)
  return run
}

async function windowCmd(o) {
  const since = parseDate(o.since, 'since')
  const until = o.until ? parseDate(o.until, 'until') : Date.now()
  const label = o.label || `${iso(since).slice(0, 10)}_${iso(until).slice(0, 10)}`
  const st = stateDir(o)
  const cfg = loadConfig(o)
  const L = await listing(st, o.fresh ? 0 : 20)
  const cands = windowCandidates(L.hits, since, until, cfg.port_min_downloads)
  const tally = {
    listed: L.hits.length,
    new_projects: cands.filter((c) => c.lane === 'new').length,
    older_above_port_floor: cands.filter((c) => c.lane === 'port?').length,
  }
  log(`window ${label}: ${tally.new_projects} new, ${tally.older_above_port_floor} older to check`)
  await enrichRun(st, label, { kind: 'window', since: iso(since), until: iso(until), since_t: since, until_t: until, tally }, cands, cfg)
  const rep = scoreRun(st, label, cfg)
  console.log(JSON.stringify({ label, tally, drops: rep.drops, tiers: rep.tiers, installed: rep.installed_count, calls }, null, 1))
}

// ---------- the daily run ----------

// One folder per run, never reused: a second run on the same day must not overwrite the first's shortlist.
function dailyLabel(st, until) {
  const base = `daily-${iso(until).slice(0, 16).replace(':', '')}`
  let label = base
  for (let n = 2; fs.existsSync(runDir(st, label)); n++) label = `${base}-${n}`
  return label
}

async function dailyCmd(o) {
  const st = stateDir(o)
  const cfg = loadConfig(o)
  const sfile = path.join(st, 'daily.json')
  const S = fs.existsSync(sfile) ? readJson(sfile) : { last_until: null, watch: {}, reported: {} }
  const until = Date.now()
  // Windows overlap by 6 hours, for anything Modrinth's search shows late; what a run has
  // already judged (reported ports and new projects, the watch list) is skipped.
  const since = S.last_until ? Date.parse(S.last_until) - OVERLAP_MS : until - DAY
  const label = dailyLabel(st, until)
  const L = await listing(st, 0)
  const byId = new Map(L.hits.map((h) => [h.project_id, h]))
  const window = windowCandidates(L.hits, since, until, cfg.port_min_downloads)
  // New projects wait on the watch list: day-one traction says nothing, so they're scored at 7, 14 and 30 days.
  let watched = 0
  for (const c of window) if (c.lane === 'new' && !S.reported[c.project_id] && !S.watch[c.project_id]) {
    S.watch[c.project_id] = { title: c.title, created: c.date_created, done: [] }
    watched++
  }
  const cands = window.filter((c) => c.lane === 'port?' && !S.reported[c.project_id])
  const due = {}
  for (const [id, w] of Object.entries(S.watch)) {
    const h = byId.get(id)
    const age = (until - Date.parse(w.created)) / DAY
    const point = CHECKPOINTS.filter((p) => age >= p && !w.done.includes(p)).pop()
    if (!h) {
      if (age > CHECKPOINTS[CHECKPOINTS.length - 1] + 1) delete S.watch[id]
      continue
    }
    if (point) {
      cands.push({ ...h, lane: 'new', checkpoint: point })
      due[id] = point
    }
  }
  const tally = { listed: L.hits.length, newly_watched: watched, watch_list: Object.keys(S.watch).length, due_from_watch: Object.keys(due).length, older_above_port_floor: window.filter((c) => c.lane === 'port?').length }
  // Watched projects carry lane 'new', so classify keeps them whenever they have a build.
  const meta = { kind: 'daily', since: iso(since), until: iso(until), since_t: since, until_t: until, tally }
  const run = await enrichRun(st, label, meta, cands, cfg)
  const rep = scoreRun(st, label, cfg)
  const tierOf = new Map(rep.mods.map((m) => [m.id, m.tier]))
  for (const [id, point] of Object.entries(due)) {
    const w = S.watch[id]
    if (!w) continue
    w.done.push(point)
    if (tierOf.get(id) === 'consider') {
      S.reported[id] = label
      delete S.watch[id]
    } else if (point === CHECKPOINTS[CHECKPOINTS.length - 1]) delete S.watch[id]
  }
  // A port is judged once, at its first build, whatever its tier.
  for (const m of rep.mods) if (m.lane === 'port') S.reported[m.id] = label
  // A port's first build and a project's creation fall in one window only, so old entries can go.
  for (const [id, l] of Object.entries(S.reported)) {
    const t = Date.parse(`${String(l).slice(6, 16)}T00:00:00Z`)
    if (Number.isFinite(t) && until - t > REPORTED_KEEP_DAYS * DAY) delete S.reported[id]
  }
  S.last_until = iso(until)
  writeJson(sfile, S)
  console.log(JSON.stringify({ label, tally, drops: rep.drops, tiers: rep.tiers, shortlist: rep.tiers.consider, calls, mods: run.mods.length }, null, 1))
}

// ---------- score ----------

const clamp01 = (x) => Math.max(0, Math.min(1, x))
const logScale = (v, zero, full) => clamp01((Math.log10(Math.max(v, 0) + 1) - Math.log10(zero + 1)) / (Math.log10(full + 1) - Math.log10(zero + 1)))
const OPEN_LICENSES = /^(MIT|Apache|LGPL|GPL|MPL|BSD|CC0|Unlicense|ISC|Zlib|AGPL|EUPL|CC-BY)/i

// Scores one enriched mod. Pure: everything it needs is passed in, so tests can call it.
function scoreMod(c, ctx) {
  const { cfg, pack, now, depNames, authors } = ctx
  const Q = cfg.quality
  const cats = c.categories || []
  const parts = []
  const add = (group, label, pts) => {
    if (pts) parts.push({ group, label, pts: Math.round(pts * 10) / 10 })
  }
  const p = c.p || { body_len: 0, body: '', gallery: 0, versions_total: 0, game_versions: 0 }
  const v = c.v

  // traction: new projects are judged by their monthly rate (age floored), ports by lifetime counts
  const age = Math.max(0, (now - Date.parse(c.lane === 'new' ? c.date_created : v.first)) / DAY)
  let dl = c.downloads
  let fo = c.follows
  if (c.lane === 'new') {
    const k = 30 / Math.max(age, Q.traction.young_floor_days)
    dl *= k
    fo *= k
  }
  add('traction', `downloads ${c.downloads}${c.lane === 'new' ? ` (about ${Math.round(dl)} a month)` : ' (lifetime)'}`, Q.traction.downloads * logScale(dl, Q.traction.dl_zero, Q.traction.dl_full))
  add('traction', `follows ${c.follows}${c.lane === 'new' ? ` (about ${Math.round(fo)} a month)` : ' (lifetime)'}`, Q.traction.follows * logScale(fo, Q.traction.fo_zero, Q.traction.fo_full))

  // care
  if (p.source_url) add('care', 'source code public', Q.care.source)
  if (p.gallery >= 3) add('care', `${p.gallery} gallery images`, Q.care.gallery3)
  else if (p.gallery >= 1) add('care', `${p.gallery} gallery image(s)`, Q.care.gallery1)
  if (p.body_len >= Q.care.body_long) add('care', `long description (${p.body_len} chars)`, Q.care.body_long_pts)
  else if (p.body_len >= Q.care.body_mid) add('care', `description ${p.body_len} chars`, Q.care.body_mid_pts)
  if (p.issues_url || p.wiki_url) add('care', 'issue tracker or wiki', Q.care.tracker_or_wiki)
  if (p.license && OPEN_LICENSES.test(p.license)) add('care', `open licence (${p.license})`, Q.care.open_license)

  // maintenance
  if (p.versions_total >= 15) add('maintenance', `${p.versions_total} versions in all`, Q.maintenance.versions15)
  else if (p.versions_total >= 5) add('maintenance', `${p.versions_total} versions in all`, Q.maintenance.versions5)
  if (v.latest_type === 'release') add('maintenance', '1.21.1 NeoForge build is a release', Q.maintenance.release_build)
  if (v.count >= 2) add('maintenance', `${v.count} builds for 1.21.1 NeoForge`, Q.maintenance.several_builds)
  if ((now - Date.parse(v.latest)) / DAY <= 14) add('maintenance', 'updated in the last 14 days', Q.maintenance.recent)
  // "Established" is for ports: a new project is new in its window, however old it is when a backfill runs.
  const est = Q.maintenance.established_days
  if (c.lane === 'port' && (now - Date.parse(c.date_created)) / DAY >= est) add('maintenance', `project over ${est} days old`, Q.maintenance.established)
  else if (Q.maintenance.migrated_versions && p.versions_total >= Q.maintenance.migrated_versions) add('maintenance', `${p.versions_total} versions: moved to Modrinth recently, not new`, Q.maintenance.established)

  // author: the author's other work, or for a port its own record when that's stronger
  const list = authors[c.author_id]
  if (list) {
    const others = list.filter((x) => x.id !== c.project_id)
    const otherDl = others.reduce((s, x) => s + (x.downloads || 0), 0)
    const hits = others.filter((x) => x.downloads >= Q.author.hit_downloads).length
    const ptsFor = (d, h) => Q.author.downloads * logScale(d, Q.author.dl_zero, Q.author.dl_full) + Math.min(h * Q.author.per_hit, Q.author.max_hits)
    const own = c.lane === 'port' && Q.author.own_record_for_ports ? ptsFor(c.downloads, c.downloads >= Q.author.hit_downloads ? 1 : 0) : 0
    if (own > ptsFor(otherDl, hits)) add('author', `own record stands in for the author's (${c.downloads} downloads)`, own)
    else {
      add('author', `author's other projects: ${otherDl} downloads`, Q.author.downloads * logScale(otherDl, Q.author.dl_zero, Q.author.dl_full))
      add('author', `${hits} other projects over ${Q.author.hit_downloads} downloads`, Math.min(hits * Q.author.per_hit, Q.author.max_hits))
    }
  }

  // penalties (AI disclosure is a label only: its weights are 0 by the author's call)
  const disc = c.disclosure_types || []
  for (const k of ['ai_content_code', 'ai_content_assets', 'ai_content_text']) if (disc.includes(k)) add('penalty', `discloses ${k.replace('ai_content_', 'AI ')}`, Q.penalties[k])
  if (p.body_len < Q.penalties.short_body) add('penalty', `very short description (${p.body_len} chars)`, Q.penalties.short_body_pts)
  if (c.lane === 'new' && p.game_versions >= Q.penalties.version_spray) add('penalty', `new project listing ${p.game_versions} game versions`, Q.penalties.version_spray_pts)

  const total = Math.max(0, Math.min(100, Math.round(parts.reduce((s, x) => s + x.pts, 0))))
  const groups = {}
  for (const x of parts) groups[x.group] = Math.round(((groups[x.group] || 0) + x.pts) * 10) / 10

  // fit tags and the gate
  const F = cfg.fit
  const text = `${c.title}\n${c.description}\n${p.body}`
  const fit = []
  // Dependency types matter: "required" makes an addon, "optional" is compat, "incompatible" is a clash.
  const deps = v.deps || []
  const depOf = (id, types) => deps.find((d) => d.project_id === id && types.includes(d.type))
  const LINKS = ['required', 'optional']
  const titleCreate = /^create\b|\bcreate:/i.test(c.title)
  const createFamily = !!depOf(CREATE_ID, ['required']) || titleCreate
  if (depOf(CREATE_ID, ['required'])) fit.push({ tag: 'create addon', kind: 'good' })
  else if (titleCreate) fit.push({ tag: 'create (by name)', kind: 'good' })
  else if (depOf(CREATE_ID, ['optional'])) fit.push({ tag: 'create compat', kind: 'good' })
  const kubejs = !!depOf(KUBEJS_ID, LINKS)
  if (kubejs || /\bkubejs\b/i.test(text)) fit.push({ tag: 'kubejs', kind: 'good' })
  if (/\bEMI\b/.test(text)) fit.push({ tag: 'EMI', kind: 'good' })
  // The pack's record for a dependency, enabled or not: by project ID, else by its name or slug.
  const packMod = (d) => {
    if (pack.byProject.has(d.project_id)) return pack.byProject.get(d.project_id)
    const dn = depNames[d.project_id]
    return (dn && matchInstalled({ project_id: d.project_id, slug: dn.slug, title: dn.title }, pack)) || null
  }
  const integ = deps.filter((d) => {
    const rec = LINKS.includes(d.type) && d.project_id !== CREATE_ID && d.project_id !== KUBEJS_ID ? packMod(d) : null
    return rec && rec.enabled && !rec.library
  }).map((d) => packMod(d).name)
  if (integ.length) fit.push({ tag: `uses ${integ.slice(0, 4).join(', ')}`, kind: 'good' })
  for (const d of deps) if (d.type === 'incompatible') {
    const rec = packMod(d)
    if (rec && rec.enabled) fit.push({ tag: `incompatible with ${rec.name} (in the pack)`, kind: 'clash' })
  }
  const missing = []
  for (const d of deps) if (d.type === 'required') {
    const rec = packMod(d)
    if (rec && rec.enabled) continue
    const dn = depNames[d.project_id] || {}
    missing.push({ title: rec ? rec.name : dn.title || d.project_id, categories: dn.categories || [], disabled: !!rec, library: !!(rec && rec.library) })
  }
  const isLib = (m) => m.library || m.categories.includes('library') || /\blibs?\b|lib$|\blibrary\b|\bapi\b|\bcore\b/i.test(m.title)
  // A disabled pack mod can be switched back on: a warning for the verdict, never a misfit.
  const needDisabled = missing.filter((m) => m.disabled).map((m) => m.title)
  const needLibs = missing.filter((m) => !m.disabled && isLib(m)).map((m) => m.title)
  const needMods = missing.filter((m) => !m.disabled && !isLib(m)).map((m) => m.title)
  if (needDisabled.length) fit.push({ tag: `needs ${needDisabled.slice(0, 3).join(', ')} (disabled in the pack)`, kind: 'warn' })
  if (needLibs.length) fit.push({ tag: `needs ${needLibs.slice(0, 3).join(', ')}`, kind: 'warn' })
  const misfit = []
  const createParents = needMods.filter((t) => /^create\b/i.test(t))
  const otherParents = needMods.filter((t) => !/^create\b/i.test(t))
  if (createParents.length && createFamily) fit.push({ tag: `needs ${createParents.slice(0, 2).join(', ')} too`, kind: 'warn' })
  const needOther = createFamily ? otherParents : needMods
  if (needOther.length) misfit.push(`addon for ${needOther.slice(0, 2).map((t) => `${t} (not in the pack)`).join(', ')}`)
  const offCats = cats.filter((k) => F.off_categories.includes(k))
  const contentCats = cats.filter((k) => F.content_categories.includes(k))
  if (offCats.length && !contentCats.length && !createFamily) misfit.push(`server or social tool (${offCats.join(', ')})`)
  const pluginCats = cats.filter((k) => F.plugin_platforms.includes(k))
  if (pluginCats.length) misfit.push(`server plugin (also for ${pluginCats.slice(0, 2).join(', ')})`)
  const kind = (contentCats.length || cats.includes('game-mechanics') || createFamily) && c.server_side !== 'unsupported' ? 'content' : 'qol'
  for (const m of misfit) fit.push({ tag: m, kind: 'clash' })
  const tm = text.match(new RegExp(`\\b(${F.theme_words.join('|')})\\b`, 'i'))
  if (tm) fit.push({ tag: `theme: ${tm[1].toLowerCase()}`, kind: 'good' })
  for (const k of ['decoration', 'magic', 'technology', 'worldgen', 'mobs', 'food', 'storage', 'transportation', 'adventure', 'equipment', 'optimization', 'utility', 'game-mechanics', 'management']) if (cats.includes(k)) fit.push({ tag: k, kind: 'cat' })
  for (const [k, re] of Object.entries(F.clash)) if (new RegExp(re, 'i').test(text)) fit.push({ tag: k, kind: 'clash' })
  if (c.server_side === 'unsupported') fit.push({ tag: 'client only', kind: 'cat' })
  if (disc.length) fit.push({ tag: 'AI disclosed', kind: 'warn' })

  // decoration-led content (blocks with no substance category): the verdict judges novelty
  const D = F.decoration_led
  const decorLed = !!(D && kind === 'content' && cats.includes('decoration') && !cats.some((k) => D.substance.includes(k)))
  if (decorLed) fit.push({ tag: 'decoration-led', kind: 'cat' })
  const via = cfg.tiers.related_via || ['create', 'kubejs', 'integrations']
  const related = !(decorLed && D.no_related_bar) && !!(
    (via.includes('create') && createFamily) ||
    (via.includes('kubejs') && kubejs) ||
    (via.includes('integrations') && integ.length))
  const bar = decorLed ? D.consider : cfg.tiers.consider
  let tier
  if (misfit.length) tier = total >= cfg.tiers.maybe ? 'offfit' : 'below'
  else if (total >= bar || (related && total >= cfg.tiers.consider_related)) tier = 'consider'
  else tier = total >= cfg.tiers.maybe ? 'maybe' : 'below'
  const installed = matchInstalled(c, pack)

  return {
    id: c.project_id, slug: c.slug, title: c.title, author: c.author, description: c.description,
    url: `https://modrinth.com/mod/${c.slug}`, icon: c.icon_url, lane: c.lane, age_days: Math.round(age),
    created: c.date_created, first_1211: v.first, latest_build: v.latest, builds: v.count, latest_type: v.latest_type,
    downloads: c.downloads, follows: c.follows, license: p.license,
    categories: cats.filter((x) => !['neoforge', 'forge', 'fabric', 'quilt'].includes(x)),
    client_side: c.client_side, server_side: c.server_side, disclosure: disc,
    score: total, groups, parts, fit, tier, related, misfit, kind,
    needs: missing.map((m) => m.title),
    installed: installed ? { name: installed.name, enabled: installed.enabled } : null,
    checkpoint: c.checkpoint || null,
  }
}

function scoreRun(st, label, cfg) {
  const run = readJson(path.join(runDir(st, label), 'run.json'))
  const pack = loadPack(ROOT)
  const now = Date.parse(run.made)
  const drops = { ...run.drops }
  const drop = (why) => (drops[why] = (drops[why] || 0) + 1)
  const mods = []
  for (const c of run.mods) {
    if (!c.p) {
      drop('no project details')
      continue
    }
    if (cfg.drop_libraries && (c.categories || []).includes('library')) {
      drop('library')
      continue
    }
    mods.push(scoreMod(c, { cfg, pack, now, depNames: run.depNames, authors: run.authors }))
  }
  mods.sort((x, y) => y.score - x.score)
  const tiers = { consider: 0, maybe: 0, offfit: 0, below: 0 }
  for (const m of mods) if (!m.installed) tiers[m.tier]++
  const rep = {
    label, kind: run.kind, since: run.since, until: run.until, made: run.made, scored: iso(Date.now()),
    port_floor: run.port_floor, tally: run.tally, drops, tiers, installed_count: mods.filter((m) => m.installed).length, mods,
  }
  writeJson(path.join(runDir(st, label), 'report.json'), rep)
  return rep
}

function scoreCmd(o) {
  if (!o.label) throw new Error('--label <run> is required')
  const rep = scoreRun(stateDir(o), o.label, loadConfig(o))
  console.log(JSON.stringify({ label: rep.label, drops: rep.drops, tiers: rep.tiers, installed: rep.installed_count }, null, 1))
}

// ---------- verdicts and the page ----------

// What Claude needs to write a verdict line: the shortlist (or with --all every scored mod not in the pack).
function shortlistCmd(o) {
  if (!o.label) throw new Error('--label <run> is required')
  const st = stateDir(o)
  const rep = readJson(path.join(runDir(st, o.label), 'report.json'))
  const run = readJson(path.join(runDir(st, o.label), 'run.json'))
  const body = new Map(run.mods.map((c) => [c.project_id, (c.p && c.p.body) || '']))
  const plain = (s) => s.replace(/!\[[^\]]*\]\([^)]*\)/g, '').replace(/<[^>]+>/g, ' ').replace(/\[([^\]]*)\]\([^)]*\)/g, '$1').replace(/\s+/g, ' ').trim()
  const pick = rep.mods.filter((m) => !m.installed && (o.all ? true : m.tier === 'consider'))
  const out = pick.map((m) => ({
    slug: m.slug, title: m.title, kind: m.kind, score: m.score, lane: m.lane, age_days: m.age_days,
    downloads: m.downloads, follows: m.follows, categories: m.categories, client_side: m.client_side, server_side: m.server_side,
    tags: m.fit.map((f) => f.tag), needs: m.needs, ai: m.disclosure.length > 0,
    description: m.description, page: plain(body.get(m.id) || '').slice(0, 1500), url: m.url,
  }))
  console.log(JSON.stringify({ label: rep.label, since: rep.since, until: rep.until, count: out.length, mods: out }, null, 1))
}

const CALLS = { yes: 'Consider', maybe: 'Maybe', no: 'Skip' }

// Checks runs/<label>/verdicts.json ({slug: {call: yes|maybe|no, text}}) against the report, then
// writes the page's data: page/data/<label>.json and page/data/index.json, and copies the page.
function pageCmd(o) {
  if (!o.label) throw new Error('--label <run> is required')
  const st = stateDir(o)
  const dir = runDir(st, o.label)
  const rep = readJson(path.join(dir, 'report.json'))
  const vfile = path.join(dir, 'verdicts.json')
  const verdicts = fs.existsSync(vfile) ? readJson(vfile) : {}
  const bySlug = new Map(rep.mods.map((m) => [m.slug, m]))
  const problems = []
  for (const [slug, x] of Object.entries(verdicts)) {
    if (!bySlug.has(slug)) problems.push(`verdict for unknown slug ${slug}`)
    else if (!CALLS[x.call]) problems.push(`${slug}: call must be yes, maybe or no (got ${x.call})`)
    else if (!x.text || x.text.length > 400) problems.push(`${slug}: text missing or over 400 characters`)
  }
  if (problems.length) {
    console.error(problems.join('\n'))
    process.exitCode = 1
    return
  }
  const shortlisted = rep.mods.filter((m) => !m.installed && m.tier === 'consider')
  const missing = shortlisted.filter((m) => !verdicts[m.slug]).length
  const slimMod = (m) => {
    const x = verdicts[m.slug]
    const keepParts = m.tier === 'consider' || m.installed || !!x
    return {
      slug: m.slug, title: m.title, author: m.author, url: m.url, icon: m.icon, description: m.description,
      lane: m.lane, age_days: m.age_days, created: m.created, first_1211: m.first_1211, downloads: m.downloads, follows: m.follows,
      score: m.score, groups: m.groups, parts: keepParts ? m.parts : undefined, tier: m.tier, kind: m.kind,
      fit: m.fit, categories: m.categories, disclosure: m.disclosure, installed: m.installed, checkpoint: m.checkpoint,
      verdict: x ? { call: x.call, label: CALLS[x.call], text: x.text } : null,
    }
  }
  const calls = { yes: 0, maybe: 0, no: 0 }
  for (const m of shortlisted) if (verdicts[m.slug]) calls[verdicts[m.slug].call]++
  const data = {
    label: rep.label, kind: rep.kind, since: rep.since, until: rep.until, made: rep.made, port_floor: rep.port_floor || null,
    tally: rep.tally, drops: rep.drops, tiers: rep.tiers, calls, missing_verdicts: missing,
    installed_count: rep.installed_count, mods: rep.mods.map(slimMod),
  }
  const pdir = path.join(st, 'page')
  writeJson(path.join(pdir, 'data', `${rep.label}.json`), data)
  const ifile = path.join(pdir, 'data', 'index.json')
  const index = fs.existsSync(ifile) ? readJson(ifile) : { runs: [] }
  index.runs = index.runs.filter((r) => r.label !== rep.label)
  index.runs.push({ label: rep.label, kind: rep.kind, since: rep.since, until: rep.until, made: rep.made, shortlisted: shortlisted.length, consider: calls.yes })
  index.runs.sort((a, b) => Date.parse(b.until) - Date.parse(a.until))
  index.updated = iso(Date.now())
  writeJson(ifile, index)
  fs.copyFileSync(path.join(ROOT, 'tools/mod-scout-page/index.html'), path.join(pdir, 'index.html'))
  console.log(JSON.stringify({ label: rep.label, shortlisted: shortlisted.length, calls, missing_verdicts: missing, page: pdir, files: ['index.html', 'data/index.json', `data/${rep.label}.json`] }, null, 1))
}

function runsCmd(o) {
  const st = stateDir(o)
  const base = path.join(st, 'runs')
  const labels = fs.existsSync(base) ? fs.readdirSync(base) : []
  for (const l of labels.sort()) {
    const f = path.join(base, l, 'report.json')
    if (!fs.existsSync(f)) {
      console.log(`${l}: not scored`)
      continue
    }
    const r = readJson(f)
    const v = fs.existsSync(path.join(base, l, 'verdicts.json')) ? Object.keys(readJson(path.join(base, l, 'verdicts.json'))).length : 0
    console.log(`${l}: ${r.kind} ${r.since.slice(0, 10)} to ${r.until.slice(0, 10)}, shortlist ${r.tiers.consider}, verdicts ${v}`)
  }
}

// ---------- main ----------

module.exports = { windowCandidates, classify, scoreMod, freshFor, summarizeVersions, parseCsvLine, dailyLabel }

if (require.main === module) {
  const o = parseArgs(process.argv.slice(2))
  const run = { window: windowCmd, daily: dailyCmd, score: scoreCmd, shortlist: shortlistCmd, page: pageCmd, runs: runsCmd }[o._[0]]
  if (!run) {
    console.error('usage: node tools/mod-scout.js window|daily|score|shortlist|page|runs [options] (see the header)')
    process.exit(2)
  }
  Promise.resolve(run(o)).catch((e) => {
    console.error('mod-scout failed:', e.message)
    process.exit(1)
  })
}
