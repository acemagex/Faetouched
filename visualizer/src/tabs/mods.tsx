// The mods tab (decision 0010, "Mods"): every mod, split into content mods
// (they register blocks or items) and functional ones, the split data-driven
// (scripts/build-data.ts; the exceptions in scope.json5, mods.variants). A mod
// opens to its Mod concept's description, version and test-pack tier, the
// recipe types it adds, and a virtualized grid of its blocks and items,
// scoped by default. Every row and tile is an entry: right-click (or click a
// tile) for its links.
import { useEffect, useLayoutEffect, useMemo, useRef, useState } from 'react'
import { useNavigate, useSearch } from '@tanstack/react-router'
import { useVirtualizer } from '@tanstack/react-virtual'
import { ChevronRight, ExternalLink } from 'lucide-react'
import { cn } from '@/lib/utils'
import { displayName, loadModEntries, prettyId, scopeView, type Pack, usePack } from '@/lib/data'
import { useFollowLink } from '@/lib/jump'
import { keyId, modKey, typeKey } from '@/shared/keys'
import type { ModEntry, ModInfo } from '@/shared/data'
import type { ModsSearch } from '@/router'
import { Input } from '@/components/ui/input'
import { Switch } from '@/components/ui/switch'
import { Button } from '@/components/ui/button'
import { Badge } from '@/components/ui/badge'
import { RefIcon } from '@/components/slot'
import { EmptyState, Loading } from '@/components/states'
import { EntryHeader } from '@/components/entry-header'

/** Where the concepts are read: the repository on GitHub (the author is signed in), as last pushed. */
const CONCEPT_URL = 'https://github.com/acemagex/Faetouched/blob/main/knowledge/mods/'

function useModsSearch() {
  const search = useSearch({ from: '/mods' }) as ModsSearch
  const navigate = useNavigate({ from: '/mods' })
  const set = (patch: Partial<ModsSearch>) => navigate({ search: (prev: ModsSearch) => ({ ...prev, ...patch }), replace: 'q' in patch || 'iq' in patch })
  return [search, set] as const
}

/** Opens the entry menu at the pointer, as a right-click would. */
function openMenu(e: React.MouseEvent) {
  e.currentTarget.dispatchEvent(new MouseEvent('contextmenu', { bubbles: true, cancelable: true, clientX: e.clientX, clientY: e.clientY }))
}

const TIER_CLASS: Record<string, string> = {
  light: 'bg-raw/15 text-raw',
  test: 'bg-fluid/15 text-fluid',
  full: 'bg-muted text-muted-foreground',
}

function TierBadge({ tier }: { tier?: string }) {
  if (!tier) return null
  return (
    <span className={cn('rounded px-1 text-[10px] font-medium', TIER_CLASS[tier] ?? TIER_CLASS.full)} title={`Test pack tier: ${tier} (knowledge/playbooks/test-pack.md)`}>
      {tier}
    </span>
  )
}

/** Blocks and items shown for a mod: in scope, or all of them. */
const shownCount = (m: ModInfo, showAll: boolean) => (showAll ? m.items + m.blocks : m.inScope)

// --- Mod list ------------------------------------------------------------------------------

/** The pack's own content and Minecraft first, then by name. */
const FIRST = ['faetouched', 'minecraft']
const byListOrder = (a: ModInfo, b: ModInfo) => {
  const fa = FIRST.indexOf(a.id)
  const fb = FIRST.indexOf(b.id)
  if (fa !== fb) return (fa < 0 ? 99 : fa) - (fb < 0 ? 99 : fb)
  return a.name.localeCompare(b.name)
}

function useModGroups(pack: Pack, filter: string) {
  return useMemo(() => {
    const words = filter.toLowerCase().split(/\s+/).filter(Boolean)
    const listed = Object.values(pack.mods)
      .filter((m) => m.ids[0] === m.id)
      .filter((m) => {
        const text = `${m.name} ${m.ids.join(' ')} ${m.concept?.description ?? ''} ${m.concept?.tags.join(' ') ?? ''}`.toLowerCase()
        return words.every((w) => text.includes(w))
      })
      .sort(byListOrder)
    const functional = new Map<string, ModInfo[]>()
    for (const m of listed.filter((m) => m.enabled && m.kind !== 'content')) {
      const tag = m.concept?.tags[0] ?? 'no concept'
      functional.set(tag, [...(functional.get(tag) ?? []), m])
    }
    return {
      content: listed.filter((m) => m.enabled && m.kind === 'content'),
      functional: [...functional].sort(([a], [b]) => a.localeCompare(b)),
      disabled: listed.filter((m) => !m.enabled),
    }
  }, [pack, filter])
}

