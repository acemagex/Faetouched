// The growth preview: a small plot played through time with Trellis's rules (session.ts), looked at once a second, and
// what helps or hinders each plant there in words. Nothing here decides anything about growth, water or harvests: it
// sets the board, makes the acts a gardener would, and reads the answers.
//
// Left out, and said on the page: where pests walk (the game's own path finding). A pest set on a plant eats it.
import { byText, childOf, TPS, type GardenData, type TierDef } from './defs.ts'
import { frame, type CaseTile, type Frame, type TimedAct } from './cases.ts'
import { Garden, leaves, secs, type Happening } from './session.ts'

export type PlanTile = {
  x: number
  z: number
  ring?: boolean
  weed?: string
  plant?: { species: string; grown?: number; bred?: boolean }
  /** A pest type that starts eating the plant here at once. */
  pest?: string
}

export type Plan = {
  /** Tiles from side to side, the edge with it. */
  size: number
  tier: number
  seconds: number
  /** The can is used as a gardener would: on the driest plant that is nearly dry, while a charge is left. */
  watered: boolean
  /** Weeds come on their own, by the tier. */
  wild: boolean
  mana: number
  /** Another number, other places for wild weeds. */
  seed: number
  tiles: PlanTile[]
  /** Neighbours the brush is used on as soon as both are ready and the mana is there. */
  breed: { a: [number, number]; b: [number, number] }[]
}

export type Group = { species: string; tiles: number[]; mana: number; multiplier: number }

export type Moment = {
  second: number
  frame: Frame
  /** What a harvest of each group would give now. */
  groups: Group[]
}

export type Preview = {
  size: number
  moments: Moment[]
  story: Happening[]
  /** The acts made for the gardener, as a case has them. */
  acts: TimedAct[]
  /** The second the garden ended with a win, or null. */
  won: number | null
}

/** Below this share of its water, a watered plant is due for the can. */
const DUE = 0.12

/** The tier without its pests, which only come by walking, and without its weeds unless they are wanted. */
function quiet(def: TierDef, wild: boolean): TierDef {
  return { ...def, pests: new Map(), weeds: wild ? def.weeds : new Map() }
}

export function preview(data: GardenData, plan: Plan): Preview {
  const def = data.tiers.get(plan.tier)
  if (!def) throw new Error(`tier ${plan.tier} has no file`)
  const mine: GardenData = { ...data, tiers: new Map(data.tiers).set(plan.tier, quiet(def, plan.wild)) }
  const g = new Garden(mine, { width: plan.size, depth: plan.size, tier: plan.tier, four: [], seed: BigInt(plan.seed), mana: plan.mana })
  const acts: TimedAct[] = []
  const act = (a: TimedAct) => {
    const no = g.act(a)
    if (no === null) acts.push(a)
    return no === null
  }
  for (const t of plan.tiles) {
    if (!g.inside(t)) continue
    const i = g.index(t)
    const c = g.cells[i]!
    c.ring = t.ring ?? false
    if (t.ring) c.tilled = true
    if (t.weed && data.weeds.has(t.weed)) g.putWeed(i, t.weed)
    if (t.plant && data.species.has(t.plant.species) && !c.edge) {
      // a plant bred here is of the round the tier asks for: its growing to the end wins
      g.put(i, t.plant.species, { ...t.plant, round: t.plant.bred ? def.rounds : 0 })
      if (t.pest && data.pests.has(t.pest)) {
        act({ at: 0, do: 'pest', type: t.pest, x: t.x, z: t.z })
        act({ at: 0, do: 'eat', pest: g.pests.length - 1, x: t.x, z: t.z })
      }
    }
  }
  const moments: Moment[] = []
  const look = () => moments.push({ second: g.tick / TPS, frame: frame(g), groups: groupsOf(g) })
  look()
  let won: number | null = null
  const waiting = [...plan.breed]
  for (let t = 1; t <= secs(plan.seconds) && !g.over; t++) {
    g.step()
    if (g.over) {
      won = g.tick / TPS
      look()
      break
    }
    for (const b of [...waiting]) {
      const [ax, az] = b.a
      const [bx, bz] = b.b
      const a = { x: ax, z: az }
      const o = { x: bx, z: bz }
      if (!g.inside(a) || !g.inside(o) || !g.harvestable(g.index(a)) || !g.harvestable(g.index(o))) continue
      if (act({ at: g.tick, do: 'brush', a, b: o })) waiting.splice(waiting.indexOf(b), 1)
    }
    if (plan.watered) water(g, act)
    if (g.tick % TPS === 0) look()
  }
  return { size: plan.size, moments, story: g.happened, acts, won }
}

