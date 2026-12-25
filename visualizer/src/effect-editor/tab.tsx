// The Effect editor: the effects and shared layers at the left, the open file
// beside them. src/router.tsx shows it at /effect-editor.
import { useCallback, useEffect, useState } from 'react'
import { getRouteApi } from '@tanstack/react-router'
import { Plus, Save, TriangleAlert } from 'lucide-react'
import { SaveDialog } from '@/components/editor/compare'
import { ChoiceInput, Field, TextInput } from '@/components/editor/controls'
import { undoKeys, UndoButtons } from '@/components/editor/history-hook'
import { LastSaves } from '@/components/editor/saves-view'
import { isObject, type Json } from '@/components/editor/pointer'
import { EmptyState, ErrorState, Loading } from '@/components/states'
import { Button } from '@/components/ui/button'
import { cn } from '@/lib/utils'
import { FileView } from './file-view'
import { isLayered, problemsOf, type Kind } from './rules'
import { assetPath, changedOf, changeOf, fileAt, fromAssetPath, fromUid, newlyRefused, touched, uidOf, type Uid } from './state'
import { stopsSaving, useEffects, useKnown } from './store'

const route = getRouteApi('/effect-editor')

export function EffectEditorTab() {
  const status = useEffects((s) => s.status)
  const error = useEffects((s) => s.error)
  const has = useEffects((s) => s.state !== null)
  useEffect(() => {
    const load = () => void useEffects.getState().load()
    load()
    // Files may have changed while the window was away: a text editor, a pull.
    window.addEventListener('focus', load)
    return () => window.removeEventListener('focus', load)
  }, [])
  if (status === 'absent') return <EmptyState title="The editor needs the dev server.">It reads and writes the pack’s own files. Start the visualizer with npm run dev and open it there.</EmptyState>
  if (status === 'error')
    return (
      <div className="p-4">
        <ErrorState title="The effect files can’t be read." message={error ?? ''} />
      </div>
    )
  if (!has) return <EmptyState title={<Loading>Reading the effects…</Loading>} />
  return <Editor />
}

