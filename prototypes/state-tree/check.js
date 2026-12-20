'use strict'
// Reads a tree file and says everything wrong with it: where, what, and the cure. A tree with a fault is not run.
const fs = require('fs')
const path = require('path')
const X = require('./expr.js')

const SHELF = JSON.parse(fs.readFileSync(path.join(__dirname, 'shelf.json'), 'utf8'))
const TOP = ['format', 'creature', 'says', 'body', 'area', 'comes_back', 'start', 'numbers', 'facts', 'memory', 'anytime', 'states']
const STATE = ['says', 'needs', 'rest', 'set', 'while', 'do', 'start', 'go', 'ignores', 'commits', 'stays', 'most', 'then', 'otherwise']
const BUILT_IN = { time_here: { is: 'number', range: [0, 1e9] } } // ticks in the state whose door is being asked

function near(word, list) {
  const d = (a, b) => {
    const row = Array.from({ length: b.length + 1 }, (_, j) => j)
    for (let i = 1; i <= a.length; i++) {
      let last = row[0]++
      for (let j = 1; j <= b.length; j++) { const was = row[j]; row[j] = Math.min(row[j] + 1, row[j - 1] + 1, last + (a[i - 1] === b[j - 1] ? 0 : 1)); last = was }
    }
    return row[b.length]
  }
  const best = list.map((w) => [d(word, w), w]).sort((a, b) => a[0] - b[0])[0]
  return best && best[0] <= Math.max(2, word.length / 3) ? `: did you mean "${best[1]}"?` : `. There are: ${list.join(', ')}`
}

const parent = (name) => (name.includes('.') ? name.slice(0, name.lastIndexOf('.')) : null)
const line = (name) => { const l = []; for (let n = name; n; n = parent(n)) l.push(n); return l } // itself, then outward; [] for null

