// The search palette (Ctrl+K): one fuzzy search (MiniSearch) across items,
// fluids, tags, recipe types, recipes (by ID), mods, biomes and mobs. Choosing
// a result shows the links its right-click menu offers (src/lib/links.ts), so
// it jumps into any tab the same way, history included.
import { useEffect, useMemo, useRef, useState } from 'react'
import { useRouterState } from '@tanstack/react-router'
import { Dialog } from '@base-ui/react/dialog'
import MiniSearch from 'minisearch'
import { ArrowLeft, Copy, CornerDownLeft, Search } from 'lucide-react'
import { cn } from '@/lib/utils'
import { prettyId, recipeTitle, scopeView, usePack, type Pack } from '@/lib/data'
import { searchEntries } from '@/lib/graph'
import { offeredLinks } from '@/lib/links'
import { copyText, copyToClipboard, entryName, useJump } from '@/lib/jump'
import { biomeKey, isRefKey, keyKind, mobKey, modKey, recipeKey, refOf, typeKey } from '@/shared/keys'
import { RefIcon } from '@/components/slot'
import { KIND_LABEL } from '@/components/entry-menu'
import { EmptyState, Loading } from '@/components/states'
import { matKey, msKey, pathKey, PROFS, profKey, sigKey } from '@/shared/professions'

interface Doc {
  id: number
  key: string
  name: string
  /** The ID part of the key, tokenized on `:`, `_` and `/`. */
  rid: string
  /** How connected it is (recipes that make or use it, spawns, ...): ranks equals. */
  weight: number
}

const LIMIT = 40
/** Recipes are searched by ID only (their names are their outputs' names), and rank below the rest. */
const RECIPE_BOOST = 0.4

