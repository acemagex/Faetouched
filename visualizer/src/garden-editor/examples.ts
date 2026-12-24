// Three plants to try the editor with. They are examples and say so in their names: which plants the garden has, and what
// they are called, is the author's. Nothing here is in the pack until the author puts one in and saves.
import { addPair, addPlant, idOf, type Garden, type Place } from './garden.ts'
import type { JsonObject } from '../components/editor/pointer.ts'

export interface Example {
  file: string
  name: string
  what: string
  traits: JsonObject
}

export const EXAMPLES: readonly Example[] = [
  {
    file: 'example_sprout',
    name: 'Example Sprout',
    what: 'quick and easy, gives little',
    traits: { format: 1, tier: 1, difficulty: 1, plot: 4, water: 45, growth: 15, hardiness: 2, fertility: 40, mana: 1, wilt: 45 },
  },
  {
    file: 'example_reed',
    name: 'Example Reed',
    what: 'slow and thirsty, gives a lot',
    traits: { format: 1, tier: 2, difficulty: 4, plot: 8, water: 30, growth: 40, hardiness: 3, fertility: 60, mana: 9, wilt: 30 },
  },
  {
    file: 'example_crown',
    name: 'Example Crown',
    what: 'bred from the other two',
    traits: { format: 1, tier: 3, difficulty: 5, plot: 8, water: 50, growth: 30, hardiness: 4, fertility: 70, mana: 8, wilt: 30 },
  },
]

export const isExample = (file: string) => EXAMPLES.some((e) => e.file === file)

/** All three, and the pair that breeds the third; those already there stay as they are. */
export function addExamples(place: Place, garden: Garden): Garden {
  let out = garden
  for (const e of EXAMPLES) if (!(e.file in out.species)) out = addPlant(place, out, e.file, e.name, e.traits)
  if (out === garden) return garden
  const [a, b, child] = EXAMPLES.map((e) => idOf(place, e.file))
  return addPair(out, a, b, child)
}
