// The garden to play by hand (/testworld garden, garden.js; issue 124). Whether it plays well is the player's to say;
// this asks Trellis's own rules whether it can be played at all, with the pack's own plants.
//   G1 field   laid with nobody there, the field may be staked from corner to corner
//      begin   the four seeds the command gives may begin a garden on it, and none is a crossbreed that has to be won first
//      steps   what the steps in chat say holds: those two breed a Moonbell for 30 mana, and it wins this tier
var TEST_WORLD_TESTS = typeof TEST_WORLD_TESTS == 'undefined' ? {} : TEST_WORLD_TESTS

TEST_WORLD_TESTS['G1'] = {
  id: 'G1', title: 'A garden to play: the field can be staked and its seeds can win', from: 'issue 124',
  timeout: 20 * 20, expect: 2, watch: false,
  run: function (t) {
    if (!Platform.isLoaded('trellis')) { t.done('skipped', 'Trellis is not loaded'); return }
    var Tool = Java.loadClass('dev.acemagex.trellis.core.world.GardeningTool')
    var Seeds = Java.loadClass('dev.acemagex.trellis.core.world.SeedItem')
    var Data = Java.loadClass('dev.acemagex.trellis.core.world.TrellisData')
    var Begin = Java.loadClass('dev.acemagex.trellis.core.rules.BeginCheck')
    var lab = twLevel(t.server, GP_DIM)
    var a = t.pos(GP_X, GP_Y - 1, GP_Z)
    var b = t.pos(GP_X + GP_SIZE - 1, GP_Y - 1, GP_Z + GP_SIZE - 1)

    var gave = twGardenBuild({ source: t.server.createCommandSourceStack() })
    if (gave != 1) { t.fail('the command answered ' + gave); return }
    t.after(24, function () {
      var stake = Tool.stakeProblem(lab, a, b)
      t.row('field', stake == null ? 'pass' : 'fail', stake == null ? GP_SIZE + ' by ' + GP_SIZE + ' may be staked' : 'refused: ' + stake)

      var data = Data.get()
      var brought = GP_SEEDS.map(function (s) { return String(Seeds.species(Item.of('trellis:seed[trellis:species="' + s + '"]'))) })
      var four = new (Java.loadClass('java.util.ArrayList'))()
      brought.forEach(function (s) { four.add(s) })
      var check = Begin.check(four, GP_SIZE, GP_SIZE, data)
      var locked = brought.some(function (s) { return data.pairs().isCrossbreed(s) })
      t.row('begin', check.ok() && !locked ? 'pass' : 'fail', check.ok() ? 'tier ' + check.plan().tier() + (locked ? ', but one is a crossbreed' : '') : 'refused: ' + check.refused() + ' for ' + brought.join(', '))

      var child = data.pairs().child('faetouched:dewcap', 'faetouched:glimmerbean')
      var bred = child.isPresent() ? String(child.get()) : 'nothing'
      var price = child.isPresent() ? Number(data.settings().prices().brushPerDifficulty()) * Number(data.species(bred).get().difficulty()) : -1
      var rounds = check.ok() ? Number(check.plan().tierDef().rounds()) : -1
      t.row('steps', bred == 'faetouched:moonbell' && price == 30 && rounds == 1 ? 'pass' : 'fail', 'a Dewcap and a Glimmerbean breed ' + bred + ' for ' + price + ' mana; rounds to grow: ' + rounds)
      t.fromRows('A garden to play')
    })
  }
}
