// Fans, nozzles and gas filter mutants (spec-fans-pumps, 2026-11-20, B-034): the held rule, its requeue, the step order, swaps,
// the end cell, release, pace, push and pull, the nozzle's mass, collectors, the split, the filters, imprinting, the ray, the
// idle wake, the airflow budget, the scan and the rig section. Shared by control.js and control-par.js. Each `from` must match
// its script exactly once (the control stops on any other count): the server script, or the startup script for
// `file: 'startup'`. Mutations are applied with split/join, so a `$` in `to` is plain text.
module.exports = function (src, usrc, NL) {
  const m = []
  const add = (name, why, from, to, expect, file) => m.push(file ? { name, file, why, from, to, expect } : { name, why, from, to, expect })
  const T = {
    pace: 'fans: pace scales with RPM',
    push: 'fans: buoyancy: a fan pushing down',
    pull: 'fans: buoyancy: a fan pulling',
    heldUnit: "fans: a held cell's own update moves nothing",
    endReach: 'fans: the end: a current ending at its reach',
    endStop: 'fans: the end: steam blown down stops being held',
    stop: 'fans: release: a fan set to speed 0',
    removed: 'fans: release: a fan removed',
    change: 'fans: release: a change of direction',
    down: 'fans: downstream first',
    swap: 'fans: no swaps: carbon dioxide downstream',
    npull: 'fans: nozzle pull: steam in range moves toward the nozzle',
    nopen: 'fans: nozzle pull: with no collector',
    ncol: 'fans: nozzle pull: a collector beside an open side',
    nfilter: 'fans: filter at the nozzle',
    npush: 'fans: nozzle push',
    budget: 'fans: nozzle cap: a nozzle in open air',
    idle: 'fans: idle wake',
    scan: 'fans: scan: after the registry is cleared',
    scanWait: 'fans: scan: a chunk still generating',
    imprint: 'fans: filters: imprinting through two cloud cells',
    solid: 'fans: filters: imprinting through a solid block',
    assign: 'fans: filters: an imprinted filter goes into a collector',
    colFilter: 'fans: filters: a collector filtered to carbon dioxide',
    rime: 'fans: filters: a rime filter',
    rigPlan: 'fans: rig: /gas debug fans plans three chambers',
    rigBuild: 'fans: rig: building /gas debug fans'
  }

  // --- The held rule ---
  add('fans-no-held-check', 'gasUpdate ignores the hold, so buoyancy wins inside a current', 'if (!done && GAS_HELD != null && gasHeldUntil(level, p, now) > now) {', 'if (false) {',
    [T.push, T.heldUnit])
  add('fans-held-requeued', 'a held cell queues itself again every update', '    else if (settles && L == 8) gasSettleStill(level, p, g, now)' + NL + '    return' + NL + '  }',
    '    else if (settles && L == 8) gasSettleStill(level, p, g, now)' + NL + '    gasEnqueue(level, p, now + 1)' + NL + '    return' + NL + '  }',
    [T.heldUnit])
  add('fans-end-held', 'the downstream end cell is held too, so gas piles at a wall', 'for (var h = s.pushing ? 0 : 1; h < (s.pushing ? L - 1 : L); h++)', 'for (var h = 0; h < L; h++)',
    [T.endReach])

  // --- The straight step ---
  add('fans-upstream-first', 'a pushing current moves cells upstream first, so gas moves twice in a step', 'if (s.pushing) for (var u = L - 1; u >= 0; u--)', 'if (s.pushing) for (var u = 0; u <= L - 1; u++)',
    [T.down])
  add('fans-swaps', 'a current swaps a gas with the other gas downstream', '  if (room <= 0) return false' + NL + '  var La = a.code & 15',
    '  if (room <= 0) { if (b.code >= 0 && (b.code >> 4) != gi) { var sw = b.code; if (gasSwapCells(level, a.pos, a.code, b.pos, sw)) { b.code = a.code; a.code = sw; return true } } return false }' + NL + '  var La = a.code & 15',
    [T.swap])
  add('fans-pace-flat', 'every fan steps every 12 ticks, whatever its speed', '  return Math.round(GAS_FAN_PACE_SLOW - (GAS_FAN_PACE_SLOW - GAS_FAN_PACE_FAST) * Math.min(Math.abs(rpm) / GAS_FAN_RPM_FULL, 1))', '  return GAS_FAN_PACE_SLOW',
    [T.pace])
  add('fans-push-pull-swapped', 'pushing fans pull and pulling fans push', 'pushing: ac.pushing == true,', 'pushing: ac.pushing != true,',
    [T.push, T.pull])

  // --- Release ---
  add('fans-no-release-on-stop', 'a stopped fan forgets its cells without queuing them', '    if (f.shape != null) { gasFanRelease(level, f, now); f.shape = null; f.line = [] }', '    if (f.shape != null) { f.shape = null; f.line = [] }',
    [T.stop])
  add('fans-no-release-on-change', 'a fan whose current changes keeps no record of the old cells to release', '  if (s.shape != f.shape) {' + NL + '    gasFanRelease(level, f, now)', '  if (s.shape != f.shape) {',
    [T.change])
  add('fans-no-release-on-removal', 'a fan that is gone is dropped without releasing its cells', '  if (s == null) { gasFanRelease(level, f, now); f.dead = true; return }', '  if (s == null) { f.dead = true; return }',
    [T.removed])

  // --- Nozzles ---
  add('fans-nozzle-draws-unplaceable', 'the nozzle draws a layer even when nothing can take it, so gas is lost', '        if (!gasNozzleOutput(level, f, outs, gi, now, st)) break', '        gasNozzleOutput(level, f, outs, gi, now, st)',
    [T.nopen, T.nfilter])
  add('fans-nozzle-faces-in-region', "the fan's faces are part of the nozzle's region, so gas put out of an open side is overwritten", '  for (var fa = 0; fa < 6; fa++) seen[gasFanKey(f.pos.relative(GAS_ALL_DIRS[fa]))] = -2' + NL, '',
    ['fans: nozzle pull: carbon dioxide drawn out of open sides'])
  add('fans-nozzle-intake-8', 'the nozzle draws 8 layers a step', '  return Math.max(GAS_LAYER_MB, Math.abs(rpm) * GAS_NOZZLE_MB_PER_RPM * gasFanPace(rpm))', '  return 8 * GAS_LAYER_MB',
    [T.npull])
  add('fans-collectors-not-first', 'open sides are tried before collectors', '  for (var k = 0; k < n; k++) {' + NL + '    var ic = (f.rrC + k) % n', '  for (var k = 0; k < n && outs.every(x => x.be != null); k++) {' + NL + '    var ic = (f.rrC + k) % n',
    [T.ncol])
  add('fans-split-not-rotating', 'the collector rotation never moves on, so one collector takes every layer it can', '    f.rrC = ic + 1', '    f.rrC = 0',
    [T.npull])
  add('fans-nozzle-filter-ignored', "the nozzle ignores a collector's filter", '    if (filter != null && filter != g.key) continue' + NL + '    var tank', '    var tank',
    [T.nfilter])
  add('fans-nozzle-push-closer', 'a pushing nozzle may move gas to any neighbour in its region, nearer ones too', '(cells[idx].d == cc.d + 1 || cells[idx].outside)', '(cells[idx].d != cc.d || cells[idx].outside)',
    [T.npush])
  add('fans-budget-ignored', 'the airflow read budget is not enforced', '  if (gasAirflowSpent + worst > GAS_AIRFLOW_READS_PER_TICK) return' + NL, '',
    [T.budget])

  // --- The idle wake and the scan ---
  add('fans-no-idle-wake', 'gas written into an idle fan\'s current doesn\'t wake it', '  if (GAS_CURRENT_CELLS != null) gasFanWakeAt(level, pos)' + NL, '',
    [T.idle])
  add('fans-no-scan', 'the player-area scan never runs, so fans are lost after a /reload', '  if (GAS_FANS != null) gasFanScan(e.server)' + NL, '',
    [T.scan])
  add('fans-scan-waits', 'the scan reads a chunk that is still generating, which stops the server until it is done', 'var chunk = source.getChunkNow(cx + dx, cz + dz)', 'var chunk = level.hasChunkAt(at.offset(dx * 16, 0, dz * 16)) ? level.getChunkAt(at.offset(dx * 16, 0, dz * 16)) : null',
    [T.scanWait])

  // --- Filters ---
  add('fans-collector-filter-ignored', "the collector's own draw ignores its filter", '    if (filter != null && GASES[gi].key != filter) continue' + NL, '',
    [T.colFilter])
  add('fans-rime-filter-ignored', 'the rime intake ignores the filter', '      if (filter != null && GASES[it.gas].key != filter) continue' + NL, '',
    [T.rime])
  add('fans-imprint-no-layer', 'imprinting takes no layer from the cloud', '  if (!gasWrite(level, hit.pos, GASES[gi], L - 1, L)) return false' + NL, '',
    [T.imprint])
  add('fans-ray-through-solid', 'the ray passes solid blocks', '    if (code == GAS_BLOCKED) return null' + NL, '',
    [T.solid])
  // Retargeted to the filter slot (spec-tank-view, 2026-11-21): the swap gives back the slot's old stack; the break drops only
  // an unmigrated collector's key.
  add('fans-swap-loses-old', 'a filter swapped into a collector doesn\'t give the old one back', '  if (!old.isEmpty()) player.give(old)' + NL, '',
    [T.assign])
  add('fans-no-drop-on-break', 'a broken unmigrated collector drops no filter', '  if (key != null) b.popItem(gasFilterStack(key))' + NL, '',
    [T.assign])

  // --- The rig ---
  add('fans-rig-in-all', "the fans section is part of /gas debug's 'all'", "var GAS_DEBUG_SECTIONS = ['solo', 'density', 'side', 'permeable', 'reactions', 'gear', 'blasts']", "var GAS_DEBUG_SECTIONS = ['solo', 'density', 'side', 'permeable', 'reactions', 'gear', 'blasts', 'fans']",
    // The full rig's own counts catch it first (the run stops in the rig checks, before the fans block).
    ['rig plan: 230 chambers for 17 gases and 40 rules'])
  add('fans-rig-no-filter', "the rig's west collector gets no filter", '      gasSlotSet(fbe, inv, gasFilterStack(e.key))' + NL, '',
    [T.rigBuild])
  add('fans-rig-fans-unregistered', "the rig's fans wait for the scan instead of being queued at once", "    c.blocks.forEach(e => { if (e.spec.id == GAS_FAN_ID) gasFanBlockChanged(level, at(c.ox + 1 + e.x, c.oy + 1 + e.y, c.oz + 1 + e.z)) })" + NL, '',
    [T.rigBuild])
  return m
}
