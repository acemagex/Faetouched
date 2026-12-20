// The ratio planner's arithmetic: from one item and a rate, down the item's
// chain in the recipe graph (recipe-graph.ts), how often each recipe must run,
// and from Create's timing (create-rates.ts) how many machines that takes, at
// what speed and stress.
//
// What it does not do: credit by-products against demand (they are listed),
// count fuel, heat, belts or the machines a recipe only needs to exist, or pick
// between routes: each item is made by the recipe that reaches it first (the
// graph's `via`) unless `choose` names another, and each slot takes its
// shallowest alternative, as chain() does. Chance outputs count at their
// expected value, so a line fed by a 25% drop is an average, not a guarantee.
//
// Only type imports and erasable TypeScript: Node and the app both load it.
import type { Timing, TimingOptions } from './create-rates.ts'
import type { Graph, GraphRecipe, Reach } from './recipe-graph.ts'

/** create-rates.ts, passed in so this file needs no runtime import. */
export interface Rates {
  timing(type: string, rpm: number, duration: number | undefined, opts?: TimingOptions): Timing | null
  runsPerSecond(t: Timing): number
  rpmFor(type: string, runs: number, duration: number | undefined, opts?: TimingOptions): number | null
}

export interface PlanOptions extends TimingOptions {
  /** The speed every machine is given. */
  rpm: number
  /** Node to recipe index: make this item with that recipe, not the shortest one. */
  choose?: ReadonlyMap<number, number>
  /** Nodes to take as given (bought, or made elsewhere): listed as raw, not expanded. */
  given?: ReadonlySet<number>
}

export interface PlanLine {
  recipe: GraphRecipe
  /** The node this line was added for. */
  makes: number
  /** Recipe runs a second the target needs. */
  runs: number
  /** One machine at the chosen speed; null when the type is not modelled. */
  timing: Timing | null
  /** Machines needed at the chosen speed, before rounding up (0 when not modelled). */
  exact: number
  /** Machines to build: `exact` rounded up. */
  machines: number
  /** Stress of those machines at the chosen speed. */
  stress: number
  /** The slowest speed at which that many machines still keep up; null when speed does not matter or cannot be found. */
  rpmNeeded: number | null
  /** Stress of those machines at `rpmNeeded` (0 without one). */
  stressNeeded: number
  /** What each consumed slot takes: the picked node and its rate a second (-1 for a slot nothing reachable fills). */
  inputs: { node: number; rate: number }[]
}

export interface Plan {
  target: number
  rate: number
  /** Recipes to run, the target's first, raw materials' last. */
  lines: PlanLine[]
  /** What must come in from outside the chain: sources, loot, given and unreachable nodes. */
  raw: { node: number; rate: number; why: 'source' | 'given' | 'unreachable' }[]
  /** Other outputs of the chain's recipes, a second. */
  byproducts: { node: number; rate: number }[]
  /** Total stress at the chosen speed, and at each line's slowest sufficient speed. */
  stress: number
  stressNeeded: number
  /** Lines whose machine is not modelled: their machines and stress are not in the totals. */
  unmodelled: number
  /** True when the walk was cut short (a loop, or more than 5,000 steps). */
  truncated: boolean
}

const MAX_STEPS = 5000

/**
 * Plan `rate` of `target` a second (items, or mB for a fluid). Demand is summed
 * per item before its recipe is sized, deepest items last, so an ingredient
 * shared by two branches gets one line.
 */
