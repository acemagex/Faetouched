// The recipe tree's graph: which nodes and links to draw for a view (start
// item, opened sides, chosen recipes, pages). Pure functions of the URL's
// search params, so a URL always rebuilds the same web.
//
// Each item, tag and recipe appears once, keyed by what it is: an input two
// recipes share is one node with two links, and opening it opens it
// everywhere. Every node has two sides (B-023): what it is made from, to its
// left, and what it is used in, to its right, each opened on its own. Links
// follow the material, input to output, so ELK lays the whole web out left to
// right; a link that would close a cycle becomes a loop marker instead, so
// inputs always sit left of what they make.
import { displayName, isTag, namespace, recipeTitle, refKey, type Pack } from '@/lib/data'
import type { TreeSearch } from '@/router'
import type { Recipe, Ref, Slot } from '@/shared/data'
import { isTagKey, keyId, memberKeys, REF_KINDS, refOf } from '@/shared/keys'
import { buildRecipeIndex, push, type RecipeIndex } from '@/shared/recipe-index'

/** A node's sides: "in", what it is made from (its left); "out", what it is used in (its right). */
export type Side = 'in' | 'out'
export const SIDES: readonly Side[] = ['in', 'out']
const MARK: Record<Side, string> = { in: '<', out: '>' }
/** An opened side or a page, in the URL: `<key` (made from) or `>key` (used in). */
export const sideKey = (side: Side, key: string) => MARK[side] + key
const isSideKey = (k: string) => k[0] === '<' || k[0] === '>'
/** The old URLs' one direction (before B-023): "down" was made from, "up" used in. */
export type Dir = 'down' | 'up'

/** Recipes, uses or tag members shown per page under one node. */
export const PAGE = 12
/** The most nodes drawn at once; past it the graph says it was cut short. */
export const MAX_NODES = 600
/** Shift-click stops after this many nodes or levels (each item and recipe is a level). */
const BRANCH = { in: { nodes: 150, depth: 16 }, out: { nodes: 80, depth: 6 } } as const

// --- Keys ------------------------------------------------------------------------------

// Node keys: an entry's global key (src/shared/keys.ts: `item:<id>`, `tag:<id>`,
// `recipe:<id>`, ...), or the tree's own `group:`, `more:<parent key>` and
// `loop:<parent key>><target key>`, so a node's kind here is any prefix.
export const keyKind = (key: string) => key.slice(0, key.indexOf(':'))
export { refOf }

/** Kinds the tree can start from. */
const ROOT_KINDS = REF_KINDS
const isRecipeKey = (key: string) => keyKind(key) === 'recipe'

// "Used in" groups an item's recipes by mod: `group:<mod>@<item key>`.
const isGroupKey = (key: string) => keyKind(key) === 'group'
const groupKey = (mod: string, parent: string) => `group:${mod}@${parent}`
function parseGroup(key: string): { mod: string; parent: string } {
  const id = keyId(key)
  return { mod: id.slice(0, id.indexOf('@')), parent: id.slice(id.indexOf('@') + 1) }
}
/** Group by mod when an item has more uses than this, spread over more than one mod. */
const GROUP_OVER = 6
/** The mod a use belongs to: that of what the recipe makes (its own, if it makes nothing). */
const productMod = (r: Recipe) => namespace(r.outputs[0]?.alts[0]?.id ?? r.id)

export function membersOf(pack: Pack, tagKey: string): string[] {
  return memberKeys(pack.tags, tagKey)
}

// --- Index -------------------------------------------------------------------------------

export interface Index extends RecipeIndex {
  /** Keys made by recipes that use a key (filled as asked): spots un-crafting. */
  madeFrom: Map<string, Set<string>>
}

const indexes = new WeakMap<Pack, Index>()
/** The recipe index (src/shared/recipe-index.ts, the rule links.json counts by), built once per pack. */
export function getIndex(pack: Pack): Index {
  let ix = indexes.get(pack)
  if (ix) return ix
  ix = { ...buildRecipeIndex(pack.recipes, pack.tags), madeFrom: new Map() }
  indexes.set(pack, ix)
  return ix
}

