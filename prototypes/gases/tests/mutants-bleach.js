// Bleach, replaceable clouds and tanks in Jade mutants (spec-bleach-replace-jade, 2026-11-20, B-034), with the rig sign fixes
// folded into that build: radius 3, a cube instead of a sphere, glass bleachable, the already-plain skip removed, cattail thatch
// no longer excepted, the block entity guard removed, the cache removed, bleach on a firing that failed, the structure void copy
// dropped from one cloud, ALL_SET back on one tank, the side-by-side signs without the pair's rule, and the lamp signs without
// the other signal. Shared by control.js and control-par.js. Each `from` must match its script exactly once (the control stops on
// any other count): the server script, or the startup script for `file: 'startup'`, or the vent's MBD2 spec for `file: 'spec'`
// (spec-kinetic-vent: vent-all-set moved there with the vent's tank). Mutations are applied with split/join, so a `$` in `to`
// is plain text.
module.exports = function (src, usrc, NL) {
  const m = []
  const add = (name, why, from, to, expect, file) => m.push(file ? { name, file, why, from, to, expect } : { name, why, from, to, expect })
  const T = {
    turns: 'R24 bleach: a firing turns each dyed kind within radius 2',
    stay: 'R24 bleach: glass, glazed terracotta, a metal block',
    plain: 'R24 bleach: already-plain blocks',
    failed: 'R24 bleach: a firing whose write fails',
    table: 'R24 bleach: the table gives bleach { radius: 2 } to R24 alone',
    cache: 'R24 bleach: each block state is matched once and cached',
    list: 'R24 bleach: the server resolves the five GAS_BLEACH entries in order',
    dump: 'R24 bleach: every GAS_BLEACH tag is a block tag in the dump',
    copy: 'replaceable clouds: all 17 cloud blocks call copyPropertiesFrom',
    tanks: 'tanks in Jade:',
    side: 'rig signs: a side-by-side pair that reacts says so',
    lamp: "rig signs: each lamp room names the lamp's other signal"
  }

  // --- Bleaching ---
  add('bleach-radius-3', "R24's bleach radius is 3, so a block at distance 3 bleaches", 'bleach: { radius: 2 }', 'bleach: { radius: 3 }',
    [T.stay, T.table], 'startup')
  add('bleach-cube', 'the scan is a cube, not a sphere: a corner at dx² + dy² = 8 bleaches', '        if (dx * dx + dy * dy + dz * dz > r2) continue' + NL, '',
    [T.stay])
  add('bleach-glass', 'glass is bleachable (an entry for #c:glass_blocks)', "  { from: '#minecraft:wool', to: 'minecraft:white_wool' },", "  { from: '#minecraft:wool', to: 'minecraft:white_wool' }," + NL + "  { from: '#c:glass_blocks', to: 'minecraft:glass' },",
    [T.stay, T.list, T.dump], 'startup')
  add('bleach-no-plain-skip', 'a block already plain is written again', '    idx = (id == b.toId || b.except.indexOf(id) >= 0) ? -2 : i', '    idx = b.except.indexOf(id) >= 0 ? -2 : i',
    [T.plain])
  add('bleach-no-except', 'cattail thatch is no longer excepted, so it turns to a white carpet', ", except: ['biomeswevegone:cattail_thatch_carpet']", '',
    [T.stay, T.list], 'startup')
  add('bleach-no-be-guard', 'a block entity in a bleach tag is bleached (what it held is lost)', "  if (idx >= 0 && typeof st.hasBlockEntity === 'function') {", '  if (false) {',
    [T.stay])
  add('bleach-no-cache', 'no state is cached: every scan tests the tags again', '  GAS_BLEACH_CACHE.put(st, idx)' + NL, '',
    [T.cache])
  add('bleach-on-failed-firing', 'a firing that failed (gasApply returned 0) still bleaches',
    '    if (res == -1) return 3' + NL + '    if (res == 1) {' + NL + '      // Only a firing that happened bleaches (R24), around the reacting cell.' + NL + '      if (r.bleach != null) gasBleach(level, react, r.bleach.radius)' + NL,
    '    if (r.bleach != null) gasBleach(level, react, r.bleach.radius)' + NL + '    if (res == -1) return 3' + NL + '    if (res == 1) {' + NL,
    [T.failed])

  // --- Replaceable clouds and tanks ---
  add('cloud-no-copy-rime', "rime's cloud doesn't copy the structure void's properties (it isn't replaceable)", '      .copyPropertiesFrom(GAS_CLOUD_BASE)', "      [g.key == 'rime' ? 'toString' : 'copyPropertiesFrom'](GAS_CLOUD_BASE)",
    [T.copy], 'startup')
  // spec-kinetic-vent: the vent's tank is an MBD2 trait now; the null side Jade asks with is its capabilityIO.internal.
  add('vent-all-set', "the vent's tank serves no null side (capabilityIO internal NONE in its spec), so Jade sees no tank",
    '"internal": "BOTH"', '"internal": "NONE"',
    [T.tanks], 'spec')

  // --- The rig sign fixes ---
  add('side-sign-no-pair', 'the side-by-side signs never say the pair reacts', "  var pair = gasDebugPairRule(a, b)" + NL + "  gasDebugSetSign(c, () => gasDebugSign(gasDebugGasTitle(a.index) + ' / ' + gasDebugGasTitle(b.index) + ' (side by side)'",
    "  var pair = null" + NL + "  gasDebugSetSign(c, () => gasDebugSign(gasDebugGasTitle(a.index) + ' / ' + gasDebugGasTitle(b.index) + ' (side by side)'",
    [T.side])
  add('lamp-sign-no-others', "the lamp signs say it shows nothing in another gas, though it signals two", '    if (o != gi && d.signals[o] != null) others.push(', '    if (false) others.push(',
    [T.lamp])
  return m
}
