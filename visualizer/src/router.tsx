// Routes (code-based): one per tab. Every view is a URL, so the browser's
// back button works and a view can be bookmarked. Search params are validated
// with Zod (TanStack Router accepts any Standard Schema).
import { useCallback, useState, useEffect, useRef } from 'react'
import { createRootRoute, createRoute, createRouter, Link, Outlet, redirect, retainSearchParams, useRouterState } from '@tanstack/react-router'
import { z } from 'zod'
import { Monitor, Moon, Search, Sun } from 'lucide-react'
import { usePack } from '@/lib/data'
import { NEXT_THEME, useTheme } from '@/lib/theme'
import { useShortcuts } from '@/lib/shortcuts'
import { Button } from '@/components/ui/button'
import { DataAge } from '@/components/data-age'
import { Palette } from '@/components/palette'
import { MachinesTab } from '@/tabs/machines'
import { TreeTab } from '@/tabs/tree'
import { ModsTab } from '@/tabs/mods'
import { RatiosTab } from '@/tabs/ratios'
import { BiomesTab } from '@/tabs/biomes'
import { BiomeShotsPage } from '@/tabs/biome-shots'
import { ProfessionsTab } from '@/tabs/professions'
import { MobsTab } from '@/tabs/mobs'
import { CastTab } from '@/tabs/cast'
import { MagicTab } from '@/tabs/magic'
import { MagicEditorTab } from '@/magic-editor/tab'
import { EffectEditorTab } from '@/effect-editor/tab'
import { GardenTab } from '@/garden-editor/garden-tab'
import { gardenSearch } from '@/garden-editor/search'
import { CommandsTab } from '@/tabs/commands'
import { BoardTab } from '@/tabs/board'
import { EntryKind } from '@/shared/cast'
import { SectionKey } from '@/shared/magic'
import { VIEWS } from '@/lib/professions'
import { Badge } from '@/components/ui/badge'
import { EntryMenu } from '@/components/entry-menu'
import { HistoryStrip } from '@/components/history-strip'

const TABS = [
  { to: '/tree', label: 'Recipe tree' },
  { to: '/biomes', label: 'Biomes' },
  { to: '/machines', label: 'Machines' },
  { to: '/ratios', label: 'Ratios' },
  { to: '/mods', label: 'Mods' },
  { to: '/quests', label: 'Professions' },
  { to: '/mobs', label: 'Mobs' },
  { to: '/cast', label: 'Cast & places' },
  { to: '/magic', label: 'Magic' },
  { to: '/magic-editor', label: 'Magic editor' },
  { to: '/effect-editor', label: 'Effect editor' },
  { to: '/garden', label: 'Garden' },
  { to: '/commands', label: 'Commands' },
  { to: '/board', label: 'Board' },
] as const
const TAB_PATHS = TABS.map((t) => t.to)

const THEME_ICON = { light: Sun, dark: Moon, system: Monitor }

function ThemeButton() {
  const { choice, set } = useTheme()
  const Icon = THEME_ICON[choice]
  return (
    <Button variant="ghost" size="icon-sm" onClick={() => set(NEXT_THEME[choice])} title={`Theme: ${choice} (click for ${NEXT_THEME[choice]})`}>
      <Icon />
    </Button>
  )
}