function madeFrom(ix: Index, key: string): Set<string> {
  let set = ix.madeFrom.get(key)
  if (!set) {
    set = new Set()
    for (const r of ix.users.get(key) ?? []) for (const s of r.outputs) for (const a of s.alts) set.add(refKey(a))
    ix.madeFrom.set(key, set)
  }
  return set
}

// --- State --------------------------------------------------------------------------------

export interface TreeState {
  root: string
  /** Opened sides, as side keys (`<key`, `>key`). */
  open: ReadonlySet<string>
  /** The recipe chosen for an item ("made from"), when not the default. */
  pick: Readonly<Record<string, string>>
  /** Pages shown on a node's side, by side key (1 when absent). */
  page: Readonly<Record<string, number>>
  showAll: boolean
}

/**
 * The tree's state from the URL; undefined until a start item is picked.
 * Entries without a side mark are an old URL's: they take its direction.
 */
export function stateFrom(s: TreeSearch, showAll: boolean): TreeState | undefined {
  if (!s.item || !ROOT_KINDS.has(keyKind(s.item))) return
  const mark = MARK[s.dir === 'up' ? 'out' : 'in']
  const sided = (k: string) => (isSideKey(k) ? k : mark + k)
  const page = Object.fromEntries(Object.entries(s.page ?? {}).map(([k, n]) => [sided(k), n]))
  return { root: s.item, open: new Set((s.open ?? [s.item]).map(sided)), pick: s.pick ?? {}, page, showAll }
}

/** The URL that opens the tree at an item, one side open. */
export const treeSearchFor = (key: string, side: Side, showAll: boolean): TreeSearch => ({ item: key, open: [sideKey(side, key)], all: showAll || undefined })

/** The URL that opens the tree at a recipe: its first output, with that recipe chosen. */
export function treeSearchForRecipe(r: Recipe, showAll: boolean): TreeSearch | undefined {
  const out = r.outputs.flatMap((s) => s.alts).find((a) => a.kind === 'item' || a.kind === 'fluid')
  if (!out) return
  const key = refKey(out)
  return { item: key, open: [sideKey('in', key)], pick: { [key]: r.id }, recipe: r.id, all: showAll || !r.inScope || undefined }
}

// --- Quantities ----------------------------------------------------------------------------

function quantity(s: Slot, share?: number): string | undefined {
  const parts: string[] = []
  if (s.amount !== undefined) parts.push(`${s.amount} mB`)
  else if (s.count !== undefined && s.count !== 1) parts.push(`×${s.count}`)
  const p = share ?? s.chance
  if (p !== undefined && p < 1) parts.push(`${Math.max(1, Math.round(p * 100))}%`)
  return parts.join(' ') || undefined
}

/**
 * An output's label. Sequenced assembly writes its results' odds as weights
 * (the product 120, each salvage 1 to 8), so a chance over 1 means the
 * outputs share the odds by weight.
 */
function outputLabel(r: Recipe, s: Slot): string | undefined {
  if (!r.outputs.some((o) => (o.chance ?? 0) > 1)) return quantity(s)
  const total = r.outputs.reduce((sum, o) => sum + (o.chance ?? 1), 0)
  return quantity(s, (s.chance ?? 1) / total)
}

const slotHas = (s: Slot, key: string) => s.alts.some((a) => refKey(a) === key)

// --- What each node opens to -----------------------------------------------------------------

/** A use of an item: a recipe that takes it, or a tag it belongs to. */
type Use = { recipe: Recipe; tag?: undefined } | { tag: string; recipe?: undefined }

/** One build's lookups, cached for its duration. */
class Ctx {
  readonly pack: Pack
  readonly state: TreeState
  readonly ix: Index
  private makerCache = new Map<string, Recipe[]>()
  private memberCache = new Map<string, string[]>()
  private useCache = new Map<string, Use[]>()
  private groupCache = new Map<string, { mod: string; recipes: Recipe[] }[] | undefined>()
  private titles = new Map<Recipe, string>()
  constructor(pack: Pack, state: TreeState) {
    this.pack = pack
    this.state = state
    this.ix = getIndex(pack)
  }