function ModRow({ m, showAll, count }: { m: ModInfo; showAll: boolean; count: boolean }) {
  const [search, set] = useModsSearch()
  const n = shownCount(m, showAll)
  return (
    <button
      data-entry={modKey(m.id)}
      title={m.concept?.description}
      className={cn('flex w-full items-center gap-2 rounded px-2 py-1 text-left text-sm hover:bg-muted', search.mod === m.id && 'bg-muted font-medium', !m.enabled && 'opacity-60')}
      onClick={() => set({ mod: m.id, iq: undefined, hl: undefined })}
    >
      <span className="truncate">{m.name}</span>
      {m.kind === 'variants' && <span className="shrink-0 text-[10px] text-hl">variants</span>}
      <TierBadge tier={m.concept?.testpack} />
      {count && <span className={cn('ml-auto shrink-0 text-xs tabular-nums', n ? 'text-muted-foreground' : 'text-muted-foreground/40')}>{n.toLocaleString()}</span>}
    </button>
  )
}

function Heading({ children }: { children: React.ReactNode }) {
  return <div className="mt-3 px-2 text-xs font-medium tracking-wide text-muted-foreground uppercase">{children}</div>
}

function ModList({ pack, showAll }: { pack: Pack; showAll: boolean }) {
  const [search, set] = useModsSearch()
  const groups = useModGroups(pack, search.q ?? '')
  const [disabledOpen, setDisabledOpen] = useState(false)
  const functionalCount = groups.functional.reduce((n, [, ms]) => n + ms.length, 0)
  return (
    <aside className="flex w-80 shrink-0 flex-col border-r">
      <div className="border-b p-2">
        <Input data-search placeholder="Filter mods by name, ID, description or tag…" value={search.q ?? ''} onChange={(e) => set({ q: e.target.value || undefined })} />
      </div>
      <div className="min-h-0 flex-1 overflow-y-auto p-1 pb-4">
        <Heading>
          <span className="flex items-baseline">
            Content ({groups.content.length})<span className="ml-auto font-normal normal-case">{showAll ? 'blocks and items' : 'in scope'}</span>
          </span>
        </Heading>
        {groups.content.map((m) => (
          <ModRow key={m.id} m={m} showAll={showAll} count />
        ))}
        <Heading>Functional ({functionalCount})</Heading>
        {groups.functional.map(([tag, ms]) => (
          <div key={tag}>
            <div className="mt-1.5 px-2 text-[11px] text-muted-foreground">{tag}</div>
            {ms.map((m) => (
              <ModRow key={m.id} m={m} showAll={showAll} count={m.kind === 'variants'} />
            ))}
          </div>
        ))}
        {groups.disabled.length > 0 && (
          <>
            <button className="mt-3 flex items-center gap-1 px-2 text-xs font-medium tracking-wide text-muted-foreground uppercase hover:text-foreground" onClick={() => setDisabledOpen(!disabledOpen)}>
              <ChevronRight className={cn('size-3 transition-transform', disabledOpen && 'rotate-90')} />
              Disabled ({groups.disabled.length})
            </button>
            {disabledOpen && groups.disabled.map((m) => <ModRow key={m.id} m={m} showAll={showAll} count={false} />)}
          </>
        )}
      </div>
    </aside>
  )
}

// --- The open mod ----------------------------------------------------------------------------

