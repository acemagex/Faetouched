// A biome's worldgen conditions (B-024), for the biome shots review page: its
// climate and its landform, not how it looks.
// Climate comes from the values in the biome's own definition (temperature,
// downfall, has_precipitation), which every biome has; the c:is_hot style tags
// are hand-applied labels, missing from about a third of the overworld's biomes.
// Only overworld biomes get climate words: the Nether and End have no weather.
// Landform has no value to read, so it comes from the shared tags. Neither
// decides where a biome is placed: that is each mod's region, by climate noise.
import type { Biome } from './data'

export const OVERWORLD = 'minecraft:overworld'

export const TEMPERATURE = ['freezing', 'cold', 'temperate', 'hot'] as const
export const MOISTURE = ['dry', 'moderate', 'wet'] as const

/** Landforms, in chart order, with the tags that mark each. */
export const LAND: Record<string, readonly string[]> = {
  ocean: ['c:is_ocean'],
  'deep ocean': ['c:is_deep_ocean'],
  shore: ['c:is_beach', 'c:is_stony_shores'],
  river: ['c:is_river'],
  plains: ['c:is_plains'],
  swamp: ['c:is_swamp'],
  hill: ['c:is_hill'],
  plateau: ['c:is_plateau'],
  mountain: ['c:is_mountain'],
  cave: ['c:is_cave', 'c:is_underground'],
}

// Below 0.15 is where vanilla's snow falls; the other bounds follow vanilla's
// own biomes: taiga 0.25, meadow 0.5, plains 0.8, jungle 0.95.
const temperature = (t: number) => (t < 0.15 ? 'freezing' : t < 0.5 ? 'cold' : t < 0.9 ? 'temperate' : 'hot')
// Savanna and desert 0, plains 0.4, jungle 0.9.
const moisture = (downfall: number, rain: boolean) => (!rain || downfall < 0.3 ? 'dry' : downfall < 0.7 ? 'moderate' : 'wet')

export const isClimate = (word: string) => (TEMPERATURE as readonly string[]).includes(word) || (MOISTURE as readonly string[]).includes(word)

/** The biome's conditions: temperature, moisture, then landforms. */
export function conditions(b: Biome | undefined) {
  if (!b) return []
  const words: string[] = []
  if (b.climate && b.dims.includes(OVERWORLD)) words.push(temperature(b.climate.temperature), moisture(b.climate.downfall, b.climate.rain))
  for (const [word, tags] of Object.entries(LAND)) if (tags.some((t) => b.tags.includes(t))) words.push(word)
  return words
}