function water(g: Garden, act: (a: TimedAct) => boolean) {
  if (g.available('watering_can') <= 0) return
  let at = -1
  let least = DUE
  g.cells.forEach((c, i) => {
    if (!c.plant) return
    const share = c.plant.dry ? -c.plant.dryTicks : c.plant.water / secs(g.species(c.plant.species).water)
    if (share < least) {
      least = share
      at = i
    }
  })
  if (at >= 0) act({ at: g.tick, do: 'use', mode: 'watering_can', ...g.at(at) })
}

function groupsOf(g: Garden): Group[] {
  const seen = new Set<number>()
  const out: Group[] = []
  for (let i = 0; i < g.cells.length; i++) {
    if (seen.has(i) || !g.harvestable(i)) continue
    const tiles = g.group(i).sort((a, b) => a - b)
    for (const t of tiles) seen.add(t)
    out.push({ species: g.cells[i]!.plant!.species, tiles, ...g.worth(tiles) })
  }
  return out
}

/** The seconds a plan needs for its slowest plant to be grown, with time to dry out and die left alone. */
export function longEnough(data: GardenData, plan: Pick<Plan, 'tiles' | 'breed'>): number {
  let most = 60
  for (const t of plan.tiles) {
    const s = t.plant && data.species.get(t.plant.species)
    if (s) most = Math.max(most, 3 * s.growth + s.wilt, s.water + s.wilt)
  }
  for (const b of plan.breed) {
    const of = [b.a, b.b].map(([x, z]) => data.species.get(plan.tiles.find((t) => t.x === x && t.z === z)?.plant?.species ?? ''))
    if (of[0] && of[1]) most = Math.max(most, 3 * Math.max(of[0].growth, of[1].growth) + (of[0].fertility + of[1].fertility) / 2 + 30)
  }
  return Math.ceil(most / 30) * 30
}

/** A plot that shows a plant's neighbours at work: three of a kind, one it breeds with, a weed and a pest. */
export function examplePlan(data: GardenData, id: string): Plan {
  const tiers = [...data.tiers.keys()].sort((a, b) => a - b)
  const own = data.species.get(id)
  const tier = tiers.find((t) => t >= (own?.tier ?? 1)) ?? tiers.at(-1) ?? 1
  const plan: Plan = { size: 7, tier, seconds: 60, watered: true, wild: false, mana: 100, seed: 1, tiles: [], breed: [] }
  if (!own) return plan
  const plant = { species: id }
  plan.tiles.push({ x: 2, z: 2, plant, ring: true }, { x: 3, z: 2, plant }, { x: 2, z: 3, plant }, { x: 5, z: 5, plant: { ...plant, grown: 0.5 } })
  const partner = [...data.species.keys()].find((o) => childOf(data, id, o) !== undefined)
  if (partner !== undefined) {
    plan.tiles.push({ x: 4, z: 2, plant: { species: partner } })
    plan.breed.push({ a: [3, 2], b: [4, 2] })
    plan.mana = Math.max(plan.mana, data.settings.prices.brushPerDifficulty * data.species.get(childOf(data, id, partner)!)!.difficulty)
  }
  const weed = [...data.weeds.keys()][0]
  if (weed !== undefined) plan.tiles.push({ x: 2, z: 4, weed })
  const pest = [...data.pests.keys()][0]
  if (pest !== undefined) plan.tiles.find((t) => t.x === 5)!.pest = pest
  plan.seconds = longEnough(data, plan)
  return plan
}

