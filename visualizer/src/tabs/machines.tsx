// The machines tab: recipe types grouped by mod, a virtualized recipe table
// (TanStack Table 9, sorting only; the text filter runs before the table),
// and the shared detail panel for the selected recipe. Highlight mode
// (`?hl=<key>`, from a right-click menu) lists only the recipes containing an
// item, fluid or tag, with match counts per type and the matching slots outlined.
import { useMemo, useRef, useState } from 'react'
import { useNavigate, useSearch } from '@tanstack/react-router'
import { useVirtualizer } from '@tanstack/react-virtual'
import {
  FlexRender,
  createColumnHelper,
  createSortedRowModel,
  rowSortingFeature,
  sortFn_alphanumeric,
  sortFn_basic,
  tableFeatures,
  useTable,
  type SortingState,
} from '@tanstack/react-table'
import { ArrowDown, ArrowUp, Cog, Highlighter, Network, X } from 'lucide-react'
import { machineOf, machineSummary, type Machine } from '@/lib/machines'
import { cn } from '@/lib/utils'
import { displayName, namespace, recipeTitle, scopeView, type Pack, usePack } from '@/lib/data'
import { getIndex, treeSearchForRecipe } from '@/lib/graph'
import { entryName, useFollowLink } from '@/lib/jump'
import { isRefKey, recipeKey, refOf, typeKey } from '@/shared/keys'
import { onlyViaTag, recipesContaining } from '@/shared/recipe-index'
import type { MachinesSearch } from '@/router'
import type { Recipe, RecipeTypeInfo } from '@/shared/data'
import { Input } from '@/components/ui/input'
import { Switch } from '@/components/ui/switch'
import { Button } from '@/components/ui/button'
import { HighlightContext, RefIcon, SlotChip, type HighlightMark } from '@/components/slot'
import { RecipeDetail } from '@/components/recipe-detail'
import { EmptyState } from '@/components/states'

// --- Shared search-param plumbing --------------------------------------------------

function useMachinesSearch() {
  const search = useSearch({ from: '/machines' }) as MachinesSearch
  const navigate = useNavigate({ from: '/machines' })
  const set = (patch: Partial<MachinesSearch>) => navigate({ search: (prev: MachinesSearch) => ({ ...prev, ...patch }), replace: 'q' in patch })
  return [search, set] as const
}

// --- Highlight mode ------------------------------------------------------------------

interface Highlight {
  key: string
  /** Recipes containing the key, with how (src/shared/recipe-index.ts), in the current scope. */
  matches: Map<Recipe, number>
  /** Matches per recipe type. */
  byType: Map<string, number>
  /** Matches only through a tag the key belongs to. */
  viaTag: number
  /** Matches outside the scope, shown when none are in it. */
  outside: number
  mark: HighlightMark
}

function useHighlight(pack: Pack, key: string | undefined, showAll: boolean): Highlight | undefined {
  return useMemo(() => {
    if (!key) return
    const ix = getIndex(pack)
    const every = recipesContaining(ix, key)
    const matches = new Map([...every].filter(([r]) => showAll || r.inScope))
    const byType = new Map<string, number>()
    let viaTag = 0
    for (const [r, flags] of matches) {
      byType.set(r.type, (byType.get(r.type) ?? 0) + 1)
      if (onlyViaTag(flags)) viaTag++
    }
    return { key, matches, byType, viaTag, outside: every.size - matches.size, mark: { key, tags: new Set(ix.tagsOf.get(key)) } }
  }, [pack, key, showAll])
}

function HighlightBanner({ pack, hl, onClear, onShowAll }: { pack: Pack; hl: Highlight; onClear(): void; onShowAll(): void }) {
  const n = hl.matches.size
  return (
    <div className="flex items-center gap-2 border-b bg-hl/10 px-3 py-1.5 text-sm">
      <Highlighter className="size-4 text-hl" />
      {isRefKey(hl.key) && <RefIcon r={refOf(hl.key)} size={24} />}
      <span>
        Highlighting <span className="font-medium">{entryName(pack, hl.key)}</span>: {n.toLocaleString()} recipe{n === 1 ? '' : 's'} in {hl.byType.size} type{hl.byType.size === 1 ? '' : 's'}
        {hl.viaTag > 0 && <span className="text-muted-foreground"> ({hl.viaTag} through a tag it belongs to, outlined dashed)</span>}
      </span>
      {n === 0 && hl.outside > 0 && (
        <Button variant="outline" size="sm" onClick={onShowAll}>
          None in scope: show all {hl.outside}
        </Button>
      )}
      <Button variant="ghost" size="sm" className="ml-auto" onClick={onClear}>
        <X /> Clear
      </Button>
    </div>
  )
}

