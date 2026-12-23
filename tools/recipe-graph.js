#!/usr/bin/env node
// Recipe graph research tool: questions about the pack's recipes as a whole.
//
//   node tools/recipe-graph.js report [--out <file.md>] [--json <file.json>]
//   node tools/recipe-graph.js item <id>
//   node tools/recipe-graph.js lock [--mods a,b] [--types t,u] [--recipes p,q] [--items x,y]
//                                   [--stage <name> --lock-file <file.json>] [--goals x,y]
//   node tools/recipe-graph.js pairs [<file.json>]      (default: tools/recipe-graph-pairs.json)
//
// Options for every command:
//   --data <folder>   the project folder whose minecraft/local/ holds the game's export
//                     (default: this repository; a worktree has no export, so name the main folder)
//   --strict          count only sources with evidence (worldgen features, loot, the seed list);
//                     without it, a block whose loot is the only origin of an item is presumed to occur
//   --no-machines     ignore the machines recipe types need
//   --uncrafting      add Twilight Forest's Uncrafting Table: every shaped crafting recipe, backwards
//
// Reads:  <data>/minecraft/local/visualizer/  recipes, loot, entities, configured_features (zz_dump_visualizer.js)
//         <data>/minecraft/local/dumps/       item, block and fluid IDs, tags (zz_dump_registries.js)
//         tools/recipe-graph-sources.json     raw sources the export cannot show
//         visualizer/scripts/lib/adapters.ts, visualizer/src/shared/recipe-graph.ts, machine-table.ts
//         (TypeScript, run by Node 24 directly; the graph itself is in recipe-graph.ts)
//
// Other tools build on this one:
//   const { loadPack } = require('./recipe-graph.js')
//   const pack = await loadPack({ data })    // pack.graph, pack.base (the unlocked reach), pack.core (the graph functions)
'use strict'
const fs = require('node:fs')
const path = require('node:path')
const { pathToFileURL } = require('node:url')
// Only the namespace files the latest export wrote: a removed mod's file stays behind (tools/export-files.js).
const { exportFiles } = require('./export-files')

const REPO = path.resolve(__dirname, '..')
const readJson = (file) => JSON.parse(fs.readFileSync(file, 'utf8'))
const nsOf = (id) => (id.includes(':') ? id.slice(0, id.indexOf(':')) : 'minecraft')
const load = (rel) => import(pathToFileURL(path.join(REPO, rel)).href)

// --- Sources: loot tables and worldgen as recipes with no inputs -------------------------------

const num = (v) => (typeof v === 'number' ? v : v && typeof v === 'object' ? num(v.max ?? v.value ?? v.n ?? 1) : 1)

const onState = (x) => (x.conditions ?? []).some((c) => c.condition === 'minecraft:block_state_property')

/**
 * The items a loot table can give, with the largest count of one roll (no
 * Fortune). `stateful` collects the items that only drop in some block state
 * (a grown crop, a stack of layers): what one placed item gives back is not
 * known for those.
 */
function lootItems(tables, tags, table, seen = new Set(), stateful = new Set(), inState = false) {
  const out = new Map()
  const plain = new Set()
  const add = (id, qty, state) => {
    out.set(id, Math.max(out.get(id) ?? 0, qty))
    if (!state) plain.add(id)
  }
  const entry = (e, parentState) => {
    if (!e || typeof e !== 'object') return
    const set = (e.functions ?? []).find((f) => f.function === 'minecraft:set_count')
    const qty = set ? Math.max(1, num(set.count)) : 1
    const state = parentState || onState(e) || (e.functions ?? []).some(onState)
    switch (e.type) {
      case 'minecraft:item':
        if (typeof e.name === 'string') add(e.name, qty, state)
        break
      case 'minecraft:tag':
        for (const m of tags[`tag:${e.name}`] ?? []) add(m, qty, state)
        break
      case 'minecraft:loot_table': {
        const inner = typeof e.value === 'string' ? e.value : typeof e.name === 'string' ? e.name : undefined
        if (inner && !seen.has(inner) && tables.has(inner)) {
          seen.add(inner)
          for (const [id, q] of lootItems(tables, tags, tables.get(inner), seen, stateful, state)) add(id, q, state)
        } else if (e.value && typeof e.value === 'object') for (const [id, q] of lootItems(tables, tags, e.value, seen, stateful, state)) add(id, q, state)
        break
      }
      default:
        for (const c of e.children ?? []) entry(c, state)
    }
  }
  for (const pool of table.pools ?? []) for (const e of pool.entries ?? []) entry(e, inState || onState(pool))
  for (const id of out.keys()) if (!plain.has(id)) stateful.add(id)
  return out
}

/** Every block a configured feature names in a block state. */
function featureBlocks(exportDir) {
  const blocks = new Set()
  const walk = (v) => {
    if (Array.isArray(v)) v.forEach(walk)
    else if (v && typeof v === 'object') {
      if (typeof v.Name === 'string') blocks.add(v.Name)
      for (const x of Object.values(v)) walk(x)
    }
  }
  for (const f of exportFiles(exportDir, 'configured_features').files) walk(readJson(f))
  return blocks
}

const synthetic = (id, type, inputs, outputs, extras = {}) => ({
  id,
  type,
  serializer: 'synthetic',
  inputs: inputs.map((i) => ({ alts: [{ kind: 'item', id: i }] })),
  outputs: [...outputs].map(([o, qty]) => ({ alts: [{ kind: o.startsWith('fluid:') ? 'fluid' : 'item', id: o.replace(/^fluid:/, '') }], ...(qty !== 1 ? { count: qty } : {}) })),
  adapter: 'synthetic',
  extras: { cost: 0, ...extras },
  inScope: false,
})

/**
 * Source recipes from the export. Types:
 *   source:worldgen  a block a feature places, or Dynamic Trees' tree loot: its drops, for nothing
 *   source:mob       an entity's loot table        source:loot  chests, fishing, bartering, gifts, archaeology
 *   source:seed      the seed list                 loot:block   place a block and break it (only where it drops something else)
 *   loot:plant       a block with no item form (a crop) that drops one of its inputs: plant one drop, harvest them all
 *   loot:grown       like loot:block, where the other drops need a block state (a grown crop, stacked layers)
 * `candidates` are block tables that fit none of these; loadPack may presume them (source:presumed).
 */
