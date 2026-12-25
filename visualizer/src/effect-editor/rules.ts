// What no schema can say about an effect file, and what it costs: Heddle's
// EffectLayer, EffectCurve and LayeredEffect.Cost written again. record.ts
// writes down what this file says of many altered effects, and Heddle's
// EditorAgreesTest puts the same ones through the real reader, so the two can't
// come apart. No Node module and no React here.
import { isObject, type Json, type JsonObject, type Path } from '../components/editor/pointer.ts'
import { locate, validate, type Located, type Problem, type SchemaFiles } from '../components/editor/schema.ts'

export type Kind = 'effect' | 'layer'
export interface World {
  schemas: SchemaFiles
  effects: ReadonlyMap<string, Json>
  layers: ReadonlyMap<string, Json>
}

/** In the game's own order (EffectMoment). `held`: it lasts until the spell lets it go. */
export const MOMENTS = [
  { word: 'charge', held: true },
  { word: 'release', held: false },
  { word: 'flight', held: true },
  { word: 'impact', held: false },
  { word: 'linger', held: true },
  { word: 'fade', held: false },
] as const
/** What `/heddle effects cost` takes a held moment to last. */
export const HELD_TICKS = 200
/** `effect_sprites` in heddle-client.toml as shipped: all layered effects on screen together. */
export const CAP = 4000
const MAX_SPRITES = 512
const USUAL_LENGTH = 10
const MAX_DEPTH = 4
const STEPS = 32
export const WHATS = ['sprite', 'particle', 'photon'] as const

export const schemaOf = (schemas: SchemaFiles, kind: Kind): Located => locate(schemas, `heddle/schemas/${kind}.schema.json`)

/** Format 2; an older file (Photon with a vanilla fallback) has neither moments nor layers. */
export const isLayered = (v: Json): v is JsonObject => isObject(v) && (v.format === 2 || 'moments' in v || 'layers' in v)

export interface LayerList {
  path: Path
  name: string
  held: boolean
  layers: Json[]
}
/** Every list of layers in an effect file, with its place and whether it lasts until it is stopped. */
export function listsOf(value: Json): LayerList[] {
  if (!isObject(value)) return []
  const { moments, layers } = value
  const out: LayerList[] = []
  if (isObject(moments))
    for (const { word, held } of MOMENTS) {
      const of = moments[word]
      if (Array.isArray(of)) out.push({ path: ['moments', word], name: word, held, layers: of })
    }
  if (Array.isArray(layers)) out.push({ path: ['layers'], name: 'layers', held: false, layers })
  return out
}

const layersIn = (kind: Kind, value: Json): { path: Path; layer: Json }[] => (kind === 'layer' ? [{ path: [], layer: value }] : listsOf(value).flatMap((l) => l.layers.map((layer, i) => ({ path: [...l.path, i], layer }))))

/** An ID with the game's own namespace where it is left off. */
export const full = (id: string): string => (id.includes(':') ? id : `minecraft:${id}`)

// ---------- A layer with what it is made from ----------

const oneSpelling = (o: JsonObject): JsonObject => ('color' in o ? Object.fromEntries(Object.entries(o).map(([k, v]) => [k === 'color' ? 'colour' : k, v])) : o)

const told = (p: Problem) => `${p.path.length > 0 ? `${p.path.join(' / ')}: ` : ''}${p.message}`
const kept = new WeakMap<object, Json>()
/**
 * What of a base layer must be right whatever is laid over it: its remark, its own base, no key in both spellings.
 * Heddle looks at its other values only once all layers lie over one another.
 */
function bones(base: Json): Json {
  if (!isObject(base)) return base
  let out = kept.get(base)
  if (!out) {
    const twice = 'color' in base && 'colour' in base
    out = Object.fromEntries(Object.entries(base).flatMap(([k, v]) => (k === 'note' || k === 'from' ? [[k, v]] : twice && /^colou?r$/.test(k) ? [[k, 'gem']] : [])))
    kept.set(base, out)
  }
  return out
}

export type Settled = { ok: true; value: JsonObject } | { ok: false; error: string }

