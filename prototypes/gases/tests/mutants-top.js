// Ceiling and split mutants (builder-topsplit, 2026-11-20, B-034 spec-top-split): the ceiling fixed at 192 again, 'top' ignored
// (no ceiling), steam's table entry back at 192, the Nether override dropped from the table or ignored by gasCeiling, the cache
// shared by every dimension or missing, the getMaxBuildHeight() guard dropped, a bad ceiling kept silently or a numeric string
// taken; the split dropped (whole moves), its halves swapped in size, the straight half dropped (mass lost), the split applied
// to 1-layer cells (they never drift), and the rest written past the room ahead. Shared by control.js and control-par.js.
// Each `from` must match its script exactly once (the control stops on any other count): the server script, or the startup
// script for `file: 'startup'`. Mutations are applied with split/join, so a `$` in `to` is plain text.
module.exports = function (src, usrc, NL) {
  const m = []
  const add = (name, why, from, to, expect, file) => m.push(file ? { name, file, why, from, to, expect } : { name, why, from, to, expect })
  const T = {
    table: 'ceiling table:',
    top: "ceiling: a rising gas dissipates at the world's top",
    height: "ceiling: the top follows the world's height",
    nether: 'ceiling: the Nether keeps its override',
    cached: "ceiling: 'top' is read once per gas and dimension",
    warn: 'ceiling loader: a bad ceiling (a string',
    badTop: "ceiling loader: a bad ceiling takes the world's top",
    guard: 'ceiling guard:',
    open: 'ceiling: open sky to the top',
    rising: 'drift: rising gases (steam, hydrogen) under open air',
    one: 'drift override: a gas with drift 1 always drifts',
    partial: 'drift: with partial room straight ahead',
    full: 'drift split: a full cell (8)',
    seven: 'drift split: 7 layers',
    every: 'drift split: every size',
    single: "drift split: a 1-layer cell can't split",
    cone: 'drift cone: a tall release spreads wider',
    thin: 'drift cone thinning'
  }
  const TOP_CALL = '  try { top = Number(level.getMaxBuildHeight()) - 1 } catch (err) { why = String(err) }'
  const CACHE = '  var c = g.ceilingCache[dim]' + NL + '  if (c === undefined) {' + NL + '    c = g.ceilings[dim] !== undefined ? g.ceilings[dim] : g.ceiling' + NL + '    if (c === GAS_CEILING_TOP) c = gasWorldTop(level, dim)' + NL + '    g.ceilingCache[dim] = c'
  const SHARE = 'function gasDriftShare(L) { return Math.max(1, Math.floor(L / 2)) }'

  // --- The ceiling ---
  add('top-fixed-192', "the world's top is ignored: 'top' is Y 192 again", TOP_CALL, '  try { top = 192 } catch (err) { why = String(err) }',
    [T.top, T.height, T.open])
  add('top-ignored', "the loader reads 'top' as no ceiling", '    else if (String(rawCeil) == GAS_CEILING_TOP) g.ceiling = GAS_CEILING_TOP', '    else if (String(rawCeil) == GAS_CEILING_TOP) g.ceiling = 1e9',
    [T.table, T.top, T.height, T.open])
  add('table-steam-192', "steam's table entry says ceiling 192 again", "temperature: 373, ceiling: 'top'", 'temperature: 373, ceiling: 192',
    [T.table, T.top, T.height], 'startup')
  add('nether-override-dropped', "the table drops the Nether's Y 120, so Nether gas rises to the world's top (255, above the roof)", "var GAS_RISING_CEILINGS = { 'minecraft:the_nether': 120 }", 'var GAS_RISING_CEILINGS = {}',
    [T.table, T.nether], 'startup')
  add('ceilings-ignored', 'gasCeiling never reads the per-dimension overrides', '    c = g.ceilings[dim] !== undefined ? g.ceilings[dim] : g.ceiling', '    c = g.ceiling',
    [T.nether])
  add('top-cache-one-dimension', 'the cache misses the dimension: the first dimension a gas meets sets its ceiling everywhere', CACHE, CACHE.split('g.ceilingCache[dim]').join("g.ceilingCache['any']"),
    [T.height, T.nether])
  add('top-no-cache', "'top' is read from the level on every update", '  var c = g.ceilingCache[dim]' + NL + '  if (c === undefined) {', '  var c = g.ceilingCache[dim]' + NL + '  if (true) {',
    [T.cached])
  add('top-unguarded', 'a failing getMaxBuildHeight() call throws out of the update', TOP_CALL, '  top = Number(level.getMaxBuildHeight()) - 1',
    [T.guard])
  add('ceiling-bad-silent', 'a bad ceiling takes the top without a warning', "        console.warn('faetouched gases: gas ' + g.key + ' has ceiling: '", "        if (false) console.warn('faetouched gases: gas ' + g.key + ' has ceiling: '",
    [T.warn])
  add('ceiling-strings-accepted', 'a numeric string or a boolean is taken as a ceiling', "(typeof rawCeil == 'string' || typeof rawCeil == 'boolean') ? NaN : Number(rawCeil)", 'Number(rawCeil)',
    [T.warn, T.badTop])

  // --- The split ---
  add('split-dropped', 'a drift hit moves the whole cell diagonally again (no split)', SHARE, 'function gasDriftShare(L) { return L }',
    [T.rising, T.one, T.full, T.seven, T.every, T.thin])
  add('split-halves-swapped', 'the diagonal gets the larger half (7 splits 4 + 3)', SHARE, 'function gasDriftShare(L) { return L - Math.floor(L / 2) }',
    [T.seven, T.every])
  add('split-straight-dropped', 'the straight half is taken from the cell but never written (mass lost)', 'moved = gasMoveDiagonal(level, p, g, gi, gasDriftShare(L), filled)', 'moved = gasMoveDiagonal(level, p, g, gi, gasDriftShare(L), filled) > 0 ? L : 0',
    [T.rising, T.full, T.every, T.cone])
  add('split-on-1-layer', 'the split applies to a 1-layer cell too: half of 1 is 0, so it never drifts', SHARE, 'function gasDriftShare(L) { return Math.floor(L / 2) }',
    [T.single, T.every])
  add('split-rest-past-room', 'the straight half ignores the room ahead (a write past 8 layers fails, so the rest stays)', '        var up = Math.min(L - moved, roomQ)', '        var up = moved > 0 ? L - moved : Math.min(L, roomQ)',
    [T.partial])
  return m
}
