// The professions tab (B-040; knowledge/systems/profession-principles.md, "The quest
// visualizer tab"): the professions design, theorycraft with nothing in game
// yet, as the quest book would hold it and in five views of its structure.
// Every view selects into one detail panel; the URL holds view and selection.
import { usePack } from '@/lib/data'
import { cn } from '@/lib/utils'
import { VIEWS, VIEW_LABEL } from '@/lib/professions'
import { EmptyState, ErrorState } from '@/components/states'
import { Badge } from '@/components/ui/badge'
import { useQuests } from '@/components/prof-bits'
import { ProfessionDetail } from '@/components/profession-detail'
import { QuestBook } from '@/tabs/professions-book'
import { PairMatrix, TierLanes } from '@/tabs/professions-design'
import { Ladders, Materials, Milestones } from '@/tabs/professions-lists'

export function ProfessionsTab() {
  const pack = usePack()
  const { search, set } = useQuests()
  const ix = pack.prof
  if (pack.profError) return <ErrorState className="m-4" title="The professions data didn't load" message={pack.profError} />
  if (!ix)
    return (
      <EmptyState title="No professions data yet">
        Run <code>npm run data:professions</code> (or <code>npm run data</code>) in <code>visualizer/</code>, then reload.
      </EmptyState>
    )
  const view = search.view ?? 'book'
  const f = ix.file
  return (
    <div className="flex h-full flex-col">
      <div className="flex flex-wrap items-center gap-1 border-b px-3 py-1.5">
        {VIEWS.map((v) => (
          <button
            key={v}
            type="button"
            onClick={() => set({ view: v })}
            className={cn('rounded-md px-2.5 py-1 text-sm text-muted-foreground hover:bg-muted hover:text-foreground', v === view && 'bg-muted font-medium text-foreground')}
          >
            {VIEW_LABEL[v]}
          </button>
        ))}
        <span className="ml-3 text-xs text-muted-foreground">
          {f.primaries.length} primaries · {f.chains.filter((c) => c.kind === 'pair').length} pairs · {f.chains.filter((c) => c.kind === 'trio').length} trios · {f.materials.length} materials · design only, nothing in game yet
        </span>
        <span className="ml-auto flex items-center gap-1.5">
          {f.missing.length > 0 && (
            <Badge variant="outline" className="border-hl text-hl" title={`Not found when the data was built:\n${f.missing.join('\n')}`}>
              {f.missing.length} design file{f.missing.length > 1 ? 's' : ''} missing
            </Badge>
          )}
          {f.warnings.length > 0 && (
            <Badge variant="destructive" title={f.warnings.join('\n')}>
              {f.warnings.length} design warning{f.warnings.length > 1 ? 's' : ''}
            </Badge>
          )}
        </span>
      </div>
      <div className="flex min-h-0 flex-1">
        <div className="min-w-0 flex-1 overflow-auto">
          {view === 'book' && <QuestBook ix={ix} />}
          {view === 'matrix' && <PairMatrix ix={ix} />}
          {view === 'lanes' && <TierLanes ix={ix} />}
          {view === 'ladders' && <Ladders ix={ix} />}
          {view === 'milestones' && <Milestones ix={ix} />}
          {view === 'materials' && <Materials ix={ix} />}
        </div>
        {search.sel && (
          <aside className="w-[27rem] shrink-0 overflow-y-auto border-l bg-card/40">
            <ProfessionDetail ix={ix} k={search.sel} inBook={view === 'book'} />
          </aside>
        )}
      </div>
    </div>
  )
}
