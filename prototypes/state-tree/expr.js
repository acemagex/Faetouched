'use strict'
// The conditions and numbers a tree file writes as text: "gap < gore_range and not steep".
// parse -> a tree of nodes; type -> checked against the names the file declares; run -> a value; tell -> the same text with
// the values beside the names, for the log. No assignment, no loops, no calls but the few below.

const WORD = /^[a-z_][a-z0-9_]*(\.[a-z_][a-z0-9_]*)*/
const CALLS = { has: 1, min: 2, max: 2, random: 2 } // has(prey): there is one; random(60, 200): only in "set", and kept

class Wrong extends Error {}

function parse(text) {
  const toks = []
  let at = 0
  while (at < text.length) {
    const rest = text.slice(at)
    let m
    if ((m = /^\s+/.exec(rest))) { at += m[0].length; continue }
    if ((m = /^\d+(\.\d+)?/.exec(rest))) toks.push({ k: 'num', v: Number(m[0]), at })
    else if ((m = WORD.exec(rest))) toks.push({ k: ['and', 'or', 'not', 'true', 'false'].includes(m[0]) ? m[0] : 'word', v: m[0], at })
    else if ((m = /^(<=|>=|==|!=|<|>|\+|-|\*|\/|\(|\)|,)/.exec(rest))) toks.push({ k: m[0], at })
    else if ((m = /^'([a-z0-9_]*)'/.exec(rest))) toks.push({ k: 'str', v: m[1], at })
    else throw new Wrong(`cannot read "${rest[0]}" at character ${at + 1}` + ({ '&': ': write "and"', '|': ': write "or"', '!': ': write "not"', '=': ': write "=="' }[rest[0]] || ''))
    at += m[0].length
  }
  let i = 0
  const peek = () => (toks[i] ? toks[i].k : 'end')
  const take = (k) => {
    if (peek() !== k) throw new Wrong(`expected "${k}" ${toks[i] ? 'at character ' + (toks[i].at + 1) : 'at the end'}`)
    return toks[i++]
  }
  const chain = (next, ops) => () => {
    let a = next()
    while (ops.includes(peek())) { const op = toks[i++].k; a = { op, a, b: next() } }
    return a
  }
  const atom = () => {
    const k = peek()
    if (k === 'num') return { num: toks[i++].v }
    if (k === 'str') return { str: toks[i++].v }
    if (k === 'true' || k === 'false') { i++; return { bool: k === 'true' } }
    if (k === '-') { i++; return { op: 'neg', a: atom() } }
    if (k === '(') { i++; const e = or(); take(')'); return e }
    if (k === 'word') {
      const name = toks[i++].v
      if (peek() !== '(') return { name }
      i++
      const args = [or()]
      while (peek() === ',') { i++; args.push(or()) }
      take(')')
      return { call: name, args }
    }
    throw new Wrong(toks[i] ? `did not expect "${k}" at character ${toks[i].at + 1}` : 'ends too early')
  }
  const mul = chain(atom, ['*', '/'])
  const add = chain(mul, ['+', '-'])
  const cmp = () => {
    const a = add()
    if (!['<', '<=', '>', '>=', '==', '!='].includes(peek())) return a
    const op = toks[i++].k
    const e = { op, a, b: add() }
    if (['<', '<=', '>', '>=', '==', '!='].includes(peek())) throw new Wrong('two comparisons in a row: join them with "and"')
    return e
  }
  const not = () => (peek() === 'not' ? (i++, { op: 'not', a: not() }) : cmp())
  const and = chain(not, ['and'])
  const or = chain(and, ['or'])
  if (!toks.length) throw new Wrong('is empty')
  const e = or()
  if (peek() !== 'end') throw new Wrong(`did not expect "${toks[i].v || toks[i].k}" at character ${toks[i].at + 1}`)
  return e
}