function sourceRecipes(exportDir, tags, items, blocks, seeds, warn) {
  const tables = new Map()
  const lootDir = path.join(exportDir, 'loot')
  if (fs.existsSync(lootDir)) for (const f of exportFiles(exportDir, 'loot').files) for (const [id, t] of Object.entries(readJson(f))) tables.set(id, t)
  else warn(`no loot export at ${lootDir}: only the seed list gives raw items`)
  const natural = featureBlocks(exportDir)
  for (const b of seeds.blocks ?? []) natural.add(b)
  const entitiesFile = path.join(exportDir, 'entities.json')
  const mobTables = new Set(fs.existsSync(entitiesFile) ? Object.values(readJson(entitiesFile)).map((e) => e.loot_table) : [])
  const recipes = []
  const candidates = []
  for (const [id, table] of tables) {
    const stateful = new Set()
    const drops = lootItems(tables, tags, table, new Set([id]), stateful)
    for (const d of [...drops.keys()]) if (!items.has(d)) drops.delete(d)
    if (!drops.size) continue
    const [ns, rest] = [nsOf(id), id.slice(id.indexOf(':') + 1)]
    if (rest.startsWith('blocks/')) {
      const block = `${ns}:${rest.slice(7)}`
      if (natural.has(block)) recipes.push(synthetic(`loot:${id}`, 'source:worldgen', [], drops))
      else if (items.has(block)) {
        const others = new Map([...drops].filter(([d]) => d !== block))
        if (others.size) recipes.push(synthetic(`loot:${id}`, [...others.keys()].some((d) => stateful.has(d)) ? 'loot:grown' : 'loot:block', [block], others))
        candidates.push({ id, block, drops })
      } else {
        for (const d of drops.keys()) recipes.push(synthetic(`loot:${id}#${d}`, 'loot:plant', [d], drops))
        candidates.push({ id, block, drops })
      }
    } else if (rest.startsWith('trees/')) recipes.push(synthetic(`loot:${id}`, 'source:worldgen', [], drops))
    else if (mobTables.has(id)) recipes.push(synthetic(`loot:${id}`, 'source:mob', [], drops))
    else if (table.type !== 'minecraft:entity' && !rest.startsWith('entities/')) recipes.push(synthetic(`loot:${id}`, 'source:loot', [], drops))
  }
  // A block a feature places, with an item form and no loot table in the export: its drop is decided in code; assume itself.
  for (const b of natural) if (items.has(b) && !tables.has(`${nsOf(b)}:blocks/${b.slice(b.indexOf(':') + 1)}`)) recipes.push(synthetic(`worldgen:${b}`, 'source:worldgen', [], [[b, 1]], { assumed: true }))
  // Mods that decide block drops in code (the seed list names them): a block of theirs with an item form and
  // no loot table is a candidate that drops itself.
  const codeDrops = new Set(seeds.code_drops ?? [])
  for (const b of blocks) if (codeDrops.has(nsOf(b)) && items.has(b) && !natural.has(b) && !tables.has(`${nsOf(b)}:blocks/${b.slice(b.indexOf(':') + 1)}`)) candidates.push({ id: `code:${b}`, block: b, drops: new Map([[b, 1]]) })
  for (const i of seeds.items ?? []) recipes.push(synthetic(`seed:${i}`, 'source:seed', [], [[i, 1]]))
  for (const f of seeds.fluids ?? []) recipes.push(synthetic(`seed:fluid:${f}`, 'source:seed', [], [[`fluid:${f}`, 1000]]))
  return { recipes, candidates, natural, tables: tables.size }
}

// --- Loading -------------------------------------------------------------------------------

/**
 * Loads the export and builds the graph. Options: data (project folder),
 * strict, machines (default true), uncrafting, swap ({ drop: (id) => boolean,
 * add: { id: recipe JSON } }: leave exported recipes out, put others in). Returns the graph, the unlocked
 * reach (`base`), the graph functions (`core`) and what was read.
 */
async function loadPack(opts = {}) {
  const data = path.resolve(opts.data ?? REPO)
  const exportDir = path.join(data, 'minecraft', 'local', 'visualizer')
  const dumps = path.join(data, 'minecraft', 'local', 'dumps')
  if (!fs.existsSync(path.join(exportDir, 'recipes'))) throw new Error(`No export at ${exportDir}. Pass --data <the project folder with minecraft/local/>.`)
  const [{ adapt }, core, { MACHINES }] = await Promise.all([load('visualizer/scripts/lib/adapters.ts'), load('visualizer/src/shared/recipe-graph.ts'), load('visualizer/src/shared/machine-table.ts')])
  const warnings = []
  const warn = (m) => warnings.push(m)

  const recipes = []
  const read = (id, json) => {
    const { _recipe_type, ...own } = json
    const a = adapt(json.type, own)
    recipes.push({ id, type: _recipe_type && _recipe_type !== 'null' ? _recipe_type : json.type, serializer: json.type, inputs: a.inputs, outputs: a.outputs, ...(a.time !== undefined ? { time: a.time } : {}), adapter: a.adapter, extras: a.extras, inScope: false })
  }
  const recipeFiles = exportFiles(exportDir, 'recipes')
  if (recipeFiles.stale.length) warn(`skipped recipe files the latest export didn't write (removed mods): ${recipeFiles.stale.join(', ')}`)
  for (const f of recipeFiles.files) {
    for (const [id, json] of Object.entries(readJson(f))) if (!opts.swap?.drop?.(id)) read(id, json)
  }
  // What-if: recipes that are not in the export (tools/pack-data.js), as the game would write them;
  // `_recipe_type` on one names its recipe type where the serializer's name differs (kubejs:shaped is minecraft:crafting).
  for (const [id, json] of Object.entries(opts.swap?.add ?? {})) read(id, json)
  recipes.sort((a, b) => (a.id < b.id ? -1 : a.id > b.id ? 1 : 0))
  const all = recipes.length

  const tags = {}
  for (const [k, v] of Object.entries(readJson(path.join(dumps, 'tags.json')))) {
    const m = /^#(\S+) \[(item|fluid|block)\]$/.exec(k)
    if (m) tags[`${m[2] === 'item' ? 'tag' : m[2] + '_tag'}:${m[1]}`] = v ? v.split(', ') : []
  }
  const items = new Set(readJson(path.join(dumps, 'item.json')))
  const blocks = new Set(readJson(path.join(dumps, 'block.json')))
  // Flowing fluids are states of their source fluid, never an ingredient of their own.
  const fluids = new Set(readJson(path.join(dumps, 'fluid.json')).filter((f) => !f.slice(f.indexOf(':') + 1).startsWith('flowing_')))
  const dropped = prepare(recipes, tags, items, fluids)

  const seeds = opts.seeds ?? readJson(path.join(__dirname, 'recipe-graph-sources.json'))
  for (const i of seeds.items ?? []) if (!items.has(i)) warn(`seed item ${i} is not a registered item`)
  for (const b of seeds.blocks ?? []) if (!blocks.has(b)) warn(`seed block ${b} is not a registered block`)
  for (const f of seeds.fluids ?? []) if (!fluids.has(f)) warn(`seed fluid ${f} is not a registered fluid`)
  const sources = sourceRecipes(exportDir, tags, items, blocks, seeds, warn)

  const machines = opts.machines === false ? {} : { ...MACHINES }
  const missing = missingMachines(recipes, machines, items)
  for (const m of missing) warn(`${m.machine} is not registered in this export, so nothing runs ${m.type} (${m.recipes} recipes)`)
  const extra = []
  if (opts.uncrafting) {
    machines[UNCRAFT_TYPE] = { machine: 'twilightforest:uncrafting_table' }
    extra.push(...uncraftReverse(uncraftable(recipes, tags, data), tags))
  }

  extra.push(...worldRules(items, fluids))
  const registered = [...[...items].map((i) => `item:${i}`), ...[...fluids].map((f) => `fluid:${f}`)]
  const build = (more) => core.buildGraph({ recipes: [...recipes, ...sources.recipes, ...extra, ...more], tags, machines, registered })
  let graph = build([])
  let base = core.reach(graph)
  const presumed = []
  if (!opts.strict) {
    // A block whose loot is the only origin of an item is presumed to occur in the world.
    const taken = new Set()
    for (let round = 0; round < 8; round++) {
      const add = []
      for (const c of sources.candidates) {
        if (taken.has(c.id)) continue
        const only = [...c.drops.keys()].some((d) => {
          const n = graph.index.get(`item:${d}`)
          return n !== undefined && base.depth[n] < 0 && graph.producers[n].every((ri) => graph.recipes[ri].cost === 0 || madeFromItself(graph, n, graph.recipes[ri]))
        })
        if (only) {
          taken.add(c.id)
          add.push(synthetic(`presumed:${c.id}`, 'source:presumed', [], c.drops, { block: c.block }))
        }
      }
      if (!add.length) break
      presumed.push(...add)
      graph = build(presumed)
      base = core.reach(graph)
    }
  }
  const meta = fs.existsSync(path.join(exportDir, 'meta.json')) ? readJson(path.join(exportDir, 'meta.json')) : {}
  return { graph, base, core, tags, items, blocks, fluids, machines, recipes, presumed, sources, warnings, missingMachines: missing, data, exportedAt: meta.exported_at, opts, exported: all, dropped }
}

