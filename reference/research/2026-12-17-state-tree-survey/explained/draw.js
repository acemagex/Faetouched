#!/usr/bin/env node
'use strict'
// Draws the pictures of explained.md, as SVG files beside this one.   node draw.js
// Made 360 wide, for a phone. Everything is in the text's own colour but for the one thing the picture is about (class "hot").
const fs = require('fs')
const path = require('path')
const { seated, pulled } = require('../../../../prototypes/state-tree/hold.js')

const T = (x, y, s, o = '') => `<text x="${x}" y="${y}" ${o}>${s}</text>`
const MID = 'text-anchor="middle"', END = 'text-anchor="end"', HOT = 'class="hot" fill="#2F7D57"'
const line = (pts, o = '') => `<polyline points="${pts.map((p) => p.map((v) => Math.round(v * 10) / 10).join(',')).join(' ')}" fill="none" stroke="currentColor" stroke-width="1.6" ${o}/>`
const hot = (pts, o = '') => `<polyline class="hotline" points="${pts.map((p) => p.map((v) => Math.round(v * 10) / 10).join(',')).join(' ')}" fill="none" stroke="#2F7D57" stroke-width="3" ${o}/>`
const box = (x, y, w, h, o = '') => `<rect x="${x}" y="${y}" width="${w}" height="${h}" fill="none" stroke="currentColor" stroke-width="1.6" ${o}/>`
const full = (x, y, w, h, o = 'fill="currentColor" fill-opacity="0.16"') => `<rect x="${x}" y="${y}" width="${w}" height="${h}" ${o}/>`
const hotbox = (x, y, w, h) => `<rect class="hotbox" x="${x}" y="${y}" width="${w}" height="${h}" fill="#2F7D57" fill-opacity="0.18" stroke="#2F7D57" stroke-width="2.4"/>`
const DASH = 'stroke-dasharray="5 4"', ARROW = 'marker-end="url(#a-NAME)"', HOTARROW = 'marker-end="url(#h-NAME)"'

const all = {}
const pic = (name, h, says, parts) => {
  const defs = `<defs><marker id="a-${name}" viewBox="0 0 10 10" refX="8" refY="5" markerWidth="7" markerHeight="7" orient="auto-start-reverse"><path d="M0 0L10 5L0 10z" fill="currentColor"/></marker><marker id="h-${name}" viewBox="0 0 10 10" refX="7" refY="5" markerWidth="5" markerHeight="5" orient="auto-start-reverse"><path class="hot" d="M0 0L10 5L0 10z" fill="#2F7D57"/></marker></defs>`
  all[name] = `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 360 ${h}" color="#17211B" font-family="sans-serif" font-size="13" fill="currentColor" role="img" aria-label="${says}"><rect class="paper" width="360" height="${h}" fill="#ffffff"/>${defs}${parts.join('').split('-NAME)').join(`-${name})`)}</svg>\n`
}

pic('nested', 190, 'Sprint lies inside hunt; both are active', [
  box(12, 12, 336, 166, 'rx="10"'), T(26, 36, 'HUNT: go after the player', 'font-weight="700"'), T(26, 54, 'active, and its work goes on'),
  box(26, 74, 92, 60, `rx="8" ${DASH}`), T(72, 108, 'walk', MID), box(134, 74, 92, 60, `rx="8" ${DASH}`), T(180, 108, 'jog', MID),
  hotbox(242, 74, 92, 60), T(288, 102, 'SPRINT', `${MID} font-weight="700"`), T(288, 120, 'active', MID), T(26, 162, 'Leaving hunt leaves all three.')])

pic('tree-or-state', 300, 'A tree asks from the top each time, a state machine only its own doors', [
  T(12, 22, 'A behaviour tree', 'font-weight="700"'),
  ...['In danger? Flee', 'Can I hit? Attack', 'Food near? Eat', 'Else: stroll'].map((s, i) => box(60, 34 + i * 26, 170, 22, 'rx="4"') + T(70, 50 + i * 26, s)),
  hot([[232, 123], [268, 123], [268, 44], [236, 44]], HOTARROW), T(276, 80, 'and again,'), T(276, 96, 'from the top'),
  T(12, 172, 'A machine of states', 'font-weight="700"'),
  hotbox(24, 196, 96, 60), T(72, 230, 'SPRINT', `${MID} font-weight="700"`), line([[122, 208], [206, 194]], ARROW), T(212, 198, 'near: gore'), line([[122, 226], [206, 226]], ARROW), T(212, 230, 'too steep: jog'), line([[122, 244], [206, 258]], ARROW), T(212, 262, 'gone: calm'),
  T(12, 288, 'Only the doors of this one state are asked.')])

