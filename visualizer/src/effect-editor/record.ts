// What the editor says of a few thousand altered effects: whether Heddle takes
// each, and what it costs. Heddle's EditorAgreesTest puts the same ones through
// the real reader.
//
//   node visualizer/src/effect-editor/record.ts
//
// Run it after a change to rules.ts or to Heddle's schemas, then Heddle's tests.
import { mkdirSync, writeFileSync } from 'node:fs'
import { dirname, join } from 'node:path'
import { fileURLToPath } from 'node:url'
import { getAt, setAt, type Json, type JsonObject, type Path } from '../components/editor/pointer.ts'
import { readDisk } from './disk.ts'
import { costOf, HELD_TICKS, listsOf, problemsOf, type World } from './rules.ts'
import { valueOf } from './state.ts'

export const ROOT = join(dirname(fileURLToPath(import.meta.url)), '../../..')
export const RECORDED = join(ROOT, 'suite/heddle/src/test/resources/editor/effects.json')

/** A layer with every kind of value there is, and one made from another. */
const RICH: Json = {
  format: 2,
  moments: {
    charge: [{ from: 'x:c', every: 4 }],
    flight: [
      { sprite: ['minecraft:glow', 'minecraft:flash'], burst: 3, every: 2, rate: { points: [[0, 5], [0.4, 60], [1, 10]], ease: 'out_cubic' }, life: [6, 11], speed: [-1, 2], spin: 30, size: { points: [[0.1, 0.1], [0.7, 0.9]], ease: 'in_out_cubic' }, opacity: [0, 1, 0.2], colour: ['wood', { of: 'gem', towards: '#FFFFFF', by: 0.25 }] },
      { from: 'x:b', color: '#AABBCC' },
    ],
    impact: [{ particle: { type: 'minecraft:flame' }, burst: 5 }, { photon: 'x:boom' }],
  },
}
const PLAIN: Json = { format: 2, layers: [{ rate: 33, life: 7, length: 5, start: 3, size: [0.2, 1, 0], glow: false }] }
const LAYERS: Record<string, Json> = {
  'x:a': { sprite: 'minecraft:glow', burst: 6, life: 9, size: 0.5, note: 'the first' },
  'x:b': { from: 'x:a', photon: 'x:boom', life: [3, 30] },
  'x:c': { from: 'x:a', particle: { type: 'minecraft:end_rod' } },
  'x:quiet': { size: 1 },
  'x:self': { from: 'x:self', burst: 1 },
  'x:round': { from: 'x:about', burst: 1 },
  'x:about': { from: 'x:round' },
  'x:wrong': { from: 'x:a', life: 0 },
  'x:both': { sprite: 'minecraft:glow', photon: 'x:boom', burst: 2 },
  'x:twice': { burst: 2, color: 'gem', colour: 'wood' },
  'x:odd': { burst: 2, brightness: 3 },
  'x:noted': { burst: 2, note: 4 },
  'x:loud': { burst: 2, shape: 'BALL', facing: 'Flat', size: { points: [[0, 1], [1, 0]], ease: 'Out_Cubic' } },
  'x:d1': { from: 'x:a' },
  'x:d2': { from: 'x:d1' },
  'x:d3': { from: 'x:d2' },
  'x:d4': { from: 'x:d3' },
}
const VALUES: Json[] = [null, true, 'x', 'gem', 'GEM', 'ring', 'Ring', 'flat', 'FLAT', '#12ab9F', -1, 0, 0.5, 1, 3, 25, 700, 50000, [], [1, 2], [2, 1], [0, 1, 0], ['gem', 'wood'], {}, { points: [[0, 1], [1, 0]] }, { points: [[0, 1], [0, 2]] }, { points: [[0, 1], [0.5, 3]], ease: 'in_cubic' }, { points: [[0, 1], [0.5, 3]], ease: 'IN_CUBIC' }, { of: 'wood', towards: '#000000' }, ...Object.keys(LAYERS), 'x:none']

