#!/usr/bin/env node
// What a survival player can still get from The Twilight Forest now its dimension is closed (issue 16, ADR 0011), and
// the list of items the recipe viewer hides because nothing gives them any more.
//
//   node tools/twilight-closed.js [--data <project folder>]            the report
//   node tools/twilight-closed.js --why <id> [--data ...]              how an item is still made, or what stands in the way
//   node tools/twilight-closed.js --check | --write [--data ...]       compare or rewrite the hide list
//
// The list is minecraft/kubejs/client_scripts/faetouched_twilight_hidden.js, between its two marker lines. Run --write
// after a change that gives a Twilight item a source (a trade, a drop, a recipe) and a fresh export of the game.
//
// Reads the game's export through tools/recipe-graph.js (a worktree has none, so name the main folder with --data).
// The walk starts from what the world gives without the dimension:
//   - blocks that features place in biomes outside the dimension (the 12 biomes of the is_overworld tag are outside);
//   - Dynamic Trees' loot for species its world generation places in those biomes;
//   - loot of the Twilight creatures ADR 0011 keeps, whether or not they spawn yet;
//   - every other mod's loot;
//   - PLACED and WORLD below: what code does, which no data file shows.
// Structures of the mod count for nothing: each of its biome tags is empty or names a biome of the dimension only.
'use strict'
const fs = require('node:fs')
const path = require('node:path')
const { loadPack } = require('./recipe-graph')
const { exportFiles } = require('./export-files')

const REPO = path.resolve(__dirname, '..')
const HIDDEN = path.join(REPO, 'minecraft', 'kubejs', 'client_scripts', 'faetouched_twilight_hidden.js')
const BEGIN = '  // <hidden: written by tools/twilight-closed.js --write>'
const END = '  // </hidden>'
const TF = 'twilightforest:'
const DT = 'dttwilightforest:'

// ADR 0011's Twilight creatures. The others are not placed anywhere, so their drops count for nothing.
const KEPT = ['redcap', 'redcap_sapper', 'kobold', 'skeleton_druid', 'wraith', 'hostile_wolf', 'mist_wolf', 'deer', 'raven', 'troll', 'tiny_bird', 'boar', 'dwarf_rabbit', 'quest_ram']
// The quest ram pays from this table when it has its 16 wools (data/twilightforest/twilight/quests/questing_ram.json).
const KEPT_LOOT = ['entities/questing_ram_rewards']

// Blocks a feature's code places without naming them in its data (Twilight's source, world/components/feature), by feature type.
const PLACED = {
  'twilightforest:fallen_hollow_log': ['firefly', 'moss_patch', 'twilight_oak_leaves', 'twilight_oak_log'],
  'twilightforest:fallen_leaves': ['fallen_leaves', 'mayapple'],
  'twilightforest:huge_lily_pad': ['huge_lily_pad'],
  'twilightforest:huge_water_lily': ['huge_water_lily'],
}
// The same for Dynamic Trees' own features: fireflies on trunks, roots with liveroots under them.
const TREE_FEATURES = {
  'dttwilightforest:firefly': ['firefly'],
  'dttwilightforest:underground_roots': ['root', 'liveroot_block'],
}
// Things done in the world by code: [what is needed, what it gives].
const WORLD = [
  [['firefly', 'mason_jar'], 'firefly_jar'],
  [['cicada', 'mason_jar'], 'cicada_jar'],
  [['magic_map'], 'filled_magic_map'],
  [['maze_map'], 'filled_maze_map'],
  [['ore_map'], 'filled_ore_map'],
  [['minecraft:skeleton_skull', 'minecraft:candle'], 'skeleton_skull_candle'],
  [['minecraft:wither_skeleton_skull', 'minecraft:candle'], 'wither_skeleton_skull_candle'],
  [['minecraft:zombie_head', 'minecraft:candle'], 'zombie_skull_candle'],
  [['minecraft:creeper_head', 'minecraft:candle'], 'creeper_skull_candle'],
  [['minecraft:piglin_head', 'minecraft:candle'], 'piglin_skull_candle'],
  [['minecraft:player_head', 'minecraft:candle'], 'player_skull_candle'],
  // Dynamic Trees makes a mega species' seed from four of the plain one's, by code. Two other add-ons name their own giant
  // spruce for the same tree, and which one wins is not settled, so this one counts as made.
  [['dynamictrees:mega_spruce_seed'], 'dttwilightforest:giga_spruce_seed'],
]

