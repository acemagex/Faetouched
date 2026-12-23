#!/usr/bin/env node
// Pillar checker: the pack's recipes against three rules from the design pillars
// (knowledge/vision/pack-vision.md, pillar 1, and CLAUDE.md's rule on recipe IDs).
//
//   node tools/pillar-check.js [--data <folder>] [--config <file.json>] [--out <report.md>] [--json <file.json>] [--top <n>]
//
// Checks:
//   tools     a survival tool or piece of armour that can be made today, and cannot be made by hand
//   building  a building block (decoration, furniture) that can be made today, and cannot be made by hand
//   ids       a recipe written by a pack script whose ID is not in the pack's namespace
//
// "By hand" is the recipe graph's reach (tools/recipe-graph.js, item 9) with every recipe type
// locked except the hand types the config lists: crafting, the furnaces, the stonecutter and so
// on. Raw sources and loot stay. A recipe type the config does not list counts as a machine, so
// a new mod's types fail until someone decides.
//
// An item that cannot be made at all today is not a failure here: it is listed apart
// ("unreachable"), since the graph cannot see trades, structure blocks or drops decided in code.
//
// Config and exceptions: tools/pillar-check.json (the format is described in its "//" key).
// Exit code: 0 when nothing fails, 1 when a check fails, 2 on a usage or config error, or when there
// is no verdict: too few recipes can run (what cannot be made cannot fail), or the export lacks a
// machine. The counts are still printed, and mean little.
//
//   --data <folder>   the project folder whose minecraft/local/ holds the game's export
//                     (default: this repository; a worktree has no export, so name the main folder)
'use strict'
const fs = require('node:fs')
const path = require('node:path')

const CHECKS = ['tools', 'building', 'ids']
const nsOf = (id) => (id.includes(':') ? id.slice(0, id.indexOf(':')) : 'minecraft')
const glob = (p) => new RegExp('^' + p.split('*').map((x) => x.replace(/[.+?^${}()|[\]\\]/g, '\\$&')).join('.*') + '$')
const countBy = (list, key) => {
  const m = new Map()
  for (const x of list) m.set(key(x), (m.get(key(x)) ?? 0) + 1)
  return [...m].sort((a, b) => b[1] - a[1] || (a[0] < b[0] ? -1 : 1))
}

/** Reads and checks a config; throws with every problem named. */
function readConfig(raw) {
  const problems = []
  const list = (v, name) => {
    if (v === undefined) return []
    if (!Array.isArray(v) || v.some((x) => typeof x !== 'string')) problems.push(`${name} must be a list of strings`)
    return Array.isArray(v) ? v : []
  }
  const cfg = {
    handTypes: list(raw.hand_types, 'hand_types'),
    tools: { tags: list(raw.tools?.tags, 'tools.tags'), items: list(raw.tools?.items, 'tools.items') },
    building: { tags: list(raw.building?.tags, 'building.tags'), namespaces: list(raw.building?.namespaces, 'building.namespaces'), items: list(raw.building?.items, 'building.items'), blocksOnly: raw.building?.blocks_only !== false },
    ids: { namespace: raw.ids?.namespace ?? 'faetouched', generatedPath: raw.ids?.generated_path ?? 'kjs/', serializers: list(raw.ids?.script_serializers ?? ['kubejs'], 'ids.script_serializers') },
    exceptions: [],
  }
  // Below this share of runnable recipes the graph is blind. A sound export runs about 99%.
  cfg.minRunnable = raw.min_runnable ?? 0.9
  if (!(cfg.minRunnable >= 0 && cfg.minRunnable <= 1)) problems.push('min_runnable must be a number from 0 to 1')
  if (!cfg.handTypes.length) problems.push('hand_types is empty: every item would need a machine')
  if (raw.exceptions !== undefined && !Array.isArray(raw.exceptions)) problems.push('exceptions must be a list')
  for (const [i, e] of (Array.isArray(raw.exceptions) ? raw.exceptions : []).entries()) {
    if (!e || typeof e.match !== 'string' || !e.match) problems.push(`exceptions[${i}] needs "match"`)
    else if (!CHECKS.includes(e.check)) problems.push(`exceptions[${i}] (${e.match}): "check" must be one of ${CHECKS.join(', ')}`)
    else if (typeof e.reason !== 'string' || !e.reason.trim()) problems.push(`exceptions[${i}] (${e.match}) needs a "reason"`)
    else cfg.exceptions.push({ match: e.match, check: e.check, reason: e.reason, test: glob(e.match), used: 0 })
  }
  if (problems.length) throw new Error('config: ' + problems.join('; '))
  return cfg
}

