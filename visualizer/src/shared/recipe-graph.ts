// The pack's recipes as a graph, and the questions asked of it: what can be
// reached from the raw sources, how deep each item's shortest chain is, what
// stays reachable when recipes, types, mods or items are locked, which items
// sit on cycles, and which loops give back more than they take.
//
// No imports besides types, and only erasable TypeScript, so three callers
// share it: tools/recipe-graph.js (Node runs it directly), later tools built
// on that one (the market, the pillar checker) and the app (the ratio planner).
//
// The model. A node is an item or a fluid (`item:<id>`, `fluid:<id>`, as in
// keys.ts). A recipe has consumed slots, each satisfied by any one of its
// alternatives (tags are expanded to their members), machine slots that must
// be reachable but are not consumed, and outputs with expected quantities. A
// raw source (worldgen, loot) is a recipe with no slots. A recipe "fires" once
// every slot has a reachable alternative; its outputs are then reachable.
import type { Recipe, Ref, Slot } from './data.ts'
import type { MachineSpec } from './machine-table.ts'

export interface Output {
  node: number
  /** Expected quantity per run: count (or fluid amount) times chance. */
  qty: number
}

export interface GraphRecipe {
  index: number
  id: string
  type: string
  /** The namespace of the recipe's ID. */
  ns: string
  /** 0 for raw sources and loot (they add no step to a chain), 1 for real recipes. */
  cost: number
  /** Consumed slots: node numbers of the alternatives. An empty slot can never be filled. */
  slots: number[][]
  /** Items (or mB) each consumed slot takes per run. */
  counts: number[]
  /** What each consumed slot asked for, as written: `tag:c:ingots/iron`, `item:a | item:b`. */
  labels: string[]
  /** Machine slots: needed, not consumed. */
  needs: number[][]
  outputs: Output[]
  /** Input slots the adapter could not read; they are assumed satisfiable. */
  unreadable: number
  time?: number
  src: Recipe
}

export interface Graph {
  /** Node number to key. */
  keys: string[]
  index: Map<string, number>
  recipes: GraphRecipe[]
  /** Per node: recipes that output it. */
  producers: number[][]
  /** Per node: recipes with it in a consumed slot. */
  consumers: number[][]
  /** Per node: [recipe, slot] pairs over consumed and machine slots (machine slots follow the consumed ones). */
  uses: number[][]
  tags: Readonly<Record<string, string[]>>
}

export interface GraphInput {
  /** Real recipes and synthetic ones (sources, loot); a synthetic one sets `extras.cost` to 0. */
  recipes: Recipe[]
  /** Tag members by tag key (`tag:<id>`, `fluid_tag:<id>`, `block_tag:<id>`), as bare IDs. */
  tags: Readonly<Record<string, string[]>>
  /** Recipe type to machine; a type without an entry needs none. */
  machines?: Readonly<Record<string, MachineSpec>>
  /** Keys that get a node even if no recipe mentions them (every registered item). */
  registered?: Iterable<string>
}

const MEMBER_KIND: Record<string, string> = { tag: 'item', fluid_tag: 'fluid', block_tag: 'item' }
export const nsOf = (id: string) => (id.includes(':') ? id.slice(0, id.indexOf(':')) : 'minecraft')
/** The namespace of a node key: `item:create:shaft` is `create`. */
export const nsOfKey = (key: string) => nsOf(key.slice(key.indexOf(':') + 1))
const slotQty = (s: Slot) => s.amount ?? s.count ?? 1