// The four magic trees (issue 16): removed whether or not something would give them. Other mods make signs, boats,
// shelves and tall doors of their woods; those recipes swap a wood inside an oak ingredient, which the graph can't read.
// kubejs/server_scripts/faetouched_magic_trees.js removes the recipes by the same pattern.
const MAGIC = /^(?:twilightforest:(?:hollow_|stripped_)?(?:time|transformation|mining|sorting)_(?!powder)|dttwilightforest:(?:time|transformation|mining|sorting)_|(?:supplementaries|suppsquared):twilightforest\/(?:way_sign|cannon_boat|item_shelf)_(?:time|transformation|mining|sorting)$|dramaticdoors:(?:short|tall)_(?:time|trans|mine|sorting)wood_door$)/
const isMagic = (id) => MAGIC.test(id)
// Spawn eggs have no source in any mod; the author keeps the creatures at hand, so they stay listed.
const isEgg = (id) => id.endsWith('_spawn_egg')

// Items our design pages name. Twilight materials stay open for the pack's own chains (knowledge/gameplay/materials/
// chains-and-catalogue.md), so these stay listed even with no source left; the report lists the ones that need a new one.
const NAMED = {
  'knowledge/gameplay/story/cast-and-plotline.md': ['steeleaf_ingot', 'knightmetal_ingot', 'arctic_fur', 'fiery_ingot'],
  // "arctic_fur gear" and "fiery_ingot arms"
  'knowledge/gameplay/story/choice-matrix.md': ['ice_bomb', 'fiery_block', 'arctic_helmet', 'arctic_chestplate', 'arctic_leggings', 'arctic_boots', 'fiery_sword', 'fiery_pickaxe'],
  // "Twilight stacking-effect berries" and the noble payments
  'knowledge/world/worldgen/dimensions.md': ['carminite', 'naga_scale', 'transformation_powder', 'blightberry', 'duskberry', 'maloberry', 'skyberry', 'stingberry'],
  'knowledge/gameplay/gases/reactions.md': ['coronation_carpet'],
}
const isNamed = (id) => Object.values(NAMED).some((ids) => ids.some((i) => TF + i === id))

const readJson = (f) => JSON.parse(fs.readFileSync(f, 'utf8'))
const strings = (v, out = []) => {
  if (typeof v === 'string') out.push(v)
  else if (v && typeof v === 'object') for (const x of Object.values(v)) strings(x, out)
  return out
}
const section = (dir, name) => Object.assign({}, ...exportFiles(dir, name).files.map(readJson))

/** Every feature the given biomes use, followed through placed and configured features, and the blocks they place. */
function featuresOf(biomes, placed, configured, isOutside) {
  const seen = new Set()
  const queue = []
  for (const [id, b] of Object.entries(biomes)) if (isOutside(id) && b.biome) queue.push(...strings(b.biome.features))
  while (queue.length) {
    const id = queue.pop()
    if (seen.has(id)) continue
    seen.add(id)
    for (const s of [...strings(placed[id]), ...strings(configured[id])]) if (placed[s] || configured[s]) queue.push(s)
  }
  const blocks = new Set()
  for (const id of seen) {
    const c = configured[id]
    if (!c) continue
    for (const s of strings(c)) blocks.add(s)
    for (const b of PLACED[c.type] ?? []) blocks.add(TF + b)
  }
  return { features: seen, blocks }
}

/** Dynamic Trees species placed outside the dimension: { species: [biomes] }, from its world_gen files. */
function speciesOf(worldGens, isOutside) {
  const out = new Set()
  for (const gen of worldGens) for (const rule of gen) {
    const name = rule.select && rule.select.name
    if (typeof name === 'string' && name.startsWith(TF) && !isOutside(name)) continue
    for (const s of Object.keys((rule.apply && rule.apply.species && rule.apply.species.random) || {})) if (s.startsWith(DT)) out.add(s)
  }
  return out
}