/** The layer's keys over those of the layer it is made `from`, and so on down. */
export function settle(world: World, layer: Json, seen: readonly string[] = []): Settled {
  if (!isObject(layer)) return { ok: false, error: 'Not a layer.' }
  const { from, ...own } = oneSpelling(layer)
  if (from === undefined) return { ok: true, value: own }
  if (typeof from !== 'string') return { ok: false, error: 'Not a layer’s ID.' }
  const id = full(from)
  if (seen.includes(id)) return { ok: false, error: `The layer ${id} is made from itself.` }
  if (seen.length >= MAX_DEPTH) return { ok: false, error: `A layer is made from a layer at most ${MAX_DEPTH} deep.` }
  const base = world.layers.get(id)
  if (base === undefined) return { ok: false, error: `There is no layer ${id}.` }
  const wrong = valueProblems(world, 'layer', bones(base))[0]
  if (wrong) return { ok: false, error: `The layer ${id} has something to put right: ${told(wrong)}` }
  const under = settle(world, base, [...seen, id])
  if (!under.ok) return { ok: false, error: `In the layer ${id}: ${under.error}` }
  const kept = { ...under.value }
  // A layer that draws something else than the one it is made from draws only that.
  if (WHATS.some((w) => w in own)) for (const w of WHATS) delete kept[w]
  return { ok: true, value: { ...kept, ...own } }
}

// ---------- Problems ----------

/** The words of a layer in small letters: Heddle takes "Ring" as it takes "ring". */
function inSmall(v: Json): Json {
  if (Array.isArray(v)) return v.map(inSmall)
  if (!isObject(v)) return v
  return Object.fromEntries(Object.entries(v).map(([k, e]) => [k, typeof e === 'string' && (k === 'shape' || k === 'facing' || k === 'ease') ? e.toLowerCase() : inSmall(e)]))
}

const asked = new WeakMap<SchemaFiles, Record<Kind, WeakMap<object, Problem[]>>>()
/** What is wrong with a value whatever else there is. Kept for each value: shared layers are asked for again and again. */
function valueProblems(world: World, kind: Kind, value: Json): Problem[] {
  const find = () => [...validate(world.schemas, schemaOf(world.schemas, kind), inSmall(value)), ...ordered(kind, value)]
  if (typeof value !== 'object' || value === null) return find()
  let of = asked.get(world.schemas)
  if (!of) asked.set(world.schemas, (of = { effect: new WeakMap(), layer: new WeakMap() }))
  let found = of[kind].get(value)
  if (!found) of[kind].set(value, (found = find()))
  return found
}

/** A least above its most, and points out of their order: each number is right by itself. */
function ordered(kind: Kind, value: Json): Problem[] {
  return layersIn(kind, value).flatMap(({ path, layer }) => {
    if (!isObject(layer)) return []
    const out: Problem[] = []
    for (const key of ['life', 'speed', 'spin']) {
      const v = layer[key]
      if (Array.isArray(v) && typeof v[0] === 'number' && typeof v[1] === 'number' && v[0] > v[1]) out.push({ path: [...path, key], rule: 'order', message: `The least comes first: ${v[1]}, then ${v[0]}.` })
    }
    for (const key of ['rate', 'size', 'opacity']) {
      const c = layer[key]
      const points = isObject(c) ? c.points : undefined
      if (!Array.isArray(points)) continue
      points.forEach((p, i) => {
        const before = points[i - 1]
        if (Array.isArray(p) && Array.isArray(before) && typeof p[0] === 'number' && typeof before[0] === 'number' && p[0] <= before[0]) out.push({ path: [...path, key, 'points', i], rule: 'order', message: 'Points stand in order of time: this one is not after the one before.' })
      })
    }
    return out
  })
}

const merged = new WeakMap<World, WeakMap<object, Problem | null>>()
/** The first thing wrong with a layer once it lies over what it is made from. */
function mergedProblem(world: World, layer: JsonObject, whole: JsonObject): Problem | null {
  let of = merged.get(world)
  if (!of) merged.set(world, (of = new WeakMap()))
  let found = of.get(layer)
  if (found === undefined) of.set(layer, (found = valueProblems(world, 'layer', whole)[0] ?? null))
  return found
}