export function buildGraph(input: GraphInput): Graph {
  const keys: string[] = []
  const index = new Map<string, number>()
  const node = (key: string): number => {
    let n = index.get(key)
    if (n === undefined) {
      n = keys.length
      keys.push(key)
      index.set(key, n)
    }
    return n
  }
  for (const k of input.registered ?? []) node(k)

  const expand = (slot: Slot): number[] => {
    const out = new Set<number>()
    for (const a of slot.alts) {
      if (a.kind === 'item' || a.kind === 'fluid') out.add(node(`${a.kind}:${a.id}`))
      else if (a.kind === 'block') out.add(node(`item:${a.id}`))
      else if (a.kind in MEMBER_KIND) for (const m of input.tags[`${a.kind}:${a.id}`] ?? []) out.add(node(`${MEMBER_KIND[a.kind]}:${m}`))
    }
    return [...out]
  }

  const recipes: GraphRecipe[] = []
  for (const src of input.recipes) {
    const slots: number[][] = []
    const counts: number[] = []
    const labels: string[] = []
    let unreadable = 0
    for (const s of src.inputs) {
      if (!s.alts.length || s.alts.every((a: Ref) => a.kind === 'other')) {
        unreadable++
        continue
      }
      slots.push(expand(s))
      counts.push(slotQty(s))
      labels.push(s.alts.map((a: Ref) => `${a.kind}:${a.id}`).join(' | '))
    }
    const merged = new Map<number, number>()
    for (const s of src.outputs) {
      const a = s.alts[0]
      if (!a || (a.kind !== 'item' && a.kind !== 'fluid')) continue
      const n = node(`${a.kind}:${a.id}`)
      merged.set(n, (merged.get(n) ?? 0) + slotQty(s) * (s.chance ?? 1))
    }
    const spec = input.machines?.[src.type]
    const needs: number[][] = []
    if (spec) {
      needs.push([spec.machine, ...(spec.also ?? [])].map((id) => node(`item:${id}`)))
      for (const id of spec.with ?? []) needs.push([node(`item:${id}`)])
    }
    recipes.push({
      index: recipes.length,
      id: src.id,
      type: src.type,
      ns: nsOf(src.id),
      cost: src.extras.cost === 0 ? 0 : 1,
      slots,
      counts,
      labels,
      needs,
      outputs: [...merged].map(([n, qty]) => ({ node: n, qty })),
      unreadable,
      ...(src.time !== undefined ? { time: src.time } : {}),
      src,
    })
  }

  const producers: number[][] = keys.map(() => [])
  const consumers: number[][] = keys.map(() => [])
  const uses: number[][] = keys.map(() => [])
  for (const r of recipes) {
    for (const o of r.outputs) producers[o.node].push(r.index)
    const seen = new Set<number>()
    r.slots.forEach((alts, s) => {
      for (const n of alts) {
        uses[n].push(r.index, s)
        if (!seen.has(n)) consumers[n].push(r.index)
        seen.add(n)
      }
    })
    r.needs.forEach((alts, s) => {
      for (const n of alts) uses[n].push(r.index, r.slots.length + s)
    })
  }
  return { keys, index, recipes, producers, consumers, uses, tags: input.tags }
}

// --- Locks ---------------------------------------------------------------------------

/** What to take out of the pack before asking what is still reachable. */
export interface Lock {
  /** Recipe IDs; `*` matches any run of characters. */
  recipes?: string[]
  /** Recipe types, e.g. `create:mixing`. */
  types?: string[]
  /** Namespaces: every recipe with an ID or type there, and every item and fluid there. */
  mods?: string[]
  /** Items that cannot be had at all: `<id>`, `item:<id>`, `fluid:<id>`, or `tag:<id>` for every member. */
  items?: string[]
}

export const mergeLocks = (...locks: Lock[]): Lock => ({
  recipes: locks.flatMap((l) => l.recipes ?? []),
  types: locks.flatMap((l) => l.types ?? []),
  mods: locks.flatMap((l) => l.mods ?? []),
  items: locks.flatMap((l) => l.items ?? []),
})

const glob = (p: string) => new RegExp('^' + p.split('*').map((x) => x.replace(/[.+?^${}()|[\]\\]/g, '\\$&')).join('.*') + '$')

/** The node numbers a lock's `items` name; unknown names are returned apart. */
export function lockedNodes(g: Graph, items: string[] = []): { nodes: number[]; unknown: string[] } {
  const nodes: number[] = []
  const unknown: string[] = []
  for (const raw of items) {
    const kind = /^(item|fluid|tag|fluid_tag|block_tag):/.exec(raw)?.[1]
    const key = kind ? raw : raw.startsWith('#') ? `tag:${raw.slice(1)}` : `item:${raw}`
    const k = kind ?? (raw.startsWith('#') ? 'tag' : 'item')
    if (k in MEMBER_KIND) {
      const members = g.tags[key]
      if (!members) unknown.push(raw)
      for (const m of members ?? []) {
        const n = g.index.get(`${MEMBER_KIND[k]}:${m}`)
        if (n !== undefined) nodes.push(n)
      }
    } else {
      const n = g.index.get(key)
      if (n === undefined) unknown.push(raw)
      else nodes.push(n)
    }
  }
  return { nodes, unknown }
}

