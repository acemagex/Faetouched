// One open file: its name, its ID, its form, what is wrong with it, and what it
// comes to.
import { useMemo, useState, type ReactNode } from 'react'
import { Copy, RotateCcw, Trash2, Undo2 } from 'lucide-react'
import { Errors, Field, TextInput } from '@/components/editor/controls'
import { getAt, samePath, toPointer, type Json } from '@/components/editor/pointer'
import { ProblemList } from '@/components/editor/problem-list'
import type { Problem } from '@/components/editor/schema'
import { EmptyState, ErrorState } from '@/components/states'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { dataPath, EDITED, fromDataPath, kindWord, textsOf } from './data'
import { add, diskFile, draftOf, drop, fromUid, isTaken, put, rebased, rename, staleDrafts } from './drafts'
import { FileForm } from './form'
import { freeId, slug } from './notes'
import { Outcome } from './outcome'
import { keyOf } from './rules'
import { isChanged, LANG_FILE, langBroken, langOf, packPath, parsedOnce, type Draft } from './state'
import { brokenIn, useEditor, useKnown, type Known } from './store'

interface FileViewProps {
  uid: string
  onOpen(uid: string): void
  onNewPair(spell: string, glyph: string): void
}

const NONE: Problem[] = []

export function FileView({ uid, onOpen, onNewPair }: FileViewProps) {
  const known = useKnown()
  const { state, work, reading } = known
  const { edit, begin, setBroken, clearBroken } = useEditor.getState()
  const texts = useEditor((s) => s.broken[uid])
  const draft = draftOf(state, work, uid)
  if (!draft) {
    const is = fromUid(uid)
    const file = is && diskFile(state, is.kind, is.id)
    if (!is || !file) return <EmptyState title="This file is not here (any more).">It may have been taken out, or undone. Pick another from the list.</EmptyState>
    const at = parsedOnce(file)
    if ('broken' in at)
      return (
        <div className="p-4">
          <ErrorState title={`The editor leaves ${file.path} alone: it can’t work on it as it stands.`} message={at.broken} />
        </div>
      )
    return <OwnFile known={known} file={{ ...is, value: at.value, path: file.path }} onOpen={onOpen} onNewPair={onNewPair} />
  }

  const { kind, id } = draft
  const verdict = reading.get(keyOf(kind, id))
  const broken = brokenIn(texts, draft.value)
  const problems = [...broken, ...(verdict?.problems ?? [])]
  const stale = staleDrafts(state, work).some((d) => d.uid === uid)
  const change = (next: Draft, what: string, key?: string) => edit((w) => put(w, next), what, key && `${uid} ${key}`)
  const newOne = draft.base === null

  return (
    <Page
      side={
        draft.gone ? null : <Outcome kind={kind} id={id} value={draft.value} onOpen={onOpen} onNewPair={onNewPair} />
      }
    >
      <header>
        <div className="flex flex-wrap items-center gap-x-3 gap-y-1">
          <h2 className="font-heading text-xl font-semibold">{known.names.get(keyOf(kind, id)) ?? id}</h2>
          <Badge variant="secondary">{EDITED[kind]!.one}</Badge>
          {draft.example && <Badge variant="outline">Example, not the author’s</Badge>}
          <span className="ml-auto flex flex-wrap gap-1">
            {(isChanged(state, draft) || broken.length > 0) && (
              <Button
                type="button"
                size="sm"
                variant="ghost"
                onClick={() => {
                  clearBroken(uid)
                  if (work.drafts.includes(draft)) edit((w) => drop(w, uid), newOne ? `Drop ${id}` : `Changes to ${id}`)
                }}
              >
                <RotateCcw />
                {newOne ? 'Drop this draft' : draft.gone ? 'Keep the file' : 'Drop the changes'}
              </Button>
            )}
            {!draft.gone && (
              <Button
                type="button"
                size="sm"
                variant="ghost"
                onClick={() => {
                  const name = kind !== 'pair' && known.names.get(keyOf(kind, id))
                  onOpen(begin((w) => add(w, { kind, id: freeId(isTaken(state, w, kind), kind, id.split(':')[1]!, id.split(':')[0]), value: draft.value, ...(name && { name: `${name} (copy)` }) }), `Copy ${id}`))
                }}
              >
                <Copy />
                Copy
              </Button>
            )}
            {!draft.gone && !newOne && (
              <Button type="button" size="sm" variant="ghost" className="hover:text-destructive" onClick={() => change({ ...draft, gone: true }, `Take out ${id}`)}>
                <Trash2 />
                Take out
              </Button>
            )}
          </span>
        </div>
        <p className="mt-0.5 text-sm text-muted-foreground">{EDITED[kind]!.says}</p>
        <p className="mt-0.5 font-mono text-xs break-all text-muted-foreground">{packPath(kind, id)}</p>
      </header>

      {stale && (
        <div role="alert" className="rounded-lg border border-hl/50 bg-hl/10 p-3 text-sm">
          <p className="font-medium">The file on disk is no longer the one this draft began from.</p>
          <p className="mt-0.5 text-muted-foreground">Someone else, another program or a save taken back changed it. The comparison before saving shows what your draft would undo.</p>
          <div className="mt-2 flex gap-2">
            <Button type="button" size="sm" variant="outline" onClick={() => edit((w) => rebased(state, w, uid), `Keep the draft of ${id}`)}>
              Keep my draft
            </Button>
            <Button type="button" size="sm" variant="outline" onClick={() => edit((w) => drop(w, uid), `Take the file’s ${id}`)}>
              Take the file’s
            </Button>
          </div>
        </div>
      )}

      {draft.gone ? (
        <div className="rounded-lg border p-3 text-sm">
          This file goes when you save.
          <Button type="button" size="sm" variant="outline" className="ml-3" onClick={() => change({ ...draft, gone: undefined, texts: Object.fromEntries(Object.entries(draft.texts).filter(([, text]) => text !== '')) }, `Keep ${id}`)}>
            <Undo2 />
            Keep it
          </Button>
          <LinesLeft known={known} draft={draft} onTake={(texts) => change({ ...draft, texts }, `Words of ${id}`)} />
        </div>
      ) : (
        <>
          <ProblemList problems={problems} title={problems.length === 1 ? 'Cantrip would refuse this file: one thing to put right' : `Cantrip would refuse this file: ${problems.length} things to put right`} />
          <ProblemList tone="note" title="Good to know" problems={verdict?.notes ?? NONE} />
          <NotePanel draft={draft} />
          <div className="grid gap-4 sm:grid-cols-2">
            <Texts known={known} draft={draft} onChange={(key, text, what) => {
              const next = { ...draft, texts: { ...draft.texts, [key]: text } }
              const first = textsOf(kind, id)[0]?.key === key
              edit((w) => {
                const named = put(w, next)
                // A new file's ID follows its name until the author gives it one of its own.
                const was = slug(known.names.get(keyOf(kind, id)) ?? '') || `new_${kind}`
                const [ns, path] = id.split(':')
                if (!newOne || !first || kind === 'pair' || !new RegExp(`^${was}(_\\d+)?$`).test(path!)) return named
                const taken = isTaken(state, drop(w, uid), kind)
                return rename(named, uid, freeId(taken, kind, text, ns), reading)
              }, what, `${uid} ${key}`)
            }} />
            <IdField draft={draft} taken={isTaken(state, drop(work, uid), kind)} onRename={(to) => edit((w) => rename(w, uid, to, reading), `ID ${to}`)} />
          </div>
          <FileForm
            key={uid}
            kind={kind}
            value={draft.value}
            problems={problems}
            notes={verdict?.notes}
            onBroken={(path, text) => setBroken(uid, path, text)}
            broken={(path) => texts?.find((t) => samePath(t.path, path))}
            onChange={(path, next, what) => next !== undefined && change({ ...draft, value: next }, what, typeof getAt(next, path) === 'object' ? undefined : toPointer(path))}
          />
        </>
      )}
    </Page>
  )
}

