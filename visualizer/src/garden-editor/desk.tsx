// What every part of the Garden tab reads and calls, in one place: the garden as it is typed now, what is wrong with it,
// and the ways to change it.
import { createContext, useContext, useEffect, useState, type ReactNode } from 'react'
import { Leaf } from 'lucide-react'
import { isObject, type Path } from '@/components/editor/pointer'
import type { SchemaFiles } from '@/components/editor/schema'
import { cn } from '@/lib/utils'
import { idOf, nameOf, PACK, shownName, type Garden, type Rest } from './garden'
import { plantLook, spelled, weedLook, type Look } from './looks'
import { picture, type Models, type Picture } from './model-image'
import type { Plot, Words } from './plot'
import type { Checked } from './problems'

export interface Desk {
  garden: Garden
  rest: Rest
  plot: Plot
  checked: Checked
  schemas: SchemaFiles
  models: Models
  items: ReadonlySet<string>
  words: Words
  /** The open plant's file name. */
  opened: string | undefined
  open(name: string | undefined): void
  /** Opens the plant a problem belongs to, at its field. */
  go(path: Path): void
  /** `key` joins quick changes of one field into one step back. */
  change(next: (g: Garden) => Garden, what: string, key?: string): void
  changePlot(next: (p: Plot) => Plot, what: string, key?: string): void
}

const Context = createContext<Desk | null>(null)
export const DeskProvider = ({ desk, children }: { desk: Desk; children: ReactNode }) => <Context value={desk}>{children}</Context>
export function useDesk(): Desk {
  const desk = useContext(Context)
  if (!desk) throw new Error('A part of the Garden tab outside it')
  return desk
}

export const wordsOf = (garden: Garden): Words => ({
  plant(id) {
    const name = nameOf(PACK, id)
    return name === null ? spelled(id) : shownName(PACK, garden, name)
  },
  weed: spelled,
  pest: spelled,
})

/** Where an ID comes among all of its kind, which is what a stand-in's shape and colour go by. */
const placeAmong = (ids: readonly string[], id: string) => ids.toSorted().indexOf(id)

/** How the game would draw a plant of this garden, by its file's name. */
export function lookOf(desk: Pick<Desk, 'garden' | 'models'>, name: string, stage: number, dry = false): Look {
  const kind = desk.garden.species[name]
  const model = isObject(kind) && typeof kind.model === 'string' ? kind.model : ''
  const ids = Object.keys(desk.garden.species).map((n) => idOf(PACK, n))
  return plantLook((m) => m in desk.models, idOf(PACK, name), model, placeAmong(ids, idOf(PACK, name)), stage, dry)
}
export function lookOfWeed(desk: Pick<Desk, 'rest' | 'models'>, id: string, health: number): Look {
  const kind = desk.rest.weeds[id]
  const model = isObject(kind) && typeof kind.model === 'string' ? kind.model : ''
  return weedLook((m) => m in desk.models, id, model, placeAmong(Object.keys(desk.rest.weeds), id), health)
}

/** A look's picture: undefined while it is drawn, null where it can't be. */
export function usePicture(look: Look): Picture | null | undefined {
  const { models } = useDesk()
  const [, again] = useState(0)
  const p = picture(models, look)
  useEffect(() => {
    if (p.now !== undefined) return
    let on = true
    void p.drawing.then(() => on && again((n) => n + 1))
    return () => {
      on = false
    }
  }, [p])
  return p.now
}

/** A look drawn to fill its box. `alt` empty: something beside it says what it is. */
export function LookPicture({ look, alt = '', className }: { look: Look; alt?: string; className?: string }) {
  const shown = usePicture(look)
  if (shown) return <img src={shown.url} alt={alt} draggable={false} className={cn('size-full object-contain', className)} />
  return <span className={cn('grid size-full place-items-center text-muted-foreground', className)}>{shown === null && <Leaf className="size-1/2" aria-label={alt || undefined} />}</span>
}