/** Recipe types that only tell a recipe viewer something (breeding pairs, taming food): nothing is crafted. */
const VIEWER_ONLY = new Set(['justenoughbreeding'])

/**
 * Makes the adapted recipes fit for the graph, in place:
 * - drops viewer-only types;
 * - removes references to IDs that are not registered (the fallback adapter
 *   reads attribute names and the like as items); a slot left with nothing is
 *   unreadable when the fallback read it, and unfillable when a named adapter did;
 * - replaces Chipped's workbench recipes, which list tags, by what they mean:
 *   any member of a tag becomes any other.
 */
function prepare(recipes, tags, items, fluids) {
  const dropped = { viewerOnly: 0, unknown: new Map(), workbench: 0 }
  const known = (a) => (a.kind === 'item' || a.kind === 'block' ? items.has(a.id) : a.kind === 'fluid' ? fluids.has(a.id) : true)
  const out = []
  for (const r of recipes) {
    if (VIEWER_ONLY.has(nsOf(r.type))) {
      dropped.viewerOnly++
      continue
    }
    if (nsOf(r.type) === 'chipped') {
      dropped.workbench++
      for (const s of r.inputs) for (const a of s.alts) {
        if (a.kind !== 'tag') continue
        const members = (tags[`tag:${a.id}`] ?? []).filter((m) => items.has(m))
        if (members.length > 1) out.push({ id: `${r.id}#${a.id}`, type: r.type, serializer: r.serializer, inputs: [{ alts: [a] }], outputs: members.map((m) => ({ alts: [{ kind: 'item', id: m }] })), adapter: 'workbench', extras: { derived: true }, inScope: false })
      }
      continue
    }
    const clean = (slots, isInput) => {
      const kept = []
      for (const s of slots) {
        const alts = s.alts.filter((a) => {
          if (known(a)) return true
          dropped.unknown.set(`${a.kind}:${a.id}`, (dropped.unknown.get(`${a.kind}:${a.id}`) ?? 0) + 1)
          return false
        })
        if (alts.length === s.alts.length) kept.push(s)
        else if (alts.length) kept.push({ ...s, alts })
        else if (isInput && r.adapter !== 'generic') kept.push({ ...s, alts: [{ kind: 'tag', id: `missing:${s.alts[0]?.id ?? '?'}` }] })
        else if (isInput) kept.push({ alts: [] })
      }
      return kept
    }
    r.inputs = clean(r.inputs, true)
    r.outputs = clean(r.outputs, false)
    out.push(r)
  }
  recipes.length = 0
  recipes.push(...out)
  return dropped
}

/**
 * Drops added by loot modifiers (`data/<mod>/loot_modifiers/` in the jar; the export has none), for
 * blocks with an item form. Farmer's Delight 1.21.1: `straw_from_grass`, `straw_from_tall_grass`,
 * `straw_from_sandy_shrub`. Its ripe wheat and rice give straw too; one route is enough here.
 */
const HARVESTS = [
  { tool: 'farmersdelight:straw_harvesters', blocks: ['minecraft:short_grass', 'minecraft:tall_grass', 'farmersdelight:sandy_shrub'], gives: 'farmersdelight:straw' },
]

/**
 * Things the world does that no recipe or loot table records, by naming
 * convention, each checked against the registries:
 *   world:bucket      a bucket and a fluid make that fluid's bucket, and back
 *   world:weathering  a copper block left in the air becomes its next stage
 *   world:concrete    concrete powder touching water hardens
 *   world:stripping   an axe used on a log, stem or bamboo block strips it
 * And, from Farmer's Delight's loot modifiers, which the export leaves out:
 *   world:harvest     a tool of a tag used on a block adds an item to its drops (HARVESTS)
 */
function worldRules(items, fluids) {
  const out = []
  for (const f of fluids) {
    const bucket = `${f}_bucket`
    if (!items.has(bucket)) continue
    const fill = synthetic(`world:fill:${f}`, 'world:bucket', ['minecraft:bucket'], [[bucket, 1]], { derived: true })
    fill.inputs.push({ alts: [{ kind: 'fluid', id: f }], amount: 1000 })
    out.push(fill, synthetic(`world:empty:${f}`, 'world:bucket', [bucket], [[`fluid:${f}`, 1000], ['minecraft:bucket', 1]], { derived: true }))
  }
  for (const i of items) {
    if (i.endsWith('_concrete_powder') && items.has(i.slice(0, -7))) out.push(synthetic(`world:concrete:${i}`, 'world:concrete', [i], [[i.slice(0, -7), 1]], { derived: true }))
    // The name is the last part of the ID: everycomp:ch/betterend/stripped_x_log is stripped from .../x_log.
    const name = i.slice(Math.max(i.lastIndexOf('/'), i.indexOf(':')) + 1)
    // Mods write stripped_x_log, or x_stripped_log (BetterEnd, Better Nether).
    if (name.startsWith('stripped_') || name.includes('_stripped_')) {
      const from = i.slice(0, i.length - name.length) + name.replace('stripped_', '')
      if (items.has(from)) out.push(synthetic(`world:stripping:${i}`, 'world:stripping', [from], [[i, 1]], { derived: true }))
    }
  }
  const STAGES = [['exposed_', ''], ['weathered_', 'exposed_'], ['oxidized_', 'weathered_']]
  for (const i of items) {
    if (i.includes('waxed_')) continue
    for (const [stage, before] of STAGES) {
      if (!i.includes(stage)) continue
      const from = i.replace(stage, before)
      if (from !== i && items.has(from)) out.push(synthetic(`world:weathering:${i}`, 'world:weathering', [from], [[i, 1]], { derived: true }))
    }
  }
  for (const h of HARVESTS) {
    if (!items.has(h.gives)) continue
    for (const b of h.blocks) {
      if (!items.has(b)) continue
      const r = synthetic(`world:harvest:${b}`, 'world:harvest', [b], [[h.gives, 1]], { derived: true })
      r.inputs.push({ alts: [{ kind: 'tag', id: h.tool }] })
      out.push(r)
    }
  }
  return out
}

/**
 * Recipe types of the export that no registered machine can run, by the machine table. The game can
 * lose an item at launch and go on (create:mechanical_mixer, 2026-12-22): its recipe is then missing
 * too, and what it makes can pass for a raw source.
 */