  inView = (r: Recipe) => this.state.showAll || r.inScope

  /** Recipes that make a key, in view, best first: the default choice leads. */
  makers(key: string): Recipe[] {
    let list = this.makerCache.get(key)
    if (!list) {
      const ranks = new Map<Recipe, number[]>()
      list = (this.ix.makers.get(key) ?? []).filter(this.inView)
      for (const r of list) ranks.set(r, this.rank(key, r))
      list.sort((a, b) => compareRanks(ranks.get(a)!, ranks.get(b)!) || a.id.localeCompare(b.id))
      this.makerCache.set(key, list)
    }
    return list
  }

  /**
   * How good a default a recipe is for making a key (lower is better):
   * in scope; doesn't take the item itself; isn't un-crafting (iron ingot
   * from its block or nuggets); makes the item as its main, certain output;
   * isn't a faster copy of smelting; comes from the item's own mod; fewer inputs.
   */
  private rank(key: string, r: Recipe): number[] {
    const back = madeFrom(this.ix, key)
    const uncrafts = r.inputs.some((s) =>
      s.alts.some((a) => (isTag(a) ? membersOf(this.pack, refKey(a)).some((m) => back.has(m)) : back.has(refKey(a)))),
    )
    const main = r.outputs[0] && slotHas(r.outputs[0], key) && (r.outputs[0].chance ?? 1) >= 1
    return [
      r.inScope ? 0 : 1,
      r.inputs.some((s) => slotHas(s, key)) ? 1 : 0,
      uncrafts ? 1 : 0,
      main ? 0 : 1,
      ['minecraft:blasting', 'minecraft:smoking', 'minecraft:campfire_cooking'].includes(r.type) ? 1 : 0,
      namespace(r.id) === namespace(keyId(key)) ? 0 : 1,
      r.inputs.length,
    ]
  }

  /** A tag's members, the tag's own mod and Minecraft first (oak planks before a mod's planks). */
  members(tagKey: string): string[] {
    let list = this.memberCache.get(tagKey)
    if (!list) {
      const ns = namespace(keyId(tagKey))
      const rank = (m: string) => {
        const n = namespace(keyId(m))
        return n === ns ? 0 : n === 'minecraft' ? 1 : 2
      }
      list = membersOf(this.pack, tagKey).sort((a, b) => rank(a) - rank(b))
      this.memberCache.set(tagKey, list)
    }
    return list
  }

  /** The recipe used for a key: the one picked in the URL, or the best. */
  picked(key: string): Recipe | undefined {
    const list = this.makers(key)
    const id = this.state.pick[key]
    return (id && list.find((r) => r.id === id)) || list[0]
  }

  /** What uses a key, in view: tags it belongs to (that something uses), then recipes. */
  uses(key: string): Use[] {
    let list = this.useCache.get(key)
    if (!list) {
      const tags: Use[] = isTagKey(key) ? [] : (this.ix.tagsOf.get(key) ?? []).filter((t) => (this.ix.users.get(t) ?? []).some(this.inView)).map((tag) => ({ tag }))
      list = [...tags, ...this.recipesUsing(key).map((recipe) => ({ recipe }))]
      this.useCache.set(key, list)
    }
    return list
  }

  private recipesUsing(key: string): Recipe[] {
    const list = (this.ix.users.get(key) ?? []).filter(this.inView)
    return list.sort((a, b) => Number(b.inScope) - Number(a.inScope) || a.type.localeCompare(b.type) || this.title(a).localeCompare(this.title(b)))
  }

  /**
   * A key's recipe uses by mod, most uses first; undefined when they aren't
   * worth grouping (few uses, or all from one mod).
   */
  groups(key: string): { mod: string; recipes: Recipe[] }[] | undefined {
    if (this.groupCache.has(key)) return this.groupCache.get(key)
    const recipes = this.uses(key).flatMap((u) => (u.recipe ? [u.recipe] : []))
    const byMod = new Map<string, Recipe[]>()
    for (const r of recipes) push(byMod, productMod(r), r)
    const list =
      recipes.length > GROUP_OVER && byMod.size > 1
        ? [...byMod].map(([mod, rs]) => ({ mod, recipes: rs })).sort((a, b) => b.recipes.length - a.recipes.length || a.mod.localeCompare(b.mod))
        : undefined
    this.groupCache.set(key, list)
    return list
  }

