// cpu-gate: asks the author before a long, CPU-heavy run and tells them when it ends (the author's call, 2026-11-21:
// "It needs to be something I click start on, so that it waits til I'm not doing something").
//
// - A full run opens tools/ask-start.ps1: a window that stays on top until the author picks Start now (all workers),
//   Start light (a few workers; the machine stays usable) or Not now (nothing runs). It waits as long as it takes,
//   scheduled runs included; there is no environment switch to skip it.
// - If phone-notify's away mode is on (/away), it also pushes to the author's phone that the window is waiting, and
//   pushes again when the run ends. It reads phone-notify's own files (its data folder: away.json, ntfy.json,
//   status.json for the server); if they're missing or a later version moves them, the push is skipped and the window
//   still works. The topic is never printed.
// - When the run ends, a Windows toast (tools/notify.ps1) says so, with the time it took.
//
// Usage from a Node script:
//   const gate = require('../../tools/cpu-gate.js')
//   const choice = await gate.ask({ title, what, requester, items, secsPerItem, fullWorkers, lightWorkers })
//   if (!choice) { ...not started... }            // { workers, mode: 'full' | 'light' } otherwise
//   ...run with choice.workers...
//   await gate.done({ title, message, startedAt })
// Tests pass `deps` ({ showWindow, readAway, push, toast, now }) to avoid windows, files and the network.
'use strict'
const fs = require('fs')
const os = require('os')
const path = require('path')
const { spawnSync, spawn } = require('child_process')

const TOOLS = __dirname
// Measured (2026-11-21, the gas stub control): one stub run takes about 46 s, and runs in parallel stop scaling at about
// 9 at once on this 16-core machine (498 mutants took 60 min at 6 workers; 533 took 45 min at 12, 2727 s). So the
// estimate counts at most 9 runs in flight, whatever the worker count.
const EFFECTIVE_CAP = 9
const DATA_DIR = path.join(os.homedir(), '.claude', 'plugins', 'data', 'phone-notify-acemagex-mods')

function estimateSeconds(items, secsPerItem, workers) {
  return Math.ceil(items * secsPerItem / Math.max(1, Math.min(workers, EFFECTIVE_CAP)))
}
function minutesText(secs) {
  const m = Math.round(secs / 60)
  if (m < 60) return 'about ' + Math.max(1, m) + ' minute' + (m === 1 ? '' : 's')
  const h = Math.floor(m / 60), r = m % 60
  return 'about ' + h + ' hour' + (h === 1 ? '' : 's') + (r ? ' ' + r + ' minutes' : '')
}
function clockText(date) {
  let h = date.getHours(); const m = date.getMinutes(), ampm = h < 12 ? 'AM' : 'PM'
  h = h % 12 || 12
  return h + ':' + String(m).padStart(2, '0') + ' ' + ampm
}

function buildMessage(o, now) {
  const fullSecs = estimateSeconds(o.items, o.secsPerItem, o.fullWorkers)
  const lightSecs = estimateSeconds(o.items, o.secsPerItem, o.lightWorkers)
  const fullEnd = clockText(new Date(now + fullSecs * 1000)), lightEnd = clockText(new Date(now + lightSecs * 1000))
  return {
    fullSecs, lightSecs,
    window: o.what + (o.requester ? ' (requested by ' + o.requester + ')' : '') + '.\n\n' +
      'Start now: ' + o.fullWorkers + ' workers, ' + minutesText(fullSecs) + '. Your CPU will be close to fully busy until about ' + fullEnd + '.\n' +
      'Start light: ' + o.lightWorkers + ' workers, ' + minutesText(lightSecs) + ' (until about ' + lightEnd + '). The machine stays usable.\n' +
      'Not now: nothing runs; the session waits and tells you.',
    phone: o.title + ' is waiting at the PC: its start window is open (' + minutesText(fullSecs) + ' at full speed). Nothing runs until you click.'
  }
}