function missingMachines(recipes, machines, items) {
  const count = new Map()
  for (const r of recipes) count.set(r.type, (count.get(r.type) ?? 0) + 1)
  const out = []
  for (const [type, n] of [...count].sort((a, b) => (a[0] < b[0] ? -1 : 1))) {
    const m = machines[type]
    if (!m) continue
    const machine = [m.machine, ...(m.also ?? [])].some((i) => items.has(i)) ? (m.with ?? []).find((i) => !items.has(i)) : m.machine
    if (machine) out.push({ type, machine, recipes: n })
  }
  return out
}

/**
 * Whether a recipe for an item needs something made from that item (a stone
 * from its own slabs, a log from its own bark): such a recipe is no origin.
 */
function madeFromItself(g, item, recipe) {
  const made = new Set([item])
  for (const ri of g.consumers[item]) for (const o of g.recipes[ri].outputs) made.add(o.node)
  return recipe.slots.some((alts) => alts.length > 0 && alts.every((a) => made.has(a)))
}

/**
 * The recipe type of the made-up reverse recipes below. Like `world:`, `source:`
 * and `loot:`, its namespace is no mod's, so it can't be mistaken for a real type.
 * So a `--mods twilightforest` lock no longer locks these recipes by type; it still
 * loses the same items, since they need the Uncrafting Table as their machine.
 */
const UNCRAFT_TYPE = 'uncraft:reverse'

/**
 * One made-up recipe per uncraftable recipe (from `uncraftable`): the output in,
 * the inputs back, every member of a tag slot except the banned ones.
 */
function uncraftReverse(u, tags) {
  const out = []
  for (const r of u.recipes) {
    const made = r.outputs[0]
    const back = new Map()
    for (const s of r.inputs) for (const a of s.alts) {
      if (a.kind === 'item') back.set(a.id, s.count ?? 1)
      else if (a.kind === 'tag') for (const m of tags[`tag:${a.id}`] ?? []) if (!u.bannedIngredients.has(m)) back.set(m, s.count ?? 1)
    }
    const rev = synthetic(`uncraft:${r.id}`, UNCRAFT_TYPE, [made.alts[0].id], back, { cost: 1, derived: true })
    rev.inputs[0].count = made.count ?? 1
    out.push(rev)
  }
  return out
}

/** The shaped crafting recipes the Uncrafting Table reverses, by the pack's Twilight Forest config. */
function uncraftable(recipes, tags, data) {
  const cfgFile = path.join(data, 'minecraft', 'config', 'twilightforest-common.toml')
  const cfg = fs.existsSync(cfgFile) ? fs.readFileSync(cfgFile, 'utf8') : ''
  const list = (key) => [...(new RegExp(`^\\s*${key}\\s*=\\s*\\[(.*)\\]`, 'm').exec(cfg)?.[1] ?? '').matchAll(/"([^"]+)"/g)].map((m) => m[1])
  const flag = (key) => new RegExp(`^\\s*${key}\\s*=\\s*true`, 'm').test(cfg)
  const disabled = new Set(list('disableUncraftingRecipes'))
  const mods = new Set(list('blacklistedUncraftingModIds'))
  const flipRecipes = flag('flipRecipeList')
  const flipMods = flag('flipIdList')
  const shapeless = flag('enableShapelessCrafting')
  const off = flag('disableUncrafting') || flag('disableUncraftingTable')
  const bannedItems = new Set(tags['tag:twilightforest:banned_uncraftables'] ?? [])
  const bannedIngredients = new Set(tags['tag:twilightforest:banned_uncrafting_ingredients'] ?? [])
  const out = recipes.filter((r) => {
    if (off || r.type !== 'minecraft:crafting' || !(r.adapter === 'shaped' || (shapeless && r.adapter === 'shapeless'))) return false
    if (r.outputs.length !== 1 || r.outputs[0].alts[0]?.kind !== 'item' || !r.inputs.length) return false
    if (disabled.has(r.id) !== flipRecipes) return false
    const itemNs = nsOf(r.outputs[0].alts[0].id)
    if (mods.has(itemNs) !== flipMods) return false
    return !bannedItems.has(r.outputs[0].alts[0].id)
  })
  return { recipes: out, bannedItems, bannedIngredients, settings: { off, shapeless, disabled: [...disabled], mods: [...mods], cfgFound: !!cfg } }
}

// --- Analyses ------------------------------------------------------------------------------

const DEFAULT_VARIANT_NS = ['everycomp', 'stonezone', 'chipped']

/** Namespaces that only hold other mods' decorative variants, from visualizer/scope.json5. */
function variantNamespaces() {
  try {
    const text = fs.readFileSync(path.join(REPO, 'visualizer', 'scope.json5'), 'utf8')
    const m = /exclude:\s*\{[\s\S]*?namespaces:\s*\[([^\]]*)\]/.exec(text)
    const list = m ? [...m[1].matchAll(/"([^"]+)"/g)].map((x) => x[1]) : []
    return new Set(list.length ? list : DEFAULT_VARIANT_NS)
  } catch {
    return new Set(DEFAULT_VARIANT_NS)
  }
}

/** A slot whose only reference was to an unregistered ID is kept as an unfillable one (prepare); say so. */
const relabel = (label) => label.replace(/^tag:missing:/, 'unregistered ')

const countBy = (list, key) => {
  const m = new Map()
  for (const x of list) m.set(key(x), (m.get(key(x)) ?? 0) + 1)
  return [...m].sort((a, b) => b[1] - a[1] || (a[0] < b[0] ? -1 : 1))
}