/** Every place in a value, but what is inside a particle: its options are the game's own to judge. */
function places(v: Json, path: Path = []): Path[] {
  const inside = path.at(-1) === 'particle' ? [] : Array.isArray(v) ? v.flatMap((e, i) => places(e, [...path, i])) : typeof v === 'object' && v !== null ? Object.entries(v).flatMap(([k, e]) => places(e, [...path, k])) : []
  return path.length > 0 ? [path, ...inside] : inside
}

export interface Case {
  /** Which base, the place that is altered, and what is put there (left out: the place goes). */
  base: number
  path: Path
  value?: Json
  /** What each list of layers costs, `[layers, sprites, cover, photon]`, in the game's order; null: refused. */
  says: number[][] | null
}
export interface Recorded {
  layers: Record<string, Json>
  bases: Json[]
  cases: Case[]
}

export function record(): Recorded {
  const disk = readDisk(ROOT)
  const shipped = disk.files.filter((f) => f.own && f.path.startsWith('suite/heddle/')).flatMap((f) => { const v = valueOf(f); return 'value' in v ? [{ ...f, value: v.value }] : [] })
  const layers = { ...Object.fromEntries(shipped.filter((f) => f.kind === 'layer').map((f) => [f.id, f.value])), ...LAYERS }
  const bases = [RICH, PLAIN, ...shipped.filter((f) => f.id.startsWith('heddle:example_') && f.kind === 'effect').map((f) => f.value)]
  const world: World = { schemas: disk.schemas, effects: new Map(), layers: new Map(Object.entries(layers)) }
  const says = (value: Json): number[][] | null => (problemsOf(world, 'effect', value).length > 0 ? null : listsOf(value).map((l) => { const c = costOf(world, l.layers, l.held ? HELD_TICKS : 0)!; return [c.layers, c.sprites, Math.round(c.cover * 1000) / 1000, c.photon] }))
  const cases: Case[] = []
  const add = (base: number, path: Path, value?: Json) => {
    const after = path.length === 0 ? bases[base]! : setAt(bases[base], path, value)
    cases.push({ base, path, ...(value !== undefined && { value }), says: says(after) })
  }
  const keys = Object.keys((disk.schemas['heddle/schemas/layer.schema.json'] as { $defs: { layer: { properties: object } } }).$defs.layer.properties)
  bases.forEach((base, i) => {
    add(i, [])
    for (const path of places(base)) {
      add(i, path)
      if (i < 2) for (const v of VALUES) add(i, path, v)
    }
  })
  // Every key a layer may have, where it has none.
  const at: Path = ['layers', 0]
  for (const key of keys) if (key !== 'particle' && getAt(PLAIN, [...at, key]) === undefined) for (const v of VALUES) add(1, [...at, key], v)
  // What is wrong below and written over above, or the other way round.
  for (const from of Object.keys(LAYERS)) for (const over of [{ life: 7 }, { life: 0 }, { burst: 3 }, { sprite: 'minecraft:flash' }, { photon: 'x:boom' }, { colour: 'gem' }, { color: 'wood' }, { note: 'mine' }, { size: 1, life: [2, 4], sprite: 'minecraft:glow' }] as JsonObject[]) add(1, at, { from, ...over })
  // Counts at the edge of a whole number, where the game's floats decide.
  for (const life of [7, 40, 100, 390]) for (let tenths = 1; tenths < 40; tenths++) add(1, at, { rate: tenths / 10, life, length: life })
  add(1, [...at, 'whatever'], 1)
  add(1, ['format'], 1)
  return { layers, bases, cases }
}

/** One case a line, so that git shows which verdicts changed. */
export const recordedText = (r: Recorded): string => `{"layers": ${JSON.stringify(r.layers)},\n"bases": ${JSON.stringify(r.bases)},\n"cases": [\n${r.cases.map((c) => JSON.stringify(c)).join(',\n')}\n]}\n`

if (process.argv[1] && fileURLToPath(import.meta.url) === join(process.argv[1])) {
  const r = record()
  mkdirSync(dirname(RECORDED), { recursive: true })
  writeFileSync(RECORDED, recordedText(r), 'utf8')
  console.log(`${r.cases.length} cases, ${r.cases.filter((c) => c.says).length} of them taken.`)
}