function Layout() {
  const pack = usePack()
  const [palette, setPalette] = useState(false)
  const openPalette = useCallback(() => setPalette(true), [])
  useShortcuts(TAB_PATHS, openPalette)
  // In a narrow window the row of tabs scrolls: the open one must not be out of sight.
  const at = useRouterState({ select: (s) => s.location.pathname })
  const tabs = useRef<HTMLElement>(null)
  useEffect(() => {
    // Braces: newer browsers return a promise here, which React takes for a clean-up function.
    void tabs.current?.querySelector('[data-status="active"]')?.scrollIntoView({ block: 'nearest', inline: 'nearest' })
  }, [at])
  return (
    <div className="flex h-dvh flex-col">
      <header className="flex items-center gap-1 border-b bg-card/60 px-3 py-1.5">
        <span className="mr-4 shrink-0 font-heading text-lg leading-none font-semibold tracking-tight italic" title="The Faetouched pack visualizer">
          Faetouched
        </span>
        <nav ref={tabs} className="flex min-w-0 gap-1 overflow-x-auto whitespace-nowrap [scrollbar-width:thin]">
          {TABS.map((t, i) => (
            <Link
              key={t.to}
              to={t.to}
              title={i < 9 ? `${t.label} (${i + 1})` : t.label}
              className="rounded-md px-3 py-1.5 text-sm text-muted-foreground hover:bg-muted hover:text-foreground"
              activeProps={{ className: 'bg-muted !text-foreground font-medium shadow-[inset_0_-2px_0_var(--hl)]' }}
            >
              {t.label}
            </Link>
          ))}
        </nav>
        <Button variant="outline" size="sm" className="ml-3 shrink-0 justify-start text-muted-foreground 2xl:w-56" onClick={openPalette} title="Search every tab (Ctrl+K)">
          <Search /> <span className="hidden 2xl:inline">Search the pack…</span>
          <kbd className="ml-auto rounded border px-1 text-[10px]">Ctrl K</kbd>
        </Button>
        <HistoryStrip />
        <div className="ml-auto flex shrink-0 items-center gap-2 pl-3 text-xs whitespace-nowrap text-muted-foreground">
          {pack.meta.warnings.length > 0 && (
            <Badge variant="destructive" title={pack.meta.warnings.join('\n')}>
              {pack.meta.warnings.length} build warning{pack.meta.warnings.length > 1 ? 's' : ''}
            </Badge>
          )}
          <DataAge />
          <ThemeButton />
        </div>
      </header>
      <main className="min-h-0 flex-1">
        <Outlet />
      </main>
      <EntryMenu />
      <Palette open={palette} onOpenChange={setPalette} />
    </div>
  )
}

export const rootSearch = z.object({
  /** The history strip: recent jumps, newest last (src/lib/links.ts, historyEntry). */
  jumps: z.array(z.string()).optional(),
})
export type RootSearch = z.infer<typeof rootSearch>

// The history rides along on every navigation, so it survives tab changes.
const rootRoute = createRootRoute({ component: Layout, validateSearch: rootSearch, search: { middlewares: [retainSearchParams(['jumps'])] } })

const indexRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: '/',
  beforeLoad: () => {
    throw redirect({ to: '/machines' })
  },
})

export const machinesSearch = z.object({
  /** Selected recipe type. */
  type: z.string().optional(),
  /** Selected recipe. */
  recipe: z.string().optional(),
  /** Filter text for the recipe table. */
  q: z.string().optional(),
  /** Lift the scope and show every recipe. */
  all: z.boolean().optional(),
  /** Highlight mode: the key of an item, fluid or tag; only recipes containing it are listed. */
  hl: z.string().optional(),
})
export type MachinesSearch = z.infer<typeof machinesSearch>

export const machinesRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: '/machines',
  validateSearch: machinesSearch,
  component: MachinesTab,
})

export const treeSearch = z.object({
  /** The start item's key: `item:<id>`, `fluid:<id>` or `tag:<id>`. */
  item: z.string().optional(),
  /** Old URLs only (before B-023): the one direction, which `open` entries without a side mark take. */
  dir: z.enum(['down', 'up']).optional(),
  /** Opened sides: `<key` what it's made from, `>key` what it's used in (absent: the start item's made from). */
  open: z.array(z.string()).optional(),
  /** The recipe chosen for an item, by item key, when not the default. */
  pick: z.record(z.string(), z.string()).optional(),
  /** Pages of recipes, uses or members shown on a node's side, by side key. */
  page: z.record(z.string(), z.number().int().positive()).optional(),
  /** The recipe in the detail panel. */
  recipe: z.string().optional(),
  /** Lift the scope and show every recipe. */
  all: z.boolean().optional(),
})
export type TreeSearch = z.infer<typeof treeSearch>

