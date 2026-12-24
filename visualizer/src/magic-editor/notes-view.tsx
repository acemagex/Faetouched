// The notes of the Magic tab, each one click from being a draft. The tab's own
// file is only read here.
import { useEffect } from 'react'
import { ArrowRight, FilePlus2 } from 'lucide-react'
import { EmptyState, ErrorState, Loading } from '@/components/states'
import { Button } from '@/components/ui/button'
import { useMagicStore } from '@/lib/magic-store'
import { SECTION_KEYS, SECTION_META, type MagicEntry } from '@/shared/magic'
import type { Kind } from './data'
import { aKind } from './form'
import { add, isTaken } from './drafts'
import { BECOMES, draftFromNote } from './notes'
import { Go } from './outcome'
import { useEditor, useKnown } from './store'
import { Named } from './words'

export function Notes({ onOpen, onMagicTab }: { onOpen(uid: string): void; onMagicTab(): void }) {
  const known = useKnown()
  const { state, work, world, names } = known
  const status = useMagicStore((s) => s.status)
  const error = useMagicStore((s) => s.loadError)
  const view = useMagicStore((s) => s.view)
  useEffect(() => void useMagicStore.getState().load(), [])
  if (status === 'broken' || status === 'error')
    return (
      <div className="p-4">
        <ErrorState title="The Magic tab’s notes can’t be read." message={error ?? ''} />
      </div>
    )
  if (!view) return <EmptyState title={<Loading>Reading your notes…</Loading>} />
  const sections = SECTION_KEYS.filter((k) => view.sections[k].entries.length > 0)
  if (sections.length === 0)
    return (
      <EmptyState
        title="No notes yet"
        action={
          <Button type="button" variant="outline" size="sm" onClick={onMagicTab}>
            Go to the Magic tab
          </Button>
        }
      >
        What you write in the Magic tab comes up here, and one click makes a draft of it. The note itself stays as it is.
      </EmptyState>
    )
  const make = (entry: MagicEntry, kind: Kind) => {
    const made = add(work, draftFromNote(world, names, entry, kind, isTaken(state, work, kind)))
    useEditor.getState().edit(() => made.work, `Draft from ${entry.name}`)
    onOpen(made.uid)
  }
  return (
    <div className="mx-auto max-w-4xl space-y-5 p-4">
      <header>
        <h2 className="font-heading text-xl font-semibold">Your notes</h2>
        <p className="mt-0.5 text-sm text-muted-foreground">
          One click makes a draft. A line goes into the file only where its label is one of the file’s fields and its text is what that field holds; every other line stands beside the draft, word for word. The notes stay as they are.
        </p>
      </header>
      {sections.map((k) => (
        <section key={k} aria-label={SECTION_META[k].label}>
          <h3 className="font-heading text-lg font-semibold">{SECTION_META[k].label}</h3>
          <ul className="mt-1 divide-y rounded-lg border">
            {view.sections[k].entries.map((e) => {
              const [first, ...others] = BECOMES[k]
              const drafts = work.drafts.filter((d) => d.from?.note === e.id)
              return (
                <li key={e.id} className="flex flex-wrap items-center gap-x-3 gap-y-1 p-2.5">
                  <div className="min-w-0 flex-1 basis-60">
                    <p className="font-medium break-words">{e.name}</p>
                    <p className="truncate text-xs text-muted-foreground">{e.fields.map((f) => [f.label, f.text].filter(Boolean).join(': ')).join(' · ') || 'A name and nothing else.'}</p>
                    {drafts.map((d) => (
                      <p key={d.uid} className="text-xs">
                        <ArrowRight className="mr-1 inline size-3 text-muted-foreground" aria-hidden />
                        <Go onClick={() => onOpen(d.uid)}>
                          <Named kind={d.kind} id={d.id} />
                        </Go>
                      </p>
                    ))}
                  </div>
                  <span className="flex flex-wrap gap-1.5">
                    <Button type="button" size="sm" variant="outline" onClick={() => make(e, first!)}>
                      <FilePlus2 />
                      Make {aKind(first!)}
                    </Button>
                    {others.map((kind) => (
                      <Button key={kind} type="button" size="sm" variant="ghost" onClick={() => make(e, kind)}>
                        or {aKind(kind)}
                      </Button>
                    ))}
                  </span>
                </li>
              )
            })}
          </ul>
        </section>
      ))}
    </div>
  )
}
