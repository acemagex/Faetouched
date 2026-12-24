// The Garden tab: Trellis's plants as the pack has them, a form for the open one, and a plot to try them on. Reads and
// writes minecraft/kubejs/data/faetouched/trellis/ through the dev server (server.ts); nothing is written until the
// comparison is confirmed. The author's guide: knowledge/guides/garden-editor.md.
import { useCallback, useEffect, useMemo, useState } from 'react'
import { CatchBoundary, useNavigate, useSearch, type ErrorComponentProps } from '@tanstack/react-router'
import { CircleHelp, RefreshCw, Save } from 'lucide-react'
import { goTo, IconButton, placeId } from '@/components/editor/controls'
import { SaveDialog } from '@/components/editor/compare'
import type { FileChange } from '@/components/editor/saves'
import { LastSaves } from '@/components/editor/saves-view'
import { undoKeys, UndoButtons } from '@/components/editor/history-hook'
import type { Path } from '@/components/editor/pointer'
import { ProblemList } from '@/components/editor/problem-list'
import { EmptyState, ErrorState, Loading } from '@/components/states'
import { Button } from '@/components/ui/button'
import { DeskProvider, wordsOf, type Desk } from './desk'
import { isExample } from './examples'
import { nameOf, PACK, pairsOf, shownName, written, type Garden, type Opened } from './garden'
import type { Loaded } from './disk'
import { PlantForm } from './plant-form'
import { PlantList } from './plant-list'
import { PlotView } from './plot-view'
import { check } from './problems'
import type { GardenSearch } from './search'
import { useGarden, type Work } from './store'

const HELP = 'https://github.com/acemagex/Faetouched/blob/main/knowledge/guides/garden-editor.md'

export function GardenTab() {
  const { loaded, opened, error, history, load } = useGarden()
  useEffect(() => void load(), [load])
  if (error)
    return (
      <div className="mx-auto max-w-3xl p-6">
        <ErrorState title="The garden's files didn't load" message={error} />
        <Button variant="outline" size="sm" className="mt-3" onClick={() => void load()}>
          Try again
        </Button>
      </div>
    )
  if (!loaded || !opened || !history)
    return (
      <div className="grid h-full place-items-center">
        <Loading>Reading the garden's files…</Loading>
      </div>
    )
  return <Open loaded={loaded} opened={opened} work={history.now} />
}

const plural = (n: number, one: string) => `${n} ${one}${n === 1 ? '' : 's'}`

/** The plant a place in the garden belongs to, by its file's name: one of a pair's own, for a pair. */
function plantAt(garden: Garden, path: Path, opened: string | undefined): string | undefined {
  if (path[0] === 'species' || path[0] === 'names') return typeof path[1] === 'string' ? path[1] : undefined
  if (path[0] !== 'pairs') return undefined
  const pair = pairsOf(garden).find((p) => p.file === path[1] && p.index === path[3])
  const plants = pair ? [...pair.parents, pair.child].map((id) => nameOf(PACK, id)).filter((n) => n !== null && n in garden.species) : []
  return plants.includes(opened ?? '') ? opened : (plants[0] ?? opened ?? Object.keys(garden.species)[0])
}

