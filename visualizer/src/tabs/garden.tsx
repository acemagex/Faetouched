// The Garden tab: the plant data Trellis reads (minecraft/kubejs/data/<namespace>/trellis/, with the plants' names in
// the language file), edited in a form, and a small plot that shows how it grows. Checks, rules and looks come from
// src/shared/garden/, which tools/test-garden-twin.js holds to the mod's own answers; files go through
// scripts/garden-server.ts. Nothing is written until Save, which shows every change first.
import { useEffect, useMemo, useState } from 'react'
import { useNavigate, useSearch } from '@tanstack/react-router'
import { Plus, Redo2, Save, TriangleAlert, Undo2 } from 'lucide-react'
import { cn } from '@/lib/utils'
import { changes, dataPath, idProblem, languagePath, NEW_SPECIES, PACK, placeOf, compareLines, withName, write, type Change } from '@/shared/garden/files'
import { spelled } from '@/shared/garden/names'
import { plantLooks } from '@/shared/garden/looks'
import { useGarden, useGardenStore, type Garden } from '@/lib/garden-store'
import { forgetArt } from '@/lib/plant-art'
import type { GardenSearch } from '@/router'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { EmptyState, ErrorState, Loading } from '@/components/states'
import { CONTROL, Drawing, Field, Modal } from '@/components/garden/bits'
import { PlantForm } from '@/components/garden/plant-form'
import { Plot } from '@/components/garden/plot'

export function GardenTab() {
  const { status, error, load } = useGardenStore()
  useEffect(() => void load(), [load])
  if (status === 'loading')
    return (
      <div className="p-6">
        <Loading>Reading the garden’s files…</Loading>
      </div>
    )
  if (status === 'error') return <ErrorState className="m-6" title="The garden’s files could not be read" message={error ?? ''} />
  return <Editor />
}

function Editor() {
  const garden = useGarden()
  const { texts, saved, past, future, undo, redo, models } = useGardenStore()
  const search = useSearch({ from: '/garden' }) as GardenSearch
  const navigate = useNavigate({ from: '/garden' })
  const [q, setQ] = useState('')
  const [making, setMaking] = useState<{ from: string | null } | null>(null)
  const [comparing, setComparing] = useState(false)

  const ids = useMemo(
    () =>
      Object.keys(texts)
        .flatMap((p) => {
          const at = placeOf(p)
          return at?.what === 'species' ? [at.id] : []
        })
        .sort((a, b) => (garden.data.species.get(a)?.tier ?? 0) - (garden.data.species.get(b)?.tier ?? 0) || garden.nameOf(a).localeCompare(garden.nameOf(b))),
    [texts, garden],
  )
  const plant = search.plant !== undefined && ids.includes(search.plant) ? search.plant : ids[0]
  const open = (id: string | undefined) => void navigate({ search: (prev: GardenSearch) => ({ ...prev, plant: id }), replace: true })
  const diff = useMemo(() => changes(saved, texts, garden.nameOf), [saved, texts, garden])
  const wanted = q.trim().toLowerCase()
  const shown = ids.filter((id) => !wanted || id.includes(wanted) || garden.nameOf(id).toLowerCase().includes(wanted))
  const faults = garden.findings.length + garden.broken.length

  // art drawn meanwhile is shown when the window comes back
  useEffect(() => forgetArt(), [models])
  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      if (!(e.ctrlKey || e.metaKey) || e.altKey) return
      const typing = e.target instanceof HTMLElement && ['INPUT', 'TEXTAREA', 'SELECT'].includes(e.target.tagName) && (e.target as HTMLInputElement).type !== 'range'
      const key = e.key.toLowerCase()
      if (key === 's') {
        e.preventDefault()
        if (diff.length) setComparing(true)
      } else if (!typing && key === 'z') {
        e.preventDefault()
        if (e.shiftKey) redo()
        else undo()
      } else if (!typing && key === 'y') {
        e.preventDefault()
        redo()
      }
    }
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  }, [diff, undo, redo])

  return (
    <div className="flex h-full flex-col">
      <div className="flex flex-wrap items-center gap-2 border-b px-4 py-2">
        <Button variant="outline" size="sm" onClick={() => setMaking({ from: null })}>
          <Plus /> New plant
        </Button>
        <Button variant="ghost" size="icon-sm" onClick={undo} disabled={!past.length} aria-label="Undo" title={past.length ? `Undo: ${past.at(-1)!.label} (Ctrl+Z)` : 'Nothing to undo'}>
          <Undo2 />
        </Button>
        <Button variant="ghost" size="icon-sm" onClick={redo} disabled={!future.length} aria-label="Redo" title={future.length ? `Redo: ${future[0]!.label} (Ctrl+Y)` : 'Nothing to redo'}>
          <Redo2 />
        </Button>
        {faults > 0 && (
          <span className="flex min-w-0 items-center gap-1 text-xs" title={[...garden.broken.map((b) => `${b.path}: ${b.message}`), ...garden.findings.map((f) => `${f.id}: ${f.message}`)].join('\n')}>
            <TriangleAlert className="size-3.5 text-hl" /> {faults} thing{faults === 1 ? '' : 's'} Trellis would say in its log
          </span>
        )}
        <Saved />
        <Button size="sm" className="ml-auto" disabled={!diff.length} onClick={() => setComparing(true)} title="See every change beside what is on disk, then save (Ctrl+S)">
          <Save /> {diff.length ? `Compare and save (${diff.length} file${diff.length === 1 ? '' : 's'})` : 'Nothing to save'}
        </Button>
      </div>

      <div className="grid min-h-0 flex-1 grid-cols-1 overflow-y-auto lg:grid-cols-[14rem_minmax(20rem,28rem)_minmax(0,1fr)] lg:overflow-hidden">
        <nav className="flex min-h-0 flex-col border-r max-lg:max-h-64" aria-label="Plants">
          <div className="p-2">
            <input data-search aria-label="Find a plant" placeholder="Find a plant…  /" className={CONTROL} value={q} onChange={(e) => setQ(e.target.value)} />
          </div>
          <ul className="min-h-0 flex-1 overflow-y-auto px-2 pb-2">
            {shown.map((id) => (
              <PlantRow key={id} id={id} garden={garden} open={id === plant} changed={saved[dataPath('species', id)] !== texts[dataPath('species', id)]} onOpen={() => open(id)} />
            ))}
            {shown.length === 0 && <li className="p-2 text-sm text-muted-foreground">No plant is called that.</li>}
          </ul>
        </nav>
        {plant === undefined ? (
          <EmptyState title="No plants yet">New plant makes the first one.</EmptyState>
        ) : (
          <>
            <div className="min-h-0 border-r lg:overflow-y-auto">
              <PlantForm key={plant} id={plant} garden={garden} onCopy={() => setMaking({ from: plant })} onRemoved={() => open(undefined)} />
            </div>
            <div className="min-h-0 lg:overflow-y-auto">
              {garden.data.species.has(plant) ? <Plot key={plant} id={plant} garden={garden} /> : <EmptyState title="Nothing to grow yet">Trellis would refuse this plant as it is. The preview comes back once the fields marked in red are mended.</EmptyState>}
            </div>
          </>
        )}
      </div>

      {making && (
        <NewPlant
          from={making.from}
          garden={garden}
          onClose={() => setMaking(null)}
          onMade={(id) => {
            setMaking(null)
            setQ('')
            open(id)
          }}
        />
      )}
      <Compare open={comparing} diff={diff} garden={garden} onClose={() => setComparing(false)} />
    </div>
  )
}

