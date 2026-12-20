// Builds biomes.json for the biomes tab (decision 0010, "Biomes") from the
// export: biomes (spawns and features after NeoForge biome modifiers),
// placed and configured features (ore heights and blocks), loot tables and
// entities (mob drops), and Create Ore Excavation's vein recipes.
import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'
import type { Biome, BiomesFile, Drop, Material, Mob, Ref, Spawn, Vein } from '../../src/shared/data.ts'
import { Picks, pickFile } from '../../src/shared/biome-shots.ts'

const PICKS = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..', '..', 'biome-picks.json')

/** A PNG's width / height, read from its IHDR chunk (bytes 16-23). */
function pngAspect(file: string) {
  const head = Buffer.alloc(24)
  const fd = fs.openSync(file, 'r')
  try {
    fs.readSync(fd, head, 0, 24, 0)
  } finally {
    fs.closeSync(fd)
  }
  const h = head.readUInt32BE(20)
  return h ? head.readUInt32BE(16) / h : 16 / 9
}

/** Each biome's picture (B-024): the author's pick in biome-picks.json, or a manual screenshot for one flagged "manual"; a "disable" pick marks it disabled. */
function setImages(exportDir: string, biomes: Biome[], warn: (m: string) => void) {
  if (!fs.existsSync(PICKS)) return
  const picks = Picks.safeParse(JSON.parse(fs.readFileSync(PICKS, 'utf8')))
  if (!picks.success) return warn('biome-picks.json is not a map of biome ID to pick ("manual", "disable" or { file, crop })')
  const shots = path.resolve(exportDir, '..', '..', 'screenshots')
  const missing: string[] = []
  for (const b of biomes) {
    const pick = picks.data[b.id]
    if (!pick) continue
    if (pick === 'disable') b.disabled = true
    const file = pickFile(b.id, pick)
    if (!file) continue
    if (fs.existsSync(path.join(shots, file))) {
      b.image = file
      // A manual screenshot not yet framed on the review page shows its middle.
      b.imageCrop = { ...(typeof pick === 'object' ? pick.crop : { x: 0.5, y: 0.5 }), aspect: pngAspect(path.join(shots, file)) }
    } else if (typeof pick === 'object') missing.push(b.id)
  }
  if (missing.length) warn(`${missing.length} picked biome shots are missing from minecraft/screenshots/ (${missing.slice(0, 3).join(', ')}${missing.length > 3 ? ', …' : ''})`)
}

type Json = Record<string, any>

export const readDir = (dir: string): Record<string, Json> => {
  const out: Record<string, Json> = {}
  if (!fs.existsSync(dir)) return out
  for (const f of fs.readdirSync(dir).filter((f) => f.endsWith('.json'))) Object.assign(out, JSON.parse(fs.readFileSync(path.join(dir, f), 'utf8')))
  return out
}

const MATERIAL_TYPES: Record<string, Material['kind']> = { 'minecraft:ore': 'ore', 'minecraft:scattered_ore': 'scattered_ore', 'minecraft:disk': 'disk' }

/** A vertical anchor as text: 40, bottom+8, top-16. */
function anchor(a: Json | undefined): string {
  if (!a) return '?'
  if ('absolute' in a) return String(a.absolute)
  const off = (n: number, sign: 1 | -1) => (n === 0 ? '' : n * sign > 0 ? `+${Math.abs(n)}` : `-${Math.abs(n)}`)
  if ('above_bottom' in a) return `bottom${off(a.above_bottom, 1)}`
  if ('below_top' in a) return `top${off(a.below_top, -1)}`
  return '?'
}

/** A height provider as text: "Y 40 to 64, uniform". */
function heights(h: Json): string {
  if ('absolute' in h || 'above_bottom' in h || 'below_top' in h) return `Y ${anchor(h)}`
  const shape = String(h.type ?? '').replace(/^minecraft:/, '').replaceAll('_', ' ')
  return `Y ${anchor(h.min_inclusive)} to ${anchor(h.max_inclusive)}${shape ? `, ${shape}` : ''}`
}

/** An int provider (worldgen) or number provider (loot) as text: 12, 0-4. */
function intText(v: unknown): string {
  if (typeof v === 'number') return String(Math.round(v * 100) / 100)
  const o = v as Json
  if (o?.min_inclusive !== undefined && o?.max_inclusive !== undefined) return `${o.min_inclusive}-${o.max_inclusive}`
  if (typeof o?.min === 'number' && typeof o?.max === 'number') return `${o.min}-${o.max}`
  if (o?.type === 'minecraft:constant' && typeof o.value === 'number') return String(o.value)
  if (o?.source) return intText(o.source)
  return 'varies'
}

