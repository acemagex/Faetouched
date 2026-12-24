// What a garden's kinds are called: the twin of Trellis's Names.java. A name is a language key made from the ID; one
// with no line in a language file is called by its path, spelled out.

export function nameKey(kind: 'species' | 'weed' | 'pest', id: string): string {
  return `trellis.${kind}.${id.replaceAll(':', '.').replaceAll('/', '.')}`
}

/** `mypack:herbs/dew_cap` as "Dew Cap". */
export function spelled(id: string): string {
  const path = id.slice(Math.max(id.lastIndexOf('/'), id.indexOf(':')) + 1)
  const words = path.split(/[_.-]+/).filter(Boolean)
  return words.map((w) => w[0]!.toUpperCase() + w.slice(1)).join(' ') || id
}

export const nameOf = (id: string, language: Readonly<Record<string, string>> = {}) => language[nameKey('species', id)] ?? spelled(id)