pic('door', 236, 'Facts come through one gate and are written down', [
  box(12, 40, 92, 64, 'rx="8"'), T(58, 68, 'the world', MID), T(58, 86, 'and chance', MID), line([[106, 72], [142, 72]], ARROW),
  hotbox(148, 32, 60, 80), T(178, 68, 'one', MID), T(178, 84, 'gate', MID), line([[210, 72], [246, 72]], ARROW), box(252, 40, 96, 64, 'rx="8"'), T(300, 68, 'the mind', MID), T(300, 86, 'of the Leshy', MID),
  line([[178, 114], [178, 150]], ARROW), box(106, 156, 144, 44, 'rx="4"'), T(178, 175, 'notes: gap 4.6,', MID), T(178, 191, 'off 2, steep no', MID),
  line([[252, 178], [300, 178], [300, 110]], `${DASH} ${ARROW}`), T(306, 150, 'played'), T(306, 166, 'again'), T(12, 226, 'Same notes in, same fight out.')])

{
  const c = 24, x0 = 24, y0 = 18, way = [[0, 7], [1, 6], [2, 6], [3, 5], [4, 5], [5, 4], [6, 4], [7, 3], [8, 3], [9, 2], [10, 2], [11, 1], [12, 1]].map(([x, y]) => [x0 + x * c + 12, y0 + y * c + 12])
  const g = []
  for (let i = 0; i <= 13; i++) g.push(line([[x0 + i * c, y0], [x0 + i * c, y0 + 8 * c]], 'stroke-opacity="0.2" stroke-width="1"'))
  for (let i = 0; i <= 8; i++) g.push(line([[x0, y0 + i * c], [x0 + 13 * c, y0 + i * c]], 'stroke-opacity="0.2" stroke-width="1"'))
  pic('eight-ways', 252, 'A staircase of eighth turns, and one straight line', [...g, line(way, DASH), hot([way[0], way[12]], HOTARROW), T(30, 232, 'dashed: the game\'s way, a turn at nearly'), T(30, 246, 'every block. Green: the same way, pulled')])
}
all['eight-ways'] = all['eight-ways'].split('pulled</text>').join('pulled straight</text>').split('font-size="13"').join('font-size="12.5"')

{
  const at = (a, r, cx, cy) => [cx + r * Math.cos(a), cy + r * Math.sin(a)], arc = []
  for (let a = Math.PI / 2; a >= 0; a -= 0.1) arc.push(at(a, 62, 138, 108))
  pic('turning', 232, 'The route has a corner, the body takes it in a bend', [
    line([[20, 170], [200, 170], [200, 20]], DASH), hot([[20, 170], [138, 170], ...arc, [200, 108], [200, 30]], HOTARROW), full(96, 158, 34, 24), T(60, 204, 'the body', MID), line([[84, 198], [104, 184]]),
    `<circle cx="200" cy="112" r="5" class="hot" fill="#2F7D57"/>`, T(214, 108, 'the point it'), T(214, 124, 'aims at, always'), T(214, 140, 'a little ahead'), T(214, 44, 'dashed: the route'), T(12, 224, 'It slows until its circle meets the point.')])
}

{
  const s = 26, ground = [], steps = [0, 0, 1, 2, 3, 3, 4, 5, 5]
  steps.forEach((h, i) => ground.push([20 + i * s * 1.35, 190 - h * 18], [20 + (i + 1) * s * 1.35, 190 - h * 18]))
  const top = (i) => [20 + i * s * 1.35, 190 - steps[i] * 18]
  pic('slope', 236, 'The box rides up the steps while the line stays straight', [
    `<polygon points="${[...ground, [336, 210], [20, 210]].map((p) => p.join(',')).join(' ')}" fill="currentColor" fill-opacity="0.14"/>`, line(ground),
    box(36, 190 - 78, 50, 78, DASH), hotbox(top(3)[0] - 4, top(4)[1] - 78, 50, 78), box(top(6)[0] + 22, top(7)[1] - 78, 50, 78, DASH),
    hot([[61, 151], [330, 40]], HOTARROW), T(12, 228, 'Floor under the whole body: up or down one at most.')])
}

pic('corner', 226, 'Turning early catches on the corner', [
  T(12, 20, 'turns early', 'font-weight="700"'), full(90, 40, 74, 70), box(90, 40, 74, 70), line([[34, 172], [34, 92], [78, 44]], `${DASH} ${ARROW}`), box(36, 64, 44, 44, 'transform="rotate(38 58 86)"'), T(60, 196, 'it catches here', MID), line([[66, 184], [86, 108]]),
  T(192, 20, 'turns late', 'font-weight="700"'), full(270, 50, 74, 60), box(270, 50, 74, 60), hot([[222, 172], [222, 26], [346, 26]], HOTARROW), hotbox(200, 66, 44, 44), T(270, 196, 'first past, then round', MID), T(12, 220, 'Seen from above.')])

