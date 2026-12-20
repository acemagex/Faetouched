// expect none: the suite's script objects used the way the test world's scripts and the pages use them; tsc must accept all of it.
// Each file is wrapped in a function: the fixtures are plain scripts, which share one global scope.
(function () {
  // Heddle: a context with every kind of subject, rules read from script values, an outcome on named outputs
  var ctx = Heddle.context(level).position(pos).position([1, 64, 2]).position(null).actor(player)
    .item(stack).item('minecraft:stone').fluid(fluid)
    .itemSubject('ore', stack).itemSubject('ingot', 'minecraft:iron_ingot').fluidSubject('gas_a', fluid).entitySubject('mob', entity)
    .blockSubject('hearth', [0, 64, 0]).blockSubject('anvil', pos, 'minecraft:anvil[facing=north]')
    .block('minecraft:stone').seed(42).score(0.5).build()
  var rule = Heddle.condition({ type: 'chance', probability: 0.5 })
  var yes = Heddle.test(rule, ctx) === true
  var why = Heddle.reason(rule, ctx)
  var whyText = why === null ? '' : why.toUpperCase()
  var amount = Heddle.value(Heddle.quantity(70), ctx) + 1
  var out = Heddle.outputs().item(stack).item('offspring', stack).fluid('brine', fluid).build()
  var baby = Heddle.apply(Heddle.outcome([{ type: 'sequence', steps: [] }]), ctx, out).item('offspring').orElse(null)
  var at = ctx.position().orElse(null)
  var isBlock = ctx.subject('hearth').map(function (s) { return s.kind().name() == 'BLOCK' || s.kind() === 'BLOCK' }).orElse(false)
  var ready = Heddle.isReady()
  HeddleEvents.registerTypes(function (event) {
    event.condition('mypack:wet', function (c, settings) { return !!settings.sea })
    event.quantity('mypack:depth', function (c, settings) { return c.position().isPresent() ? 3 : 0 })
    event.outcome('mypack:stamp', function (c, outputs, settings) { outputs.items().set(0, stack) })
  })
  HeddleEvents.medium(function (event) {
    event.engine('mypack:gases')
      .emit(function (l, p, s, simulate) { return simulate ? 0 : s.amount })
      .read(function (l, p) { return null })
      .simulating(function (l, p) { return l.shouldTickBlocksAt(p) })
  })

  // Heddle 0.7.0: acting as a player, the arbiter read only, PlayerData read by ID
  var may = Heddle.actions.mayTouch(player, [1, 64, 2], 'break', 'mypack:quarry')
  var mayText = may.passed() ? '' : may.reason().map(function (c) { return c.getString() }).orElse('')
  var broke = Heddle.actions.breakBlock(player, pos, 'mypack:quarry')
  var took = Heddle.actions.breakBlock(player, [1, 64, 2], 'mypack:quarry', { anyTool: true, maxHardness: 5, collectDrops: true })
  var tookText = String(took).indexOf('Broken[') == 0
  // scripts.md's lines, adapted (no console.log or player.give): tell the case by its text, then cast to read it, and
  // walk lists with forEach
  if (String(took).indexOf('Broken[') == 0) {
    /** @type {HeddleBroken} */ (took).drops().forEach(function (dropped) { var n = dropped.getCount() + 1 })
  } else {
    var refusedWhy = /** @type {HeddleRefused} */ (took).reason().getString()
  }
  Heddle.activities.list(player).forEach(function (a) { var line = a.kind() + ' ' + a.key() + (a.paused() ? ' (paused)' : '') })
  var costCase = Heddle.actions.charge(player, 'main_hand', 2, [1, 64, 2], true)
  var costAmount = String(costCase).indexOf('Taken[') == 0 ? /** @type {HeddleChargeTaken} */ (costCase).amount() + 1 : 0
  var wear = String(costCase).indexOf('WouldBreak[') == 0 ? /** @type {HeddleChargeWouldBreak} */ (costCase).remaining() : 0
  var charged = Heddle.actions.charge(player, 'main_hand', 1, pos, true)
  var chargedNoNext = Heddle.actions.charge(player, 'off_hand', 2, null, false)
  var views = Heddle.activities.list(player)
  var firstKey = views.size() > 0 ? views.get(0).key().toUpperCase() : ''
  var ends = views.size() > 0 ? views.get(0).endsAt().orElse(-1) + 1 : 0
  var now = Heddle.activities.clock(player) + 1
  var data = Heddle.playerData(player, 'mypack:charges')

  // Qualia (server object): reads, writes, carry, ingredients, breeding, a quale's shape
  var purity = Qualia.read(stack, 'mypack:purity') + Qualia.read(entity, 'mypack:vigour', level)
  var cut = Qualia.written('minecraft:iron_ingot', 'mypack:cut').length
  var written = Qualia.set(stack, 'mypack:cut', 'clean').copy()
  var fromText = Qualia.set('minecraft:iron_ingot', 'mypack:cut', 'fair').getCount()
  var marked = Qualia.test(fluid, 'mypack:marks', 'has', ['a', 'b'])
  var carried = Qualia.carry('mypack:smelt', { ore: stack, brine: fluid }, [stack, fluid])
  var ingredient = Qualia.ingredient(['minecraft:iron_ingot', '#c:ingots'], { quale: 'mypack:purity', at_least: 90 })
  var sized = Qualia.sizedFluid('minecraft:water', [{ quale: 'mypack:purity', at_least: 80, stored: true }], 250).amount()
  var ran = Qualia.breed(entity, entity, entity, { player: player, seed: 42 }) + Qualia.spawned(entity, { type: 'natural' })
  var quale = Qualia.quale('mypack:purity')
  if (quale !== null) {
    var shape = quale.shape()
    var parsed = shape.parse(70).result().orElse(0)
    var label = shape.parse('fair').isError() ? shape.parse('fair').error().get().message() : ''
    var atLeast = shape.test('at_least', 50).getOrThrow().test(70)
    var replaced = shape.write('replace', 30).getOrThrow().applyAsInt(0)
    var combined = shape.combine({ rule: 'weighted', minShare: 0 }, [{ value: 80, amount: 1 }, { value: 20, amount: 3 }])
    var shown = shape.display('mypack:purity', 70).getString()
  }
  QualiaEvents.entityChanged(function (e) { var moved = e.newValue - e.oldValue; return e.isStored && e.entity.isAlive() })

  // Qualia (startup and client object): the read-only calls and recoloured
  var coat = Qualia.isStored(entity, 'mypack:coat') && Qualia.test(fluid, 'mypack:marks', 'exactly', 'a')
  var texture = Qualia.recoloured('mypack:textures/entity/cow.png', 'hue_shift', 90)
  var tinted = Qualia.recoloured('mypack:textures/entity/cow.png', 'multiply', '#C0C0FF')
})()
