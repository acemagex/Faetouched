// The Magic editor: the files at the left, the open one (or the bench, the
// notes, the help) beside them. src/router.tsx shows it at /magic-editor.
import { useCallback, useEffect, useState } from 'react'
import { getRouteApi } from '@tanstack/react-router'
import { CircleHelp, FlaskConical, Save, StickyNote } from 'lucide-react'
import { undoKeys, UndoButtons } from '@/components/editor/history-hook'
import { LastSaves } from '@/components/editor/saves-view'
import { EmptyState, ErrorState, Loading } from '@/components/states'
import { Button } from '@/components/ui/button'
import { cn } from '@/lib/utils'
import { Bench } from './bench-view'
import { full, kindWord, type Kind } from './data'
import { add, changedDrafts, fromUid, isTaken, touched, uidOf } from './drafts'
import { FileList } from './file-list'
import { FileView } from './file-view'
import { Help } from './help'
import { emptyFile, freeId } from './notes'
import { Notes } from './notes-view'
import { SaveView } from './save-view'
import { langBroken, LANG_FILE } from './state'
import { useEditor, useKnown, watchWindows } from './store'

const route = getRouteApi('/magic-editor')

const VIEWS = [
  { key: 'staff', label: 'Staff bench', icon: FlaskConical },
  { key: 'notes', label: 'Your notes', icon: StickyNote },
  { key: 'help', label: 'How this works', icon: CircleHelp },
] as const

export function MagicEditorTab() {
  useEffect(watchWindows, [])
  const status = useEditor((s) => s.status)
  const error = useEditor((s) => s.error)
  const has = useEditor((s) => s.state !== null)
  useEffect(() => {
    const load = () => void useEditor.getState().load()
    load()
    // Files may have changed while the window was away: a pull, another program.
    window.addEventListener('focus', load)
    return () => window.removeEventListener('focus', load)
  }, [])
  if (status === 'absent') return <EmptyState title="The editor needs the dev server.">It reads and writes the pack’s own files. Start the visualizer with npm run dev and open it there.</EmptyState>
  if (status === 'error')
    return (
      <div className="p-4">
        <ErrorState title="Cantrip’s files can’t be read." message={error ?? ''} />
      </div>
    )
  if (!has) return <EmptyState title={<Loading>Reading Cantrip’s files…</Loading>} />
  return <Editor />
}

function Editor() {
  const known = useKnown()
  const { state, work, world, names } = known
  const unkept = useEditor((s) => s.unkept)
  const langWhy = langBroken(state.lang)
  const history = useEditor((s) => s.history)
  const savedAt = useEditor((s) => s.savedAt)
  const { open = 'help' } = route.useSearch()
  const navigate = route.useNavigate()
  const [saving, setSaving] = useState(false)
  const show = useCallback((to: string) => void navigate({ search: (prev) => ({ ...prev, open: to }) }), [navigate])

  const step = useCallback(
    (way: 'undo' | 'redo') => {
      const was = useEditor.getState().history.now
      useEditor.getState()[way]()
      const now = useEditor.getState().history.now
      const uid = touched(state, was, now)
      if (!uid) return
      // A file that is no draft any more shows as it is on disk; a new one is gone.
      show(uid !== 'staff' && !now.drafts.some((d) => d.uid === uid) && !fromUid(uid) ? 'help' : uid)
    },
    [show, state],
  )
  const steps = { undo: () => step('undo'), redo: () => step('redo') }
  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      if (document.querySelector('[role="dialog"]')) return
      undoKeys({ undo: () => step('undo'), redo: () => step('redo') })(e as unknown as React.KeyboardEvent)
    }
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  }, [step])

  const make = (kind: Kind, start: Record<string, string> = {}, name = '') => {
    show(useEditor.getState().begin((w) => add(w, { kind, id: freeId(isTaken(state, w, kind), kind, name), value: { ...emptyFile(world, kind), ...start } }), `New ${kindWord(kind)}`))
  }
  const newPair = (spell: string, glyph: string) => make('pair', { spell, glyph }, `${full(spell).split(':')[1]} ${full(glyph).split(':')[1]}`)

  const changed = changedDrafts(state, work)
  const is = work.drafts.find((d) => d.uid === open || uidOf(d.kind, d.id) === open)?.uid ?? open
  const at = open !== 'staff' && open !== 'notes' && open !== 'help' ? is : undefined
  const title = at && (names.get(at) ?? at)
  return (
    <div className="flex h-full min-h-0 flex-col">
      <div className="flex flex-wrap items-center gap-2 border-b px-3 py-1.5">
        <h1 className="mr-2 font-heading text-lg leading-tight font-semibold" title={title}>
          Magic editor
        </h1>
        {VIEWS.map((v) => (
          <Button key={v.key} type="button" size="sm" variant={open === v.key ? 'secondary' : 'ghost'} aria-current={open === v.key ? 'page' : undefined} onClick={() => show(v.key)}>
            <v.icon />
            {v.label}
          </Button>
        ))}
        <span className="ml-auto flex items-center gap-2">
          <span role="status" className="text-xs text-muted-foreground">
            {changed.length > 0 ? `${changed.length === 1 ? 'One file' : `${changed.length} files`} not saved` : savedAt ? `Saved · ${new Date(savedAt).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })}` : ''}
          </span>
          <LastSaves
            at="/__magic-editor"
            onBack={async () => {
              await useEditor.getState().load()
              useEditor.setState({ savedAt: undefined })
            }}
          />
          <UndoButtons history={history} {...steps} />
          <Button
            type="button"
            size="sm"
            disabled={changed.length === 0}
            onClick={() => {
              useEditor.getState().clearSaveError()
              setSaving(true)
            }}
          >
            <Save />
            Compare and save
          </Button>
        </span>
      </div>
      {(langWhy || unkept) && (
        <div role="alert" className="space-y-1 border-b border-destructive/40 bg-destructive/10 px-3 py-1.5 text-sm">
          {langWhy && (
            <p>
              The pack’s language file can’t be worked on, so no name can be changed until it is put right: <code className="font-mono text-xs break-all">{LANG_FILE}</code>. {langWhy}
            </p>
          )}
          {unkept && <p>This browser has no room to keep your drafts, so they last only as long as this page: save before you close it.</p>}
        </div>
      )}
      <div className="flex min-h-0 flex-1 flex-col md:flex-row">
        <FileList open={at} onOpen={show} onNew={make} className={cn('max-h-56 shrink-0 border-b md:max-h-none md:w-72 md:border-r md:border-b-0')} />
        <div key={at ?? open} className="min-h-0 min-w-0 flex-1 overflow-y-auto">
          {at ? (
            <FileView uid={at} onOpen={show} onNewPair={newPair} />
          ) : open === 'staff' ? (
            <Bench onOpen={show} onNewPair={newPair} />
          ) : open === 'notes' ? (
            <Notes onOpen={show} onMagicTab={() => void navigate({ to: '/magic' })} />
          ) : (
            <Help onOpen={show} onView={show} />
          )}
        </div>
      </div>
      {saving && (
        <SaveView
          onClose={() => setSaving(false)}
          onSaved={(saved) => {
            setSaving(false)
            // The open draft is a file now, or gone.
            const mine = saved.find((d) => d.uid === at)
            if (mine) show(mine.gone ? 'help' : uidOf(mine.kind, mine.id))
          }}
        />
      )}
    </div>
  )
}
