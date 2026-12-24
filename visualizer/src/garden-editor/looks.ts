// Which model file a plant or a weed is drawn with, and what stands in while it is missing: Trellis's own rule, from
// suite/trellis/src/main/java/dev/acemagex/trellis/client/Looks.java, with a species' name from core/world/Names.java.
// suite/trellis/src/test/resources/preview/looks.json holds the mod's answers; `node tools/test-editors.js` compares.

export const STAGES = [0, 1, 2, 3] as const
export type Stage = (typeof STAGES)[number]

/** The stand-in plants' heads: the shape tells two species apart where their colours do not. */
export const HEADS = ['bell', 'spike', 'cap', 'buds'] as const
const GOLDEN = 0.6180339887498949
const WITHERED = 0x8a6b3c
const NAMESPACE = /^[a-z0-9_.-]*$/
const PATH = /^[a-z0-9_./-]*$/

/** A model by its ID (`<namespace>:<path under models/>`); `standIn` when it is Trellis's own placeholder. */
export interface Look {
  model: string
  standIn: boolean
  /** Browned and drooping: a dry plant with no model of its own for that. */
  withered: boolean
  leaf: number
  head: number
}

/**
 * A kind's own model by its `model` name, or by the kind's ID where its file names none; the namespace is the kind's
 * unless the name gives one. Null where the name is no path.
 */
export function ownModel(folder: 'plant' | 'weed', id: string, model: string, end: string): string | null {
  const name = model === '' ? id : model
  if (name === '') return null
  const colon = name.indexOf(':')
  const namespace = colon >= 0 ? name.slice(0, colon) : id.slice(0, Math.max(0, id.indexOf(':')))
  const path = `trellis/${folder}/${name.slice(colon + 1)}${end}`
  return NAMESPACE.test(namespace) && PATH.test(path) ? `${namespace === '' ? 'minecraft' : namespace}:${path}` : null
}

/** Where a model's file belongs, from an `assets` folder's parent on. */
export function modelFile(model: string): string {
  const colon = model.indexOf(':')
  return `assets/${model.slice(0, colon)}/models/${model.slice(colon + 1)}.json`
}

/** `place`: where the species comes in the sorted list of all, or -1 for one that is not known. */
export function plantLook(has: (model: string) => boolean, id: string, model: string, place: number, stage: number, dry: boolean): Look {
  const own = ownModel('plant', id, model, `_${stage}`)
  if (own !== null && has(own)) {
    const drawn = dry ? ownModel('plant', id, model, '_dry') : null
    return drawn !== null && has(drawn)
      ? { model: drawn, standIn: false, withered: false, leaf: -1, head: -1 }
      : { model: own, standIn: false, withered: dry, leaf: -1, head: -1 }
  }
  const name = stage < 2 ? `stage_${stage}` : `${HEADS[((place % 4) + 4) % 4]}_${stage}`
  return { model: `trellis:trellis/plant/placeholder/${name}`, standIn: true, withered: dry, leaf: leafColour(place), head: headColour(place) }
}

export function weedLook(has: (model: string) => boolean, id: string, model: string, place: number, health: number): Look {
  for (const end of [`_${health}`, '']) {
    const own = ownModel('weed', id, model, end)
    if (own !== null && has(own)) return { model: own, standIn: false, withered: false, leaf: -1, head: -1 }
  }
  return { model: `trellis:trellis/weed/placeholder/health_${health}`, standIn: true, withered: false, leaf: 0x5f6b2e, head: aloneColour(place) }
}

// ---- the stand-ins' colours --------------------------------------------------------------------------------------

/** Greens from yellowish to bluish. */
export const leafColour = (place: number) => (place < 0 ? 0x808080 : rgb(0.22 + 0.2 * frac(place * GOLDEN), 0.65, 0.8))

/** Eight colours an eighth of the wheel apart among the species of one shape, then the eight between them. */
export const headColour = (place: number) =>
  place < 0 ? 0xb0b0b0 : rgb(frac(0.02 + Math.floor(place / 4) * 0.375 + Math.floor(place / 32) / 16 + (place % 4) * 0.13), 0.7, 1)

/** For kinds that all have one shape: eighths of the wheel, then those between them. */
export const aloneColour = (place: number) => (place < 0 ? 0xb0b0b0 : rgb(frac(0.02 + place * 0.375 + Math.floor(place / 8) / 16), 0.7, 1))

/** What a colour is on a dry plant. */
export function witheredColour(c: number): number {
  let out = 0
  for (let shift = 0; shift <= 16; shift += 8) out |= Math.floor((((c >> shift) & 0xff) + 3 * ((WITHERED >> shift) & 0xff)) / 4) << shift
  return out
}

const frac = (v: number) => v - Math.floor(v)

function rgb(hue: number, saturation: number, value: number): number {
  let out = 0
  for (let k = 0; k < 3; k++) {
    // the usual hue wheel: red, green and blue a third of a turn apart
    const away = Math.abs(frac(hue + (3 - k) / 3) * 6 - 3) - 1
    const channel = value * (1 - saturation * (1 - Math.min(1, Math.max(0, away))))
    out = (out << 8) | Math.round(channel * 255)
  }
  return out
}

// ---- names (Names.java) ----------------------------------------------------------------------------------------------

/** The language line a species' name is read from. */
export const nameKey = (id: string) => `trellis.species.${id.replaceAll(':', '.').replaceAll('/', '.')}`

/** What a species with no language line is called: `mypack:herbs/dew_cap` is "Dew Cap". */
export function spelled(id: string): string {
  const path = id.slice(Math.max(id.lastIndexOf('/'), id.indexOf(':')) + 1)
  const words = path.split(/[_.-]+/).filter((w) => w !== '')
  return words.length === 0 ? id : words.map((w) => w[0].toUpperCase() + w.slice(1)).join(' ')
}
