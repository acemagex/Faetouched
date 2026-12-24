// What is wrong with a garden, in plain words, each at its field. The rules are not written down here: the mod's schemas
// say what a file may hold (components/editor/schema.ts), and the mod's own load (readers.ts) what is refused beyond that.
// What no field shows any more is still said, at the end, in the mod's words: a garden without a problem is one that loads.
import { getAt, isObject, type Json, type JsonObject, type Path } from '../components/editor/pointer.ts'
import { locate, nearest, validate, type Problem, type SchemaFiles } from '../components/editor/schema.ts'
import { filesOf, idOf, nameOf, pairsOf, shownName, type Garden, type Place, type Rest } from './garden.ts'
import { isExample } from './examples.ts'
import { pairKey, type GardenData } from './rules.ts'
import { read, type Loaded } from './readers.ts'

export const SPECIES_SCHEMA = 'trellis/schemas/species.schema.json'
export const PAIRS_SCHEMA = 'trellis/schemas/pairs.schema.json'

export interface Checked {
  /** These stop a save. */
  problems: Problem[]
  /** These are worth a look, and stop nothing. */
  notes: Problem[]
  /** What the mod would load: a plant with a problem is not in it. */
  data: GardenData
}

const at = (path: Path, rule: string, message: string): Problem => ({ path, rule, message })
const same = (a: Path, b: Path) => a.length <= b.length && a.every((s, i) => s === b[i])

/** A plant that loads, to try one field of another in. */
const SOUND: JsonObject = { format: 1, tier: 1, difficulty: 1, plot: 1, water: 1, growth: 1, hardiness: 1, fertility: 1, mana: 1, wilt: 1 }
const NOTHING: Omit<Parameters<typeof read>[0], 'species'> = { pairs: {}, weeds: {}, pests: {}, tiers: {}, settings: {} }

/** Why the mod refuses this field, or null: its own load is asked, with the field in a plant that is sound otherwise. */
function refusal(key: string, value: Json): string | null {
  const { refused } = read({ ...NOTHING, species: { 'a:b': { ...SOUND, [key]: value } } })
  if (refused.length === 0) return null
  const why = refused[0].replace(/^species a:b: /, '')
  const least = /must be at least [\d.]+ \(one tick\)$/.test(why) && 'Must be 0.05 seconds or more: the garden counts in twentieths of a second.'
  const most = /must be at most (\d+)$/.exec(why)
  const range = /must be (\d+) to (\d+)$/.exec(why)
  const number = (n: string) => Number(n).toLocaleString('en')
  return least || (most && `Must be ${number(most[1])} or less.`) || (range && `Must be ${number(range[1])} to ${number(range[2])}.`) || `Trellis refuses this: ${why}.`
}