  private title(r: Recipe): string {
    let t = this.titles.get(r)
    if (t === undefined) this.titles.set(r, (t = recipeTitle(this.pack, r)))
    return t
  }

  shown(key: string, total: number): number {
    return Math.min(total, PAGE * (this.state.page[key] ?? 1))
  }
}

function compareRanks(a: number[], b: number[]): number {
  for (let i = 0; i < a.length; i++) if (a[i] !== b[i]) return a[i] - b[i]
  return 0
}

interface Child {
  key: string
  label?: string
  /** A recipe that isn't the item's chosen one ("made from"). */
  dim?: boolean
  /** The chosen recipe: opens with its item ("made from"). */
  follow?: boolean
}

const outputChildren = (r: Recipe): Child[] => r.outputs.flatMap((s) => (s.alts[0] ? [{ key: refKey(s.alts[0]), label: outputLabel(r, s) }] : []))

/** A node's children on one side when open, and how many more pages hide. */
function childrenOf(ctx: Ctx, key: string, side: Side): { children: Child[]; hidden: number } {
  const { pack } = ctx
  if (isRecipeKey(key)) {
    const r = pack.recipesById.get(keyId(key))
    if (!r) return { children: [], hidden: 0 }
    return { children: side === 'in' ? inputChildren(r) : outputChildren(r), hidden: 0 }
  }
  let all: Child[]
  if (side === 'in' && isGroupKey(key)) {
    all = []
  } else if (side === 'in' && isTagKey(key)) {
    all = ctx.members(key).map((m) => ({ key: m }))
  } else if (side === 'in') {
    // The chosen recipe leads, so it is always on the first page.
    const chosen = ctx.picked(key)
    const list = ctx.makers(key)
    all = (chosen ? [chosen, ...list.filter((r) => r !== chosen)] : list).map((r) => ({
      key: `recipe:${r.id}`,
      label: outputLabel(r, r.outputs.find((s) => slotHas(s, key))!),
      dim: r !== chosen,
      follow: r === chosen,
    }))
  } else {
    // "Used in": the tags first, then the recipes, gathered by mod when there are many.
    const use = (r: Recipe, item: string): Child => ({ key: `recipe:${r.id}`, label: quantity(r.inputs.find((s) => slotHas(s, item))!) })
    if (isGroupKey(key)) {
      const { mod, parent } = parseGroup(key)
      all = (ctx.groups(parent)?.find((g) => g.mod === mod)?.recipes ?? []).map((r) => use(r, parent))
    } else {
      const uses = ctx.uses(key)
      const groups = ctx.groups(key)
      const tags = uses.flatMap((u) => (u.tag ? [{ key: u.tag }] : []))
      const recipes = groups ? groups.map((g) => ({ key: groupKey(g.mod, key) })) : uses.flatMap((u) => (u.recipe ? [use(u.recipe, key)] : []))
      all = [...tags, ...recipes]
    }
  }
  const n = ctx.shown(sideKey(side, key), all.length)
  return { children: all.slice(0, n), hidden: all.length - n }
}

/** A recipe's inputs, one child per distinct first alternative, quantities merged. */
function inputChildren(r: Recipe): Child[] {
  const byKey = new Map<string, { count: number; rest: string[] }>()
  for (const s of r.inputs) {
    const a = s.alts[0]
    if (!a) continue
    const k = refKey(a)
    const agg = byKey.get(k) ?? { count: 0, rest: [] }
    byKey.set(k, agg)
    const plain = s.amount === undefined && s.chance === undefined
    if (plain) agg.count += s.count ?? 1
    else agg.rest.push(quantity(s) ?? '')
    if (s.alts.length > 1) agg.rest.push(`or ${s.alts.length - 1} more`)
  }
  return [...byKey].map(([key, { count, rest }]) => ({
    key,
    label: [count > 1 ? `×${count}` : '', ...rest].filter(Boolean).join(' + ') || undefined,
  }))
}