// --- Real dependencies ---
function showWindow(title, message) {
  const r = spawnSync('powershell', ['-NoProfile', '-ExecutionPolicy', 'Bypass', '-File', path.join(TOOLS, 'ask-start.ps1'),
    '-Title', title, '-Message', message], { encoding: 'utf8', windowsHide: false })
  if (r.error) return { code: 3, why: String(r.error.message || r.error) }
  return { code: r.status == null ? 3 : r.status, why: (r.stdout || '').trim() }
}
function readAway() {
  try {
    const away = JSON.parse(fs.readFileSync(path.join(DATA_DIR, 'away.json'), 'utf8'))
    if (!away || away.on !== true) return { on: false }
    const topic = JSON.parse(fs.readFileSync(path.join(DATA_DIR, 'ntfy.json'), 'utf8')).topic
    let server = 'https://ntfy.sh'
    try { const s = JSON.parse(fs.readFileSync(path.join(DATA_DIR, 'status.json'), 'utf8')).server; if (/^https?:\/\//.test(s)) server = s } catch (e) { /* the default */ }
    if (typeof topic !== 'string' || !/^[A-Za-z0-9_-]{8,64}$/.test(topic)) return { on: true, why: 'no valid ntfy topic' }
    return { on: true, topic, server }
  } catch (e) {
    return { on: false, why: 'away flag unreadable (' + e.code + ')' }
  }
}
async function push(away, text, priority) {
  if (!away.on || !away.topic) return { sent: false, why: away.why || 'away mode off' }
  const ctl = new AbortController(), t = setTimeout(() => ctl.abort(), 20000)
  try {
    const r = await fetch(away.server, { method: 'POST', headers: { 'Content-Type': 'application/json' }, signal: ctl.signal,
      body: JSON.stringify({ topic: away.topic, title: 'Faetouched', message: text, priority: priority || 3 }) })
    return r.ok ? { sent: true } : { sent: false, why: 'HTTP ' + r.status }
  } catch (e) {
    return { sent: false, why: String(e.name === 'AbortError' ? 'no answer in 20 s' : e.message) }
  } finally {
    clearTimeout(t)
  }
}
function toast(title, message) {
  try {
    const p = spawn('powershell', ['-NoProfile', '-ExecutionPolicy', 'Bypass', '-File', path.join(TOOLS, 'notify.ps1'),
      '-Title', title, '-Message', message], { detached: true, stdio: 'ignore', windowsHide: true })
    p.on('error', () => {}) // a missing PowerShell arrives as an event, which the try can't catch
    p.unref()
    return true
  } catch (e) { return false }
}
const REAL = { showWindow, readAway, push, toast, now: () => Date.now() }

// Asks before a heavy run. Returns { workers, mode } or null (Not now, or the window couldn't be shown: never runs
// unasked). Logs one line per step for the caller's output.
async function ask(o, deps) {
  const d = Object.assign({}, REAL, deps || {})
  const log = o.log || (s => console.log('cpu-gate: ' + s))
  const msg = buildMessage(o, d.now())
  const away = d.readAway()
  if (away.on) {
    const p = await d.push(away, msg.phone, 4)
    log(p.sent ? 'away mode is on: pushed to the phone that the start window is waiting' : 'away mode is on, but the phone push failed (' + p.why + ')')
  }
  log('waiting for the author to click in the start window (' + minutesText(msg.fullSecs) + ' at ' + o.fullWorkers + ' workers)')
  const r = d.showWindow(o.title, msg.window)
  // A start counts only if the window says a mouse click made it (2026-11-22: the first window answered "start now"
  // with no click the author saw, most likely a keystroke on a focused button, and a 45-minute run began).
  if ((r.code === 0 || r.code === 2) && !/a mouse click/.test(r.why || '')) {
    log('the start window answered ' + (r.code === 0 ? 'Start now' : 'Start light') + ' without reporting a mouse click (' + (r.why || 'no output') + '): nothing runs')
    return null
  }
  if (r.code === 0) { log('the author chose Start now: ' + o.fullWorkers + ' workers'); return { workers: o.fullWorkers, mode: 'full', estimateSecs: msg.fullSecs } }
  if (r.code === 2) { log('the author chose Start light: ' + o.lightWorkers + ' workers'); return { workers: o.lightWorkers, mode: 'light', estimateSecs: msg.lightSecs } }
  if (r.code === 1) { log('the author chose Not now: nothing runs'); return null }
  log('the start window could not be shown (' + r.why + '): nothing runs')
  return null
}

// Tells the author the run is over: a toast, and a phone push while away mode is on.
async function done(o, deps) {
  const d = Object.assign({}, REAL, deps || {})
  const took = o.startedAt ? ' (took ' + minutesText((d.now() - o.startedAt) / 1000).replace('about ', '') + ')' : ''
  d.toast(o.title + ': finished', o.message + took)
  const away = d.readAway()
  if (away.on) await d.push(away, o.title + ' finished' + took + ': ' + o.message + ' The CPU is free.', 3)
}

module.exports = { ask, done, buildMessage, estimateSeconds, minutesText, clockText, readAway, EFFECTIVE_CAP }

// Self-test: node tools/cpu-gate.js --test (no window, no files, no network).
if (require.main === module && process.argv[2] === '--test') {
  (async () => {
    let fails = 0
    const check = (name, ok, got) => { console.log((ok ? 'PASS ' : 'FAIL ') + name + (ok ? '' : ' -- got ' + JSON.stringify(got))); if (!ok) fails++ }
    const base = { title: 'Gas control', what: 'Test run', items: 533, secsPerItem: 46, fullWorkers: 14, lightWorkers: 4, log: () => {} }
    const t0 = new Date(2026, 10, 21, 22, 0, 0).getTime()
    const m = buildMessage(base, t0)
    check('14 workers estimate is capped at 9 in flight (about 45 min)', m.fullSecs === Math.ceil(533 * 46 / 9), m.fullSecs)
    check('4 workers estimate (about 1 h 42 min)', m.lightSecs === Math.ceil(533 * 46 / 4), m.lightSecs)
    check('window text names both times and Not now', /until about 10:45 PM/.test(m.window) && /until about 11:42 PM/.test(m.window) && /Not now/.test(m.window), m.window)
    const pushes = [], toasts = []
    const fake = (code, awayOn) => ({ now: () => t0, showWindow: () => ({ code, why: code === 1 ? 'ask-start: not now' : 'ask-start: start (a mouse click after 3 s)' }), readAway: () => awayOn ? { on: true, topic: 'x'.repeat(20), server: 'https://ntfy.sh' } : { on: false },
      push: async (a, text, pr) => { pushes.push({ text, pr }); return { sent: true } }, toast: (t, msg) => { toasts.push(t + ' | ' + msg); return true } })
    check('Start now gives the full workers', JSON.stringify(await ask(base, fake(0, false))) === JSON.stringify({ workers: 14, mode: 'full', estimateSecs: m.fullSecs }), null)
    check('Start light gives the light workers', (await ask(base, fake(2, false))).workers === 4, null)
    check('Not now gives null', (await ask(base, fake(1, false))) === null, null)
    check('a window that fails gives null (never runs unasked)', (await ask(base, fake(3, false))) === null, null)
    const noMouse = Object.assign(fake(0, false), { showWindow: () => ({ code: 0, why: 'ask-start: start now' }) })
    check('Start now without a reported mouse click gives null (the 2026-11-22 keystroke start)', (await ask(base, noMouse)) === null, null)
    check('away off: no phone push', pushes.length === 0, pushes)
    await ask(base, fake(0, true))
    check('away on: one push before the window, priority 4, no topic in the text', pushes.length === 1 && pushes[0].pr === 4 && !/xxxxxxxx/.test(pushes[0].text), pushes)
    await done({ title: 'Gas control', message: 'all 533 caught.', startedAt: t0 - 45 * 60000 }, fake(0, true))
    check('done: a toast with the time taken, and a push while away', toasts.length === 1 && /took 45 minutes/.test(toasts[0]) && pushes.length === 2 && /CPU is free/.test(pushes[1].text), { toasts, pushes })
    const real = readAway()
    check('the real away flag reads without throwing, and never returns the topic in a reason', typeof real.on === 'boolean' && !(real.why && /[A-Za-z0-9_-]{30,}/.test(real.why)), { on: real.on, why: real.why })
    console.log((fails ? fails + ' failed' : 'all passed'))
    process.exit(fails ? 1 : 0)
  })()
}
