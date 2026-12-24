// Everything wrong with a file in one list: a click leads to the field. The
// list is complete even where a problem's own place is not drawn.
import { TriangleAlert } from 'lucide-react'
import { cn } from '@/lib/utils'
import { goTo } from './controls'
import { keyWords } from './form'
import type { Path } from './pointer'
import type { Problem } from './schema'

/** `cast / on hit / 1 / amount`: list entries count from 1, as people do. */
export const placeWords = (path: Path): string => path.map((s) => (typeof s === 'number' ? String(s + 1) : keyWords(s).toLowerCase())).join(' / ')

export function ProblemList({ problems, title, tone = 'error', onGo = goTo, className }: { problems: readonly Problem[]; title?: string; tone?: 'error' | 'note'; onGo?(path: Path): void; className?: string }) {
  if (problems.length === 0) return null
  const error = tone === 'error'
  return (
    <section className={cn('rounded-lg border p-3 text-sm', error ? 'border-destructive/40 bg-destructive/10' : 'border-hl/40 bg-hl/10', className)}>
      <h3 className={cn('flex items-center gap-1.5 font-medium', error ? 'text-destructive' : 'text-foreground')}>
        <TriangleAlert className="size-4" aria-hidden />
        {title ?? (problems.length === 1 ? 'One thing to put right before saving' : `${problems.length} things to put right before saving`)}
      </h3>
      <ul className="mt-1.5 space-y-0.5">
        {problems.map((p, i) => (
          <li key={i}>
            <button type="button" className="w-full rounded px-1 text-left outline-none hover:bg-foreground/5 focus-visible:ring-3 focus-visible:ring-ring/50" onClick={() => onGo(p.path)}>
              {p.path.length > 0 && <span className="text-muted-foreground">{placeWords(p.path)}: </span>}
              {p.message}
            </button>
          </li>
        ))}
      </ul>
    </section>
  )
}