/** Everything Heddle would refuse the file for, each at its field. */
export function problemsOf(world: World, kind: Kind, value: Json, id?: string): Problem[] {
  // Read as the older form it would only be told that its moments have no place there.
  if (kind === 'effect' && isLayered(value) && value.format !== 2) return [{ path: ['format'], rule: 'format', message: 'A file with moments or layers says "format": 2.' }]
  const out = [...valueProblems(world, kind, value)]
  if (kind === 'effect' && !isLayered(value)) return out
  for (const { path, layer } of layersIn(kind, value)) {
    // What stands on a wrong value would only say the same again.
    if (!isObject(layer) || out.some((p) => path.every((s, i) => p.path[i] === s))) continue
    const add = (rule: string, message: string, key?: string) => void out.push({ path: key ? [...path, key] : path, rule, message })
    const whole = settle(world, layer, kind === 'layer' && id ? [id] : [])
    if (!whole.ok) {
      add('from', whole.error, 'from')
      continue
    }
    const wrong = layer.from === undefined ? null : mergedProblem(world, layer, whole.value)
    if (wrong) {
      add('from', `The layer ${full(String(layer.from))} brings something to put right, there or by writing over it here: ${told(wrong)}`, 'from')
      continue
    }
    // A layer file may leave what lets it go to the effects made from it.
    if (kind === 'layer') continue
    const l = whole.value
    const burst = number(l.burst, 0)
    if (!('photon' in l) && burst === 0 && most(l.rate, 0) <= 0) add('empty', 'Lets nothing go: give it a burst, a rate or both.')
    else if (number(l.every, 0) > 0 && burst === 0) add('every', 'Repeats the burst, and there is none.', 'every')
  }
  return out
}

/** Whether a picture, a particle or a Photon effect is there, as far as the page can know. */
export interface Has {
  sprite(id: string): boolean
  particle(id: string): boolean
  photon(id: string): boolean
}

/** Things that are allowed and seldom meant. */
export function notesOf(world: World, kind: Kind, value: Json, has: Has): Problem[] {
  const out: Problem[] = []
  const lists: LayerList[] = kind === 'layer' ? [{ path: [], name: '', held: false, layers: [value] }] : listsOf(value)
  for (const list of lists) {
    list.layers.forEach((layer, i) => {
      if (!isObject(layer)) return
      const note = (key: string, message: string) => void out.push({ path: [...list.path, ...(kind === 'layer' ? [] : [i]), key], rule: 'note', message })
      const sprites = Array.isArray(layer.sprite) ? layer.sprite : [layer.sprite]
      for (const s of sprites) if (typeof s === 'string' && !has.sprite(full(s))) note('sprite', `No picture ${full(s)} is known here. The game shows a missing one in black and pink.`)
      const type = isObject(layer.particle) ? layer.particle.type : undefined
      if (typeof type === 'string' && !has.particle(full(type))) note('particle', `${full(type)} is none of vanilla’s particles: right if a mod brings it.`)
      if (typeof layer.photon === 'string' && !has.photon(full(layer.photon))) note('photon', `No Photon effect ${full(layer.photon)} was found.`)
      const whole = list.held ? settle(world, layer) : undefined
      if (whole?.ok && !('photon' in whole.value) && most(whole.value.rate, 0) <= 0 && !whole.value.every) note('burst', `Shows once and is gone, while the ${list.name} goes on: give it a rate, or “every”.`)
    })
    // Vanilla's own particles do not count towards the cap.
    const counted = list.layers.filter((l) => {
      const s = settle(world, l)
      return !s.ok || !('particle' in s.value)
    })
    const cost = kind === 'effect' ? costOf(world, counted, list.held ? HELD_TICKS : 0) : null
    if (cost && cost.sprites > CAP / 8) out.push({ path: list.path, rule: 'note', message: `Up to ${cost.sprites} sprites: eight of these at once pass the cap of ${CAP}, and sprites then thin out.` })
  }
  return out
}

