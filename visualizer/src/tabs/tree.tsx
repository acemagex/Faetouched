// The recipe tree tab (decision 0010): what an item is made from, or what it
// is used in, as a collapsible node web. The view lives in the URL: graph.ts
// turns the search params into nodes and links, layout.ts places them with
// ELK in a worker, and Motion glides each node to its new place.
import { memo, useEffect, useMemo, useRef, useState, type RefObject } from 'react'
import { useNavigate, useSearch } from '@tanstack/react-router'
import {
  Background,
  Controls,
  Handle,
  MarkerType,
  MiniMap,
  Panel,
  Position,
  ReactFlow,
  ReactFlowProvider,
  useReactFlow,
  type Edge,
  type Node,
  type NodeMouseHandler,
  type NodeProps,
  type NodeTypes,
} from '@xyflow/react'
import '@xyflow/react/dist/style.css'
import { animate } from 'motion/react'
import { ChevronLeft, ChevronRight, ChevronsDown, Cog, Info, Maximize, Repeat, Shrink } from 'lucide-react'
import { cn } from '@/lib/utils'
import { displayName, namespace, recipeTitle, refKey, scopeView, usePack, type Pack } from '@/lib/data'
import { useFollowLink } from '@/lib/jump'
import { useRecent } from '@/lib/recent'
import { useTheme } from '@/lib/theme'
import { modKey, recipeKey } from '@/shared/keys'
import {
  buildGraph,
  canToggle,
  MAX_NODES,
  openBranch,
  PAGE,
  prune,
  refOf,
  sideKey,
  SIDES,
  stateFrom,
  type Side,
  type Sides,
  type Graph,
  type GroupData,
  type ItemData,
  type Leaf,
  type LoopData,
  type MoreData,
  type RecipeData,
} from '@/lib/graph'
import { layout, SIZES, type XY } from '@/lib/layout'
import { machineOf } from '@/lib/machines'
import type { TreeSearch } from '@/router'
import { RefIcon } from '@/components/slot'
import { RecipeDetail } from '@/components/recipe-detail'
import { ItemPicker, TreeStart } from '@/tabs/tree-start'
import { ErrorState, Loading } from '@/components/states'
import { Switch } from '@/components/ui/switch'
import { Button } from '@/components/ui/button'

const modName = (pack: Pack, ns: string) => pack.mods[ns]?.name ?? (ns === 'minecraft' ? 'Minecraft' : ns)

// --- Nodes ----------------------------------------------------------------------------------

/** Edges attach at the sides; the handles themselves stay invisible. */
function Handles() {
  return (
    <>
      <Handle type="target" position={Position.Left} isConnectable={false} style={{ opacity: 0 }} />
      <Handle type="source" position={Position.Right} isConnectable={false} style={{ opacity: 0 }} />
    </>
  )
}

/** Nodes re-render only when their data changes, not on every animation frame. */
const sameData = (a: NodeProps, b: NodeProps) => a.data === b.data && a.type === b.type

const LEAF: Record<Leaf, { text: string; className: string; title: string }> = {
  raw: { text: 'raw material', className: 'text-raw', title: 'No recipe makes this: it comes from the world.' },
  outside: { text: 'outside scope', className: 'text-hl', title: 'Recipes exist, but none in scope. "Show everything" lifts the scope.' },
  unused: { text: 'used in nothing', className: 'text-muted-foreground', title: 'No recipe takes this.' },
  empty: { text: 'empty tag', className: 'text-muted-foreground', title: 'This tag has no members.' },
}

const plural = (n: number, word: string) => `${n} ${word}${n === 1 ? '' : 's'}`

const SIDE_NAME: Record<Side, string> = { in: 'Made from', out: 'Used in' }

/**
 * The arrows at a node's edges: made from on the left, used in on the right,
 * each with its count. An open side's arrow stays; a closed one shows on hover.
 */