pic('ledge', 272, 'Five feelers find the ledge', [
  full(230, 96, 118, 134), box(230, 96, 118, 134), line([[12, 230], [230, 230]]), box(60, 140, 56, 90, 'rx="4"'), T(88, 190, 'Leshy', MID),
  ...[[118, 212, 222, 212, 1], [88, 136, 88, 40, 2], [118, 76, 222, 76, 3], [272, 62, 272, 90, 4], [262, 84, 236, 84, 5]].map(([a, b, c, d]) => hot([[a, b], [c, d]], `stroke-width="2.2" ${HOTARROW}`)),
  ...[[168, 204, 1], [74, 90, 2], [168, 68, 3], [282, 78, 4], [248, 74, 5]].map(([x, y, n]) => T(x, y, n, `${MID} font-weight="700"`)),
  T(12, 20, '1 something ahead   2 room above'), T(12, 250, '3 the first opening   4 how high'), T(12, 266, '5 where its front edge is')])

{
  const rock = (x, y) => Math.hypot((x - 250) / 70, (y - 190) / 95) < 1, out = []
  const cut = (x, y, s) => { let a = 0, n = 0; for (let i = 0; i <= 8; i++) for (let j = 0; j <= 8; j++) { n++; if (rock(x + i * s / 8, y + j * s / 8)) a++ } if (a === n) out.push(full(x, y, s, s, 'fill="currentColor" fill-opacity="0.35"')); else if (a === 0 || s <= 12) out.push(a ? full(x, y, s, s) + box(x, y, s, s, 'stroke-opacity="0.5" stroke-width="1"') : box(x, y, s, s, 'stroke-opacity="0.5" stroke-width="1"')); else for (const [i, j] of [[0, 0], [1, 0], [0, 1], [1, 1]]) cut(x + i * s / 2, y + j * s / 2, s / 2) }
  cut(12, 10, 168); cut(180, 10, 168)
  pic('cubes', 206, 'Empty air stays in large squares, near the rock they are small', [...out, hot([[30, 150], [96, 94], [222, 52], [330, 40]], HOTARROW), T(12, 198, 'Seen from the side. Few hops through open air.')])
}

{
  const q = (a, b, c, t) => [0, 1].map((k) => (1 - t) ** 2 * a[k] + 2 * t * (1 - t) * b[k] + t * t * c[k]), A = [24, 34], B = [176, 160], C = [336, 60], pts = []
  for (let t = 0; t <= 0.5; t += 0.05) pts.push(q(A, [70, 170], B, t * 2))
  for (let t = 0.05; t <= 0.5; t += 0.05) pts.push(q(B, [270, 158], C, t * 2))
  pic('swoop', 226, 'A whole curve: dive, strike, climb', [line([[12, 196], [348, 196]]), hot(pts, HOTARROW), ...[0, 4, 8, 12, 16, 19].map((i) => box(pts[i][0] - 15, pts[i][1] - 10, 30, 20, `${DASH} stroke-opacity="0.7"`)), box(186, 170, 10, 26), T(204, 190, 'you'), T(66, 66, 'down'), T(150, 146, 'strike'), T(262, 60, 'up'), T(12, 218, 'Dashed: its body, tried along the whole curve.')])
}

{
  const s = seated(2).slice(0, 18), p = pulled(2, 1).slice(0, 18), X = (i) => 44 + i * 17, Y = (v) => 178 - v * 24
  pic('hold', 236, 'Seated stays at nought, pulled swings wider and wider', [
    ...[0, 2, 4, 6].map((v) => line([[44, Y(v)], [342, Y(v)]], 'stroke-opacity="0.2" stroke-width="1"') + T(36, Y(v) + 4, v, END)), line(p.map((v, i) => [X(i), Y(v)]), 'stroke-width="2"'), hot(s.map((v, i) => [X(i), Y(v)])),
    T(44, 22, 'blocks from the hand, two ticks of delay'), T(X(13) - 8, Y(4.6), 'pulled', END), T(X(3), Y(0) + 17, 'seated', HOT), T(342, 212, 'under a second', END), line([[44, 200], [342, 200]], 'stroke-width="1"'), T(44, 212, 'it lifts you'), T(12, 232, 'Worked out on paper with the game\'s own rules.')])
}

pic('behind', 206, 'The drawn body is one block behind the box', [
  line([[12, 164], [348, 164]]), box(70, 92, 110, 72, `rx="14" ${DASH}`), T(70, 80, 'what you see'), hotbox(124, 84, 120, 80), T(186, 122, 'where it', MID), T(186, 138, 'really is', MID), line([[262, 124], [330, 124]], ARROW), T(296, 114, 'sprint', MID),
  line([[70, 176], [124, 176]], 'marker-start="url(#a-NAME)" marker-end="url(#a-NAME)"'), T(97, 194, 'about a block', MID), T(12, 24, 'A blow lands before it is seen to touch,'), T(12, 42, 'unless your computer plays the same plan.')])

if (require.main === module) { for (const [n, s] of Object.entries(all)) fs.writeFileSync(path.join(__dirname, n + '.svg'), s); console.log(Object.keys(all).length + ' pictures') }
module.exports = { all }
