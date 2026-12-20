// How fast Create's machines work and what they cost in stress, as the game
// computes it: the numbers behind the ratio planner (ratio-plan.ts, the Ratios
// tab) and tools/test-create-rates.js.
//
// Read from the bytecode of create-1.21.1-6.0.10.jar (Create 6.0.10, the
// installed version) with `node tools/jar.js class`, on 2026-11-13. Each
// function names the class and method it mirrors. Nothing here was timed in
// game. A machine keeps a countdown and takes a speed off it every tick, so the
// functions replay that countdown; hand-over between cycles (a basin's
// re-check, a belt bringing the next item) is not counted, so every figure is
// the shortest cycle: real lines run a tick or two slower per cycle.
//
// Not read, so not modelled (timing() returns null): the Mechanical Crafter,
// sandpaper, sequenced assembly as a whole, every add-on machine (Diesel
// Generators, the extruder, Ore Excavation), minimum-speed requirements, and
// recipes that need heat. The item drain's 20 ticks is from memory of the
// source, not read: it is marked unconfirmed.
//
// No imports, and only erasable TypeScript: Node and the app both load it.

/** Settings that change the numbers. Defaults are the pack's minecraft/config/create-server.toml. */
export interface RateConfig {
  /** kinetics.fanProcessingTime */
  fanProcessingTime: number
  /** recipes.bulkPressing: the press takes a whole stack per cycle. */
  bulkPressing: boolean
  /** recipes.bulkCutting: the saw takes a whole stack per run. */
  bulkCutting: boolean
  /** kinetics.maxRotationSpeed */
  maxRpm: number
  /** kinetics.stressValues.v2.impact, by block path: stress units per RPM. */
  impact: Readonly<Record<string, number>>
  /** kinetics.stressValues.v2.capacity, by block path: stress units per RPM. */
  capacity: Readonly<Record<string, number>>
}

export const PACK_CONFIG: RateConfig = {
  fanProcessingTime: 150,
  bulkPressing: false,
  bulkCutting: false,
  maxRpm: 256,
  impact: {
    millstone: 4,
    crushing_wheel: 8,
    mechanical_press: 8,
    mechanical_mixer: 4,
    mechanical_saw: 4,
    deployer: 4,
    encased_fan: 2,
    mechanical_crafter: 2,
  },
  capacity: { water_wheel: 32, large_water_wheel: 128, windmill_bearing: 512, steam_engine: 1024 },
}

const clamp = (v: number, lo: number, hi: number) => Math.min(Math.max(v, lo), hi)
/** Mth.log2(int): the floor of log2, 0 for 1. */
const log2int = (v: number) => (v <= 1 ? 0 : Math.floor(Math.log2(v)))
const CAP = 1_000_000

// --- One machine each: ticks for one cycle ------------------------------------------------------

/** MillstoneBlockEntity.getProcessingSpeed: clamp((int) |rpm / 16|, 1, 512). */
export const millSpeed = (rpm: number) => clamp(Math.trunc(Math.abs(rpm) / 16), 1, 512)

/**
 * MillstoneBlockEntity.tick: one tick sets timer = the recipe's duration, then
 * each tick takes the speed off until it is 0 or less. One item per cycle.
 * A duration of 0 never finishes in the game (the timer is set to 0 again and
 * again); the caller gets Infinity.
 */
export function millTicks(duration: number, rpm: number): number {
  if (!rpm || duration <= 0) return Infinity
  return Math.ceil(duration / millSpeed(rpm)) + 1
}

/**
 * CrushingWheelControllerBlock.updateSpeed sets crushingspeed = |rpm / 50|;
 * CrushingWheelControllerBlockEntity.tick takes
 * clamp(crushingspeed * 4 / log2(stack), 0.25, 20) off remainingTime each tick
 * (log2 by Math.log, so a stack of 1 divides by 0 and the clamp gives 20),
 * applies the recipe to the whole stack once under 20 left, then runs the rest
 * without the stack divisor. itemInserted starts remainingTime at the recipe's
 * duration (100 with no recipe).
 */
export function crushTicks(duration: number, rpm: number, stack = 1): number {
  if (!rpm) return Infinity
  const base = (Math.abs(rpm) / 50) * 4
  let left = duration
  let applied = false
  for (let t = 1; t < CAP; t++) {
    const div = applied ? 1 : Math.log(stack) / Math.log(2)
    left -= clamp(div === 0 ? Infinity : base / div, 0.25, 20)
    if (left < 20 && !applied) {
      applied = true
      continue
    }
    if (left <= 0) return t
  }
  return Infinity
}