function Saved() {
  const at = useGardenStore((s) => s.savedAt)
  if (at === undefined) return null
  return (
    <span className="text-xs text-muted-foreground" role="status">
      Saved at {new Date(at).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })}. In the game, /reload takes it in.
    </span>
  )
}

function PlantRow({ id, garden, open, changed, onOpen }: { id: string; garden: Garden; open: boolean; changed: boolean; onOpen: () => void }) {
  const models = useGardenStore((s) => s.models)
  const s = garden.data.species.get(id)
  const refused = !s
  return (
    <li>
      <button type="button" onClick={onOpen} aria-current={open || undefined} className={cn('flex w-full items-center gap-2 rounded-md px-1.5 py-1 text-left text-sm hover:bg-muted', open && 'bg-muted font-medium')} title={id}>
        <Drawing looks={s ? plantLooks((m) => models.has(m), id, s.model, garden.placeOf(id), { stage: 3 }) : null} alt="" className="size-8 shrink-0" />
        <span className="min-w-0 flex-1 truncate">{garden.nameOf(id)}</span>
        {changed && <span className="size-1.5 rounded-full bg-hl" title="Changed, not saved yet" />}
        {refused ? <TriangleAlert className="size-3.5 text-destructive" aria-label="Trellis would refuse it" /> : <span className="text-xs text-muted-foreground">tier {s.tier}</span>}
      </button>
    </li>
  )
}

