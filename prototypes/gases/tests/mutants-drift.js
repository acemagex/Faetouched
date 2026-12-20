// Drift mutants (builder-drift, 2026-11-20, B-034 spec-drift): no roll, drift on every move, the defaults swapped, the override
// ignored, drift through a permeable run, drift skipping the open-path rule, the straight move not taken after a failed
// diagonal, and two loader ones (a bad value not warned, a string or boolean accepted). Shared by control.js and
// control-par.js (one list for both).
// Each `from` must match the server script exactly once (the control stops on any other count). Mutations are applied with
// split/join, so a `$` in `to` is plain text.
// builder-topsplit (spec-top-split, 2026-11-20): a drift hit now passes its share (gasDriftShare(L)) to gasMoveDiagonal and the
// straight move takes the rest, so ROLL and the three mutants built on it follow the new text: drift-through-run and
// drift-no-open-path move the share (the rest still goes straight), and drift-no-straight-after-miss zeroes the room ahead
// after a failed hit (the straight write's own guard is now `up > 0`). Their expectations and the check names they name are
// unchanged (the renamed checks kept these prefixes). The split and ceiling mutants are in mutants-top.js.
module.exports = function (src, usrc, NL) {
  const m = []
  const add = (name, why, from, to, expect) => m.push({ name, why, from, to, expect })
  const ROLL = 'b.pos.getY() == p.getY() + g.dir && Math.random() < g.drift) moved = gasMoveDiagonal(level, p, g, gi, gasDriftShare(L), filled)'
  const T = {
    defaults: 'drift: no gas of the startup table sets drift',
    rising: 'drift: rising gases (steam, hydrogen) under open air',
    sinking: 'drift: sinking gases (carbon dioxide, condensate) under open air',
    lighter: 'drift: lighter gases drift more',
    loads: 'drift override: drift 0 and 1 load as given',
    zero: 'drift override: a gas with drift 0 never drifts',
    one: 'drift override: a gas with drift 1 always drifts',
    ring: 'drift: never past a wall into the diagonal ahead',
    wall: 'drift: a wall on one side keeps drift 1 off',
    shaft: 'drift: in a sealed 1-wide shaft',
    run: 'drift: a straight move through a permeable run',
    cone: 'drift cone: a tall release spreads wider',
    coneControl: 'drift cone control',
    warn: 'drift loader: a bad drift (a string',
    keep: 'drift loader: a bad drift keeps the default'
  }

  add('drift-no-roll', 'the roll never hits, so no gas drifts', 'Math.random() < g.drift) moved = gasMoveDiagonal', 'false) moved = gasMoveDiagonal',
    [T.rising, T.sinking, T.one, T.cone])
  add('drift-every-move', 'every straight move into the adjacent cell drifts', 'Math.random() < g.drift) moved = gasMoveDiagonal', 'true) moved = gasMoveDiagonal',
    [T.rising, T.sinking])
  add('drift-defaults-swapped', 'sinking gases drift 1 in 3 and rising ones 1 in 5', 'var GAS_DRIFT_RISING = 0.33' + NL + 'var GAS_DRIFT_SINKING = 0.2', 'var GAS_DRIFT_RISING = 0.2' + NL + 'var GAS_DRIFT_SINKING = 0.33',
    [T.defaults, T.rising, T.sinking, T.lighter, T.keep])
  add('drift-override-ignored', 'a table entry\'s drift is read but never used', '      if (dv >= 0 && dv <= 1) g.drift = dv', '      if (dv >= 0 && dv <= 1) {}',
    [T.loads, T.zero, T.one, T.keep, T.coneControl])
  add('drift-through-run', 'drift also rolls when the straight move crosses a permeable run', ROLL, 'Math.random() < g.drift) moved = gasMoveDiagonal(level, p, g, gi, gasDriftShare(L), filled)',
    [T.run])
  add('drift-no-open-path', 'a drift hit takes any of the 8 cells ahead with room, past walls (no open-path rule, no edges first)', 'Math.random() < g.drift) moved = gasMoveDiagonal(level, p, g, gi, gasDriftShare(L), filled)',
    'Math.random() < g.drift) { var anyT = gasShuffle([[0, -1], [1, 0], [0, 1], [-1, 0], [1, -1], [1, 1], [-1, 1], [-1, -1]]); for (var ai = 0; ai < 8 && moved == 0; ai++) { var aq = p.offset(anyT[ai][0], g.dir, anyT[ai][1]); var ac = gasCell(level, aq); var ar = gasRoom(ac, gi); if (ar <= 0) continue; var ah = ac == GAS_AIR ? 0 : (ac & 15); var au = Math.min(gasDriftShare(L), ar); if (gasWrite(level, aq, g, ah + au, ah)) { moved = au; filled.push(aq) } } }',
    [T.ring, T.wall])
  add('drift-no-straight-after-miss', 'a drift hit whose diagonal fails skips the straight move (the later steps move one layer at most)',
    '        if (g.drift > 0 && ' + ROLL,
    '        var driftHit = g.drift > 0 && b.pos.getY() == p.getY() + g.dir && Math.random() < g.drift' + NL + '        if (driftHit) moved = gasMoveDiagonal(level, p, g, gi, gasDriftShare(L), filled)' + NL + '        if (driftHit && moved == 0) roomQ = 0',
    [T.ring, T.shaft])
  add('drift-bad-silent', 'a bad drift value keeps the default without a warning', "      else console.warn('faetouched gases: gas ' + g.key + ' has drift: '", "      else if (false) console.warn('faetouched gases: gas ' + g.key + ' has drift: '",
    [T.warn])
  add('drift-strings-accepted', 'a numeric string or a boolean is taken as a drift value', "(typeof rawDrift == 'string' || typeof rawDrift == 'boolean') ? NaN : Number(rawDrift)", 'Number(rawDrift)',
    [T.warn, T.keep])
  return m
}
