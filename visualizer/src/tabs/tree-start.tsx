// The recipe tree's start: the item search, and the page shown before a
// start item is picked (B-023): the goal items from scope.json5, the recently
// opened start items, and the pack's own items grouped by chain, read from
// their recipes' explicit faetouched: IDs (`faetouched:metals/tin/...`).
import { useMemo, useState } from 'react'
import { Network, Search } from 'lucide-react'
import { cn } from '@/lib/utils'
import { displayName, namespace, prettyId, refKey, usePack, type Pack } from '@/lib/data'
import { findEntries, refOf, searchEntries, type Entry } from '@/lib/graph'
import { useRecent } from '@/lib/recent'
import { RefIcon } from '@/components/slot'
import { EmptyState } from '@/components/states'
import { Input } from '@/components/ui/input'
import { Button } from '@/components/ui/button'

// --- The search --------------------------------------------------------------------------------

export function ItemPicker({ onPick, large }: { onPick(key: string): void; large?: boolean }) {
  const pack = usePack()
  const entries = useMemo(() => searchEntries(pack), [pack])
  const [q, setQ] = useState('')
  const [open, setOpen] = useState(false)
  const [active, setActive] = useState(0)
  const results = useMemo(() => findEntries(entries, q, 40), [entries, q])
  const choose = (e: Entry | undefined) => {
    if (!e) return
    onPick(e.key)
    setQ('')
    setOpen(false)
  }
  return (
    <div className={cn('relative', large ? 'w-full' : 'w-96')}>
      <Search className={cn('pointer-events-none absolute left-2.5 text-muted-foreground', large ? 'top-3 size-5' : 'top-2 size-4')} />
      <Input
        data-search
        autoFocus={large}
        className={cn(large ? 'h-11 pl-9 text-base' : 'pl-8')}
        placeholder="Find an item, fluid or tag…"
        value={q}
        onChange={(e) => {
          setQ(e.target.value)
          setActive(0)
          setOpen(true)
        }}
        onFocus={() => setOpen(true)}
        onBlur={() => setOpen(false)}
        onKeyDown={(e) => {
          if (e.key === 'ArrowDown') setActive((i) => Math.min(i + 1, results.length - 1))
          else if (e.key === 'ArrowUp') setActive((i) => Math.max(i - 1, 0))
          else if (e.key === 'Enter') choose(results[active])
          else if (e.key === 'Escape') setOpen(false)
          else return
          e.preventDefault()
        }}
      />
      {open && results.length > 0 && (
        <ul className="absolute z-20 mt-1 max-h-[28rem] w-full overflow-y-auto rounded-md border bg-popover p-1 shadow-lg">
          {results.map((e, i) => (
            <li key={e.key}>
              <button
                className={cn('flex w-full items-center gap-2 rounded px-2 py-1 text-left text-sm', i === active && 'bg-muted')}
                onMouseEnter={() => setActive(i)}
                // mousedown, not click: the input's blur would close the list first.
                onMouseDown={(ev) => {
                  ev.preventDefault()
                  choose(e)
                }}
              >
                <RefIcon r={e.ref} size={24} />
                <span className="min-w-0 flex-1">
                  <span className="block truncate">{e.name}</span>
                  <span className="block truncate font-mono text-[10px] text-muted-foreground">{e.key}</span>
                </span>
                <span className="shrink-0 text-[11px] text-muted-foreground tabular-nums" title="recipes that make it · recipes that take it">
                  {e.made} · {e.used}
                </span>
              </button>
            </li>
          ))}
        </ul>
      )}
    </div>
  )
}

// --- The pack's chains ---------------------------------------------------------------------------

interface Chain {
  name: string
  /** Its items and fluids, ore first, then raw, crushed, dust, ingot, nugget, sheet, block, then the rest. */
  items: string[]
  /** The item "Open chain" starts from: its own ingot, else its most used item. */
  start: string
}

/** Where an item sits in a chain, by its ID: ore, raw, crushed, dust, ingot, nugget, sheet, block. */
const STEPS = [/_ore$/, /^raw_|_raw$/, /^crushed_/, /_dust$/, /_ingot$/, /_nugget$/, /_sheet$|_plate$/, /_block$/]
const stepOf = (key: string) => {
  const id = key.slice(key.lastIndexOf(':') + 1)
  const i = STEPS.findIndex((re) => re.test(id))
  return i < 0 ? STEPS.length : i
}

/**
 * The pack's own items, grouped as its recipe IDs are: `faetouched:<section>/<chain>/<recipe>`
 * gives a chain per folder (Metals: Tin, Lead, ...); IDs with fewer folders go under "Other".
 */
export function packChains(pack: Pack): { section: string; chains: Chain[] }[] {
  const sections = new Map<string, Map<string, Map<string, number>>>()
  for (const r of pack.recipes) {
    if (namespace(r.id) !== 'faetouched') continue
    const path = r.id.slice(r.id.indexOf(':') + 1).split('/')
    const [section, chain] = path.length >= 3 ? [path[0], path[1]] : ['other', path.length === 2 ? path[0] : 'other']
    const chains = sections.get(section) ?? new Map<string, Map<string, number>>()
    sections.set(section, chains)
    const items = chains.get(chain) ?? new Map<string, number>()
    chains.set(chain, items)
    for (const s of [...r.inputs, ...r.outputs])
      for (const a of s.alts) if ((a.kind === 'item' || a.kind === 'fluid') && namespace(a.id) === 'faetouched') items.set(refKey(a), (items.get(refKey(a)) ?? 0) + 1)
  }
  return [...sections]
    .sort(([a], [b]) => (a === 'other' ? 1 : b === 'other' ? -1 : a.localeCompare(b)))
    .map(([section, chains]) => ({
      section: prettyId(section),
      chains: [...chains]
        .filter(([, items]) => items.size)
        .map(([chain, items]) => {
          const keys = [...items.keys()].sort((a, b) => stepOf(a) - stepOf(b) || a.localeCompare(b))
          // Its own ingot (an alloy's inputs are ingots too), else any ingot, else its most used item.
          const start = keys.find((k) => k === `item:faetouched:${chain}_ingot`) ?? keys.find((k) => /_ingot$/.test(k)) ?? [...items].sort(([, x], [, y]) => y - x)[0][0]
          return { name: prettyId(chain), items: keys, start }
        })
        .sort((a, b) => a.name.localeCompare(b.name)),
    }))
}