// --- The graph ------------------------------------------------------------------------------

/** Why an item or tag has nothing to open on a side. */
export type Leaf = 'raw' | 'outside' | 'unused' | 'empty'

/** One side of a node: how much it opens to, whether it is open, why it is empty. */
export type SideInfo = {
  count: number
  open: boolean
  leaf?: Leaf
  /** Made from, on an item's chosen recipe: it opens with its item, not on its own. */
  fixed?: boolean
}
export type Sides = Partial<Record<Side, SideInfo>>

/** `via`: the side of the node that drew this one (the start item: "in"). */
export type ItemData = { ref: Ref; root: boolean; via: Side; sides: Sides }
export type RecipeData = { recipe: Recipe; via: Side; dim: boolean; parent?: string; sides: Sides }
export type MoreData = { parent: string; side: Side; hidden: number }
/** "Used in": one mod's recipes that take an item; icons are their first few products. */
export type GroupData = { mod: string; count: number; icons: Ref[]; sides: Sides }
export type LoopData = { target: string }

export type GNode =
  | { key: string; kind: 'item'; parent?: string; data: ItemData }
  | { key: string; kind: 'tag'; parent?: string; data: ItemData }
  | { key: string; kind: 'recipe'; parent?: string; data: RecipeData }
  | { key: string; kind: 'modGroup'; parent: string; data: GroupData }
  | { key: string; kind: 'more'; parent: string; data: MoreData }
  | { key: string; kind: 'loop'; parent: string; data: LoopData }
export type NodeKind = GNode['kind']

export interface GEdge {
  id: string
  source: string
  target: string
  label?: string
  dim?: boolean
}

export interface Graph {
  nodes: GNode[]
  edges: GEdge[]
  /** True when MAX_NODES cut the drawing short. */
  truncated: boolean
}

function itemSides(ctx: Ctx, key: string): Sides {
  const { ix } = ctx
  const tag = isTagKey(key)
  const made = tag ? membersOf(ctx.pack, key).length : ctx.makers(key).length
  const used = ctx.uses(key).length
  return {
    in: { count: made, open: false, leaf: made ? undefined : tag ? 'empty' : ix.makers.get(key)?.length ? 'outside' : 'raw' },
    out: {
      count: used,
      open: false,
      leaf: used ? undefined : ix.users.get(key)?.length || ix.tagsOf.get(key)?.some((t) => ix.users.has(t)) ? 'outside' : 'unused',
    },
  }
}

function makeNode(ctx: Ctx, key: string, parent: string | undefined, via: Side): GNode | undefined {
  const { pack, state } = ctx
  if (isRecipeKey(key)) {
    const recipe = pack.recipesById.get(keyId(key))
    if (!recipe) return
    const sides: Sides = { in: { count: inputChildren(recipe).length, open: false }, out: { count: outputChildren(recipe).length, open: false } }
    // `parent` is the item it makes, when drawn as one of that item's recipes (a click picks it).
    return { key, kind: 'recipe', parent, data: { recipe, via, dim: false, parent: via === 'in' ? parent : undefined, sides } }
  }
  if (isGroupKey(key)) {
    const g = parseGroup(key)
    const recipes = ctx.groups(g.parent)?.find((x) => x.mod === g.mod)?.recipes ?? []
    const icons = recipes.flatMap((r) => r.outputs[0]?.alts[0] ?? []).slice(0, 3)
    return { key, kind: 'modGroup', parent: g.parent, data: { mod: g.mod, count: recipes.length, icons, sides: { out: { count: recipes.length, open: false } } } }
  }
  const data: ItemData = { ref: refOf(key), root: key === state.root, via, sides: itemSides(ctx, key) }
  return isTagKey(key) ? { key, kind: 'tag', parent, data } : { key, kind: 'item', parent, data }
}