export const treeRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: '/tree',
  validateSearch: treeSearch,
  component: TreeTab,
})
export const biomesSearch = z.object({
  /** The open biome. */
  biome: z.string().optional(),
  /** Live search: biomes that don't match are dimmed. */
  q: z.string().optional(),
  /** Highlight: `item:`, `block:` or `mob:<id>`; biomes without it are dimmed. */
  hl: z.string().optional(),
  /** Show biomes no dimension generates too. */
  all: z.boolean().optional(),
})
export type BiomesSearch = z.infer<typeof biomesSearch>

export const biomesRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: '/biomes',
  validateSearch: biomesSearch,
  component: BiomesTab,
})
export const biomeShotsSearch = z.object({
  /** Which biomes to list (absent: the ones not picked yet). */
  filter: z.enum(['fresh', 'surface', 'picked', 'manual', 'disable', 'none', 'all', 'nopick']).optional(),
  /** Filter text for the biomes. */
  q: z.string().optional(),
  /** The biome open in the pick flow (choose a shot, then frame it). */
  biome: z.string().optional(),
  /** Only the overworld biomes with this condition (src/shared/biome-conditions.ts). */
  tag: z.string().optional(),
  /** The flow goes through the biomes already picked, to check them again. */
  redo: z.boolean().optional(),
})
export type BiomeShotsSearch = z.infer<typeof biomeShotsSearch>

/** The biome shots review page (B-024), opened from the biomes tab. */
export const biomeShotsRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: '/biome-shots',
  validateSearch: biomeShotsSearch,
  component: BiomeShotsPage,
})
export const modsSearch = z.object({
  /** The open mod (its jar's first mod ID). */
  mod: z.string().optional(),
  /** Filter text for the mod list. */
  q: z.string().optional(),
  /** Filter text for the open mod's blocks and items. */
  iq: z.string().optional(),
  /** Lift the scope and show every block and item. */
  all: z.boolean().optional(),
  /** A tile to outline and scroll to: `item:<id>` or `block:<id>` (from "Open its mod"). */
  hl: z.string().optional(),
})
export type ModsSearch = z.infer<typeof modsSearch>

export const modsRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: '/mods',
  validateSearch: modsSearch,
  component: ModsTab,
})

export const ratiosSearch = z.object({
  /** The item or fluid to make: `item:<id>` or `fluid:<id>`. */
  item: z.string().optional(),
  /** How much of it, per `per` (absent: 60). */
  rate: z.number().positive().optional(),
  /** The rate's unit: a second, minute or hour (absent: minute). */
  per: z.enum(['s', 'm', 'h']).optional(),
  /** The rotation speed every machine is given (absent: 64). */
  rpm: z.number().int().min(1).max(256).optional(),
  /** Items arriving together at crushing wheels and fans (absent: 1). */
  stack: z.number().int().min(1).max(64).optional(),
  /** Keys of items taken as given, not planned further. */
  given: z.array(z.string()).optional(),
  /** The recipe chosen for an item, by item key, when not the shortest. */
  pick: z.record(z.string(), z.string()).optional(),
})
export type RatiosSearch = z.infer<typeof ratiosSearch>

/** The ratio planner (Fable week item 14). */
export const ratiosRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: '/ratios',
  validateSearch: ratiosSearch,
  component: RatiosTab,
})

export const questsSearch = z.object({
  /** The view (absent: the quest book). */
  view: z.enum(VIEWS).optional(),
  /** The entry in the detail panel: prof:, core:, path:, chain:, sig:, ms: or mat: (src/shared/professions.ts). */
  sel: z.string().optional(),
  /** A step of the selected path or chain (0-based). */
  step: z.number().int().min(0).optional(),
  /** The quest book's open chapter (src/shared/quest-layout.ts). */
  ch: z.string().optional(),
  /** The quest clicked in the book (forks, parts, rewards and links share their entry's key with other quests). */
  quest: z.string().optional(),
  /** The tier the matrix's trio ring and the lanes show (absent: 2 for the ring, every tier for lanes). */
  tier: z.number().int().min(1).max(5).optional(),
  /** Edge kinds the lanes leave out. */
  hide: z.array(z.enum(['pair', 'trio'])).optional(),
  /** Filter text (materials, signatures). */
  q: z.string().optional(),
  /** The materials view's form filter. */
  form: z.string().optional(),
})
export type QuestsSearch = z.infer<typeof questsSearch>

