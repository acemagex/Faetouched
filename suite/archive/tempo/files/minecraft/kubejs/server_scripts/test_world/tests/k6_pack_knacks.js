// The pack's own knacks (B-127; knowledge/apis/suite-knack.md, "Phase 2a in segments", segment 5): Momentum, Surge and
// Tempo striking on the pickaxe tool type faetouched:pickaxe (data/faetouched/knack/), and the Knack Swapper
// (startup_scripts/ and server_scripts/faetouched_knack.js). Unlike K1 to K5's test knacks these are real pack data and
// load without any switch. The settings and the cost amounts are read from each loaded knack file, so tuning a number
// in play does not break a row (a cost rewritten as a different kind of rule would). The swap rows go through the server's own use of the off-hand item. The rows that mine, activate and
// strike need a stand-in Knack counts as a player, so they need -Dknack.test=true and -Dheddle.test=true (skipped
// without). Under -Dknack.test=true, K4's test tool type faetouched:k_pick (order -999) would take every pickaxe: K6
// marks its own with the test quale faetouched:a_purity, which k_pick excludes.
//   loaded       the three knacks and the pickaxe tool type load; nothing of the pack's is refused or warned about
//   resolves     a pickaxe is of faetouched:pickaxe, whose active slot allows the three in order
//   swap cycles  four uses of the swapper: momentum, surge, tempo, momentum (no empty step)
//   swap needs   a main hand that is no tool (a stick; a shovel is a tool of K1's test type) is left alone
//   swap hand    the swapper used from the main hand changes nothing
//   momentum     mining raises the speed to the top and a block above 2 costs a point more; stopping drops it
//   surge        a press starts the run: the speed, the activation cost, the cooldown; it runs out. Its press lands on
//                a block in a chunk the stand-in never loaded, which Stint 0.3.0 swallowed (B-167) and Heddle 0.11.1 and
//                Stint 0.3.1 leave to Knack (B-168): the press stays where it is, as that fix's test; K3's "loaded press"
//                row covers a real player's case
//   tempo        a press starts the beat; a hit on it breaks stone; a second press ends it
//   tempo orphan B-138, the author's case: the run outlives its deleted pickaxe; a fresh one reaches nothing until three
//                swaps bring Tempo, then the same run strikes through it; /knack end ends it
//   tempo fresh ends  B-157: a fresh pickaxe's right-click with the running mode's note ends it
//   tempo tool gone   B-157: with nothing carrying it the mode is still on halfway through the file's tool_gone_seconds
//                     and ended after it
var TEST_WORLD_TESTS = typeof TEST_WORLD_TESTS == 'undefined' ? {} : TEST_WORLD_TESTS

var K6_END = null
var K6_SEEN = { ended: [] }
if (Platform.isLoaded('knack') && Java.loadClass('java.lang.Boolean').getBoolean('knack.test')) {
  try {
    KnackEvents.ended(function (e) { if (String(e.player.getGameProfile().getName()) == 'k6_player') K6_SEEN.ended.push(String(e.knack) + ' ' + String(e.reason)) })
  } catch (err) {
    console.error('[testworld] K6: could not listen to KnackEvents: ' + err)
  }
}