/**
 * Runs the three checks on a loaded pack (`loadPack()` of tools/recipe-graph.js, or anything with
 * the same graph, base, core, tags, items and blocks). Returns the data the report is written from.
 */
function check(pack, cfg) {
  const { graph: g, base, core } = pack
  const realRecipe = (r) => r.cost === 1
  const hand = new Set(cfg.handTypes)
  const allTypes = new Set(g.recipes.filter(realRecipe).map((r) => r.type))
  const machineTypes = [...allTypes].filter((t) => !hand.has(t)).sort()
  const unusedHandTypes = cfg.handTypes.filter((t) => !allTypes.has(t))
  const free = core.reach(g, { types: machineTypes })
  const excepted = (kind, id) => {
    const e = cfg.exceptions.find((x) => x.check === kind && x.test.test(id))
    if (e) e.used++
    return e
  }
  const warnings = [...(pack.warnings ?? [])]
  const real = g.recipes.map((r, i) => [r, i]).filter(([r]) => realRecipe(r))
  const running = real.filter(([, i]) => base.fired[i] >= 0).length
  const unsound = (pack.missingMachines ?? []).map((m) => `${m.machine} is not registered in this export, so nothing runs ${m.type} (${m.recipes} recipes)`)
  if (running < real.length * cfg.minRunnable) unsound.unshift(`only ${running} of ${real.length} recipes can run, so most items cannot be judged`)

  /** Why an item has no hand route: its recipes' machine types, and what its hand recipes lack. */
  const why = (n) => {
    const types = new Set()
    const lacks = new Set()
    for (const ri of g.producers[n]) {
      const r = g.recipes[ri]
      if (base.fired[ri] < 0) continue
      if (free.lockedRecipe[ri]) types.add(r.type)
      else for (const l of core.unsatisfied(g, free, r)) lacks.add(l)
    }
    return { types: [...types].sort(), lacks: [...lacks].sort() }
  }

  const itemCheck = (kind, ids) => {
    const res = { checked: 0, pass: 0, failures: [], excepted: [], unreachable: [] }
    for (const id of [...ids].sort()) {
      const n = g.index.get(`item:${id}`)
      if (n === undefined || !pack.items.has(id)) continue
      res.checked++
      if (base.depth[n] < 0) res.unreachable.push(id)
      else if (free.depth[n] >= 0) res.pass++
      else {
        const e = excepted(kind, id)
        if (e) res.excepted.push({ id, reason: e.reason })
        else res.failures.push({ id, ...why(n) })
      }
    }
    return res
  }
  const members = (kind, tags) => {
    const out = new Set()
    for (const t of tags) {
      const m = pack.tags[`tag:${t.replace(/^#/, '')}`]
      if (!m) warnings.push(`${kind}: tag ${t} is not in the export`)
      for (const id of m ?? []) out.add(id)
    }
    return out
  }

  const toolIds = members('tools', cfg.tools.tags)
  for (const id of cfg.tools.items) {
    if (!pack.items.has(id)) warnings.push(`tools: item ${id} is not registered`)
    toolIds.add(id)
  }
  const tools = itemCheck('tools', toolIds)

  const buildIds = members('building', cfg.building.tags)
  const buildNs = new Set(cfg.building.namespaces)
  const seenNs = new Set()
  for (const id of pack.items) {
    if (!buildNs.has(nsOf(id))) continue
    seenNs.add(nsOf(id))
    buildIds.add(id)
  }
  for (const ns of buildNs) if (!seenNs.has(ns)) warnings.push(`building: namespace ${ns} has no registered item`)
  if (cfg.building.blocksOnly) for (const id of [...buildIds]) if (!pack.blocks.has(id)) buildIds.delete(id)
  for (const id of cfg.building.items) {
    if (!pack.items.has(id)) warnings.push(`building: item ${id} is not registered`)
    buildIds.add(id)
  }
  // An item in both lists is a tool: it is checked once, there.
  for (const id of toolIds) buildIds.delete(id)
  const building = itemCheck('building', buildIds)

  // What stands in the way: slots of hand recipes that nothing hand-made fills, over both lists' failures.
  const failed = new Set([...tools.failures, ...building.failures].map((f) => f.id))
  const blockers = new Map()
  const count = (label, id) => {
    let b = blockers.get(label)
    if (!b) blockers.set(label, (b = { label, items: 0, example: id }))
    b.items++
  }
  for (const f of [...tools.failures, ...building.failures]) {
    for (const l of f.lacks) count(l, f.id)
    if (!f.lacks.length) for (const t of f.types) count(`only by ${t}`, f.id)
  }

  // Recipe IDs: a recipe a pack script wrote, outside the pack's namespace.
  const ids = { checked: 0, pack: 0, failures: [], excepted: [] }
  const scriptSerializers = new Set(cfg.ids.serializers)
  for (const r of g.recipes) {
    if (!realRecipe(r) || r.src.extras?.derived) continue
    ids.checked++
    if (r.ns === cfg.ids.namespace) {
      ids.pack++
      continue
    }
    const rest = r.id.slice(r.id.indexOf(':') + 1)
    const generated = cfg.ids.generatedPath && rest.startsWith(cfg.ids.generatedPath)
    const scripted = scriptSerializers.has(nsOf(String(r.src.serializer ?? '')))
    if (!generated && !scripted) continue
    const why = generated ? 'an ID KubeJS made up (no .id() in the script)' : `serializer ${r.src.serializer}, so a script wrote it`
    const e = excepted('ids', r.id)
    if (e) ids.excepted.push({ id: r.id, reason: e.reason })
    else ids.failures.push({ id: r.id, type: r.type, why })
  }

  const unusedExceptions = cfg.exceptions.filter((e) => !e.used).map((e) => ({ match: e.match, check: e.check }))
  const failures = tools.failures.length + building.failures.length + ids.failures.length
  return { tools, building, ids, machineTypes, handTypes: cfg.handTypes, unusedHandTypes, blockers: [...blockers.values()].sort((a, b) => b.items - a.items), failedItems: failed.size, unusedExceptions, warnings, unsound, failures, ok: failures === 0 && !unsound.length }
}

