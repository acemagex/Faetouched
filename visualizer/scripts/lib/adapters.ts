// Recipe adapters: each turns one family of recipe JSON (as the game's
// Recipe.CODEC writes it) into the shared Recipe shape. The first adapter
// whose `matches` accepts a recipe reads it; the generic fallback reads the
// rest. Add an adapter only when the pack starts using a new recipe format.
import type { Ref, Slot } from '../../src/shared/data.ts'

type Json = unknown
type Obj = Record<string, Json>

export interface Adapted {
  inputs: Slot[]
  outputs: Slot[]
  time?: number
  extras: Obj
}

export interface Adapter {
  name: string
  matches(serializer: string, json: Obj): boolean
  read(json: Obj): Adapted
}

const isObj = (v: Json): v is Obj => typeof v === 'object' && v !== null && !Array.isArray(v)
const num = (v: Json): number | undefined => (typeof v === 'number' ? v : undefined)
const str = (v: Json): string | undefined => (typeof v === 'string' ? v : undefined)

// --- Ingredients -------------------------------------------------------------

/**
 * Reads a vanilla or NeoForge ingredient (item, tag, a list of them, or a
 * NeoForge custom ingredient) into alternatives. Fluid ingredients
 * (`neoforge:single`, `neoforge:tag`, `neoforge:components` with `fluids`)
 * carry an `amount`, which the caller puts on the slot.
 */
export function readIngredient(v: Json, note: string[] = []): Ref[] {
  if (Array.isArray(v)) return v.flatMap((x) => readIngredient(x, note))
  if (!isObj(v)) return []
  const type = str(v.type)
  const isFluid = v.amount !== undefined || v.fluid !== undefined || v.fluids !== undefined
  switch (type) {
    case 'neoforge:single':
      return v.fluid ? [{ kind: 'fluid', id: String(v.fluid) }] : []
    case 'neoforge:tag':
      return [{ kind: isFluid ? 'fluid_tag' : 'tag', id: String(v.tag) }]
    case 'neoforge:block_tag':
      return [{ kind: 'block_tag', id: String(v.tag) }]
    case 'neoforge:components': {
      note.push('with components')
      const src = v.fluids ?? v.items
      const kind = v.fluids !== undefined ? 'fluid' : 'item'
      return (Array.isArray(src) ? src : [src]).filter((x) => typeof x === 'string').map((id) => ({ kind, id: String(id) }))
    }
    case 'neoforge:difference':
      note.push('some excluded')
      return readIngredient(v.base, note)
    case 'neoforge:compound':
      return readIngredient(v.children, note)
    case 'moonlight:block_type_swap':
      return readIngredient(v.ingredient, note)
  }
  if (typeof v.item === 'string') return [{ kind: 'item', id: v.item }]
  if (typeof v.tag === 'string') return [{ kind: 'tag', id: v.tag }]
  if (typeof v.fluid === 'string') return [{ kind: 'fluid', id: v.fluid }]
  // Unknown custom ingredient: look one level down for anything readable.
  note.push('custom ingredient ' + (type ?? '?'))
  return walkRefs(v)
}

function ingredientSlot(v: Json): Slot {
  const note: string[] = []
  const alts = readIngredient(v, note)
  const slot: Slot = { alts }
  if (isObj(v)) {
    const amount = num(v.amount)
    if (amount !== undefined) slot.amount = amount
    const count = num(v.count)
    if (count !== undefined) slot.count = count
  }
  if (note.length) slot.note = [...new Set(note)].join('; ')
  return slot
}

/** An ItemStack or FluidStack result: `{ id, count }` or `{ id, amount }`. */
function stackSlot(v: Json, defaultKind: 'item' | 'fluid' = 'item'): Slot | undefined {
  if (typeof v === 'string') return { alts: [{ kind: defaultKind, id: v }] }
  if (!isObj(v)) return undefined
  // Farmer's Delight wraps results: { item: { id, count }, chance }
  if (isObj(v.item)) {
    const inner = stackSlot(v.item, defaultKind)
    if (inner && num(v.chance) !== undefined) inner.chance = num(v.chance)
    return inner
  }
  const id = str(v.id) ?? str(v.item) ?? str(v.fluid)
  if (!id) return undefined
  const amount = num(v.amount)
  const kind = amount !== undefined || v.fluid !== undefined ? 'fluid' : defaultKind
  const slot: Slot = { alts: [{ kind, id }] }
  if (amount !== undefined) slot.amount = amount
  const count = num(v.count)
  if (count !== undefined && count !== 1) slot.count = count
  const chance = num(v.chance)
  if (chance !== undefined && chance !== 1) slot.chance = chance
  if (isObj(v.components)) slot.note = 'with components'
  return slot
}

const stacks = (v: Json): Slot[] =>
  (Array.isArray(v) ? v : v === undefined ? [] : [v]).map((x) => stackSlot(x)).filter((s): s is Slot => !!s)

// --- Vanilla -----------------------------------------------------------------

/** Shaped grids: vanilla, Create's mechanical crafting, and look-alikes. */
const shaped: Adapter = {
  name: 'shaped',
  matches: (_s, j) => Array.isArray(j.pattern) && isObj(j.key) && j.result !== undefined,
  read(j) {
    const key = j.key as Obj
    const pattern = (j.pattern as Json[]).map(String)
    const counts = new Map<string, number>()
    for (const row of pattern) for (const ch of row) if (ch !== ' ') counts.set(ch, (counts.get(ch) ?? 0) + 1)
    const inputs = [...counts].map(([ch, count]) => {
      const slot = ingredientSlot(key[ch])
      if (count > 1) slot.count = count
      return slot
    })
    return { inputs, outputs: stacks(j.result), extras: { pattern, key } }
  },
}