export interface Reach {
  /** Per node: the length of its shortest chain in recipe steps, -1 if unreachable. */
  depth: Int32Array
  /** Per node: the recipe that first reached it, -1 if none. */
  via: Int32Array
  /** Per recipe: the depth at which it fired, -1 if it never did. */
  fired: Int32Array
  /** Per recipe: 1 if the lock removed it. */
  lockedRecipe: Uint8Array
  /** Per node: 1 if the lock removed it. */
  lockedNode: Uint8Array
}

/**
 * What can be reached from the raw sources, with each node's shortest chain.
 * A recipe's depth is its cost plus the deepest of its slots, each slot taking
 * its shallowest alternative; a node's depth is its shallowest recipe's.
 */
export function reach(g: Graph, lock: Lock = {}): Reach {
  const R = g.recipes.length
  const N = g.keys.length
  const lockedRecipe = new Uint8Array(R)
  const lockedNode = new Uint8Array(N)
  const exact = new Set((lock.recipes ?? []).filter((p) => !p.includes('*')))
  const patterns = (lock.recipes ?? []).filter((p) => p.includes('*')).map(glob)
  const types = new Set(lock.types ?? [])
  const mods = new Set(lock.mods ?? [])
  for (const r of g.recipes) {
    if (exact.has(r.id) || types.has(r.type) || mods.has(r.ns) || mods.has(nsOf(r.type)) || patterns.some((p) => p.test(r.id))) lockedRecipe[r.index] = 1
  }
  if (mods.size) g.keys.forEach((k, n) => { if (mods.has(nsOfKey(k))) lockedNode[n] = 1 })
  for (const n of lockedNodes(g, lock.items).nodes) lockedNode[n] = 1

  const depth = new Int32Array(N).fill(-1)
  const via = new Int32Array(N).fill(-1)
  const fired = new Int32Array(R).fill(-1)
  const offset = new Int32Array(R + 1)
  const missing = new Int32Array(R)
  for (const r of g.recipes) {
    missing[r.index] = r.slots.length + r.needs.length
    offset[r.index + 1] = offset[r.index] + missing[r.index]
  }
  const filled = new Uint8Array(offset[R])
  const done = new Uint8Array(N)
  let cur: number[] = []
  let next: number[] = []
  let level = 0
  const fire = (r: GraphRecipe) => {
    fired[r.index] = level
    const d = level + r.cost
    for (const o of r.outputs) {
      const n = o.node
      if (lockedNode[n] || done[n]) continue
      if (depth[n] === -1 || depth[n] > d) {
        depth[n] = d
        via[n] = r.index
        ;(r.cost ? next : cur).push(n)
      }
    }
  }
  for (const r of g.recipes) if (!lockedRecipe[r.index] && missing[r.index] === 0) fire(r)
  while (cur.length || next.length) {
    for (let i = 0; i < cur.length; i++) {
      const n = cur[i]
      if (done[n] || depth[n] !== level) continue
      done[n] = 1
      const u = g.uses[n]
      for (let j = 0; j < u.length; j += 2) {
        const ri = u[j]
        if (lockedRecipe[ri] || filled[offset[ri] + u[j + 1]]) continue
        filled[offset[ri] + u[j + 1]] = 1
        if (--missing[ri] === 0) fire(g.recipes[ri])
      }
    }
    cur = next
    next = []
    level++
  }
  return { depth, via, fired, lockedRecipe, lockedNode }
}

/** The slots of a recipe that no reachable alternative fills, as their labels (machines by their keys). */
export function unsatisfied(g: Graph, r: Reach, recipe: GraphRecipe): string[] {
  const out: string[] = []
  recipe.slots.forEach((alts, s) => {
    if (!alts.some((n) => r.depth[n] >= 0)) out.push(recipe.labels[s])
  })
  for (const alts of recipe.needs) if (!alts.some((n) => r.depth[n] >= 0)) out.push('machine ' + alts.map((n) => g.keys[n]).join(' | '))
  return out
}

/** Nodes reachable in `base` and not in `after`. */
export function lost(base: Reach, after: Reach): number[] {
  const out: number[] = []
  for (let n = 0; n < base.depth.length; n++) if (base.depth[n] >= 0 && after.depth[n] < 0) out.push(n)
  return out
}