/** One line of the story in words. */
export function said(h: Happening, nameOf: (id: string) => string, typeName: (id: string) => string): string {
  switch (h.what) {
    case 'grown':
      return `${nameOf(h.id)} is fully grown.`
    case 'dry':
      return `${nameOf(h.id)} runs dry and stops growing.`
    case 'died':
      return `${nameOf(h.id)} dies of thirst.`
    case 'eaten':
      return `${nameOf(h.id)} is eaten.`
    case 'weed':
      return `${typeName(h.id)} comes up.`
    case 'bred':
      return `The brush gives a ${nameOf(h.id)} seed.`
    case 'won':
      return `${nameOf(h.id)}, bred here, is fully grown: the garden is won.`
    case 'harvest':
      return `${nameOf(h.id)} harvested for ${h.mana ?? 0} mana.`
  }
}

// ---- why -----------------------------------------------------------------------------------------------------------

export type Reason = {
  how: 'helps' | 'hinders' | 'could'
  /** The tile it comes from; null for the plant's own. */
  from: number | null
  text: string
}

const num = (n: number) => String(Math.round(n * 100) / 100)
const seconds = (ticks: number) => `${num(Math.round((ticks / TPS) * 10) / 10)} s`
const times = (n: number) => `×${num(n)}`

/** What helps and what hinders the plant on a tile at a moment, each with its number from the data. */
export function reasons(data: GardenData, on: Pick<Plan, 'size' | 'tier'>, m: Moment, tile: number, nameOf: (id: string) => string, typeName: (id: string) => string): Reason[] {
  const size = on.size
  const index = (at: readonly [number, number]) => at[1] * size + at[0]
  const plants = new Map(m.frame.plants.map((p) => [index(p.at), p]))
  const weeds = new Map(m.frame.weeds.map((w) => [index(w.at), w]))
  const p = plants.get(tile)
  if (!p) return []
  const s = data.species.get(p.species)!
  const out: Reason[] = []
  const x = tile % size
  const beside = [x > 0 ? tile - 1 : -1, x < size - 1 ? tile + 1 : -1, tile - size, tile + size].filter((n) => n >= 0 && n < size * size)
  const ripe = 3 * secs(s.growth)

  const poll = m.frame.polls.find((o) => index(o.a) === tile || index(o.b) === tile)
  const drinks = weeds.size ? beside.filter((n) => weeds.has(n)) : []
  for (const n of drinks) {
    const w = data.weeds.get(weeds.get(n)!.type)!
    if (w.damage) out.push({ how: 'hinders', from: n, text: `${typeName(w.id)} beside it drinks ${num(w.damage)} of its water with every 1 it drinks itself.` })
    out.push({ how: 'hinders', from: n, text: `${typeName(w.id)} spreads to a free tile beside it every ${num(w.fertility)} s.` })
  }
  if (p.drain > 1) out.push({ how: 'hinders', from: null, text: `In all it dries out ${num(p.drain)} times as fast: full water lasts ${num(s.water / p.drain)} s instead of ${num(s.water)} s.` })
  if (p.dry) out.push({ how: 'hinders', from: null, text: `Dry: it has stopped growing and dies in ${seconds(secs(s.wilt) - p.dry_ticks)} without water.` })
  m.frame.pests.forEach((e) => {
    if (e.gone || !e.eating || index(e.eating) !== tile) return
    const pt = data.pests.get(e.type)!
    const whole = (data.settings.eatSeconds * s.hardiness * (p.pollinating ? 0.5 : 1)) / pt.strength
    out.push({
      how: 'hinders',
      from: null,
      text: `${typeName(e.type)} is eating it and is done in ${num(Math.round((1 - e.meal) * whole * 10) / 10)} s. A whole meal takes ${num(whole)} s at hardiness ${num(s.hardiness)}${p.pollinating ? ', halved while it is being bred' : ''}.`,
    })
  })
  if (poll) {
    const other = index(poll.a) === tile ? index(poll.b) : index(poll.a)
    const partner = plants.get(other)
    out.push({ how: 'helps', from: other, text: `Being bred with ${partner ? nameOf(partner.species) : 'its neighbour'}: a ${nameOf(poll.child)} seed in ${seconds(poll.left)}.` })
    if (partner?.dry || p.dry) out.push({ how: 'hinders', from: partner?.dry ? other : null, text: 'The breeding waits while one of the two is dry.' })
    out.push({ how: 'hinders', from: null, text: 'Until then it drinks twice as much, does not grow, gives no harvest, and is eaten twice as fast.' })
  }
  if (p.enchanted) out.push({ how: 'helps', from: null, text: 'It stands in a fairy ring: its mana counts twice in a harvest.' })

  const same = beside.filter((n) => plants.get(n)?.species === p.species)
  const step = data.settings.harvestStep
  if (p.group > 1) {
    const now = Math.min(data.settings.harvestMax, 1 + step * (p.group - 1))
    for (const n of same.filter((n) => plants.get(n)!.group > 0)) out.push({ how: 'helps', from: n, text: `Harvested together with the ${nameOf(p.species)} beside it.` })
    out.push({ how: 'helps', from: null, text: `${p.group} of them give one harvest: ${times(now)} mana, ${times(step)} more for each plant, ${times(data.settings.harvestMax)} at most.` })
  }
  if (!poll) {
    for (const n of same) {
      if (p.group > 0 && plants.get(n)!.group > 0) continue
      out.push({ how: 'could', from: n, text: `Another ${nameOf(p.species)}: once both are grown and neither is dry, they are harvested together for ${times(step)} more.` })
    }
    for (const n of beside) {
      const o = plants.get(n)
      if (!o || o.pollinating) continue
      const child = childOf(data, p.species, o.species)
      if (child === undefined) continue
      const c = data.species.get(child)!
      const long = (s.fertility + data.species.get(o.species)!.fertility) / 2
      const ready = p.group > 0 && o.group > 0
      out.push({
        how: 'could',
        from: n,
        text: `With ${nameOf(o.species)} it can be bred into ${nameOf(child)}: ${num(data.settings.prices.brushPerDifficulty * c.difficulty)} mana and ${num(long)} s${ready ? '' : ', once both are fully grown and neither is dry'}.`,
      })
    }
  }
  if (p.defended) {
    const more = data.tiers.get(on.tier)?.defenceMultiplier ?? 1
    out.push({ how: 'could', from: null, text: `Bred here: grown to the end it wins the garden. Until then weeds and pests come ${num(more)} times as often.` })
  }
  if (p.prog < ripe && !p.dry && !p.pollinating) out.push({ how: 'could', from: null, text: `Fully grown in ${seconds(ripe - p.prog)} if it never runs dry. ${p.magical ? 'The can does not hurry a plant bred here.' : `Each use of the can takes ${num(data.settings.waterBoost)} s off that.`}` })
  return out
}