function Open({ loaded, opened, work }: { loaded: Loaded; opened: Opened; work: Work }) {
  const { history, set, undo, redo, reload, save, saving, saveError, savedAt, clearSaveError } = useGarden()
  const { garden, plot } = work
  const { rest, broken } = opened
  const search = useSearch({ from: '/garden' }) as GardenSearch
  const navigate = useNavigate({ from: '/garden' })
  const name = search.plant !== undefined && search.plant in garden.species ? search.plant : undefined
  const open = useCallback((plant: string | undefined) => void navigate({ search: (prev: GardenSearch) => ({ ...prev, plant }) }), [navigate])

  const items = useMemo(() => new Set(loaded.items), [loaded.items])
  const checked = useMemo(() => check(PACK, loaded.schemas, garden, rest, (i) => items.has(i), broken.map((b) => b.file)), [loaded.schemas, garden, rest, items, broken])
  const words = useMemo(() => wordsOf(garden), [garden])
  const { changes, stuck } = useMemo((): { changes: FileChange[]; stuck?: string } => {
    try {
      return { changes: written(PACK, loaded.texts, garden) }
    } catch (e) {
      return { changes: [], stuck: `Nothing can be saved while one of the garden's files can't be read: ${e instanceof Error ? e.message : String(e)}` }
    }
  }, [loaded.texts, garden])

  // to a field of another plant: its form has to be there first
  const [goal, setGoal] = useState<{ path: Path; plant: string | undefined }>()
  const go = (path: Path) => {
    // what belongs to no plant is said above the form, whichever is open
    const plant = path.length === 0 ? name : plantAt(garden, path, name)
    if (plant !== name) open(plant)
    setGoal({ path, plant })
  }
  useEffect(() => {
    if (!goal || goal.plant !== name) return
    goTo(goal.path)
    setGoal(undefined)
  }, [goal, name])

  const [comparing, setComparing] = useState(false)
  const unsaved = changes.length > 0
  // undo wherever the cursor is, unless a dialog is open or the text there is no part of the garden (the search, a new name)
  useEffect(() => {
    const keys = undoKeys({ undo, redo })
    const onKey = (e: KeyboardEvent) => {
      if (!document.querySelector('[role="dialog"]') && !(e.target instanceof Element && e.target.closest('[data-own-undo]'))) keys(e as unknown as Parameters<typeof keys>[0])
    }
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  }, [undo, redo])

  const desk: Desk = {
    garden, rest, plot, checked, schemas: loaded.schemas, models: loaded.models, items, words, opened: name, open, go,
    change: (next, what, key) => set((w) => ({ ...w, garden: next(w.garden) }), what, key),
    changePlot: (next, what, key) => set((w) => ({ ...w, plot: next(w.plot) }), what, key),
  }
  const elsewhere = checked.problems.filter((p) => p.path.length === 0 || plantAt(garden, p.path, name) !== name)
  // a new step, or another plant, is a new try
  const step = `${name} ${history?.past.length} ${history?.future.length}`
  return (
    <DeskProvider desk={desk}>
      <div className="flex h-full flex-col">
        <div className="flex flex-wrap items-center gap-x-3 gap-y-1 border-b px-4 py-2">
          <h1 className="font-heading text-lg font-semibold">Garden</h1>
          {history && <UndoButtons history={history} undo={undo} redo={redo} />}
          <span className="text-sm text-muted-foreground" role="status">
            {unsaved ? `${plural(changes.length, 'file')} to save` : savedAt ? `Saved at ${new Date(savedAt).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })}` : 'As the files have it'}
          </span>
          <span className="ml-auto flex items-center gap-2">
            <a href={HELP} target="_blank" rel="noreferrer" title="How this tab works (knowledge/guides/garden-editor.md)" className="inline-flex items-center gap-1 rounded-md px-2 py-1 text-sm text-muted-foreground hover:bg-muted hover:text-foreground">
              <CircleHelp className="size-4" />
              Help
            </a>
            <LastSaves
              at="/__garden"
              onBack={async () => {
                await reload()
                useGarden.setState({ savedAt: undefined })
              }}
            />
            <IconButton label="Read the files again: new art, and what changed on disk. Your changes stay on top." onClick={() => void reload()}>
              <RefreshCw />
            </IconButton>
            <Button
              size="sm"
              disabled={!unsaved}
              onClick={() => {
                if (checked.problems.length > 0) return go(checked.problems[0].path)
                clearSaveError()
                setComparing(true)
              }}
            >
              <Save />
              {checked.problems.length > 0 && unsaved ? `${checked.problems.length} to put right` : 'Compare and save'}
            </Button>
          </span>
        </div>
        {/* each column holds its own hidden texts (`relative`): placed by the page, they would make it scroll */}
        <div className="relative grid min-h-0 flex-1 grid-cols-1 overflow-y-auto lg:grid-cols-[15rem_minmax(0,1fr)_minmax(0,1fr)] lg:overflow-hidden 2xl:grid-cols-[17rem_minmax(0,46rem)_minmax(0,1fr)]">
          <div className="flex min-h-0 flex-col border-b max-lg:max-h-72 lg:border-r lg:border-b-0">
            <PlantList saved={opened.garden} taken={broken.map((b) => b.file.split('/').at(-1)!.replace(/\.json$/, ''))} />
          </div>
          <div key={name} className="@container/form relative min-h-0 space-y-4 p-4 lg:overflow-y-auto">
            {broken.map((b) => (
              <ErrorState key={b.file} title={`${b.file} can't be read, and is left as it is`} message={b.message} />
            ))}
            {stuck && <ErrorState title="Not to be saved now" message={stuck} />}
            {saveError && !comparing && <ErrorState title={saveError.title} message={saveError.text} />}
            {elsewhere.length > 0 && (
              <div id={placeId([])}>
                <ProblemList problems={elsewhere} title={`${plural(elsewhere.length, 'thing')} to put right elsewhere`} onGo={go} />
              </div>
            )}
            <CatchBoundary getResetKey={() => step} errorComponent={Broke}>
              {name ? <PlantForm name={name} /> : <Start />}
            </CatchBoundary>
          </div>
          <div className="relative min-h-0 border-t p-4 lg:overflow-y-auto lg:border-t-0 lg:border-l">
            <h2 className="mb-2 font-heading text-base font-semibold">Try it on a plot</h2>
            <CatchBoundary getResetKey={() => step} errorComponent={Broke}>
              <PlotView />
            </CatchBoundary>
          </div>
        </div>
      </div>
      <SaveDialog
        open={comparing}
        onClose={() => setComparing(false)}
        title="What this save writes"
        changes={changes}
        notes={<SaveNotes garden={garden} saved={opened.garden} notes={checked.notes.filter((n) => n.rule !== 'example').map((n) => n.message)} />}
        error={saveError?.text}
        saving={saving}
        onSave={() => void (saveError?.stale ? reload() : save(changes).then((ok) => ok && setComparing(false)))}
        saveLabel={saveError?.stale ? 'Read the files again' : `Save ${plural(changes.length, 'file')}`}
      />
    </DeskProvider>
  )
}