// file -> { tree, errors, warnings }. The tree is compiled: conditions parsed, doors made lists, names resolved.
function check(file, text = fs.readFileSync(file, 'utf8')) {
  const errors = [], warnings = []
  const err = (where, what) => errors.push(`${where}: ${what}`)
  const warn = (where, what) => warnings.push(`${where}: ${what}`)
  let raw
  if (text.charCodeAt(0) === 0xFEFF) text = text.slice(1) // a byte-order mark: PowerShell writes one
  try { raw = JSON.parse(text) } catch (e) { return { errors: [`the file: not JSON: ${e.message}`], warnings } }
  const twice = doubled(text)
  twice.forEach((k) => err(`"${k}"`, 'is written twice; the second would silently replace the first'))
  // a length in ticks: a number, or a text worked out from the file's own numbers once, when it loads
  const fixed = (where, src) => {
    if (src === undefined) return 0
    if (typeof src === 'number') return src
    const e = read(where, src, 'number')
    if (!e) return 0
    const loose = [...X.names(e)].filter((n) => !(n in numbers))
    if (loose.length) { err(where, `must be fixed when the file loads, and "${loose[0]}" changes`); return 0 }
    return Math.round(X.run(e, (n) => numbers[n]))
  }
  const keys = (o, allowed, where) => Object.keys(o).forEach((k) => { if (!allowed.includes(k)) err(where, `there is no "${k}" here${near(k, allowed)}`) })
  keys(raw, TOP, 'the file')
  if (raw.format !== 1) err('format', 'must be 1')
  for (const k of ['start', 'facts', 'states']) if (!raw[k]) err('the file', `needs "${k}"`)
  if (errors.length) return { errors, warnings }
  let body = { clips: {}, paces: {}, boxes: {} }
  if (raw.body) { try { body = JSON.parse(fs.readFileSync(path.join(path.dirname(file), raw.body), 'utf8')) } catch (e) { err('body', `cannot read ${raw.body}`) } }

  // ---- the names a condition may use ----
  const names = { ...BUILT_IN }, from = { time_here: 'built in' }
  const name = (n, kind, is) => {
    if (!/^[a-z][a-z0-9_]*$/.test(n)) err(`${kind} ${n}`, 'a name is lower-case letters, digits and _')
    if (names[n]) err(`${kind} ${n}`, `the name is taken (${from[n]})`)
    names[n] = is; from[n] = kind
  }
  const numbers = {}
  for (const [n, v] of Object.entries(raw.numbers || {})) {
    name(n, 'number', { is: 'number', value: v.value })
    if (typeof v.value !== 'number') err(`numbers.${n}`, 'needs a "value" that is a number')
    if (!v.says) err(`numbers.${n}`, 'needs "says": what it changes, in plain words')
    numbers[n] = v.value
  }
  for (const [n, m] of Object.entries(raw.memory || {})) {
    const kinds = ['number', 'yesno', 'creature', 'place', 'crossing']
    if (!kinds.includes(m.is)) err(`memory.${n}`, `"is" must be one of ${kinds.join(', ')}`)
    name(n, 'memory', { is: m.is, range: [-999, 999], start: 'start' in m ? m.start : m.is === 'number' ? 0 : m.is === 'yesno' ? false : null })
  }
  for (const [n, f] of Object.entries(raw.facts)) {
    const t = SHELF.facts[f.type]
    if (!t) { err(`facts.${n}`, `there is no fact type "${f.type}"${near(String(f.type), Object.keys(SHELF.facts))}`); name(n, 'fact', { is: 'number' }); continue }
    const is = t.gives === 'rule' ? (f.condition ? 'yesno' : 'number') : t.gives
    if (f.quantity && !f.range) err(`facts.${n}`, 'a quantity needs "range": [least, most], so that a run at random can vary it')
    name(n, 'fact', { is, values: t.values, range: f.range || t.range, nobody: t.nobody })
  }
  const unknown = (n) => (SHELF.facts[n] ? `there is no fact "${n}": add ${declare(n)} to "facts"` : `there is no "${n}"${near(n, Object.keys(names))}`)
  const declare = (n) => `"${n}": ${JSON.stringify({ type: n, ...Object.fromEntries(Object.entries(SHELF.facts[n].settings).filter(([, s]) => !/[?=]/.test(s)).map(([k]) => [k, '...'])) })}`
  const used = new Set()
  const read = (where, src, want) => { // an expression: a number or a text
    if (typeof src === 'number' && want === 'number') return { num: src }
    if (typeof src !== 'string') { err(where, `must be a text such as "gap < 5"`); return null }
    try {
      const e = X.parse(src), got = X.type(e, names, unknown)
      if (got.is !== want) throw new X.Wrong(`gives a ${got.is}, and a ${want} is wanted` + (got.is === 'creature' || got.is === 'place' || got.is === 'crossing' ? `: ask has(${src})` : ''))
      X.names(e).forEach((n) => used.add(n))
      if (X.names(e).has('random()') && !where.includes('.set.')) err(where, 'random() is only for "set": a condition asked every tick would roll every tick. Keep the number in memory, or use a pick by odds')
      return e
    } catch (e) { if (!(e instanceof X.Wrong)) throw e; err(where, `"${src}" ${e.message}`); return null }
  }
  const settings = (where, o, spec, clip) => {
    keys(o, ['type', ...Object.keys(spec)], where)
    for (const [k, s] of Object.entries(spec)) {
      const v = o[k], opt = s.endsWith('?') || s.includes('='), kind = s.replace(/\?|=.*/g, '')
      if (v === undefined) { if (!opt) err(where, `needs "${k}" (${kind})`); continue }
      if (kind === 'rule' && !SHELF.rules.includes(String(v && v.type).replace(/^heddle:/, ''))) warn(`${where}.${k}`, `no rule "${v && v.type}" is known here${near(String(v && v.type), SHELF.rules)} If it is a new one, say so to whoever writes it`)
      if (kind === 'number') read(`${where}.${k}`, v, 'number')
      else if (/creature|place|crossing/.test(kind)) {
        if (!names[v]) err(`${where}.${k}`, unknown(v)); else if (!kind.split('|').includes(names[v].is)) err(`${where}.${k}`, `"${v}" is a ${names[v].is}, and a ${kind.split('|').join(' or ')} is wanted`); else used.add(v)
      } else if (kind === 'state') { if (!raw.states[v]) err(`${where}.${k}`, `there is no state "${v}"${near(String(v), Object.keys(raw.states))}`)
      } else if (kind === 'clip') { if (!body.clips[v]) err(`${where}.${k}`, `${raw.body} has no clip "${v}"${near(v, Object.keys(body.clips))}`)
      } else if (kind === 'mark') {
        if (!clip) err(`${where}.${k}`, `waits for the mark "${v}", and no task here plays a clip`)
        else if (body.clips[clip] && !(v in body.clips[clip].marks)) err(`${where}.${k}`, `the clip "${clip}" has no mark "${v}"${Object.keys(body.clips[clip].marks).length ? near(v, Object.keys(body.clips[clip].marks)) : '. It has none'}`)
      }
    }
  }
  for (const [n, f] of Object.entries(raw.facts)) if (SHELF.facts[f.type]) settings(`facts.${n}`, f, SHELF.facts[f.type].settings)

  // ---- the area it never leaves, and how it comes back ----
  let area = null
  if (raw.area !== undefined) {
    keys(raw.area, ['radius', 'under', 'free'], 'area')
    if (raw.area.radius === undefined) err('area', 'needs "radius", in blocks')
    if ((raw.area.under === undefined) === (raw.area.free === undefined)) err('area', 'needs one of the two: "under" (it lives on the surface, and its area goes so many blocks below) or "free" (it lives below, and leaves so many blocks of the surface)')
    area = Object.fromEntries(Object.entries(raw.area).map(([k, v]) => [k, fixed(`area.${k}`, v)]))
  }
  for (const [n, f] of Object.entries(raw.facts)) if ((SHELF.facts[f.type] || {}).needs_area && !area) err(`facts.${n}`, 'asks about its area, and the file has no "area"')
  if (![undefined, 'as_it_was', 'fresh'].includes(raw.comes_back)) err('comes_back', '"as_it_was" (its state, memory and health are kept; so too when left out) or "fresh" (at its start, with full health, where it last stood well)')

  // ---- the states ----
  const S = {}, all = Object.keys(raw.states)
  const doors = (where, list, owner, must) => {
    const l = typeof list === 'string' ? [{ to: list }] : list
    if (!Array.isArray(l)) { err(where, 'must be a state\'s name or a list of doors'); return [] }
    return l.map((d, i) => {
      const at = `${where}[${i + 1}]`
      if (d.pick) { // one of several, by score or by odds
        keys(d, ['pick', 'when', 'of'], at)
        if (!['best', 'odds'].includes(d.pick)) err(at, '"pick" is "best" (the highest score) or "odds" (by chance)')
        const by = d.pick === 'best' ? 'score' : 'odds'
        const of = (d.of || []).map((o, j) => {
          keys(o, ['to', 'when', by], `${at}.of[${j + 1}]`)
          if (o[by] === undefined) err(`${at}.of[${j + 1}]`, `needs "${by}"`)
          return { to: target(`${at}.of[${j + 1}]`, o.to), when: o.when === undefined ? null : read(`${at}.of[${j + 1}]`, o.when, 'yesno'), by: o[by] === undefined ? null : read(`${at}.of[${j + 1}].${by}`, o[by], 'number'), at: `${at}.of[${j + 1}]` }
        })
        if (of.length < 2) err(at, 'a pick needs two or more in "of"')
        return { pick: d.pick, of, when: d.when === undefined ? null : read(at, d.when, 'yesno'), at }
      }
      keys(d, ['to', 'when'], at)
      if (d.when === undefined && !must) err(at, 'needs "when": without it this door is taken at once')
      return { to: target(at, d.to), when: d.when === undefined ? null : read(at, d.when, 'yesno'), at }
    })
  }
  const target = (where, n) => { if (!all.includes(n)) { err(where, `there is no state "${n}"${near(String(n), all)}`); return null } return n }

  for (const n of all) {
    const s = raw.states[n], where = n
    keys(s, STATE, where)
    if (!/^[a-z][a-z0-9_]*(\.[a-z][a-z0-9_]*)*$/.test(n)) err(where, 'a state\'s name is lower-case words joined by dots')
    if (parent(n) && !all.includes(parent(n))) err(where, `lies inside "${parent(n)}", which is not written`)
    if (!s.says) err(where, 'needs "says": one line in plain words')
    const inside = all.filter((m) => parent(m) === n)
    const c = S[n] = { name: n, says: s.says, inside, stays: s.stays === true, commits: s.commits === true, most: fixed(`${where}.most`, s.most), rest: fixed(`${where}.rest`, s.rest), ignores: s.ignores || [], while: s.while || {}, do: [], set: {} }
    if (s.needs !== undefined) c.needs = read(`${where}.needs`, s.needs, 'yesno')
    const clip = (s.do || []).map((t) => t.clip).find(Boolean) || null
    c.do = (s.do || []).map((t, i) => {
      const at = `${where}.do[${i + 1}]`, type = SHELF.tasks[t.type]
      if (!type) { err(at, `there is no task "${t.type}"${near(String(t.type), Object.keys(SHELF.tasks))}`); return null }
      settings(at, t, type.settings, clip)
      const ticks = type.clip ? (body.clips[t.clip] || {}).ticks - (t.from ? (body.clips[t.clip] || { marks: {} }).marks[t.from] || 0 : 0) : type.ticks === 'mark' ? ((body.clips[clip] || { marks: {} }).marks[t.at]) : type.ticks
      return { ...t, ends: type.ends, can_fail: !!type.can_fail, asks_way: !!type.asks_way, ticks, at }
    }).filter(Boolean)
    for (const [k, whole] of Object.entries(c.while)) {
      const a = SHELF.aspects[k], at = `${where}.while.${k}`, timed = whole && typeof whole === 'object' && !Array.isArray(whole), v = timed ? whole.is : whole
      if (timed) { // it holds only between two marks of the clip this state plays
        keys(whole, ['is', 'from', 'until'], at)
        for (const m of [whole.from, whole.until]) if (m !== undefined) { if (!clip) err(at, `waits for the mark "${m}", and no task here plays a clip`); else if (body.clips[clip] && !(m in body.clips[clip].marks)) err(at, `the clip "${clip}" has no mark "${m}"${near(m, Object.keys(body.clips[clip].marks))}`) }
      }
      if (!a) { err(at, `there is no aspect "${k}"${near(k, Object.keys(SHELF.aspects))}`); continue }
      if (a.is === 'pace' && !(v in body.paces)) err(at, `${raw.body} has no pace "${v}"${near(String(v), Object.keys(body.paces))}`)
      if (a.is === 'box' && !(v in body.boxes)) err(at, `${raw.body} has no box "${v}"${near(String(v), Object.keys(body.boxes))}`)
      if (a.is === 'ways') v.forEach((w) => { if (!a.values.includes(w)) err(at, `there is no way of going "${w}"${near(w, a.values)}`) })
      if (a.is === 'number') read(at, v, 'number')
      if (a.is === 'clip' && !body.clips[v]) err(at, `${raw.body} has no clip "${v}"${near(String(v), Object.keys(body.clips))}`)
      if (a.is === 'creature') { if (!names[v]) err(at, unknown(v)); else if (names[v].is !== 'creature') err(at, `"${v}" is a ${names[v].is}, and a creature is wanted`); else used.add(v) }
    }
    for (const [k, v] of Object.entries(s.set || {})) {
      if (!(raw.memory || {})[k]) { err(`${where}.set.${k}`, `"${k}" is not in "memory"${near(k, Object.keys(raw.memory || {}))}`); continue }
      if (['number', 'yesno'].includes(names[k].is)) c.set[k] = read(`${where}.set.${k}`, v, names[k].is)
      else if (v === 'nobody') c.set[k] = null
      else if (!names[v] || names[v].is !== names[k].is) err(`${where}.set.${k}`, names[v] ? `"${v}" is a ${names[v].is}, and "${k}" keeps a ${names[k].is}` : unknown(String(v)))
      else { c.set[k] = { name: v }; used.add(v) }
    }
    c.go = s.go ? doors(`${where}.go`, s.go, n, false) : []
    if (s.then !== undefined) c.then = doors(`${where}.then`, s.then, n, true)
    if (s.start !== undefined) c.start = doors(`${where}.start`, s.start, n, true)
    if (s.otherwise !== undefined) c.otherwise = target(`${where}.otherwise`, s.otherwise)
    for (const i of c.ignores) if (!(raw.anytime || []).some((d) => d.to === i || (d.of || []).some((o) => o.to === i))) err(`${where}.ignores`, `nothing in "anytime" goes to "${i}"`)
  }
  const anytime = raw.anytime ? doors('anytime', raw.anytime, null, false) : []
  if (!all.includes(raw.start)) err('start', `there is no state "${raw.start}"${near(String(raw.start), all)}`)
  const tree = { file: path.basename(file), creature: raw.creature, says: raw.says, start: raw.start, area, fresh: raw.comes_back === 'fresh', numbers, notes: raw.numbers || {}, names, facts: raw.facts, states: S, anytime, body, order: all }
  if (errors.length) return { errors, warnings, tree }

  // ---- the shape: every state can be left, every leaving is foreseen, every state can be come to ----
  // outward from a state as far as anything is asked: to the one that commits
  const span = (n) => { const l = line(n), i = l.findIndex((m) => S[m].commits); return i < 0 ? l : l.slice(0, i + 1) }
  const up = (n, f) => span(n).map((m) => S[m]).find(f)
  for (const n of all) {
    const c = S[n], leaf = !c.inside.length
    c.otherwise_at = (up(n, (s) => s.otherwise) || {}).otherwise
    if (!leaf && !c.start) err(n, `has states inside it and no "start": say which of them it begins in`)
    if (leaf && c.start) err(n, '"start" is for a state with others inside it')
    if (c.start) c.start.forEach((d) => flat(d).forEach((t) => { if (parent(t) !== n) err(d.at, `"start" must lead to a state directly inside ${n}, and ${t} is not`) }))
    const ends = c.do.some((t) => t.ends), fails = c.do.some((t) => t.can_fail) || Object.keys(c.while).some((k) => SHELF.aspects[k].can_fail)
    if (ends && !c.then && !c.stays && !up(n, (s) => s.stays)) err(n, `its ${c.do.filter((t) => t.ends).map((t) => t.type).join(', ')} will end, and there is no "then" to say what follows`)
    if (c.then && !ends) err(n, '"then" is never reached: nothing in "do" ends by itself')
    if (leaf && up(n, (s) => s.stays)) c.stays = true // "stays" said around it counts for it
    if (leaf && c.stays && up(n, (s) => s.most)) err(n, `"stays", but ${up(n, (s) => s.most).name} around it has a "most": take out one of the two`)
    if (leaf && c.stays && ends && S[n].then) err(n, '"stays", but a task in it ends by itself and "then" leads on: take out one of the two')
    if (leaf && !c.stays && !ends && !up(n, (s) => s.most)) err(n, 'could last for ever: give it "most" (the longest it may take, in ticks), or say "stays": true')
    if ((fails || c.most) && !c.otherwise_at) err(n, `${fails ? 'can fail' : 'can run out of time'} and has no "otherwise", nor has any state around it${span(n).length < line(n).length || c.commits ? ' within the one that commits' : ''}`)
    if (leaf && !c.stays && !span(n).some((m) => S[m].do.length || S[m].go.length || S[m].most)) err(n, 'does nothing and waits for nothing')
    for (const [k, list] of [['then', c.then], ['start', c.start]]) if (list) {
      const last = list[list.length - 1]
      if (last.when || (last.pick && !last.of.some((o) => !o.when && !refuses(o.to, n)))) err(last.at, `the last door of "${k}" must be open always: ${last.pick ? 'one of its choices needs no "when", and no "needs" or "rest" on the state it leads to' : 'leave out its "when"'}`)
      flat(last).forEach((t) => { const r = refuses(t, n); if (r && last.to) err(last.at, `must always open, and ${r} can refuse (it has ${S[r].needs ? '"needs"' : '"rest"'})`) })
    }
  }
  // a door of "go" to a state that is active whenever it is asked is never taken
  for (const n of all) S[n].go.forEach((d) => flat(d).forEach((t) => { if (line(n).includes(t)) err(d.at, `leads to ${t}, which is active already whenever this is asked: name the state inside it that you mean`) }))
  function flat(d) { return d.pick ? d.of.map((o) => o.to) : [d.to] }
  // the state that could refuse a door from n to t: t itself, or one around it that n is not already in
  function refuses(t, n) { return line(t).find((m) => (m === t || !line(n).includes(m)) && (S[m].needs || S[m].rest)) }
  // where it begins, and begins again after trouble, must always take it
  if (refuses(raw.start, null)) err('start', `must always open, and ${raw.start} can refuse`)
  const firsts = (n) => (S[n].start ? S[n].start.flatMap(flat).flatMap(firsts) : [n])
  firsts(raw.start).filter((n) => !S[n].stays).forEach((n) => err('start', `may begin in ${n}, which does not stay: after a reload or a load it begins here, so every state it may begin in must stay`))
  // "otherwise", or where there is none the last door of "then", must come in a few steps to a state that stays
  for (const n of all) {
    const seen = []
    let at = n
    while (at && !(S[leafOf(at)].stays)) {
      if (seen.includes(at)) { err(n, `its ways out go round in a circle: ${[...seen, at].join(' -> ')}`); break }
      seen.push(at)
      const last = (S[leafOf(at)].then || []).slice(-1)[0], o = S[at].otherwise_at || (last && flat(last)[0])
      if (!o) break
      const r = refuses(o, at)
      if (r) err(`${at}.otherwise`, `must always open, and ${r} can refuse (it has ${S[r].needs ? '"needs"' : '"rest"'})`)
      at = o
    }
  }
  function leafOf(n) { let m = n, i = 0; while (S[m].start && i++ < 9) m = S[m].start[S[m].start.length - 1].to || S[m].start[S[m].start.length - 1].of[0].to; return m }
  // come to, from the start
  const reached = new Set(), todo = [raw.start, ...anytime.flatMap(flat)]
  while (todo.length) {
    const n = todo.pop()
    for (const m of line(n)) {
      if (reached.has(m)) continue
      reached.add(m)
      const c = S[m]
      todo.push(...c.go.flatMap(flat), ...(c.then || []).flatMap(flat), ...(c.otherwise ? [c.otherwise] : []))
    }
    if (S[n].start) todo.push(...S[n].start.flatMap(flat))
  }
  all.filter((n) => !reached.has(n)).forEach((n) => err(n, 'nothing leads here'))

  // ---- what way-finding needs answered ----
  for (const n of all.filter((m) => !S[m].inside.length)) {
    const l = span(n).map((m) => S[m])
    const goer = l.find((s) => s.do.some((t) => t.asks_way))
    if (!goer) continue
    const goes = `goes somewhere${goer.name === n ? '' : ` (by the go_to of ${goer.name}, where one door would do for all inside it)`}`
    const asked = l.flatMap((s) => s.go).filter((d) => d.when).map((d) => X.show(d.when))
    const ways = (l.find((s) => s.while.ways) || { while: {} }).while.ways
    if (!ways) { err(n, `${goes}, and no "ways" says how it may go`); continue }
    const fact = (type) => Object.keys(raw.facts).find((f) => raw.facts[f].type === type)
    for (const w of ways.filter((w) => SHELF.aspects.ways.committing.includes(w))) if (!asked.some((a) => a.includes(`${fact('crossing')} == '${w}'`))) err(n, `allows way-finding to offer a ${w}, and no door here or around it asks crossing == '${w}': the offer would lapse every time, and the way round it be taken, or none`)
    if (!asked.some((a) => fact('going') && a.includes(`${fact('going')}`) && a.includes("'no_way'"))) err(n, `${goes}, and no door here or around it says what to do when there is no way: add { "to": ..., "when": "going == 'no_way'" } to "go"${fact('going') ? '' : `, and ${declare('going')} to "facts"`}`)
    if (!asked.some((a) => fact('going') && a.includes("'arrived'"))) err(n, `${goes}, and no door here or around it says what to do when it has arrived: going == 'arrived'`)
  }

  // ---- doors that can never open, or never be reached, or open both ways at once ----
  const box = (e) => interval(e, names, numbers)
  for (const n of [null, ...all]) {
    const lists = n ? [S[n].go, S[n].then || [], S[n].start || []] : [anytime]
    for (const list of lists) list.forEach((d, j) => {
      if (!d.when || d.pick) { if (!d.when && j < list.length - 1 && !d.pick) err(list[j + 1].at, `is never looked at: ${d.at} always opens`); return }
      const branches = (e) => (e.op === 'or' ? [...branches(e.a), ...branches(e.b)] : [e])
      const mine = branches(d.when).map(box)
      if (mine.every((m) => m === 'never')) { err(d.at, `"${X.show(d.when)}" can never hold`); return }
      for (const b of list.slice(0, j)) {
        if (b.pick || !b.when || refuses(b.to, n)) continue
        const theirs = branches(b.when).map(box).filter((m) => m && m !== 'never')
        if (mine.every((m) => m && (m === 'never' || theirs.some((x) => implies(m, x))))) err(d.at, `is never taken: whenever "${X.show(d.when)}" holds, ${b.at} "${X.show(b.when)}" holds as well and comes first`)
      }
    })
  }
  // two doors of "anytime" that can both be open, to states that do not ignore each other, take turns for ever
  const any = anytime.flatMap((d) => (d.pick ? d.of.map((o) => ({ ...o, when: o.when || d.when })) : [d]))
  any.forEach((a, i) => any.slice(i + 1).forEach((b) => {
    if (a.to === b.to || !a.when || !b.when) return
    const deaf = (n, to) => line(n).some((m) => S[m].ignores.includes(to)), one = box(a.when), two = box(b.when)
    if (one === 'never' || two === 'never' || (one && two && !meet(one, two))) return
    if (!deaf(a.to, b.to) && !deaf(b.to, a.to) && !refuses(a.to, b.to) && !refuses(b.to, a.to)) err(b.at, `and ${a.at} can both be open at once: it would go to and fro between ${a.to} and ${b.to} every tick. Say in one of the two which it "ignores"`)
  }))
  // a door out of a state that "anytime" at once fetches back from where it led
  const ors = (e) => (e.op === 'or' ? [...ors(e.a), ...ors(e.b)] : [e])
  any.forEach((a) => { if (a.when) for (const n of [...new Set([...line(a.to), ...firsts(a.to)])]) for (const g of S[n].go) for (const to of flat(g)) {
    if (!g.when || line(to).includes(a.to) || line(to).some((m) => S[m].ignores.includes(a.to)) || refuses(a.to, to) || refuses(to, n)) continue
    const clash = ors(a.when).some((x) => ors(g.when).some((y) => { const p = box(x), q = box(y); return p && q && p !== 'never' && q !== 'never' && !q.time_here && meet(p, q) }))
    if (clash) err(g.at, `leads to ${to} while ${a.at} may still hold, which fetches it back to ${a.to} at once: say in "when" that it does not hold, or let ${to} ignore ${a.to}`)
  } })
  for (const a of all) for (const d of S[a].go) for (const back of d.to && S[d.to] ? S[d.to].go.filter((x) => x.to === a) : []) {
    if (a > d.to || !d.when || !back.when || refuses(d.to, a) || refuses(a, d.to)) continue
    const both = ors(d.when).some((x) => ors(back.when).some((y) => { const one = box(x), two = box(y); return one && two && one !== 'never' && two !== 'never' && !one.time_here && !two.time_here && meet(one, two) }))
    if (both) warn(d.at, `and ${back.at} can both be open at once: it would go to and fro every tick. Leave a gap between the two numbers, or ask for time_here in one`)
  }
  for (const n of Object.keys(raw.numbers || {})) if (!used.has(n)) warn(`numbers.${n}`, 'is used nowhere')
  for (const n of Object.keys(raw.facts)) if (!used.has(n)) warn(`facts.${n}`, 'is used nowhere')
  return { tree, errors, warnings }
}

