'use strict'
// Runs a checked tree, a tick at a time, knowing nothing of any game. The host (the game, a test or a log) gives the facts
// and says which tasks ended; the engine answers with the state, what holds, and what to start, pause and stop.
//
// One tick, in order:
//   1. The facts are read and rounded to 2 decimals. Nothing the tree decides on is finer than what the log says.
//   2. One door at most is taken, the first that opens:
//        "anytime", but for states the active ones ignore;
//        "go", of the innermost state, then of each state around it;
//        "otherwise", of the innermost state in which a task failed or an aspect could not be kept;
//        "then", of the innermost state whose tasks that can end have all ended;
//        "otherwise", of the innermost state whose "most" has run out.
//      Beyond a state that "commits" nothing is asked: what lies around it waits, its tasks paused.
//      A door to a state that is active already is not asked ("then" and "otherwise" may begin one anew).
//   3. On a change the states left end, innermost first. Those come to begin, outermost first: "set", then tasks, then "start".
//      States around the one a door names run on untouched, but for one whose "then" or "otherwise" it was: that has ended.
//   4. What holds ("while") is worked out from the active states, an inner one over an outer. Nobody switches it on or off.
const X = require('./expr.js')
const { line, parent } = require('./check.js')

// a fact as the log can hold it: 2 decimals, and no spaces in a place or a name
const round = (v) => (typeof v === 'number' ? Math.round(v * 100) / 100 : typeof v === 'string' ? v.trim().replace(/\s+/g, ',') : v)

class Engine {
  constructor(tree, { seed = 1, log = () => {}, host = {} } = {}) {
    Object.assign(this, { tree, log, host, seed, draws: 0, t: 0, at: null, entered: {}, left: {}, rests: {}, tasks: [], facts: {}, refused: '', no: [], lost: [] })
    this.memory = {}
    for (const [n, v] of Object.entries(tree.names)) if ('start' in v) this.memory[n] = v.start
  }

  // the same numbers for the same seed, whatever the machine (mulberry32)
  draw() {
    if (this.roll !== undefined) { const r = this.roll; this.roll = undefined; return r } // a story names what chance gave
    let a = (this.seed + ++this.draws * 0x6D2B79F5) | 0
    a = Math.imul(a ^ (a >>> 15), a | 1)
    a ^= a + Math.imul(a ^ (a >>> 7), a | 61)
    return ((a ^ (a >>> 14)) >>> 0) / 4294967296
  }

  get(name, owner) {
    if (name === 'random()') return this.draw()
    if (name === 'time_here') return owner ? this.t - this.entered[owner] : 0
    if (name in this.tree.numbers) return this.tree.numbers[name]
    const own = this.tree.facts[name]
    if (own && own.type === 'since_state') return this.way.includes(own.state) ? 0 : own.state in this.left ? Math.min(999, this.t - this.left[own.state]) : 999
    if (name in this.memory) return this.memory[name]
    return this.facts[name]
  }
  ask(e, owner) { return X.run(e, (n) => this.get(n, owner)) }
  // of parts joined by "or", only those that made it so
  tell(e, owner) {
    if (e.op === 'or' && this.ask(e, owner)) return [e.a, e.b].filter((x) => this.ask(x, owner)).map((x) => this.tell(x, owner)).join(' or ')
    return X.show(e, (n) => this.get(n, owner))
  }
  // why a condition does not hold: the parts of it that are not so
  not(e, owner) { return X.parts(e).filter((p) => !this.ask(p, owner)).map((p) => this.tell(p, owner)).join(' and ') }

  // the active states, innermost first; and of those the ones that may be asked: up to and with the innermost that commits
  get way() { return this.at ? line(this.at) : [] }
  get asked() { const w = this.way, c = w.findIndex((n) => this.tree.states[n].commits); return c < 0 ? w : w.slice(0, c + 1) }

  // what holds now. An aspect written { is, from, until } holds between two marks of its state's clip.
  get holds() {
    const out = {}
    for (const n of this.way) for (const [k, v] of Object.entries(this.tree.states[n].while)) {
      if (k in out) continue
      if (v && typeof v === 'object' && 'is' in v) {
        const s = this.tree.states[n], play = s.do.find((d) => d.clip), marks = this.tree.body.clips[play.clip].marks, at = this.t - this.entered[n] + (play.from ? marks[play.from] : 0)
        if ((v.from && at < marks[v.from]) || (v.until && at >= marks[v.until])) continue
        out[k] = v.is
      } else out[k] = v
    }
    return out
  }