/** The save in words, before its lines. */
function SaveNotes({ garden, saved, notes }: { garden: Garden; saved: Garden; notes: readonly string[] }) {
  const called = (g: Garden, names: string[]) => names.map((n) => shownName(PACK, g, n)).join(', ')
  const added = Object.keys(garden.species).filter((n) => !(n in saved.species))
  const gone = Object.keys(saved.species).filter((n) => !(n in garden.species))
  return (
    <ul className="list-disc space-y-1 pl-5 text-sm">
      {added.length > 0 && <li>New: {called(garden, added)}.</li>}
      {added.some(isExample) && <li>{called(garden, added.filter(isExample))} {added.filter(isExample).length === 1 ? 'is an example' : 'are examples'}: saved like this, players will see that name.</li>}
      {gone.length > 0 && <li>Taken out: {called(saved, gone)}, with every pair {gone.length === 1 ? 'it was' : 'they were'} in. Only before anyone plays: seeds of {gone.length === 1 ? 'it' : 'them'} in a world then say "No known species", and a running garden that holds one does not go on.</li>}
      {[...new Set(notes)].map((n) => (
        <li key={n}>{n}</li>
      ))}
      <li>Git still has the old files: this save is not committed.</li>
    </ul>
  )
}

/** One half of the tab failed: the other, undo and the save are still there. */
function Broke({ error, reset }: ErrorComponentProps) {
  return (
    <div className="space-y-3">
      <ErrorState title="This part of the tab failed" message={`${error instanceof Error ? error.message : String(error)}. Your changes are kept: undo the last one, or save them.`} />
      <Button size="sm" variant="outline" onClick={reset}>
        Try again
      </Button>
    </div>
  )
}

function Start() {
  return (
    <EmptyState title="Choose a plant" className="h-auto py-16">
      Pick one at the left, or make a new one. Nothing is written until you compare and save.
    </EmptyState>
  )
}