/** Everything the report says, as data. */
function analyse(pack) {
  const { graph: g, base, core } = pack
  const variants = variantNamespaces()
  const real = g.recipes.filter((r) => r.cost === 1 && !r.src.extras.derived)
  const isItem = (n) => g.keys[n].startsWith('item:')
  const registered = (n) => (isItem(n) ? pack.items.has(g.keys[n].slice(5)) : pack.fluids.has(g.keys[n].slice(6)))
  const nodes = g.keys.map((_, n) => n)

  // Unreachable: registered, and no chain from the sources.
  const unreachable = nodes.filter((n) => registered(n) && base.depth[n] < 0)
  const noProducer = unreachable.filter((n) => !g.producers[n].length)
  const blocked = unreachable.filter((n) => g.producers[n].length)
  // What stands in the way: slots nothing reachable fills, by how many recipes ask for them.
  const blockers = new Map()
  for (const r of real) {
    if (base.fired[r.index] >= 0) continue
    for (const label of core.unsatisfied(g, base, r).map(relabel)) {
      let b = blockers.get(label)
      if (!b) blockers.set(label, (b = { label, recipes: 0, examples: [] }))
      b.recipes++
      if (b.examples.length < 3) b.examples.push(r.id)
    }
  }
  // Orphans: a recipe asks for it, and nothing at all gives it.
  const orphanInputs = []
  const emptyTags = new Map()
  for (const r of real) {
    r.slots.forEach((alts, s) => {
      if (!alts.length) {
        const label = relabel(r.labels[s])
        let e = emptyTags.get(label)
        if (!e) emptyTags.set(label, (e = { label, recipes: [] }))
        e.recipes.push(r.id)
      }
    })
  }
  const soleAsks = new Map()
  for (const r of real) for (const alts of r.slots) if (alts.length === 1) soleAsks.set(alts[0], (soleAsks.get(alts[0]) ?? 0) + 1)
  for (const n of noProducer) if (soleAsks.has(n)) orphanInputs.push(n)
  // Never mentioned: registered, and no recipe or loot table names it.
  const unmentioned = noProducer.filter((n) => !g.consumers[n].length && !g.uses[n].length)
  const unknownRefs = nodes.filter((n) => !registered(n))

  // Cycles over recipes that fire.
  const fires = (r) => base.fired[r.index] >= 0 && r.cost === 1 && !r.src.extras.derived
  const comps = core.cycles(g, fires)
  const loopUse = (r) => base.fired[r.index] >= 0 && !r.src.extras.derived && (r.cost === 1 || r.type === 'loot:block')
  const gain = core.gainLoops(g, loopUse, 25)

  // Recycling: a single-input recipe that hands back more than a multi-input recipe took.
  const recyclers = new Map()
  for (const r of real) {
    if (r.slots.length !== 1 || base.fired[r.index] < 0) continue
    for (const a of r.slots[0]) {
      let ways = recyclers.get(a)
      if (!ways) recyclers.set(a, (ways = []))
      ways.push({ recipe: r, back: r.outputs.map((o) => ({ alts: [o.node], qty: o.qty / r.counts[0] })) })
    }
  }
  const recycling = core.refunds(g, (r) => fires(r) && r.slots.length > 1, recyclers)

  // Routes.
  const routeCounts = nodes.filter((n) => base.depth[n] >= 0).map((n) => ({ n, ...core.routes(g, base, n) }))
  const depths = countBy(nodes.filter((n) => registered(n) && base.depth[n] >= 0), (n) => base.depth[n]).sort((a, b) => a[0] - b[0])

  // Machines and recipe types.
  const types = new Map()
  for (const r of real) {
    let t = types.get(r.type)
    if (!t) types.set(r.type, (t = { type: r.type, recipes: 0, fire: 0, unreadable: 0, generic: 0 }))
    t.recipes++
    if (base.fired[r.index] >= 0) t.fire++
    if (r.unreadable) t.unreadable++
    if (r.src.adapter === 'generic') t.generic++
  }
  for (const t of types.values()) {
    const spec = pack.machines[t.type]
    if (spec) {
      t.machine = spec.machine
      t.with = spec.with ?? []
      t.also = spec.also ?? []
      t.machineReachable = [spec.machine, ...(spec.also ?? [])].some((id) => base.depth[g.index.get(`item:${id}`) ?? -1] >= 0)
    }
  }
  return {
    variants, real, unreachable, noProducer, blocked, blockers: [...blockers.values()].sort((a, b) => b.recipes - a.recipes),
    orphanInputs, emptyTags: [...emptyTags.values()].sort((a, b) => b.recipes.length - a.recipes.length), unmentioned, unknownRefs,
    comps, gain, recycling, routeCounts, depths, soleAsks, types: [...types.values()].sort((a, b) => b.recipes - a.recipes),
    uncrafting: analyseUncrafting(pack, fires),
  }
}

/** What the Uncrafting Table would do to the pack as configured, whether or not --uncrafting put it in the graph. */
function analyseUncrafting(pack, fires) {
  const { graph: g, base, core } = pack
  const u = uncraftable(pack.recipes, pack.tags, pack.data)
  const byId = new Map(g.recipes.map((r) => [r.id, r]))
  const banned = new Set([...u.bannedIngredients].map((i) => g.index.get(`item:${i}`)).filter((n) => n !== undefined))
  const unmakers = new Map()
  let swaps = 0
  const swapTags = new Map()
  for (const src of u.recipes) {
    const r = byId.get(src.id)
    if (!r || base.fired[r.index] < 0 || r.outputs.length !== 1) continue
    const item = r.outputs[0].node
    const back = r.slots.map((alts, s) => ({ alts: alts.filter((a) => !banned.has(a) && base.depth[a] >= 0), qty: r.counts[s] / r.outputs[0].qty }))
    let ways = unmakers.get(item)
    if (!ways) unmakers.set(item, (ways = []))
    ways.push({ recipe: r, back })
    // A slot with several obtainable members: craft with one, uncraft, take another.
    let any = false
    back.forEach((p, s) => {
      if (p.alts.length > 1) {
        any = true
        swapTags.set(r.labels[s], Math.max(swapTags.get(r.labels[s]) ?? 0, p.alts.length))
      }
    })
    if (any) swaps++
  }
  const gains = core.refunds(g, fires, unmakers)
  return { settings: u.settings, reversible: u.recipes.length, usable: [...unmakers.values()].reduce((a, w) => a + w.length, 0), gains, swaps, swapTags: [...swapTags].sort((a, b) => b[1] - a[1]) }
}

// --- Locks and choice pairs ----------------------------------------------------------------------

const csv = (v) => (v ? String(v).split(',').map((x) => x.trim()).filter(Boolean) : [])
const bare = (key) => key.replace(/^item:/, '')

/** Reach under a lock, against the base: what is lost, by namespace, and each goal's fate. */
function lockReport(pack, lock, goals = []) {
  const { graph: g, base, core } = pack
  const after = core.reach(g, lock)
  const gone = core.lost(base, after).filter((n) => !after.lockedNode[n])
  const lockedItems = [...after.lockedNode].map((v, n) => (v && base.depth[n] >= 0 ? n : -1)).filter((n) => n >= 0)
  const goalRows = goals.map((id) => {
    const n = g.index.get(id.includes(':') && /^(item|fluid):/.test(id) ? id : `item:${id}`)
    return { id, known: n !== undefined, before: n !== undefined && base.depth[n] >= 0, after: n !== undefined && after.depth[n] >= 0, depthBefore: n === undefined ? -1 : base.depth[n], depthAfter: n === undefined ? -1 : after.depth[n] }
  })
  let lockedRecipes = 0
  for (const r of g.recipes) if (after.lockedRecipe[r.index] && r.cost === 1) lockedRecipes++
  return { after, gone, lockedItems, lockedRecipes, goals: goalRows, unknown: core.lockedNodes(g, lock.items).unknown }
}

/**
 * A choice pair: taking side A locks side B's items, and the other way round.
 * A pair holds when each side's items can be had today, and locking either side
 * loses no goal. Goals: the pair's own, and `always` (by default every
 * faetouched: item reachable today).
 */
