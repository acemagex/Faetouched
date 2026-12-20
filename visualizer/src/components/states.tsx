// The loading, empty and error states every tab shows, so they read the same
// everywhere: a quiet line while something loads, a centred note (with an
// optional way out) when there is nothing to show, and the error in full.
import type { ReactNode } from 'react'
import { LoaderCircle, TriangleAlert } from 'lucide-react'
import { cn } from '@/lib/utils'

/** A small spinner and a line of text: "Loading the mod's blocks…". */
export function Loading({ children = 'Loading…', className }: { children?: ReactNode; className?: string }) {
  return (
    <span className={cn('inline-flex items-center gap-1.5 text-sm text-muted-foreground', className)} role="status">
      <LoaderCircle className="size-3.5 animate-spin" />
      {children}
    </span>
  )
}

/**
 * Nothing to show, and why. `compact` is for a section inside a panel
 * ("None." with its reason); otherwise it fills and centres in its area.
 */
export function EmptyState({ title, children, action, compact, className }: { title: ReactNode; children?: ReactNode; action?: ReactNode; compact?: boolean; className?: string }) {
  if (compact)
    return (
      <div className={cn('text-sm text-muted-foreground', className)}>
        {title}
        {children && <span> {children}</span>}
        {action && <div className="mt-1.5">{action}</div>}
      </div>
    )
  return (
    <div className={cn('grid h-full place-items-center p-6', className)}>
      <div className="max-w-lg text-center">
        <div className="font-heading text-lg">{title}</div>
        {children && <div className="mt-1 text-sm text-muted-foreground">{children}</div>}
        {action && <div className="mt-4 flex flex-wrap justify-center gap-2">{action}</div>}
      </div>
    </div>
  )
}

/** Something failed: what, and the message as the code gave it. */
export function ErrorState({ title, message, className }: { title: ReactNode; message: string; className?: string }) {
  return (
    <div className={cn('rounded-md border border-destructive/40 bg-destructive/10 p-3 text-sm', className)} role="alert">
      <div className="flex items-center gap-1.5 font-medium text-destructive">
        <TriangleAlert className="size-4" />
        {title}
      </div>
      <pre className="mt-1 text-xs whitespace-pre-wrap text-foreground/80">{message}</pre>
    </div>
  )
}