// --- The start page ----------------------------------------------------------------------------------

function Section({ title, note, action, children }: { title: string; note?: string; action?: React.ReactNode; children: React.ReactNode }) {
  return (
    <section>
      <div className="mb-2 flex items-baseline gap-2">
        <h2 className="font-heading text-base">{title}</h2>
        {note && <span className="text-xs text-muted-foreground">{note}</span>}
        <span className="ml-auto">{action}</span>
      </div>
      {children}
    </section>
  )
}

function Chip({ k, onPick }: { k: string; onPick(key: string): void }) {
  const pack = usePack()
  return (
    <button data-entry={k} onClick={() => onPick(k)} className="flex max-w-60 items-center gap-2 rounded-lg border bg-card px-2.5 py-1.5 text-sm hover:bg-muted">
      <RefIcon r={refOf(k)} size={24} />
      <span className="truncate">{displayName(pack, refOf(k))}</span>
    </button>
  )
}

// Confirmed in reference/dumps/item.txt; shown while the pack has no recipes of its own and no goal items.
const EXAMPLES = ['item:create:precision_mechanism', 'item:create:andesite_casing', 'item:minecraft:iron_ingot']

/**
 * The page before a start item is picked. `onPick` opens an item's made
 * from; `onOpenChain` opens it both ways, so a chain shows what it comes
 * from and what it goes into at once.
 */
export function TreeStart({ onPick, onOpenChain }: { onPick(key: string): void; onOpenChain(key: string): void }) {
  const pack = usePack()
  const recent = useRecent((s) => s.keys)
  const clearRecent = useRecent((s) => s.clear)
  const roots = pack.meta.scope.roots.map((r) => (r.startsWith('fluid:') ? r : `item:${r.replace(/^item:/, '')}`))
  const sections = useMemo(() => packChains(pack), [pack])
  const known = (k: string) => pack.links[k] !== undefined
  const knownRoots = roots.filter(known)
  return (
    <div className="h-full overflow-y-auto">
      <div className="mx-auto max-w-4xl space-y-7 p-6">
        <div className="space-y-3">
          <h1 className="font-heading text-xl">Pick a start item</h1>
          <p className="text-sm text-muted-foreground">
            The tree grows from one item: hover any node for its arrows, ‹ what it is made from and what it is used in ›, and keep opening either way. "Show in recipe tree" on a recipe in the
            machines tab starts here too.
          </p>
          <ItemPicker onPick={onPick} large />
        </div>

        {knownRoots.length > 0 && (
          <Section title="Goal items" note="from scope.json5">
            <div className="flex flex-wrap gap-2">
              {knownRoots.map((k) => (
                <Chip key={k} k={k} onPick={onPick} />
              ))}
            </div>
          </Section>
        )}

        {recent.length > 0 && (
          <Section
            title="Recently opened"
            note="in this browser"
            action={
              <Button variant="ghost" size="sm" onClick={clearRecent}>
                Clear
              </Button>
            }
          >
            <div className="flex flex-wrap gap-2">
              {recent.filter(known).map((k) => (
                <Chip key={k} k={k} onPick={onPick} />
              ))}
            </div>
          </Section>
        )}

        {sections.map(({ section, chains }) => (
          <Section key={section} title={`The pack's ${section.toLowerCase()}`} note={`${chains.length} chains, from the faetouched: recipe IDs`}>
            <div className="grid gap-2 sm:grid-cols-[repeat(2,minmax(0,1fr))]">
              {chains.map((c) => (
                <div key={c.name} className="flex items-center gap-2 rounded-lg border bg-card px-3 py-2">
                  <span className="w-24 shrink-0 truncate text-sm font-medium">{c.name}</span>
                  <span className="flex min-w-0 flex-1 flex-wrap gap-0.5">
                    {c.items.map((k) => (
                      <button key={k} data-entry={k} title={`${displayName(pack, refOf(k))}: start here`} onClick={() => onPick(k)} className="rounded p-0.5 hover:bg-muted">
                        <RefIcon r={refOf(k)} size={24} />
                      </button>
                    ))}
                  </span>
                  <Button variant="outline" size="sm" title={`Open ${displayName(pack, refOf(c.start))} both ways`} onClick={() => onOpenChain(c.start)}>
                    <Network /> Open chain
                  </Button>
                </div>
              ))}
            </div>
          </Section>
        ))}

        {!sections.length && !roots.length && (
          <EmptyState compact title="The pack has no recipes of its own yet, and scope.json5 no goal items." action={<div className="flex flex-wrap gap-2">{EXAMPLES.filter(known).map((k) => <Chip key={k} k={k} onPick={onPick} />)}</div>}>
            Some to try:
          </EmptyState>
        )}
      </div>
    </div>
  )
}