function checkPairs(pack, file) {
  const { graph: g, base } = pack
  const always = file.always_goals ?? g.keys.filter((k, n) => k.startsWith('item:faetouched:') && base.depth[n] >= 0).map(bare)
  const rows = []
  for (const pair of file.pairs) {
    const row = { id: pair.id, name: pair.name, sides: [], goals: pair.goals ?? [], notes: [] }
    for (const [side, other] of [[pair.a, pair.b], [pair.b, pair.a]]) {
      const info = { name: side.name, items: [] }
      for (const id of side.items ?? []) {
        const n = g.index.get(`item:${id}`)
        const registered = pack.items.has(id)
        const via = n !== undefined && base.via[n] >= 0 ? g.recipes[base.via[n]] : undefined
        const uses = n === undefined ? 0 : g.consumers[n].filter((ri) => g.recipes[ri].cost === 1).length
        const machineFor = n === undefined ? [] : [...new Set(g.recipes.filter((r) => r.cost === 1 && r.needs.some((alts) => alts.includes(n))).map((r) => r.type))]
        info.items.push({ id, registered, reachable: n !== undefined && base.depth[n] >= 0, depth: n === undefined ? -1 : base.depth[n], via: via ? `${via.type} (${via.id})` : undefined, uses, machineFor })
      }
      // This side is taken: the other side's items are locked.
      if ((other.items ?? []).length) {
        const rep = lockReport(pack, { items: other.items }, [...new Set([...(pair.goals ?? []), ...always])])
        info.lockedOther = { lost: rep.gone.map((n) => g.keys[n]), goalsLost: rep.goals.filter((x) => x.before && !x.after).map((x) => x.id), goalsUnreachable: rep.goals.filter((x) => !x.before).map((x) => x.id) }
      }
      row.sides.push(info)
    }
    const [a, b] = row.sides
    if (!a.items.length || !b.items.length) row.verdict = 'not checkable'
    else if ([...a.items, ...b.items].some((i) => !i.registered)) row.verdict = 'fails'
    else if ([...a.items, ...b.items].some((i) => !i.reachable)) row.verdict = 'fails'
    else if (a.lockedOther.goalsLost.length || b.lockedOther.goalsLost.length) row.verdict = 'fails'
    else if ((pair.goals ?? []).some((id) => a.lockedOther.goalsUnreachable.includes(id))) row.verdict = 'fails'
    else row.verdict = 'holds'
    rows.push(row)
  }
  return { rows, always: always.length }
}

// --- Output --------------------------------------------------------------------------------------

const table = (head, rows) => [`| ${head.join(' | ')} |`, `|${head.map(() => '---').join('|')}|`, ...rows.map((r) => `| ${r.join(' | ')} |`)].join('\n')
const code = (s) => '`' + s + '`'
const pct = (a, b) => (b ? `${((100 * a) / b).toFixed(1)}%` : '-')
const fmt = (x) => (Number.isInteger(x) ? String(x) : x.toFixed(3).replace(/0+$/, '').replace(/\.$/, ''))

