// The plants of the garden, by tier, with what is wrong or new marked; and the way to a new one.
import { useId, useState } from 'react'
import { CircleAlert, Plus, Search, Sprout, X } from 'lucide-react'
import { CONTROL, Errors, IconButton } from '@/components/editor/controls'
import { isObject, sameJson, type JsonObject } from '@/components/editor/pointer'
import { Badge } from '@/components/ui/badge'
import { Button } from '@/components/ui/button'
import { cn } from '@/lib/utils'
import { LookPicture, lookOf, useDesk } from './desk'
import { addExamples, EXAMPLES } from './examples'
import { addPlant, fileNameFrom, fileNameProblem, PACK, shownName, type Garden } from './garden'
import { under } from './problems'

const tierOfPlant = (g: Garden, name: string): number | null => {
  const v = g.species[name]
  return isObject(v) && typeof v.tier === 'number' ? v.tier : null
}

/** `saved`: the garden as the files have it, to mark what is new. `taken`: files that stand there and can't be read. */
export function PlantList({ saved, taken }: { saved: Garden; taken: readonly string[] }) {
  const { garden, checked, opened, open, change } = useDesk()
  const [filter, setFilter] = useState('')
  const [making, setMaking] = useState(false)
  const words = filter.toLowerCase().split(/\s+/).filter(Boolean)
  const all = Object.keys(garden.species).map((name) => ({ name, shown: shownName(PACK, garden, name), tier: tierOfPlant(garden, name) }))
  const shown = all.filter((p) => words.every((w) => p.shown.toLowerCase().includes(w) || p.name.includes(w)))
  const tiers = [...new Set(shown.map((p) => p.tier))].toSorted((a, b) => (a ?? 99) - (b ?? 99))
  const missing = EXAMPLES.filter((e) => !(e.file in garden.species)).length
  return (
    <div className="flex min-h-0 flex-col">
      <div className="space-y-2 border-b p-3">
        <div className="relative" data-own-undo>
          <Search className="pointer-events-none absolute top-1/2 left-2.5 size-3.5 -translate-y-1/2 text-muted-foreground" />
          <input data-search type="search" aria-label="Find a plant" placeholder={`Find among ${all.length} plants`} className={cn(CONTROL, 'h-8 pl-8')} value={filter} onChange={(e) => setFilter(e.target.value)} />
        </div>
        {making ? (
          <NewPlant taken={taken} onDone={() => setMaking(false)} />
        ) : (
          <div className="flex flex-wrap gap-1.5">
            <Button size="sm" variant="outline" onClick={() => setMaking(true)}>
              <Plus />
              New plant
            </Button>
            {missing > 0 && (
              <Button size="sm" variant="ghost" title="Three plants named Example, with the pair that breeds the third. They are only a start: rename them, change them or take them out." onClick={() => (change((g) => addExamples(PACK, g), 'Add the examples'), open(EXAMPLES[0].file))}>
                Add examples
              </Button>
            )}
          </div>
        )}
      </div>
      <nav aria-label="Plants" className="relative min-h-0 flex-1 overflow-y-auto p-2">
        {shown.length === 0 && <p className="p-2 text-sm text-muted-foreground">{all.length === 0 ? 'No plants yet.' : 'No plant has that name.'}</p>}
        {tiers.map((tier) => (
          <section key={String(tier)} className="mb-2">
            <h3 className="px-2 py-1 text-xs font-medium text-muted-foreground">{tier === null ? 'No tier' : `Tier ${tier}`}</h3>
            <ul>
              {shown
                .filter((p) => p.tier === tier)
                .toSorted((a, b) => a.shown.localeCompare(b.shown))
                .map((p) => (
                  <li key={p.name}>
                    <PlantRow name={p.name} shown={p.shown} open={opened === p.name} wrong={under(checked.problems, ['species', p.name]).length + under(checked.problems, ['names', p.name]).length} isNew={!(p.name in saved.species)} changed={!sameJson(saved.species[p.name], garden.species[p.name]) || shownName(PACK, saved, p.name) !== p.shown} />
                  </li>
                ))}
            </ul>
          </section>
        ))}
      </nav>
    </div>
  )
}