/** The form at the left and what it comes to at the right; under each other where there is no room. */
export function Page({ children, side }: { children: ReactNode; side?: ReactNode }) {
  return (
    <div className="mx-auto grid max-w-7xl gap-x-8 gap-y-6 p-4 xl:grid-cols-[minmax(0,1fr)_24rem]">
      <div className="min-w-0 space-y-4">{children}</div>
      {side && <aside aria-label="What it comes to" className="min-w-0 xl:sticky xl:top-4 xl:max-h-[calc(100dvh-8rem)] xl:self-start xl:overflow-y-auto">{side}</aside>}
    </div>
  )
}

function Texts({ known, draft, onChange }: { known: Known; draft: Draft; onChange(key: string, text: string, what: string): void }) {
  const lang = langOf(known.state.lang)
  return textsOf(draft.kind, draft.id).map(({ key, label, says }) => {
    const now = draft.texts[key] ?? lang[key]
    return (
      <Field key={key} path={['texts', key]} label={label} help={says}>
        {(tied) => <TextInput {...tied} disabled={langBroken(known.state.lang) !== undefined} value={typeof now === 'string' && now !== '' ? now : undefined} onChange={(v) => onChange(key, typeof v === 'string' ? v : '', label)} />}
      </Field>
    )
  })
}

