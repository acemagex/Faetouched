// The parts an editor's page is put together from: the bar with undo and save, the list of a kind's files, one file's
// form, and the box that makes a new file. See visualizer/AGENTS.md, "Editors", for how a page uses them.
import { useEffect, useMemo, useState, type FormEvent, type ReactNode } from 'react'
import { Braces, CircleAlert, History, ListTree, LoaderCircle, Plus, Redo2, Save, Trash2, Undo2, Wrench } from 'lucide-react'
import { cn } from '@/lib/utils'
import { Button } from '@/components/ui/button'
import { Input } from '@/components/ui/input'
import { isObject } from './json.ts'
import { idFault, idFrom, type Choice } from './ids.ts'
import { ReviewDialog, SavesList } from './review.tsx'
import { JsonBox, SchemaForm, type FormProps } from './schema-form.tsx'
import { humanize } from './schema.ts'
import { fileKey, isChange, isStale } from './session.ts'
import type { Editor } from './store.ts'

const words = (kind: string) => kind.replace(/_/g, ' ')

/** Loads the files once, and gives Ctrl+Z and Ctrl+Y to the editor while its page is open. */
export function useEditorPage(editor: Editor): void {
  useEffect(() => {
    if (editor.getState().status !== 'ready') void editor.getState().load()
    const keys = (e: KeyboardEvent) => {
      if (!(e.ctrlKey || e.metaKey) || e.altKey) return
      const key = e.key.toLowerCase()
      const back = key === 'z' && !e.shiftKey
      const forth = key === 'y' || (key === 'z' && e.shiftKey)
      if (!back && !forth) return
      // A box whose text the editor doesn't hold (a search, a half-typed JSON) takes its own steps back.
      if (e.target instanceof Element && e.target.closest('[data-own-undo]')) return
      e.preventDefault()
      if (back) editor.getState().undo()
      else editor.getState().redo()
    }
    window.addEventListener('keydown', keys)
    return () => window.removeEventListener('keydown', keys)
  }, [editor])
}