/** Whether a source recipe of the graph tool still gives something with the dimension closed. */
function stillGives(r, world) {
  if (r.type === 'source:seed') return !r.id.startsWith(`seed:${TF}`)
  const id = r.id.replace(/^(?:loot|worldgen):/, '')
  const table = /^(twilightforest|dttwilightforest):(.*)$/.exec(id)
  if (!table) return true
  const [, ns, rest] = table
  if (ns === 'dttwilightforest') {
    const tree = /^trees\/(?:[a-z_]+)\/(.*)$/.exec(rest)
    return tree ? world.treeParts.has(tree[1]) : r.type !== 'source:worldgen'
  }
  if (r.type === 'source:worldgen') return world.blocks.has(TF + rest.replace(/^blocks\//, ''))
  if (r.type === 'source:mob' || rest.startsWith('entities/')) return KEPT.some((k) => rest === `entities/${k}`)
  if (r.type === 'source:loot') return false
  return true // breaking or planting an item you already have
}

const made = (id, inputs, outputs) => ({
  id,
  type: 'world:twilight',
  serializer: 'synthetic',
  inputs: inputs.map((i) => ({ alts: [{ kind: 'item', id: i }] })),
  outputs: outputs.map((o) => ({ alts: [{ kind: 'item', id: o }] })),
  adapter: 'synthetic',
  extras: { cost: 0, derived: true },
  inScope: false,
})
const full = (id) => (id.includes(':') ? id : TF + id)

/** Builds the graph with the dimension open (everything the mod's data gives) and closed, and compares them. */
async function solve({ data = REPO, repo = REPO } = {}) {
  const { readEntries, readEntry, findJar, modsFolder } = require('./jar')
  const pack = await loadPack({ data })
  const exportDir = path.join(pack.data, 'minecraft', 'local', 'visualizer')
  const inOverworld = new Set(readJson(path.join(repo, 'minecraft/kubejs/data/minecraft/tags/worldgen/biome/is_overworld.json')).values)
  const isOutside = (b) => !b.startsWith(TF) || inOverworld.has(b)
  const world = featuresOf(section(exportDir, 'biomes'), section(exportDir, 'placed_features'), section(exportDir, 'configured_features'), isOutside)

  // The tree add-on's world generation, families and features are in its jar, not in the export.
  const jar = fs.readFileSync(findJar('dttwilightforest', modsFolder(pack.data)))
  const trees = new Map()
  for (const e of readEntries(jar)) {
    const name = e.name ?? e.path
    if (/^trees\/dttwilightforest\/.*\.json$/.test(name)) trees.set(name.slice('trees/dttwilightforest/'.length, -5), JSON.parse(readEntry(jar, e).toString('utf8').replace(/^\uFEFF/, '')))
  }
  const packGen = readJson(path.join(repo, 'minecraft/trees/dynamictrees/world_gen/default.json'))
  world.species = speciesOf([trees.get('world_gen/default'), packGen], isOutside)
  world.treeParts = new Set()
  const bare = (id) => String(id).replace(DT, '')
  for (const s of world.species) {
    const def = trees.get(`species/${bare(s)}`)
    if (!def) continue
    for (const x of [bare(s), bare(def.family), bare(def.leaves_properties)]) world.treeParts.add(x)
    for (const f of def.features ?? []) for (const b of TREE_FEATURES[typeof f === 'string' ? f : f.name] ?? []) world.blocks.add(TF + b)
  }

  const sources = pack.sources.recipes
  const loot = section(exportDir, 'loot')
  // A block only code places has no source recipe in the graph tool: take its drops from its loot table.
  const natural = new Set(sources.filter((r) => r.type === 'source:worldgen').map((r) => r.id))
  const placedByCode = pack.sources.candidates.filter((c) => world.blocks.has(c.block) && !natural.has(`loot:${c.id}`))
  const extra = WORLD.map(([need, gives]) => made(`world:${gives}`, need.map(full), [full(gives)]))
  for (const c of placedByCode) extra.push(made(`placed:${c.block}`, [], [...c.drops.keys()]))
  for (const t of KEPT_LOOT) extra.push(made(`kept:${t}`, [], strings(loot[TF + t]).filter((s) => pack.items.has(s))))
  // A tree gives its sapling, and a sapling its tree.
  for (const s of world.species) {
    const def = trees.get(`species/${bare(s)}`)
    if (def && def.primitive_sapling && pack.items.has(def.primitive_sapling)) extra.push(made(`tree:${s}`, [], [def.primitive_sapling]))
  }
  const registered = [...[...pack.items].map((i) => `item:${i}`), ...[...pack.fluids].map((f) => `fluid:${f}`)]
  const derived = pack.graph.recipes.map((r) => r.src).filter((r) => r.type.startsWith('world:') || r.type.startsWith('uncraft:'))
  const reach = (list) => {
    const graph = pack.core.buildGraph({ recipes: list, tags: pack.tags, machines: pack.machines, registered })
    return { graph, reach: pack.core.reach(graph) }
  }
  const nonTwilightPresumed = pack.presumed.filter((r) => !r.id.includes('twilightforest:'))
  const open = reach([...pack.recipes, ...sources, ...derived, ...extra, ...pack.presumed])
  const keptRecipes = pack.recipes.filter((r) => !touchesMagic(r))
  const closed = reach([...keptRecipes, ...sources.filter((r) => stillGives(r, world)), ...derived, ...extra, ...nonTwilightPresumed])
  const has = (g, id) => { const n = g.graph.index.get(`item:${id}`); return n !== undefined && g.reach.depth[n] >= 0 }
  const items = [...pack.items].sort()
  const own = (id) => id.startsWith(TF) || id.startsWith(DT)
  const hidden = items.filter((id) => (own(id) || has(open, id)) && (isMagic(id) || !has(closed, id)) && !isEgg(id) && !isNamed(id))
  const needSource = items.filter((id) => isNamed(id) && !has(closed, id))
  return { pack, world, open, closed, has, items, own, hidden, needSource }
}

/** Whether a recipe makes a magic tree item, or has a slot only a magic tree item fills. */
function touchesMagic(r) {
  const all = (slot) => slot.alts.length > 0 && slot.alts.every((a) => a.kind === 'item' && isMagic(a.id))
  return r.outputs.some(all) || r.inputs.some(all)
}

const listLines = (ids) => ids.map((id) => `  '${id}',`)
function readHidden(text) {
  const lines = text.split(/\r?\n/)
  const [a, b] = [lines.indexOf(BEGIN), lines.indexOf(END)]
  if (a < 0 || b < a) throw new Error(`the marker lines are missing: ${BEGIN.trim()} and ${END.trim()}`)
  return { lines, a, b, ids: lines.slice(a + 1, b).map((l) => /'([^']+)'/.exec(l)).filter(Boolean).map((m) => m[1]) }
}
const writeHidden = (text, ids) => {
  const { lines, a, b } = readHidden(text)
  return [...lines.slice(0, a + 1), ...listLines(ids), ...lines.slice(b)].join('\n')
}

function why(s, id) {
  const n = s.closed.graph.index.get(`item:${id}`)
  if (n === undefined) return [`${id} is not a registered item`]
  if (s.has(s.closed, id)) return s.pack.core.chain(s.closed.graph, s.closed.reach, n).map((x) => `${x.recipe.src.id} -> ${x.recipe.outputs.map((o) => s.closed.graph.keys[o.node]).slice(0, 4).join(', ')}`)
  const makers = s.closed.graph.producers[n].map((i) => s.closed.graph.recipes[i])
  if (!makers.length) return [`${id}: nothing gives it with the dimension closed`]
  return makers.slice(0, 12).map((r) => `${r.src.id} needs ${s.pack.core.unsatisfied(s.closed.graph, s.closed.reach, r).join(', ')}`)
}

function report(s) {
  const out = []
  const mine = s.items.filter(s.own)
  const hiddenSet = new Set(s.hidden)
  out.push(`Export of ${s.pack.exportedAt}. ${mine.length} items of The Twilight Forest and its tree add-on: ${mine.filter((i) => !hiddenSet.has(i)).length} stay listed, ${mine.filter((i) => hiddenSet.has(i)).length} hidden.`)
  out.push(`Tree species still placed: ${[...s.world.species].sort().join(', ')}`)
  const others = s.hidden.filter((i) => !s.own(i))
  out.push(`Other mods' items that only the dimension gave (${others.length}): ${others.join(', ') || 'none'}`)
  out.push(`Of the hidden, magic trees: ${s.hidden.filter(isMagic).length}`)
  out.push('', 'Named by our designs, so they stay listed; each needs a new source:')
  for (const [page, ids] of Object.entries(NAMED)) out.push(`  ${page}: ${ids.filter((i) => s.needSource.includes(TF + i)).map((i) => TF + i).join(', ') || 'none'}`)
  out.push('', 'Hidden:', ...s.hidden.map((i) => `  ${i}`))
  out.push('', 'Stay:', ...mine.filter((i) => !hiddenSet.has(i)).map((i) => `  ${i}`))
  return out
}

async function main(argv) {
  const opt = (name) => { const i = argv.indexOf(name); return i < 0 ? undefined : argv[i + 1] }
  const s = await solve({ data: opt('--data') })
  if (argv.includes('--why')) { console.log(why(s, opt('--why')).join('\n')); return 0 }
  if (argv.includes('--write') || argv.includes('--check')) {
    const text = fs.readFileSync(HIDDEN, 'utf8')
    const was = readHidden(text).ids
    const [now, before] = [new Set(s.hidden), new Set(was)]
    const added = s.hidden.filter((i) => !before.has(i))
    const gone = was.filter((i) => !now.has(i))
    console.log(`${s.hidden.length} items to hide; ${added.length} new, ${gone.length} no longer`)
    for (const i of added) console.log(`  + ${i}`)
    for (const i of gone) console.log(`  - ${i}`)
    if (argv.includes('--write')) { fs.writeFileSync(HIDDEN, writeHidden(text, s.hidden)); return 0 }
    return added.length || gone.length ? 1 : 0
  }
  console.log(report(s).join('\n'))
  return 0
}

module.exports = { MAGIC, featuresOf, speciesOf, stillGives, touchesMagic, isMagic, isEgg, isNamed, NAMED, readHidden, writeHidden, solve, KEPT, HIDDEN, BEGIN, END }
if (require.main === module) main(process.argv.slice(2)).then((c) => { process.exitCode = c }, (e) => { console.error(e.message); process.exitCode = 2 })