export interface Step {
  recipe: GraphRecipe
  /** The alternative chosen for each consumed slot, then each machine slot. */
  picks: number[]
}

/**
 * One shortest chain to a node: the recipes to run, raw sources first. Each
 * slot takes its shallowest alternative. Stops at `limit` recipes.
 */
export function chain(g: Graph, r: Reach, target: number, limit = 200): Step[] {
  const steps: Step[] = []
  const seen = new Set<number>()
  const visit = (n: number) => {
    if (seen.has(n) || steps.length >= limit) return
    seen.add(n)
    const ri = r.via[n]
    if (ri < 0) return
    const recipe = g.recipes[ri]
    const picks: number[] = []
    for (const alts of [...recipe.slots, ...recipe.needs]) {
      let best = -1
      for (const a of alts) if (r.depth[a] >= 0 && (best < 0 || r.depth[a] < r.depth[best])) best = a
      if (best >= 0) {
        picks.push(best)
        visit(best)
      }
    }
    steps.push({ recipe, picks })
  }
  visit(target)
  return steps
}

/** Per node: how many recipes make it, and how many of those fire. Sources and loot count apart. */
export function routes(g: Graph, r: Reach, node: number): { recipes: number; usable: number; sources: number } {
  let recipes = 0
  let usable = 0
  let sources = 0
  for (const ri of g.producers[node]) {
    const rec = g.recipes[ri]
    if (rec.cost === 0) {
      if (r.fired[ri] >= 0) sources++
      continue
    }
    recipes++
    if (r.fired[ri] >= 0) usable++
  }
  return { recipes, usable, sources }
}

// --- Cycles --------------------------------------------------------------------------

/** Strongly connected components (Tarjan, iterative). Returns each node's component and the components. */
export function scc(n: number, adj: (v: number) => readonly number[]): { comp: Int32Array; comps: number[][] } {
  const idx = new Int32Array(n).fill(-1)
  const low = new Int32Array(n)
  const comp = new Int32Array(n).fill(-1)
  const onStack = new Uint8Array(n)
  const stack: number[] = []
  const comps: number[][] = []
  let counter = 0
  for (let root = 0; root < n; root++) {
    if (idx[root] !== -1) continue
    const work: number[] = [root, 0]
    idx[root] = low[root] = counter++
    stack.push(root)
    onStack[root] = 1
    while (work.length) {
      const v = work[work.length - 2]
      const i = work[work.length - 1]
      const out = adj(v)
      if (i < out.length) {
        work[work.length - 1] = i + 1
        const w = out[i]
        if (idx[w] === -1) {
          idx[w] = low[w] = counter++
          stack.push(w)
          onStack[w] = 1
          work.push(w, 0)
        } else if (onStack[w] && idx[w] < low[v]) low[v] = idx[w]
      } else {
        work.length -= 2
        if (work.length) {
          const parent = work[work.length - 2]
          if (low[v] < low[parent]) low[parent] = low[v]
        }
        if (low[v] === idx[v]) {
          const members: number[] = []
          let w: number
          do {
            w = stack.pop()!
            onStack[w] = 0
            comp[w] = comps.length
            members.push(w)
          } while (w !== v)
          comps.push(members)
        }
      }
    }
  }
  return { comp, comps }
}

/**
 * The item graph's cycles: components of more than one node (or a node made
 * from itself), over edges from each consumed alternative to each output of
 * the recipes that `use` accepts.
 */
export function cycles(g: Graph, use: (r: GraphRecipe) => boolean = () => true): number[][] {
  const adj: number[][] = g.keys.map(() => [])
  const self = new Uint8Array(g.keys.length)
  for (const r of g.recipes) {
    if (!use(r)) continue
    for (const alts of r.slots) for (const a of alts) for (const o of r.outputs) {
      if (a === o.node) self[a] = 1
      else adj[a].push(o.node)
    }
  }
  const { comps } = scc(g.keys.length, (v) => adj[v])
  return comps.filter((c) => c.length > 1 || self[c[0]]).sort((a, b) => b.length - a.length)
}

// --- Loops that give back more than they take -------------------------------------------

export interface LoopStep {
  recipe: GraphRecipe
  from: number
  to: number
  /** Units of `to` per unit of `from`. */
  gain: number
}

export interface GainLoop {
  steps: LoopStep[]
  /** Units back per unit put in, once round the loop. */
  gain: number
  /** Other outputs made on the way, which the loop gives for nothing when gain is at least 1. */
  byproducts: { node: number; recipe: GraphRecipe }[]
}