/** The professions design (B-040): the quest book and the design's views. */
export const questsRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: '/quests',
  validateSearch: questsSearch,
  component: ProfessionsTab,
})

export const mobsSearch = z.object({
  /** The mob shown. */
  mob: z.string().optional(),
  /** Filter text for the list. */
  q: z.string().optional(),
  /** Only this mod's mobs (its name in modlist.csv). */
  mod: z.string().optional(),
  /** Only this spawn category. */
  cat: z.string().optional(),
  /** Only mobs spawning in this dimension, or `nowhere`. */
  dim: z.string().optional(),
  /** Only mobs with a model. */
  model: z.boolean().optional(),
})
export type MobsSearch = z.infer<typeof mobsSearch>

/** The mob catalogue (B-042). */
export const mobsRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: '/mobs',
  validateSearch: mobsSearch,
  component: MobsTab,
})

export const castSearch = z.object({
  /** The open entry's ID. */
  entry: z.string().optional(),
  /** Filter text across names, original notes, answers and open questions. */
  q: z.string().optional(),
  /** Filter to entries that include this kind. */
  kind: EntryKind.optional(),
  /** Filter by progress status. */
  status: z.enum(['untouched', 'part_filled', 'ready']).optional(),
  /** Only entries with unanswered open questions. */
  questions: z.boolean().optional(),
  /** List ordering (absent: grouped in default order). */
  sort: z.enum(['least', 'name']).optional(),
})
export type CastSearch = z.infer<typeof castSearch>

/** The cast & places design sheets (B-198). */
export const castRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: '/cast',
  validateSearch: castSearch,
  component: CastTab,
})

export const magicSearch = z.object({
  /** The open sections (absent: the last ones open in this browser, else the first that holds entries). */
  open: z.array(SectionKey).optional(),
})
export type MagicSearch = z.infer<typeof magicSearch>

/** The magic system's parts, for the author to fill out (B-234). */
export const magicRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: '/magic',
  validateSearch: magicSearch,
  component: MagicTab,
})

/** Cantrip's own files, with forms (src/magic-editor/). */
export const magicEditorRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: '/magic-editor',
  /** `<kind> <id>` of the open file, a new draft's `new-<n>`, or `staff`, `notes`, `help`. */
  validateSearch: z.object({ open: z.string().optional() }),
  component: MagicEditorTab,
})
/** The garden's plants and a plot to try them on (src/garden-editor/). */
export const gardenRoute = createRoute({ getParentRoute: () => rootRoute, path: '/garden', validateSearch: gardenSearch, component: GardenTab })

/** Heddle's layered effects, with forms (src/effect-editor/). */
export const effectEditorRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: '/effect-editor',
  /** `<kind> <id>` of the open file. */
  validateSearch: z.object({ open: z.string().optional() }),
  component: EffectEditorTab,
})

export const commandsSearch = z.object({
  /** Filter text across the command, what it does and its group. */
  q: z.string().optional(),
  /** Only commands that need no operator rights. */
  open: z.boolean().optional(),
  /** Hide the commands that exist only with a test switch on. */
  noswitch: z.boolean().optional(),
})
export type CommandsSearch = z.infer<typeof commandsSearch>

/** The pack's own commands, from visualizer/commands.json (B-201). */
export const commandsRoute = createRoute({
  getParentRoute: () => rootRoute,
  path: '/commands',
  validateSearch: commandsSearch,
  component: CommandsTab,
})

/** The job board between the author, Claude and Antigravity (B-215). */
export const boardRoute = createRoute({ getParentRoute: () => rootRoute, path: '/board', component: BoardTab })

const routeTree = rootRoute.addChildren([indexRoute, treeRoute, biomesRoute, biomeShotsRoute, machinesRoute, ratiosRoute, modsRoute, questsRoute, mobsRoute, castRoute, magicRoute, magicEditorRoute, effectEditorRoute, gardenRoute, commandsRoute, boardRoute])

export const router = createRouter({ routeTree })

declare module '@tanstack/react-router' {
  interface Register {
    router: typeof router
  }
}
