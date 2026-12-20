// Which biomes contain a key, and how. One rule, used by the data build (the
// counts in links.json) and the biomes tab (its highlight), so a menu's count
// always matches what the link lights up. Like recipe-index.ts for recipes.
//
//   biome:<id>            the biome itself
//   mob:<id>              biomes whose base spawns include it
//   item:<id> block:<id>  biomes where it is a natural material (an ore or disk
//                         block), a drop of a mob that spawns there, or the
//                         output of an Ore Excavation vein that can generate there
//   fluid:<id>            biomes where an extracting vein that gives it can generate
import type { Biome, BiomesFile } from './data.ts'

/** How a biome contains a key: flags, combined. */
export const OCCURS = {
  biome: 1,
  spawns: 2,
  material: 4,
  drop: 8,
  vein: 16,
} as const

export interface BiomeIndex {
  /** Biomes by key, with how they contain it (OCCURS flags). */
  byKey: Map<string, Map<Biome, number>>
}

export function buildBiomeIndex(data: BiomesFile): BiomeIndex {
  const byKey = new Map<string, Map<Biome, number>>()
  const add = (key: string, b: Biome, flag: number) => {
    let m = byKey.get(key)
    if (!m) byKey.set(key, (m = new Map()))
    m.set(b, (m.get(b) ?? 0) | flag)
  }
  const veins = new Map(data.veins.map((v) => [v.id, v]))
  for (const b of data.biomes) {
    add(`biome:${b.id}`, b, OCCURS.biome)
    for (const list of Object.values(b.spawns))
      for (const s of list) {
        add(`mob:${s.mob}`, b, OCCURS.spawns)
        for (const d of data.mobs[s.mob]?.drops ?? []) if (d.kind === 'item') add(`item:${d.id}`, b, OCCURS.drop)
      }
    for (const m of b.materials)
      for (const block of m.blocks) {
        add(`item:${block}`, b, OCCURS.material)
        add(`block:${block}`, b, OCCURS.material)
      }
    for (const id of b.veins) for (const o of veins.get(id)?.outputs ?? []) add(`${o.kind}:${o.id}`, b, OCCURS.vein)
  }
  return { byKey }
}

/** Every biome that contains the key, with how (OCCURS flags). */
export const biomesContaining = (ix: BiomeIndex, key: string): ReadonlyMap<Biome, number> => ix.byKey.get(key) ?? new Map()

/** A biome some dimension generates. */
export const generated = (b: Biome) => b.dims.length > 0

/**
 * In scope: generated, or disabled by the author (biome-picks.json), since the
 * biomes tab always shows its Disabled zone. The rest show only with "Show everything".
 */
export const inScope = (b: Biome) => generated(b) || !!b.disabled
