// Small pieces the Garden tab's panels share: a plant's picture, a field with its message, a number box and a dialog.
import { useEffect, useId, useState, type ReactNode } from 'react'
import { Dialog } from '@base-ui/react/dialog'
import { TriangleAlert, X } from 'lucide-react'
import { cn } from '@/lib/utils'
import { usePicture } from '@/lib/plant-art'
import type { Look } from '@/shared/garden/looks'
import type { Problem } from '@/shared/garden/defs'
import { Button } from '@/components/ui/button'

export const CONTROL =
  'w-full min-w-0 rounded-lg border border-input bg-transparent px-2.5 py-1 text-sm transition-colors outline-none placeholder:text-muted-foreground focus-visible:border-ring focus-visible:ring-3 focus-visible:ring-ring/50 disabled:opacity-50 aria-invalid:border-destructive dark:bg-input/30 [&>option]:bg-popover'

/** A drawing of a plant or a weed as the game would show it; a plain spot where none can be made. */
export function Drawing({ looks, alt, className }: { looks: readonly Look[] | null; alt: string; className?: string }) {
  const url = usePicture(looks)
  if (typeof url === 'string') return <img src={url} alt={alt} draggable={false} className={cn('pointer-events-none select-none', className)} />
  return (
    <span className={cn('grid place-items-center', className)} role="img" aria-label={alt}>
      {url === null && <span className="size-1/3 rounded-full border-2 border-dashed border-muted-foreground/60" />}
    </span>
  )
}

export function Messages({ problems, warnings = [], id }: { problems: readonly string[]; warnings?: readonly string[]; id?: string }) {
  if (!problems.length && !warnings.length) return null
  return (
    <ul id={id} className="mt-1 space-y-0.5 text-xs">
      {problems.map((p) => (
        <li key={p} className="flex gap-1 text-destructive">
          <TriangleAlert className="mt-0.5 size-3 shrink-0" />
          {p}
        </li>
      ))}
      {warnings.map((p) => (
        <li key={p} className="flex gap-1 text-foreground/80">
          <TriangleAlert className="mt-0.5 size-3 shrink-0 text-hl" />
          {p}
        </li>
      ))}
    </ul>
  )
}

/** What the reader says at one field, as refusals and warnings. */
export interface Said {
  problems: string[]
  warnings: string[]
}
export const saidAt = (findings: readonly (Problem & { refused: boolean })[], field: string): Said => ({
  problems: findings.filter((f) => f.refused && f.field === field).map((f) => f.message),
  warnings: findings.filter((f) => !f.refused && f.field === field).map((f) => f.message),
})

export function Field({ label, unit, help, said, changed, children }: { label: string; unit?: string; help?: ReactNode; said?: Said; changed?: boolean; children: (a: { id: string; 'aria-invalid'?: true; 'aria-describedby'?: string }) => ReactNode }) {
  const id = useId()
  const wrong = said !== undefined && said.problems.length > 0
  return (
    <div>
      <label htmlFor={id} className="flex items-baseline gap-1.5 text-sm font-medium">
        {label}
        {unit && <span className="text-xs font-normal text-muted-foreground">{unit}</span>}
        {changed && <span className="size-1.5 self-center rounded-full bg-hl" title="Changed, not saved yet" />}
      </label>
      <div className="mt-1">{children({ id, ...(wrong ? { 'aria-invalid': true as const, 'aria-describedby': `${id}-said` } : {}) })}</div>
      {said && <Messages id={`${id}-said`} problems={said.problems} warnings={said.warnings} />}
      {help && <p className="mt-1 text-xs text-muted-foreground">{help}</p>}
    </div>
  )
}

/**
 * A number typed as text. What is no number stays in the box with a word about it, and the file keeps the last number;
 * leaving the box puts that number back.
 */
export function NumberBox({ value, onNumber, className, ...rest }: { value: number | undefined; onNumber: (n: number) => void; className?: string; id?: string; 'aria-invalid'?: true; 'aria-describedby'?: string; 'aria-label'?: string }) {
  const shown = value === undefined ? '' : String(value)
  const [draft, setDraft] = useState<string | null>(null)
  // undo, or another plant: the file's number again
  useEffect(() => setDraft((d) => (d !== null && Number(d) === value ? d : null)), [value])
  const text = draft ?? shown
  const no = draft !== null && (draft.trim() === '' || !Number.isFinite(Number(draft)))
  return (
    <>
      <input
        {...rest}
        {...(no ? { 'aria-invalid': true as const } : {})}
        type="text"
        inputMode="decimal"
        value={text}
        className={cn(CONTROL, 'tabular-nums', className)}
        onChange={(e) => {
          const t = e.target.value.replace(',', '.')
          setDraft(t)
          if (t.trim() !== '' && Number.isFinite(Number(t))) onNumber(Number(t))
        }}
        onBlur={() => setDraft(null)}
      />
      {no && <p className="mt-1 text-xs text-destructive">{draft!.trim() === '' ? 'A number is needed here' : `“${draft}” is no number`}; the plant keeps {shown === '' ? 'none' : shown}.</p>}
    </>
  )
}

export function Modal({ open, onClose, title, children, wide }: { open: boolean; onClose: () => void; title: ReactNode; children: ReactNode; wide?: boolean }) {
  return (
    <Dialog.Root open={open} onOpenChange={(o) => !o && onClose()}>
      <Dialog.Portal>
        <Dialog.Backdrop className="fixed inset-0 z-50 bg-background/60 backdrop-blur-[2px] transition-opacity data-ending-style:opacity-0 data-starting-style:opacity-0" />
        <Dialog.Popup
          className={cn(
            'fixed top-[8vh] left-1/2 z-50 flex max-h-[84vh] -translate-x-1/2 flex-col rounded-xl border bg-popover p-5 text-popover-foreground shadow-2xl transition-[opacity,transform] data-ending-style:scale-[0.98] data-ending-style:opacity-0 data-starting-style:scale-[0.98] data-starting-style:opacity-0',
            wide ? 'w-[min(60rem,calc(100vw-2rem))]' : 'w-[min(28rem,calc(100vw-2rem))]',
          )}
        >
          <div className="mb-3 flex items-start gap-3">
            <Dialog.Title className="font-heading text-lg font-semibold break-words">{title}</Dialog.Title>
            <Dialog.Close render={<Button variant="ghost" size="icon-sm" className="ml-auto" aria-label="Close" title="Close" />}>
              <X />
            </Dialog.Close>
          </div>
          {children}
        </Dialog.Popup>
      </Dialog.Portal>
    </Dialog.Root>
  )
}