export function plan(g: Graph, r: Reach, rates: Rates, target: number, rate: number, opts: PlanOptions): Plan {
  const demand = new Map<number, number>([[target, rate]])
  const lines = new Map<number, PlanLine>()
  const rawRate = new Map<number, { rate: number; why: 'source' | 'given' | 'unreachable' }>()
  const by = new Map<number, number>()
  const addRaw = (node: number, q: number, why: 'source' | 'given' | 'unreachable') => {
    const e = rawRate.get(node)
    if (e) e.rate += q
    else rawRate.set(node, { rate: q, why })
  }
  let steps = 0
  let truncated = false

  while (demand.size) {
    if (++steps > MAX_STEPS) {
      truncated = true
      break
    }
    // The deepest pending item first: everything that asks for an item is deeper than it.
    let node = -1
    for (const n of demand.keys()) if (node < 0 || r.depth[n] > r.depth[node]) node = n
    const want = demand.get(node)!
    demand.delete(node)

    if (opts.given?.has(node) && node !== target) {
      addRaw(node, want, 'given')
      continue
    }
    const ri = opts.choose?.get(node) ?? r.via[node]
    const recipe = ri >= 0 ? g.recipes[ri] : undefined
    const out = recipe?.outputs.find((o) => o.node === node)
    if (!recipe || !out || out.qty <= 0) {
      addRaw(node, want, 'unreachable')
      continue
    }
    if (recipe.cost === 0) {
      addRaw(node, want, 'source')
      continue
    }
    const runs = want / out.qty
    let line = lines.get(recipe.index)
    if (!line) {
      line = { recipe, makes: node, runs: 0, timing: null, exact: 0, machines: 0, stress: 0, rpmNeeded: null, stressNeeded: 0, inputs: recipe.slots.map(() => ({ node: -1, rate: 0 })) }
      lines.set(recipe.index, line)
    }
    line.runs += runs
    for (const o of recipe.outputs) if (o.node !== node) by.set(o.node, (by.get(o.node) ?? 0) + runs * o.qty)
    recipe.slots.forEach((alts, s) => {
      let best = -1
      for (const a of alts) if (r.depth[a] >= 0 && (best < 0 || r.depth[a] < r.depth[best])) best = a
      const q = runs * recipe.counts[s]
      if (best < 0) {
        // Nothing reachable fills the slot: ask for its first alternative, so the gap is named.
        if (alts.length) addRaw(alts[0], q, 'unreachable')
        return
      }
      line!.inputs[s].node = best
      line!.inputs[s].rate += q
      // A slot that asks for something no shallower than the line itself would loop: take it as given.
      if (r.depth[best] >= r.depth[node] && lines.has(r.via[best])) {
        truncated = true
        addRaw(best, q, 'given')
      } else demand.set(best, (demand.get(best) ?? 0) + q)
    })
  }

  let stress = 0
  let stressNeeded = 0
  let unmodelled = 0
  for (const line of lines.values()) {
    const t = rates.timing(line.recipe.type, opts.rpm, line.recipe.time, opts)
    line.timing = t
    const per = t ? rates.runsPerSecond(t) : 0
    if (!t || per <= 0) {
      unmodelled++
      continue
    }
    line.exact = line.runs / per
    // A hair over a whole number is rounding noise, not another machine.
    line.machines = Math.max(1, Math.ceil(line.exact - 1e-9))
    line.stress = line.machines * t.stress
    if (t.usesRpm) {
      line.rpmNeeded = rates.rpmFor(line.recipe.type, line.runs / line.machines - 1e-9, line.recipe.time, opts)
      const slow = line.rpmNeeded === null ? null : rates.timing(line.recipe.type, line.rpmNeeded, line.recipe.time, opts)
      line.stressNeeded = slow ? line.machines * slow.stress : line.stress
    } else line.stressNeeded = line.stress
    stress += line.stress
    stressNeeded += line.stressNeeded
  }

  const ordered = [...lines.values()].sort((a, b) => r.depth[b.makes] - r.depth[a.makes] || (a.recipe.id < b.recipe.id ? -1 : 1))
  return {
    target,
    rate,
    lines: ordered,
    raw: [...rawRate].map(([node, e]) => ({ node, ...e })).sort((a, b) => b.rate - a.rate),
    byproducts: [...by].map(([node, q]) => ({ node, rate: q })).sort((a, b) => b.rate - a.rate),
    stress,
    stressNeeded,
    unmodelled,
    truncated,
  }
}

/** How many of a generator cover a stress total at a speed: capacity is units per RPM. */
export const generatorsFor = (stress: number, capacityPerRpm: number, rpm: number) => (capacityPerRpm > 0 && rpm > 0 && stress > 0 ? Math.ceil(stress / (capacityPerRpm * rpm) - 1e-9) : 0)
