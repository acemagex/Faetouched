// A small Molang evaluator for GeckoLib animation values (B-042).
// Covers the subset animation files use: numbers, + - * / %, comparisons,
// && || !, ?: , parentheses, `math.*` functions (trig in degrees, as Molang
// has it) and variables (`query.anim_time`, `q.life_time`, `variable.x`...).
// Anything it can't read evaluates to 0 and is reported through `unknown`.

export type MolangVars = Record<string, number>
export type Molang = (vars: MolangVars) => number

const D = Math.PI / 180

const FUNCS: Record<string, (...a: number[]) => number> = {
  abs: Math.abs,
  sin: (x) => Math.sin(x * D),
  cos: (x) => Math.cos(x * D),
  asin: (x) => Math.asin(x) / D,
  acos: (x) => Math.acos(x) / D,
  atan: (x) => Math.atan(x) / D,
  atan2: (y, x) => Math.atan2(y, x) / D,
  clamp: (v, lo, hi) => Math.min(Math.max(v, lo), hi),
  ceil: Math.ceil,
  floor: Math.floor,
  round: Math.round,
  trunc: Math.trunc,
  exp: Math.exp,
  ln: Math.log,
  pow: Math.pow,
  sqrt: Math.sqrt,
  max: Math.max,
  min: Math.min,
  mod: (a, b) => a % b,
  lerp: (a, b, t) => a + (b - a) * t,
  lerprotate: (a, b, t) => {
    const d = ((((b - a) % 360) + 540) % 360) - 180
    return a + d * t
  },
  hermite_blend: (t) => 3 * t * t - 2 * t * t * t,
  pi: () => Math.PI,
  // Random functions are fixed to their midpoint so a clip loops the same each time.
  random: (lo, hi) => (lo + hi) / 2,
  random_integer: (lo, hi) => Math.round((lo + hi) / 2),
  die_roll: (n, lo, hi) => (n * (lo + hi)) / 2,
  die_roll_integer: (n, lo, hi) => Math.round((n * (lo + hi)) / 2),
}

/** Names that aren't variables: `math.pi` is a constant in Molang. */
const CONSTS: Record<string, number> = { 'math.pi': Math.PI, true: 1, false: 0 }

type Tok = { t: 'num'; v: number } | { t: 'id'; v: string } | { t: 'op'; v: string }

function lex(src: string): Tok[] {
  const out: Tok[] = []
  let i = 0
  while (i < src.length) {
    const c = src[i]
    if (/\s/.test(c)) {
      i++
      continue
    }
    const num = /^(\d+\.?\d*|\.\d+)(f)?/i.exec(src.slice(i))
    if (num) {
      out.push({ t: 'num', v: parseFloat(num[1]) })
      i += num[0].length
      continue
    }
    const id = /^[a-z_][a-z0-9_.]*/i.exec(src.slice(i))
    if (id) {
      out.push({ t: 'id', v: id[0].toLowerCase() })
      i += id[0].length
      continue
    }
    const op = /^(&&|\|\||==|!=|<=|>=|\?\?|[-+*/%()<>!?:,;])/.exec(src.slice(i))
    if (op) {
      out.push({ t: 'op', v: op[0] })
      i += op[0].length
      continue
    }
    throw new Error(`unexpected "${c}"`)
  }
  return out
}

type Node = (v: MolangVars) => number

/** Parses one expression; throws on anything outside the subset. */
function parse(src: string, unknown: Set<string>): Node {
  // `return x;` and statements: keep the last expression, the common one-line case.
  const body = src.replace(/^\s*return\s+/i, '').replace(/;\s*$/, '')
  const toks = lex(body)
  let p = 0
  const peek = () => toks[p]
  const isOp = (v: string) => peek()?.t === 'op' && peek()!.v === v
  const eat = (v: string) => {
    if (!isOp(v)) throw new Error(`expected "${v}"`)
    p++
  }

  function primary(): Node {
    const tk = toks[p++]
    if (!tk) throw new Error('unexpected end')
    if (tk.t === 'num') return () => tk.v
    if (tk.t === 'op' && tk.v === '(') {
      const e = ternary()
      eat(')')
      return e
    }
    if (tk.t === 'op' && tk.v === '-') {
      const e = unary()
      return (v) => -e(v)
    }
    if (tk.t === 'op' && tk.v === '!') {
      const e = unary()
      return (v) => (e(v) ? 0 : 1)
    }
    if (tk.t === 'id') {
      const name = tk.v
      if (isOp('(')) {
        p++
        const args: Node[] = []
        if (!isOp(')')) {
          args.push(ternary())
          while (isOp(',')) {
            p++
            args.push(ternary())
          }
        }
        eat(')')
        const fn = FUNCS[name.replace(/^math\./, '')]
        if (!fn || !name.startsWith('math.')) {
          unknown.add(name + '()')
          return () => 0
        }
        return (v) => fn(...args.map((a) => a(v)))
      }
      if (name in CONSTS) return () => CONSTS[name]
      // Normalise the short prefixes so `q.anim_time` and `query.anim_time` are one variable.
      const key = name.replace(/^q\./, 'query.').replace(/^v\./, 'variable.').replace(/^c\./, 'context.').replace(/^t\./, 'temp.')
      return (v) => {
        const x = v[key]
        if (x === undefined) {
          unknown.add(key)
          return 0
        }
        return x
      }
    }
    throw new Error(`unexpected "${tk.v}"`)
  }
  function unary(): Node {
    return primary()
  }
  function binary(next: () => Node, ops: Record<string, (a: number, b: number) => number>): () => Node {
    return () => {
      let left = next()
      while (peek()?.t === 'op' && peek()!.v in ops) {
        const f = ops[toks[p++].v]
        const l = left
        const r = next()
        left = (v) => f(l(v), r(v))
      }
      return left
    }
  }
  const mul = binary(unary, { '*': (a, b) => a * b, '/': (a, b) => (b === 0 ? 0 : a / b), '%': (a, b) => a % b })
  const add = binary(mul, { '+': (a, b) => a + b, '-': (a, b) => a - b })
  const cmp = binary(add, { '<': (a, b) => +(a < b), '>': (a, b) => +(a > b), '<=': (a, b) => +(a <= b), '>=': (a, b) => +(a >= b) })
  const eq = binary(cmp, { '==': (a, b) => +(a === b), '!=': (a, b) => +(a !== b) })
  const and = binary(eq, { '&&': (a, b) => +(!!a && !!b) })
  const or = binary(and, { '||': (a, b) => +(!!a || !!b), '??': (a, b) => a || b })
  function ternary(): Node {
    const c = or()
    if (isOp('?')) {
      p++
      const a = ternary()
      if (isOp(':')) {
        p++
        const b = ternary()
        return (v) => (c(v) ? a(v) : b(v))
      }
      return (v) => (c(v) ? a(v) : 0)
    }
    return c
  }
  const e = ternary()
  if (p < toks.length) throw new Error(`unexpected "${toks[p].v}"`)
  return e
}

/**
 * Compiles a value from an animation file: a number, or a Molang string.
 * Unreadable expressions and unknown variables or functions are added to `unknown`.
 */
export function compileMolang(value: unknown, unknown: Set<string>): Molang {
  if (typeof value === 'number') return () => value
  if (typeof value !== 'string') return () => 0
  const s = value.trim()
  if (s === '') return () => 0
  const n = Number(s)
  if (!Number.isNaN(n)) return () => n
  try {
    return parse(s, unknown)
  } catch (e) {
    unknown.add(`"${s}" (${e instanceof Error ? e.message : String(e)})`)
    return () => 0
  }
}