function SideArrows({ sides }: { sides: Sides }) {
  return SIDES.map((side) => {
    const s = sides[side]
    if (!s?.count) return null
    const Icon = side === 'in' ? ChevronLeft : ChevronRight
    return (
      <button
        key={side}
        data-side={side}
        title={
          s.fixed
            ? `${SIDE_NAME[side]}: opens with the item that chose this recipe`
            : `${SIDE_NAME[side]} (${s.count}): click to ${s.open ? 'close' : 'open'}${s.open ? '' : ', shift-click for the whole branch'}`
        }
        className={cn(
          'absolute top-1/2 z-10 flex h-5 -translate-y-1/2 items-center rounded-full border px-0.5 text-[10px] leading-none tabular-nums shadow-sm transition-opacity',
          side === 'in' ? 'left-0 -translate-x-1/2 pr-1' : 'right-0 translate-x-1/2 flex-row-reverse pl-1',
          s.open ? 'border-primary/60 bg-primary text-primary-foreground' : 'bg-background text-muted-foreground opacity-0 group-hover:opacity-100 hover:text-foreground',
          s.fixed ? 'cursor-default' : 'cursor-pointer',
        )}
      >
        <Icon className="size-3" />
        {s.count}
      </button>
    )
  })
}

/** An item's or tag's two sides in words: "8 recipes · used in 12", or why one is empty. */
function SideText({ sides, tag }: { sides: Sides; tag: boolean }) {
  const parts: { text: string; className?: string }[] = []
  if (sides.in) parts.push(sides.in.leaf ? { text: LEAF[sides.in.leaf].text, className: LEAF[sides.in.leaf].className } : { text: plural(sides.in.count, tag ? 'item' : 'recipe') })
  if (sides.out)
    parts.push(
      sides.out.leaf
        ? { text: sides.out.leaf === 'outside' ? 'uses outside scope' : LEAF[sides.out.leaf].text, className: LEAF[sides.out.leaf].className }
        : { text: `used in ${sides.out.count}` },
    )
  return (
    <div className="truncate text-[11px] text-muted-foreground">
      {parts.map((p, i) => (
        <span key={i} className={p.className}>
          {i > 0 && <span className="text-muted-foreground"> · </span>}
          {p.text}
        </span>
      ))}
    </div>
  )
}

const ItemView = memo(function ItemView({ data, type }: NodeProps<Node<ItemData>>) {
  const pack = usePack()
  const tag = type === 'tag'
  const leaves = SIDES.flatMap((s) => (data.sides[s]?.leaf ? [LEAF[data.sides[s].leaf].title] : []))
  const opens = SIDES.some((s) => data.sides[s]?.count)
  return (
    <div
      data-entry={refKey(data.ref)}
      title={[`${tag ? '#' : ''}${data.ref.id}`, ...leaves].join('\n')}
      className={cn(
        'group relative flex h-full items-center gap-2 rounded-lg border bg-card px-3 text-card-foreground shadow-sm',
        tag && 'border-tag/50',
        data.root && 'ring-2 ring-primary/70',
        opens && 'cursor-pointer hover:bg-muted',
      )}
    >
      <Handles />
      <SideArrows sides={data.sides} />
      <RefIcon r={data.ref} size={32} />
      <div className="min-w-0 flex-1">
        <div className="truncate text-sm leading-tight">{displayName(pack, data.ref)}</div>
        <SideText sides={data.sides} tag={tag} />
      </div>
    </div>
  )
}, sameData)

/** Input icons shown on a "made from" recipe node. */
const INPUT_ICONS = 6

/**
 * A recipe. "Made from" shows the machine and small icons of the inputs, so
 * alternatives can be compared without opening them (the product is the item
 * it points to); "used in" leads with what it makes, the machine as a badge,
 * since that is what a list of uses is read for.
 */
