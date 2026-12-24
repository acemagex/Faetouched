// A layer's colours as the page shows them. The gem's and the wood's are the
// ones `/heddle effects preview` plays in when none are given.
import { isObject, type Json } from '../components/editor/pointer.ts'

export const GEM = '#9b4dff'
export const WOOD = '#c98a4b'
export const isHex = (v: unknown): v is string => typeof v === 'string' && /^#[0-9a-fA-F]{6}$/.test(v)

/** One colour as CSS writes it; null while it is not written right. */
export function toCss(v: Json | undefined): string | null {
  if (v === undefined || v === 'gem') return GEM
  if (v === 'wood') return WOOD
  if (isHex(v)) return v
  if (!isObject(v)) return null
  const from = typeof v.of === 'string' ? toCss(v.of) : null
  if (!from || !isHex(v.towards)) return null
  const by = typeof v.by === 'number' ? v.by : 0.5
  const part = (hex: string, i: number) => parseInt(hex.slice(1 + 2 * i, 3 + 2 * i), 16)
  const towards = v.towards
  return `#${[0, 1, 2].map((i) => Math.round(part(from, i) + (part(towards, i) - part(from, i)) * by).toString(16).padStart(2, '0')).join('')}`
}

/** A layer's colour over its life, as a CSS background. */
export function lifeOf(v: Json | undefined): string {
  const stops = (Array.isArray(v) ? v : [v]).map(toCss)
  if (stops.length === 0 || stops.includes(null)) return 'transparent'
  return stops.length === 1 ? stops[0]! : `linear-gradient(to right, ${stops.join(', ')})`
}