TEST_WORLD_TESTS['K6'] = {
  id: 'K6',
  title: 'The pack\'s knacks: Momentum, Surge and Tempo striking, the pickaxe tool type and the swapper',
  from: 'systems suite phase 2a, segment 5 (B-127)',
  timeout: 40 * 20,
  expect: 30,
  cleanup: function (t) {
    if (K6_END != null) { try { K6_END() } catch (err) { console.error('[testworld] K6: cleanup: ' + err) } }
  },
  run: function (t) {
    if (!Platform.isLoaded('knack')) { t.done('skipped', 'Knack is not installed'); return }
    var Bool = Java.loadClass('java.lang.Boolean')
    var testRun = Bool.getBoolean('knack.test')
    var KnackMod = Java.loadClass('dev.acemagex.knack.Knack')
    var HeddleApi = Java.loadClass('dev.acemagex.heddle.api.HeddleApi')
    var server = Java.loadClass('net.neoforged.neoforge.server.ServerLifecycleHooks').getCurrentServer()
    var level = server.overworld()
    var ResourceLocation = Java.loadClass('net.minecraft.resources.ResourceLocation')
    var BlockPos = Java.loadClass('net.minecraft.core.BlockPos')
    var InteractionHand = Java.loadClass('net.minecraft.world.InteractionHand')
    var GameType = Java.loadClass('net.minecraft.world.level.GameType')
    var ItemStack = Java.loadClass('net.minecraft.world.item.ItemStack')
    var Items = Java.loadClass('net.minecraft.world.item.Items')
    var Blocks = Java.loadClass('net.minecraft.world.level.block.Blocks')
    var List = Java.loadClass('java.util.List')
    var JsonParser = Java.loadClass('com.google.gson.JsonParser')
    var RuleContext = Java.loadClass('dev.acemagex.heddle.api.RuleContext')
    var Outputs = Java.loadClass('dev.acemagex.heddle.api.Outputs')
    var FakePlayerFactory = Java.loadClass('net.neoforged.neoforge.common.util.FakePlayerFactory')
    var GameProfile = Java.loadClass('com.mojang.authlib.GameProfile')
    var UUID = Java.loadClass('java.util.UUID')
    var rules = HeddleApi.rules(server.registryAccess())
    var fake = FakePlayerFactory.get(level, new GameProfile(UUID.fromString('00000000-0000-0000-0000-0000000000c6'), 'k6_player'))
    function id(s) { return ResourceLocation.parse(s) }
    var MOMENTUM = id('faetouched:momentum')
    var SURGE = id('faetouched:surge')
    var TEMPO = id('faetouched:tempo')
    var PICKAXE = id('faetouched:pickaxe')
    var ORDER = ['faetouched:momentum', 'faetouched:surge', 'faetouched:tempo']

    // a KubeJS class filter refuses LogicalSide, so the server side is passed by name (as K1)
    var set = null
    var sideError = ''
    ;['server', 'SERVER'].forEach(function (name) {
      if (set != null) return
      try { set = KnackMod.definitions().get(name) } catch (err) { sideError += name + ': ' + err + '; ' }
    })
    if (set == null) { t.done('error', 'could not read the server\'s knack set: ' + sideError); return }

    function check(name, fn, describe) {
      var got
      try { got = fn() } catch (err) { t.row(name, 'error', 'threw ' + err); return }
      t.log(name + ': ' + got)
      t.row(name, got === true ? 'pass' : 'fail', describe + (got === true ? '' : ' (got ' + got + ')'))
    }
    function applyTo(rule, stack) {
      var out = Outputs.ofItems(List.of(stack))
      rules.outcome(JsonParser.parseString(JSON.stringify(rule))).getOrThrow().apply(RuleContext.of(level).item(stack).build(), out)
      return out.items().get(0)
    }
    // an iron pickaxe the pack's tool type takes: marked while the test switch generates k_pick, plain otherwise
    function pickaxe() {
      var stack = new ItemStack(Items.IRON_PICKAXE)
      return testRun ? applyTo({ type: 'qualia:set_quale', quale: 'faetouched:a_purity', value: 1 }, stack) : stack
    }
    function held() { return fake.getItemInHand(InteractionHand.MAIN_HAND) }
    function hold(stack) { fake.setItemInHand(InteractionHand.MAIN_HAND, stack); return stack }
    function activeKnack(stack) {
      var slots = Knack.slots(stack)
      for (var i = 0; i < slots.size(); i++) if (String(slots.get(i).slot) == 'active') return slots.get(i).knack == null ? null : String(slots.get(i).knack)
      return 'no active slot'
    }
    function useSwapper(hand) {
      fake.setItemInHand(hand, Item.of('faetouched:knack_swapper'))
      var result = fake.gameMode.useItem(fake, level, fake.getItemInHand(hand), hand)
      fake.stopUsingItem()
      return result
    }

    check('loaded', function () {
      var wrong = []
      ORDER.forEach(function (knack) { if (set.knack(id(knack)).isEmpty()) wrong.push(knack + ' is not loaded') })
      if (set.toolType(PICKAXE).isEmpty()) wrong.push('faetouched:pickaxe is not loaded')
      set.refused().keySet().forEach(function (key) {
        if (String(key.getNamespace()) == 'faetouched' && String(key) != 'faetouched:k_broken') wrong.push('refused ' + key + ': ' + set.refused().get(key))
      })
      set.warnings().forEach(function (w) {
        var text = String(w)
        ORDER.concat(['faetouched:pickaxe']).forEach(function (ours) { if (text.indexOf(ours) >= 0) wrong.push('warned: ' + text) })
      })
      return wrong.length == 0 ? true : wrong.join('; ')
    }, 'faetouched:momentum, surge and tempo and the tool type faetouched:pickaxe load, with nothing of theirs refused or warned about')

    check('resolves', function () {
      var stack = pickaxe()
      var type = Knack.toolType(stack)
      var allowed = Knack.allowed(stack, 'active')
      var got = []
      for (var i = 0; i < allowed.size(); i++) got.push(String(allowed.get(i)))
      return String(type) == 'faetouched:pickaxe' && got.join() == ORDER.join() && activeKnack(stack) === null
        ? true : 'tool type ' + type + ', allowed ' + got + ', carries ' + activeKnack(stack)
    }, 'an iron pickaxe is of faetouched:pickaxe, empty at first, its active slot allowing momentum, surge, tempo')

    fake.setPos(104.5, 150, 2.5)
    fake.setGameMode(GameType.SURVIVAL)

    check('swap cycles', function () {
      hold(pickaxe())
      var seen = []
      for (var i = 0; i < 4; i++) {
        useSwapper(InteractionHand.OFF_HAND)
        seen.push(activeKnack(held()))
      }
      var want = ORDER.concat([ORDER[0]])
      return seen.join() == want.join() ? true : 'after each use: ' + seen
    }, 'each use of the swapper in the off hand moves the main-hand pickaxe on: momentum, surge, tempo, momentum')

    check('swap needs', function () {
      var before = hold(new ItemStack(Items.STICK)).copy()
      useSwapper(InteractionHand.OFF_HAND)
      return ItemStack.matches(before, held()) ? true : 'main hand now ' + held() + ' ' + held().getComponentsPatch()
    }, 'with no pickaxe in the main hand the swapper changes nothing')

    check('swap hand', function () {
      fake.setItemInHand(InteractionHand.OFF_HAND, pickaxe())
      useSwapper(InteractionHand.MAIN_HAND)
      var off = fake.getItemInHand(InteractionHand.OFF_HAND)
      return activeKnack(off) === null && held().getItem() == Item.of('faetouched:knack_swapper').getItem()
        ? true : 'off hand carries ' + activeKnack(off) + ', main hand ' + held()
    }, 'used from the main hand it changes no stack')
    fake.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY)
    fake.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY)

    if (!testRun || !Bool.getBoolean('heddle.test')) {
      ;['momentum', 'surge', 'tempo', 'tempo orphan', 'tempo fresh ends', 'tempo tool gone'].forEach(function (name) {
        t.row(name, 'skipped', 'the server needs -Dknack.test=true and -Dheddle.test=true for a stand-in to mine and activate')
      })
      t.fromRows()
      return
    }

    var Hit = Java.loadClass('dev.acemagex.heddle.timed.TimedPayloads$Hit')
    var Impl = Java.loadClass('dev.acemagex.heddle.timed.TimedInputsImpl')
    var Service = Java.loadClass('dev.acemagex.heddle.input.UnusedUseService')
    var Payload = Java.loadClass('dev.acemagex.heddle.input.UnusedUsePayload')
    var Kind = Java.loadClass('dev.acemagex.heddle.input.UnusedUsePayload$Kind')
    var Direction = Java.loadClass('net.minecraft.core.Direction')
    var Vec3 = Java.loadClass('net.minecraft.world.phys.Vec3')
    var CompoundTag = Java.loadClass('net.minecraft.nbt.CompoundTag')
    var HashMap = Java.loadClass('java.util.HashMap')
    var Attributes = Java.loadClass('net.minecraft.world.entity.ai.attributes.Attributes')
    var NeoForge = Java.loadClass('net.neoforged.neoforge.common.NeoForge')
    var LivingDeathEvent = Java.loadClass('net.neoforged.neoforge.event.entity.living.LivingDeathEvent')
    var PlayerTickPost = Java.loadClass('net.neoforged.neoforge.event.tick.PlayerTickEvent$Post')
    var LeftClick = Java.loadClass('net.neoforged.neoforge.event.entity.player.PlayerInteractEvent$LeftClickBlock')
    var Action = Java.loadClass('net.neoforged.neoforge.event.entity.player.PlayerInteractEvent$LeftClickBlock$Action')
    var BreakRequest = Java.loadClass('dev.acemagex.heddle.api.BreakRequest')
    var SpeedGuard = Java.loadClass('dev.acemagex.knack.behaviour.speed.SpeedGuard')
    var acts = HeddleApi.activities()
    var timed = Impl.instance()
    var service = Service.instance()
    var running = KnackMod.running()
    var PlayerActions = HeddleApi.actions()
    var stone = Blocks.STONE.defaultBlockState()
    var near = new BlockPos(104, 150, 0)
    var stonePos = new BlockPos(104, 150, 4)
    var tick = 500000
    var nanos = 0
    function later(ms) { nanos += ms * 1000000; return nanos }

    function clean() {
      fake.setGameMode(GameType.SURVIVAL)
      NeoForge.EVENT_BUS.post(new LivingDeathEvent(fake, level.damageSources().generic()))
      acts.list(fake).forEach(function (v) { acts.get(fake, v.kind(), v.key()).ifPresent(function (a) { a.end() }) })
      ;[MOMENTUM, SURGE, TEMPO].forEach(function (knack) { running.clearCooldown(fake, knack) })
      fake.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY)
      fake.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY)
      NeoForge.EVENT_BUS.post(new PlayerTickPost(fake))
    }
    K6_END = clean
    clean()

    function carrying(knack) { return hold(applyTo({ type: 'knack:grant', knack: String(knack) }, pickaxe())) }
    function postTick() { NeoForge.EVENT_BUS.post(new PlayerTickPost(fake)) }
    function click(action, pos) { NeoForge.EVENT_BUS.post(new LeftClick(fake, pos, Direction.UP, action)) }
    function modifier(knack) {
      var m = fake.getAttribute(Attributes.BLOCK_BREAK_SPEED).getModifier(SpeedGuard.modifierId(knack))
      return m == null ? 0 : m.amount() + 1
    }
    function speed() { return fake.getDigSpeed(stone, near) }
    function press(knack) {
      var notes = new HashMap()
      // the note Knack's client sends (Activation.noteFor, one long since Knack 0.3.0 on Heddle 0.9.0), built with Knack's
      // own code as before (B-129); a note that came back changed from its trip through the script (a long held as a
      // double would lose its low bits) is reported, so a row never passes on a note the client would not send
      var Activation = Java.loadClass('dev.acemagex.knack.act.Activation')
      notes.put(id('knack:activate'), Activation.noteFor('active', id(String(knack))))
      if (!Activation.agrees(notes.get(id('knack:activate')), 'active', id(String(knack)))) console.error('[testworld] the knack:activate note changed on its way through the script')
      tick += 40
      return service.receive(fake, new Payload(Kind.BLOCK, near, Direction.SOUTH, Vec3.atCenterOf(near), 0, fake.getInventory().selected, false, notes), tick)
    }
    function settings(knack) { return set.knack(knack).get().settings() }
    // the file's cost amount, as the server accepted it
    function costAmount(knack) { return set.knack(knack).get().source().get('cost').get('amount') }
    function close(a, b) { return Math.abs(a - b) < 0.001 }
    function ticks(n, next) {
      var i = 0
      function step() {
        postTick()
        i++
        if (i < n) t.after(1, step); else next()
      }
      step()
    }

    // Knack's 10-tick margin after the stand-in's last stack, before the first row
    t.after(12, momentum)

    function momentum() {
      var s = settings(MOMENTUM)
      var pick = carrying(MOMENTUM)
      postTick()
      var base = speed()
      click(Action.START, near)
      ticks(s.rampTicks() + 4, function () {
        var top = running.data(fake, MOMENTUM).getDouble('step')
        var topSpeed = speed()
        var at = new BlockPos(104, 150, 6)
        level.setBlock(at, stone, 3)
        var before = held().getDamageValue()
        PlayerActions.breakBlock(fake, at, BreakRequest.of(id('faetouched:k6_break')).anyDistance())
        var worn = held().getDamageValue() - before
        click(Action.ABORT, near)
        ticks(s.graceTicks() + 14, function () {
          check('momentum', function () {
            // the file's per-block cost: its amount while the speed is above its threshold (the game takes 1 of its own)
            var cost = costAmount(MOMENTUM)
            var above = cost.get('condition').get('right').getAsDouble()
            var wantWorn = 1 + (s.max() > above ? cost.get('then').getAsInt() : 0)
            return close(top, s.max()) && close(topSpeed, s.max() * base) && worn == wantWorn && modifier(MOMENTUM) == 0 && close(speed(), base)
              ? true : 'top step ' + top + ' of ' + s.max() + ', speed ' + topSpeed + ' over base ' + base + ', a block wore ' + worn
                + ' (want ' + wantWorn + '), after stopping the modifier ' + modifier(MOMENTUM) + ' and speed ' + speed()
          }, 'mining raises the speed to the file\'s top, a block above 2 wears one point more, and stopping drops it after the grace window')
          surge()
        })
      })
    }

    function surge() {
      clean()
      var s = settings(SURGE)
      var mark = K6_SEEN.ended.length
      carrying(SURGE)
      postTick()
      var base = speed()
      var wear = held().getDamageValue()
      var clockAt = acts.clock(fake)
      press(SURGE)
      postTick()
      var run = running.run(fake, SURGE).isPresent()
      var during = speed()
      var cooldown = running.cooldownUntil(fake, SURGE) - clockAt
      var cost = held().getDamageValue() - wear
      // the stated duration, Knack's 10-tick margin and a few more
      t.after(s.durationTicks() + 14, function () {
        acts.onTick(fake)
        postTick()
        check('surge', function () {
          var whole = s.durationTicks() + s.cooldownTicks()
          var ranOut = K6_SEEN.ended.slice(mark).indexOf('faetouched:surge RAN_OUT') >= 0
          var want = costAmount(SURGE).getAsInt()
          return run && close(during, s.multiplier() * base) && cost == want && cooldown >= whole && cooldown <= whole + 1
            && running.run(fake, SURGE).isEmpty() && ranOut && close(speed(), base)
            ? true : 'run ' + run + ', speed ' + during + ' over base ' + base + ', cost ' + cost + ', cooldown ' + cooldown + ' (want ' + whole + ')'
              + ', run left ' + running.run(fake, SURGE).isPresent() + ', ended ' + K6_SEEN.ended.slice(mark) + ', speed after ' + speed()
        }, 'a press starts the burst (the file\'s multiplier, activation cost and cooldown), and it runs out')
        tempo()
      })
    }

    function input() {
      var all = HeddleApi.timedInputs().all(fake)
      for (var i = 0; i < all.size(); i++) if (String(all.get(i).kind()) == 'knack:timed_strike') return all.get(i)
      return null
    }

    function tempo() {
      clean()
      var s = settings(TEMPO)
      var mark = K6_SEEN.ended.length
      carrying(TEMPO)
      postTick()
      level.setBlock(stonePos, stone, 3)
      press(TEMPO)
      var started = running.run(fake, TEMPO).isPresent() && input() != null && input().spec().beat().periodTicks() == s.period()
      // the first beat falls one period after the start
      t.after(Math.ceil(s.period()) + 1, function () {
        check('tempo', function () {
          if (!started) return 'no run or input at the file\'s period'
          var before = held().getDamageValue()
          var why = timed.receiveHit(fake, new Hit(timed.wireOf(input()), 1, 0.5, stonePos, Direction.UP), later(400))
          var broken = level.getBlockState(stonePos).isAir()
          var worn = held().getDamageValue() - before
          press(TEMPO)
          var ended = K6_SEEN.ended.slice(mark).indexOf('faetouched:tempo ACTIVATED_AGAIN') >= 0
          return why == null && broken && worn == 1 + costAmount(TEMPO).getAsInt() && running.run(fake, TEMPO).isEmpty() && input() == null && ended
            ? true : 'refused ' + why + ', broken ' + broken + ', worn ' + worn + ', run left ' + running.run(fake, TEMPO).isPresent() + ', ended ' + K6_SEEN.ended.slice(mark)
        }, 'a press starts the beat at the file\'s period; a hit on it breaks stone for the strike\'s point and the game\'s; a second press ends it')
        orphan()
      })
    }

    // B-138, the author's case: Tempo striking on, its pickaxe deleted, a fresh pickaxe right-clicked (nothing), the
    // swapper used until the fresh pickaxe carries Tempo (the same run then strikes through it), and /knack end
    function orphan() {
      clean()
      var mark = K6_SEEN.ended.length
      carrying(TEMPO)
      postTick()
      press(TEMPO)
      var started = running.run(fake, TEMPO).isPresent() && input() != null
      var wire = started ? timed.wireOf(input()) : -1
      hold(ItemStack.EMPTY)                       // the pickaxe deleted
      postTick()
      var alive = running.run(fake, TEMPO).isPresent()
      hold(pickaxe())                             // a fresh pickaxe: no knack on it at all
      postTick()
      var fresh = activeKnack(held())
      // a real client sends no knack:activate note from a tool with no active knack, so the server's report has none
      tick += 40
      // null: Heddle posted the report (the click got through), and no knack took it (the run is left as it was)
      var posted = service.receive(fake, new Payload(Kind.BLOCK, near, Direction.SOUTH, Vec3.atCenterOf(near), 0, fake.getInventory().selected, false, new HashMap()), tick)
      var aliveAfterClick = running.run(fake, TEMPO).isPresent()
      var refusedFresh = timed.receiveHit(fake, new Hit(wire, 2, 0.5, stonePos, Direction.UP), later(400))
      var swaps = []
      for (var i = 0; i < 3; i++) { useSwapper(InteractionHand.OFF_HAND); swaps.push(activeKnack(held())) }
      fake.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY)
      postTick()
      var sameRun = input() != null && timed.wireOf(input()) == wire
      level.setBlock(stonePos, stone, 3)
      t.after(Math.ceil(settings(TEMPO).period()) * 2 + 1, function () {
        check('tempo orphan', function () {
          // beat 1: two periods and a tick in, the ledger is at beat 1 and takes up to beat 2 (so beat 3 is beyond the next
          // beat); beat 1 is still open: unresolved, since results fall only on the stand-in's player tick, which the row posts
          // by hand and last posted at the run's start, and unspent, since the fresh pickaxe's hit on beat 2 was refused
          // before the ledger
          var why = timed.receiveHit(fake, new Hit(wire, 1, 0.5, stonePos, Direction.UP), later(800))
          var broken = level.getBlockState(stonePos).isAir()
          var server = level.getServer()
          server.getCommands().performPrefixedCommand(fake.createCommandSourceStack(), 'knack end faetouched:tempo')
          var ended = K6_SEEN.ended.slice(mark).indexOf('faetouched:tempo STOPPED') >= 0
          return started && alive && fresh === null && posted == null && aliveAfterClick && refusedFresh == 'not engaged'
            && swaps.join(',') == 'faetouched:momentum,faetouched:surge,faetouched:tempo' && sameRun && why == null && broken
            && running.run(fake, TEMPO).isEmpty() && ended
            ? true : 'started ' + started + ', alive after the delete ' + alive + ', fresh pickaxe carries ' + fresh + ', the click ' + (posted == null ? 'posted' : 'dropped: ' + posted) + ', alive after the click ' + aliveAfterClick
              + ', a hit with the fresh pickaxe ' + refusedFresh + ', swaps ' + swaps.join(',') + ', the same run ' + sameRun + ', a hit after ' + why
              + ', broken ' + broken + ', run left after /knack end ' + running.run(fake, TEMPO).isPresent() + ', ended ' + K6_SEEN.ended.slice(mark)
        }, 'the author\'s case: a run outlives its deleted pickaxe; a fresh pickaxe carries no knack, so a click with no knack note reaches nothing and a hit is not engaged; three swaps bring Tempo, and the same run strikes through the new pickaxe; /knack end ends it')
        freshEnds()
      })
    }

    // B-157, the author's answer: a fresh tool does not join a running mode, and a right-click with it ends the mode.
    // Since 0.3.2 Knack's client sends the running mode's note from a fresh pickaxe (KnackClient.runningElsewhere); the
    // row sends that same note, built with Knack's own code
    function freshEnds() {
      clean()
      var mark = K6_SEEN.ended.length
      carrying(TEMPO)
      postTick()
      press(TEMPO)
      var started = running.run(fake, TEMPO).isPresent()
      hold(pickaxe())                             // a fresh pickaxe: no knack on it
      postTick()
      var fresh = activeKnack(held())
      var Activation = Java.loadClass('dev.acemagex.knack.act.Activation')
      var notes = new HashMap()
      notes.put(id('knack:activate'), Activation.noteFor('active', TEMPO))
      tick += 40
      var posted = service.receive(fake, new Payload(Kind.BLOCK, near, Direction.SOUTH, Vec3.atCenterOf(near), 0, fake.getInventory().selected, false, notes), tick)
      var ended = K6_SEEN.ended.slice(mark).indexOf('faetouched:tempo ACTIVATED_AGAIN') >= 0
      check('tempo fresh ends', function () {
        return started && fresh === null && posted == null && running.run(fake, TEMPO).isEmpty() && input() == null && ended
          ? true : 'started ' + started + ', fresh pickaxe carries ' + fresh + ', the click ' + (posted == null ? 'posted' : 'dropped: ' + posted)
            + ', run left ' + running.run(fake, TEMPO).isPresent() + ', beat left ' + (input() != null) + ', ended ' + K6_SEEN.ended.slice(mark)
      }, 'B-157: Tempo on, a fresh pickaxe\'s right-click with the mode\'s note ends the mode (ACTIVATED_AGAIN) and its beat')
      toolGone()
    }

    // B-157, the author's answer: a running mode whose tool is gone for good ends after tool_gone_seconds (read from
    // Tempo's file; the row needs it above 0) with nothing carrying it. The row looks as the server does once a second
    // (ToolGone.tick, public for this: the stand-in is not ticked by the server) and the player's clock moves with the game
    function toolGone() {
      clean()
      var mark = K6_SEEN.ended.length
      var ToolGone = Java.loadClass('dev.acemagex.knack.behaviour.strike.ToolGone')
      var seconds = settings(TEMPO).toolGoneSeconds()
      carrying(TEMPO)
      postTick()
      press(TEMPO)
      var started = running.run(fake, TEMPO).isPresent()
      hold(ItemStack.EMPTY)                       // the pickaxe gone: nothing the stand-in keeps carries Tempo
      ToolGone.tick(fake)                         // the count starts
      t.after(seconds * 10, function () {
        ToolGone.tick(fake)
        var aliveHalfway = running.run(fake, TEMPO).isPresent()
        t.after(seconds * 10 + 2, function () {
          ToolGone.tick(fake)
          var ended = K6_SEEN.ended.slice(mark).indexOf('faetouched:tempo STOPPED') >= 0
          check('tempo tool gone', function () {
            return seconds > 0 && started && aliveHalfway && running.run(fake, TEMPO).isEmpty() && input() == null && ended
              ? true : 'seconds ' + seconds + ', started ' + started + ', alive halfway ' + aliveHalfway + ', run left ' + running.run(fake, TEMPO).isPresent()
                + ', beat left ' + (input() != null) + ', ended ' + K6_SEEN.ended.slice(mark)
          }, 'B-157: Tempo on, its pickaxe gone: still on halfway through the file\'s tool_gone_seconds, ended (STOPPED) with its beat after it')
          t.fromRows()
        })
      })
    }
  }
}