  // why a state will not be entered now, or null
  bars(name) {
    for (const n of line(name)) {
      if (this.way.includes(n) && n !== name) continue
      const s = this.tree.states[n]
      if (s.rest && this.rests[n] > this.t) return `${n} rests ${this.rests[n] - this.t} more`
      if (s.needs && !this.ask(s.needs, null)) return `${n} needs ${this.tell(s.needs, null)}`
    }
    return null
  }

  // The first door of a list that opens: { to, why, at }, or null. deaf: states not to be asked after. must: a list whose last
  // door always opens ("then", "start").
  first(list, owner, why, deaf = [], must = false) {
    const shut = []
    for (const d of list) {
      if (d.to && deaf.includes(d.to)) continue
      if (d.when && !this.ask(d.when, owner)) { if (why && d.to) shut.push(`not to ${d.to}, since not ${this.not(d.when, owner)}`); continue }
      const said = [why, d.when && this.tell(d.when, owner), ...shut].filter(Boolean).join('; ')
      if (!d.pick) {
        const bar = this.bars(d.to)
        if (!bar) return { to: d.to, why: said, at: d.at }
        this.no.push(`${d.to}: ${bar}`)
        continue
      }
      const open = d.of.filter((o) => !deaf.includes(o.to) && (!o.when || this.ask(o.when, owner))).map((o) => ({ ...o, n: round(this.ask(o.by, owner)), bar: this.bars(o.to) }))
      open.filter((o) => o.bar).forEach((o) => this.no.push(`${o.to}: ${o.bar}`))
      const able = open.filter((o) => !o.bar)
      if (!able.length) continue
      const told = `${said ? said + '; ' : ''}${d.pick} of ${able.map((o) => `${o.to} ${o.n}`).join(', ')}`
      let took
      if (d.pick === 'best') took = able.reduce((a, b) => (b.n > a.n ? b : a))
      else {
        const sum = able.reduce((s, o) => s + Math.max(0, o.n), 0)
        if (sum <= 0 && !must) continue // no odds at all: nothing is chosen, but where something must be, the last is
        let r = this.draw() * sum
        took = (sum > 0 && able.find((o) => (r -= Math.max(0, o.n)) < 0)) || able[able.length - 1]
      }
      return { to: took.to, why: told, at: took.at }
    }
    return null
  }

  door() {
    const { states, anytime } = this.tree, way = this.way, asked = this.asked
    const any = this.first(anytime, null, undefined, [...way, ...way.flatMap((n) => states[n].ignores)])
    if (any) return any
    for (const n of asked) { const d = this.first(states[n].go, n, undefined, way); if (d) return d }
    const mine = (n) => this.tasks.filter((k) => k.state === n)
    for (const n of asked) {
      const bad = mine(n).find((k) => k.ended === 'failed') || this.lost.find((l) => l.state === n)
      if (bad) return { to: states[n].otherwise_at, why: `${bad.type} failed${bad.why ? ': ' + bad.why : ''}`, at: `${n}.otherwise`, ended: n }
    }
    for (const n of asked) {
      const can = mine(n).filter((k) => k.ends)
      if (states[n].then && can.length && can.every((k) => k.ended === 'done')) return { ...this.first(states[n].then, n, `${can.map((k) => k.type).join(' and ')} done`, [], true), ended: n }
    }
    for (const n of asked) if (states[n].most && this.t - this.entered[n] >= states[n].most) return { to: states[n].otherwise_at, why: `${n} took its ${states[n].most} ticks`, at: `${n}.otherwise`, ended: n }
    return null
  }