function ModHeader({ pack, m, showAll }: { pack: Pack; m: ModInfo; showAll: boolean }) {
  const follow = useFollowLink()
  const types = pack.types.filter((t) => m.ids.includes(t.mod))
  const recipes = pack.links[modKey(m.id)]?.recipes
  const kind = !m.enabled ? 'Disabled: not in the game' : { content: 'Content mod', functional: 'Functional mod', variants: "Registers other mods' variants" }[m.kind]
  return (
    <div className="border-b">
      <EntryHeader
        entry={modKey(m.id)}
        title={m.name}
        id={m.ids.join(', ')}
        className="border-b-0 pb-0"
        after={
          <>
            {m.version && <span className="text-sm text-muted-foreground">{m.version}</span>}
            <TierBadge tier={m.concept?.testpack} />
            {m.concept && m.concept.status !== 'stable' && <Badge variant="outline">{m.concept.status}</Badge>}
            {!m.enabled && <Badge variant="destructive">disabled</Badge>}
          </>
        }
      >
        {kind}
      </EntryHeader>
      <div className="px-4 pb-4">
        {m.concept ? (
          <p className="mt-2 max-w-3xl text-sm">{m.concept.description}</p>
        ) : (
          <p className="mt-2 text-sm text-muted-foreground">{m.id === 'faetouched' ? "The pack's own blocks and items (KubeJS startup scripts)." : 'No Mod concept.'}</p>
        )}
        <div className="mt-2 flex flex-wrap items-center gap-x-4 gap-y-1 text-xs text-muted-foreground">
          {m.concept && (
            <a className="inline-flex items-center gap-1 text-foreground underline-offset-2 hover:underline" href={CONCEPT_URL + m.concept.file} target="_blank" rel="noreferrer">
              knowledge/mods/{m.concept.file} <ExternalLink className="size-3" />
            </a>
          )}
          {m.concept && m.concept.tags.length > 0 && <span>{m.concept.tags.join(', ')}</span>}
          {recipes && (
            <span>
              {(showAll ? recipes[0] : recipes[1]).toLocaleString()} recipe{(showAll ? recipes[0] : recipes[1]) === 1 ? '' : 's'} in its namespace{!showAll && ` (${recipes[0].toLocaleString()} with everything)`}
            </span>
          )}
        </div>
        {types.length > 0 && (
          <div className="mt-2 flex flex-wrap items-center gap-1">
            <span className="mr-1 text-xs text-muted-foreground">Recipe types:</span>
            {types.map((t) => (
              <Badge key={t.id} data-entry={typeKey(t.id)} variant="secondary" className="cursor-pointer" title={`${t.count} recipes; open in machines`} onClick={() => follow('machines-type', typeKey(t.id), showAll || !t.inScope)}>
                {t.id.slice(t.id.indexOf(':') + 1)}
              </Badge>
            ))}
          </div>
        )}
      </div>
    </div>
  )
}

const TILE_W = 112
const TILE_H = 88

function ModGrid({ pack, m, showAll }: { pack: Pack; m: ModInfo; showAll: boolean }) {
  const [search, set] = useModsSearch()
  const [entries, setEntries] = useState<ModEntry[]>()
  useEffect(() => {
    let live = true
    setEntries(undefined)
    loadModEntries(pack, m.id).then((list) => live && setEntries(list))
    return () => void (live = false)
  }, [pack, m.id])

  // By ID: "Open its mod" on block:<id> outlines the item tile when the block has an item.
  const hlId = search.hl ? keyId(search.hl) : undefined
  const shown = useMemo(() => {
    const words = (search.iq ?? '').toLowerCase().split(/\s+/).filter(Boolean)
    return (entries ?? []).filter((e) => {
      if (!showAll && !e.inScope && e.id !== hlId) return false
      const text = `${e.id} ${e.name ?? prettyId(e.id)}`.toLowerCase()
      return words.every((w) => text.includes(w))
    })
  }, [entries, showAll, search.iq, hlId])

  const scrollRef = useRef<HTMLDivElement>(null)
  const [width, setWidth] = useState(0)
  useLayoutEffect(() => {
    const el = scrollRef.current
    if (!el) return
    const ro = new ResizeObserver(() => setWidth(el.clientWidth))
    ro.observe(el)
    return () => ro.disconnect()
  }, [])
  const cols = Math.max(1, Math.floor((width - 16) / TILE_W))
  const rows = Math.ceil(shown.length / cols)
  const virtualizer = useVirtualizer({ count: rows, getScrollElement: () => scrollRef.current, estimateSize: () => TILE_H, overscan: 6 })

  // "Open its mod" from an item: scroll its tile into view.
  const hlIndex = hlId ? shown.findIndex((e) => e.id === hlId) : -1
  useEffect(() => {
    if (hlIndex >= 0 && width) virtualizer.scrollToIndex(Math.floor(hlIndex / cols), { align: 'center' })
  }, [hlIndex, cols, width, virtualizer])

  const total = entries?.length ?? m.items + m.blocks
  return (
    <section className="flex min-h-0 flex-1 flex-col">
      <div className="flex items-center gap-3 border-b p-2">
        <Input className="max-w-md" placeholder="Filter blocks and items…" value={search.iq ?? ''} onChange={(e) => set({ iq: e.target.value || undefined })} />
        <span className="text-sm text-muted-foreground tabular-nums">
          {entries ? `${shown.length.toLocaleString()} of ${total.toLocaleString()}` : <Loading className="text-xs">Loading its blocks and items…</Loading>}
          {m.blocks > 0 && ` (${m.blocks} without an item)`}
        </span>
      </div>
      {entries && shown.length === 0 && !showAll && !search.iq && (
        <EmptyState
          className="h-auto"
          title="Nothing in scope"
          action={
            <Button variant="outline" size="sm" onClick={() => set({ all: true })}>
              Show all {total.toLocaleString()}
            </Button>
          }
        >
          Nothing from {m.name} is in an in-scope recipe.
        </EmptyState>
      )}
      {entries && shown.length === 0 && search.iq && <EmptyState className="h-auto" title="No match" compact={false}>Nothing in {m.name} matches "{search.iq}".</EmptyState>}
      <div ref={scrollRef} className="min-h-0 flex-1 overflow-y-auto px-2">
        <div style={{ height: virtualizer.getTotalSize(), position: 'relative' }}>
          {virtualizer.getVirtualItems().map((v) => (
            <div key={v.key} className="absolute inset-x-0 flex" style={{ height: v.size, transform: `translateY(${v.start}px)` }}>
              {shown.slice(v.index * cols, v.index * cols + cols).map((e) => (
                <Tile key={e.id + e.kind} pack={pack} e={e} lit={e.id === hlId} />
              ))}
            </div>
          ))}
        </div>
      </div>
    </section>
  )
}

