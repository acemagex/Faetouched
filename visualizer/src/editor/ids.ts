// IDs: made from what a person types, checked before they name a file, and searched in long lists.

export interface Choice {
  value: string
  /** Its name for a person: "Spider" for minecraft:spider. */
  label?: string
  about?: string
}

const ID = /^[a-z0-9_.-]+:[a-z0-9_.-]+(\/[a-z0-9_.-]+)*$/
/** Windows can't hold a file of these names, and a segment of dots leads out of the folder. */
const BAD_SEGMENT = /^(\.+|con|prn|aux|nul|com\d|lpt\d)(\.|$)/

/** Why an ID can't name a file, or nothing. */
export function idFault(id: string): string | undefined {
  if (!ID.test(id)) return `“${id}” can't be a file's ID: small letters, digits, _ - . and /, with its namespace and a colon before it.`
  if (id.split(/[:/]/).some((s) => BAD_SEGMENT.test(s) || s.endsWith('.'))) return `“${id}” can't be a file's name on every computer.`
  return undefined
}

/** An ID from what a person types: "Fire Bolt" is faetouched:fire_bolt. */
export function idFrom(text: string, namespace: string): string {
  const t = text
    .trim()
    .toLowerCase()
    .normalize('NFD')
    .replace(/\p{M}|['’]/gu, '')
    .replace(/[^a-z0-9_.:/-]+/g, '_')
    .replace(/_+/g, '_')
    .replace(/^_|_$/g, '')
  if (t === '') return ''
  return t.includes(':') ? t : `${namespace}:${t}`
}

/** The most entries a list shows at once. */
export const MOST = 60

/** The choices a search finds: those that start with it first, then those that hold every word of it. */
export function search(choices: readonly Choice[], query: string): Choice[] {
  const words = query.toLowerCase().split(/[\s_]+/).filter(Boolean)
  if (words.length === 0) return choices.slice(0, MOST)
  const starts: Choice[] = []
  const holds: Choice[] = []
  for (const c of choices) {
    const name = c.value.toLowerCase()
    const label = c.label?.toLowerCase() ?? ''
    if (!words.every((w) => name.includes(w) || label.includes(w))) continue
    if (name.slice(name.indexOf(':') + 1).startsWith(words[0]) || name.startsWith(words[0]) || label.startsWith(words[0])) starts.push(c)
    else holds.push(c)
    if (starts.length >= MOST) break
  }
  // The very name typed comes first, whatever else holds it: Enter takes the first.
  const asked = query.trim().toLowerCase()
  const exact = choices.find((c) => c.value.toLowerCase() === asked) ?? choices.find((c) => c.value.toLowerCase().endsWith(`:${asked}`))
  const rest = [...starts, ...holds].filter((c) => c !== exact)
  return (exact ? [exact, ...rest] : rest).slice(0, MOST)
}