export function buildGraph(pack: Pack, state: TreeState): Graph {
  const ctx = new Ctx(pack, state)
  const nodes = new Map<string, GNode>()
  const edges = new Map<string, GEdge>()
  /** Links out of each node, for the cycle check. */
  const next = new Map<string, string[]>()
  /** Opened sides drawn, as side keys. */
  const expanded = new Set<string>()
  /** Recipes an item chose while its made-from side is open: they open with it. */
  const followed = new Set<string>()
  /** Recipes drawn only as an item's alternatives (dimmed), and those drawn any other way. */
  const alternatives = new Set<string>()
  const plain = new Set<string>()
  let truncated = false

  const addEdge = (source: string, target: string, label?: string) => {
    const id = `${source}->${target}`
    if (edges.has(id)) return
    edges.set(id, { id, source, target, label })
    push(next, source, target)
  }
  /** Whether `to` can be reached from `from` along the links drawn so far. */
  const reaches = (from: string, to: string) => {
    const seen = new Set([from])
    const stack = [from]
    while (stack.length) {
      const k = stack.pop()!
      if (k === to) return true
      for (const n of next.get(k) ?? []) if (!seen.has(n)) seen.add(n), stack.push(n)
    }
    return false
  }

  const opens = (node: GNode, side: Side): boolean => {
    const info = 'sides' in node.data ? node.data.sides[side] : undefined
    if (!info?.count) return false
    if (node.kind === 'recipe' && side === 'in' && followed.has(node.key)) return true
    return state.open.has(sideKey(side, node.key))
  }

  /** Opens a node's open sides, drawing what each opens to. */
  const expand = (key: string) => {
    const node = nodes.get(key)
    if (!node) return
    for (const side of SIDES) {
      const sk = sideKey(side, key)
      if (expanded.has(sk) || !opens(node, side)) continue
      expanded.add(sk)
      const { children, hidden } = childrenOf(ctx, key, side)
      for (const c of children) {
        if (c.follow) followed.add(c.key)
        let child = nodes.get(c.key)
        if (!child) {
          if (nodes.size >= MAX_NODES) {
            truncated = true
            continue
          }
          child = makeNode(ctx, c.key, key, side)
          if (!child) continue
          nodes.set(c.key, child)
        }
        if (child.kind === 'recipe') (c.dim ? alternatives : plain).add(c.key)
        // Links follow the material: what a node is made from points at it, its uses away from it.
        const [source, target] = side === 'in' ? [c.key, key] : [key, c.key]
        if (!edges.has(`${source}->${target}`) && reaches(target, source)) {
          if (nodes.size >= MAX_NODES) truncated = true
          else {
            const loop = `loop:${sk}>${c.key}`
            nodes.set(loop, { key: loop, kind: 'loop', parent: key, data: { target: c.key } })
            if (side === 'in') addEdge(loop, key, c.label)
            else addEdge(key, loop, c.label)
          }
          // A chosen recipe drawn earlier still opens its inputs, or its fixed arrow would stay shut.
          if (c.follow) expand(c.key)
          continue
        }
        addEdge(source, target, c.label)
        expand(c.key)
      }
      if (hidden > 0 && nodes.size >= MAX_NODES) truncated = true
      else if (hidden > 0) {
        const more = `more:${sk}`
        nodes.set(more, { key: more, kind: 'more', parent: key, data: { parent: key, side, hidden } })
        if (side === 'in') addEdge(more, key)
        else addEdge(key, more)
      }
    }
  }

  const root = makeNode(ctx, state.root, undefined, 'in')
  if (root) {
    nodes.set(state.root, root)
    expand(state.root)
  }
  const dim = new Set<string>()
  for (const n of nodes.values()) {
    if (!('sides' in n.data)) continue
    for (const side of SIDES) {
      const info = n.data.sides[side]
      if (info) n.data.sides[side] = { ...info, open: expanded.has(sideKey(side, n.key)), fixed: n.kind === 'recipe' && side === 'in' && followed.has(n.key) }
    }
    if (n.kind === 'recipe') {
      // A recipe its item didn't choose, opened on neither side, stays dimmed.
      n.data.dim = alternatives.has(n.key) && !plain.has(n.key) && !n.data.sides.in?.open && !n.data.sides.out?.open
      if (n.data.dim) dim.add(n.key)
    }
  }
  const drawn = [...edges.values()].filter((e) => nodes.has(e.source) && nodes.has(e.target))
  for (const e of drawn) e.dim = dim.has(e.source) || dim.has(e.target)
  return { nodes: [...nodes.values()], edges: drawn, truncated }
}

