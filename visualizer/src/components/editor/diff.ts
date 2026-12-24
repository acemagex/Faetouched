// What a save changes, two ways: line by line as git will show it, and place
// by place in words.
import { isObject, sameJson, type Json, type Path } from './pointer.ts'

export interface DiffLine {
  kind: 'same' | 'gone' | 'new'
  text: string
  /** Line numbers in the old and the new text (1-based), where the line exists there. */
  before?: number
  after?: number
}

const linesOf = (text: string): string[] => {
  if (text === '') return []
  const lines = text.replaceAll('\r\n', '\n').split('\n')
  if (lines.at(-1) === '') lines.pop()
  return lines
}

/** A line diff by longest common run; the files are small, so the plain table is quick enough. */
export function diffLines(before: string, after: string): DiffLine[] {
  const a = linesOf(before)
  const b = linesOf(after)
  const width = b.length + 1
  const run = new Uint32Array((a.length + 1) * width)
  for (let i = a.length - 1; i >= 0; i--)
    for (let j = b.length - 1; j >= 0; j--) run[i * width + j] = a[i] === b[j] ? run[(i + 1) * width + j + 1]! + 1 : Math.max(run[(i + 1) * width + j]!, run[i * width + j + 1]!)
  const out: DiffLine[] = []
  let i = 0
  let j = 0
  while (i < a.length || j < b.length) {
    if (i < a.length && j < b.length && a[i] === b[j]) out.push({ kind: 'same', text: a[i]!, before: ++i, after: ++j })
    else if (j >= b.length || (i < a.length && run[(i + 1) * width + j]! >= run[i * width + j + 1]!)) out.push({ kind: 'gone', text: a[i]!, before: ++i })
    else out.push({ kind: 'new', text: b[j]!, after: ++j })
  }
  return out
}

/** The diff with long unchanged stretches folded away: `null` stands for the lines left out. */
export function foldDiff(lines: readonly DiffLine[], around = 3): (DiffLine | null)[] {
  const near = new Set<number>()
  lines.forEach((l, i) => {
    if (l.kind !== 'same') for (let k = i - around; k <= i + around; k++) near.add(k)
  })
  const out: (DiffLine | null)[] = []
  lines.forEach((l, i) => {
    if (near.has(i)) out.push(l)
    else if (out.at(-1) !== null || out.length === 0) out.push(null)
  })
  return out
}

export interface ValueChange {
  path: Path
  before?: Json
  after?: Json
}

/** Every place whose value differs, deepest first cause: a changed number, not its whole object. */
export function diffValues(before: Json | undefined, after: Json | undefined, path: Path = []): ValueChange[] {
  if (sameJson(before, after)) return []
  if (isObject(before) && isObject(after)) {
    const keys = [...new Set([...Object.keys(before), ...Object.keys(after)])]
    return keys.flatMap((k) => diffValues(before[k], after[k], [...path, k]))
  }
  if (Array.isArray(before) && Array.isArray(after) && before.length === after.length) return before.flatMap((v, i) => diffValues(v, after[i], [...path, i]))
  return [{ path, ...(before !== undefined && { before }), ...(after !== undefined && { after }) }]
}