function PlantRow({ name, shown, open, wrong, isNew, changed }: { name: string; shown: string; open: boolean; wrong: number; isNew: boolean; changed: boolean }) {
  const desk = useDesk()
  return (
    <button
      type="button"
      aria-current={open || undefined}
      onClick={() => desk.open(name)}
      className={cn('flex w-full items-center gap-2 rounded-md px-2 py-1 text-left text-sm outline-none hover:bg-muted focus-visible:ring-3 focus-visible:ring-ring/50', open && 'bg-muted font-medium shadow-[inset_2px_0_0_var(--hl)]')}
    >
      <span className="size-7 shrink-0">
        <LookPicture look={lookOf(desk, name, 3)} />
      </span>
      <span className="min-w-0 flex-1 truncate">{shown}</span>
      {isNew ? <Badge variant="secondary">new</Badge> : changed && <Badge variant="secondary">changed</Badge>}
      {wrong > 0 && (
        <span className="flex items-center gap-0.5 text-xs text-destructive">
          <CircleAlert className="size-3.5" aria-hidden />
          {wrong}
          <span className="sr-only">to put right</span>
        </span>
      )}
    </button>
  )
}

function NewPlant({ taken, onDone }: { taken: readonly string[]; onDone(): void }) {
  const { garden, open, opened, change } = useDesk()
  const id = useId()
  const [name, setName] = useState('')
  const [typed, setTyped] = useState<string>()
  const [like, setLike] = useState(opened ? `plant ${opened}` : `example ${EXAMPLES[0].file}`)
  const file = typed ?? fileNameFrom(name)
  const wrong = taken.includes(file) ? 'There is a file of this name already, which can\'t be read.' : fileNameProblem(garden, file)
  const plants = Object.keys(garden.species).toSorted()
  const add = () => {
    if (wrong || name.trim() === '') return
    const [kind, from] = like.split(' ')
    const traits = kind === 'plant' ? garden.species[from] : EXAMPLES.find((e) => e.file === from)!.traits
    change((g) => addPlant(g, file, name.trim(), traits as JsonObject), `Add ${name.trim()}`)
    open(file)
    onDone()
  }
  return (
    <form
      data-own-undo
      className="space-y-2 rounded-lg border bg-card p-2.5"
      onSubmit={(e) => {
        e.preventDefault()
        add()
      }}
    >
      <div className="flex items-center gap-1.5 text-sm font-medium">
        <Sprout className="size-4 text-raw" />
        New plant
        <IconButton label="Not now" className="ml-auto" onClick={onDone}>
          <X />
        </IconButton>
      </div>
      <label className="block text-xs text-muted-foreground" htmlFor={`${id}-name`}>
        Name
      </label>
      <input id={`${id}-name`} autoFocus autoComplete="off" className={cn(CONTROL, 'h-8')} value={name} onChange={(e) => setName(e.target.value)} />
      <label className="block text-xs text-muted-foreground" htmlFor={`${id}-file`}>
        File name (fixed once it is saved: seeds in a world go by it)
      </label>
      <input id={`${id}-file`} autoComplete="off" spellCheck={false} className={cn(CONTROL, 'h-8 font-mono text-xs')} value={file} aria-invalid={(file !== '' && wrong !== null) || undefined} aria-describedby={`${id}-wrong`} onChange={(e) => setTyped(e.target.value === '' ? undefined : e.target.value)} />
      <Errors id={`${id}-wrong`} problems={file !== '' && wrong ? [{ path: [], rule: 'file', message: wrong }] : []} />
      <label className="block text-xs text-muted-foreground" htmlFor={`${id}-like`}>
        Starts with the traits of
      </label>
      <select id={`${id}-like`} className={cn(CONTROL, 'h-8 [&_option]:bg-popover [&_option]:text-popover-foreground')} value={like} onChange={(e) => setLike(e.target.value)}>
        <optgroup label="Examples">
          {EXAMPLES.map((e) => (
            <option key={e.file} value={`example ${e.file}`}>
              {e.name}: {e.what}
            </option>
          ))}
        </optgroup>
        <optgroup label="Plants of the garden">
          {plants
            .filter((p) => isObject(garden.species[p]))
            .map((p) => (
              <option key={p} value={`plant ${p}`}>
                {shownName(PACK, garden, p)}
              </option>
            ))}
        </optgroup>
      </select>
      <Button type="submit" size="sm" disabled={wrong !== null || name.trim() === ''}>
        <Plus />
        Add it
      </Button>
    </form>
  )
}