interface Edge { from: number; to: number; w: number; recipe: GraphRecipe }

const EPS = 1e-9

/**
 * Loops through recipes with a single consumed slot, where one unit of an item
 * comes back as more than one (`gain` above 1), or comes back whole with other
 * outputs on the side. Such a loop makes items from nothing but machine time.
 * Chances count as their expected value. After a loop is found, its best step
 * is set aside and the search goes on, so each report is a different loop;
 * `max` caps the reports per component.
 */
export function gainLoops(g: Graph, use: (r: GraphRecipe) => boolean = () => true, max = 20): { loops: GainLoop[]; truncated: boolean } {
  const N = g.keys.length
  const edges: Edge[] = []
  for (const r of g.recipes) {
    if (r.slots.length !== 1 || !use(r)) continue
    for (const a of r.slots[0]) for (const o of r.outputs) edges.push({ from: a, to: o.node, w: Math.log(o.qty / r.counts[0]), recipe: r })
  }
  const adj: number[][] = Array.from({ length: N }, () => [])
  for (const e of edges) if (e.from !== e.to) adj[e.from].push(e.to)
  const { comp, comps } = scc(N, (v) => adj[v])
  const byComp = new Map<number, Edge[]>()
  for (const e of edges) {
    if (comp[e.from] !== comp[e.to]) continue
    if (comps[comp[e.from]].length === 1 && e.from !== e.to) continue
    let list = byComp.get(comp[e.from])
    if (!list) byComp.set(comp[e.from], (list = []))
    list.push(e)
  }
  const loops: GainLoop[] = []
  let truncated = false
  const local = new Int32Array(N)
  const report = (cyc: Edge[]) => {
    const onPath = new Set(cyc.map((e) => e.to))
    const byproducts: GainLoop['byproducts'] = []
    for (const r of new Set(cyc.map((e) => e.recipe))) for (const o of r.outputs) if (!onPath.has(o.node)) byproducts.push({ node: o.node, recipe: r })
    loops.push({ steps: cyc.map((e) => ({ recipe: e.recipe, from: e.from, to: e.to, gain: Math.exp(e.w) })), gain: Math.exp(cyc.reduce((s, e) => s + e.w, 0)), byproducts })
  }
  for (const [c, all] of byComp) {
    const members = comps[c]
    members.forEach((n, i) => { local[n] = i })
    const n = members.length
    let live = all
    let found = 0
    let dist: Float64Array
    for (;;) {
      const res = longest(n, live, local)
      dist = res.dist
      if (!res.cycle) break
      report(res.cycle)
      // Set the loop's most generous recipe aside, so the next search finds another loop.
      const worst = res.cycle.reduce((a, b) => (b.w > a.w ? b : a)).recipe
      live = live.filter((e) => e.recipe !== worst)
      if (++found >= max) break
    }
    if (found >= max) {
      truncated = true
      continue
    }
    // No loop gains any more, so the distances are final. An edge is "tight"
    // when it loses nothing against them, and a cycle of tight edges gives
    // back exactly what it took. Such a loop matters only when a recipe on it
    // has other outputs: those come for nothing.
    const tight = live.filter((e) => Math.abs(dist[local[e.from]] + e.w - dist[local[e.to]]) <= 1e-7)
    const out: Edge[][] = Array.from({ length: n }, () => [])
    for (const e of tight) if (e.from !== e.to) out[local[e.from]].push(e)
    const t = scc(n, (v) => out[v].map((e) => local[e.to]))
    const reported = new Set<GraphRecipe>()
    for (const e of tight) {
      if (e.recipe.outputs.length < 2 || reported.has(e.recipe) || t.comp[local[e.from]] !== t.comp[local[e.to]]) continue
      if (e.from === e.to) {
        if (e.w < -1e-7) continue
        reported.add(e.recipe)
        report([e])
        continue
      }
      // The way back from e.to to e.from, breadth first inside the component.
      const back = new Map<number, Edge>()
      const queue = [local[e.to]]
      const goal = local[e.from]
      for (let i = 0; i < queue.length && !back.has(goal); i++) {
        for (const f of out[queue[i]]) {
          const w = local[f.to]
          if (w === local[e.to] || back.has(w) || t.comp[w] !== t.comp[goal]) continue
          back.set(w, f)
          queue.push(w)
        }
      }
      if (!back.has(goal)) continue
      const cyc: Edge[] = []
      for (let v = goal; v !== local[e.to]; v = local[cyc[0].from]) cyc.unshift(back.get(v)!)
      reported.add(e.recipe)
      report([e, ...cyc])
      if (++found >= max) {
        truncated = true
        break
      }
    }
  }
  loops.sort((a, b) => b.gain - a.gain || a.steps.length - b.steps.length)
  return { loops, truncated }
}