/** Undo, redo, what the mod's own check says, the last saves, and the way to the comparison. */
export function EditorBar({ editor, onShow, children }: { editor: Editor; onShow?(kind: string, id: string): void; children?: ReactNode }) {
  const s = editor()
  const [review, setReview] = useState(false)
  const [saves, setSaves] = useState(false)
  const n = s.changed().length
  const last = s.session.past[s.session.past.length - 1]
  const next = s.session.future[0]
  return (
    <div className="border-b bg-card/40 px-3 py-1.5">
      <div className="flex flex-wrap items-center gap-1.5">
        <Button type="button" variant="ghost" size="sm" disabled={!last || s.saving} title={last ? `Undo: ${last.label} (Ctrl+Z)` : 'Nothing to undo'} onClick={() => s.undo()}>
          <Undo2 /> Undo
        </Button>
        <Button type="button" variant="ghost" size="sm" disabled={!next || s.saving} title={next ? `Redo: ${next.label} (Ctrl+Y)` : 'Nothing to redo'} onClick={() => s.redo()}>
          <Redo2 /> Redo
        </Button>
        {children}
        <span className="ml-auto" />
        <JudgeNote editor={editor} />
        <Button type="button" variant="ghost" size="sm" aria-expanded={saves} onClick={() => setSaves(!saves)}>
          <History /> Saves
        </Button>
        <Button type="button" size="sm" variant={n > 0 ? 'default' : 'outline'} disabled={n === 0} onClick={() => setReview(true)}>
          <Save /> {n === 0 ? 'Nothing to save' : `Compare and save (${n})`}
        </Button>
      </div>
      {!s.kept && n > 0 && <p className="mt-1 text-xs font-medium text-destructive">This browser can't keep your drafts: save before you close the page.</p>}
      {saves && (
        <div className="mt-1.5 max-h-48 overflow-y-auto rounded-md border bg-background/60 p-2">
          <SavesList editor={editor} />
        </div>
      )}
      <ReviewDialog editor={editor} open={review} onClose={() => setReview(false)} onShow={onShow} />
    </div>
  )
}

/** Whether the mod's own loader has been asked, and how to get it ready. */
function JudgeNote({ editor }: { editor: Editor }) {
  const { judge, asking, verdict, prepare } = editor()
  if (judge.none) return null
  if (judge.busy || asking)
    return (
      <span className="inline-flex items-center gap-1 text-xs text-muted-foreground" role="status">
        <LoaderCircle className="size-3.5 animate-spin" /> {judge.busy ? (judge.why ?? 'Getting the mod’s check ready…') : 'Checking…'}
      </span>
    )
  if (!judge.ready)
    return (
      <span className="inline-flex min-w-0 items-center gap-1.5 text-xs text-hl">
        <CircleAlert className="size-3.5 shrink-0" />
        <span className="min-w-0">{judge.why ?? 'The mod’s own check isn’t ready.'}</span>
        <Button type="button" variant="outline" size="xs" onClick={() => void prepare()}>
          <Wrench /> Get it ready
        </Button>
      </span>
    )
  const n = verdict?.refused.length ?? 0
  return (
    <span className="inline-flex items-center gap-1.5 text-xs text-muted-foreground" title={judge.old ? judge.why : undefined}>
      {judge.old && <CircleAlert className="size-3.5 text-hl" />}
      {verdict && (n === 0 ? 'The mod takes every file' : `The mod would refuse ${n} ${n === 1 ? 'file' : 'files'}`)}
      {judge.old && (
        <Button type="button" variant="outline" size="xs" onClick={() => void prepare()}>
          <Wrench /> Bring its check up to date
        </Button>
      )}
    </span>
  )
}

/** A kind's files: a dot on what is changed, a count on what is still wrong. */
export function FileList({ editor, kind, open, onOpen, nameOf }: { editor: Editor; kind: string; open?: string; onOpen(id: string): void; nameOf?(kind: string, id: string): string | undefined }) {
  const s = editor()
  const [query, setQuery] = useState('')
  const ids = useMemo(() => s.ids(kind), [s.session, s.disk, s.lower, kind])
  const gone = Object.values(s.session.drafts).filter((d) => d.kind === kind && d.value === null && s.disk[fileKey(kind, d.id)] && !s.lower[fileKey(kind, d.id)]).map((d) => d.id)
  const all = [...ids, ...gone].sort()
  const shown = all.filter((id) => `${id} ${nameOf?.(kind, id) ?? ''}`.toLowerCase().includes(query.trim().toLowerCase()))
  return (
    <div className="flex min-h-0 flex-col">
      {all.length > 8 && <Input data-own-undo value={query} onChange={(e) => setQuery(e.target.value)} placeholder={`Search ${all.length}`} aria-label={`Search the ${words(kind)} files`} className="mb-1 h-7 shrink-0 text-xs md:text-xs" />}
      <ul className="min-h-0 flex-1 overflow-y-auto">
        {shown.map((id) => {
          const key = fileKey(kind, id)
          const draft = s.session.drafts[key]
          const changed = draft !== undefined && isChange(draft, s.disk[key])
          const out = gone.includes(id)
          const faults = out ? 0 : s.problems(kind, id).length + (s.verdict?.refused ?? []).filter((r) => r.kind === kind && r.id === id).length
          const name = nameOf?.(kind, id)
          return (
            <li key={id}>
              <button
                type="button"
                onClick={() => onOpen(id)}
                aria-current={open === id || undefined}
                className={cn('flex w-full items-center gap-1.5 rounded-md px-2 py-1 text-left text-sm outline-none hover:bg-muted/60 focus-visible:ring-2 focus-visible:ring-ring/50', open === id && 'bg-accent text-accent-foreground')}
              >
                <span className={cn('size-1.5 shrink-0 rounded-full', changed ? 'bg-hl' : 'bg-transparent')} title={changed ? (out ? 'Will be taken out' : 'Changed, not saved') : undefined} />
                <span className={cn('min-w-0 flex-1', out && 'text-muted-foreground line-through')}>
                  {name && <span className="block truncate">{name}</span>}
                  <span className={cn('block truncate font-mono text-xs', name && 'text-muted-foreground')}>{id}</span>
                </span>
                {faults > 0 && <span className="shrink-0 rounded-full bg-destructive/15 px-1.5 text-xs font-medium text-destructive">{faults}</span>}
              </button>
            </li>
          )
        })}
        {shown.length === 0 && <li className="px-2 py-1 text-xs text-muted-foreground">{all.length === 0 ? 'None yet.' : 'None matches.'}</li>}
      </ul>
    </div>
  )
}

/** Makes a file from an ID, empty or as a copy. `namespace`: what is put before a name typed without one. */
export function NewFile({ editor, kind, namespace, copyOf, onMade }: { editor: Editor; kind: string; namespace: string; copyOf?: string; onMade(id: string): void }) {
  const add = editor((s) => s.add)
  const [text, setText] = useState('')
  const [error, setError] = useState<string>()
  const id = idFrom(text, namespace)
  const submit = (e: FormEvent) => {
    e.preventDefault()
    if (!id) return setError('Type a name first.')
    const fault = idFault(id)
    if (fault) return setError(fault)
    const why = add(kind, id, copyOf ? editor.getState().value(kind, copyOf) : undefined)
    if (why) return setError(why)
    setText('')
    setError(undefined)
    onMade(id)
  }
  return (
    <form onSubmit={submit} className="space-y-0.5">
      <div className="flex gap-1">
        <Input
          data-own-undo
          value={text}
          onChange={(e) => {
            setText(e.target.value)
            setError(undefined)
          }}
          placeholder={copyOf ? 'Name of the copy' : `New ${words(kind)}`}
          aria-label={copyOf ? 'Name of the copy' : `Name of a new ${words(kind)}`}
          className="h-7 text-xs md:text-xs"
        />
        <Button type="submit" variant="outline" size="icon-sm" aria-label="Make it" title="Make it">
          <Plus />
        </Button>
      </div>
      {error ? <p className="text-xs font-medium text-destructive">{error}</p> : id && id !== text && <p className="truncate font-mono text-xs text-muted-foreground">{id}</p>}
    </form>
  )
}

/** One file: its form, or its JSON for whoever would rather type it, with what the mod's own loader says of it. */
export function FileView({ editor, kind, id, choices, row, skip, title, children }: { editor: Editor; kind: string; id: string; choices?: FormProps['choices']; row?: FormProps['row']; skip?: FormProps['skip']; title?: ReactNode; children?: ReactNode }) {
  const s = editor()
  const [asJson, setAsJson] = useState(false)
  const key = fileKey(kind, id)
  const value = s.value(kind, id)
  const draft = s.session.drafts[key]
  const disk = s.disk[key]
  const lower = s.lower[key]
  const where = useMemo(() => (s.schemas && s.loaded ? s.schemas.root(s.loaded.kinds[kind]) : []), [s.schemas, s.loaded, kind])
  if (!s.schemas || !s.loaded) return null
  if (draft?.value === null && !lower)
    return (
      <div className="space-y-2 p-4 text-sm">
        <p>
          <code className="font-mono text-xs">{id}</code> is taken out with the next save.
        </p>
        <Button type="button" variant="outline" size="sm" onClick={() => s.discard([key])}>
          <Undo2 /> Keep it after all
        </Button>
      </div>
    )
  if (value === undefined)
    return (
      <div className="space-y-2 p-4 text-sm">
        {disk?.error ? (
          <>
            <p className="font-medium text-destructive">
              {disk.path} is no JSON: {disk.error}
            </p>
            <pre className="max-h-96 overflow-auto rounded-md border p-2 font-mono text-xs">{disk.text}</pre>
            <p>Mend it in a text editor and load this page again, or take it out here (a save can be taken back).</p>
            <Button type="button" variant="outline" size="sm" onClick={() => s.remove(kind, id)}>
              <Trash2 /> Take it out
            </Button>
          </>
        ) : (
          <p className="text-muted-foreground">There is no {words(kind)} {id}.</p>
        )}
      </div>
    )
  const problems = s.problems(kind, id)
  const said = (s.verdict?.refused ?? []).filter((r) => r.kind === kind && r.id === id)
  const remarks = (s.verdict?.remarks ?? []).filter((r) => r.kind === kind && r.id === id)
  const changed = draft !== undefined && isChange(draft, disk)
  const out = draft?.value === null
  const about = s.schemas.shape(where, value).about
  return (
    <div className="space-y-3">
      <header className="space-y-1">
        <div className="flex flex-wrap items-center gap-2">
          <h2 className="min-w-0 font-heading text-lg leading-tight font-semibold break-words">{title ?? id}</h2>
          {changed && <span className="rounded-full bg-hl/15 px-2 py-0.5 text-xs font-medium text-hl">{out ? 'Taken out with the next save' : disk ? 'Changed, not saved' : 'New, not saved'}</span>}
          <span className="ml-auto flex gap-0.5">
            <Button type="button" variant="ghost" size="xs" aria-pressed={asJson} onClick={() => setAsJson(!asJson)}>
              {asJson ? <ListTree /> : <Braces />} {asJson ? 'As a form' : 'As JSON'}
            </Button>
            {changed && disk && (
              <Button type="button" variant="ghost" size="xs" onClick={() => s.discard([key])} title="As it is on disk">
                <Undo2 /> {out ? 'Keep it after all' : 'Drop changes'}
              </Button>
            )}
            {(disk || draft) && !out && (
              <Button type="button" variant="ghost" size="xs" className="hover:text-destructive" onClick={() => s.remove(kind, id)}>
                <Trash2 /> Take out
              </Button>
            )}
          </span>
        </div>
        <p className="text-xs text-muted-foreground">
          <code className="font-mono break-all">{disk?.path ?? (lower && !draft ? lower.path : `${s.loaded.layers.find((l) => l.write)?.dir}/${id.replace(':', `/${s.loaded.folders[kind]}/`)}.json`)}</code>
          {lower && !disk && (draft ? ': a change here makes the pack’s own copy, which replaces the mod’s' : ` · from ${s.loaded.layers.find((l) => l.id === lower.layer)?.label}; a change makes the pack’s own copy`)}
        </p>
        {out && <p className="text-xs text-hl">What you see is {s.loaded.layers.find((l) => l.id === lower?.layer)?.label ?? 'the mod'}’s own file, which holds again after the save. A change here makes a copy of it for the pack.</p>}
        {about && <p className="max-w-prose text-xs leading-snug text-muted-foreground">{about}</p>}
      </header>
      {draft && changed && isStale(draft, disk) && (
        <div className="flex flex-wrap items-center gap-2 rounded-md border border-hl/50 bg-hl/10 px-2.5 py-1.5 text-sm">
          <span className="min-w-0 flex-1">This file has changed on disk since you began. What you see is your version.</span>
          <Button type="button" variant="outline" size="xs" onClick={() => s.keepMine(key)}>
            Go on with mine
          </Button>
          <Button type="button" variant="outline" size="xs" onClick={() => s.discard([key])}>
            Take the file’s
          </Button>
        </div>
      )}
      {(said.length > 0 || remarks.length > 0) && (
        <ul className="space-y-1">
          {said.map((r) => (
            <li key={r.text} className="rounded-md border border-destructive/40 bg-destructive/10 px-2.5 py-1.5 text-sm">
              <span className="font-medium text-destructive">The mod would leave this out:</span> {r.text}
            </li>
          ))}
          {remarks.map((r) => (
            <li key={r.text} className="rounded-md border border-hl/50 bg-hl/10 px-2.5 py-1.5 text-sm">
              {r.text}
            </li>
          ))}
        </ul>
      )}
      {children}
      {asJson ? (
        <JsonBox key={key} value={value} label={id} rows={16} onChange={(next) => (isObject(next) ? s.edit(kind, id, `${id} as JSON`, () => next, 'json') : 'a file is a group of settings, { } around them.')} />
      ) : (
        <SchemaForm key={key} schemas={s.schemas} where={where} value={value} problems={problems} choices={choices} row={row} skip={skip} onEdit={(label, make, fold) => s.edit(kind, id, label, make, fold)} />
      )}
      {asJson && problems.length > 0 && (
        <ul className="space-y-0.5 text-xs font-medium text-destructive">
          {problems.map((p, i) => (
            <li key={i}>
              {p.at.map((x) => (typeof x === 'number' ? x + 1 : humanize(x))).join(' › ')}
              {p.at.length > 0 && ': '}
              {p.text}
            </li>
          ))}
        </ul>
      )}
    </div>
  )
}

/** The lists for fields that point at another file of the same editor ("spell", "gem"), each ID with its name. */
export function useOwnChoices(editor: Editor, more?: (kind: string) => readonly Choice[], nameOf?: (kind: string, id: string) => string | undefined): (kind: string) => readonly Choice[] {
  const s = editor()
  return useMemo(() => {
    const lists = new Map<string, readonly Choice[]>()
    return (kind: string) => {
      let list = lists.get(kind)
      if (!list) {
        const own = s.loaded && Object.hasOwn(s.loaded.kinds, kind) ? s.ids(kind).map((id) => ({ value: id, label: nameOf?.(kind, id) })) : []
        lists.set(kind, (list = [...own, ...(more?.(kind) ?? [])]))
      }
      return list
    }
  }, [s.loaded, s.session, s.disk, s.lower, more, nameOf])
}