// ---------- Curves and costs ----------

const cube = (x: number) => x * x * x
const EASE: Record<string, (x: number) => number> = {
  out_cubic: (x) => 1 - cube(1 - x),
  in_cubic: cube,
  in_out_cubic: (x) => (x < 0.5 ? 4 * cube(x) : 1 - cube(-2 * x + 2) / 2),
}

/** A curve at 33 even steps, as the game keeps it; null while it is not written right. */
export function curve(v: Json | undefined, usual: number): number[] | null {
  if (v === undefined || typeof v === 'number') return Array.from({ length: STEPS + 1 }, () => v ?? usual)
  const list = Array.isArray(v) ? v.map((y, i): Json => [v.length > 1 ? i / (v.length - 1) : 0, y]) : isObject(v) ? v.points : undefined
  if (!Array.isArray(list) || list.length < 2) return null
  const points: [number, number][] = []
  for (const p of list) {
    if (!Array.isArray(p) || typeof p[0] !== 'number' || typeof p[1] !== 'number') return null
    points.push([p[0], p[1]])
  }
  const ease = (isObject(v) && typeof v.ease === 'string' && EASE[v.ease.toLowerCase()]) || ((x: number) => x)
  let next = 0
  return Array.from({ length: STEPS + 1 }, (_, i) => {
    const x = i / STEPS
    while (next < points.length && points[next]![0] < x) next++
    if (next === 0) return points[0]![1]
    const [t0, v0] = points[next - 1]!
    if (next === points.length) return v0
    const [t1, v1] = points[next]!
    return v0 + (v1 - v0) * ease((x - t0) / (t1 - t0))
  })
}
const most = (v: Json | undefined, usual: number): number => Math.max(...(curve(v, usual) ?? [usual]))
const spanMost = (v: Json | undefined, usual: number): number => (Array.isArray(v) ? number(v[1], usual) : number(v, usual))
function number(v: Json | undefined, usual: number): number {
  return typeof v === 'number' ? v : usual
}

/** When a settled layer begins, for how long it lets sprites go, and how long the last of them are there. */
export function spanOf(l: JsonObject, run: number): { start: number; lets: number; life: number } {
  const start = number(l.start, 0)
  const length = number(l.length, 0)
  return { start, lets: length > 0 ? length : run > 0 ? Math.max(1, run - start) : USUAL_LENGTH, life: spanMost(l.life, 10) }
}

function peak(l: JsonObject, run: number): number {
  if ('photon' in l) return 0
  const { lets, life } = spanOf(l, run)
  const span = Math.min(lets, Math.ceil(life))
  const every = number(l.every, 0)
  const bursts = every > 0 ? 1 + Math.trunc((span - 1) / every) : 1
  return Math.trunc(Math.min(MAX_SPRITES, number(l.burst, 0) * bursts + Math.ceil((Math.fround(most(l.rate, 0)) / 20) * span)))
}

export interface Cost {
  layers: number
  sprites: number
  /** Square blocks of sprite blended over one another: what the graphics card pays for. */
  cover: number
  photon: number
}

/** The most a moment costs; `run`: for how many ticks it is held, 0 where it does not last by itself. Null while a layer can't be read. */
export function costOf(world: World, layers: readonly Json[], run: number): Cost | null {
  const out: Cost = { layers: layers.length, sprites: 0, cover: 0, photon: 0 }
  for (const layer of layers) {
    const s = settle(world, layer)
    if (!s.ok) return null
    const size = curve(s.value.size, 0.2)
    if (!size) return null
    const n = peak(s.value, run)
    out.sprites += n
    if ('photon' in s.value) out.photon++
    else if (!('particle' in s.value)) out.cover += (n * size.reduce((sum, v) => sum + v * v, 0)) / size.length
  }
  return out
}

export const costWords = (c: Cost): string => `up to ${c.sprites} sprites, ${c.cover.toFixed(1)} square blocks of blending${c.photon ? `, and ${c.photon} Photon effect${c.photon === 1 ? '' : 's'}, not counted` : ''}`
