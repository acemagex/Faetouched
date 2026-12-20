// Rig sign mutants (builder-signs, 2026-11-20, B-034 spec-rig-signs): the expect line missing, a product named by its key or a fluid
// by its ID, the settling fluid or the partner's loss left out, the SNBT or JSON escaping removed (all of it, the single quote's
// alone, the JSON level), the printable-ASCII filter removed, a section's signs missing (density, the gear rooms), a blast or
// condition warning dropped, the self-starting warning dropped, line_width dropped, the old label summoned, the label moved, a
// wrong rule number or none, and the density sign using the legends' pair test (which says steam and scalding steam react). All on the
// server script. Shared by control.js and control-par.js. Each `from` must match the script exactly once (the control stops on any
// other count). Mutations are applied with split/join, so a `$` in `to` is plain text.
module.exports = function (src, usrc, NL) {
  const m = []
  const add = (name, why, from, to, expect) => m.push({ name, why, from, to, expect })
  const T = {
    every: 'rig signs: every chamber of the full rig',
    numbered: 'rig signs: every reaction, blast and condition chamber names its gas',
    numbers: "rig signs: the rule numbers are the startup table's",
    r20: "rig signs: R20's chamber names vermilion",
    products: 'rig signs: every rule with a product names it by display name',
    names: 'rig signs: the names are the display names',
    warns: 'rig signs: the blast chambers warn',
    gear: 'rig signs: the gear section says what to try',
    sections: 'rig signs: density, side, solo and permeable signs',
    parses: 'rig signs: every label of the full build parses',
    place: 'rig signs: each label stands where the old label stood',
    hostile: 'rig signs: hostile text survives the escaping',
    label: 'rig build: one centred, tagged label above each chamber'
  }
  const SNBT_RETURN = `  return "'" + json.split(bs).join(bs + bs).split("'").join(bs + "'") + "'"`
  const JSON_LINE = `String(l).replace(/[^ -~]/g, '?').split(bs).join(bs + bs).split('"').join(bs + '"')`
  const REAC_SIGN = "    var sign = gasDebugSign(gasDebugGasTitle(r.gas) + ' + ' + names + ' (' + gasDebugRuleName(r.id) + ')', gasDebugExpect(r, P), gasDebugFirstClause(c.legend))"

  // --- The text ---
  add('sign-no-expect', 'the sign has no Expect line', "  var lines = [String(s.what), 'Expect: ' + s.expect, 'Start: ' + s.start]", "  var lines = [String(s.what), 'Start: ' + s.start]",
    [T.every])
  add('sign-gas-key', 'a gas (a product among them) is named by its key, not its display name', '  return n !== undefined ? String(n) : gasDebugWords(GASES[gi].key)', '  return GASES[gi].key',
    [T.r20, T.products, T.names])
  add('sign-id-not-name', 'a fluid, block or item is named by its ID, not its display name', "  return gasDebugWords(s.substring(s.indexOf(':') + 1))", '  return s',
    [T.r20, T.products, T.names])
  add('sign-no-settle-fluid', 'a settling product never says the fluid it becomes', "    if (st != null) out += ', which settles into a ' + gasDebugTitle(st.fluid) + ' source'" + NL, '',
    [T.r20, T.products])
  add('sign-no-partner-loss', "the partner's loss is left out (R20's reek -2)", "  var other = P != null && r.consumeOther > 0 ? '; the ' + P + ' loses ' + gasDebugLayers(r.consumeOther) : ''", "  var other = ''",
    [T.r20])
  // T.numbered reads the script's own map, so it follows the wrong number; the startup table's comments and R20's check catch it.
  add('sign-rule-number', 'R20 is numbered 21', 'acid_mist: 19, recombination: 20,', 'acid_mist: 19, recombination: 21,',
    [T.numbers, T.r20])
  add('sign-no-rule-number', "a reaction chamber's sign names its rule without the number", "' (' + gasDebugRuleName(r.id) + ')', gasDebugExpect(r, P)", "' (' + r.id + ')', gasDebugExpect(r, P)",
    [T.numbered, T.r20])
  // The side-by-side sign has its own `var pair = gasDebugPairRule(a, b)` since spec-bleach-replace-jade, so the density one is
  // matched with the line after it.
  add('sign-pair-legend-test', "the density sign uses the legends' pair test, which says steam and scalding steam (R19's two partners) react", '  var pair = gasDebugPairRule(a, b)' + NL + "  gasDebugSetSign(c, () => gasDebugSign(gasDebugGasTitle(a.index) + ' / ' + gasDebugGasTitle(b.index) + ' (density)'", '  var pair = rid' + NL + "  gasDebugSetSign(c, () => gasDebugSign(gasDebugGasTitle(a.index) + ' / ' + gasDebugGasTitle(b.index) + ' (density)'",
    [T.sections])

  // --- The escaping ---
  add('sign-no-snbt-escape', 'the SNBT level is not escaped (JSON\'s \\n and any quote reach the summon as they are)', SNBT_RETURN, `  return "'" + json + "'"`,
    [T.parses, T.hostile, T.label])
  add('sign-no-quote-escape', "the single quote is not escaped in SNBT (Sapper's, can't)", SNBT_RETURN, `  return "'" + json.split(bs).join(bs + bs) + "'"`,
    [T.parses, T.hostile, T.label])
  add('sign-no-json-escape', 'the JSON level is not escaped (a backslash or a double quote breaks the component)', JSON_LINE, "String(l).replace(/[^ -~]/g, '?')",
    [T.hostile])
  add('sign-no-filter', 'any character passes (a line break, a tab, non-ASCII, a section sign)', "String(l).replace(/[^ -~]/g, '?')", 'String(l)',
    [T.hostile])

  // --- Missing signs and warnings ---
  add('sign-missing-density', 'the density chambers get no sign (the label stands in)', "  gasDebugSetSign(c, () => gasDebugSign(gasDebugGasTitle(a.index) + ' / ' + gasDebugGasTitle(b.index) + ' (density)'", "  if (false) gasDebugSetSign(c, () => gasDebugSign(gasDebugGasTitle(a.index) + ' / ' + gasDebugGasTitle(b.index) + ' (density)'",
    [T.every, T.sections])
  add('sign-missing-gear-rooms', 'the gear rooms get no sign', '  if (sign != null) gasDebugSetSign(c, sign)' + NL, '',
    [T.every, T.gear])
  add('sign-no-blast-warning', "a reaction chamber's sign drops its blast warning (R2, R16)", REAC_SIGN + NL + '    if (blast != null) sign.warn.push(gasDebugBlastSign(blast))', REAC_SIGN,
    [T.warns])
  add('sign-no-needs', "a condition chamber's sign doesn't say what it needs", '    if (needs != null) sign.warn.push(needs)' + NL + '    if (r.skipUltraWarm)', '    if (r.skipUltraWarm)',
    [T.warns])
  add('sign-no-self-start', "a self-starting condition chamber's sign doesn't say so", '    if (c.selfStarting) sign.warn.push(', '    if (false) sign.warn.push(',
    [T.warns])

  // --- The summon ---
  add('sign-no-line-width', 'the label has no line_width', ",line_width:' + GAS_DEBUG_SIGN_WIDTH + '", '',
    [T.parses, T.place])
  add('sign-old-label', "the label shows the chamber's label, as before", "',text:' + gasDebugSignNbt(gasDebugSignLines(c)) + '}')", "',text:' + gasDebugSignNbt([c.label]) + '}')",
    [T.label, T.parses, T.place])
  add('sign-label-moved', 'the label stands a block higher', '  var y = c.oy + c.h + 2.2', '  var y = c.oy + c.h + 3.2',
    [T.place])
  return m
}