function buildIndex(pack: Pack): MiniSearch<Doc> {
  const docs: Omit<Doc, 'id'>[] = []
  for (const e of searchEntries(pack)) docs.push({ key: e.key, name: e.name.replace(/^#/, ''), rid: e.ref.id, weight: e.made + e.used })
  for (const t of pack.types) docs.push({ key: typeKey(t.id), name: prettyId(t.id), rid: t.id, weight: t.count })
  for (const m of Object.values(pack.mods)) docs.push({ key: modKey(m.id), name: m.name, rid: m.ids.join(' '), weight: m.items + m.blocks })
  for (const b of pack.biomes.biomes) docs.push({ key: biomeKey(b.id), name: b.name ?? prettyId(b.id), rid: b.id, weight: 20 })
  for (const [id, m] of Object.entries(pack.biomes.mobs)) docs.push({ key: mobKey(id), name: m.name ?? prettyId(id), rid: id, weight: 20 })
  for (const r of pack.recipes) docs.push({ key: recipeKey(r.id), name: '', rid: r.id, weight: 0 })
  // The professions design (B-040): its entries by name; `rid` is the key's ID part.
  if (pack.prof) {
    const f = pack.prof.file
    const add = (key: string, name: string) => docs.push({ key, name, rid: key.slice(key.indexOf(':') + 1), weight: 10 })
    for (const p of PROFS) add(profKey(p.code), p.name)
    for (const p of f.primaries) for (const side of ['A', 'B'] as const) add(pathKey(p.prof, p.tier, side), `${p[side].name} ${p.title}`)
    for (const c of f.chains) add(c.key, c.name)
    for (const s of f.signatures) add(sigKey(s.id), s.name)
    for (const m of f.milestones) add(msKey(m.id), m.name)
    for (const m of f.materials) add(matKey(m.name), m.name)
  }
  const ms = new MiniSearch<Doc>({
    fields: ['name', 'rid'],
    storeFields: ['key', 'weight'],
    searchOptions: {
      prefix: true,
      fuzzy: (term) => (term.length > 3 ? 0.2 : 0),
      boost: { name: 2 },
      combineWith: 'AND',
      boostDocument: (_id, _term, stored) =>
        (String(stored?.key).startsWith('recipe:') ? RECIPE_BOOST : 1) * (1 + Math.log10(1 + Number(stored?.weight ?? 0)) * 0.25),
    },
  })
  ms.addAll(docs.map((d, id) => ({ ...d, id })))
  return ms
}

/** The index is built on first open (about 40,000 documents), then kept. */
const indexCache = new WeakMap<Pack, MiniSearch<Doc>>()

function useIndex(pack: Pack, open: boolean) {
  const [ix, setIx] = useState(() => indexCache.get(pack))
  useEffect(() => {
    if (!open || ix) return
    // Let the dialog paint its "building" line first.
    const t = setTimeout(() => {
      const built = buildIndex(pack)
      indexCache.set(pack, built)
      setIx(built)
    }, 30)
    return () => clearTimeout(t)
  }, [pack, open, ix])
  return ix
}

function kindLabel(key: string) {
  const k = keyKind(key)
  return KIND_LABEL[k] ?? k
}

function EntryIcon({ k }: { k: string }) {
  if (isRefKey(k)) return <RefIcon r={refOf(k)} size={24} />
  return (
    <span className="grid size-6 shrink-0 place-items-center rounded-sm bg-muted text-[9px] font-medium text-muted-foreground uppercase">{kindLabel(k).slice(0, 2)}</span>
  )
}

export function Palette({ open, onOpenChange }: { open: boolean; onOpenChange(open: boolean): void }) {
  const pack = usePack()
  const jump = useJump()
  const all = useRouterState({ select: (s) => (s.location.search as { all?: boolean }).all })
  const { showAll } = scopeView(pack, all)
  const ix = useIndex(pack, open)
  const [q, setQ] = useState('')
  const [active, setActive] = useState(0)
  /** The chosen result, whose links are listed. */
  const [chosen, setChosen] = useState<string>()
  const listRef = useRef<HTMLUListElement>(null)
  const inputRef = useRef<HTMLInputElement>(null)

  useEffect(() => {
    if (!open) return
    setQ('')
    setChosen(undefined)
    setActive(0)
  }, [open])

  const results = useMemo(() => (ix && q.trim() ? ix.search(q.trim()).slice(0, LIMIT).map((r) => r.key as string) : []), [ix, q])
  const links = useMemo(() => (chosen ? offeredLinks(pack, chosen, showAll) : []), [pack, chosen, showAll])
  /** In the links step: each link, then Copy ID. */
  const count = chosen ? links.length + 1 : results.length

  useEffect(() => {
    listRef.current?.querySelector('[data-active]')?.scrollIntoView({ block: 'nearest' })
  }, [active, chosen])

  const choose = (key: string) => {
    setChosen(key)
    setActive(0)
  }
  const back = () => {
    setChosen(undefined)
    setActive(Math.max(0, results.indexOf(chosen ?? '')))
    inputRef.current?.focus()
  }
  const act = (i: number) => {
    if (!chosen) return results[i] && choose(results[i])
    const l = links[i]
    onOpenChange(false)
    if (l) jump(l.link.id, chosen, l.jump, showAll || l.outside)
    else copyToClipboard(copyText(chosen))
  }

  const onKeyDown = (e: React.KeyboardEvent) => {
    if (e.key === 'ArrowDown') setActive((i) => Math.min(i + 1, Math.max(count - 1, 0)))
    else if (e.key === 'ArrowUp') setActive((i) => Math.max(i - 1, 0))
    else if (e.key === 'Enter') act(active)
    else if (chosen && (e.key === 'Backspace' || e.key === 'ArrowLeft')) back()
    else return
    e.preventDefault()
  }

  const row = (i: number) => cn('flex w-full items-center gap-2 rounded-md px-2 py-1.5 text-left text-sm', i === active && 'bg-accent text-accent-foreground')

  return (
    <Dialog.Root open={open} onOpenChange={onOpenChange}>
      <Dialog.Portal>
        <Dialog.Backdrop className="fixed inset-0 z-50 bg-background/60 backdrop-blur-[2px] transition-opacity data-ending-style:opacity-0 data-starting-style:opacity-0" />
        <Dialog.Popup
          initialFocus={inputRef}
          onKeyDown={onKeyDown}
          className="fixed top-[12vh] left-1/2 z-50 flex max-h-[70vh] w-[min(40rem,calc(100vw-2rem))] -translate-x-1/2 flex-col overflow-hidden rounded-xl border bg-popover text-popover-foreground shadow-2xl transition-[opacity,transform] data-ending-style:scale-[0.98] data-ending-style:opacity-0 data-starting-style:scale-[0.98] data-starting-style:opacity-0"
        >
          <Dialog.Title className="sr-only">Search the pack</Dialog.Title>
          <div className="flex items-center gap-2 border-b px-3">
            {chosen ? (
              <button className="rounded p-1 text-muted-foreground hover:bg-muted hover:text-foreground" onClick={back} title="Back to the results (Backspace)">
                <ArrowLeft className="size-4" />
              </button>
            ) : (
              <Search className="size-4 shrink-0 text-muted-foreground" />
            )}
            <input
              ref={inputRef}
              readOnly={!!chosen}
              className="h-11 min-w-0 flex-1 bg-transparent text-sm outline-none placeholder:text-muted-foreground"
              placeholder="Items, tags, fluids, recipes, recipe types, mods, biomes, mobs…"
              value={q}
              onChange={(e) => {
                setQ(e.target.value)
                setActive(0)
              }}
            />
            <kbd className="rounded border px-1.5 text-[10px] text-muted-foreground">Esc</kbd>
          </div>
          <ul ref={listRef} className="min-h-0 flex-1 overflow-y-auto p-1">
            {!ix && (
              <li className="p-3">
                <Loading>Building the search index…</Loading>
              </li>
            )}
            {ix && !chosen && q.trim() && results.length === 0 && (
              <li>
                <EmptyState className="h-auto p-4" title="No match">
                  Nothing matches "{q.trim()}". Searches names and IDs, with typos forgiven past three letters.
                </EmptyState>
              </li>
            )}
            {ix && !chosen && !q.trim() && (
              <li className="px-3 py-2 text-xs text-muted-foreground">
                Type to search every tab. Enter shows a result's links; Enter again follows one. Elsewhere: <kbd>/</kbd> the tab's search, <kbd>1</kbd>–<kbd>4</kbd> the tabs, <kbd>Esc</kbd> closes a panel.
              </li>
            )}
            {!chosen &&
              results.map((key, i) => (
                <li key={key}>
                  <button className={row(i)} data-active={i === active || undefined} onMouseEnter={() => setActive(i)} onClick={() => act(i)}>
                    <EntryIcon k={key} />
                    <span className="min-w-0 flex-1">
                      <span className="block truncate">{nameOf(pack, key)}</span>
                      <span className="block truncate font-mono text-[10px] text-muted-foreground">{copyText(key)}</span>
                    </span>
                    <span className="shrink-0 text-[11px] text-muted-foreground">{kindLabel(key)}</span>
                  </button>
                </li>
              ))}
            {chosen && (
              <>
                <li className="flex items-center gap-2 px-2 py-2">
                  <EntryIcon k={chosen} />
                  <span className="min-w-0">
                    <span className="block truncate font-medium">{nameOf(pack, chosen)}</span>
                    <span className="block truncate font-mono text-[10px] text-muted-foreground">
                      {kindLabel(chosen)} · {copyText(chosen)}
                    </span>
                  </span>
                </li>
                {links.length === 0 && <li className="px-2 pb-1 text-xs text-muted-foreground">No links with results.</li>}
                {links.map(({ link, text, outside }, i) => (
                  <li key={link.id}>
                    <button className={row(i)} data-active={i === active || undefined} onMouseEnter={() => setActive(i)} onClick={() => act(i)}>
                      <link.icon className="size-4 shrink-0 text-muted-foreground" />
                      <span className="flex-1">{link.label}</span>
                      <span className={outside ? 'text-xs text-hl' : 'text-xs text-muted-foreground tabular-nums'} title={outside ? 'Opens with "Show everything" on' : undefined}>
                        {text}
                      </span>
                      {i === active && <CornerDownLeft className="size-3.5 text-muted-foreground" />}
                    </button>
                  </li>
                ))}
                <li>
                  <button className={row(links.length)} data-active={links.length === active || undefined} onMouseEnter={() => setActive(links.length)} onClick={() => act(links.length)}>
                    <Copy className="size-4 shrink-0 text-muted-foreground" />
                    <span className="flex-1">Copy ID</span>
                    <span className="max-w-48 truncate font-mono text-[10px] text-muted-foreground">{copyText(chosen)}</span>
                  </button>
                </li>
              </>
            )}
          </ul>
        </Dialog.Popup>
      </Dialog.Portal>
    </Dialog.Root>
  )
}

/** A result's name: the recipe's title for recipes, else the menus' name. */
function nameOf(pack: Pack, key: string): string {
  if (keyKind(key) === 'recipe') {
    const r = pack.recipesById.get(key.slice('recipe:'.length))
    return r ? `${recipeTitle(pack, r)} (recipe)` : key
  }
  return entryName(pack, key)
}