/** PressingBehaviour.getRunningTickSpeed: (int) lerp(clamp(|rpm| / 512, 0, 1), 1, 60). */
export const pressSpeed = (rpm: number) => Math.trunc(1 + 59 * clamp(Math.abs(rpm) / 512, 0, 1))

/**
 * PressingBehaviour.tick: runningTicks rises by the speed each tick, stops at
 * exactly 120 (the hit, where the recipe applies), and the cycle ends on the
 * tick after it passes 240. The same cycle presses on a belt, on a depot and
 * into a basin (compacting).
 */
export function pressTicks(rpm: number): number {
  if (!rpm) return Infinity
  const s = pressSpeed(rpm)
  return Math.ceil(120 / s) + Math.floor(120 / s) + 2
}

/**
 * MechanicalMixerBlockEntity.tick: 20 ticks down, then
 * processingTicks = clamp(log2((int)(512 / |rpm|)) * ceil(duration / 100 * 15) + 1, 1, 512)
 * (a duration of 0 counts as 100), then 20 ticks up: 41 ticks besides the
 * processing ones.
 */
export function mixTicks(duration: number, rpm: number): number {
  if (!rpm) return Infinity
  const recipeSpeed = duration ? duration / 100 : 1
  const processing = clamp(log2int(Math.trunc(512 / Math.abs(rpm))) * Math.ceil(recipeSpeed * 15) + 1, 1, 512)
  return processing + 41
}

/**
 * SawBlockEntity.start sets remainingTime = duration * max(1, stack / 5) (50
 * with no recipe); tick takes clamp(|rpm| / 24, 1, 128) off each tick, applies
 * the recipe once under 5 left and then runs 20 more.
 */
export function sawTicks(duration: number, rpm: number, stack = 1): number {
  if (!rpm) return Infinity
  const s = clamp(Math.abs(rpm) / 24, 1, 128)
  let left = (duration || 50) * Math.max(1, Math.trunc(stack / 5))
  let applied = false
  for (let t = 1; t < CAP; t++) {
    left -= s
    if (left < 5 && !applied) {
      applied = true
      left = 20
      continue
    }
    if (left <= 0) return t
  }
  return Infinity
}

/** DeployerBlockEntity.getTimerSpeed: (int) clamp(|rpm * 2|, 8, 512). */
export const deployerSpeed = (rpm: number) => Math.trunc(clamp(Math.abs(rpm) * 2, 8, 512))

/** DeployerBlockEntity.tick: a wait of 500, then 1000 out and 1000 back, each counted down by the speed. */
export function deployerTicks(rpm: number): number {
  if (!rpm) return Infinity
  const s = deployerSpeed(rpm)
  return Math.ceil(500 / s) + 2 * Math.ceil(1000 / s)
}

/**
 * FanProcessing: fanProcessingTime * ((stack - 1) / 16 + 1) + 1 ticks for a
 * whole stack, whatever the fan's speed (speed sets only how far the air reaches).
 */
export const fanTicks = (stack = 1, cfg: RateConfig = PACK_CONFIG) => cfg.fanProcessingTime * (Math.trunc((stack - 1) / 16) + 1) + 1

/** SpoutBlockEntity.FILLING_TIME: 20 ticks an item, no rotation. */
export const SPOUT_TICKS = 20

// --- By recipe type -----------------------------------------------------------------------------

export interface Timing {
  /** The block that does the work (an item ID confirmed in machine-table.ts). */
  machine: string
  /** Ticks for one cycle at this speed; Infinity when it never finishes. */
  ticks: number
  /** Recipe runs one cycle completes (a stack for the crusher and the fan). */
  runs: number
  /** Stress units one machine takes at this speed: impact x |rpm| x blocks. */
  stress: number
  /** False when rotation speed changes nothing (fan time, spout, furnaces). */
  usesRpm: boolean
  /** False for figures not read in the installed jar. */
  confirmed: boolean
  note?: string
}

export interface TimingOptions {
  /** Items arriving together, for machines that take a stack at once. Default 1. */
  stack?: number
  config?: RateConfig
}

