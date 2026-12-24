// Before a save: every file it touches, line by line as git will show it, and
// the button that does it. Nothing is written until that button is pressed.
import { useMemo, type ReactNode } from 'react'
import { Dialog } from '@base-ui/react/dialog'
import { LoaderCircle, Save } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { cn } from '@/lib/utils'
import { diffLines, foldDiff } from './diff'
import { mixedEndings } from './json-text'

export interface FileChange {
  /** From the repository's root. */
  file: string
  /** `null`: the file is new. */
  before: string | null
  /** `null`: the file goes. */
  after: string | null
}

const MARK = { same: ' ', gone: '-', new: '+' } as const

export function Compare({ change }: { change: FileChange }) {
  const lines = useMemo(() => diffLines(change.before ?? '', change.after ?? ''), [change.before, change.after])
  const folded = useMemo(() => foldDiff(lines), [lines])
  const count = (kind: 'new' | 'gone') => lines.filter((l) => l.kind === kind).length
  return (
    <figure className="overflow-hidden rounded-lg border">
      <figcaption className="flex flex-wrap items-center gap-x-3 border-b bg-muted/50 px-3 py-1.5 text-xs">
        <code className="font-mono break-all">{change.file}</code>
        <span className="ml-auto text-muted-foreground">
          {change.before === null ? 'new file' : change.after === null ? 'file goes' : ''} <span className="text-raw">+{count('new')}</span> <span className="text-destructive">−{count('gone')}</span>
        </span>
      </figcaption>
      {change.before !== null && change.after !== null && mixedEndings(change.before) && !mixedEndings(change.after) && (
        <p className="border-b px-3 py-1.5 text-xs text-muted-foreground">The lines of this file end in two ways, Windows’ and Unix’. After the save they all end alike, so git will show more lines than stand here.</p>
      )}
      <pre className="max-h-96 overflow-auto py-1 font-mono text-xs leading-relaxed" tabIndex={0} aria-label={`Changes in ${change.file}`}>
        {folded.map((l, i) =>
          l === null ? (
            <div key={i} className="px-3 text-muted-foreground select-none">
              ⋯
            </div>
          ) : (
            <div key={i} className={cn('w-max min-w-full px-3', l.kind === 'new' && 'bg-raw/15', l.kind === 'gone' && 'bg-destructive/15')}>
              <span className="inline-block w-4 text-muted-foreground select-none">{MARK[l.kind]}</span>
              {l.text}
            </div>
          ),
        )}
      </pre>
    </figure>
  )
}

interface SaveDialogProps {
  open: boolean
  onClose(): void
  title: string
  changes: readonly FileChange[]
  /** Things to know before saving that don't stop it. */
  notes?: ReactNode
  /** Why saving failed, or can't be done. */
  error?: string
  saving?: boolean
  onSave(): void
  saveLabel?: string
}

export function SaveDialog({ open, onClose, title, changes, notes, error, saving, onSave, saveLabel = 'Save' }: SaveDialogProps) {
  return (
    <Dialog.Root open={open} onOpenChange={(o) => !o && !saving && onClose()}>
      <Dialog.Portal>
        <Dialog.Backdrop className="fixed inset-0 z-50 bg-black/40" />
        <Dialog.Popup className="fixed top-1/2 left-1/2 z-50 flex max-h-[90vh] w-[min(52rem,calc(100vw-2rem))] -translate-x-1/2 -translate-y-1/2 flex-col rounded-xl border bg-popover p-5 text-popover-foreground shadow-xl outline-none">
          <Dialog.Title className="font-heading text-lg font-semibold">{title}</Dialog.Title>
          <div className="mt-3 min-h-0 flex-1 space-y-3 overflow-y-auto">
            {notes}
            {changes.length === 0 ? <p className="text-sm text-muted-foreground">Nothing is different from the file.</p> : changes.map((c) => <Compare key={c.file} change={c} />)}
          </div>
          {error && (
            <p role="alert" className="mt-3 text-sm text-destructive">
              {error}
            </p>
          )}
          <div className="mt-4 flex justify-end gap-2">
            <Button type="button" variant="ghost" disabled={saving} onClick={onClose}>
              Back to editing
            </Button>
            <Button type="button" disabled={saving || changes.length === 0} onClick={onSave}>
              {saving ? <LoaderCircle className="animate-spin" /> : <Save />}
              {saveLabel}
            </Button>
          </div>
        </Dialog.Popup>
      </Dialog.Portal>
    </Dialog.Root>
  )
}