// A condition that is only parts joined by "and", each a name against a fixed number or word, as what each name may be:
// { gap: {lo, hi, loOpen, hiOpen}, steep: {is: [true]}, ... }. null when it is not that plain; 'never' when nothing fits.
function interval(e, names, numbers) {
  const out = {}
  for (const p of X.parts(e)) {
    const not = p.op === 'not' ? p.a : null, plain = not || p
    if (plain.name || (plain.call === 'has' && plain.args[0].name)) {
      const k = plain.name || `has(${plain.args[0].name})`, v = !not
      if (out[k] && !out[k].is.includes(v)) return 'never'
      out[k] = { is: [v] }
      continue
    }
    if (not || !p.op) return null
    let { op, a, b } = p
    const num = (x) => { try { return X.run(x, (n) => { if (!(n in numbers)) throw new Error(); return numbers[n] }) } catch (_) { return null } }
    if (!a.name || a.name in numbers) { if (b.name && !(b.name in numbers)) { [a, b] = [b, a]; op = { '<': '>', '>': '<', '<=': '>=', '>=': '<=' }[op] || op } else return null }
    const t = names[a.name]
    if (b.str !== undefined) {
      const is = t.values.filter((v) => (op === '==') === (v === b.str)), was = out[a.name] ? out[a.name].is : t.values
      out[a.name] = { is: was.filter((v) => is.includes(v)) }
      if (!out[a.name].is.length) return 'never'
      continue
    }
    const v = num(b)
    if (typeof v !== 'number' || !t.range || op === '!=') return null
    const r = out[a.name] || { lo: t.range[0], hi: Math.max(t.range[1], t.nobody === undefined ? -Infinity : t.nobody), loOpen: false, hiOpen: false }
    if (['<', '<=', '=='].includes(op) && v <= r.hi) { r.hiOpen = op === '<' || (v === r.hi && r.hiOpen); r.hi = v }
    if (['>', '>=', '=='].includes(op) && v >= r.lo) { r.loOpen = op === '>' || (v === r.lo && r.loOpen); r.lo = v }
    if ((op === '>' && v >= r.hi) || (op === '<' && v <= r.lo && !(v === r.lo && false)) || r.lo > r.hi || (r.lo === r.hi && (r.loOpen || r.hiOpen))) return 'never'
    out[a.name] = r
  }
  return out
}
const within = (a, b) => (a.is ? a.is.every((v) => b.is.includes(v)) : (a.lo > b.lo || (a.lo === b.lo && (a.loOpen || !b.loOpen))) && (a.hi < b.hi || (a.hi === b.hi && (a.hiOpen || !b.hiOpen))))
const implies = (a, b) => Object.keys(b).every((k) => a[k] && within(a[k], b[k]))
const meet = (a, b) => Object.keys(a).every((k) => !b[k] || (a[k].is ? a[k].is.some((v) => b[k].is.includes(v)) : Math.max(a[k].lo, b[k].lo) < Math.min(a[k].hi, b[k].hi) || (Math.max(a[k].lo, b[k].lo) === Math.min(a[k].hi, b[k].hi) && !a[k].loOpen && !b[k].loOpen && !a[k].hiOpen && !b[k].hiOpen)))

// Keys written twice in one object: JSON takes the last in silence.
function doubled(text) {
  const out = [], stack = []
  const re = /"((?:[^"\\]|\\.)*)"(\s*:)?|[{}[\]]/g
  let m
  while ((m = re.exec(text))) {
    if (m[0] === '{' || m[0] === '[') stack.push(new Set())
    else if (m[0] === '}' || m[0] === ']') stack.pop()
    else if (m[2] && stack.length) { const s = stack[stack.length - 1]; if (s.has(m[1])) out.push(m[1]); s.add(m[1]) }
  }
  return out
}

module.exports = { check, line, parent, interval, SHELF }