function renderReport(pack, a, top = 25) {
  const { graph: g, base } = pack
  const key = (n) => code(bare(g.keys[n]))
  const core = (n) => !a.variants.has(pack.core.nsOfKey(g.keys[n]))
  const L = []
  const sourceTypes = countBy(g.recipes.filter((r) => r.cost === 0), (r) => r.type)
  const reachable = g.keys.filter((_, n) => base.depth[n] >= 0).length
  const registered = pack.items.size + pack.fluids.size
  L.push('## The graph', '')
  L.push(`Export of ${pack.exportedAt ?? 'unknown date'}, ${pack.exported} recipes: ${pack.dropped.viewerOnly} of viewer-only types left out, ${pack.dropped.workbench} Chipped workbench recipes read as exchanges inside their tags, ${pack.dropped.unknown.size} unregistered IDs removed from slots. ${a.real.length} recipes in the graph, ${pack.items.size} registered items and ${pack.fluids.size} fluids. ${a.real.filter((r) => base.fired[r.index] >= 0).length} recipes can run (${pct(a.real.filter((r) => base.fired[r.index] >= 0).length, a.real.length)}); ${registered - a.unreachable.length} of ${registered} items and fluids can be reached (${pct(registered - a.unreachable.length, registered)}).`, '')
  L.push(`Mode: ${pack.opts.strict ? 'strict (no presumed sources)' : 'presumed sources on'}, machines ${pack.opts.machines === false ? 'ignored' : 'required'}, Uncrafting Table ${pack.opts.uncrafting ? 'in the graph' : 'not in the graph'}.`, '')
  L.push(table(['Source kind', 'Tables or entries'], sourceTypes.map(([t, n]) => [code(t), n])), '')
  if (pack.presumed.length) L.push(`Presumed sources by namespace: ${countBy(pack.presumed, (r) => nsOf(r.extras.block)).slice(0, 15).map(([n, c]) => `${n} ${c}`).join(', ')}${countBy(pack.presumed, (r) => nsOf(r.extras.block)).length > 15 ? ', ...' : ''}.`, '')
  if (pack.warnings.length) L.push('Warnings: ' + pack.warnings.join('; '), '')

  L.push('## Unreachable items', '')
  L.push(`${a.unreachable.length} registered items and fluids have no chain from the sources: ${a.noProducer.length} that nothing makes or drops, and ${a.blocked.length} whose recipes all need something unreachable. ${a.unreachable.filter(core).length} are outside the variant namespaces (${[...a.variants].join(', ')}).`, '')
  const byNs = countBy(a.unreachable, (n) => pack.core.nsOfKey(g.keys[n]))
  const madeNs = new Map(countBy(a.blocked, (n) => pack.core.nsOfKey(g.keys[n])))
  L.push(table(['Namespace', 'Unreachable', 'Of those, with a recipe that cannot run'], byNs.slice(0, top).map(([n, c]) => [n, c, madeNs.get(n) ?? 0])), '')
  if (byNs.length > top) L.push(`${byNs.length - top} more namespaces: ${byNs.slice(top).map(([n, c]) => `${n} ${c}`).join(', ')}.`, '')
  L.push('### What stands in the way', '', 'Slots that nothing reachable fills, by the number of recipes that cannot run for want of them.', '')
  L.push(table(['Missing', 'Recipes', 'For example'], a.blockers.slice(0, top).map((b) => [code(b.label), b.recipes, code(b.examples[0])])), '')

  L.push('## Orphans', '')
  L.push(`${a.orphanInputs.length} items are asked for by a recipe and given by nothing (no recipe, no loot, no source); ${a.emptyTags.filter((e) => !e.label.startsWith('unregistered ')).length} tags used as an input have no member, and ${a.emptyTags.filter((e) => e.label.startsWith('unregistered ')).length} slots ask for an item that is not registered. ${a.unmentioned.length} registered items are named by no recipe and no loot table at all. ${pack.dropped.unknown.size} IDs appear in recipes and are not registered.`, '')
  const orphanCore = a.orphanInputs.filter(core)
  L.push(table(['Orphan input (outside variant namespaces)', 'Recipes asking'], orphanCore.map((n) => [n, a.soleAsks.get(n)]).sort((x, y) => y[1] - x[1]).slice(0, top).map(([n, c]) => [key(n), c])), '')
  const empty = a.emptyTags.filter((e) => !e.label.startsWith('unregistered '))
  if (empty.length) L.push(table(['Empty tag', 'Recipes', 'For example'], empty.slice(0, top).map((e) => [code(e.label), e.recipes.length, code(e.recipes[0])])), '')
  if (pack.dropped.unknown.size) L.push(`Unregistered IDs by namespace: ${countBy([...pack.dropped.unknown.keys()], (k) => pack.core.nsOfKey(k)).map(([n, c]) => `${n} ${c}`).join(', ')}. Most asked for: ${[...pack.dropped.unknown].sort((x, y) => y[1] - x[1]).slice(0, 8).map(([k, c]) => `${code(k)} (${c})`).join(', ')}.`, '')

  L.push('## Cycles', '')
  const inCycle = a.comps.reduce((s, c) => s + c.length, 0)
  L.push(`${a.comps.length} groups of items can be turned into one another by recipes that run (${inCycle} items in all). Sizes: ${countBy(a.comps, (c) => (c.length > 20 ? '21+' : c.length <= 2 ? String(c.length) : c.length <= 5 ? '3-5' : '6-20')).map(([s, n]) => `${s}: ${n}`).join(', ')}.`, '')
  L.push(table(['Size', 'Namespaces', 'Members (first few)'], a.comps.slice(0, 12).map((c) => [c.length, countBy(c, (n) => pack.core.nsOfKey(g.keys[n])).slice(0, 4).map(([n, k]) => `${n} ${k}`).join(', '), c.slice(0, 4).map(key).join(', ')])), '')

  L.push('## Loops that give back more than they take', '')
  const gains = a.gain.loops.filter((l) => l.gain > 1 + 1e-9)
  const free = a.gain.loops.filter((l) => l.gain <= 1 + 1e-9)
  L.push(`Through recipes with one consumed input: ${gains.length} loops return more than one unit per unit put in, and ${free.length} return the unit whole with other outputs on the side.${a.gain.truncated ? ' The search stopped at its cap in at least one group, so there are more.' : ''} Chances count as expected values; loot counts as its largest roll without Fortune.`, '')
  const loopRow = (l) => [fmt(l.gain), l.steps.map((s) => `${key(s.from)} -> ${key(s.to)} x${fmt(s.gain)} (${code(s.recipe.id)})`).join('; '), l.byproducts.map((b) => key(b.node)).join(', ') || '-']
  if (gains.length) L.push(table(['Gain', 'Loop', 'Also gives'], gains.slice(0, top).map(loopRow)), '')
  if (free.length) L.push('Lossless loops with free by-products:', '', table(['Gain', 'Loop', 'Also gives'], free.slice(0, top).map(loopRow)), '')
  L.push('### Recycling', '', `${a.recycling.length} pairs where a one-input recipe hands back at least everything a several-input recipe took, and more.`, '')
  const refundRow = (r) => [key(r.item), `${code(r.make.id)} (${r.make.type})`, `${code(r.unmake.id)} (${r.unmake.type})`, fmt(r.cost), fmt(r.back)]
  if (a.recycling.length) L.push(table(['Item', 'Made by', 'Taken apart by', 'Inputs per unit', 'Back per unit'], a.recycling.slice(0, top).map(refundRow)), '')
  const u = a.uncrafting
  L.push('### The Uncrafting Table', '')
  L.push(`Config: ${u.settings.cfgFound ? '' : 'twilightforest-common.toml not found, defaults assumed; '}uncrafting ${u.settings.off ? 'off' : 'on'}, shapeless recipes ${u.settings.shapeless ? 'included' : 'not included'}, ${u.settings.disabled.length} recipes and ${u.settings.mods.length} mods listed. ${u.reversible} crafting recipes can be reversed, ${u.usable} of them for items that can be made today.`, '')
  const gainItems = new Set(u.gains.map((r) => r.item))
  L.push(`${gainItems.size} items can be made one way and uncrafted another for more than they cost (${u.gains.length} recipe pairs). By the type of the cheap recipe: ${countBy(u.gains, (r) => r.make.type).map(([t, n]) => `${t} ${n}`).join(', ') || 'none'}. Outside the variant namespaces: ${[...gainItems].filter(core).length} items.`, '')
  const seenItems = new Set()
  const firstPer = u.gains.filter((r) => core(r.item) && !seenItems.has(r.item) && seenItems.add(r.item))
  if (firstPer.length) L.push(table(['Item', 'Made by', 'Uncrafted by', 'Inputs per unit', 'Back per unit'], firstPer.slice(0, top).map(refundRow)), '')
  L.push(`${u.swaps} reversible recipes have a slot with more than one obtainable member, so crafting with one member and uncrafting returns another: a free exchange inside ${u.swapTags.length} tags or slots. Widest: ${u.swapTags.slice(0, 8).map(([t, n]) => `${code(t)} (${n})`).join(', ')}.`, '')

  L.push('## Routes', '')
  const items = a.routeCounts.filter((r) => g.keys[r.n].startsWith('item:'))
  const bucket = (r) => (r.usable === 0 ? '0 (sources only)' : r.usable >= 5 ? '5+' : String(r.usable))
  L.push('Recipes that make each reachable item and can run (sources and loot aside).', '', table(['Routes', 'Items', 'Outside variant namespaces'], countBy(items, bucket).sort((x, y) => (x[0] < y[0] ? -1 : 1)).map(([b, n]) => [b, n, items.filter((r) => bucket(r) === b && core(r.n)).length])), '')
  const most = items.slice().sort((x, y) => y.usable - x.usable).slice(0, 10)
  L.push(`Most routes: ${most.map((r) => `${key(r.n)} ${r.usable}`).join(', ')}.`, '')
  L.push('Chain depth (recipe steps on the shortest chain from the sources):', '', table(['Depth', 'Items and fluids'], a.depths.map(([d, n]) => [d, n])), '')
  const deepest = g.keys.map((_, n) => n).filter((n) => base.depth[n] >= 0).sort((x, y) => base.depth[y] - base.depth[x]).slice(0, 10)
  L.push(`Deepest: ${deepest.map((n) => `${key(n)} ${base.depth[n]}`).join(', ')}.`, '')

  L.push('## Machines and recipe types', '')
  L.push(table(['Recipe type', 'Recipes', 'Can run', 'Machine', 'With', 'Also runs in', 'Read by fallback'], a.types.map((t) => [code(t.type), t.recipes, t.fire, t.machine ? code(t.machine) + (t.machineReachable ? '' : ' (unreachable)') : '-', (t.with ?? []).map(code).join(', ') || '-', (t.also ?? []).map(code).join(', ') || '-', t.generic || '-'])), '')
  const byMachine = new Map()
  for (const t of a.types) for (const m of t.machine ? [t.machine, ...t.with, ...t.also] : []) byMachine.set(m, [...(byMachine.get(m) ?? []), t.type])
  L.push('By machine:', '', table(['Machine', 'Recipe types'], [...byMachine].sort((x, y) => y[1].length - x[1].length).map(([m, ts]) => [code(m), ts.map(code).join(', ')])), '')
  return L.join('\n')
}

function renderPairs(pack, res) {
  const L = []
  L.push(`Goals checked for every pair: the pair's own, and ${res.always} \`faetouched:\` items that can be reached today.`, '')
  L.push(table(['Pair', 'Verdict', 'Side A items', 'Side B items', 'Lost when B is locked', 'Lost when A is locked', 'Goals lost'], res.rows.map((r) => {
    const side = (s) => s.items.map((i) => `${code(i.id)} ${!i.registered ? 'NOT REGISTERED' : i.reachable ? `depth ${i.depth}, ${i.uses} uses` : 'UNREACHABLE'}`).join('; ') || '(placeholder)'
    const lostN = (s) => (s.lockedOther ? String(s.lockedOther.lost.length) : '-')
    const goals = [...new Set(r.sides.flatMap((s) => (s.lockedOther ? [...s.lockedOther.goalsLost, ...s.lockedOther.goalsUnreachable.filter((x) => r.goals.includes(x))] : [])))]
    return [`${r.id} ${r.name}`, r.verdict, side(r.sides[0]), side(r.sides[1]), lostN(r.sides[0]), lostN(r.sides[1]), goals.map(code).join(', ') || 'none']
  })), '')
  for (const r of res.rows) {
    for (const [i, s] of r.sides.entries()) {
      if (!s.lockedOther || !s.lockedOther.lost.length) continue
      const lostList = s.lockedOther.lost.map(bare)
      L.push(`- **${r.id}, ${r.sides[1 - i].name} locked** loses ${lostList.length}: ${lostList.slice(0, 12).map(code).join(', ')}${lostList.length > 12 ? ', ...' : ''}`)
    }
    for (const s of r.sides) for (const it of s.items) if (it.machineFor.length) L.push(`- **${r.id}**: ${code(it.id)} is the machine for ${it.machineFor.map(code).join(', ')}`)
  }
  return L.join('\n')
}