const RecipeView = memo(function RecipeView({ data }: NodeProps<Node<RecipeData>>) {
  const pack = usePack()
  const r = data.recipe
  const m = machineOf(pack, r.type)
  const typeNs = namespace(r.type)
  const byNs = namespace(r.id)
  const where = [m.machineName ?? modName(pack, typeNs), byNs !== typeNs && modName(pack, byNs)].filter(Boolean).join(' · ')
  const out = data.via === 'out' ? r.outputs[0] : undefined
  const product = out?.alts[0]
  const machineIcon = m.machine ? (
    <RefIcon r={m.machine} size={28} />
  ) : (
    <span className="grid size-7 shrink-0 place-items-center rounded-sm bg-muted">
      <Cog className="size-4 text-muted-foreground" />
    </span>
  )
  return (
    <div
      data-entry={recipeKey(r.id)}
      title={`${r.id}\n${m.process} · ${where}${data.dim ? '\nAnother recipe is chosen: click to use this one.' : ''}`}
      className={cn(
        'group relative flex h-full cursor-pointer items-center gap-2 rounded-md border border-dashed bg-muted/40 px-3 hover:bg-muted',
        (data.sides.in?.open || data.sides.out?.open) && 'border-solid',
        data.dim && 'opacity-45 hover:opacity-90',
      )}
    >
      <Handles />
      <SideArrows sides={data.sides} />
      {product ? (
        <span className="relative shrink-0">
          <RefIcon r={product} size={28} />
          {m.machine && <RefIcon r={m.machine} size={14} className="absolute -right-1 -bottom-1 rounded-[2px] bg-background" />}
        </span>
      ) : (
        machineIcon
      )}
      <div className="min-w-0 flex-1">
        <div className="truncate text-sm leading-tight">
          {product ? displayName(pack, product) : m.process}
          {out?.count !== undefined && out.count > 1 && <span className="text-muted-foreground"> ×{out.count}</span>}
          {!product && r.time !== undefined && <span className="text-muted-foreground"> · {r.time / 20}s</span>}
        </div>
        {product ? (
          <div className="truncate text-[11px] text-muted-foreground">
            {m.process} · {where}
          </div>
        ) : (
          <div className="flex h-4 items-center gap-0.5 overflow-hidden">
            {r.inputs.slice(0, INPUT_ICONS).map((s, i) => s.alts[0] && <RefIcon key={i} r={s.alts[0]} size={16} />)}
            {r.inputs.length > INPUT_ICONS && <span className="text-[10px] text-muted-foreground">+{r.inputs.length - INPUT_ICONS}</span>}
            <span className="ml-1 truncate text-[11px] text-muted-foreground">{where}</span>
          </div>
        )}
      </div>
      <button data-info className="shrink-0 rounded p-0.5 text-muted-foreground hover:bg-background hover:text-foreground" title="Recipe details">
        <Info className="size-4" />
      </button>
    </div>
  )
}, sameData)

/** "Used in": one mod's recipes, gathered so a long list of uses reads mod by mod. */
const GroupView = memo(function GroupView({ data }: NodeProps<Node<GroupData>>) {
  const pack = usePack()
  return (
    <div
      data-entry={modKey(data.mod)}
      title={`${data.mod}: ${plural(data.count, 'recipe')} make its items from this`}
      className="group relative flex h-full cursor-pointer items-center gap-2 rounded-lg border border-raw/40 bg-card px-3 text-card-foreground shadow-sm hover:bg-muted"
    >
      <Handles />
      <SideArrows sides={data.sides} />
      <span className="relative h-8 w-11 shrink-0">
        {data.icons.map((r, i) => (
          <span key={i} className="absolute top-1" style={{ left: i * 10 }}>
            <RefIcon r={r} size={22} />
          </span>
        ))}
      </span>
      <div className="min-w-0 flex-1">
        <div className="truncate text-sm leading-tight">{modName(pack, data.mod)}</div>
        <div className="truncate text-[11px] text-muted-foreground">{plural(data.count, 'recipe')}</div>
      </div>
    </div>
  )
}, sameData)

