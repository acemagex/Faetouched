// Before a save: every change side by side with what the file holds now, what is still wrong, and what the mod's own
// loader says. After one: the last saves, each of which can be taken back.
import { useMemo, useState } from 'react'
import { Dialog } from '@base-ui/react/dialog'
import { Check, LoaderCircle, RotateCcw, Save, TriangleAlert, X } from 'lucide-react'
import { cn } from '@/lib/utils'
import { Button } from '@/components/ui/button'
import { diffLines, shorten } from './diff.ts'
import { toText } from './json.ts'
import { humanize } from './schema.ts'
import { fileKey, isStale, type DiskFile, type Draft } from './session.ts'
import type { Editor } from './store.ts'
import type { Said, SavedNote } from './wire.ts'

const HOW = { new: 'New', changed: 'Changed', gone: 'Taken out', own: 'The pack’s own copy of' } as const
const COUNT = (n: number, one: string, many = `${one}s`) => `${n} ${n === 1 ? one : many}`

const howOf = (d: Draft, disk: DiskFile | undefined, lower: DiskFile | undefined): keyof typeof HOW => (d.value === null ? 'gone' : disk ? 'changed' : lower ? 'own' : 'new')

/** The text a change is compared with, in the spacing a save writes: only what it says is a change. */
function textOf(file: DiskFile | undefined): string {
  if (!file) return ''
  return file.value === undefined ? file.text : toText(file.value)
}

const sameText = (a: string, b: string) => a.replace(/\r\n/g, '\n') === b

/** What stands between a draft and its save. */
export function useFaults(editor: Editor, draft: Draft): string[] {
  const s = editor()
  return useMemo(() => {
    const own = draft.value === null ? [] : s.problems(draft.kind, draft.id).map((p) => (p.at.length > 0 ? `${p.at.map((x) => (typeof x === 'number' ? x + 1 : humanize(x))).join(' › ')}: ${p.text}` : p.text))
    const said = own.length > 0 ? [] : (s.verdict?.refused ?? []).filter((r) => r.kind === draft.kind && r.id === draft.id).map((r) => r.text)
    return [...own, ...said]
  }, [draft, s.session, s.verdict, s.schemas])
}

export function DiffView({ before, after, className }: { before: string; after: string; className?: string }) {
  const lines = useMemo(() => shorten(diffLines(before, after)), [before, after])
  return (
    <div className={cn('overflow-x-auto rounded-md border bg-background/60 py-1 font-mono text-xs leading-relaxed', className)}>
      {lines.map((l, i) =>
        l.kind === 'gap' ? (
          <div key={i} className="px-2 text-muted-foreground/70 select-none">
            … {COUNT(l.lines, 'line')} the same
          </div>
        ) : (
          <div key={i} className={cn('flex min-w-max gap-2 px-2', l.kind === 'in' && 'bg-raw/12', l.kind === 'out' && 'bg-destructive/12')}>
            <span className="w-3 shrink-0 text-center text-muted-foreground select-none" aria-hidden>
              {l.kind === 'in' ? '+' : l.kind === 'out' ? '−' : ''}
            </span>
            <span className="whitespace-pre">
              <span className="sr-only">{l.kind === 'in' ? 'put in: ' : l.kind === 'out' ? 'taken out: ' : ''}</span>
              {l.text}
            </span>
          </div>
        ),
      )}
    </div>
  )
}