function renderItem(pack, id) {
  const { graph: g, base, core } = pack
  const n = g.index.get(/^(item|fluid):/.test(id) ? id : `item:${id}`)
  if (n === undefined) return `${id}: not in the graph (not registered, and no recipe names it)`
  const L = [`${g.keys[n]}: ${base.depth[n] < 0 ? 'UNREACHABLE' : `depth ${base.depth[n]}`}`]
  const rt = core.routes(g, base, n)
  L.push(`made by ${rt.recipes} recipes (${rt.usable} can run) and ${rt.sources} sources; used by ${g.consumers[n].length} recipes`)
  for (const ri of g.producers[n]) {
    const r = g.recipes[ri]
    const missing = base.fired[ri] >= 0 ? '' : '  MISSING: ' + core.unsatisfied(g, base, r).join(', ')
    L.push(`  ${base.fired[ri] >= 0 ? 'ok ' : 'no '} ${r.type}  ${r.id}${missing}`)
  }
  if (base.depth[n] >= 0) {
    L.push('shortest chain:')
    for (const s of core.chain(g, base, n, 40)) L.push(`  ${s.recipe.type}  ${s.recipe.id}  <- ${s.picks.map((p) => bare(g.keys[p])).join(', ') || '(source)'}`)
  }
  return L.join('\n')
}

// --- Command line ----------------------------------------------------------------------------------

function parseArgs(argv) {
  const out = { _: [] }
  for (let i = 0; i < argv.length; i++) {
    const a = argv[i]
    if (!a.startsWith('--')) out._.push(a)
    else if (['--strict', '--no-machines', '--uncrafting'].includes(a)) out[a.slice(2)] = true
    else out[a.slice(2)] = argv[++i]
  }
  return out
}

async function main() {
  const args = parseArgs(process.argv.slice(2))
  const cmd = args._[0]
  if (!cmd || !['report', 'item', 'lock', 'pairs'].includes(cmd)) {
    console.error('usage: node tools/recipe-graph.js report|item <id>|lock|pairs [--data <folder>] [--strict] [--no-machines] [--uncrafting]\nSee the top of this file.')
    process.exit(2)
  }
  const pack = await loadPack({ data: args.data, strict: !!args.strict, machines: !args['no-machines'], uncrafting: !!args.uncrafting })
  for (const w of pack.warnings) console.error('warning: ' + w)
  const g = pack.graph
  if (cmd === 'item') console.log(renderItem(pack, args._[1] ?? ''))
  else if (cmd === 'report') {
    const a = analyse(pack)
    const text = renderReport(pack, a)
    if (args.out) fs.writeFileSync(args.out, text + '\n')
    else console.log(text)
    if (args.json) {
      const k = (n) => g.keys[n]
      fs.writeFileSync(args.json, JSON.stringify({
        exportedAt: pack.exportedAt, options: pack.opts,
        unreachable: { noProducer: a.noProducer.map(k), blocked: a.blocked.map(k) },
        blockers: a.blockers, orphanInputs: a.orphanInputs.map(k), emptyTags: a.emptyTags, unmentioned: a.unmentioned.map(k), unknownRefs: [...pack.dropped.unknown.keys()],
        presumed: pack.presumed.map((r) => r.extras.block),
        cycles: a.comps.map((c) => c.map(k)),
        gainLoops: a.gain.loops.map((l) => ({ gain: l.gain, steps: l.steps.map((s) => ({ recipe: s.recipe.id, from: k(s.from), to: k(s.to), gain: s.gain })), byproducts: l.byproducts.map((b) => k(b.node)) })),
        recycling: a.recycling.map((r) => ({ item: k(r.item), make: r.make.id, unmake: r.unmake.id, cost: r.cost, back: r.back })),
        uncrafting: { ...a.uncrafting, gains: a.uncrafting.gains.map((r) => ({ item: k(r.item), make: r.make.id, makeType: r.make.type, unmake: r.unmake.id, cost: r.cost, back: r.back })) },
        depth: Object.fromEntries(g.keys.map((key, n) => [key, pack.base.depth[n]]).filter(([, d]) => d >= 0)),
      }))
    }
    if (args.out || args.json) console.log(`wrote ${[args.out, args.json].filter(Boolean).join(', ')}`)
  } else if (cmd === 'lock') {
    let lock = { mods: csv(args.mods), types: csv(args.types), recipes: csv(args.recipes), items: csv(args.items) }
    let goals = csv(args.goals)
    if (args.stage) {
      const file = readJson(args['lock-file'] ?? path.join(__dirname, 'recipe-graph-locks.json'))
      const names = csv(args.stage)
      for (const name of names) {
        const st = file.stages?.[name]
        if (!st) throw new Error(`stage ${name} is not in the lock file (it has: ${Object.keys(file.stages ?? {}).join(', ') || 'none'})`)
        lock = pack.core.mergeLocks(lock, st)
        goals = goals.concat(st.goals ?? [])
      }
    }
    const rep = lockReport(pack, lock, goals)
    for (const u of rep.unknown) console.error('warning: unknown item in the lock: ' + u)
    console.log(`locked: ${rep.lockedRecipes} recipes, ${rep.lockedItems.length} reachable items`)
    console.log(`lost besides: ${rep.gone.length} items and fluids that could be reached before`)
    for (const [n, c] of countBy(rep.gone, (x) => pack.core.nsOfKey(g.keys[x]))) console.log(`  ${n} ${c}`)
    for (const n of rep.gone.slice(0, 60)) console.log('  - ' + g.keys[n])
    if (rep.gone.length > 60) console.log(`  ... ${rep.gone.length - 60} more`)
    for (const x of rep.goals) console.log(`goal ${x.id}: ${!x.known ? 'UNKNOWN ID' : x.after ? `reachable (depth ${x.depthBefore} -> ${x.depthAfter})` : x.before ? 'LOST' : 'unreachable even unlocked'}`)
    if (rep.goals.some((x) => !x.after)) process.exitCode = 1
  } else if (cmd === 'pairs') {
    const res = checkPairs(pack, readJson(args._[1] ?? path.join(__dirname, 'recipe-graph-pairs.json')))
    const text = renderPairs(pack, res)
    if (args.out) fs.writeFileSync(args.out, text + '\n')
    else console.log(text)
    if (args.json) fs.writeFileSync(args.json, JSON.stringify(res, null, 1))
  }
}

module.exports = { prepare, worldRules, missingMachines, loadPack, analyse, analyseUncrafting, lockReport, checkPairs, renderReport, renderPairs, renderItem, sourceRecipes, lootItems, uncraftable, uncraftReverse, UNCRAFT_TYPE, synthetic }

if (require.main === module) main().catch((e) => { console.error(e.message); process.exit(1) })
