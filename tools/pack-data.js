#!/usr/bin/env node
// Pack data generator (prototype, proposal knowledge/archive/proposals/recipe-pipeline.md):
// one data file in, the pack's recipes, tags and names out.
//
//   node tools/pack-data.js build   <data.json> --out <folder>     write the generated files
//   node tools/pack-data.js check   <data.json> --out <folder>     exit 1 if the folder is not what build would write
//   node tools/pack-data.js lint    <data.json> [--data <folder>]  every ID used is declared here or in the game's dumps
//   node tools/pack-data.js compare <data.json> --data <folder> [--scripts <folder>] [--report <file.md>]
//                                   the generated recipes, tags and names against the game's export and the
//                                   current KubeJS scripts, and the recipe graph with and without the swap
//
//   --data <folder>     the project folder whose minecraft/local/ holds the game's export (the main folder,
//                       from a worktree)
//   --scripts <folder>  the project folder whose minecraft/kubejs/ scripts are compared (default: this repository)
//
// Writes, under --out:
//   data/<namespace>/recipe/<path>.json      one file per recipe; the path is the recipe's ID
//   data/<ns>/tags/<item|block>/<path>.json  one file per tag, { "replace": false, "values": [...] }
//   assets/<namespace>/lang/en_us.json       names
//   manifest.json                            what was generated, for a reader and for the stale check
//
// The data file (format 1):
//   namespace   every ID without a colon belongs to it; every recipe ID is <namespace>:<id>
//   crafting    "kubejs" or "minecraft": the serializer of shaped and shapeless recipes
//   classes     { <class>: { forms, defaultForms?, recipes?, entries } }
//                 forms     { <form>: { kind: item|block|fluid, id, name, tags?, blockTags? } }
//                 entries   { <key>: { ...fields, forms?: [<form>] } }   each field is a {placeholder}; so is {key}
//                 recipes   recipes written once per entry: "needs": [<form>] keeps the entries that have those
//                           forms, "if": "<field>" the entries that have that field
//   things      single things: { kind, id, name, tags?, blockTags? }
//   recipes     single recipes
//
//   A tag written "+c:ingots/tin" is also filed under its parent: c:ingots gets "#c:ingots/tin".
//   "tags" are item tags (a block's are its item's); "blockTags" are block tags.
//
//   Recipe kinds ("kind"), with "id" and:
//     cook       out, in, xp          a smelting and a blasting recipe: <id>_smelting, <id>_blasting
//     smelting, blasting  out, in, xp, time?
//     shaped     out, pattern, key
//     shapeless  out, in[]
//     pressing   out, in              (Create)
//     cutting    out, in, time?       (Create; 100 ticks unless given)
//     crushing   out[], in, time      (Create)
//     mixing     out, in[]            (Create; no heat)
//     raw        json                 any recipe as the game reads it, for types with no kind yet
//   Stacks: "id", "9x id", "75% id" (a chance), "250mb id" (a fluid), "#tag" (an input only).
'use strict'
const fs = require('node:fs')
const path = require('node:path')
const vm = require('node:vm')

const REPO = path.resolve(__dirname, '..')
const readJson = (file) => JSON.parse(fs.readFileSync(file, 'utf8'))

class DataError extends Error {}
const fail = (where, msg) => { throw new DataError(`${where}: ${msg}`) }

const ID_PATH = /^[a-z0-9_.-]+(\/[a-z0-9_.-]+)*$/
const FULL_ID = /^[a-z0-9_.-]+:[a-z0-9_.-]+(\/[a-z0-9_.-]+)*$/

// --- Placeholders ----------------------------------------------------------------------------

/** Replaces every {field} in every string of a value; an unknown field is an error, never an empty string. */
function fill(value, fields, where) {
  if (typeof value === 'string') return value.replace(/\{([A-Za-z0-9_]+)\}/g, (_, k) => (k in fields ? String(fields[k]) : fail(where, `no field "${k}" for "${value}"`)))
  if (Array.isArray(value)) return value.map((v) => fill(v, fields, where))
  if (value && typeof value === 'object') return Object.fromEntries(Object.entries(value).map(([k, v]) => [k, fill(v, fields, where)]))
  return value
}

function onlyKeys(obj, allowed, where) {
  for (const k of Object.keys(obj)) if (!allowed.includes(k)) fail(where, `unknown key "${k}" (allowed: ${allowed.join(', ')})`)
}

// --- Stacks ----------------------------------------------------------------------------------

