// Which model files a plant is drawn with, and the colours of the stand-in where a file is missing: the twin of
// Trellis's Looks.java. `testing/twin-cases/looks.json` holds both to one answer.

export type Look = {
  /** `namespace:path` of a model, without `models/` and `.json`. */
  model: string
  /** Trellis's own stand-in, tinted with `leaf` and `head`; else the species' own drawing. */
  placeholder: boolean
  /** Browned and drooping: a dry plant with no drawing of its own for that. */
  withered: boolean
  leaf: number
  head: number
}
export type PlantState = { stage: number; dry?: boolean; pollinating?: boolean; enchanted?: boolean; defended?: boolean; magical?: boolean }

export const HEADS = ['bell', 'spike', 'cap', 'buds'] as const
const GOLDEN = 0.6180339887498949
const WITHERED = 0x8a6b3c
const NAMESPACE = /^[a-z0-9_.-]*$/
const PATH = /^[a-z0-9_./-]*$/

/** A plant's own model (or a weed's), by its `model` name or its ID where it has none; null where that is no path. */
export function ownModel(id: string, model: string, end: string, folder: 'plant' | 'weed' = 'plant'): string | null {
  const name = model === '' ? id : model
  if (name === '') return null
  const colon = name.indexOf(':')
  const namespace = colon >= 0 ? name.slice(0, colon) : id.slice(0, Math.max(0, id.indexOf(':')))
  const path = `trellis/${folder}/${name.slice(colon + 1)}${end}`
  return NAMESPACE.test(namespace) && PATH.test(path) ? `${namespace}:${path}` : null
}

/** Where a model's file lies under a folder of assets. */
export function modelFile(model: string): string {
  const colon = model.indexOf(':')
  return `${model.slice(0, colon)}/models/${model.slice(colon + 1)}.json`
}

/** The files a species may bring, in the order they are met: one for each stage, and one for a dry plant, which it can do without. */
export function plantFiles(id: string, model: string): { end: string; model: string | null; needed: boolean }[] {
  return ['_0', '_1', '_2', '_3', '_dry'].map((end) => ({ end, model: ownModel(id, model, end), needed: end !== '_dry' }))
}

/** `place`: where the species comes in the sorted list of all, or -1 for one that is not known. */
export function plantLooks(has: (model: string) => boolean, id: string, model: string, place: number, p: PlantState): Look[] {
  const out = [body(has, id, model, place, p.stage, p.dry ?? false)]
  if (p.enchanted) out.push(mark('enchanted'))
  if (p.defended) out.push(mark('defended'))
  if (p.pollinating) out.push(mark('pollinating'))
  if (p.magical) out.push(mark('magical'))
  return out
}

function body(has: (model: string) => boolean, id: string, model: string, place: number, stage: number, dry: boolean): Look {
  const own = ownModel(id, model, `_${stage}`)
  if (own !== null && has(own)) {
    const drawn = dry ? ownModel(id, model, '_dry') : null
    return drawn !== null && has(drawn)
      ? { model: drawn, placeholder: false, withered: false, leaf: -1, head: -1 }
      : { model: own, placeholder: false, withered: dry, leaf: -1, head: -1 }
  }
  return { model: standIn(place, stage), placeholder: true, withered: dry, leaf: leaf(place), head: head(place) }
}

/** A weed by the hits it still wants: its file for that many, else its one file for all, else a stand-in. */
export function weedLook(has: (model: string) => boolean, id: string, model: string, place: number, health: number): Look {
  for (const end of [`_${health}`, '']) {
    const own = ownModel(id, model, end, 'weed')
    if (own !== null && has(own)) return { model: own, placeholder: false, withered: false, leaf: -1, head: -1 }
  }
  return { model: `trellis:trellis/weed/placeholder/health_${health}`, placeholder: true, withered: false, leaf: 0x5f6b2e, head: alone(place) }
}

/** The stand-in's own model: the first two stages are shared, the last two have the shape of the species' place. */
export function standIn(place: number, stage: number): string {
  const shape = HEADS[((place % HEADS.length) + HEADS.length) % HEADS.length]!
  return `trellis:trellis/plant/placeholder/${stage < 2 ? `stage_${stage}` : `${shape}_${stage}`}`
}

const mark = (name: string): Look => ({ model: `trellis:trellis/mark/${name}`, placeholder: false, withered: false, leaf: -1, head: -1 })

/** Greens from yellowish to bluish. */
export const leaf = (place: number) => (place < 0 ? 0x808080 : rgb(0.22 + 0.2 * frac(place * GOLDEN), 0.65, 0.8))

const whole = Math.trunc

export function head(place: number): number {
  if (place < 0) return 0xb0b0b0
  const n = HEADS.length
  return rgb(frac(0.02 + whole(place / n) * 0.375 + whole(place / (8 * n)) / 16 + (place % n) * 0.13), 0.7, 1)
}

/** For kinds that all have one shape (weeds). */
export const alone = (place: number) => (place < 0 ? 0xb0b0b0 : rgb(frac(0.02 + place * 0.375 + whole(place / 8) / 16), 0.7, 1))

/** What a colour is on a dry plant. */
export function withered(colour: number): number {
  let out = 0
  for (let shift = 0; shift <= 16; shift += 8) out |= whole((((colour >> shift) & 0xff) + 3 * ((WITHERED >> shift) & 0xff)) / 4) << shift
  return out
}

export const css = (colour: number) => `#${colour.toString(16).padStart(6, '0')}`

const frac = (v: number) => v - Math.floor(v)

function rgb(hue: number, saturation: number, value: number): number {
  let out = 0
  for (let k = 0; k < 3; k++) {
    const away = Math.abs(frac(hue + (3 - k) / 3) * 6 - 3) - 1
    const channel = value * (1 - saturation * (1 - Math.min(1, Math.max(0, away))))
    out = (out << 8) | Math.round(channel * 255)
  }
  return out
}
