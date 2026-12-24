// What changed between two texts, line by line, for the comparison before a save.

export interface DiffLine {
  kind: 'same' | 'out' | 'in'
  text: string
  /** Line numbers in the old and the new text (1-based). */
  a?: number
  b?: number
}

/** One run of unchanged lines the comparison leaves out. */
export interface Gap {
  kind: 'gap'
  lines: number
}

function linesOf(text: string): string[] {
  if (text === '') return []
  const all = text.split(/\r?\n/)
  if (all[all.length - 1] === '') all.pop()
  return all
}

/** The shortest list of lines taken out and put in, by the longest common subsequence. The files here are small. */
export function diffLines(before: string, after: string): DiffLine[] {
  const a = linesOf(before)
  const b = linesOf(after)
  let head = 0
  while (head < a.length && head < b.length && a[head] === b[head]) head++
  let tail = 0
  while (tail < a.length - head && tail < b.length - head && a[a.length - 1 - tail] === b[b.length - 1 - tail]) tail++
  const n = a.length - head - tail
  const m = b.length - head - tail
  // longest[i][j]: the longest common run of what is left from i and j.
  const longest = Array.from({ length: n + 1 }, () => new Uint32Array(m + 1))
  for (let i = n - 1; i >= 0; i--) {
    for (let j = m - 1; j >= 0; j--) longest[i][j] = a[head + i] === b[head + j] ? longest[i + 1][j + 1] + 1 : Math.max(longest[i + 1][j], longest[i][j + 1])
  }
  const out: DiffLine[] = []
  for (let i = 0; i < head; i++) out.push({ kind: 'same', text: a[i], a: i + 1, b: i + 1 })
  let i = 0
  let j = 0
  while (i < n || j < m) {
    if (i < n && j < m && a[head + i] === b[head + j]) {
      out.push({ kind: 'same', text: a[head + i], a: head + i + 1, b: head + j + 1 })
      i++
      j++
    } else if (i < n && (j >= m || longest[i + 1][j] >= longest[i][j + 1])) {
      out.push({ kind: 'out', text: a[head + i], a: head + i + 1 })
      i++
    } else {
      out.push({ kind: 'in', text: b[head + j], b: head + j + 1 })
      j++
    }
  }
  for (let t = tail; t > 0; t--) out.push({ kind: 'same', text: a[a.length - t], a: a.length - t + 1, b: b.length - t + 1 })
  return out
}

/** The same with long unchanged runs left out, `around` lines kept on each side of a change. */
export function shorten(lines: readonly DiffLine[], around = 3): (DiffLine | Gap)[] {
  const keep = lines.map(() => false)
  lines.forEach((l, i) => {
    if (l.kind === 'same') return
    for (let k = Math.max(0, i - around); k <= Math.min(lines.length - 1, i + around); k++) keep[k] = true
  })
  const out: (DiffLine | Gap)[] = []
  let skipped = 0
  lines.forEach((l, i) => {
    if (!keep[i]) {
      skipped++
      return
    }
    if (skipped > 0) out.push({ kind: 'gap', lines: skipped })
    skipped = 0
    out.push(l)
  })
  if (skipped > 0) out.push({ kind: 'gap', lines: skipped })
  return out
}