function Editor() {
  const known = useKnown()
  const { state, drafts } = known
  const { history, broken, live, saving, saveError, savedAt } = useEffects()
  const { open } = route.useSearch()
  const navigate = route.useNavigate()
  const show = useCallback((uid?: string) => void navigate({ search: { open: uid } }), [navigate])
  const [comparing, setComparing] = useState(false)
  const [making, setMaking] = useState<Kind | null>(null)
  const { save, setLive, clearSaveError } = useEffects.getState()

  /** One step, and the file it changed is shown: a step must not happen out of sight. */
  const step = useCallback(
    (which: 'undo' | 'redo') => {
      const was = useEffects.getState().history.now
      useEffects.getState()[which]()
      const { state, history } = useEffects.getState()
      const uid = touched(was, history.now)
      if (!uid || !state || !(history.now.drafts[uid] || fileAt(state, uid))) return
      setMaking(null)
      show(uid)
    },
    [show],
  )

  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      // In a dialog and in the form for a new file the keys are the box's own.
      if (making || (e.target instanceof Element && e.target.closest('[role="dialog"]'))) return
      undoKeys({ undo: () => step('undo'), redo: () => step('redo') })(e as unknown as React.KeyboardEvent)
    }
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  }, [step, making])

  const changed = changedOf(state, drafts)
  const why = open && changed.includes(open) ? (stopsSaving(known, history.now, broken, open) ?? (live && open.startsWith('layer ') ? breaks(newlyRefused(state, drafts, [open]).length) : undefined)) : undefined
  // A file is never made or taken out by itself: only what is on disk is saved along.
  const goes = live && !saving && open !== undefined && changed.includes(open) && !why && drafts[open] !== null && state.files.some((f) => !f.own && uidOf(f.kind, f.id) === open)
  useEffect(() => {
    if (!goes) return
    const wait = setTimeout(() => void save([open], true), 300)
    return () => clearTimeout(wait)
  }, [goes, open, drafts, save])

  return (
    <div className="flex h-full min-h-0 flex-col">
      <div className="flex flex-wrap items-center gap-2 border-b px-3 py-1.5">
        <h1 className="mr-2 font-heading text-lg leading-tight font-semibold">Effect editor</h1>
        <span className="ml-auto flex flex-wrap items-center gap-3">
          <span role="status" className="text-xs text-muted-foreground">
            {changed.length > 0 ? `${changed.length === 1 ? 'One file' : `${changed.length} files`} not saved${live && why ? `: ${why}` : ''}` : savedAt ? `Saved · ${new Date(savedAt).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit', second: '2-digit' })}` : ''}
          </span>
          <label className="flex items-center gap-1.5 text-sm" title="Writes the open file at each change that Heddle would take, so the running game shows it at once. A new file is saved once by hand first.">
            <input type="checkbox" className="size-4 accent-primary" checked={live} onChange={(e) => setLive(e.target.checked)} />
            Save as I edit
          </label>
          <LastSaves
            at="/__effect-editor"
            onBack={async () => {
              await useEffects.getState().load()
              useEffects.setState({ savedAt: undefined })
            }}
          />
          <UndoButtons history={history} undo={() => step('undo')} redo={() => step('redo')} />
          <Button
            type="button"
            size="sm"
            disabled={changed.length === 0}
            onClick={() => {
              clearSaveError()
              setComparing(true)
            }}
          >
            <Save />
            Compare and save
          </Button>
        </span>
        {saveError && !comparing && (
          <p role="alert" className="w-full text-sm text-destructive">
            {saveError}
          </p>
        )}
      </div>
      <div className="flex min-h-0 flex-1 flex-col md:flex-row">
        <FileList
          open={making ? undefined : open}
          onOpen={(uid) => {
            setMaking(null)
            show(uid)
          }}
          onNew={setMaking}
        />
        <div key={open ?? ''} className="min-h-0 min-w-0 flex-1 overflow-y-auto">
          {making ? (
            <NewFile
              kind={making}
              onClose={() => setMaking(null)}
              onMade={(uid) => {
                setMaking(null)
                show(uid)
              }}
            />
          ) : open && fromUid(open) ? (
            <FileView uid={open} onOpen={show} />
          ) : (
            <Start onNew={() => setMaking('effect')} />
          )}
        </div>
      </div>
      {comparing && <SaveView changed={changed} onClose={() => setComparing(false)} />}
    </div>
  )
}

const breaks = (n: number) => (n === 0 ? undefined : `${n === 1 ? 'an effect' : `${n} effects`} made from it would be refused: save it by hand if you mean it`)

/** Before a save: which files go, every line they change, and what Heddle would make of the rest. */
function SaveView({ changed, onClose }: { changed: Uid[]; onClose(): void }) {
  const known = useKnown()
  const { state, drafts } = known
  const { history, broken, saving, saveError, save } = useEffects()
  const [left, setLeft] = useState<ReadonlySet<Uid>>(new Set())
  const stops = (uid: Uid) => stopsSaving(known, history.now, broken, uid)
  const chosen = changed.filter((uid) => !left.has(uid) && !stops(uid))
  // What Heddle would make of all files once just these have gone in.
  const worse = newlyRefused(state, drafts, chosen)
  const own = worse.filter(([uid]) => chosen.includes(uid))
  return (
    <SaveDialog
      open
      onClose={onClose}
      title={changed.length === 1 ? 'Save one file?' : `Save ${chosen.length} of ${changed.length} changed files?`}
      changes={own.length > 0 ? [] : chosen.map((uid) => changeOf(state, drafts, uid))}
      error={saveError}
      saving={saving}
      saveLabel={chosen.length === 1 ? 'Save the file' : `Save ${chosen.length} files`}
      onSave={() => void save(chosen).then((ok) => ok && onClose())}
      notes={
        <>
          <ul className="divide-y rounded-lg border text-sm">
            {changed.map((uid) => (
              <li key={uid} className="flex flex-wrap items-center gap-x-2 px-3 py-1.5">
                <label className="flex min-w-0 items-center gap-2">
                  <input type="checkbox" className="size-4 accent-primary" disabled={stops(uid) !== undefined || saving} checked={chosen.includes(uid)} onChange={(e) => setLeft(new Set(e.target.checked ? [...left].filter((u) => u !== uid) : [...left, uid]))} />
                  <span className="break-all">{uid}</span>
                </label>
                <span className={stops(uid) ? 'text-destructive' : 'text-hl'}>{stops(uid) ?? (drafts[uid] === null ? 'goes' : '')}</span>
              </li>
            ))}
          </ul>
          {worse.length > 0 && (
            <div role="alert" className="rounded-lg border border-hl/40 bg-hl/10 p-3 text-sm">
              <p className="font-medium">{own.length > 0 ? 'These need a file you have left out:' : 'You can save, but Heddle would then refuse these, which it reads now:'}</p>
              <ul className="mt-1">
                {(own.length > 0 ? own : worse).slice(0, 12).map(([uid, message]) => (
                  <li key={uid}>
                    {uid}: {message}
                  </li>
                ))}
              </ul>
            </div>
          )}
        </>
      }
    />
  )
}