function Change({ editor, draft, on, onToggle, onShow }: { editor: Editor; draft: Draft; on: boolean; onToggle(): void; onShow?(): void }) {
  const s = editor()
  const key = fileKey(draft.kind, draft.id)
  const disk = s.disk[key]
  const lower = s.lower[key]
  const how = howOf(draft, disk, lower)
  const respaced = disk?.value !== undefined && draft.value !== null && !sameText(disk.text, toText(disk.value))
  const faults = useFaults(editor, draft)
  const stale = isStale(draft, disk)
  return (
    <section className="space-y-1.5 rounded-lg border bg-card p-2.5">
      <div className="flex flex-wrap items-center gap-2">
        <label className="flex min-w-0 items-center gap-2 text-sm font-medium">
          <input type="checkbox" checked={on} disabled={faults.length > 0} onChange={onToggle} className="size-4 accent-primary" />
          <span className="min-w-0 break-all">
            {HOW[how]} {humanize(draft.kind).toLowerCase()} <code className="font-mono text-xs">{draft.id}</code>
          </span>
        </label>
        {onShow && (
          <Button type="button" variant="link" size="xs" className="px-0" onClick={onShow}>
            Go to it
          </Button>
        )}
        <Button type="button" variant="ghost" size="xs" className="ml-auto text-muted-foreground" onClick={() => s.discard([key])}>
          <X /> Drop this change
        </Button>
      </div>
      {faults.length > 0 && (
        <ul className="space-y-0.5 text-xs font-medium text-destructive">
          {faults.map((f) => (
            <li key={f}>{f}</li>
          ))}
        </ul>
      )}
      {stale && (
        <div className="flex flex-wrap items-center gap-2 rounded-md border border-hl/50 bg-hl/10 px-2 py-1 text-xs">
          <TriangleAlert className="size-3.5 text-hl" />
          The file has changed on disk since you began. The comparison below is with the file as it is now.
          <Button type="button" variant="outline" size="xs" onClick={() => s.keepMine(key)}>
            Go on with my version
          </Button>
        </div>
      )}
      {how === 'own' && <p className="text-xs text-muted-foreground">Compared with {s.loaded?.layers.find((l) => l.id === lower.layer)?.label}’s own file, which this one replaces in the game.</p>}
      {draft.value === null && lower && <p className="text-xs text-muted-foreground">{s.loaded?.layers.find((l) => l.id === lower.layer)?.label}’s own file holds again.</p>}
      <DiffView before={textOf(disk ?? lower)} after={draft.value === null ? '' : toText(draft.value)} className="max-h-80 overflow-y-auto" />
      {respaced && <p className="text-xs text-muted-foreground">The file’s spacing becomes the usual one too: two spaces, one entry a line.</p>}
    </section>
  )
}

/** The list of what a refused save named. */
function Refusals({ list }: { list: readonly Said[] }) {
  return (
    <ul className="mt-1 space-y-0.5 text-xs">
      {list.map((r) => (
        <li key={`${r.kind} ${r.id} ${r.text}`}>
          <code className="font-mono">{r.id}</code>: {r.text}
        </li>
      ))}
    </ul>
  )
}

export function ReviewDialog({ editor, open, onClose, onShow }: { editor: Editor; open: boolean; onClose(): void; onShow?(kind: string, id: string): void }) {
  return (
    <Dialog.Root open={open} onOpenChange={(o) => !o && onClose()}>
      <Dialog.Portal>
        <Dialog.Backdrop className="fixed inset-0 z-40 bg-background/60 backdrop-blur-[2px] transition-opacity data-ending-style:opacity-0 data-starting-style:opacity-0" />
        <Dialog.Popup className="fixed top-[6vh] left-1/2 z-40 flex max-h-[88vh] w-[min(56rem,calc(100vw-2rem))] -translate-x-1/2 flex-col rounded-xl border bg-popover text-popover-foreground shadow-2xl outline-none">
          {open && <Review editor={editor} onClose={onClose} onShow={onShow} />}
        </Dialog.Popup>
      </Dialog.Portal>
    </Dialog.Root>
  )
}

