// Tests for tools/mod-scout.js (B-076): the window sorting, the cache rule and the scoring and gate,
// on made-up records. No network, no state folder.
// Run with: node tools/test-mod-scout.js
'use strict'
const assert = require('assert')
const path = require('path')
const { tempDirTillExit } = require('./temp.js')
const fs = require('fs')
const S = require('./mod-scout.js')

const cfg = JSON.parse(fs.readFileSync(path.join(__dirname, 'mod-scout.json'), 'utf8'))
let passed = 0
const step = (name, fn) => {
  fn()
  passed++
  console.log(`ok - ${name}`)
}
const DAY = 86400000
const NOW = Date.parse('2026-11-27T12:00:00Z')
const d = (days) => new Date(NOW - days * DAY).toISOString()
const CREATE = 'LNytGWDc'
const KUBEJS = 'umyGl7zF'

// A pack with Create (enabled) and a disabled mod; nothing else.
const pack = {
  byProject: new Map([[CREATE, { name: 'Create', enabled: true, library: false }], ['DISABLED', { name: 'Old Mod', enabled: false, library: false }]]),
  byKey: new Map([['create', { name: 'Create', enabled: true }], ['installedmod', { name: 'Installed Mod', enabled: true }]]),
}

// A well-kept record; tests change one thing at a time.
function mod(over = {}) {
  const base = {
    project_id: 'P1', slug: 'some-mod', title: 'Some Mod', author: 'someone', author_id: 'A1',
    description: 'Does a thing.', categories: ['technology'], client_side: 'required', server_side: 'required',
    downloads: 50000, follows: 200, date_created: d(400), date_modified: d(2), disclosure_types: [], lane: 'port',
    v: { count: 3, first: d(10), latest: d(3), latest_type: 'release', deps: [] },
    p: { body_len: 2000, body: 'A long, careful description.', gallery: 4, source_url: 'https://example.org/src', issues_url: 'https://example.org/issues', wiki_url: null, license: 'MIT', game_versions: 3, loaders: ['neoforge'], versions_total: 20 },
  }
  return { ...base, ...over, v: { ...base.v, ...(over.v || {}) }, p: { ...base.p, ...(over.p || {}) } }
}
const ctx = (over = {}) => ({ cfg, pack, now: NOW, depNames: {}, authors: { A1: [{ id: 'P1', downloads: 50000 }, { id: 'P2', downloads: 200000 }] }, ...over })
const score = (m, c) => S.scoreMod(m, ctx(c))
const hasTag = (r, t) => r.fit.some((f) => f.tag === t)

step('window: new projects by creation date, older ones above the port floor', () => {
  const since = NOW - 30 * DAY
  const until = NOW
  const hits = [
    { project_id: 'new', date_created: d(5), downloads: 3 },
    { project_id: 'edge-in', date_created: new Date(since).toISOString(), downloads: 3 },
    { project_id: 'edge-out', date_created: new Date(until).toISOString(), downloads: 3 },
    { project_id: 'old-big', date_created: d(400), downloads: 20000 },
    { project_id: 'old-small', date_created: d(400), downloads: 500 },
  ]
  const got = S.windowCandidates(hits, since, until, 10000).map((c) => `${c.project_id}:${c.lane}`)
  assert.deepStrictEqual(got, ['new:new', 'edge-in:new', 'old-big:port?'])
})

step('classify: a port needs its first 1.21.1 NeoForge build inside the window', () => {
  const since = NOW - 30 * DAY
  const until = NOW - 1 * DAY
  assert.deepStrictEqual(S.classify({ lane: 'port?' }, { count: 2, first: d(10) }, since, until), { lane: 'port' })
  assert.match(S.classify({ lane: 'port?' }, { count: 2, first: d(40) }, since, until).drop, /update only/)
  assert.match(S.classify({ lane: 'port?' }, { count: 2, first: d(0) }, since, until).drop, /after the window/)
  assert.match(S.classify({ lane: 'new' }, { count: 0 }, since, until).drop, /no build/)
  assert.deepStrictEqual(S.classify({ lane: 'new' }, { count: 1, first: d(400) }, since, until), { lane: 'new' })
})

step('cache: an entry holds only while fetched after the project last changed', () => {
  assert.strictEqual(S.freshFor({ at: d(1) }, { date_modified: d(2) }), true)
  assert.strictEqual(S.freshFor({ at: d(3) }, { date_modified: d(2) }), false)
  assert.strictEqual(S.freshFor(undefined, { date_modified: d(2) }), false)
})