export function check(place: Place, schemas: SchemaFiles, garden: Garden, rest: Rest, isItem: (id: string) => boolean): Checked {
  const problems: Problem[] = []
  const notes: Problem[] = []
  const put = (path: Path, rule: string, message: string) => void problems.push(at(path, rule, message))
  const note = (path: Path, rule: string, message: string) => void notes.push(at(path, rule, message))
  const wrongAt = (path: Path) => problems.some((p) => same(p.path, path))
  const called = (id: string) => {
    const name = nameOf(place, id)
    return name !== null && name in garden.species ? shownName(place, garden, name) : id
  }

  const plant = locate(schemas, SPECIES_SCHEMA)
  const byName = new Map<string, string[]>()
  for (const [name, value] of Object.entries(garden.species)) {
    const here: Path = ['species', name]
    for (const p of validate(schemas, plant, value)) put([...here, ...p.path], p.rule, p.message)
    if (isObject(value)) {
      for (const [key, v] of Object.entries(value)) {
        if (wrongAt([...here, key])) continue
        const why = refusal(key, v)
        if (why) put([...here, key], 'trellis', why)
      }
      if (value.model === undefined || value.model === '') put([...here, 'model'], 'needed', 'Needs a name for its art: the pack\'s own check asks for one.')
      const item = value.produce
      if (typeof item === 'string' && !wrongAt([...here, 'produce']) && !isItem(item)) put([...here, 'produce'], 'item', `The game has no item ${item}: the plant would leave its seeds alone.`)
    }
    const line = garden.names[name]
    const nameAt: Path = ['names', name]
    if (typeof line === 'string' && line.includes('%')) put(nameAt, 'name', 'Leave out the %: the game reads it as a place to put a value.')
    if (isExample(name)) note(nameAt, 'example', 'This is an example. The name and what it does are yours to choose.')
    const shown = shownName(place, garden, name)
    byName.set(shown, [...(byName.get(shown) ?? []), name])
  }
  for (const [shown, plants] of byName) if (plants.length > 1) for (const n of plants) note(['names', n], 'twin', `${plants.length} plants are called ${shown}: players could not tell their seeds apart.`)

  const pairs = locate(schemas, PAIRS_SCHEMA)
  for (const [file, value] of Object.entries(garden.pairs)) {
    if (isObject(value) && Array.isArray(value.pairs) && value.pairs.length === 0) continue // it goes when saved
    for (const p of validate(schemas, pairs, value)) put(['pairs', file, ...p.path], p.rule, getAt(value, p.path) === '' ? 'Choose a plant.' : p.message)
  }
  const known = Object.keys(garden.species).map((n) => idOf(place, n))
  const first = new Map<string, string>()
  for (const p of pairsOf(garden)) {
    const here: Path = ['pairs', p.file, 'pairs', p.index]
    const spots: [Path, string][] = [
      [[...here, 'parents', 0], p.parents[0]],
      [[...here, 'parents', 1], p.parents[1]],
      [[...here, 'child'], p.child],
    ]
    let sound = true
    for (const [path, id] of spots) {
      if (wrongAt(path)) sound = false
      else if (!known.includes(id)) {
        const near = nearest(id, known)
        put(path, 'plant', `There is no plant ${id}${near ? `; did you mean ${near}?` : '.'}`)
        sound = false
      }
    }
    if (!sound) continue
    const [a, b] = p.parents
    if (a === b) {
      put([...here, 'parents', 1], 'itself', `${called(a)} can't crossbreed with its own kind: choose another plant.`)
      continue
    }
    const key = pairKey(a, b)
    if (first.has(key)) {
      put([...here, 'parents', 1], 'twice', `${called(a)} and ${called(b)} already give ${called(first.get(key)!)}: two plants have one child.`)
      continue
    }
    first.set(key, p.child)
    if (p.child === a || p.child === b) note([...here, 'child'], 'parent', `${called(p.child)} is one of its own parents: the garden allows it, and it breeds nothing new.`)
  }

  // the mod's own load, for what is left: its warnings, and anything the fields did not say
  const loaded = read(filesOf(place, garden, rest), isItem)
  for (const w of loaded.warnings) {
    const low = /^pairs \S*:(\S+)\[(\d+)\]: (\S+) is tier (\d+), below its higher parent's (\d+)$/.exec(w)
    if (low) note(['pairs', low[1], 'pairs', Number(low[2]), 'child'], 'tier', `${called(low[3])} is tier ${low[4]}, below a parent of tier ${low[5]}. A child is usually at least as high as its parents: that is how players climb.`)
    else if (!w.startsWith('species ')) note([], 'load', tierWords(w))
  }
  if (problems.length === 0) for (const r of loaded.refused) put([], 'load', `Trellis would refuse this: ${r}`)
  return { problems, notes, data: loaded.data }
}

/** The load's warnings about tiers, said for someone who has never seen a tier file. */
function tierWords(w: string): string {
  const rounds = /^tier (\d+): no four species of its tier or lower reach its (\d+) round/.exec(w)
  if (rounds) return `A garden of tier ${rounds[1]} can't be won: no four seeds up to that tier breed through ${rounds[2]} round${rounds[2] === '1' ? '' : 's'}. Add a pair whose child is of tier ${rounds[1]} or lower.`
  const own = /^tier (\d+): (no species of its own|fewer than four species)/.exec(w)
  if (own) return own[2].startsWith('no') ? `No garden of tier ${own[1]} can begin: there is no plant of tier ${own[1]}.` : `No garden of tier ${own[1]} can begin: there are fewer than four plants up to that tier.`
  return `Trellis warns: ${w}`
}

/** Problems inside a place, or at it. */
export const under = (all: readonly Problem[], path: Path) => all.filter((p) => same(path, p.path))

export type { Loaded }