// --- Output ----------------------------------------------------------------------------------------

const table = (head, rows) => [`| ${head.join(' | ')} |`, `|${head.map(() => '---').join('|')}|`, ...rows.map((r) => `| ${r.join(' | ')} |`)].join('\n')
const code = (s) => '`' + s + '`'
const label = (l) => l.replace(/^tag:missing:/, 'unregistered ').replace(/^item:/, '')

function render(res, top = 25) {
  const L = []
  if (res.unsound.length) L.push(`**No verdict.** ${res.unsound.join('; ')}. Export again from a sound launch before reading the counts below.`, '')
  const verdict = (n) => (n ? `**FAIL** (${n})` : 'pass')
  L.push(table(['Check', 'Verdict', 'Checked', 'Pass', 'Fail', 'Excepted', 'Unreachable today'], [
    ['Survival tools and armour need no machine', verdict(res.tools.failures.length), res.tools.checked, res.tools.pass, res.tools.failures.length, res.tools.excepted.length, res.tools.unreachable.length],
    ['Building blocks have a machine-free route', verdict(res.building.failures.length), res.building.checked, res.building.pass, res.building.failures.length, res.building.excepted.length, res.building.unreachable.length],
    [`Pack recipes carry the pack's ID`, verdict(res.ids.failures.length), res.ids.checked, res.ids.pack, res.ids.failures.length, res.ids.excepted.length, '-'],
  ]), '')
  L.push(`Hand recipe types: ${res.handTypes.map(code).join(', ')}. Every other type counts as a machine (${res.machineTypes.length} types in this export): ${res.machineTypes.map(code).join(', ')}.`, '')
  if (res.unusedHandTypes.length) L.push(`Hand types with no recipe in the export: ${res.unusedHandTypes.map(code).join(', ')}.`, '')
  if (res.warnings.length) L.push('Warnings: ' + res.warnings.join('; ') + '.', '')

  const section = (title, r, noun) => {
    L.push(`## ${title}`, '')
    if (!r.failures.length) L.push(`No failures: all ${r.pass} ${noun} that can be made today can be made by hand.`, '')
    else {
      L.push(`${r.failures.length} ${noun} can be made today, and only with a machine. By namespace: ${countBy(r.failures, (f) => nsOf(f.id)).map(([n, c]) => `${n} ${c}`).join(', ')}.`, '')
      L.push(table(['Item', 'Made only by', 'Its hand recipes lack'], r.failures.slice(0, top).map((f) => [code(f.id), f.types.map(code).join(', ') || '-', f.lacks.slice(0, 3).map((l) => code(label(l))).join(', ') + (f.lacks.length > 3 ? `, +${f.lacks.length - 3}` : '') || '-'])), '')
      if (r.failures.length > top) L.push(`${r.failures.length - top} more; \`--json\` lists every one.`, '')
    }
    if (r.excepted.length) L.push(`Excepted (${r.excepted.length}): ${countBy(r.excepted, (e) => e.reason).map(([reason, c]) => `${c} for "${reason}"`).join('; ')}.`, '')
    if (r.unreachable.length) L.push(`Not judged, because nothing in the export makes them today (${r.unreachable.length}): by namespace ${countBy(r.unreachable, nsOf).slice(0, 12).map(([n, c]) => `${n} ${c}`).join(', ')}${countBy(r.unreachable, nsOf).length > 12 ? ', ...' : ''}.`, '')
  }
  section('Survival tools and armour', res.tools, 'tools and pieces of armour')
  section('Building blocks', res.building, 'building blocks')

  if (res.blockers.length) {
    L.push('## What stands in the way', '', `Over the ${res.failedItems} failing items: what their hand recipes ask for that nothing hand-made gives, or the one machine type that makes them. One fix here can clear many rows above.`, '')
    L.push(table(['Missing by hand', 'Failing items', 'For example'], res.blockers.slice(0, top).map((b) => [code(label(b.label)), b.items, code(b.example)])), '')
    if (res.blockers.length > top) L.push(`${res.blockers.length - top} more in \`--json\`.`, '')
  }

  L.push('## Recipe IDs', '')
  if (!res.ids.failures.length) L.push(`No failures: ${res.ids.pack} recipes carry the pack's namespace, and no other recipe was written by a pack script.`, '')
  else L.push(table(['Recipe', 'Type', 'Why it counts as a pack recipe'], res.ids.failures.slice(0, top).map((f) => [code(f.id), code(f.type), f.why])), '', ...(res.ids.failures.length > top ? [`${res.ids.failures.length - top} more in \`--json\`.`, ''] : []))
  if (res.ids.excepted.length) L.push(`Excepted (${res.ids.excepted.length}): ${res.ids.excepted.slice(0, top).map((e) => code(e.id)).join(', ')}.`, '')

  if (res.unusedExceptions.length) L.push('## Exceptions that matched nothing', '', 'Remove these, or check their spelling: ' + res.unusedExceptions.map((e) => `${code(e.match)} (${e.check})`).join(', ') + '.', '')
  return L.join('\n')
}