/** What a file that goes leaves in the language file, and a way to take that out as well. */
function LinesLeft({ known, draft, onTake }: { known: Known; draft: Draft; onTake(texts: Draft['texts']): void }) {
  const lang = langOf(known.state.lang)
  const lines = textsOf(draft.kind, draft.id).filter(({ key }) => typeof lang[key] === 'string')
  if (lines.length === 0) return null
  const going = lines.every(({ key }) => draft.texts[key] === '')
  return (
    <div className="mt-2 text-muted-foreground">
      {going ? 'What the language file says of it goes too: ' : 'Its words stay in the language file: '}
      {lines.map(({ key }) => (
        <span key={key} className="block break-words">
          <code className="font-mono text-xs">{key}</code> “{String(lang[key])}”
        </span>
      ))}
      {!going && langBroken(known.state.lang) === undefined && (
        <Button type="button" size="sm" variant="outline" className="mt-1.5" title={LANG_FILE} onClick={() => onTake(Object.fromEntries(lines.map(({ key }) => [key, ''])))}>
          <Trash2 />
          {lines.length === 1 ? 'Take it out too' : 'Take those out too'}
        </Button>
      )}
    </div>
  )
}

/** The ID, changed when the cursor leaves the field: every file that names it follows. */
function IdField({ draft, taken, onRename }: { draft: Draft; taken(id: string): boolean; onRename(to: string): void }) {
  const [text, setText] = useState<string | null>(null)
  if (draft.base !== null)
    return (
      <Field path={['id']} label="ID" help="To give it another, copy it and take this one out: what is in a world keeps the ID it was made with.">
        {(tied) => <TextInput {...tied} value={draft.id} onChange={() => {}} disabled className="font-mono text-xs" />}
      </Field>
    )
  const typed = (text ?? draft.id).trim()
  const to = typed.includes(':') ? typed : `faetouched:${typed}`
  const wrong = text === null || to === draft.id ? undefined : !fromDataPath(dataPath(draft.kind, to)) ? 'An ID holds small letters, digits, _ . - and /, with one colon after the namespace.' : taken(to) ? `There is ${kindWord(draft.kind)} ${to} already.` : undefined
  const done = () => {
    if (!wrong && to !== draft.id) onRename(to)
    if (!wrong) setText(null)
  }
  return (
    <Field path={['id']} label="ID" problems={wrong ? [{ path: ['id'], rule: 'id', message: wrong }] : []} help="Names the file, and what is in a world keeps it: choose it before the first save.">
      {(tied) => (
        <span onBlur={done} onKeyDown={(e) => e.key === 'Enter' && done()} data-own-undo={text !== null || undefined}>
          <TextInput {...tied} value={text ?? draft.id} onChange={(v) => setText(typeof v === 'string' ? v : '')} className="font-mono text-xs" />
        </span>
      )}
    </Field>
  )
}