const HEADS: Record<Kind, { many: string; one: string }> = { effect: { many: 'Effects', one: 'effect' }, layer: { many: 'Shared layers', one: 'shared layer' } }

function FileList({ open, onOpen, onNew }: { open?: string; onOpen(uid: Uid): void; onNew(kind: Kind): void }) {
  const { state, drafts, world } = useKnown()
  return (
    <nav aria-label="Effect files" className="max-h-56 shrink-0 space-y-4 overflow-y-auto border-b p-2 md:max-h-none md:w-72 md:border-r md:border-b-0">
      {(['effect', 'layer'] as const).map((kind) => {
        const mine = new Set(state.files.filter((f) => !f.own).map((f) => uidOf(f.kind, f.id)))
        const values = kind === 'effect' ? world.effects : world.layers
        const uids = new Set([...state.files.filter((f) => f.kind === kind).map((f) => uidOf(kind, f.id)), ...Object.keys(drafts).filter((u) => fromUid(u)?.kind === kind && (drafts[u] !== null || mine.has(u)))])
        // The pack's own first, then what the mods bring.
        const rows = [...uids].map((uid) => ({ uid, id: fromUid(uid)!.id, own: !mine.has(uid) && !drafts[uid] })).toSorted((a, b) => Number(a.own) - Number(b.own) || (a.id < b.id ? -1 : 1))
        return (
          <section key={kind}>
            <div className="flex items-center px-2">
              <h2 className="text-sm font-medium">{HEADS[kind].many}</h2>
              <Button type="button" size="xs" variant="ghost" className="ml-auto" onClick={() => onNew(kind)} aria-label={`New ${HEADS[kind].one}`}>
                <Plus />
                New
              </Button>
            </div>
            <ul>
              {rows.map(({ uid, id, own }) => {
                const value = values.get(id)
                const wrong = drafts[uid] !== null && (value === undefined || problemsOf(world, kind, value, id).length > 0)
                const mark = drafts[uid] === null && mine.has(uid) ? 'goes' : changedOf(state, { [uid]: drafts[uid] ?? null }).length > 0 && drafts[uid] ? (mine.has(uid) ? 'changed' : 'new') : own ? 'a mod’s' : kind === 'effect' && isObject(value) && !isLayered(value) ? 'older form' : ''
                return (
                  <li key={uid}>
                    <button type="button" aria-current={open === uid ? 'page' : undefined} onClick={() => onOpen(uid)} className={cn('flex w-full items-center gap-2 rounded-md px-2 py-1 text-left text-sm outline-none hover:bg-muted focus-visible:ring-3 focus-visible:ring-ring/50 aria-[current=page]:bg-secondary', own && 'text-muted-foreground')}>
                      <span className="min-w-0 truncate" title={id}>
                        {id}
                      </span>
                      <span className="ml-auto flex shrink-0 items-center gap-1 text-xs text-muted-foreground">
                        {wrong && <TriangleAlert aria-label="something to put right" className="size-3.5 text-destructive" />}
                        {mark}
                      </span>
                    </button>
                  </li>
                )
              })}
            </ul>
          </section>
        )
      })}
    </nav>
  )
}