const VANILLA: Record<string, [machine: string, fallback: number]> = {
  'minecraft:smelting': ['minecraft:furnace', 200],
  'minecraft:blasting': ['minecraft:blast_furnace', 100],
  'minecraft:smoking': ['minecraft:smoker', 100],
  'minecraft:campfire_cooking': ['minecraft:campfire', 600],
}

/** Recipe types timing() knows. */
export const TIMED_TYPES = ['create:milling', 'create:crushing', 'create:pressing', 'create:compacting', 'create:mixing', 'create:cutting', 'create:deploying', 'create:splashing', 'create:haunting', 'create:filling', 'create:emptying', ...Object.keys(VANILLA)]

/**
 * One machine running one recipe type at a speed: how long a cycle takes, how
 * many recipe runs that is, and its stress. `duration` is the recipe's own
 * time in ticks (processing_time, cookingtime). Null for a type not modelled.
 */
export function timing(type: string, rpm: number, duration: number | undefined, opts: TimingOptions = {}): Timing | null {
  const cfg = opts.config ?? PACK_CONFIG
  const stack = Math.max(1, Math.trunc(opts.stack ?? 1))
  const speed = Math.min(Math.abs(rpm), cfg.maxRpm)
  const kinetic = (machine: string, ticks: number, runs = 1, blocks = 1, note?: string): Timing => ({
    machine,
    ticks,
    runs,
    stress: (cfg.impact[machine.slice(machine.indexOf(':') + 1)] ?? 0) * speed * blocks,
    usesRpm: true,
    confirmed: true,
    ...(note ? { note } : {}),
  })
  const d = duration ?? 0
  switch (type) {
    case 'create:milling':
      return kinetic('create:millstone', millTicks(d, speed), 1, 1, d > 0 ? undefined : 'a milling recipe with no duration never finishes')
    case 'create:crushing':
      return kinetic('create:crushing_wheel', crushTicks(d || 100, speed, stack), stack, 2, 'two wheels a crusher; a stack is crushed in one go')
    case 'create:pressing':
      return kinetic('create:mechanical_press', pressTicks(speed), cfg.bulkPressing ? stack : 1)
    case 'create:compacting':
      return kinetic('create:mechanical_press', pressTicks(speed), 1, 1, 'with a basin')
    case 'create:mixing':
      return kinetic('create:mechanical_mixer', mixTicks(d, speed), 1, 1, 'with a basin')
    case 'create:cutting': {
      const n = cfg.bulkCutting ? stack : 1
      return kinetic('create:mechanical_saw', sawTicks(d, speed, n), n)
    }
    case 'create:deploying':
      return kinetic('create:deployer', deployerTicks(speed))
    case 'create:splashing':
    case 'create:haunting':
      return { ...kinetic('create:encased_fan', fanTicks(stack, cfg), stack, 1, 'one stack in the air stream; a fan works every stack in its stream at once'), usesRpm: false }
    case 'create:filling':
      return { machine: 'create:spout', ticks: SPOUT_TICKS, runs: 1, stress: 0, usesRpm: false, confirmed: true }
    case 'create:emptying':
      return { machine: 'create:item_drain', ticks: 20, runs: 1, stress: 0, usesRpm: false, confirmed: false, note: '20 ticks is not read in the jar' }
  }
  const vanilla = VANILLA[type]
  if (vanilla) return { machine: vanilla[0], ticks: d || vanilla[1], runs: 1, stress: 0, usesRpm: false, confirmed: true, note: 'the recipe\'s cooking time; fuel not counted' }
  return null
}

/** Recipe runs a second for one machine (20 ticks a second). */
export const runsPerSecond = (t: Timing) => (Number.isFinite(t.ticks) && t.ticks > 0 ? (t.runs * 20) / t.ticks : 0)

/**
 * The slowest speed at which one machine reaches `runs` a second, or null when
 * even the fastest allowed speed falls short. Speeds step by whole RPM.
 */
export function rpmFor(type: string, runs: number, duration: number | undefined, opts: TimingOptions = {}): number | null {
  const max = (opts.config ?? PACK_CONFIG).maxRpm
  for (let rpm = 1; rpm <= max; rpm++) {
    const t = timing(type, rpm, duration, opts)
    if (!t) return null
    if (runsPerSecond(t) >= runs) return rpm
    if (!t.usesRpm) return null
  }
  return null
}