function Tile({ pack, e, lit }: { pack: Pack; e: ModEntry; lit: boolean }) {
  const r = { kind: e.kind, id: e.id }
  return (
    <div
      data-entry={`${e.kind}:${e.id}`}
      title={e.id}
      className={cn('m-1 flex cursor-pointer flex-col items-center gap-1 rounded-md p-1.5 text-center hover:bg-muted', lit && 'bg-hl/10 outline-2 outline-hl', !e.inScope && 'opacity-70')}
      style={{ width: TILE_W - 8, height: TILE_H - 8 }}
      onClick={openMenu}
    >
      <RefIcon r={r} size={32} />
      <span className="line-clamp-2 text-[11px] leading-tight">{displayName(pack, r)}</span>
      {e.kind === 'block' && <span className="-mt-0.5 text-[9px] text-muted-foreground">block only</span>}
    </div>
  )
}

function ModPanel({ pack, m, showAll }: { pack: Pack; m: ModInfo; showAll: boolean }) {
  return (
    <div className="flex min-w-0 flex-1 flex-col">
      <ModHeader pack={pack} m={m} showAll={showAll} />
      {!m.enabled ? (
        <div className="p-4 text-sm text-muted-foreground">Disabled: not in the game, so its blocks and items are not in the dumps.</div>
      ) : m.kind === 'functional' ? (
        <div className="p-4 text-sm text-muted-foreground">A functional mod: it registers no blocks or items.</div>
      ) : (
        <ModGrid pack={pack} m={m} showAll={showAll} />
      )}
    </div>
  )
}

// --- The tab ------------------------------------------------------------------------------------

export function ModsTab() {
  const pack = usePack()
  const [search, set] = useModsSearch()
  const { showAll } = scopeView(pack, search.all)
  const open = search.mod ? pack.mods[search.mod] : undefined
  const listed = Object.values(pack.mods).filter((m) => m.ids[0] === m.id && m.enabled)
  return (
    <div className="flex h-full flex-col">
      <div className="flex items-center gap-3 border-b px-3 py-1.5 text-sm">
        <label className="flex items-center gap-2">
          <Switch checked={showAll} onCheckedChange={(v) => set({ all: v })} />
          Show everything
        </label>
        <span className="text-muted-foreground">
          {listed.filter((m) => m.kind === 'content').length} content and {listed.filter((m) => m.kind !== 'content').length} functional mods enabled.{' '}
          {showAll ? 'Every block and item is shown.' : 'Blocks and items in an in-scope recipe are shown.'}
        </span>
      </div>
      <div className="flex min-h-0 flex-1">
        <ModList pack={pack} showAll={showAll} />
        {open ? (
          <ModPanel key={open.id} pack={pack} m={open} showAll={showAll} />
        ) : (
          <div className="flex-1">
            <EmptyState title="Pick a mod">Its Mod concept, the recipe types it adds, and its blocks and items. Content mods are listed first, the pack's own and Minecraft at the top.</EmptyState>
          </div>
        )}
      </div>
    </div>
  )
}
