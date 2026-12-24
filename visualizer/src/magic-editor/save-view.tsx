// Before a save: which drafts go, every line they change, and what Cantrip
// would make of the files once just those have gone in.
import { useMemo, useState } from 'react'
import { SaveDialog } from '@/components/editor/compare'
import { kindWord, type Kind } from './data'
import { changedDrafts, staleDrafts, uidOf } from './drafts'
import { readWorld } from './rules'
import { changedTexts, changesOf, langBroken, worldOf, type Draft } from './state'
import { brokenIn, useEditor, useKnown } from './store'
import { Named } from './words'

/** Drawn anew each time it opens, so that it starts with every draft that can go. */
export function SaveView({ onClose, onSaved }: { onClose(): void; onSaved(saved: readonly Draft[]): void }) {
  const { state, work, reading } = useKnown()
  const broken = useEditor((s) => s.broken)
  const saving = useEditor((s) => s.saving)
  const error = useEditor((s) => s.saveError)
  const drafts = useMemo(() => changedDrafts(state, work), [state, work])
  const stale = useMemo(() => new Set(staleDrafts(state, work).map((d) => d.uid)), [state, work])
  const [left, setLeft] = useState<ReadonlySet<string>>(new Set())

  /** Why a draft can't go, whatever else is chosen. */
  const stops = (d: Draft): string | undefined => {
    if (stale.has(d.uid)) return 'the file changed since you began: open it and say which one holds'
    if (!d.gone && brokenIn(broken[d.uid], d.value).length > 0) return 'a box in it holds no JSON yet'
    if (langBroken(state.lang) !== undefined && Object.keys(changedTexts(state, d)).length > 0) return 'its name can’t be written: the language file has to be put right first'
    const n = d.gone ? 0 : (reading.get(uidOf(d.kind, d.id))?.problems.length ?? 0)
    return n > 0 ? `${n === 1 ? 'one thing' : `${n} things`} to put right in it` : undefined
  }
  const chosen = drafts.filter((d) => !left.has(d.uid) && !stops(d))
  const after = useMemo(() => {
    const is = readWorld(worldOf(state, chosen))
    const was = readWorld(worldOf(state))
    const mine = new Set(chosen.map((d) => uidOf(d.kind, d.id)))
    const refused = [...is].filter(([, v]) => v.problems.length > 0).map(([key, v]) => ({ key, first: v.problems[0]!.message }))
    return { own: refused.filter((r) => mine.has(r.key)), others: refused.filter((r) => !mine.has(r.key) && was.get(r.key)?.problems.length === 0) }
  }, [state, work, chosen.map((d) => d.uid).join()])
  const changes = after.own.length > 0 ? [] : changesOf(state, chosen)
  const said = (key: string) => {
    const [kind, id] = key.split(' ') as [Kind, string]
    return (
      <>
        {kindWord(kind)} <Named kind={kind} id={id} />
      </>
    )
  }

  return (
    <SaveDialog
      open
      onClose={onClose}
      title={drafts.length === 1 ? 'Save one file?' : `Save ${chosen.length} of ${drafts.length} changed files?`}
      changes={changes}
      error={error}
      saving={saving}
      saveLabel={chosen.length === 1 ? 'Save the file' : `Save ${chosen.length} files`}
      onSave={() => void useEditor.getState().save(changes, chosen).then((ok) => ok && onSaved(chosen))}
      notes={
        <>
          <ul className="divide-y rounded-lg border text-sm">
            {drafts.map((d) => {
              const why = stops(d)
              return (
                <li key={d.uid} className="flex flex-wrap items-center gap-x-2 px-3 py-1.5">
                  <label className="flex min-w-0 items-center gap-2">
                    <input
                      type="checkbox"
                      className="size-4 accent-primary"
                      disabled={why !== undefined || saving}
                      checked={chosen.includes(d)}
                      onChange={(e) => setLeft(new Set(e.target.checked ? [...left].filter((u) => u !== d.uid) : [...left, d.uid]))}
                    />
                    <span className="text-muted-foreground">{kindWord(d.kind)}</span>
                    <Named kind={d.kind} id={d.id} className="min-w-0 break-words" />
                  </label>
                  <span className={why ? 'text-destructive' : 'text-hl'}>{why ?? (d.gone ? 'goes' : d.base === null ? 'new' : '')}</span>
                </li>
              )
            })}
          </ul>
          {after.own.length > 0 && (
            <div role="alert" className="rounded-lg border border-destructive/40 bg-destructive/10 p-3 text-sm">
              <p className="font-medium text-destructive">These files need one you have left out:</p>
              <ul className="mt-1">
                {after.own.map((r) => (
                  <li key={r.key}>
                    {said(r.key)}: {r.first}
                  </li>
                ))}
              </ul>
            </div>
          )}
          {after.own.length === 0 && after.others.length > 0 && (
            <div className="rounded-lg border border-hl/40 bg-hl/10 p-3 text-sm">
              <p className="font-medium">You can save, but Cantrip would then refuse these files, which it reads now:</p>
              <ul className="mt-1">
                {after.others.slice(0, 12).map((r) => (
                  <li key={r.key}>
                    {said(r.key)}: {r.first}
                  </li>
                ))}
                {after.others.length > 12 && <li>and {after.others.length - 12} more.</li>}
              </ul>
            </div>
          )}
        </>
      }
    />
  )
}