/** What a note from the Magic tab gave this draft, and what it could not. */
function NotePanel({ draft }: { draft: Draft }) {
  if (!draft.from) return null
  const { note, taken, left } = draft.from
  const line = (l: { label: string; text: string; where: string }, i: number) => (
    <li key={i} className="grid gap-x-3 border-t py-1 sm:grid-cols-[10rem_minmax(0,1fr)]">
      <span className="font-medium break-words">{l.label || 'No label'}</span>
      <span className="min-w-0">
        <span className="break-words whitespace-pre-wrap">{l.text}</span>
        <span className="block text-xs text-muted-foreground">{l.where}</span>
      </span>
    </li>
  )
  return (
    <section className="rounded-lg border p-3 text-sm">
      <h3 className="font-medium">
        From your note <code className="font-mono text-xs">{note}</code> in the Magic tab
      </h3>
      {left.length > 0 && (
        <>
          <p className="mt-1 text-muted-foreground">Not in the file, for you to turn into numbers and pieces (or for Cantrip to learn):</p>
          <ul className="mt-1">{left.map(line)}</ul>
        </>
      )}
      {taken.length > 0 && (
        <details className="mt-2">
          <summary className="cursor-pointer text-muted-foreground">{taken.length === 1 ? 'One line' : `${taken.length} lines`} went into the file</summary>
          <ul className="mt-1">{taken.map((l, i) => line({ ...l, where: `now in: ${l.where}` }, i))}</ul>
        </details>
      )}
      {left.length + taken.length === 0 && <p className="mt-1 text-muted-foreground">The note has a name and no fields.</p>}
    </section>
  )
}

/** One of Cantrip's own files: to look at, or to write the pack's own over it. */
function OwnFile({ known, file, onOpen, onNewPair }: { known: Known; file: { kind: Draft['kind']; id: string; value: Json; path: string } } & Pick<FileViewProps, 'onOpen' | 'onNewPair'>) {
  const { kind, id, value, path } = file
  const verdict = useMemo(() => known.reading.get(keyOf(kind, id)), [known, kind, id])
  return (
    <Page side={<Outcome kind={kind} id={id} value={value} onOpen={onOpen} onNewPair={onNewPair} />}>
      <header>
        <div className="flex flex-wrap items-center gap-3">
          <h2 className="font-heading text-xl font-semibold">{known.names.get(keyOf(kind, id)) ?? id}</h2>
          <Badge variant="secondary">{EDITED[kind]!.one}</Badge>
          <Badge variant="outline">Cantrip’s own</Badge>
          <Button
            type="button"
            size="sm"
            variant="outline"
            className="ml-auto"
            onClick={() => {
              onOpen(useEditor.getState().begin((w) => add(w, { kind, id, value }), `The pack’s own ${id}`))
            }}
          >
            Write the pack’s own over it
          </Button>
        </div>
        <p className="mt-0.5 text-sm text-muted-foreground">It lies inside the mod. A pack file of the same ID is read in its place, and this one stays as it is.</p>
        <p className="mt-0.5 font-mono text-xs break-all text-muted-foreground">{path}</p>
      </header>
      <Errors problems={verdict?.problems ?? NONE} />
      <FileForm kind={kind} value={value} problems={verdict?.problems ?? NONE} onChange={() => {}} disabled />
    </Page>
  )
}