step('versions: first and latest builds; a dependency takes its type from the newest build that names it', () => {
  const v = S.summarizeVersions([
    { date_published: d(9), version_number: '1', version_type: 'beta', dependencies: [{ project_id: 'X', dependency_type: 'required' }, { project_id: 'Y', dependency_type: 'optional' }] },
    { date_published: d(3), version_number: '2', version_type: 'release', dependencies: [{ project_id: 'X', dependency_type: 'optional' }] },
  ])
  assert.strictEqual(v.first, d(9))
  assert.strictEqual(v.latest_name, '2')
  assert.deepStrictEqual(v.deps, [{ project_id: 'X', type: 'optional' }, { project_id: 'Y', type: 'optional' }])
  assert.deepStrictEqual(S.summarizeVersions(null), { count: 0 })
})

step('a well-kept port scores high and is shortlisted', () => {
  const r = score(mod())
  assert.ok(r.score >= 60, `score ${r.score}`)
  assert.strictEqual(r.tier, 'consider')
  assert.strictEqual(r.kind, 'content')
})

step('AI disclosure is a label, never points (the author, 2026-11-27)', () => {
  const plain = score(mod())
  const ai = score(mod({ disclosure_types: ['ai_content_code', 'ai_content_assets'] }))
  assert.strictEqual(ai.score, plain.score)
  assert.ok(hasTag(ai, 'AI disclosed'))
})

step('a port with no other popular work by its author leans on its own record', () => {
  const r = score(mod(), { authors: { A1: [{ id: 'P1', downloads: 50000 }] } })
  assert.ok(r.parts.some((x) => /own record stands in/.test(x.label)), JSON.stringify(r.parts))
  const fresh = score(mod({ lane: 'new', date_created: d(10) }), { authors: { A1: [{ id: 'P1', downloads: 50000 }] } })
  assert.ok(!fresh.parts.some((x) => /own record/.test(x.label)), 'new projects never use their own record')
})

step('a project moved to Modrinth with a long version list counts as established', () => {
  const r = score(mod({ date_created: d(40), p: { versions_total: 300 } }))
  assert.ok(r.parts.some((x) => /moved to Modrinth recently/.test(x.label)))
})

step('the lower bar is for Create and KubeJS addons, not for mods that merely use a pack mod', () => {
  // well made but little traction: between the two bars (about 51)
  const weak = { downloads: 2000, follows: 10, p: { body_len: 1600, versions_total: 6 }, v: { count: 1, latest: d(30) } }
  const createAddon = score(mod({ ...weak, title: 'Create: Gears', v: { ...weak.v, deps: [{ project_id: CREATE, type: 'required' }] } }), { authors: {} })
  assert.ok(createAddon.score >= cfg.tiers.consider_related && createAddon.score < cfg.tiers.consider, `score ${createAddon.score}`)
  assert.strictEqual(createAddon.tier, 'consider')
  const kubeAddon = score(mod({ ...weak, v: { ...weak.v, deps: [{ project_id: KUBEJS, type: 'optional' }] } }), { authors: {} })
  assert.strictEqual(kubeAddon.tier, 'consider')
  pack.byProject.set('USED', { name: 'Used Mod', enabled: true, library: false })
  const user = score(mod({ ...weak, v: { ...weak.v, deps: [{ project_id: 'USED', type: 'optional' }] } }), { authors: {} })
  pack.byProject.delete('USED')
  assert.notStrictEqual(user.tier, 'consider')
})

step('decoration-led content is tagged and has the normal bar (the verdict judges novelty)', () => {
  const r = score(mod({ categories: ['decoration', 'utility'] }))
  assert.ok(hasTag(r, 'decoration-led'))
  assert.strictEqual(r.tier, r.score >= cfg.tiers.consider ? 'consider' : r.score >= cfg.tiers.maybe ? 'maybe' : 'below')
  const deco = score(mod({ title: 'Create: Pretty Sails', categories: ['decoration'], downloads: 300, follows: 2, v: { deps: [{ project_id: CREATE, type: 'required' }] } }), { authors: {} })
  assert.ok(!deco.related, 'a decoration-led Create addon gets no lower bar')
})

step('the gate: an addon for a mod the pack lacks, and a server plugin, are set aside', () => {
  const addon = score(mod({ v: { deps: [{ project_id: 'GUNS', type: 'required' }] } }), { depNames: { GUNS: { title: 'Gun Mod', slug: 'gun-mod', categories: ['equipment'] } } })
  assert.strictEqual(addon.tier, 'offfit')
  assert.deepStrictEqual(addon.needs, ['Gun Mod'])
  const createKin = score(mod({ title: 'Create: Sky Rails', v: { deps: [{ project_id: CREATE, type: 'required' }, { project_id: 'AERO', type: 'required' }] } }), { depNames: { AERO: { title: 'Create Aeronautics', slug: 'create-aeronautics', categories: ['technology'] } } })
  assert.notStrictEqual(createKin.tier, 'offfit', 'a Create addon that needs another Create mod stays in')
  assert.ok(hasTag(createKin, 'needs Create Aeronautics too'))
  const plugin = score(mod({ categories: ['technology', 'paper'] }))
  assert.strictEqual(plugin.tier, 'offfit')
  const lib = score(mod({ v: { deps: [{ project_id: 'LIB', type: 'required' }] } }), { depNames: { LIB: { title: 'Aquarius Libs', slug: 'aquarius-libs', categories: [] } } })
  assert.notStrictEqual(lib.tier, 'offfit', 'a missing library is a tag, not a misfit')
})

