// Tank view mutants (spec-tank-view, 2026-11-21, B-034): the right-click rules, the item use after a screen opens, the screens and their titles, the collector's
// filter slot (sides, predicate, migration, swap, break drop) and closing screens (break, distance, dimension). Shared by
// control.js and control-par.js. Each `from` must match the server script exactly once (the control stops on any other count),
// or the startup script for `file: 'startup'`, or the vent's MBD2 spec (mbd2/machines/gas_vent.json) for `file: 'spec'`
// (spec-kinetic-vent). Mutations are applied with split/join, so a `$` in `to` is plain text.
module.exports = function (src, usrc, NL) {
  const m = []
  const add = (name, why, from, to, expect, file) => m.push(file ? { name, file, why, from, to, expect } : { name, why, from, to, expect })
  const T = {
    assign: 'fans: filters: an imprinted filter goes into a collector',
    colFilter: 'fans: filters: a collector filtered to carbon dioxide',
    rule5: 'view: rule 5: not sneaking',
    rule3: 'view: rule 3: sneaking with a stone block',
    rule4: 'view: rule 4: a blank filter imprints',
    wrench: 'view: rule 2b: a wrench (Create',
    wrenchHold: 'view: rule 2b: a wrench while sneaking',
    off: 'view: the off-hand',
    use: 'view: item use: after a click opens the screen',
    client: 'view: the client: both blocks',
    kslot: 'kvent: the vent\'s screen slot',
    kui: 'kvent: onOpenUI',
    kspec: 'kvent: the spec (mbd2/machines/gas_vent.json)',
    orphans: 'view: orphans: a screen whose block is removed',
    records: 'view: records: logging out forgets',
    screens: 'view: screens: the collector opens',
    sides: 'view: sides: the collector',
    migrate: 'view: a collector whose filter is still a key',
    close: 'view: closing: breaking a collector'
  }

  // --- The right-click rules ---
  add('view-open-sneaking', 'sneaking with an item opens the screen instead of leaving the click to vanilla',
    '  if (player.isShiftKeyDown() == true) return collector && empty ? gasCollectorRemove(player, level, be) : false',
    '  if (player.isShiftKeyDown() == true) return collector && empty ? gasCollectorRemove(player, level, be) : !gasViewOpen(player, be, collector, b.pos)',
    [T.rule3])
  add('view-empty-hand-only', 'only an empty hand opens the screen', '  if (blank || gasFilterTurn(player, level)) gasViewOpen(player, be, collector, b.pos)',
    '  if (empty && gasFilterTurn(player, level)) gasViewOpen(player, be, collector, b.pos)', [T.rule5])
  add('view-no-imprint', 'a blank filter opens the screen without trying to imprint', '  if (blank && gasFilterImprint(player, stack)) return true' + NL, '',
    [T.rule4])
  add('view-offhand-opens', 'the off-hand event is handled like the main hand (an off-hand click alone opens a screen)',
    "  if (String(e.hand) != 'MAIN_HAND') return gasFilterActed(player, level)" + NL, '', [T.off])

  // --- The item use after a screen opens (the review, 2026-11-21) ---
  add('view-item-use-allowed', 'an item use right after the screen opens goes ahead (a bucket pours against the block)',
    'ItemEvents.rightClicked(e => { if (gasViewJustOpened(e.entity)) e.cancel() })' + NL, '', [T.use])
  add('view-item-use-same-tick', 'only an item use in the same tick is cancelled (the client\'s packet can land a tick later)',
    '  return t != null && Number(gasNow(player.level)) - Number(t) <= 1', '  return t != null && Number(gasNow(player.level)) - Number(t) <= 0', [T.use])
  add('view-item-use-long', 'item use stays cancelled for three ticks', '  return t != null && Number(gasNow(player.level)) - Number(t) <= 1',
    '  return t != null && Number(gasNow(player.level)) - Number(t) <= 2', [T.use])

  // --- Screens and titles ---
  add('view-layers-ceil', 'the title rounds layers up instead of down', '  var L = Math.floor(mb / GAS_LAYER_MB)', '  var L = Math.ceil(mb / GAS_LAYER_MB)',
    [T.screens])

  // --- The filter slot ---
  // spec-kinetic-vent: the vent's view slot is an MBD2 trait now (view-vent-none's KubeJS inventory is gone with it).
  add('view-vent-accepts', "the vent's view slot accepts items (its spec's item filter is off)",
    '"itemFilterSettings": { "_enable": true, "isWhitelist": true }', '"itemFilterSettings": { "_enable": false, "isWhitelist": true }',
    [T.sides, T.kslot], 'spec')
  add('view-predicate-dropped', "the collector's filter slot takes its item's ID string again, which throws at startup (the item isn't registered yet)", "1, 1, st => String(st.id) == gasId('gas_filter_imprinted'))", "1, 1, gasId('gas_filter_imprinted'))",
    [T.sides], 'startup')
  add('view-sides-all', "the collector's filter slot is served on every side (EMPTY_SET)", 'gasSides([Direction.UP, Direction.DOWN])', 'Direction.EMPTY_SET',
    [T.sides], 'startup')
  add('view-filter-reads-key', 'the filter is still read from the block entity data, not the slot', '    if (!st.isEmpty()) return gasFilterKeyOf(st)' + NL, '',
    [T.colFilter])
  add('view-swap-returns-new', 'a swap gives the player the new filter instead of the old one', '  if (!old.isEmpty()) player.give(old)',
    '  player.give(gasFilterStack(key))', [T.assign])
  add('view-break-drops-slot', "a broken collector drops its slot's filter from the script too (two filters with KubeJS's own drop)",
    '  var key = be == null ? null : gasFilterOldKey(be)', '  var key = be == null ? null : gasFilterOf(be)', [T.assign])
  add('view-migrate-overwrites', "migration overwrites a full slot (the slot's filter is lost)",
    '  if (gasSlotGet(inv).isEmpty()) gasSlotSet(be, inv, gasFilterStack(key))' + NL + '  else { block.popItem(gasFilterStack(key)); be.save() }',
    '  gasSlotSet(be, inv, gasFilterStack(key))', [T.migrate])
  add('view-no-tick-migration', "the collector's tick doesn't migrate an old key", '  gasCollectorMigrate(e.block.entity, e.block)' + NL, '',
    [T.migrate])

  // --- The author's in-game report (2026-11-21): the placement sound and the drill ---
  // spec-kinetic-vent: the vent's client-side click is its spec's hasUI true now (it replaces view-no-client-click, the KubeJS
  // vent's rightClick callback), and the MBD2 screen that hasUI would open is cancelled by the onOpenUI handler.
  add('view-vent-no-ui', 'the vent\'s spec has hasUI false, so MBD2\'s block passes the click on the client, which predicts placing a held block (the sound)',
    '"hasUI": true', '"hasUI": false', [T.client, T.kspec], 'spec')
  add('view-vent-ui-not-cancelled', 'the onOpenUI handler doesn\'t cancel, so a sneaking empty-hand click opens MBD2\'s machine screen',
    'try { e.event.setCanceled(true) }', 'try { }', [T.kui])
  add('view-no-orphan-sweep', 'nothing closes a screen whose block a drill removed', '  if (gasTickCount % GAS_VIEW_ORPHAN_EVERY == 0) gasViewOrphans(e.server)' + NL, '',
    [T.orphans])
  add('view-orphan-closes-other', "the sweep closes a player's other screen once the gas screen's record is stale",
    '    if (!gasViewing(p, inv)) { gasViewForget(u); continue }', '    if (!gasViewing(p, inv)) { gasViewClose(p); gasViewForget(u); continue }', [T.orphans])
  add('view-orphan-no-slot-check', 'a block replaced by another collector keeps the old screen open (no slot identity check)',
    '      gone = be == null || gasViewInv(be, collector) != inv', '      gone = be == null', [T.orphans])

  // The second review of the fixes (2026-11-21)
  add('view-orphan-reads-unloaded', 'the sweep reads the block in a chunk that isn\'t loaded (loading it every pass)',
    '      gone = dx * dx + dy * dy + dz * dz > GAS_VIEW_RANGE_SQ || !level.isLoaded(pos)', '      gone = dx * dx + dy * dy + dz * dz > GAS_VIEW_RANGE_SQ', [T.orphans])
  add('view-orphan-no-range', 'a player teleported away keeps the screen open (no distance test in the sweep)',
    '      gone = dx * dx + dy * dy + dz * dz > GAS_VIEW_RANGE_SQ || !level.isLoaded(pos)', '      gone = !level.isLoaded(pos)', [T.orphans])
  add('view-orphan-no-dimension', 'the sweep reads the recorded coordinates in whatever dimension the player is in now',
    "    var gone = at.length != 5 || String(level.getDimension()) != at[0]", '    var gone = at.length != 5', [T.orphans])
  add('view-no-logout-forget', 'a record outlives its player\'s logout (holding the block entity)',
    'PlayerEvents.loggedOut(e => { gasViewForget(String(e.player.getStringUuid())) })' + NL, '', [T.records])
  add('view-fake-opens', 'a deployer\'s fake player opens a screen and replaces its owner\'s record',
    '  if (player.isFake() == true) return' + NL, '', [T.records])

  add('view-wrench-opens', 'a wrench on the vent opens the screen instead of turning the vent',
    '  if (!collector && !empty && GAS_WRENCH_IDS.indexOf(String(stack.id)) >= 0 && player.isShiftKeyDown() != true) return gasVentWrench(e, level, b.pos)' + NL, '', [T.wrench])
  add('view-wrench-collector', 'the wrench rule also applies on the collector',
    '  if (!collector && !empty && GAS_WRENCH_IDS', '  if (!empty && GAS_WRENCH_IDS', [T.wrench])
  add('view-wrench-no-extended', 'Extended Wrenches\' wrench opens the screen (only Create\'s turns the vent)',
    "var GAS_WRENCH_IDS = ['create:wrench', 'extendedwrenches:extended_wrench']", "var GAS_WRENCH_IDS = ['create:wrench']", [T.wrench])
  add('view-wrench-side-flips', 'a side click goes on to the wrench too, so MBD2 flips the vent half a turn',
    "  if (face == 'up' || face == 'down') return false", '  return false', [T.wrench])
  add('view-wrench-top-handled', 'the script also takes the top and bottom clicks (cancelled, wrenched by the script)',
    "  if (face == 'up' || face == 'down') return false" + NL, '', [T.wrench])
  add('view-wrench-face-kept', 'the side click is wrenched on its own face (the flip) rather than as if on the top',
    'e.hitResult.withDirection(Direction.UP)', 'e.hitResult', [T.wrench])
  add('view-wrench-sneak-turns', 'a sneaking wrench on a side is turned and cancelled by the script, so Create can\'t pick the vent up',
    ' >= 0 && player.isShiftKeyDown() != true) return gasVentWrench(', ' >= 0) return gasVentWrench(', [T.wrenchHold])
  add('view-wrench-no-build', 'a player who may not build turns the vent from a side (Create\'s wrench refuses them on the top)',
    '  if (e.entity.mayBuild() != true) return false' + NL, '', [T.wrenchHold])
  add('view-wrench-side-not-cancelled', 'the side click is turned but not cancelled, so the wrench turns it a second time',
    'e.hitResult.withDirection(Direction.UP)))' + NL + '  return true', 'e.hitResult.withDirection(Direction.UP)))' + NL + '  return false', [T.wrench])

  // --- Closing screens ---
  add('view-no-close-on-break', 'breaking the block leaves its screens open',
    '  if (be != null) gasViewSweep(b.level, b.pos, gasViewInv(be, id == GAS_COLLECTOR_ID), true)' + NL, '', [T.close])
  add('view-range-ge', 'a viewer exactly 8 blocks away is closed (>= instead of >)', '      close = dx * dx + dy * dy + dz * dz > GAS_VIEW_RANGE_SQ',
    '      close = dx * dx + dy * dy + dz * dz >= GAS_VIEW_RANGE_SQ', [T.close])
  add('view-range-long', 'a viewer 9 blocks away stays open (range 9)', '      close = dx * dx + dy * dy + dz * dz > GAS_VIEW_RANGE_SQ',
    '      close = dx * dx + dy * dy + dz * dz > GAS_VIEW_RANGE_SQ + 17', [T.close])
  add('view-no-dimension', 'a viewer in another dimension at the same coordinates stays open', '    var close = broken || String(p.level.getDimension()) != dim',
    '    var close = broken', [T.close])
  return m
}
