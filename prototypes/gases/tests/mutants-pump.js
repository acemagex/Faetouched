// Vent drain, pump speed and nozzle reach mutants (spec-pump-speed, 2026-11-21, B-034): the vent's drain overload, the nozzle's
// intake by RPM (minimum, cap, zero when stopped, the pace, the sign) and its reach behind (the Manhattan bound, the fan's cube,
// the order by distance), and the vent's shaft faces, speed and sides. Shared by control.js and control-par.js. Each `from` must match the server script exactly once (the
// control stops on any other count), or the startup script for `file: 'startup'`, or the vent's MBD2 spec (mbd2/machines/
// gas_vent.json) for `file: 'spec'`. Mutations are applied with split/join, so a `$` in `to` is plain text.
// spec-kinetic-vent (2026-11-21): the vent is an MBD2 kinetic machine that reads its own speed. The mutants of the neighbour
// search went with gasVentRpm and gasVentShaftFaces (pump-vent-no-axis-check, pump-vent-first-shaft); pump-vent-signed-speed
// is retired as equivalent (gasVentEarn's gasNozzleEarn and gasFanPace take |rpm| themselves, so the release step's
// Math.abs changes nothing); the others follow the release step, the facing comes from the spec, and the kvent- mutants
// cover the MBD2 handlers, the offset timer, the trait names and the startup and tag scripts.
module.exports = function (src, usrc, NL) {
  const m = []
  const add = (name, why, from, to, expect, file) => m.push(file ? { name, file, why, from, to, expect } : { name, why, from, to, expect })
  const T = {
    vent: 'pump: vent: each action places one layer',
    vlayers: 'pump: vent layers: gasVentEarn gives',
    vsides: 'pump: vent sides: steam comes out of the top',
    vfast: 'pump: vent sides: at 256 RPM (10 layers)',
    vblock: 'pump: vent block:',
    kspeed: 'kvent: speed: the vent turns at its own speed',
    kneigh: 'kvent: speed: turning kinetic blocks against all four sides',
    ktimer: 'kvent: offset timer:',
    kui: 'kvent: onOpenUI',
    kcancel: 'kvent: no e.cancel() anywhere',
    knoMBD: 'kvent: without MBDMachineEvents',
    ktrait: 'kvent: a missing gas trait',
    kstartup: 'kvent: the startup script no longer registers faetouched:gas_vent',
    ktag: 'kvent: the tag script adds faetouched:gas_vent',
    kspec: 'kvent: the spec (mbd2/machines/gas_vent.json)',
    reach: 'pump: nozzle reach: at 1 RPM (reach 3) and 16 RPM',
    even: 'pump: nozzle reach: at 256 RPM',
    unit: 'pump: intake by speed: gasNozzleEarn gives',
    carry: 'pump: intake by speed: gasNozzleIntake carries',
    draw: 'pump: intake by speed: a pulling nozzle with two collectors'
  }

  // --- The vent ---
  add('pump-vent-number-drain', 'the vent drains by a number, which Rhino binds to drain(FluidStack, action) (the bug seen in game)',
    'tank.drain(new GasFluidStack(fluid, GAS_LAYER_MB), GasFluidAction.EXECUTE)', 'tank.drain(GAS_LAYER_MB, GasFluidAction.EXECUTE)',
    [T.vent])

  // --- The vent's speed and sides ---
  add('pump-vent-no-speed', 'the vent ignores its speed and releases one layer an action', 'gasFanKey(pos), Math.abs(Number(rpm)))', 'gasFanKey(pos), 0)',
    [T.kspeed, T.vfast])
  add('pump-vent-fallback-no-skip', 'the fallback tries the shaft faces too', '  for (var d = 0; d < 4; d++) if (faces.indexOf(d) < 0) cells.push(pos.relative(GAS_H_DIRS[d]))', '  for (var d = 0; d < 4; d++) cells.push(pos.relative(GAS_H_DIRS[d]))',
    [T.vsides])
  add('pump-vent-every-side-a-shaft-face', 'every horizontal side counts as a shaft face', '  var faces = f < 0 ? [] : [f, (f + 2) % 4]', '  var faces = f < 0 ? [] : [0, 1, 2, 3]',
    [T.vsides, T.vfast])
  add('pump-vent-idle-zero', 'an unpowered vent releases nothing', '  if (rpm == 0) return GAS_LAYER_MB', '  if (rpm == 0) return 0',
    [T.vent, T.vlayers])
  add('pump-vent-no-pace', "the vent leaves out the pace, so it runs off the nozzle's rate", 'gasNozzleEarn(rpm) * GAS_VENT_ACTION_TICKS / gasFanPace(rpm)', 'gasNozzleEarn(rpm) * GAS_VENT_ACTION_TICKS / GAS_FAN_PACE_FAST',
    [T.vlayers])
  add('pump-vent-no-carry', 'the vent drops its fraction each action', '  if (left > 0) gasVentCredit[key] = left', '  if (false) gasVentCredit[key] = left',
    [T.vlayers])
  add('pump-vent-no-cap', 'no cap on a vent\'s layers an action', '  var n = Math.min(GAS_VENT_RELEASE_MAX, Math.floor(mb / GAS_LAYER_MB))', '  var n = Math.floor(mb / GAS_LAYER_MB)',
    [T.vlayers])
  add('pump-vent-one-layer', 'the vent stops after one layer an action', '    if (!placed) return' + NL + '  }' + NL + '}' + NL + '// The vent\'s tick.', '    return' + NL + '  }' + NL + '}' + NL + '// The vent\'s tick.',
    [T.kspeed, T.vfast])
  add('pump-vent-ignores-tank-level', 'the vent keeps releasing past what its tank holds', '    if (tank.getFluid().getAmount() < GAS_LAYER_MB) return' + NL, '',
    [T.vfast])
  add('pump-vent-not-cardinal', 'the vent has no facing (rotationState NONE in its spec)', '"rotationState": "NON_Y_AXIS"', '"rotationState": "NONE"',
    [T.vblock], 'spec')

  // --- The MBD2 machine (spec-kinetic-vent) ---
  add('kvent-ignores-offset-timer', 'the vent acts on every tick MBD2 fires, not every 10th of its offset timer',
    '  if (Number(machine.getOffsetTimer()) % GAS_VENT_ACTION_TICKS != 0) return' + NL, '', [T.ktimer, T.vent])
  add('kvent-cancel-not-setcanceled', 'the onOpenUI handler calls e.cancel(), which throws in game and cancels nothing',
    'try { e.event.setCanceled(true) }', 'try { e.cancel() }', [T.kui, T.kcancel])
  add('kvent-neighbour-speed', 'the vent reads the speed of the block in front of it, not its own',
    'be.getSpeed(), tank)', 'level.getBlockEntity(pos.relative(machine.getFrontFacing().orElse(null))).getSpeed(), tank)', [T.kneigh, T.kspeed])
  add('kvent-unguarded-binding', 'the MBD2 binding is used without the typeof guard, so a missing Multiblocked2 stops the whole file',
    "if (typeof MBDMachineEvents === 'undefined') {", 'if (false) {', [T.knoMBD])
  add('kvent-missing-trait-unguarded', 'a missing gas trait isn\'t checked, so its storages read throws (warned as another failure)',
    "    if (t == null) { gasWarnOnce('vent gas trait',", "    if (false) { gasWarnOnce('vent gas trait',", [T.ktrait])
  add('kvent-trait-renamed', 'the spec names the tank trait otherwise than the script asks for',
    '"name": "gas"', '"name": "tank"', [T.vent, T.kspec], 'spec')
  add('kvent-no-pickaxe-tag', 'the vent is left out of minecraft:mineable/pickaxe (no tool mines it fast)',
    "  e.add('minecraft:mineable/pickaxe', GAS_VENT_ID)" + NL, '', [T.ktag])
  add('kvent-startup-still-registers', 'the startup script still registers a KubeJS block faetouched:gas_vent (a duplicate registration at startup)',
    '  // Gas collector: draws one layer', "  e.create(gasId('gas_vent'))" + NL + '  // Gas collector: draws one layer', [T.kstartup], 'startup')

  // --- The reach ---
  add('pump-reach-path-bound', 'the search stops at path distance R again, so the fan blocks the reach behind it',
    '        if (mn < 0) continue' + NL, '        if (mn < 0 || cur.d >= s.R) continue' + NL,
    [T.reach])
  add('pump-reach-no-cube', "the fan's own cube isn't in reach, so at reach 3 the search can't go round the fan",
    '    if (Math.abs(px - fx) <= 1 && Math.abs(py - fy) <= 1 && Math.abs(pz - fz) <= 1) return m' + NL, '',
    [T.reach])
  add('pump-reach-path-order', 'the search is taken in order of path length again, so the read cap stops it short behind the fan',
    'bucketAdd(cells.length, mn, bi); cells.push({ pos: n, code: cn, d: cur.d + 1, parent: head })', 'bucketAdd(cells.length, cur.d + 1, bi); cells.push({ pos: n, code: cn, d: cur.d + 1, parent: head })',
    [T.even])
  add('pump-reach-euclid', 'the reach is a sphere (Euclidean distance) rather than the Manhattan distance the search used in front and to the sides',
    '    var m = Math.abs(px - nx) + Math.abs(py - ny) + Math.abs(pz - nz)' + NL, '    var m = Math.floor(Math.sqrt((px - nx) * (px - nx) + (py - ny) * (py - ny) + (pz - nz) * (pz - nz)))' + NL,
    [T.reach])

  // --- The intake by speed ---
  const EARN = '  return Math.max(GAS_LAYER_MB, Math.abs(rpm) * GAS_NOZZLE_MB_PER_RPM * gasFanPace(rpm))'
  add('pump-intake-fixed', 'the nozzle earns a fixed 2 layers a step whatever its speed (as before)',
    EARN, '  return 2 * GAS_LAYER_MB',
    [T.unit, T.draw])
  add('pump-intake-no-min', 'no minimum: a slow nozzle earns a fraction of a layer a step',
    EARN, '  return Math.abs(rpm) * GAS_NOZZLE_MB_PER_RPM * gasFanPace(rpm)',
    [T.unit])
  add('pump-intake-no-cap', 'no cap: a very fast nozzle draws more than a full cell a step',
    '  var n = Math.min(GAS_NOZZLE_INTAKE_MAX, Math.floor(mb / GAS_LAYER_MB))', '  var n = Math.floor(mb / GAS_LAYER_MB)',
    [T.carry])
  add('pump-intake-not-zero-stopped', 'a stopped nozzle still earns a layer a step',
    '  if (rpm == 0) return 0' + NL + EARN, EARN,
    [T.unit])
  add('pump-intake-no-pace', "the intake leaves out the fan's pace, so it doesn't follow Create's pump rate",
    'GAS_NOZZLE_MB_PER_RPM * gasFanPace(rpm))', 'GAS_NOZZLE_MB_PER_RPM * GAS_FAN_PACE_FAST)',
    [T.unit])
  add('pump-intake-signed', 'the intake reads the signed speed, so a fan spun the other way earns the minimum',
    'Math.max(GAS_LAYER_MB, Math.abs(rpm) * GAS_NOZZLE_MB_PER_RPM', 'Math.max(GAS_LAYER_MB, rpm * GAS_NOZZLE_MB_PER_RPM',
    [T.unit])
  add('pump-intake-no-carry', 'the fraction is dropped each step (the rounding that made the rate dip)',
    '  f.credit = Math.min(mb - n * GAS_LAYER_MB, GAS_LAYER_MB - 1)', '  f.credit = 0',
    [T.carry])
  add('pump-intake-banks', 'whole layers not drawn carry over, so a waiting nozzle banks them',
    '  f.credit = Math.min(mb - n * GAS_LAYER_MB, GAS_LAYER_MB - 1)', '  f.credit = mb - n * GAS_LAYER_MB',
    [T.carry])
  add('pump-intake-unused', 'the nozzle step ignores the intake and draws 2 a step',
    '    var intake = gasNozzleIntake(f, s.rpm)' + NL, '    var intake = 2' + NL,
    [T.draw])
  return m
}