const EMPTY: Record<string, { label: string; value: Json }> = {
  spell: { label: 'empty, for a spell (its moments)', value: { format: 2, moments: { flight: [{ rate: 60 }], impact: [{ burst: 16, speed: 3 }] } } },
  plain: { label: 'empty, for anything else (played once)', value: { format: 2, layers: [{ burst: 16, speed: 3 }] } },
}

/** A new file: its ID, and what it starts from. */
function NewFile({ kind, onClose, onMade }: { kind: Kind; onClose(): void; onMade(uid: Uid): void }) {
  const { state, drafts, world } = useKnown()
  const [text, setText] = useState('')
  const [start, setStart] = useState(kind === 'effect' ? 'spell' : '')
  const id = text.includes(':') ? text : `faetouched:${text}`
  const uid = uidOf(kind, id)
  const taken = Boolean(drafts[uid]) || state.files.some((f) => !f.own && uidOf(f.kind, f.id) === uid)
  const wrong = text === '' ? undefined : !fromAssetPath(assetPath(kind, id)) ? 'An ID holds small letters, digits, _ . - and /, with one colon after the namespace.' : taken ? `There is ${kind === 'effect' ? 'an effect' : 'a layer'} ${id} already.` : undefined
  const copies = [...(kind === 'effect' ? world.effects : world.layers)].filter(([, v]) => kind === 'layer' || isLayered(v)).map(([from]) => from)
  const make = () => {
    if (text === '' || wrong) return
    const value = start in EMPTY && kind === 'effect' ? EMPTY[start]!.value : start === '' ? { burst: 8 } : (kind === 'effect' ? world.effects : world.layers).get(start)!
    useEffects.getState().put(uid, value, `New ${id}`)
    onMade(uid)
  }
  return (
    <form
      className="mx-auto max-w-xl space-y-4 p-4"
      onSubmit={(e) => {
        e.preventDefault()
        make()
      }}
    >
      <h2 className="font-heading text-xl font-semibold">New {HEADS[kind].one}</h2>
      <Field path={['id']} label="ID" help={`Names the file, and spells name it by this. ${text !== '' && !wrong ? `It becomes ${id}.` : 'Without a namespace it is faetouched’s.'}`} problems={wrong ? [{ path: ['id'], rule: 'id', message: wrong }] : []}>
        {(tied) => <TextInput {...tied} value={text || undefined} placeholder="firebolt" className="font-mono text-xs" onChange={(v) => setText(typeof v === 'string' ? v.trim() : '')} />}
      </Field>
      <Field path={['start']} label="Start from">
        {(tied) => (
          <ChoiceInput
            {...tied}
            clearable={false}
            value={start}
            onChange={(v) => setStart(String(v))}
            choices={[...(kind === 'effect' ? Object.entries(EMPTY).map(([value, e]) => ({ value, label: e.label })) : [{ value: '', label: 'empty' }]), ...copies.map((from) => ({ value: from, label: `a copy of ${from}` }))]}
          />
        )}
      </Field>
      <div className="flex gap-2">
        <Button type="submit" disabled={text === '' || wrong !== undefined}>
          Make it
        </Button>
        <Button type="button" variant="ghost" onClick={onClose}>
          Back
        </Button>
      </div>
    </form>
  )
}

function Start({ onNew }: { onNew(): void }) {
  return (
    <div className="mx-auto max-w-2xl space-y-3 p-6 text-sm">
      <h2 className="font-heading text-xl font-semibold">Make a spell’s effect and watch it in the game</h2>
      <ol className="list-decimal space-y-1.5 pl-5">
        <li>
          Make a new effect, best as a copy of <code className="font-mono text-xs">heddle:example_bolt</code>, and save it.
        </li>
        <li>In the game, look at an open place and type the preview command shown beside the form. The effect plays there over and over.</li>
        <li>Turn on “Save as I edit”. Every change that Heddle can read shows in the game within a second; Ctrl+Z takes it back there too.</li>
      </ol>
      <p className="text-muted-foreground">A shared layer is a piece several effects are made from: change it once, and all of them change. The files of the mods can be looked at and copied, not changed.</p>
      <Button type="button" onClick={onNew}>
        <Plus />
        New effect
      </Button>
    </div>
  )
}