const MoreView = memo(function MoreView({ data }: NodeProps<Node<MoreData>>) {
  return (
    <div
      title={`Click: ${Math.min(PAGE, data.hidden)} more. Shift-click: all ${data.hidden}.`}
      className="flex h-full cursor-pointer items-center justify-center gap-1 rounded-full border border-dashed text-xs text-muted-foreground hover:bg-muted hover:text-foreground"
    >
      <Handles />
      <ChevronsDown className="size-3.5" />
      {data.hidden} more
    </div>
  )
}, sameData)

const LoopView = memo(function LoopView({ data }: NodeProps<Node<LoopData>>) {
  const pack = usePack()
  const recipe = data.target.startsWith('recipe:') ? pack.recipesById.get(data.target.slice('recipe:'.length)) : undefined
  const name = recipe ? `${machineOf(pack, recipe.type).process}: ${recipeTitle(pack, recipe)}` : displayName(pack, refOf(data.target))
  return (
    <div
      title={`Loops back to ${name}, drawn once further along. Click to find it.`}
      className="flex h-full cursor-pointer items-center gap-1.5 rounded-full border border-loop/50 px-3 text-xs text-loop hover:bg-muted"
    >
      <Handles />
      <Repeat className="size-3.5 shrink-0" />
      <span className="truncate">{name}</span>
    </div>
  )
}, sameData)

const nodeTypes: NodeTypes = { item: ItemView, tag: ItemView, recipe: RecipeView, modGroup: GroupView, more: MoreView, loop: LoopView }

const minimapColor = (n: Node) =>
  ({ recipe: 'var(--muted-foreground)', tag: 'var(--tag)', modGroup: 'var(--raw)', loop: 'var(--loop)', more: 'var(--border)' })[n.type ?? ''] ?? 'var(--foreground)'

function toEdges(g: Graph): Edge[] {
  return g.edges.map((e) => ({
    id: e.id,
    source: e.source,
    target: e.target,
    label: e.label,
    markerEnd: { type: MarkerType.ArrowClosed, width: 14, height: 14 },
    style: e.dim ? { opacity: 0.25 } : undefined,
    labelStyle: { fill: 'var(--foreground)', fontSize: 11 },
    labelBgStyle: { fill: 'var(--background)' },
    labelBgPadding: [4, 2] as [number, number],
    labelBgBorderRadius: 4,
    selectable: false,
    focusable: false,
  }))
}

// --- The canvas ---------------------------------------------------------------------------------

/**
 * Lays the graph out and moves the nodes there. On a new start item it fits
 * the view; otherwise the clicked node (the anchor) stays put, the rest glide
 * around it, and new nodes grow out of the node that opened them.
 */