/** "9x id", "75% id", "250mb id", "#tag", "id": the parts, with the namespace added to a bare ID. */
function parseStack(ns, text, where) {
  if (typeof text !== 'string') fail(where, `expected a stack such as "9x id", got ${JSON.stringify(text)}`)
  const m = /^(?:(\d+)x |(\d+(?:\.\d+)?)% |(\d+)mb )?(#?)(\S+)$/.exec(text)
  if (!m) fail(where, `cannot read the stack "${text}"`)
  const id = m[5].includes(':') ? m[5] : `${ns}:${m[5]}`
  if (!FULL_ID.test(id)) fail(where, `"${id}" is not a valid ID`)
  const s = { id, tag: m[4] === '#' }
  if (m[1]) s.count = Number(m[1])
  if (m[2]) s.chance = Number(m[2]) / 100
  if (m[3]) s.amount = Number(m[3])
  if (s.count === 0 || s.amount === 0 || (s.chance !== undefined && (s.chance <= 0 || s.chance > 1))) fail(where, `"${text}" has an amount that makes no sense`)
  return s
}

/** One ingredient; an amount on it is an error unless the caller repeats it. */
function ingredient(ns, text, where) {
  const s = parseStack(ns, text, where)
  if (s.chance !== undefined || s.amount !== undefined) fail(where, `an input cannot have a chance or a fluid amount: "${text}"`)
  return { json: s.tag ? { tag: s.id } : { item: s.id }, count: s.count ?? 1 }
}

const single = (ns, text, where) => {
  const i = ingredient(ns, text, where)
  if (i.count !== 1) fail(where, `this input takes one item, not "${text}"`)
  return i.json
}

/** A list of ingredients, "3x id" written three times, as Create and shapeless crafting list them. */
function ingredients(ns, list, where) {
  if (!Array.isArray(list) || !list.length) fail(where, '"in" must be a list with at least one input')
  return list.flatMap((t) => { const i = ingredient(ns, t, where); return Array.from({ length: i.count }, () => ({ ...i.json })) })
}

/** A vanilla result: always with its count. */
function result(ns, text, where) {
  const s = parseStack(ns, text, where)
  if (s.tag || s.chance !== undefined || s.amount !== undefined) fail(where, `this output is a plain item stack, not "${text}"`)
  return { id: s.id, count: s.count ?? 1 }
}

/** A Create result: a count only above one, a chance, or a fluid amount. */
function createResult(ns, text, where) {
  const s = parseStack(ns, text, where)
  if (s.tag) fail(where, `an output cannot be a tag: "${text}"`)
  if (s.amount !== undefined) return { id: s.id, amount: s.amount }
  return { id: s.id, ...(s.count > 1 ? { count: s.count } : {}), ...(s.chance !== undefined ? { chance: s.chance } : {}) }
}

// --- Recipe kinds ----------------------------------------------------------------------------
// Each kind returns [{ suffix, json }]. The JSON is what the game writes back for that recipe type,
// defaults included (checked against the export of 2026-11-10 for the types the metals use).

const number = (v, where, name) => (typeof v === 'number' && v >= 0 ? v : fail(where, `"${name}" must be a number`))

function cooking(type, ticks) {
  return (r, c) => [{
    suffix: '',
    json: { type: `minecraft:${type}`, category: 'misc', cookingtime: r.time === undefined ? ticks : number(r.time, c.where, 'time'), experience: number(r.xp, c.where, 'xp'), ingredient: single(c.ns, r.in, c.where), result: result(c.ns, r.out, c.where) },
  }]
}

const KINDS = {
  smelting: { keys: ['out', 'in', 'xp', 'time'], make: cooking('smelting', 200) },
  blasting: { keys: ['out', 'in', 'xp', 'time'], make: cooking('blasting', 100) },
  cook: {
    keys: ['out', 'in', 'xp'],
    make: (r, c) => [
      { suffix: '_smelting', json: cooking('smelting', 200)(r, c)[0].json },
      { suffix: '_blasting', json: cooking('blasting', 100)(r, c)[0].json },
    ],
  },
  shaped: {
    keys: ['out', 'pattern', 'key'],
    make: (r, c) => {
      if (!Array.isArray(r.pattern) || !r.pattern.length || r.pattern.some((row) => typeof row !== 'string' || row.length !== r.pattern[0].length)) fail(c.where, '"pattern" must be rows of equal length')
      if (!r.key || typeof r.key !== 'object') fail(c.where, '"key" must name each letter of the pattern')
      const letters = new Set(r.pattern.join('').replace(/ /g, ''))
      for (const l of letters) if (!(l in r.key)) fail(c.where, `the pattern uses "${l}", which "key" does not name`)
      for (const l of Object.keys(r.key)) if (!letters.has(l)) fail(c.where, `"key" names "${l}", which the pattern does not use`)
      const key = Object.fromEntries(Object.entries(r.key).map(([l, t]) => [l, single(c.ns, t, c.where)]))
      return [{ suffix: '', json: { type: c.crafting === 'minecraft' ? 'minecraft:crafting_shaped' : 'kubejs:shaped', category: 'misc', key, pattern: r.pattern, result: result(c.ns, r.out, c.where) } }]
    },
  },
  shapeless: {
    keys: ['out', 'in'],
    make: (r, c) => [{ suffix: '', json: { type: c.crafting === 'minecraft' ? 'minecraft:crafting_shapeless' : 'kubejs:shapeless', category: 'misc', ingredients: ingredients(c.ns, r.in, c.where), result: result(c.ns, r.out, c.where) } }],
  },
  pressing: {
    keys: ['out', 'in'],
    make: (r, c) => [{ suffix: '', json: { type: 'create:pressing', ingredients: [single(c.ns, r.in, c.where)], results: [createResult(c.ns, r.out, c.where)] } }],
  },
  cutting: {
    keys: ['out', 'in', 'time'],
    make: (r, c) => [{ suffix: '', json: { type: 'create:cutting', ingredients: [single(c.ns, r.in, c.where)], processing_time: r.time === undefined ? 100 : number(r.time, c.where, 'time'), results: [createResult(c.ns, r.out, c.where)] } }],
  },
  crushing: {
    keys: ['out', 'in', 'time'],
    make: (r, c) => {
      if (!Array.isArray(r.out) || !r.out.length) fail(c.where, '"out" must be a list with at least one output')
      return [{ suffix: '', json: { type: 'create:crushing', ingredients: [single(c.ns, r.in, c.where)], processing_time: number(r.time, c.where, 'time'), results: r.out.map((t) => createResult(c.ns, t, c.where)) } }]
    },
  },
  mixing: {
    keys: ['out', 'in'],
    make: (r, c) => [{ suffix: '', json: { type: 'create:mixing', ingredients: ingredients(c.ns, r.in, c.where), results: (Array.isArray(r.out) ? r.out : [r.out]).map((t) => createResult(c.ns, t, c.where)) } }],
  },
  raw: {
    keys: ['json'],
    make: (r, c) => {
      if (!r.json || typeof r.json !== 'object' || typeof r.json.type !== 'string') fail(c.where, '"json" must be a recipe with a "type"')
      return [{ suffix: '', json: r.json }]
    },
  },
}

// --- Generation ------------------------------------------------------------------------------

/**
 * Reads a data file's content and returns everything it generates:
 *   things   [{ kind, id, name, from }]
 *   recipes  Map of full recipe ID -> JSON
 *   tags     Map of "<item|block>|<tag>" -> values, in the order written
 *   lang     { key: name }
 * Throws a DataError naming the entry at fault.
 */
function generate(data) {
  onlyKeys(data, ['format', 'namespace', 'crafting', 'classes', 'things', 'recipes'], 'the data file')
  if (data.format !== 1) fail('the data file', `"format" is ${JSON.stringify(data.format)}; this generator reads format 1`)
  const ns = data.namespace
  if (typeof ns !== 'string' || !/^[a-z0-9_.-]+$/.test(ns)) fail('the data file', '"namespace" is missing or not a valid namespace')
  const crafting = data.crafting ?? 'kubejs'
  if (crafting !== 'kubejs' && crafting !== 'minecraft') fail('the data file', '"crafting" must be "kubejs" or "minecraft"')

  const things = []
  const thingIds = new Map()
  const tags = new Map()
  const recipes = new Map()

  const addTag = (registry, tag, value, where) => {
    if (!FULL_ID.test(tag)) fail(where, `"${tag}" is not a valid tag (write it with its namespace)`)
    const k = `${registry}|${tag}`
    if (!tags.has(k)) tags.set(k, [])
    if (!tags.get(k).includes(value)) tags.get(k).push(value)
  }
  const tagThing = (registry, list, id, where) => {
    if (list === undefined) return
    if (!Array.isArray(list)) fail(where, 'tags must be a list')
    for (const t of list) {
      const filed = t.startsWith('+')
      const tag = filed ? t.slice(1) : t
      addTag(registry, tag, id, where)
      if (filed) {
        const cut = tag.lastIndexOf('/')
        if (cut < 0) fail(where, `"${t}" has no parent tag to be filed under`)
        addTag(registry, tag.slice(0, cut), `#${tag}`, where)
      }
    }
  }
  const addThing = (t, where, from) => {
    onlyKeys(t, ['kind', 'id', 'name', 'tags', 'blockTags'], where)
    if (!['item', 'block', 'fluid'].includes(t.kind)) fail(where, `"kind" must be item, block or fluid, not ${JSON.stringify(t.kind)}`)
    if (typeof t.id !== 'string' || !ID_PATH.test(t.id)) fail(where, `"${t.id}" is not a valid ID without a namespace`)
    if (typeof t.name !== 'string' || !t.name.trim()) fail(where, `"${t.id}" has no name`)
    const id = `${ns}:${t.id}`
    const before = thingIds.get(`${t.kind === 'fluid' ? 'fluid' : 'item'}|${id}`)
    if (before) fail(where, `${id} is already made by ${before}`)
    thingIds.set(`${t.kind === 'fluid' ? 'fluid' : 'item'}|${id}`, from)
    if (t.kind === 'fluid' && (t.tags || t.blockTags)) fail(where, 'fluid tags are not supported yet')
    if (t.kind === 'item' && t.blockTags) fail(where, `${id} is an item: it has no block tags`)
    tagThing('item', t.tags, id, where)
    tagThing('block', t.blockTags, id, where)
    things.push({ kind: t.kind, id, name: t.name, from })
  }
  const addRecipe = (r, where) => {
    if (!r || typeof r !== 'object') fail(where, 'a recipe must be an object')
    const kind = KINDS[r.kind]
    if (!kind) fail(where, `unknown recipe kind ${JSON.stringify(r.kind)} (known: ${Object.keys(KINDS).join(', ')})`)
    onlyKeys(r, ['id', 'kind', ...kind.keys], where)
    if (typeof r.id !== 'string' || !ID_PATH.test(r.id)) fail(where, `every recipe needs an "id" without a namespace (it becomes ${ns}:<id>); got ${JSON.stringify(r.id)}`)
    for (const { suffix, json } of kind.make(r, { ns, crafting, where: `${where} (${r.id})` })) {
      const id = `${ns}:${r.id}${suffix}`
      if (recipes.has(id)) fail(where, `the recipe ID ${id} is used twice`)
      recipes.set(id, json)
    }
  }

  for (const [cname, cls] of Object.entries(data.classes ?? {})) {
    const cw = `class "${cname}"`
    onlyKeys(cls, ['forms', 'defaultForms', 'recipes', 'entries'], cw)
    const forms = cls.forms ?? {}
    for (const f of cls.defaultForms ?? []) if (!(f in forms)) fail(cw, `"defaultForms" names "${f}", which is not a form`)
    for (const [key, entry] of Object.entries(cls.entries ?? {})) {
      const ew = `${cname} "${key}"`
      const { forms: own, ...fields } = entry
      if ('key' in fields) fail(ew, '"key" is the entry\'s own name and cannot be a field')
      const has = own ?? cls.defaultForms ?? Object.keys(forms)
      for (const f of has) if (!(f in forms)) fail(ew, `"${f}" is not a form of ${cname}`)
      const all = { key, ...fields }
      for (const f of has) addThing(fill(forms[f], all, `${ew}, form "${f}"`), `${ew}, form "${f}"`, `${cname}:${key}/${f}`)
      ;(cls.recipes ?? []).forEach((tpl, i) => {
        const tw = `${cw}, recipe ${i + 1}`
        const { needs, if: cond, ...recipe } = tpl
        for (const f of needs ?? []) if (!(f in forms)) fail(tw, `"needs" names "${f}", which is not a form`)
        if (cond !== undefined && typeof cond !== 'string') fail(tw, '"if" must name one field')
        if ((needs ?? []).some((f) => !has.includes(f))) return
        if (cond !== undefined && !(cond in fields)) return
        addRecipe(fill(recipe, all, `${tw} for "${key}"`), `${tw} for "${key}"`)
      })
    }
  }
  ;(data.things ?? []).forEach((t, i) => addThing(t, `thing ${i + 1}`, `thing:${t.id}`))
  ;(data.recipes ?? []).forEach((r, i) => addRecipe(r, `recipe ${i + 1}`))

  const lang = {}
  for (const t of things) lang[langKey(t.kind, t.id)] = t.name
  return { namespace: ns, things, recipes, tags, lang }
}

/** The translation key of a registered thing. The fluid key is KubeJS's own choice and is not confirmed (see the proposal). */
function langKey(kind, id) {
  const [ns, p] = id.split(':')
  return `${kind === 'fluid' ? 'fluid_type' : kind}.${ns}.${p.replace(/\//g, '.')}`
}

const pretty = (v) => JSON.stringify(v, null, 2) + '\n'

/** The generated files, as a Map of path (forward slashes, relative to the output folder) -> text. */
function files(gen) {
  const out = new Map()
  const split = (id) => [id.slice(0, id.indexOf(':')), id.slice(id.indexOf(':') + 1)]
  for (const [id, json] of gen.recipes) { const [ns, p] = split(id); out.set(`data/${ns}/recipe/${p}.json`, pretty(json)) }
  for (const [k, values] of gen.tags) {
    const [registry, tag] = k.split('|')
    const [ns, p] = split(tag)
    out.set(`data/${ns}/tags/${registry}/${p}.json`, pretty({ replace: false, values }))
  }
  out.set(`assets/${gen.namespace}/lang/en_us.json`, pretty(gen.lang))
  out.set('manifest.json', pretty({
    note: 'Generated by tools/pack-data.js. Do not edit: change the data file and build again.',
    things: gen.things.map((t) => `${t.kind} ${t.id} (${t.from})`),
    recipes: [...gen.recipes.keys()].sort(),
    tags: [...gen.tags.keys()].map((k) => k.replace('|', ' ')).sort(),
  }))
  return out
}

function walk(dir, base = dir, found = []) {
  if (!fs.existsSync(dir)) return found
  for (const e of fs.readdirSync(dir, { withFileTypes: true })) {
    const p = path.join(dir, e.name)
    if (e.isDirectory()) walk(p, base, found)
    else found.push(path.relative(base, p).split(path.sep).join('/'))
  }
  return found
}

/** What differs between a folder and what build would write there: [] when it is current. */
function stale(gen, outDir) {
  const want = files(gen)
  const have = new Set(walk(outDir))
  const diffs = []
  for (const [rel, text] of want) {
    if (!have.has(rel)) diffs.push(`missing: ${rel}`)
    else if (fs.readFileSync(path.join(outDir, rel), 'utf8') !== text) diffs.push(`differs: ${rel}`)
  }
  for (const rel of have) if (!want.has(rel)) diffs.push(`not generated (left over or added by hand): ${rel}`)
  return diffs.sort()
}

function build(gen, outDir) {
  const left = stale(gen, outDir).filter((d) => d.startsWith('not generated'))
  if (left.length) throw new DataError(`${outDir} holds files this build would not write; move them away first:\n  ${left.join('\n  ')}`)
  const want = files(gen)
  for (const [rel, text] of want) {
    const file = path.join(outDir, rel)
    fs.mkdirSync(path.dirname(file), { recursive: true })
    fs.writeFileSync(file, text)
  }
  return want.size
}

// --- Lint: every ID is declared or known to the game -------------------------------------------

/** Every item, fluid and item tag a recipe's JSON refers to. */
function references(json, refs = { items: new Set(), fluids: new Set(), tags: new Set() }) {
  if (Array.isArray(json)) json.forEach((v) => references(v, refs))
  else if (json && typeof json === 'object') {
    if (typeof json.item === 'string') refs.items.add(json.item)
    if (typeof json.tag === 'string') refs.tags.add(json.tag)
    if (typeof json.id === 'string') (json.amount !== undefined ? refs.fluids : refs.items).add(json.id)
    Object.values(json).forEach((v) => references(v, refs))
  }
  return refs
}

/**
 * Problems with the IDs the generated recipes and tags use. `game` is
 * { items: Set, fluids: Set, tags: { 'tag:<id>': [members] } } from the dumps, or
 * undefined: then only IDs of the data file's own namespace can be checked.
 */
function lint(gen, game) {
  const problems = []
  const own = { items: new Set(gen.things.filter((t) => t.kind !== 'fluid').map((t) => t.id)), fluids: new Set(gen.things.filter((t) => t.kind === 'fluid').map((t) => t.id)) }
  const ownTags = new Set([...gen.tags.keys()].filter((k) => k.startsWith('item|')).map((k) => k.slice(5)))
  const known = (set, id) => own[set].has(id) || (game ? game[set].has(id) : !id.startsWith(`${gen.namespace}:`))
  for (const [rid, json] of gen.recipes) {
    const refs = references(json)
    for (const i of refs.items) if (!known('items', i)) problems.push(`${rid}: item ${i} is not declared in the data file${game ? ' or registered in the game' : ''}`)
    for (const f of refs.fluids) if (!known('fluids', f)) problems.push(`${rid}: fluid ${f} is not declared in the data file${game ? ' or registered in the game' : ''}`)
    for (const t of refs.tags) if (!ownTags.has(t) && game && !(game.tags[`tag:${t}`] ?? []).length) problems.push(`${rid}: tag #${t} has no members`)
  }
  return problems
}

function loadGame(dataDir) {
  const dumps = path.join(dataDir, 'minecraft', 'local', 'dumps')
  if (!fs.existsSync(path.join(dumps, 'item.json'))) throw new DataError(`No dumps at ${dumps}. Pass --data <the project folder with minecraft/local/>.`)
  const tags = {}
  for (const [k, v] of Object.entries(readJson(path.join(dumps, 'tags.json')))) {
    const m = /^#(\S+) \[(item|fluid|block)\]$/.exec(k)
    if (m) tags[`${m[2] === 'item' ? 'tag' : m[2] + '_tag'}:${m[1]}`] = v ? v.split(', ') : []
  }
  return { items: new Set(readJson(path.join(dumps, 'item.json'))), blocks: new Set(readJson(path.join(dumps, 'block.json'))), fluids: new Set(readJson(path.join(dumps, 'fluid.json'))), tags }
}

// --- Compare: the generated output against the game and the current scripts ---------------------

/** Deep equality of JSON values; object key order does not count, array order does. */
function same(a, b) {
  if (a === b) return true
  if (typeof a !== typeof b || a === null || b === null || typeof a !== 'object') return false
  if (Array.isArray(a) !== Array.isArray(b)) return false
  if (Array.isArray(a)) return a.length === b.length && a.every((v, i) => same(v, b[i]))
  const ka = Object.keys(a), kb = Object.keys(b)
  return ka.length === kb.length && ka.every((k) => k in b && same(a[k], b[k]))
}

/** Runs a KubeJS script against stand-ins for its events and returns what it registers and tags. Recipes are not run. */
function runScript(file) {
  const things = []
  const tagAdds = []
  const builder = (t) => { const p = new Proxy({}, { get: (_, k) => (k === 'displayName' ? (n) => { t.name = n; return p } : () => p) }); return p }
  const StartupEvents = { registry: (kind, fn) => fn({ create: (id) => { const t = { kind, id, name: null }; things.push(t); return builder(t) } }) }
  const ServerEvents = { tags: (registry, fn) => fn({ add: (tag, members) => [].concat(members).forEach((m) => tagAdds.push(`${registry}|${tag}|${m}`)) }), recipes: () => {} }
  vm.compileFunction(fs.readFileSync(file, 'utf8'), ['StartupEvents', 'ServerEvents'])(StartupEvents, ServerEvents)
  return { things, tagAdds }
}

const setDiff = (a, b) => [...a].filter((x) => !b.has(x)).sort()

/**
 * The comparison's parts, each { title, counts, diffs: [] }. opts: exported
 * (recipe ID -> JSON as the game wrote it), scripts ({ things, tagAdds } of the
 * current scripts), game (the dumps).
 */
function compare(gen, opts) {
  const parts = []
  if (opts.exported) {
    const diffs = []
    const mine = gen.recipes
    for (const [id, json] of Object.entries(opts.exported)) {
      const { _recipe_type, ...theirs } = json
      if (!mine.has(id)) diffs.push(`in the game, not generated: ${id}`)
      else if (!same(mine.get(id), theirs)) diffs.push(`differs: ${id}\n    game:      ${JSON.stringify(theirs)}\n    generated: ${JSON.stringify(mine.get(id))}`)
    }
    for (const id of mine.keys()) if (!(id in opts.exported)) diffs.push(`generated, not in the game: ${id}`)
    parts.push({ title: 'Recipes against the game\'s export', counts: `${Object.keys(opts.exported).length} in the export, ${mine.size} generated`, diffs })
  }
  if (opts.scripts) {
    const theirs = new Set(opts.scripts.tagAdds)
    const mine = new Set([...gen.tags].flatMap(([k, values]) => values.map((v) => `${k}|${v}`)))
    parts.push({ title: 'Tags against the current server script', counts: `${theirs.size} tag entries in the script, ${mine.size} generated`, diffs: [...setDiff(theirs, mine).map((x) => `in the script, not generated: ${x}`), ...setDiff(mine, theirs).map((x) => `generated, not in the script: ${x}`)] })
    const name = (t) => `${t.kind}|${t.id}|${t.name}`
    const st = new Set(opts.scripts.things.map(name)), gt = new Set(gen.things.map(name))
    parts.push({ title: 'Names against the current startup script', counts: `${st.size} named things in the script, ${gt.size} generated`, diffs: [...setDiff(st, gt).map((x) => `in the script, not generated: ${x}`), ...setDiff(gt, st).map((x) => `generated, not in the script: ${x}`)] })
  }
  if (opts.game) {
    const diffs = []
    let checked = 0
    for (const [k, values] of gen.tags) {
      const [registry, tag] = k.split('|')
      const key = (t) => `${registry === 'item' ? 'tag' : 'block_tag'}:${t}`
      const resolved = new Set(opts.game.tags[key(tag)] ?? [])
      for (const v of values) for (const member of v.startsWith('#') ? opts.game.tags[key(v.slice(1))] ?? [`(empty tag ${v})`] : [v]) {
        checked++
        if (!resolved.has(member)) diffs.push(`the game's #${tag} [${registry}] does not hold ${member}`)
      }
    }
    const reg = { item: opts.game.items, block: opts.game.blocks, fluid: opts.game.fluids }
    for (const t of gen.things) {
      checked++
      if (!reg[t.kind].has(t.id)) diffs.push(`${t.kind} ${t.id} is not registered in the game`)
      if (t.kind === 'block' && !opts.game.items.has(t.id)) diffs.push(`block ${t.id} has no item in the game`)
    }
    diffs.push(...lint(gen, opts.game))
    parts.push({ title: 'Generated tags, things and recipe IDs against the game\'s dumps', counts: `${checked} memberships and registrations checked`, diffs })
  }
  return parts
}

/**
 * The recipe graph (item 9) with the namespace's exported recipes, and again
 * with the generated ones in their place: the two must agree on every node.
 */
async function compareGraphs(gen, dataDir) {
  const { loadPack } = require('./recipe-graph.js')
  const mineOnly = (id) => id.startsWith(`${gen.namespace}:`)
  // The export names each recipe's type beside its serializer; KubeJS's crafting serializers are crafting recipes.
  const typed = (json) => ({ ...json, _recipe_type: /^kubejs:shape(d|less)$/.test(json.type) ? 'minecraft:crafting' : json.type.replace(/^minecraft:crafting_.*/, 'minecraft:crafting') })
  const a = await loadPack({ data: dataDir })
  const b = await loadPack({ data: dataDir, swap: { drop: mineOnly, add: Object.fromEntries([...gen.recipes].map(([id, json]) => [id, typed(json)])) } })
  // The control: the same recipes taken out and nothing put in. If that changes nothing, the swap proves nothing.
  const c = await loadPack({ data: dataDir, swap: { drop: mineOnly } })
  let control = 0
  for (const [key, n] of a.graph.index) { const m = c.graph.index.get(key); if (m === undefined || a.base.depth[n] !== c.base.depth[m]) control++ }
  const diffs = []
  if (!control) diffs.push('taking the recipes out changed nothing in the graph, so the swap was not tested')
  const shape = (r) => JSON.stringify({ type: r.type, inputs: r.inputs, outputs: r.outputs, time: r.time })
  const ra = new Map(a.recipes.filter((r) => mineOnly(r.id)).map((r) => [r.id, shape(r)]))
  const rb = new Map(b.recipes.filter((r) => mineOnly(r.id)).map((r) => [r.id, shape(r)]))
  for (const [id, s] of ra) if (rb.get(id) !== s) diffs.push(`the graph reads ${id} differently`)
  for (const id of rb.keys()) if (!ra.has(id)) diffs.push(`only in the swapped graph: ${id}`)
  if (a.graph.index.size !== b.graph.index.size) diffs.push(`node counts differ: ${a.graph.index.size} and ${b.graph.index.size}`)
  let reachable = 0
  for (const [key, n] of a.graph.index) {
    const m = b.graph.index.get(key)
    if (m === undefined) { diffs.push(`node ${key} is missing after the swap`); continue }
    if (a.base.depth[n] >= 0) reachable++
    if (a.base.depth[n] !== b.base.depth[m]) diffs.push(`depth of ${key}: ${a.base.depth[n]} before, ${b.base.depth[m]} after`)
  }
  // What the graph says about the generated things themselves (a question for the author, not a difference).
  const unreachable = gen.things.filter((t) => t.kind !== 'fluid').map((t) => t.id).filter((id) => { const n = b.graph.index.get(`item:${id}`); return n === undefined || b.base.depth[n] < 0 }).sort()
  return {
    part: { title: 'The recipe graph with the generated recipes swapped in', counts: `${ra.size} recipes of ${gen.namespace} swapped, ${a.graph.index.size} nodes, ${reachable} reachable before the swap (control: with those recipes taken out and nothing put in, ${control} nodes change)`, diffs },
    unreachable, exportedAt: a.exportedAt,
  }
}

function renderComparison(parts, extra = {}) {
  const ok = parts.every((p) => !p.diffs.length)
  const lines = ['# Recipe pipeline: generated output against the current pack', '']
  if (extra.header) lines.push(...extra.header, '')
  lines.push(ok ? '**Result: exact match in every part.**' : '**Result: differences found.**', '')
  for (const p of parts) {
    lines.push(`## ${p.title}`, '', `${p.counts}. ${p.diffs.length ? `${p.diffs.length} difference(s):` : 'No differences.'}`, '')
    if (p.diffs.length) lines.push(...p.diffs.map((d) => `- ${d}`), '')
  }
  if (extra.footer) lines.push(...extra.footer, '')
  return { ok, text: lines.join('\n') }
}

// --- Command line ----------------------------------------------------------------------------

async function main(argv) {
  const [cmd, file, ...rest] = argv
  const opt = {}
  for (let i = 0; i < rest.length; i++) {
    if (!rest[i].startsWith('--') || rest[i + 1] === undefined) throw new DataError(`cannot read the option "${rest[i]}"`)
    opt[rest[i].slice(2)] = rest[++i]
  }
  if (!['build', 'check', 'lint', 'compare'].includes(cmd) || !file) {
    console.log(fs.readFileSync(__filename, 'utf8').split('\n').slice(1, 20).map((l) => l.replace(/^\/\/ ?/, '')).join('\n'))
    return cmd ? 2 : 0
  }
  const gen = generate(readJson(file))
  const summary = `${gen.things.length} things, ${gen.recipes.size} recipes, ${gen.tags.size} tags, ${Object.keys(gen.lang).length} names`
  if (cmd === 'build' || cmd === 'check') {
    if (!opt.out) throw new DataError(`${cmd} needs --out <folder>`)
    if (cmd === 'build') { console.log(`${summary}: ${build(gen, opt.out)} files written to ${opt.out}`); return 0 }
    const diffs = stale(gen, opt.out)
    console.log(diffs.length ? `${opt.out} is not current:\n  ${diffs.join('\n  ')}` : `${opt.out} is current (${summary})`)
    return diffs.length ? 1 : 0
  }
  if (cmd === 'lint') {
    const problems = lint(gen, opt.data ? loadGame(opt.data) : undefined)
    console.log(problems.length ? problems.join('\n') : `${summary}: every ID is declared${opt.data ? ' or registered in the game' : ' (IDs of other mods not checked: pass --data)'}`)
    return problems.length ? 1 : 0
  }
  if (!opt.data) throw new DataError('compare needs --data <the project folder with minecraft/local/>')
  const scriptsDir = path.join(opt.scripts ?? REPO, 'minecraft', 'kubejs')
  const startup = runScript(path.join(scriptsDir, 'startup_scripts', 'faetouched_metals.js'))
  const server = runScript(path.join(scriptsDir, 'server_scripts', 'faetouched_metals.js'))
  const exportFile = path.join(opt.data, 'minecraft', 'local', 'visualizer', 'recipes', `${gen.namespace}.json`)
  const parts = compare(gen, { exported: readJson(exportFile), scripts: { things: startup.things, tagAdds: server.tagAdds }, game: loadGame(opt.data) })
  const g = await compareGraphs(gen, opt.data)
  parts.push(g.part)
  const { ok, text } = renderComparison(parts, {
    header: [`Data file: \`${path.relative(REPO, path.resolve(file)).split(path.sep).join('/')}\` (${summary}). The game's export: ${g.exportedAt ?? 'date unknown'}. Written by \`node tools/pack-data.js compare\`; run it again after any change.`],
    footer: ['## What the graph says about the generated things', '', g.unreachable.length ? `Not reachable in the graph, with the current recipes just as with the generated ones (${g.unreachable.length}): ${g.unreachable.map((i) => `\`${i}\``).join(', ')}.` : 'Every generated item is reachable.'],
  })
  if (opt.report) fs.writeFileSync(opt.report, text + '\n')
  console.log(text)
  return ok ? 0 : 1
}

if (require.main === module) {
  main(process.argv.slice(2)).then((code) => { process.exitCode = code }, (e) => {
    console.error(e instanceof DataError ? `pack-data: ${e.message}` : e)
    process.exitCode = 2
  })
}

module.exports = { generate, files, build, stale, lint, references, compare, compareGraphs, renderComparison, runScript, loadGame, parseStack, fill, same, langKey, DataError, KINDS }