const shapeless: Adapter = {
  name: 'shapeless',
  matches: (s, j) => s === 'minecraft:crafting_shapeless' || (Array.isArray(j.ingredients) && isObj(j.result) && s.endsWith('shapeless')),
  read(j) {
    // Merge identical ingredients into one slot with a count.
    const merged = new Map<string, Slot>()
    for (const ing of j.ingredients as Json[]) {
      const k = JSON.stringify(ing)
      const prev = merged.get(k)
      if (prev) prev.count = (prev.count ?? 1) + 1
      else merged.set(k, ingredientSlot(ing))
    }
    return { inputs: [...merged.values()], outputs: stacks(j.result), extras: {} }
  },
}

const COOKING = new Set(['minecraft:smelting', 'minecraft:blasting', 'minecraft:smoking', 'minecraft:campfire_cooking'])
const cooking: Adapter = {
  name: 'cooking',
  matches: (s) => COOKING.has(s),
  read: (j) => ({
    inputs: [ingredientSlot(j.ingredient)],
    outputs: stacks(j.result),
    time: num(j.cookingtime),
    extras: { experience: j.experience },
  }),
}

const stonecutting: Adapter = {
  name: 'stonecutting',
  matches: (s) => s === 'minecraft:stonecutting',
  read: (j) => ({ inputs: [ingredientSlot(j.ingredient)], outputs: stacks(j.result), extras: {} }),
}

const smithing: Adapter = {
  name: 'smithing',
  matches: (s) => s === 'minecraft:smithing_transform' || s === 'minecraft:smithing_trim',
  read: (j) => ({
    inputs: [j.template, j.base, j.addition].filter((x) => x !== undefined).map(ingredientSlot),
    outputs: stacks(j.result),
    extras: {},
  }),
}

/** Recipes with no fields (map cloning, firework stars): the code decides. */
const special: Adapter = {
  name: 'special',
  matches: (_s, j) => Object.keys(j).every((k) => k === 'type' || k === 'category' || k === 'group'),
  read: () => ({ inputs: [], outputs: [], extras: { special: true } }),
}

// --- Create ------------------------------------------------------------------

/**
 * Create's processing recipes (crushing, milling, mixing, pressing, ...) and
 * add-ons that reuse its format (Create Diesel Generators): `ingredients`
 * holding item and fluid ingredients, `results` holding item and fluid stacks.
 */
const createProcessing: Adapter = {
  name: 'create',
  matches: (s, j) => /^create[a-z_]*:/.test(s) && Array.isArray(j.ingredients) && Array.isArray(j.results),
  read(j) {
    const extras: Obj = {}
    for (const k of ['heat_requirement', 'keep_held_item', 'mold']) if (j[k] !== undefined) extras[k] = j[k]
    return {
      inputs: (j.ingredients as Json[]).map(ingredientSlot),
      outputs: stacks(j.results),
      time: num(j.processing_time),
      extras,
    }
  },
}

/** Sequenced assembly: one input, a sequence of steps, looped. */
const createSequenced: Adapter = {
  name: 'create_sequenced',
  matches: (s) => s === 'create:sequenced_assembly',
  read(j) {
    const steps = (Array.isArray(j.sequence) ? j.sequence : []).filter(isObj).map((step) => ({
      type: step.type,
      // The first ingredient of each step is the transitional item itself.
      inputs: (Array.isArray(step.ingredients) ? step.ingredients.slice(1) : []).map(ingredientSlot),
    }))
    const stepInputs = steps.flatMap((s) => s.inputs)
    return {
      inputs: [ingredientSlot(j.ingredient), ...stepInputs],
      outputs: stacks(j.results),
      extras: { loops: j.loops ?? 1, transitional_item: j.transitional_item, steps },
    }
  },
}

// --- Generic fallback ----------------------------------------------------------

const OUTPUT_KEY = /^(result|results|output|outputs|outcome|outcomes)$/i
const ID = /^[a-z0-9_.-]+:[a-z0-9_./-]+$/

/** Collects item, tag and fluid references anywhere under a JSON value. */
function walkRefs(v: Json, out: Ref[] = []): Ref[] {
  if (Array.isArray(v)) v.forEach((x) => walkRefs(x, out))
  else if (isObj(v)) {
    for (const [k, x] of Object.entries(v)) {
      if (typeof x === 'string' && ID.test(x)) {
        if (k === 'item' || k === 'id') out.push({ kind: v.amount !== undefined ? 'fluid' : 'item', id: x })
        else if (k === 'tag') out.push({ kind: 'tag', id: x })
        else if (k === 'fluid') out.push({ kind: 'fluid', id: x })
      } else walkRefs(x, out)
    }
  }
  return out
}

/**
 * Reads any recipe roughly: references under output-like keys are outputs,
 * all others inputs. Good enough to show a new type before it has an adapter.
 */
const generic: Adapter = {
  name: 'generic',
  matches: () => true,
  read(j) {
    const inputs: Slot[] = []
    const outputs: Slot[] = []
    for (const [k, v] of Object.entries(j)) {
      if (k === 'type') continue
      const target = OUTPUT_KEY.test(k) ? outputs : inputs
      for (const ref of walkRefs(v)) target.push({ alts: [ref] })
    }
    return { inputs, outputs, time: num(j.processing_time) ?? num(j.processingTime) ?? num(j.ticks), extras: {} }
  },
}

/** In order: the first match wins, so the generic fallback comes last. */
export const ADAPTERS: Adapter[] = [createSequenced, createProcessing, shaped, shapeless, cooking, stonecutting, smithing, special, generic]

export function adapt(serializer: string, json: Obj): Adapted & { adapter: string } {
  const adapter = ADAPTERS.find((a) => a.matches(serializer, json))!
  return { ...adapter.read(json), adapter: adapter.name }
}