// names: name -> { is: 'number' | 'yesno' | 'one_of' | 'creature' | 'place', values? }. unknown(name) says what is wrong.
function type(e, names, unknown) {
  const t = (x) => type(x, names, unknown)
  const want = (x, is, what) => {
    const got = t(x)
    if (got.is !== is) throw new Wrong(`${what} wants a ${is}, and ${show(x)} is a ${got.is}` + (got.is === 'creature' || got.is === 'place' ? `: ask has(${show(x)})` : ''))
  }
  if ('num' in e) return { is: 'number' }
  if ('bool' in e) return { is: 'yesno' }
  if ('str' in e) return { is: 'word', word: e.str }
  if (e.name) { if (!names[e.name]) throw new Wrong(unknown(e.name)); return names[e.name] }
  if (e.call) {
    if (!CALLS[e.call]) throw new Wrong(`there is no ${e.call}(): there are ${Object.keys(CALLS).map((c) => c + '()').join(', ')}`)
    if (e.args.length !== CALLS[e.call]) throw new Wrong(`${e.call}() takes ${CALLS[e.call]}`)
    if (e.call === 'has') {
      const got = t(e.args[0])
      if (!['creature', 'place', 'crossing'].includes(got.is)) throw new Wrong(`has() asks after a creature, a place or a crossing, and ${show(e.args[0])} is a ${got.is}`)
      return { is: 'yesno' }
    }
    e.args.forEach((a) => want(a, 'number', e.call + '()'))
    return { is: 'number' }
  }
  if (e.op === 'not') { want(e.a, 'yesno', 'not'); return { is: 'yesno' } }
  if (e.op === 'neg') { want(e.a, 'number', '-'); return { is: 'number' } }
  if (e.op === 'and' || e.op === 'or') { want(e.a, 'yesno', e.op); want(e.b, 'yesno', e.op); return { is: 'yesno' } }
  if (['+', '-', '*', '/', '<', '<=', '>', '>='].includes(e.op)) {
    want(e.a, 'number', e.op); want(e.b, 'number', e.op)
    return { is: '+-*/'.includes(e.op) ? 'number' : 'yesno' }
  }
  const a = t(e.a), b = t(e.b) // == and !=
  if (a.is === 'one_of' && b.is === 'word') {
    if (!a.values.includes(b.word)) throw new Wrong(`${show(e.a)} is never '${b.word}': it is one of ${a.values.join(', ')}`)
  } else if (a.is !== b.is || a.is === 'word') throw new Wrong(`cannot compare ${show(e.a)} (${a.is}) with ${show(e.b)} (${b.is})`)
  return { is: 'yesno' }
}

function run(e, get) {
  const r = (x) => run(x, get)
  if ('num' in e) return e.num
  if ('bool' in e) return e.bool
  if ('str' in e) return e.str
  if (e.name) return get(e.name)
  if (e.call === 'has') return r(e.args[0]) != null
  if (e.call === 'random') { const a = r(e.args[0]), b = r(e.args[1]); return a + get('random()') * (b - a) }
  if (e.call) return Math[e.call](...e.args.map(r))
  switch (e.op) {
    case 'not': return !r(e.a)
    case 'neg': return -r(e.a)
    case 'and': return r(e.a) && r(e.b)
    case 'or': return r(e.a) || r(e.b)
    case '+': return r(e.a) + r(e.b)
    case '-': return r(e.a) - r(e.b)
    case '*': return r(e.a) * r(e.b)
    case '/': { const d = r(e.b); return d === 0 ? 0 : r(e.a) / d }
    case '<': return r(e.a) < r(e.b)
    case '<=': return r(e.a) <= r(e.b)
    case '>': return r(e.a) > r(e.b)
    case '>=': return r(e.a) >= r(e.b)
    case '==': return r(e.a) === r(e.b)
    default: return r(e.a) !== r(e.b)
  }
}

// The text again; with get, each name followed by its value: "gap (4.7) < gore_range (5)".
function show(e, get) {
  const s = (x) => show(x, get)
  if ('num' in e) return String(e.num)
  if ('bool' in e) return String(e.bool)
  if ('str' in e) return `'${e.str}'`
  if (e.name) { if (!get) return e.name; const v = get(e.name); return `${e.name} (${v == null ? 'none' : v === true ? 'yes' : v === false ? 'no' : v})` }
  if (e.call) return `${e.call}(${e.args.map(s).join(', ')})`
  if (e.op === 'not') return 'not ' + (e.a.op && e.a.op !== 'not' ? `(${s(e.a)})` : s(e.a))
  if (e.op === 'neg') return '-' + s(e.a)
  const wrap = (x) => (x.op === 'or' && e.op === 'and' ? `(${s(x)})` : s(x))
  return `${wrap(e.a)} ${e.op} ${wrap(e.b)}`
}

function names(e, into = new Set()) {
  if (e.name) into.add(e.name)
  if (e.call === 'random') into.add('random()')
  for (const x of [e.a, e.b, ...(e.args || [])]) if (x) names(x, into)
  return into
}

// The parts joined by "and" at the top, each alone.
const parts = (e) => (e.op === 'and' ? [...parts(e.a), ...parts(e.b)] : [e])

module.exports = { parse, type, run, show, names, parts, Wrong }