function Flow({ graph, rootKey, anchor, onNodeClick }: { graph: Graph; rootKey: string; anchor: RefObject<string | undefined>; onNodeClick: NodeMouseHandler }) {
  const rf = useReactFlow()
  const mode = useTheme((s) => s.mode)
  const [nodes, setNodes] = useState<Node[]>([])
  const [edges, setEdges] = useState<Edge[]>([])
  const [error, setError] = useState<string>()
  /** The node under the pointer: its links stand out, the rest fade, so one path can be followed through a web. */
  const [hovered, setHovered] = useState<string>()
  /** Where each node is on screen now, mid-glide included. */
  const shown = useRef(new Map<string, XY>())
  const shownRoot = useRef<string>(undefined)
  const wrapper = useRef<HTMLDivElement>(null)

  useEffect(() => {
    let live = true
    let stop: (() => void) | undefined
    layout(graph).then(
      (to) => {
        if (!live) return
        setError(undefined)
        const prev = shown.current
        const fresh = shownRoot.current !== rootKey || prev.size === 0
        shownRoot.current = rootKey
        const a = anchor.current
        const before = a && !fresh ? prev.get(a) : undefined
        const after = a ? to.get(a) : undefined
        if (before && after) {
          const dx = before.x - after.x
          const dy = before.y - after.y
          for (const p of to.values()) {
            p.x += dx
            p.y += dy
          }
        }
        const base: Node[] = graph.nodes.map((n) => ({
          id: n.key,
          type: n.kind,
          data: n.data,
          position: to.get(n.key)!,
          ...SIZES[n.kind],
          measured: SIZES[n.kind],
          draggable: false,
          selectable: false,
          connectable: false,
        }))
        setEdges(toEdges(graph))
        if (fresh) {
          shown.current = to
          setNodes(base)
          requestAnimationFrame(() => void rf.fitView({ padding: 0.15, maxZoom: 1.25 }))
          return
        }
        const parents = new Map(graph.nodes.map((n) => [n.key, n.parent]))
        const origin = (key: string): XY => {
          for (let k: string | undefined = key; k; k = parents.get(k)) {
            const p = prev.get(k)
            if (p) return p
          }
          return to.get(key)!
        }
        const from = new Map(graph.nodes.map((n) => [n.key, origin(n.key)]))
        const frame = (t: number) => {
          const now = new Map<string, XY>()
          setNodes(
            base.map((n) => {
              const f = from.get(n.id)!
              const position = { x: f.x + (n.position.x - f.x) * t, y: f.y + (n.position.y - f.y) * t }
              now.set(n.id, position)
              return { ...n, position, style: prev.has(n.id) ? undefined : { opacity: t } }
            }),
          )
          shown.current = now
        }
        // Afterwards, bring the clicked node and what it opened into view, if any of it is off screen.
        const reveal = () => {
          const keys = [a, ...graph.nodes.filter((n) => !prev.has(n.key)).map((n) => n.key)].filter((k): k is string => !!k && to.has(k))
          const box = wrapper.current?.getBoundingClientRect()
          if (keys.length < 2 || !box) return
          const off = keys.some((k) => {
            const p = to.get(k)!
            const size = SIZES[graph.nodes.find((n) => n.key === k)!.kind]
            const tl = rf.flowToScreenPosition(p)
            const br = rf.flowToScreenPosition({ x: p.x + size.width, y: p.y + size.height })
            return tl.x < box.left || tl.y < box.top || br.x > box.right || br.y > box.bottom
          })
          if (off) void rf.fitView({ nodes: keys.map((id) => ({ id })), padding: 0.15, maxZoom: rf.getZoom(), duration: 350 })
        }
        frame(0)
        const controls = animate(0, 1, { duration: 0.4, ease: 'easeInOut', onUpdate: frame, onComplete: reveal })
        stop = () => controls.stop()
      },
      (e: unknown) => live && setError(String(e)),
    )
    return () => {
      live = false
      stop?.()
    }
  }, [graph, rootKey, anchor, rf])

  /** The graph's node keys: a stable set, unlike `nodes`, which changes on every glide frame. */
  const drawn = useMemo(() => new Set(graph.nodes.map((n) => n.key)), [graph])
  const near = useMemo(() => {
    // A node can leave the graph under the pointer (a "more" node's last page) without a mouseleave.
    if (!hovered || !drawn.has(hovered)) return
    const keys = new Set([hovered])
    for (const e of edges) if (e.source === hovered || e.target === hovered) keys.add(e.source).add(e.target)
    return keys
  }, [hovered, edges, drawn])
  const shownEdges = useMemo(
    () =>
      near
        ? edges.map((e) =>
            e.source === hovered || e.target === hovered
              ? { ...e, zIndex: 1, style: { ...e.style, opacity: 1, stroke: 'var(--primary)', strokeWidth: 2 } }
              : { ...e, style: { ...e.style, opacity: 0.12 }, labelStyle: { ...e.labelStyle, opacity: 0.2 } },
          )
        : edges,
    [edges, near, hovered],
  )
  const shownNodes = useMemo(() => (near ? nodes.map((n) => (near.has(n.id) ? n : { ...n, className: 'opacity-40' })) : nodes), [nodes, near])

  return (
    <ReactFlow
      ref={wrapper}
      nodes={shownNodes}
      edges={shownEdges}
      nodeTypes={nodeTypes}
      onNodeClick={onNodeClick}
      onNodeMouseEnter={(_, n) => setHovered(n.id)}
      onNodeMouseLeave={() => setHovered(undefined)}
      colorMode={mode}
      minZoom={0.05}
      maxZoom={2}
      nodesDraggable={false}
      nodesConnectable={false}
      elementsSelectable={false}
      onlyRenderVisibleElements
    >
      <Background gap={24} size={1} />
      <Controls showInteractive={false} />
      <MiniMap pannable zoomable nodeColor={minimapColor} />
      {error && (
        <Panel position="top-center">
          <ErrorState title="The layout failed" message={error} />
        </Panel>
      )}
      {/* ELK's worker takes a moment to start on the first layout. */}
      {!error && nodes.length === 0 && (
        <Panel position="top-center" className="mt-24">
          <Loading>Laying out the tree…</Loading>
        </Panel>
      )}
    </ReactFlow>
  )
}

