// The recipe detail panel, shared by the machines tab and the recipe tree:
// inputs and outputs with every alternative, time, adapter, the recipe's own
// JSON. Each tab passes its own close and recipe-type actions, and any extra
// buttons as children.
import { useEffect, useState, type ReactNode } from 'react'
import { loadRawRecipe, recipeTitle, usePack } from '@/lib/data'
import type { Recipe } from '@/shared/data'
import { recipeKey, typeKey } from '@/shared/keys'
import { Badge } from '@/components/ui/badge'
import { SlotRow } from '@/components/slot'
import { EntryHeader } from '@/components/entry-header'
import { Loading } from '@/components/states'

function RawJson({ id }: { id: string }) {
  const [raw, setRaw] = useState<string>()
  useEffect(() => {
    let live = true
    setRaw(undefined)
    loadRawRecipe(id).then((j) => live && setRaw(JSON.stringify(j, null, 2)))
    return () => {
      live = false
    }
  }, [id])
  if (raw === undefined) return <Loading className="text-xs">Loading the recipe's JSON…</Loading>
  return <pre className="max-h-80 overflow-auto rounded bg-muted p-2 text-[11px]">{raw}</pre>
}

export function RecipeDetail({
  recipe,
  onClose,
  onShowType,
  children,
}: {
  recipe: Recipe
  onClose(): void
  /** Opens the recipe's type (the badge is a link when given). */
  onShowType?(): void
  /** Extra actions, shown under the inputs and outputs. */
  children?: ReactNode
}) {
  const pack = usePack()
  const extras = Object.entries(recipe.extras).filter(([k]) => !['pattern', 'key', 'steps'].includes(k))
  const pattern = recipe.extras.pattern as string[] | undefined
  return (
    <aside className="flex w-[26rem] shrink-0 flex-col overflow-y-auto border-l bg-card/40">
      <EntryHeader entry={recipeKey(recipe.id)} title={recipeTitle(pack, recipe)} id={recipe.id} onClose={onClose} />
      <div className="p-4 pt-3">
        <div className="flex flex-wrap gap-1">
          <Badge data-entry={typeKey(recipe.type)} variant="secondary" className={onShowType && 'cursor-pointer'} onClick={onShowType} title={onShowType && 'Show this recipe type'}>
            {recipe.type}
          </Badge>
          {recipe.serializer !== recipe.type && <Badge variant="outline" title="serializer">{recipe.serializer}</Badge>}
          <Badge variant={recipe.adapter === 'generic' ? 'destructive' : 'outline'} title="the adapter that read this recipe">
            {recipe.adapter} adapter
          </Badge>
          {!recipe.inScope && <Badge variant="outline">outside scope</Badge>}
          {recipe.time !== undefined && <Badge variant="outline">{recipe.time / 20}s ({recipe.time} ticks)</Badge>}
        </div>

        <h3 className="mt-5 text-xs font-medium tracking-wide text-muted-foreground uppercase">Inputs</h3>
        {recipe.inputs.length ? recipe.inputs.map((s, i) => <SlotRow key={i} slot={s} />) : <p className="text-sm text-muted-foreground">None listed (the recipe's code decides).</p>}
        {pattern && <pre className="mt-1 w-fit rounded bg-muted px-2 py-1 font-mono text-xs leading-tight">{pattern.join('\n')}</pre>}

        <h3 className="mt-4 text-xs font-medium tracking-wide text-muted-foreground uppercase">Outputs</h3>
        {recipe.outputs.length ? recipe.outputs.map((s, i) => <SlotRow key={i} slot={s} />) : <p className="text-sm text-muted-foreground">None listed.</p>}

        {extras.length > 0 && (
          <>
            <h3 className="mt-4 text-xs font-medium tracking-wide text-muted-foreground uppercase">Details</h3>
            <dl className="mt-1 grid grid-cols-[auto_1fr] gap-x-3 gap-y-1 text-sm">
              {extras.map(([k, v]) => (
                <div key={k} className="contents">
                  <dt className="text-muted-foreground">{k.replace(/_/g, ' ')}</dt>
                  <dd className="truncate font-mono text-xs">{typeof v === 'string' ? v : JSON.stringify(v)}</dd>
                </div>
              ))}
            </dl>
          </>
        )}

        {children && <div className="mt-4 flex flex-wrap gap-2">{children}</div>}

        <h3 className="mt-5 mb-1 text-xs font-medium tracking-wide text-muted-foreground uppercase">Recipe JSON (as the game encodes it)</h3>
        <RawJson id={recipe.id} />
      </div>
    </aside>
  )
}