function summary(res) {
  const line = (name, r, pass) => `${r.failures.length ? 'FAIL' : 'ok  '} ${name}: ${r.failures.length} fail, ${pass} pass, ${r.excepted.length} excepted${r.unreachable ? `, ${r.unreachable.length} unreachable today` : ''}`
  return [...res.unsound.map((u) => 'NO VERDICT: ' + u), line('tools   ', res.tools, res.tools.pass), line('building', res.building, res.building.pass), line('ids     ', res.ids, res.ids.pack), ...res.unusedExceptions.map((e) => `note: exception ${e.match} (${e.check}) matched nothing`), ...res.warnings.filter((w) => !res.unsound.includes(w)).map((w) => 'warning: ' + w)].join('\n')
}

// --- Command line ------------------------------------------------------------------------------------

async function main() {
  const args = { _: [] }
  const argv = process.argv.slice(2)
  for (let i = 0; i < argv.length; i++) {
    if (!argv[i].startsWith('--')) args._.push(argv[i])
    else args[argv[i].slice(2)] = argv[++i]
  }
  if (args._.length || args.help !== undefined) {
    console.error('usage: node tools/pillar-check.js [--data <folder>] [--config <file.json>] [--out <report.md>] [--json <file.json>] [--top <n>]\nSee the top of this file.')
    process.exit(2)
  }
  let cfg
  try {
    cfg = readConfig(JSON.parse(fs.readFileSync(args.config ?? path.join(__dirname, 'pillar-check.json'), 'utf8')))
  } catch (e) {
    console.error(e.message)
    process.exit(2)
  }
  const pack = await require('./recipe-graph.js').loadPack({ data: args.data })
  const res = check(pack, cfg)
  if (args.out) fs.writeFileSync(args.out, `Export of ${pack.exportedAt ?? 'unknown date'}.\n\n` + render(res, Number(args.top ?? 25)) + '\n')
  if (args.json) fs.writeFileSync(args.json, JSON.stringify({ exportedAt: pack.exportedAt, ...res }, null, 1))
  console.log(summary(res))
  if (args.out || args.json) console.log(`wrote ${[args.out, args.json].filter(Boolean).join(', ')}`)
  process.exitCode = res.unsound.length ? 2 : res.ok ? 0 : 1
}

module.exports = { readConfig, check, render, summary }

if (require.main === module) main().catch((e) => { console.error(e.message); process.exit(2) })
