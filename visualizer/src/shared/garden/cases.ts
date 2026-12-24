// A recorded case: a board, what is done on it and when, and what the mod answered. Played by this module for the
// browser's rules and by TwinCasesTest (suite/trellis/src/test/) for the mod's; both compare with the same recording
// in suite/trellis/testing/twin-cases/recorded/, which only the mod's test writes.
import { byText, type GardenData } from './defs.ts'
import { Garden, type Act, type Seed } from './session.ts'

export type CaseTile = {
  x: number
  z: number
  tilled?: boolean
  ring?: boolean
  rock?: number
  /** 1 short, 2 tall. */
  grass?: number
  obstacle?: boolean
  weed?: string
  /** `grown`: how far along it stands, 0 to 1. */
  plant?: { species: string; grown?: number; bred?: boolean; round?: number }
}

export type TimedAct = { at: number } & Act

export type Case = {
  about: string
  width: number
  depth: number
  tier: number
  four: string[]
  seed: number
  mana?: number
  trowel_uses?: number
  hand?: Seed[]
  tiles: CaseTile[]
  /** Each done at its tick, before the next one passes, in this order. */
  acts: TimedAct[]
  /** The ticks looked at. The last one ends the case. */
  look: number[]
}

export type Frame = {
  tick: number
  mana: number
  over: boolean
  hand: string[]
  charges: [available: number, cap: number][]
  plants: {
    at: [number, number]
    species: string
    stage: number
    prog: number
    water: number
    dry: boolean
    dry_ticks: number
    enchanted: boolean
    magical: boolean
    defended: boolean
    pollinating: boolean
    round: number
    /** Water ticks it loses in a tick. */
    drain: number
    /** How many a harvest here takes together; 0 when there is nothing to harvest. */
    group: number
  }[]
  weeds: { at: [number, number]; type: string; health: number; next: number }[]
  pests: { type: string; health: number; under: boolean; eating: [number, number] | null; meal: number; gone: boolean }[]
  polls: { a: [number, number]; b: [number, number]; child: string; left: number; round: number }[]
}

export type Recording = { refused: (string | null)[]; won: boolean; grown: string[]; frames: Frame[] }

export function begin(data: GardenData, c: Omit<Case, 'about' | 'acts' | 'look'>): Garden {
  const g = new Garden(data, {
    width: c.width,
    depth: c.depth,
    tier: c.tier,
    four: c.four,
    seed: BigInt(c.seed),
    mana: c.mana,
    trowelUses: c.trowel_uses,
    hand: c.hand,
  })
  for (const t of c.tiles) {
    if (!g.inside(t)) throw new Error(`no tile ${t.x}, ${t.z}`)
    const i = g.index(t)
    const cell = g.cells[i]!
    cell.tilled = t.tilled ?? false
    cell.ring = t.ring ?? false
    cell.rock = t.rock ?? 0
    cell.grass = t.grass ?? 0
    cell.obstacle = t.obstacle ?? false
    if (t.weed) g.putWeed(i, t.weed)
    if (t.plant) g.put(i, t.plant.species, t.plant)
  }
  return g
}

export function frame(g: Garden): Frame {
  const at = (i: number): [number, number] => [g.at(i).x, g.at(i).z]
  const f: Frame = {
    tick: g.tick,
    mana: g.mana,
    over: g.over,
    hand: g.hand.map((s) => `${s.species} ${s.bred ? 'bred' : 'brought'} ${s.round} x${s.count}`),
    charges: g.charges.map((c) => [g.regular(c) + c.spares, c.cap]),
    plants: [],
    weeds: [],
    pests: g.pests.map((p) =>
      p.gone
        ? { type: p.type, health: 0, under: false, eating: null, meal: 0, gone: true }
        : { type: p.type, health: p.health, under: p.under, eating: p.eating === null ? null : at(p.eating), meal: p.meal, gone: false },
    ),
    polls: g.polls.map((p) => ({ a: at(p.a), b: at(p.b), child: p.child, left: p.left, round: p.round })),
  }
  g.cells.forEach((c, i) => {
    if (c.weed) f.weeds.push({ at: at(i), type: c.weed.type, health: c.weed.health, next: c.weedNext })
    const p = c.plant
    if (!p) return
    f.plants.push({
      at: at(i),
      species: p.species,
      stage: g.stage(p),
      prog: p.prog,
      water: p.water,
      dry: p.dry,
      dry_ticks: p.dryTicks,
      enchanted: p.enchanted,
      magical: p.magical,
      defended: p.defended,
      pollinating: p.poll !== null,
      round: p.round,
      drain: g.drain(i),
      group: g.harvestable(i) ? g.group(i).length : 0,
    })
  })
  return f
}

/** Plays a garden to `last`, with `see` called at every tick once that tick's acts are done. */
export function run(g: Garden, acts: readonly TimedAct[], last: number, see: (tick: number) => void): (string | null)[] {
  const refused: (string | null)[] = acts.map(() => null)
  const by = new Map<number, number[]>()
  acts.forEach((a, k) => by.set(a.at, [...(by.get(a.at) ?? []), k]))
  // counted apart from the garden's own ticks, which stand still once it is over
  for (let t = 0; t <= last; t++) {
    for (const k of by.get(t) ?? []) refused[k] = g.act(acts[k]!)
    see(t)
    if (t < last) g.step()
  }
  return refused
}

export function play(data: GardenData, c: Case): Recording {
  const g = begin(data, c)
  const frames: Frame[] = []
  const refused = run(g, c.acts, Math.max(...c.look), (t) => {
    if (c.look.includes(t)) frames.push(frame(g))
  })
  return { refused, won: g.won, grown: [...g.grown].sort(byText), frames }
}
