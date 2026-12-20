// The head of whatever is selected, the same in every tab: the name as an
// entry (right-click for its links), its ID with a copy button, a line of
// details, and a close button (Esc closes it too, see src/lib/shortcuts.ts).
import type { ReactNode } from 'react'
import { Copy, X } from 'lucide-react'
import { cn } from '@/lib/utils'
import { copyToClipboard } from '@/lib/jump'
import { Button } from '@/components/ui/button'

export function EntryHeader({
  entry,
  title,
  id,
  after,
  children,
  onClose,
  className,
}: {
  /** The global key the title opens a menu for. */
  entry: string
  title: ReactNode
  /** The ID shown and copied; tags with their `#`. */
  id: string
  /** Shown beside the title: version, badges. */
  after?: ReactNode
  /** Lines under the ID. */
  children?: ReactNode
  onClose?(): void
  className?: string
}) {
  return (
    <div className={cn('flex items-start gap-2 border-b p-4', className)}>
      <div className="min-w-0 flex-1">
        <div className="flex flex-wrap items-baseline gap-x-2 gap-y-1">
          <h2 data-entry={entry} className="font-heading text-xl leading-tight font-medium">
            {title}
          </h2>
          {after}
        </div>
        <div className="mt-0.5 flex min-w-0 items-center gap-1 font-mono text-xs text-muted-foreground">
          <span className="truncate" title={id}>
            {id}
          </span>
          <Button variant="ghost" size="icon-xs" title="Copy ID" onClick={() => copyToClipboard(id)}>
            <Copy />
          </Button>
        </div>
        {children && <div className="mt-1 text-xs text-muted-foreground">{children}</div>}
      </div>
      {onClose && (
        <Button variant="ghost" size="icon-sm" className="-mt-1 -mr-1 shrink-0" onClick={onClose} title="Close (Esc)">
          <X />
        </Button>
      )}
    </div>
  )
}

/** A panel section's small heading, the same everywhere. */
export function SectionTitle({ children, className }: { children: ReactNode; className?: string }) {
  return <h3 className={cn('text-xs font-medium tracking-wide text-muted-foreground uppercase', className)}>{children}</h3>
}