/** Every block state name in a configured feature's config (the blocks an ore or disk places). */
function stateNames(v: unknown, out: Set<string>) {
  if (Array.isArray(v)) for (const x of v) stateNames(x, out)
  else if (v && typeof v === 'object') {
    for (const [k, x] of Object.entries(v as Json)) {
      if (k === 'target') continue // what it replaces, not what it places
      if (k === 'Name' && typeof x === 'string') out.add(x)
      else stateNames(x, out)
    }
  }
}

function material(id: string, placed: Json | undefined, configured: Record<string, Json>): Material | undefined {
  if (!placed) return
  const feature = typeof placed.feature === 'string' ? configured[placed.feature] : placed.feature
  const kind = feature && MATERIAL_TYPES[feature.type]
  if (!kind) return
  const blocks = new Set<string>()
  stateNames(feature.config, blocks)
  blocks.delete('minecraft:air')
  const out: Material = { feature: id, kind, blocks: [...blocks] }
  const frequency: string[] = []
  for (const m of placed.placement ?? []) {
    if (m.type === 'minecraft:height_range') out.heights = heights(m.height)
    else if (m.type === 'minecraft:count') frequency.push(`${intText(m.count)} per chunk`)
    else if (m.type === 'minecraft:rarity_filter') frequency.push(`1 in ${m.chance} chunks`)
  }
  if (frequency.length) out.frequency = frequency.join(', ')
  return out
}

/** The product of the random-chance conditions in a list (without Looting); undefined: none. */
function chanceOf(conditions: Json[] | undefined): number | undefined {
  let p: number | undefined
  for (const c of conditions ?? []) {
    const x =
      c.condition === 'minecraft:random_chance' && typeof c.chance === 'number' ? c.chance
      : c.condition === 'minecraft:random_chance_with_enchanted_bonus' && typeof c.unenchanted_chance === 'number' ? c.unenchanted_chance
      : undefined
    if (x !== undefined) p = (p ?? 1) * x
  }
  return p
}
const times = (a: number | undefined, b: number | undefined) => (a === undefined ? b : b === undefined ? a : a * b)

/**
 * A loot table's item and tag entries, following referenced tables (at most 4
 * deep). An entry's chance combines the random-chance conditions on it, its
 * parent entries and its pool, and its share of the pool's weight when the
 * pool rolls once over several entries (zombie: iron ingot 2.5% x 1/3).
 */
export function drops(table: Json | undefined, loot: Record<string, Json>, depth = 0): Drop[] {
  if (!table || depth > 4) return []
  const out: Drop[] = []
  const walk = (e: Json, inherited: number | undefined) => {
    const chance = times(inherited, chanceOf(e.conditions))
    for (const c of e.children ?? []) walk(c, chance)
    if (e.type === 'minecraft:loot_table') {
      const ref = typeof e.value === 'string' ? loot[e.value] : e.value
      for (const d of drops(ref, loot, depth + 1)) {
        const c = times(chance, d.chance)
        out.push({ ...d, ...(c !== undefined ? { chance: c } : {}) })
      }
      return
    }
    if (e.type !== 'minecraft:item' && e.type !== 'minecraft:tag') return
    const d: Drop = { kind: e.type === 'minecraft:item' ? 'item' : 'tag', id: e.name }
    for (const f of e.functions ?? []) if (f.function === 'minecraft:set_count') d.count = intText(f.count)
    if (chance !== undefined) d.chance = chance
    if (d.count === '1') delete d.count
    out.push(d)
  }
  for (const p of table.pools ?? []) {
    const entries: Json[] = p.entries ?? []
    const pool = chanceOf(p.conditions)
    const total = entries.reduce((n, e) => n + (e.weight ?? 1), 0)
    const split = p.rolls === 1 && entries.length > 1
    for (const e of entries) walk(e, times(pool, split ? (e.weight ?? 1) / total : undefined))
  }
  // One entry per thing: the first one found.
  const seen = new Set<string>()
  return out.filter((d) => !seen.has(d.kind + d.id) && seen.add(d.kind + d.id))
}

/** A vein's name: its JSON text component's translation, or its literal text. */
function veinName(raw: unknown, lang: ReadonlyMap<string, string>): string | undefined {
  try {
    const c = typeof raw === 'string' ? JSON.parse(raw) : raw
    if (typeof c === 'string') return c
    if (c?.translate) return lang.get(c.translate) ?? c.translate
    if (c?.text) return c.text
  } catch {
    return typeof raw === 'string' ? raw : undefined
  }
}