function NewPlant({ from, garden, onClose, onMade }: { from: string | null; garden: Garden; onClose: () => void; onMade: (id: string) => void }) {
  const { texts, edit } = useGardenStore()
  const [id, setId] = useState(`${PACK}:`)
  const [name, setName] = useState('')
  const taken = texts[dataPath('species', id)] !== undefined
  const no = idProblem(id) ?? (taken ? 'There is a plant with this ID already.' : null)
  const untouched = id === `${PACK}:`
  const make = () => {
    if (no) return
    const base = from === null ? write(NEW_SPECIES) : (() => {
      // a copy has its own drawings to come, so the model's name is not taken along
      const { model: _, ...rest } = JSON.parse(texts[dataPath('species', from)]!) as Record<string, never>
      return write(rest)
    })()
    const files: Record<string, string> = { [dataPath('species', id)]: base }
    if (name.trim()) files[languagePath(id)] = withName(texts[languagePath(id)], id, name.trim())
    edit(`${name.trim() || spelled(id)}: a new plant`, files)
    onMade(id)
  }
  return (
    <Modal open onClose={onClose} title={from === null ? 'New plant' : `New plant from ${garden.nameOf(from)}`}>
      <form
        className="space-y-3"
        onSubmit={(e) => {
          e.preventDefault()
          make()
        }}
      >
        <Field label="ID" help="Its file is called this, and saves and seeds go by it, so it is best left alone later." said={{ problems: no && !untouched ? [no] : [], warnings: [] }}>
          {(a) => <input {...a} autoFocus spellCheck={false} className={CONTROL} value={id} onChange={(e) => setId(e.target.value.trim())} />}
        </Field>
        <Field label="Name" help="What players read. It can wait.">
          {(a) => <input {...a} className={CONTROL} value={name} placeholder={no ? '' : spelled(id)} onChange={(e) => setName(e.target.value)} />}
        </Field>
        <p className="text-xs text-muted-foreground">{from === null ? 'It starts with plain example numbers for you to change.' : 'It starts with the same numbers; its drawings and pairs are its own.'}</p>
        <div className="flex justify-end gap-2">
          <Button type="button" variant="outline" onClick={onClose}>
            Cancel
          </Button>
          <Button type="submit" disabled={no !== null}>
            Make it
          </Button>
        </div>
      </form>
    </Modal>
  )
}

/** Every change beside what is on disk, in words and line by line, and the button that writes it. */
function Compare({ open, diff, garden, onClose }: { open: boolean; diff: Change[]; garden: Garden; onClose: () => void }) {
  const { save, saving, refusal, revert, takeIn, dismiss } = useGardenStore()
  const stopped = garden.findings.filter((f) => f.refused && diff.some((c) => c.path === dataPath(f.kind, f.id)))
  const close = () => {
    dismiss()
    onClose()
  }
  return (
    <Modal open={open} onClose={close} title="What a save would change" wide>
      <div className="min-h-0 flex-1 space-y-4 overflow-y-auto">
        {diff.length === 0 && <p className="text-sm text-muted-foreground">Nothing differs from what is on disk.</p>}
        {diff.map((c) => (
          <section key={c.path}>
            <div className="flex items-center gap-2">
              <code className="min-w-0 text-xs break-all text-muted-foreground">{c.path}</code>
              {c.before === null && <Badge>new file</Badge>}
              {c.after === null && <Badge variant="destructive">file goes</Badge>}
              <Button variant="ghost" size="xs" className="ml-auto" onClick={() => revert(c.path)} title="Put this file back as it is on disk (undo brings the change back)">
                <Undo2 /> Leave as it was
              </Button>
            </div>
            <ul className="mt-1 text-sm">
              {c.words.map((w, k) => (
                <li key={k}>{w}</li>
              ))}
            </ul>
            <Lines before={c.before ?? ''} after={c.after ?? ''} />
          </section>
        ))}
      </div>
      {stopped.length > 0 && <ErrorState className="mt-3" title="Trellis would refuse this, so it can’t be saved yet" message={stopped.map((f) => `${garden.nameOf(f.id)}: ${f.message}`).join('\n')} />}
      {refusal && <ErrorState className="mt-3" title="Nothing was saved" message={refusal.error} />}
      <div className="mt-4 flex justify-end gap-2">
        {refusal?.disk && (
          <Button variant="outline" onClick={takeIn} title="Reads the files as they are on disk now; a file changed in both places keeps your version, and the comparison shows the difference">
            Take in what is on disk
          </Button>
        )}
        <Button variant="outline" onClick={close}>
          Not yet
        </Button>
        <Button disabled={saving || !diff.length || stopped.length > 0} onClick={() => void save().then((ok) => ok && close())}>
          <Save /> {saving ? 'Saving…' : 'Save'}
        </Button>
      </div>
    </Modal>
  )
}

/** The changed lines with two around them. */
function Lines({ before, after }: { before: string; after: string }) {
  const lines = useMemo(() => {
    const all = compareLines(before, after)
    const near = all.map((_, i) => all.slice(Math.max(0, i - 2), i + 3).some((l) => l.mark !== ' '))
    return all.flatMap((l, i) => (near[i] ? [{ ...l, gap: i > 0 && !near[i - 1] }] : []))
  }, [before, after])
  return (
    <pre className="mt-1 overflow-x-auto rounded-md border bg-muted/40 py-1 text-xs leading-relaxed">
      {lines.map((l, i) => (
        <div key={i} className={cn('px-2', l.gap && 'mt-1 border-t border-dashed', l.mark === '+' && 'bg-emerald-500/15', l.mark === '-' && 'bg-red-500/15')}>
          {l.mark} {l.text}
        </div>
      ))}
    </pre>
  )
}