/**
 * Longest-path distances by Bellman-Ford, every node starting at 0. If some
 * loop has positive weight (it gains), the distances never settle: a node
 * still improving after n rounds is on, or behind, such a loop, which is
 * returned. Otherwise the distances are final and `cycle` is undefined.
 */
function longest(n: number, edges: Edge[], local: Int32Array): { dist: Float64Array; cycle?: Edge[] } {
  const dist = new Float64Array(n)
  const pred = new Array<Edge | undefined>(n).fill(undefined)
  let last = -1
  for (let round = 0; round <= n; round++) {
    last = -1
    for (const e of edges) {
      const u = local[e.from]
      const v = local[e.to]
      if (dist[u] + e.w > dist[v] + EPS) {
        dist[v] = dist[u] + e.w
        pred[v] = e
        last = v
      }
    }
    if (last === -1) return { dist }
  }
  let x = last
  for (let i = 0; i < n; i++) x = local[pred[x]!.from]
  const cyc: Edge[] = []
  let y = x
  do {
    const e = pred[y]!
    cyc.push(e)
    y = local[e.from]
  } while (y !== x)
  return { dist, cycle: cyc.reverse() }
}

// --- Refunds: making an item one way and taking it apart another ---------------------------

/** Something handed back per unit of an item: `qty` of any one of `alts`. */
export interface Pool { alts: number[]; qty: number }

export interface Refund {
  item: number
  /** How the item is made. */
  make: GraphRecipe
  /** How it is taken apart. */
  unmake: GraphRecipe
  /** Total inputs per unit made, and total handed back per unit taken apart. */
  cost: number
  back: number
}

/**
 * Whether what comes back covers what went in: every cost slot drawn from the
 * pools it can use, fewest choices first. Returns what is left over (0 or more)
 * when covered, else -1.
 */
export function covers(cost: Pool[], back: Pool[]): number {
  const left = back.map((p) => p.qty)
  const sets = back.map((p) => new Set(p.alts))
  const options = cost.map((c) => back.map((_, j) => j).filter((j) => c.alts.some((a) => sets[j].has(a))))
  const order = cost.map((_, i) => i).sort((a, b) => options[a].length - options[b].length)
  for (const i of order) {
    let need = cost[i].qty
    for (const j of options[i].sort((a, b) => left[b] - left[a])) {
      const take = Math.min(need, left[j])
      left[j] -= take
      need -= take
      if (need <= EPS) break
    }
    if (need > EPS) return -1
  }
  return left.reduce((a, b) => a + b, 0)
}

/**
 * Pairs of recipes where taking an item apart hands back everything a way of
 * making it took, and more: make it the cheap way, unmake it the dear way.
 * `unmakers` gives, per item, the ways it can be taken apart (a recycling
 * recipe, or a crafting recipe run backwards) as pools per unit.
 */
export function refunds(g: Graph, makers: (r: GraphRecipe) => boolean, unmakers: Map<number, { recipe: GraphRecipe; back: Pool[] }[]>): Refund[] {
  const out: Refund[] = []
  for (const [item, ways] of unmakers) {
    for (const ri of g.producers[item]) {
      const make = g.recipes[ri]
      if (make.cost === 0 || !make.slots.length || !makers(make)) continue
      const made = make.outputs.find((o) => o.node === item)!.qty
      const cost = make.slots.map((alts, s) => ({ alts, qty: make.counts[s] / made }))
      for (const way of ways) {
        if (way.recipe === make) continue
        const extra = covers(cost, way.back)
        if (extra > 1e-6) out.push({ item, make, unmake: way.recipe, cost: cost.reduce((a, c) => a + c.qty, 0), back: way.back.reduce((a, p) => a + p.qty, 0) })
      }
    }
  }
  return out.sort((a, b) => b.back / b.cost - a.back / a.cost)
}
