// Who helps or hinders whom at one moment of a plot, and why, with the numbers the rules give (rules.ts). Trellis has no
// likes and dislikes: neighbours matter in the four ways here, and otherwise not at all.
import { patchOf, round, type Frame, type Words } from './plot.ts'
import { brushPrice, childOf, drain, groupMultiplier, harvestable, mealPerTick, neighbours, pollTicks, TPS } from './rules.ts'

export type Tone = 'helps' | 'hinders' | 'breeds'
export interface Tie {
  /** Who does it, and to whom; the same tile where it is the ground or the plant itself. */
  from: number
  to: number
  tone: Tone
  text: string
}

const s = (ticks: number) => {
  const v = ticks / TPS
  return `${v < 10 ? round(v) : Math.round(v * 10) / 10} s`
}
const times = (v: number) => `${round(v)} times`

/** Everything that acts on the plant of one tile. */
export function tiesOn(f: Frame, i: number, words: Words): Tie[] {
  const p = f.cells[i].plant
  if (!p) return []
  const out: Tie[] = []
  const put = (from: number, tone: Tone, text: string) => void out.push({ from, to: i, tone, text })
  const { data } = f
  const kind = data.species.get(p.species)!
  const me = words.plant(p.species)

  const patch = patchOf(f, i)
  const joined = neighbours(f, i).filter((n) => patch.includes(n))
  const by = groupMultiplier(data.settings, patch.length)
  if (by > 1) {
    for (const n of joined) put(n, 'helps', `The ${me} beside it is harvested with it: all ${patch.length} joined ones ripe give ${times(by)} the mana each.`)
  }
  if (p.enchanted) put(i, 'helps', `It grew from a fairy ring: a harvest counts its ${kind.mana} mana twice.`)

  for (const n of neighbours(f, i)) {
    const q = f.cells[n].plant
    if (q && q.species !== p.species) {
      const child = childOf(data, p.species, q.species)
      if (child === undefined) continue
      const [them, theirs] = [words.plant(q.species), words.plant(child)]
      if (p.poll && (p.poll.a === n || p.poll.b === n)) put(n, 'breeds', `Crossbreeding with ${them}: ${theirs} in ${s(p.poll.left)}${p.dry || q.dry ? ', waiting while one of them is dry' : ''}. Until then it drinks twice as fast and pests eat it in half the time.`)
      else {
        const price = brushPrice(data, child)
        const needs = [!harvestable(f, i) && `${me} is not ready`, !harvestable(f, n) && `${them} is not ready`, f.mana < price && `there are ${round(f.mana)} mana`].filter(Boolean)
        put(n, 'breeds', `With ${them} it can breed ${theirs}: ${price} mana, ${s(pollTicks(data, p.species, q.species))}${needs.length ? ` (not now: ${needs.join(', ')})` : ''}.`)
      }
    }
    const w = f.cells[n].weed
    if (w) {
      const damage = data.weeds.get(w.type)!.damage
      const d = drain(f, i)
      // more weeds than this one, or a crossbreed, drink too: the time is all of theirs together
      const all = d === 1 + damage ? '' : 'with everything that drinks here, '
      put(n, 'hinders', damage === 0 ? `${words.weed(w.type)} beside it takes no water.` : `${words.weed(w.type)} beside it drinks ${damage} more second${damage === 1 ? '' : 's'} of its water every second: ${all}a full ${me} lasts ${round(kind.water / d)} s in place of ${kind.water}.`)
    }
  }
  for (const q of f.pests) {
    if (q.eating !== i) continue
    const per = mealPerTick(data, q, p)
    put(i, 'hinders', `${words.pest(q.type)} eats it: ${Math.floor(q.meal * 100)}% gone, ${s(Math.ceil((1 - q.meal) / per))} left. A whole meal takes ${s(Math.ceil(1 / per))}: ${data.settings.eatSeconds} s times its hardiness of ${round(kind.hardiness)}${p.poll ? ' (halved while it crossbreeds)' : ''}, divided by the pest's strength of ${round(data.pests.get(q.type)!.strength)}.`)
  }
  if (p.dry) put(i, 'hinders', `It is dry: it does not grow, and dies in ${s(kind.wilt * TPS - p.dryTicks)} without water.`)
  return out
}

/** The same for the whole plot, for the marks between tiles. */
export const allTies = (f: Frame, words: Words): Tie[] => f.cells.flatMap((_, i) => tiesOn(f, i, words))