// --- The tab -------------------------------------------------------------------------------------------

export function TreeTab() {
  return (
    <ReactFlowProvider>
      <TreeView />
    </ReactFlowProvider>
  )
}

function TreeView() {
  const pack = usePack()
  const search = useSearch({ from: '/tree' }) as TreeSearch
  const navigate = useNavigate({ from: '/tree' })
  const goTo = useNavigate()
  const follow = useFollowLink()
  const rf = useReactFlow()
  const { showAll, scopeEmpty } = scopeView(pack, search.all)
  // Rebuild only when the tree itself changes, not when the detail panel
  // opens: viewKey stands for the fields it lists.
  const viewKey = JSON.stringify([search.item, search.dir, search.open, search.pick, search.page, showAll])
  const state = useMemo(() => stateFrom(search, showAll), [viewKey])
  const graph = useMemo(() => state && buildGraph(pack, state), [pack, state])
  /** The node the last change started from; it stays put while the rest moves. */
  const anchor = useRef<string>(undefined)
  const recipe = search.recipe ? pack.recipesById.get(search.recipe) : undefined

  /**
   * Applies a change. Opened nodes and pages no longer drawn are dropped, so
   * the URL stays short; `tidy` false keeps them (the scope switch only
   * filters, and switching back restores the view).
   */
  const apply = (patch: Partial<TreeSearch>, at?: string, tidy = true) => {
    const next: TreeSearch = { ...search, ...patch }
    const st = tidy && stateFrom(next, scopeView(pack, next.all).showAll)
    // Pruning writes every entry with its side mark, so an old URL's direction is no longer needed.
    if (st) Object.assign(next, prune(pack, st), { dir: undefined })
    anchor.current = at
    navigate({ search: next })
  }
  const showRecipe = (id: string) => navigate({ search: (prev: TreeSearch) => ({ ...prev, recipe: id }) })
  const pickRoot = (key: string) => apply({ item: key, open: [sideKey('in', key)], pick: undefined, page: undefined, recipe: undefined }, key)
  const openChain = (key: string) => apply({ item: key, open: SIDES.map((s) => sideKey(s, key)), pick: undefined, page: undefined, recipe: undefined }, key)
  // Every start item, however it was reached (search, a link, history), joins the start page's recent list.
  const addRecent = useRecent((s) => s.add)
  useEffect(() => {
    if (state) addRecent(state.root)
  }, [state?.root, addRecent])

  /**
   * An arrow opens or closes its side; a click on the node itself opens the
   * side away from what drew it (an input keeps going left, a use right), or
   * its other side when that one has nothing.
   */
  const onNodeClick: NodeMouseHandler = (event, node) => {
    if (!state) return
    const key = node.id
    const target = event.target as HTMLElement
    const arrow = target.closest<HTMLElement>('[data-side]')?.dataset.side as Side | undefined
    if (node.type === 'recipe' && target.closest('[data-info]')) return showRecipe((node.data as RecipeData).recipe.id)
    if (node.type === 'more') {
      const { parent, side, hidden } = node.data as MoreData
      const pk = sideKey(side, parent)
      const now = state.page[pk] ?? 1
      return apply({ page: { ...state.page, [pk]: now + (event.shiftKey ? Math.ceil(hidden / PAGE) : 1) } }, parent)
    }
    if (node.type === 'loop') {
      const target = rf.getNode((node.data as LoopData).target)
      if (target) void rf.setCenter(target.position.x + (target.width ?? 0) / 2, target.position.y + (target.height ?? 0) / 2, { zoom: Math.max(rf.getZoom(), 0.8), duration: 400 })
      return
    }
    let side = arrow
    if (!side && node.type === 'recipe') {
      // A dimmed recipe becomes its item's choice; any other shows its details.
      const d = node.data as RecipeData
      if (d.dim && d.parent) return apply({ pick: { ...state.pick, [d.parent]: d.recipe.id } }, key)
      return showRecipe(d.recipe.id)
    }
    if (!side && node.type === 'modGroup') side = 'out'
    if (!side) {
      const via = (node.data as ItemData).via
      const other: Side = via === 'in' ? 'out' : 'in'
      side = canToggle(node.type, node.data, via) ? via : other
    }
    if (!canToggle(node.type, node.data, side)) return
    if (event.shiftKey && !state.open.has(sideKey(side, key))) return apply({ open: openBranch(pack, state, key, side) }, key)
    const open = new Set(state.open)
    if (!open.delete(sideKey(side, key))) open.add(sideKey(side, key))
    apply({ open: [...open] }, key)
  }

  return (
    <div className="flex h-full flex-col">
      <div className="flex flex-wrap items-center gap-3 border-b px-3 py-1.5 text-sm">
        {state && <ItemPicker onPick={pickRoot} />}
        <label className="flex items-center gap-2">
          <Switch checked={showAll} onCheckedChange={(v) => apply({ all: v }, state?.root, false)} />
          Show everything
        </label>
        {state && (
          <>
            <Button variant="ghost" size="sm" title="Close everything but the start item's made from" onClick={() => apply({ open: [sideKey('in', state.root)], page: undefined }, state.root)}>
              <Shrink /> Collapse
            </Button>
            <Button variant="ghost" size="sm" title="Fit the tree in view" onClick={() => void rf.fitView({ padding: 0.15, maxZoom: 1.25, duration: 300 })}>
              <Maximize /> Fit
            </Button>
          </>
        )}
        <span className="ml-auto text-xs text-muted-foreground">
          {graph && `${plural(graph.nodes.length, 'node')}`}
          {graph?.truncated && <span className="text-hl"> · cut short at {MAX_NODES}: close some branches</span>}
          {scopeEmpty && (showAll ? ' · everything shown: the scope has no recipes yet' : ' · the scope has no recipes yet')}
        </span>
      </div>
      <div className="flex min-h-0 flex-1">
        <div className="relative min-w-0 flex-1">
          {state && graph ? (
            <>
              <Flow graph={graph} rootKey={state.root} anchor={anchor} onNodeClick={onNodeClick} />
              <div className="pointer-events-none absolute bottom-2 left-1/2 -translate-x-1/2 rounded bg-background/80 px-2 py-1 text-[11px] text-muted-foreground">
                Hover a node: ‹ made from, used in › · Click an arrow: open or close that side · Shift-click: the whole branch · Click an item: keep going · Dimmed recipe: click to use it · Right-click: links · ⓘ details
              </div>
            </>
          ) : (
            <TreeStart onPick={pickRoot} onOpenChain={openChain} />
          )}
        </div>
        {recipe && (
          <RecipeDetail
            recipe={recipe}
            onClose={() => navigate({ search: (prev: TreeSearch) => ({ ...prev, recipe: undefined }) })}
            onShowType={() => goTo({ to: '/machines', search: { type: recipe.type, all: showAll || undefined } })}
          >
            <Button variant="outline" size="sm" onClick={() => follow('machines-recipe', recipeKey(recipe.id), showAll)}>
              <Cog /> Open in machines
            </Button>
          </RecipeDetail>
        )}
      </div>
    </div>
  )
}