step('dependency types: incompatible and optional Create get no addon bar; incompatible pack mods are a clash', () => {
  const weak = { downloads: 2000, follows: 10, p: { body_len: 1600, versions_total: 6 }, v: { count: 1, latest: d(30) } }
  const incompat = score(mod({ ...weak, v: { ...weak.v, deps: [{ project_id: CREATE, type: 'incompatible' }] } }), { authors: {} })
  assert.ok(!hasTag(incompat, 'create addon'))
  assert.ok(hasTag(incompat, 'incompatible with Create (in the pack)'))
  assert.notStrictEqual(incompat.tier, 'consider', `tier ${incompat.tier}, score ${incompat.score}`)
  const optional = score(mod({ ...weak, v: { ...weak.v, deps: [{ project_id: CREATE, type: 'optional' }] } }), { authors: {} })
  assert.ok(hasTag(optional, 'create compat'))
  assert.notStrictEqual(optional.tier, 'consider', 'optional Create is compat, not an addon')
  pack.byProject.set('USED', { name: 'Used Mod', enabled: true, library: false })
  const clash = score(mod({ v: { deps: [{ project_id: 'USED', type: 'incompatible' }] } }))
  pack.byProject.delete('USED')
  assert.ok(hasTag(clash, 'incompatible with Used Mod (in the pack)'))
  assert.ok(!clash.fit.some((f) => /^uses /.test(f.tag)), 'an incompatible mod is never "uses"')
  assert.strictEqual(clash.tier, 'consider', 'a clash is for the verdict to weigh (rule 1, replacements), not the gate')
})

step('a required mod that is disabled in the pack is a warning, not a misfit', () => {
  const r = score(mod({ v: { deps: [{ project_id: 'DISABLED', type: 'required' }] } }))
  assert.ok(hasTag(r, 'needs Old Mod (disabled in the pack)'))
  assert.notStrictEqual(r.tier, 'offfit')
  const lib = score(mod({ v: { deps: [{ project_id: 'XLIB', type: 'required' }] } }), { depNames: { XLIB: { title: 'ExperienceLib', slug: 'experiencelib', categories: [] } } })
  assert.notStrictEqual(lib.tier, 'offfit', 'a name ending in Lib is a library')
})

step('a new project in an old window gets no "established" points; a port does', () => {
  const fresh = score(mod({ lane: 'new', date_created: d(300) }))
  assert.ok(!fresh.parts.some((x) => /days old/.test(x.label)), JSON.stringify(fresh.parts))
  const port = score(mod())
  assert.ok(port.parts.some((x) => x.label === `project over ${cfg.quality.maintenance.established_days} days old`))
})

step('theme words match whole words only', () => {
  const textures = score(mod({ description: 'Animated block sprites for every ore.' }))
  assert.ok(!textures.fit.some((f) => /^theme/.test(f.tag)), JSON.stringify(textures.fit))
  const wisps = score(mod({ description: 'Wisps guard your items.' }))
  assert.ok(hasTag(wisps, 'theme: wisps'))
})

step('installed mods are scored and flagged, so backfills can check the scout against past picks', () => {
  const r = score(mod({ slug: 'installed-mod', title: 'Installed Mod' }))
  assert.deepStrictEqual(r.installed, { name: 'Installed Mod', enabled: true })
})

step('daily runs never reuse a folder: a second run the same minute gets its own label', () => {
  const st = tempDirTillExit('mod-scout-test-')
  const t = Date.parse('2026-11-28T12:30:41Z')
  assert.strictEqual(S.dailyLabel(st, t), 'daily-2026-11-28T1230')
  fs.mkdirSync(path.join(st, 'runs', 'daily-2026-11-28T1230'), { recursive: true })
  assert.strictEqual(S.dailyLabel(st, t), 'daily-2026-11-28T1230-2')
  fs.mkdirSync(path.join(st, 'runs', 'daily-2026-11-28T1230-2'))
  assert.strictEqual(S.dailyLabel(st, t), 'daily-2026-11-28T1230-3')
})

step('client-only mods are QoL', () => {
  const r = score(mod({ server_side: 'unsupported', categories: ['decoration'] }))
  assert.strictEqual(r.kind, 'qol')
  assert.ok(!hasTag(r, 'decoration-led'))
})

console.log(`\n${passed} passed`)