/** What is left on a plot if the garden ended now and every plant were taken up: seeds and items, by species. */
export function leftBehind(data: GardenData, m: Moment): { species: string; plants: number; seeds: number; produce: string; items: number }[] {
  const by = new Map<string, { species: string; plants: number; seeds: number; produce: string; items: number }>()
  for (const p of m.frame.plants) {
    const of = by.get(p.species) ?? { species: p.species, plants: 0, seeds: 0, produce: data.species.get(p.species)!.produce, items: 0 }
    const l = leaves(p.stage)
    of.plants++
    of.seeds += l.seeds
    if (l.produce && of.produce !== '') of.items++
    by.set(p.species, of)
  }
  return [...by.values()].sort((a, b) => byText(a.species, b.species))
}

/** The plot as a case for the shared tests: the board, the acts that were made and the ticks to look at. */
export function asCase(plan: Plan, p: Preview, data: GardenData): object {
  const def = data.tiers.get(plan.tier)!
  const tiles: CaseTile[] = plan.tiles.map((t) => ({
    x: t.x,
    z: t.z,
    ...(t.ring ? { ring: true, tilled: true } : {}),
    ...(t.weed ? { weed: t.weed } : {}),
    ...(t.plant ? { plant: { ...t.plant, ...(t.plant.bred ? { round: def.rounds } : {}) } } : {}),
  }))
  const last = p.moments.at(-1)!.frame.tick
  const look = [...new Set([0, ...p.acts.map((a) => a.at), ...p.story.map((s) => s.tick), last])].sort((a, b) => a - b)
  return { about: 'From the plant editor.', width: plan.size, depth: plan.size, tier: plan.tier, four: [], seed: plan.seed, mana: plan.mana, tiles, acts: p.acts, look }
}