/** Keeps only the opened sides and pages of nodes still drawn, so the URL stays short. */
export function prune(pack: Pack, state: TreeState): { open: string[]; page?: Record<string, number> } {
  const drawn = new Set(buildGraph(pack, state).nodes.map((n) => n.key))
  const page = Object.entries(state.page).filter(([k]) => drawn.has(k.slice(1)))
  return { open: [...state.open].filter((k) => drawn.has(k.slice(1))), page: page.length ? Object.fromEntries(page) : undefined }
}

/** Whether a node's side can be opened or closed by a click (a chosen recipe's inputs open with its item). */
export function canToggle(kind: string | undefined, data: unknown, side: Side): boolean {
  if (kind === 'more' || kind === 'loop') return false
  const info = (data as { sides: Sides }).sides[side]
  return !!info?.count && !info.fixed
}

/**
 * Shift-click on a side: opens it and the whole branch beyond. Made from
 * follows each item's chosen recipe and each tag's first member that can be
 * made; used in opens every use on the first page. Stops at BRANCH's limits.
 */
export function openBranch(pack: Pack, state: TreeState, start: string, side: Side): string[] {
  const ctx = new Ctx(pack, state)
  const limit = BRANCH[side]
  const open = new Set(state.open)
  const seen = new Set<string>()
  const queue: [string, number][] = [[start, 0]]
  while (queue.length && seen.size < limit.nodes) {
    const [key, depth] = queue.shift()!
    const kind = keyKind(key)
    if (seen.has(key) || kind === 'more' || kind === 'loop' || (side === 'in' && isGroupKey(key))) continue
    seen.add(key)
    // Made from: a chosen recipe opens with its item, so only the start needs its side.
    if (!(side === 'in' && isRecipeKey(key) && key !== start)) open.add(sideKey(side, key))
    if (depth >= limit.depth) continue
    let { children } = childrenOf(ctx, key, side)
    if (side === 'in' && isTagKey(key)) children = [children.find((c) => ctx.makers(c.key).length) ?? children[0]].filter(Boolean)
    else if (side === 'in' && !isRecipeKey(key)) children = children.filter((c) => c.follow)
    for (const c of children) queue.push([c.key, depth + 1])
  }
  return [...open]
}

// --- Search -----------------------------------------------------------------------------------

export interface Entry {
  key: string
  ref: Ref
  name: string
  made: number
  used: number
  text: string
}

const entryCache = new WeakMap<Pack, Entry[]>()
/** Everything a recipe makes or takes, for the start-item search. */
export function searchEntries(pack: Pack): Entry[] {
  let list = entryCache.get(pack)
  if (list) return list
  const ix = getIndex(pack)
  const keys = new Set([...ix.makers.keys(), ...ix.users.keys()].filter((k) => ROOT_KINDS.has(keyKind(k))))
  list = [...keys].map((key) => {
    const ref = refOf(key)
    const name = displayName(pack, ref)
    return { key, ref, name, made: ix.makers.get(key)?.length ?? 0, used: ix.users.get(key)?.length ?? 0, text: `${name} ${key}`.toLowerCase() }
  })
  entryCache.set(pack, list)
  return list
}

/** Entries matching every word; names that start with the query first, then the most connected. */
export function findEntries(entries: Entry[], query: string, limit: number): Entry[] {
  const q = query.trim().toLowerCase()
  const words = q.split(/\s+/).filter(Boolean)
  if (!words.length) return []
  const score = (e: Entry) => {
    const n = e.name.toLowerCase().replace(/^#/, '')
    return n === q ? 0 : n.startsWith(q) ? 1 : n.includes(q) ? 2 : 3
  }
  return entries
    .filter((e) => words.every((w) => e.text.includes(w)))
    .map((e) => [score(e), e] as const)
    .sort(([a, x], [b, y]) => a - b || y.made + y.used - (x.made + x.used) || x.name.length - y.name.length)
    .slice(0, limit)
    .map(([, e]) => e)
}