// --- Type list -----------------------------------------------------------------------

function TypeList({ pack, showAll, hl }: { pack: Pack; showAll: boolean; hl?: Highlight }) {
  const [search, set] = useMachinesSearch()
  const [filter, setFilter] = useState('')
  const groups = useMemo(() => {
    const f = filter.toLowerCase()
    const byMod = new Map<string, RecipeTypeInfo[]>()
    for (const t of pack.types) {
      const n = showAll ? t.count : t.inScope
      if (!n) continue
      const modName = pack.mods[t.mod]?.name ?? t.mod
      if (f && !t.id.includes(f) && !modName.toLowerCase().includes(f)) continue
      byMod.set(t.mod, [...(byMod.get(t.mod) ?? []), t])
    }
    return [...byMod].sort(([a], [b]) => (pack.mods[a]?.name ?? a).localeCompare(pack.mods[b]?.name ?? b))
  }, [pack, showAll, filter])

  return (
    <aside className="flex w-72 shrink-0 flex-col border-r">
      <div className="border-b p-2">
        <Input placeholder="Filter recipe types…" value={filter} onChange={(e) => setFilter(e.target.value)} />
      </div>
      <div className="min-h-0 flex-1 overflow-y-auto p-1">
        <button
          className={cn('flex w-full rounded px-2 py-1 text-left text-sm hover:bg-muted', !search.type && 'bg-muted font-medium')}
          onClick={() => set({ type: undefined, recipe: undefined })}
        >
          All recipe types
          {hl && <span className="ml-auto text-xs text-hl tabular-nums">{hl.matches.size}</span>}
        </button>
        {groups.map(([mod, types]) => (
          <div key={mod} className="mt-2">
            <div className="px-2 text-xs font-medium tracking-wide text-muted-foreground uppercase">{pack.mods[mod]?.name ?? mod}</div>
            {types.map((t) => (
              <button
                key={t.id}
                data-entry={typeKey(t.id)}
                title={`${t.id}\nserializers: ${t.serializers.join(', ')}\nadapters: ${Object.entries(t.adapters).map(([a, n]) => `${a} ${n}`).join(', ')}`}
                className={cn('flex w-full items-center gap-2 rounded px-2 py-1 text-left text-sm hover:bg-muted', search.type === t.id && 'bg-muted font-medium', hl && !hl.byType.get(t.id) && 'opacity-40')}
                onClick={() => set({ type: t.id, recipe: undefined })}
              >
                <span title={machineSummary(pack, machineOf(pack, t.id))} className="shrink-0">
                  <MachineIcon m={machineOf(pack, t.id)} size={18} />
                </span>
                <span className="truncate">{t.id.slice(t.id.indexOf(':') + 1)}</span>
                {t.adapters.generic && <span className="size-1.5 shrink-0 rounded-full bg-hl" title="read by the generic fallback" />}
                {hl ? (
                  <span className="ml-auto text-xs tabular-nums" title={`${hl.byType.get(t.id) ?? 0} of ${showAll ? t.count : t.inScope} contain it`}>
                    <span className="text-hl">{hl.byType.get(t.id) ?? 0}</span>
                    <span className="text-muted-foreground"> / {showAll ? t.count : t.inScope}</span>
                  </span>
                ) : (
                  <span className="ml-auto text-xs text-muted-foreground tabular-nums">{showAll ? t.count : t.inScope}</span>
                )}
              </button>
            ))}
          </div>
        ))}
      </div>
    </aside>
  )
}

// --- Recipe table ----------------------------------------------------------------------

const features = tableFeatures({
  rowSortingFeature,
  sortedRowModel: createSortedRowModel(),
  sortFns: { alphanumeric: sortFn_alphanumeric, basic: sortFn_basic },
})
const columnHelper = createColumnHelper<typeof features, Recipe>()
const GRID = 'grid grid-cols-[minmax(12rem,2fr)_minmax(8rem,2fr)_minmax(9rem,1.3fr)_minmax(10rem,2fr)_7rem_4rem] items-center gap-3 px-3'

/** A recipe type's machine icon, or a cog when no one machine runs it. */
export function MachineIcon({ m, size }: { m: Machine; size: number }) {
  if (m.machine) return <RefIcon r={m.machine} size={size} />
  return (
    <span className="grid shrink-0 place-items-center rounded-sm bg-muted" style={{ width: size, height: size }}>
      <Cog className="size-3/4 text-muted-foreground" />
    </span>
  )
}

