// Sculk vibration mutants (builder-sculk, 2026-11-20, B-034 spec-sculk): each shape's emit removed or given the wrong event, an emit
// doubled, an emit on a reaction that did not fire (a failed chance roll, a 0 return, the ignition cap), explode emitting again,
// `false` and the override ignored, the loader's checks of the ID, the position, the shape tests, the settle emit, the swap, the
// context made per call and the try/catch. Shared by control.js and control-par.js (one list for both).
// Each `from` must match the server script exactly once (the control stops on any other count). Mutations are applied with
// split/join, so a `$` in `to` is plain text.
module.exports = function (src, usrc, NL) {
  const m = []
  const add = (name, why, from, to, expect) => m.push({ name, why, from, to, expect })
  const V = '  gasVibrate(level, r.vibration, react, r.id)'
  // The three emit sites, each located by the line before it.
  const BLOCK_LINE = '  for (var wi = 0; wi < changed.length; wi++) gasWakeWide(level, changed[wi], due)' + NL
  const NORMAL_LINE = '  for (var c = 0; c < changed.length; c++) gasWakeWide(level, changed[c], due)' + NL
  const FLIP_V = '    gasVibrate(level, r.vibration, react, r.id)' + NL + '    return 1' + NL + '  }' + NL + '  if (atPartner) {'
  const CALL = '    new GasGameEventDispatcher(level).post(holder, new GasVec3(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5), GAS_VIBRATION_CONTEXT)'
  const T = {
    table: 'sculk: every one of the 40 rules',
    block: 'sculk block: R30', gas: 'sculk gas: R1 steam', vanish: 'sculk vanish: R3', fluid: 'sculk fluid: a rule whose product is a fluid',
    flip: 'sculk gas: an R5 whole-cell flip', settle: 'sculk fluid: a settle conversion', r2: 'sculk explode: R2 ignition'
  }

  // --- Each shape's emit removed (the call site, then the default) ---
  add('emit-removed-block', 'a block result emits nothing', BLOCK_LINE + V, BLOCK_LINE.slice(0, -1), [T.block])
  add('emit-removed-normal', 'the normal gas path (gas into gas, vanish, fluid) emits nothing', NORMAL_LINE + V, NORMAL_LINE.slice(0, -1), [T.gas, T.vanish])
  add('emit-removed-flip', 'the R5 whole-cell flip emits nothing', FLIP_V, '    return 1' + NL + '  }' + NL + '  if (atPartner) {', [T.flip])
  add('emit-removed-settle', 'a settle conversion emits nothing', " gasVibrate(level, GAS_SETTLE_VIBRATION, p, 'settle');", '', [T.settle])
  add('default-block-none', 'the block shape has no default event', '  block: GasGameEvent.BLOCK_ACTIVATE,', '  block: null,', [T.table, T.block])
  add('default-gas-none', 'the gas shape has no default event', '  gas: GasGameEvent.BLOCK_CHANGE,', '  gas: null,', [T.table, T.gas])
  add('default-vanish-none', 'the vanish shape has no default event', '  vanish: GasGameEvent.FLUID_PICKUP,', '  vanish: null,', [T.table, T.vanish])
  add('default-fluid-none', 'the fluid shape has no default event', '  fluid: GasGameEvent.FLUID_PLACE,', '  fluid: null,', [T.fluid])
  add('settle-none', 'the settle conversion has no event', 'var GAS_SETTLE_VIBRATION = GasGameEvent.FLUID_PLACE', 'var GAS_SETTLE_VIBRATION = null', [T.settle])

  // --- The wrong event for a shape ---
  add('default-block-wrong', 'a block result emits block_change, the gas shape\'s event', '  block: GasGameEvent.BLOCK_ACTIVATE,', '  block: GasGameEvent.BLOCK_CHANGE,', [T.table, T.block])
  add('default-gas-wrong', 'a gas product emits block_activate, the block shape\'s event', '  gas: GasGameEvent.BLOCK_CHANGE,', '  gas: GasGameEvent.BLOCK_ACTIVATE,', [T.table, T.gas])
  add('default-vanish-wrong', 'a vanishing gas emits fluid_place, the fluid shape\'s event', '  vanish: GasGameEvent.FLUID_PICKUP,', '  vanish: GasGameEvent.FLUID_PLACE,', [T.table, T.vanish])
  add('default-fluid-wrong', 'a fluid product emits fluid_pickup, the vanish shape\'s event', '  fluid: GasGameEvent.FLUID_PLACE,', '  fluid: GasGameEvent.FLUID_PICKUP,', [T.fluid])
  add('settle-wrong', 'a settle conversion emits block_change', 'var GAS_SETTLE_VIBRATION = GasGameEvent.FLUID_PLACE', 'var GAS_SETTLE_VIBRATION = GasGameEvent.BLOCK_CHANGE', [T.settle])
  add('default-explode-doubled', 'an explode rule emits explode again on top of vanilla\'s own', '  explode: null // 15 already', '  explode: GasGameEvent.EXPLODE // 15 already', [T.table, T.r2])

  // --- The call and the event lookup ---
  add('holder-lookup-unguarded', 'an unknown event name is looked up without a try, which Rhino throws on', '  try { h = GasGameEvent[name] } catch (err) { return null }', '  h = GasGameEvent[name]', ['sculk override'])
  add('level-game-event', 'level.gameEvent is called, whose overloads Rhino may find ambiguous', CALL, '    level.gameEvent(holder, new GasVec3(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5), GAS_VIBRATION_CONTEXT)', [T.block, T.gas, T.vanish])

  // --- An emit doubled ---
  add('doubled-call', 'every vibration is sent twice', CALL, CALL + NL + CALL, [T.block, T.gas, T.vanish])
  add('doubled-block', 'a block result emits twice', BLOCK_LINE + V, BLOCK_LINE + V + NL + V, [T.block])
  add('doubled-normal', 'the normal gas path emits twice', NORMAL_LINE + V, NORMAL_LINE + V + NL + V, [T.gas, T.vanish])
  add('doubled-flip', 'the R5 flip emits twice', FLIP_V, '    gasVibrate(level, r.vibration, react, r.id)' + NL + FLIP_V, [T.flip])
  add('doubled-settle', 'a settle conversion emits twice', " gasVibrate(level, GAS_SETTLE_VIBRATION, p, 'settle');", " gasVibrate(level, GAS_SETTLE_VIBRATION, p, 'settle'); gasVibrate(level, GAS_SETTLE_VIBRATION, p, 'settle');", [T.settle])

  // --- Emitting when the reaction did not fire ---
  add('emit-on-failed-roll', 'a chance roll that fails still emits', 'if (r.chance < 1 && Math.random() >= r.chance) { retry = true; continue }', 'if (r.chance < 1 && Math.random() >= r.chance) { retry = true; gasVibrate(level, r.vibration, p, r.id); continue }', ['sculk none:', T.vanish])
  add('emit-on-zero-return', 'a block result that cannot apply (a 0 return) still emits', 'if (hit == null) { k.missing.add(st); return 0 }', 'if (hit == null) { k.missing.add(st); gasVibrate(level, r.vibration, react, r.id); return 0 }', ['sculk none:'])
  add('emit-before-ignition-cap', 'an explosion over the per-tick cap emits, and again when it fires next tick', "if (eff != null && eff.type == 'explode' && !gasIgniteTake(now)) return -1", "if (eff != null && eff.type == 'explode' && !gasIgniteTake(now)) { gasVibrate(level, r.vibration, react, r.id); return -1 }", ['sculk explode: an explode rule is the explode shape'])
  add('emit-on-swap', 'a density swap emits', '        var sdue = now + g.interval', "        gasVibrate(level, GAS_VIBRATION_DEFAULT.gas, p, 'swap')" + NL + '        var sdue = now + g.interval', ['sculk: a density swap'])

  // --- The override field ---
  add('false-ignored', '`vibration: false` is read as an unknown ID: it warns and keeps the default', "  if (v === false || String(v) === 'false') return null", '  if (false) return null', ['sculk override'])
  add('override-ignored', 'a valid override is read and then dropped for the default', '  return h' + NL + '}' + NL + '// The rule\'s shape, decided once.', '  return def' + NL + '}' + NL + '// The rule\'s shape, decided once.', ['sculk override'])
  add('field-never-read', 'the field is ignored whatever it holds', '  if (v === undefined) return def', '  return def', ['sculk override'])
  add('bad-id-silent', 'an unknown ID keeps the default but warns nothing', "console.warn('faetouched gases: reaction ' + id + ' has vibration: '", "(function () {})('faetouched gases: reaction ' + id + ' has vibration: '", ['sculk override: an unknown ID'])
  add('bad-id-none', 'an unknown ID warns but drops the vibration instead of keeping the default', '    return def' + NL + '  }' + NL + '  return h', '    return null' + NL + '  }' + NL + '  return h', ['sculk override'])
  add('namespace-any', 'another namespace\'s ID is accepted when the field exists', '/^minecraft:([a-z0-9_]+)$/.exec', '/^[a-z0-9_]+:([a-z0-9_]+)$/.exec', ['sculk override: an unknown ID'])
  add('case-insensitive', 'an upper-case ID is accepted', '/^minecraft:([a-z0-9_]+)$/.exec', '/^minecraft:([a-z0-9_]+)$/i.exec', ['sculk override: an unknown ID'])
  add('codec-accepted', 'GameEvent.CODEC is taken for a holder', "  if (name == 'CODEC') return null" + NL, '', ['sculk override: an unknown ID'])
  add('typeof-unchecked', 'a number field (DEFAULT_NOTIFICATION_RADIUS) is taken for a holder', "  if (h == null || typeof h != 'object') return null", '  if (h == null) return null', ['sculk override: an unknown ID'])
  add('null-holder-sent', 'a rule with no vibration still posts a null holder', '  if (holder == null) return' + NL, '', ['sculk override'])

  // --- The shape tests (the order matters: explode before block before fluid before gas) ---
  add('shape-no-explode', 'an explode rule is judged by its product', "  if (r.effect != null && r.effect.type == 'explode') return 'explode'" + NL, '', [T.table, T.r2])
  add('shape-no-block', 'a block result is judged by its product (none): vanish', "  if (r.k1 != null) return 'block'" + NL, '', [T.table, T.block])
  add('shape-no-fluid', 'a fluid product is judged vanish', "  if (r.resultFluid != null) return 'fluid'" + NL, '', [T.fluid])
  add('shape-gas-index', 'a gas product with index 0 (steam) is judged vanish', "  if (r.resultGas >= 0) return 'gas'", "  if (r.resultGas > 0) return 'gas'", [T.table, 'sculk gas: R6 evaporation'])
  add('shape-late-explode', 'a rule with a gas product is judged gas before explode is considered', "  if (r.effect != null && r.effect.type == 'explode') return 'explode'" + NL + "  if (r.k1 != null) return 'block'" + NL + "  if (r.resultFluid != null) return 'fluid'" + NL + "  if (r.resultGas >= 0) return 'gas'", "  if (r.k1 != null) return 'block'" + NL + "  if (r.resultFluid != null) return 'fluid'" + NL + "  if (r.resultGas >= 0) return 'gas'" + NL + "  if (r.effect != null && r.effect.type == 'explode') return 'explode'", [T.table])

  // --- Where and how the call is made ---
  add('y-corner', 'the event is at the cell\'s lower corner in y, not its centre', 'pos.getY() + 0.5, pos.getZ() + 0.5), GAS_VIBRATION_CONTEXT)', 'pos.getY(), pos.getZ() + 0.5), GAS_VIBRATION_CONTEXT)', [T.block])
  add('x-corner', 'the event is at the cell\'s corner in x', 'new GasVec3(pos.getX() + 0.5,', 'new GasVec3(pos.getX(),', [T.block])
  add('z-corner', 'the event is at the cell\'s corner in z', 'pos.getZ() + 0.5), GAS_VIBRATION_CONTEXT)', 'pos.getZ()), GAS_VIBRATION_CONTEXT)', [T.block])
  add('at-partner-normal', 'the normal path emits at the partner cell', NORMAL_LINE + V, NORMAL_LINE + '  gasVibrate(level, r.vibration, partner != null ? partner : react, r.id)', ['sculk gas: R5 souring', 'sculk vanish: R4'])
  add('at-partner-flip', 'the flip emits at the partner cell', FLIP_V, '    gasVibrate(level, r.vibration, partner, r.id)' + NL + '    return 1' + NL + '  }' + NL + '  if (atPartner) {', ['sculk gas: the R5 flip fired from the miasma'])
  add('at-partner-block', 'a block result emits at the changed block, not the reacting cell', BLOCK_LINE + V, BLOCK_LINE + '  gasVibrate(level, r.vibration, bpos != null ? bpos : react, r.id)', ['sculk block: R29'])
  add('context-per-call', 'a new context object is made for every call', 'pos.getZ() + 0.5), GAS_VIBRATION_CONTEXT)', "pos.getZ() + 0.5), new (Java.loadClass('net.minecraft.world.level.gameevent.GameEvent$Context'))(null, null))", ['sculk: the GameEvent$Context is made once'])
  add('context-one-arg', 'the context is made with one argument (the stub throws at load, as the constructor would in game)', "GameEvent$Context'))(null, null)", "GameEvent$Context'))(null)", [])
  add('bare-position', 'the call passes the cell\'s BlockPos, not a Vec3 (the stub refuses: no event)', 'new GasVec3(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5)', 'pos', [T.block])

  // --- A failing call ---
  add('failure-rethrown', 'a failing vibration post breaks the reaction', "gasWarnOnce('vibration ' + id, 'the vibration of ' + id + ' failed (' + err + '); it is skipped')", 'throw err', ['sculk failure'])
  add('failure-warned-every-time', 'a failing call warns on every firing, not once', "gasWarnOnce('vibration ' + id, 'the vibration of ' + id + ' failed (' + err + '); it is skipped')", "console.warn('faetouched gases: the vibration of ' + id + ' failed (' + err + '); it is skipped')", ['sculk failure'])
  return m
}
