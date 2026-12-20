#!/usr/bin/env node
'use strict'
// How still is a player in the Leshy's hand, seated in it or pulled to it? A sum on paper, with the game's own rules read in its
// code (2026-12-17), no game run.   node prototypes/state-tree/hold.js
//
// Pulled (Saint's Dragons): each tick the server sends the player the way from where it last knew them to the hand, as their
// motion. Their own computer moves them by it (what the game then slows or lets fall is replaced the next tick, so it is left
// out). Where they then are reaches the server later. share: how much of the way is sent; 1 is theirs. Left out, and all to the
// bad: ticks in which no word comes, the player's own walking against it, walls.
// Seated (B-224): the server puts the seat in the hand; the player's own computer sets them on the seat it last heard of.
// The creature itself is drawn by the game's easing: each tick a third of what is left to the place last heard of.

// the hand: up 3 blocks in 10 ticks, then carried at a walk
const hand = (t) => [Math.max(0, t - 10) * 0.0453, 3 * Math.min(1, Math.max(0, t) / 10)]
const far = (a, b) => Math.hypot(a[0] - b[0], a[1] - b[1])

// late: ticks from the server's sending to its knowing the outcome (0 cannot be; 1 is a game of one's own at its best)
function pulled(late, share, ticks = 80) {
  const at = [[0, 0]], off = []
  let v = [0, 0]
  for (let t = 1; t <= ticks; t++) {
    const known = at[Math.max(0, at.length - 1 - late)], h = hand(t)
    v = [(h[0] - known[0]) * share, (h[1] - known[1]) * share]
    const p = at[at.length - 1]
    at.push([p[0] + v[0], p[1] + v[1]])
    off.push(far(at[at.length - 1], h))
  }
  return off
}
function seated(late, ticks = 80) {
  const off = []
  let body = 0
  for (let t = 1; t <= ticks; t++) {
    const heard = hand(t - late)
    body += (heard[0] - body) / 3 // the creature as it is drawn; its hand rises with the clip, which began as late as the seat
    off.push(Math.abs(heard[0] - body))
  }
  return off
}
// how far a creature is drawn behind where the server has it, at a steady pace. every: ticks between two sendings
function behind(pace, every, late = 1) {
  let x = 0, goal = 0, steps = 0, worst = 0, sum = 0, n = 0
  for (let t = 1; t <= 400; t++) {
    if (t % every === 0) { goal = pace * Math.max(0, t - late); steps = 3 }
    if (steps > 0) { x += (goal - x) / steps; steps-- }
    if (t > 200) { const b = pace * t - x; worst = Math.max(worst, b); sum += b; n++ }
  }
  return [sum / n, worst]
}

module.exports = { pulled, seated, behind }

if (require.main === module) {
  const most = (a) => Math.max(...a).toFixed(2).padStart(9), end = (a) => Math.max(...a.slice(-20)).toFixed(2).padStart(9)
  console.log('blocks from the hand as drawn          in the lift   in the carry, its last second')
  for (const late of [1, 2, 3]) {
    const s = seated(late)
    console.log(`  seated, ${late} late                    ${most(s.slice(0, 10))}     ${end(s)}`)
    for (const share of [1, 0.5, 0.3]) { const p = pulled(late, share); console.log(`  pulled, ${late} late, ${String(share).padEnd(3)} of the way   ${most(p.slice(0, 10))}     ${end(p)}`) }
  }
  console.log('\nblocks a creature is drawn behind its place on the server, one tick of delay: on average, at most')
  for (const [name, pace] of [['carry', 0.0453], ['jog', 0.1576], ['sprint', 0.3502]]) for (const every of [1, 3]) console.log(`  ${name.padEnd(7)} sent every ${every}: ${behind(pace, every).map((x) => x.toFixed(2)).join(', ')}`)
}