function Review({ editor, onClose, onShow }: { editor: Editor; onClose(): void; onShow?(kind: string, id: string): void }) {
  const s = editor()
  const list = s.changed()
  const [off, setOff] = useState<readonly string[]>([])
  const refused = new Set((s.verdict?.refused ?? []).map((r) => fileKey(r.kind, r.id)))
  const isClean = (d: Draft) => d.value === null || (s.problems(d.kind, d.id).length === 0 && !refused.has(fileKey(d.kind, d.id)))
  const chosen = list.filter((d) => isClean(d) && !off.includes(fileKey(d.kind, d.id)))
  const label = chosen.length === 1 ? `${HOW[howOf(chosen[0], s.disk[fileKey(chosen[0].kind, chosen[0].id)], s.lower[fileKey(chosen[0].kind, chosen[0].id)])]} ${humanize(chosen[0].kind).toLowerCase()} ${chosen[0].id}` : `${COUNT(chosen.length, 'file')}: ${chosen.slice(0, 3).map((d) => d.id).join(', ')}${chosen.length > 3 ? ', …' : ''}`
  const waits = !s.judge.none && !s.judge.ready
  const save = async () => {
    const a = await s.save(chosen.map((d) => fileKey(d.kind, d.id)), label)
    if (a.ok && editor.getState().changed().length === 0) onClose()
  }
  return (
    <>
      <header className="flex items-center gap-2 border-b px-4 py-3">
        <Dialog.Title className="font-heading text-lg font-semibold">Compare and save</Dialog.Title>
        <span className="text-sm text-muted-foreground">{list.length === 0 ? 'Nothing is changed.' : COUNT(list.length, 'changed file')}</span>
        <Button type="button" variant="ghost" size="icon-sm" className="ml-auto" aria-label="Close" onClick={onClose}>
          <X />
        </Button>
      </header>
      <div className="min-h-0 flex-1 space-y-3 overflow-y-auto p-4">
        {list.map((d) => {
          const key = fileKey(d.kind, d.id)
          return (
            <Change
              key={key}
              editor={editor}
              draft={d}
              on={chosen.includes(d)}
              onToggle={() => setOff(off.includes(key) ? off.filter((k) => k !== key) : [...off, key])}
              onShow={
                onShow && d.value !== null
                  ? () => {
                      onShow(d.kind, d.id)
                      onClose()
                    }
                  : undefined
              }
            />
          )
        })}
      </div>
      <footer className="space-y-2 border-t px-4 py-3">
        {s.answer && !s.answer.ok && (
          <div className="rounded-md border border-destructive/40 bg-destructive/10 px-3 py-2 text-sm" role="alert">
            <span className="font-medium text-destructive">{s.answer.error}</span>
            <Refusals list={[...(s.answer.faults ?? []), ...(s.answer.refused ?? [])]} />
            {s.answer.stale && (
              <Button type="button" variant="outline" size="xs" className="mt-1.5" onClick={() => void s.load()}>
                Read the files again
              </Button>
            )}
          </div>
        )}
        {waits && <p className="text-xs text-muted-foreground">Saving waits for the mod’s own check: {s.judge.why ?? 'it is being got ready.'} Your drafts are kept in this browser meanwhile.</p>}
        <div className="flex flex-wrap items-center justify-end gap-2">
          <span className="mr-auto text-xs text-muted-foreground">Nothing is written until you save. A save can be taken back.</span>
          <Button type="button" variant="ghost" onClick={onClose}>
            Go on editing
          </Button>
          <Button type="button" disabled={chosen.length === 0 || s.saving || waits} onClick={() => void save()}>
            {s.saving ? <LoaderCircle className="animate-spin" /> : <Save />}
            Save {COUNT(chosen.length, 'file')}
          </Button>
        </div>
      </footer>
    </>
  )
}

const timeOf = (iso: string) => {
  const d = new Date(iso)
  const today = new Date().toDateString() === d.toDateString()
  return d.toLocaleString([], { ...(today ? {} : { month: 'short', day: 'numeric' }), hour: '2-digit', minute: '2-digit' })
}

/** The last saves, newest first, each with its own way back. */
export function SavesList({ editor }: { editor: Editor }) {
  const s = editor()
  if (s.saves.length === 0) return <p className="text-xs text-muted-foreground">Nothing has been saved here yet.</p>
  return (
    <ul className="space-y-1">
      {s.saves.map((n: SavedNote) => (
        <li key={n.id} className="flex items-start gap-2 text-xs">
          <span className="shrink-0 text-muted-foreground tabular-nums">{timeOf(n.time)}</span>
          <span className={cn('min-w-0 flex-1 break-words', n.undone && 'text-muted-foreground line-through')} title={n.files.map((f) => `${HOW[f.how]}: ${f.kind} ${f.id}`).join('\n')}>
            {n.label}
          </span>
          {n.undone ? (
            <span className="shrink-0 text-muted-foreground">taken back</span>
          ) : (
            <Button type="button" variant="ghost" size="xs" disabled={s.saving} onClick={() => void s.undoSave(n.id)}>
              <RotateCcw /> Take back
            </Button>
          )}
        </li>
      ))}
      {s.answer && !s.answer.ok && <li className="text-xs font-medium text-destructive">{s.answer.error}</li>}
      {s.answer?.ok && (
        <li className="flex items-center gap-1 text-xs text-raw">
          <Check className="size-3.5" /> Written to disk
        </li>
      )}
    </ul>
  )
}