const list = (v: unknown): string[] => (Array.isArray(v) ? v.map(String) : typeof v === 'string' ? [v] : [])

export function buildBiomes(exportDir: string, recipes: Record<string, Record<string, Json>>, lang: ReadonlyMap<string, string>, warn: (m: string) => void): BiomesFile {
  const rawBiomes = readDir(path.join(exportDir, 'biomes'))
  const placed = readDir(path.join(exportDir, 'placed_features'))
  const configured = readDir(path.join(exportDir, 'configured_features'))
  const loot = readDir(path.join(exportDir, 'loot'))
  const entitiesFile = path.join(exportDir, 'entities.json')
  const entities: Record<string, { category: string; loot_table: string }> = fs.existsSync(entitiesFile) ? JSON.parse(fs.readFileSync(entitiesFile, 'utf8')) : {}
  const langName = (kind: string, id: string) => lang.get(`${kind}.${id.replace(':', '.').replaceAll('/', '.')}`)

  // Ore Excavation: veins, and what drilling or extracting each gives.
  const coe = recipes.createoreexcavation ?? {}
  const outputs = new Map<string, Ref[]>()
  for (const r of Object.values(coe)) {
    if (r.type !== 'createoreexcavation:drilling' && r.type !== 'createoreexcavation:extracting') continue
    const refs: Ref[] = [r.output].flat().filter((o: Json) => o?.id).map((o: Json) => ({ kind: r.type.endsWith('extracting') ? 'fluid' : 'item', id: o.id }))
    outputs.set(r.veinId, [...(outputs.get(r.veinId) ?? []), ...refs])
  }
  const veins: Vein[] = Object.entries(coe)
    .filter(([, r]) => r.type === 'createoreexcavation:vein')
    .map(([id, r]) => {
      const name = veinName(r.name, lang)
      return {
        id,
        ...(name ? { name } : {}),
        ...(r.icon?.id ? { icon: r.icon.id } : {}),
        outputs: outputs.get(id) ?? [],
        whitelist: list(r.biomeWhitelist),
        blacklist: list(r.biomeBlacklist),
        ...(typeof r.finite === 'string' ? { finite: r.finite } : {}),
      }
    })

  const mobs: Record<string, Mob> = {}
  const biomes: Biome[] = []
  let unknownFeatures = 0
  for (const [id, b] of Object.entries(rawBiomes)) {
    const tags: string[] = b.tags ?? []
    const spawns: Record<string, Spawn[]> = {}
    for (const [category, entries] of Object.entries((b.spawns?.spawners ?? {}) as Record<string, Json[]>)) {
      if (!entries.length) continue
      spawns[category] = entries.map((e) => ({ mob: e.type, weight: e.weight, min: e.minCount, max: e.maxCount }))
      for (const e of entries) {
        if (mobs[e.type]) continue
        const ent = entities[e.type]
        const name = langName('entity', e.type)
        mobs[e.type] = { id: e.type, ...(name ? { name } : {}), category: ent?.category ?? category, drops: drops(ent && loot[ent.loot_table], loot) }
      }
    }
    const materials: Material[] = []
    for (const step of (b.generation?.features ?? []) as (string | Json)[][])
      for (const f of step) {
        if (typeof f !== 'string') continue
        if (!placed[f]) unknownFeatures++
        const m = material(f, placed[f], configured)
        if (m && m.blocks.length) materials.push(m)
      }
    const matches = (refs: string[]) => refs.some((r) => r.replace(/^#/, '') === id || tags.includes(r.replace(/^#/, '')))
    const name = langName('biome', id)
    biomes.push({
      id,
      ...(name ? { name } : {}),
      dims: b.dimensions ?? [],
      tags,
      ...(b.biome ? { climate: { temperature: b.biome.temperature, downfall: b.biome.downfall, rain: !!b.biome.has_precipitation } } : {}),
      spawns,
      materials,
      veins: veins.filter((v) => (!v.whitelist.length || matches(v.whitelist)) && !matches(v.blacklist)).map((v) => v.id),
    })
  }
  setImages(exportDir, biomes, warn)
  if (!biomes.length) warn('no biomes in the export: the biomes tab is empty')
  if (unknownFeatures) warn(`${unknownFeatures} biome feature references have no placed feature in the export`)
  biomes.sort((a, b) => a.id.localeCompare(b.id))
  return { biomes, mobs, veins }
}