/** The Machine column: the machine, with what it works with ("+ Basin") and others that can run it ("+1"). */
function MachineCell({ pack, type }: { pack: Pack; type: string }) {
  const m = machineOf(pack, type)
  return (
    <span className="flex min-w-0 items-center gap-1.5 text-xs" title={machineSummary(pack, m)}>
      <MachineIcon m={m} size={20} />
      {m.with.map((r) => (
        <span key={r.id} className="-ml-1 flex shrink-0 items-center text-muted-foreground">
          +<RefIcon r={r} size={16} />
        </span>
      ))}
      <span className={cn('truncate', !m.machine && 'text-muted-foreground')}>{m.machineName ?? 'no machine'}</span>
      {m.also.length > 0 && <span className="shrink-0 rounded bg-muted px-1 text-[10px] text-muted-foreground">+{m.also.length}</span>}
    </span>
  )
}

function useColumns(pack: Pack) {
  return useMemo(
    () =>
      columnHelper.columns([
        columnHelper.accessor((r) => recipeTitle(pack, r), {
          id: 'output',
          header: 'Makes',
          sortFn: 'alphanumeric',
          cell: (info) => {
            const r = info.row.original
            return (
              <span className="flex min-w-0 items-center gap-2">
                {r.outputs.slice(0, 3).map((s, i) => <SlotChip key={i} slot={s} />)}
                <span className="truncate">{info.getValue()}</span>
              </span>
            )
          },
        }),
        columnHelper.accessor((r) => r.inputs.length, {
          id: 'inputs',
          header: 'From',
          sortFn: 'basic',
          cell: (info) => (
            <span className="flex gap-1 overflow-hidden">
              {info.row.original.inputs.slice(0, 9).map((s, i) => <SlotChip key={i} slot={s} />)}
            </span>
          ),
        }),
        columnHelper.accessor((r) => machineOf(pack, r.type).machineName ?? '', {
          id: 'machine',
          header: 'Machine',
          sortFn: 'alphanumeric',
          cell: (info) => <MachineCell pack={pack} type={info.row.original.type} />,
        }),
        columnHelper.accessor('id', {
          header: 'Recipe ID',
          sortFn: 'alphanumeric',
          cell: (info) => (
            <span className="block truncate font-mono text-xs text-muted-foreground" title={info.getValue()}>
              {info.getValue()}
            </span>
          ),
        }),
        columnHelper.accessor((r) => namespace(r.id), {
          id: 'mod',
          header: 'Added by',
          sortFn: 'alphanumeric',
          cell: (info) => <span className="block truncate text-xs">{pack.mods[info.getValue()]?.name ?? info.getValue()}</span>,
        }),
        columnHelper.accessor((r) => r.time ?? -1, {
          id: 'time',
          header: 'Time',
          sortFn: 'basic',
          cell: (info) => <span className="text-xs tabular-nums">{info.getValue() >= 0 ? `${info.getValue() / 20}s` : ''}</span>,
        }),
      ]),
    [pack],
  )
}

/** Lower-cased text a filter matches against: ID, type and every name. */
const searchText = new WeakMap<Recipe, string>()
function textOf(pack: Pack, r: Recipe): string {
  let t = searchText.get(r)
  if (t === undefined) {
    const names = [...r.inputs, ...r.outputs].flatMap((s) => s.alts.map((a) => `${a.id} ${displayName(pack, a)}`))
    t = `${r.id} ${r.type} ${names.join(' ')}`.toLowerCase()
    searchText.set(r, t)
  }
  return t
}