  // the host's facts for this tick; tells: { fail: {type: why}, done: [type], lose: {aspect: why} } for what its tasks did, { roll: 0 to 1 } in a story
  tick(facts, tells = {}) {
    this.t++
    this.no = []
    this.lost = []
    this.roll = tells.roll
    for (const [k, v] of Object.entries(facts)) this.facts[k] = round(v)
    if (!this.at) this.change({ to: this.wanted || this.tree.start, why: this.wanted ? 'it was loaded' : 'it begins' })
    else {
      for (const k of this.tasks) if (!k.ended && !k.paused) {
        if (tells.fail && k.type in tells.fail) { k.ended = 'failed'; k.why = tells.fail[k.type] }
        else if (k.ends && ((tells.done || []).includes(k.type) || (!this.host.slow && k.ticks !== undefined && this.t - k.since >= k.ticks))) k.ended = 'done'
      }
      const held = this.holds
      for (const [a, why] of Object.entries(tells.lose || {})) { const s = a in held && this.way.find((n) => a in this.tree.states[n].while); if (s) this.lost.push({ type: a, why, state: s }) }
      const d = this.door()
      if (d) this.change(d)
      const no = this.no.join('; '), which = no.replace(/[0-9.]+/g, '') // once for each refusal, not again as its count runs down
      if (no && which !== this.refused) this.log(`t=${this.t} ${this.at} refused ${no}`)
      this.refused = which
    }
    return this.at
  }

  change({ to, why, at, ended }) {
    const S = this.tree.states, was = this.at, old = this.way, around = line(parent(to))
    const stay = old.filter((n) => around.includes(n) && !(ended && line(n).includes(ended)))
    for (const n of old.filter((m) => !stay.includes(m))) {
      this.tasks.filter((k) => k.state === n).reverse().forEach((k) => { if (this.host.stop) this.host.stop(k) })
      this.tasks = this.tasks.filter((k) => k.state !== n)
      this.left[n] = this.t
      if (S[n].rest) this.rests[n] = this.t + S[n].rest
    }
    const begin = (n) => {
      this.at = n
      this.entered[n] = this.t
      for (const [k, e] of Object.entries(S[n].set)) this.memory[k] = e ? round(this.ask(e, null)) : null
      for (const d of S[n].do) { const k = { ...d, state: n, since: this.t }; this.tasks.push(k); if (this.host.start) this.host.start(k) }
    }
    this.at = stay[0] || null
    line(to).filter((n) => !stay.includes(n)).reverse().forEach(begin)
    for (let i = 0; S[this.at].start && i < 9; i++) begin(this.first(S[this.at].start, this.at, 'its start', [], true).to)
    const free = this.asked // what lies around a committed state waits
    for (const k of this.tasks) { const p = !free.includes(k.state); if (p !== !!k.paused) { k.paused = p; if (p) k.left = this.t - k.since; else k.since = this.t - k.left; if (this.host.pause) this.host.pause(k) } }
    this.log(`t=${this.t} ${was || '-'} -> ${this.at} because ${why}${at ? ` [${at}]` : ''}`)
  }

  // The one way out of trouble, for a reload or an error, as for a load: a state that stays is begun anew, and from a move
  // it begins again where the tree starts. No move is ever taken up in the middle.
  settle(why) {
    if (!this.at) return
    this.no = []
    const to = this.tree.states[this.at].stays ? this.at : this.tree.start
    this.change({ to, why, ended: line(to).find((n) => this.way.includes(n) && !parent(n)) })
  }

  // one that comes back fresh keeps nothing but its seed: where it stands is for whoever puts it back
  save() { return this.tree.fresh ? { at: null, memory: {}, rests: {}, left: {}, seed: this.seed, draws: this.draws } : { at: this.tree.states[this.at].stays ? this.at : null, memory: { ...this.memory }, rests: Object.fromEntries(Object.entries(this.rests).filter(([, v]) => v > this.t).map(([k, v]) => [k, v - this.t])), left: Object.fromEntries(Object.entries(this.left).map(([k, v]) => [k, v - this.t])), seed: this.seed, draws: this.draws } }
  static load(tree, saved, options) {
    const e = new Engine(tree, { ...options, seed: saved.seed })
    e.draws = saved.draws
    for (const [k, v] of Object.entries(saved.rests)) if (tree.states[k]) e.rests[k] = v
    for (const [k, v] of Object.entries(saved.left)) if (tree.states[k]) e.left[k] = v
    for (const [k, v] of Object.entries(saved.memory)) if (k in e.memory) e.memory[k] = v
    e.wanted = saved.at && tree.states[saved.at] && tree.states[saved.at].stays ? saved.at : tree.start
    return e
  }
}

module.exports = { Engine, round }