function RecipeTable({ pack, showAll, hl }: { pack: Pack; showAll: boolean; hl?: Highlight }) {
  const [search, set] = useMachinesSearch()
  const [sorting, setSorting] = useState<SortingState>([])
  const columns = useColumns(pack)
  const data = useMemo(() => {
    const base = search.type ? (pack.recipesByType.get(search.type) ?? []) : pack.recipes
    const words = (search.q ?? '').toLowerCase().split(/\s+/).filter(Boolean)
    return base.filter((r) => (showAll || r.inScope) && (!hl || hl.matches.has(r)) && words.every((w) => textOf(pack, r).includes(w)))
  }, [pack, search.type, search.q, showAll, hl])

  const table = useTable({ features, columns, data, state: { sorting }, onSortingChange: setSorting })
  const rows = table.getRowModel().rows
  const scrollRef = useRef<HTMLDivElement>(null)
  const virtualizer = useVirtualizer({ count: rows.length, getScrollElement: () => scrollRef.current, estimateSize: () => 40, overscan: 12 })

  return (
    <section className="flex min-w-0 flex-1 flex-col overflow-hidden">
      <div className="flex items-center gap-3 border-b p-2">
        <Input data-search className="max-w-md" placeholder="Search recipes by item, fluid, tag or ID…" value={search.q ?? ''} onChange={(e) => set({ q: e.target.value || undefined })} />
        <span className="shrink-0 text-sm whitespace-nowrap text-muted-foreground tabular-nums">{rows.length.toLocaleString()} recipes</span>
      </div>
      <div className={cn(GRID, 'border-b py-2 text-xs font-medium text-muted-foreground')}>
        {table.getHeaderGroups()[0].headers.map((h) => (
          <button key={h.id} className="flex items-center gap-1 text-left hover:text-foreground" onClick={h.column.getToggleSortingHandler()}>
            <FlexRender header={h} />
            {h.column.getIsSorted() === 'asc' && <ArrowUp className="size-3" />}
            {h.column.getIsSorted() === 'desc' && <ArrowDown className="size-3" />}
          </button>
        ))}
      </div>
      <div ref={scrollRef} className="min-h-0 flex-1 overflow-y-auto">
        {rows.length === 0 && (
          <EmptyState
            title="No recipes"
            action={
              !showAll && (
                <Button variant="outline" size="sm" onClick={() => set({ all: true })}>
                  Show everything
                </Button>
              )
            }
          >
            {search.q ? `Nothing ${search.type ? `in ${search.type} ` : ''}matches "${search.q}"${showAll ? '' : ' in scope'}.` : `No recipe of this type is in scope.`}
          </EmptyState>
        )}
        <div style={{ height: virtualizer.getTotalSize(), position: 'relative' }}>
          {virtualizer.getVirtualItems().map((v) => {
            const row = rows[v.index]
            return (
              <div
                key={row.id}
                data-entry={recipeKey(row.original.id)}
                className={cn(GRID, 'absolute inset-x-0 cursor-pointer border-b border-border/50 text-sm hover:bg-muted/60', search.recipe === row.original.id && 'bg-muted')}
                style={{ height: v.size, transform: `translateY(${v.start}px)` }}
                onClick={() => set({ recipe: row.original.id })}
              >
                {row.getAllCells().map((cell) => (
                  <div key={cell.id} className="min-w-0">
                    <FlexRender cell={cell} />
                  </div>
                ))}
              </div>
            )
          })}
        </div>
      </div>
    </section>
  )
}

// --- The tab ------------------------------------------------------------------------------

export function MachinesTab() {
  const pack = usePack()
  const [search, set] = useMachinesSearch()
  const follow = useFollowLink()
  const { showAll, scopeEmpty } = scopeView(pack, search.all)
  const hl = useHighlight(pack, search.hl, showAll)
  const recipe = search.recipe ? pack.recipesById.get(search.recipe) : undefined
  const treeSearch = recipe && treeSearchForRecipe(recipe, showAll)
  return (
    <div className="flex h-full flex-col">
      <div className="flex items-center gap-3 border-b px-3 py-1.5 text-sm">
        <label className="flex items-center gap-2">
          <Switch checked={showAll} onCheckedChange={(v) => set({ all: v })} />
          Show everything
        </label>
        <span className="text-muted-foreground">
          {scopeEmpty
            ? 'The scope has no recipes yet (scope.json5 has no roots and no faetouched: recipes), so everything is shown.'
            : `${pack.meta.counts.inScope.toLocaleString()} of ${pack.meta.counts.recipes.toLocaleString()} recipes in scope.`}
        </span>
      </div>
      {hl && <HighlightBanner pack={pack} hl={hl} onClear={() => set({ hl: undefined })} onShowAll={() => set({ all: true })} />}
      <HighlightContext.Provider value={hl?.mark}>
        <div className="flex min-h-0 flex-1">
          <TypeList pack={pack} showAll={showAll} hl={hl} />
          <RecipeTable pack={pack} showAll={showAll} hl={hl} />
          {recipe && (
            <RecipeDetail recipe={recipe} onClose={() => set({ recipe: undefined })} onShowType={() => set({ type: recipe.type })}>
              <Button
                variant="outline"
                size="sm"
                disabled={!treeSearch}
                title={treeSearch ? 'Open the recipe tree at this recipe' : 'This recipe has no item or fluid output'}
                onClick={() => follow('tree-recipe', recipeKey(recipe.id), showAll)}
              >
                <Network /> Show in recipe tree
              </Button>
            </RecipeDetail>
          )}
        </div>
      </HighlightContext.Provider>
    </div>
  )
}
