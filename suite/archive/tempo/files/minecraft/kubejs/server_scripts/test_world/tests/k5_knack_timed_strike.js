// Knack 0.2.0's timed strike on the server (B-126; suite/knack/docs/testing.md, K5). Its test knack faetouched:k_strike is
// pack data under faetouched:, generated here ONLY when the server runs with -Dknack.test=true (the test pickaxe tool type
// faetouched:k_pick is K4's). A headless server has no client to judge presses, so the rows play the client's part as
// H16 does: a hit goes to Heddle's server checks (TimedInputsImpl.receiveHit), mining is posted as LeftClickBlock.
// Activation goes through Heddle's unused right-click (as K3). On a stand-in of K5's own, k5_player, started clean (a
// posted death ends its mode and beat, its cooldowns are cleared) after Knack's margin.
//   on              a press starts the mode and a running timed input knack:timed_strike that suppresses mining, on a
//                   beat of 8 and 2, with the file's cue colour in its data
//   applies         stone yes and dirt no (the tool) with an iron pickaxe; with a diamond pickaxe obsidian no (the
//                   hardness limit, 5) and stone yes; bedrock no
//   engaged         another item held: not engaged; the pickaxe back: engaged
//   suppressed      LeftClickBlock START is cancelled on stone, not on dirt
//   hit breaks      a hit at stone inside the window breaks it and wears the pickaxe by 2 (the strike's 1, the game's 1)
//   would break     with the pickaxe's last points at stake, a hit breaks nothing and takes nothing
//   off             a second press ends the mode (ACTIVATED_AGAIN) and its timed input
var TEST_WORLD_TESTS = typeof TEST_WORLD_TESTS == 'undefined' ? {} : TEST_WORLD_TESTS

var K5_SEEN = { ended: [] }
var K5_END = null
if (Platform.isLoaded('knack') && Java.loadClass('java.lang.Boolean').getBoolean('knack.test')) {
  ServerEvents.generateData('after_mods', function (event) {
    event.json('faetouched:knack/knack/k_strike', { format: 1, behaviour: 'knack:timed_strike',
      settings: { period_ticks: 8, window_ticks: 2, max_hardness: 5 }, cost: { when: 'strike', amount: 1 }, cues: { fade_to: '#0000FF' } })
  })
  try {
    KnackEvents.ended(function (e) { if (String(e.player.getGameProfile().getName()) == 'k5_player') K5_SEEN.ended.push(String(e.knack) + ' ' + String(e.reason)) })
  } catch (err) {
    console.error('[testworld] K5: could not listen to KnackEvents: ' + err)
  }
}

TEST_WORLD_TESTS['K5'] = {
  id: 'K5',
  title: 'Knack 0.2.0: the timed strike, its beat, what it may break, a hit and its cost',
  from: 'systems suite phase 2a, segment 4 (B-126)',
  timeout: 20 * 20,
  expect: 2,
  cleanup: function (t) {
    if (K5_END != null) { try { K5_END() } catch (err) { console.error('[testworld] K5: cleanup: ' + err) } }
  },
  run: function (t) {
    if (!Platform.isLoaded('knack')) { t.done('skipped', 'Knack is not installed'); return }
    var KnackMod = Java.loadClass('dev.acemagex.knack.Knack')
    var Bool = Java.loadClass('java.lang.Boolean')
    if (!Bool.getBoolean('knack.test') || !Bool.getBoolean('heddle.test')) { t.done('skipped', 'the server needs -Dknack.test=true and -Dheddle.test=true'); return }
    var server = Java.loadClass('net.neoforged.neoforge.server.ServerLifecycleHooks').getCurrentServer()
    var level = server.overworld()
    var HeddleApi = Java.loadClass('dev.acemagex.heddle.api.HeddleApi')
    var Impl = Java.loadClass('dev.acemagex.heddle.timed.TimedInputsImpl')
    var Hit = Java.loadClass('dev.acemagex.heddle.timed.TimedPayloads$Hit')
    var TimedState = Java.loadClass('dev.acemagex.heddle.api.TimedState')
    var TimedTarget = Java.loadClass('dev.acemagex.heddle.api.TimedTarget')
    var Service = Java.loadClass('dev.acemagex.heddle.input.UnusedUseService')
    var Payload = Java.loadClass('dev.acemagex.heddle.input.UnusedUsePayload')
    var Kind = Java.loadClass('dev.acemagex.heddle.input.UnusedUsePayload$Kind')
    var StrikeHandler = Java.loadClass('dev.acemagex.knack.behaviour.strike.StrikeHandler')
    var BlockPos = Java.loadClass('net.minecraft.core.BlockPos')
    var Direction = Java.loadClass('net.minecraft.core.Direction')
    var Vec3 = Java.loadClass('net.minecraft.world.phys.Vec3')
    var CompoundTag = Java.loadClass('net.minecraft.nbt.CompoundTag')
    var HashMap = Java.loadClass('java.util.HashMap')
    var ResourceLocation = Java.loadClass('net.minecraft.resources.ResourceLocation')
    var GameType = Java.loadClass('net.minecraft.world.level.GameType')
    var InteractionHand = Java.loadClass('net.minecraft.world.InteractionHand')
    var ItemStack = Java.loadClass('net.minecraft.world.item.ItemStack')
    var Items = Java.loadClass('net.minecraft.world.item.Items')
    var Blocks = Java.loadClass('net.minecraft.world.level.block.Blocks')
    var List = Java.loadClass('java.util.List')
    var JsonParser = Java.loadClass('com.google.gson.JsonParser')
    var RuleContext = Java.loadClass('dev.acemagex.heddle.api.RuleContext')
    var Outputs = Java.loadClass('dev.acemagex.heddle.api.Outputs')
    var NeoForge = Java.loadClass('net.neoforged.neoforge.common.NeoForge')
    var LivingDeathEvent = Java.loadClass('net.neoforged.neoforge.event.entity.living.LivingDeathEvent')
    var LeftClick = Java.loadClass('net.neoforged.neoforge.event.entity.player.PlayerInteractEvent$LeftClickBlock')
    var Action = Java.loadClass('net.neoforged.neoforge.event.entity.player.PlayerInteractEvent$LeftClickBlock$Action')
    var FakePlayerFactory = Java.loadClass('net.neoforged.neoforge.common.util.FakePlayerFactory')
    var GameProfile = Java.loadClass('com.mojang.authlib.GameProfile')
    var UUID = Java.loadClass('java.util.UUID')
    var acts = HeddleApi.activities()
    var timed = Impl.instance()
    var service = Service.instance()
    var running = KnackMod.running()
    var rules = HeddleApi.rules(server.registryAccess())
    var fake = FakePlayerFactory.get(level, new GameProfile(UUID.fromString('00000000-0000-0000-0000-0000000000c5'), 'k5_player'))
    function id(s) { return ResourceLocation.parse(s) }
    var STRIKE = id('faetouched:k_strike')
    var near = new BlockPos(88, 150, 0)
    var stonePos = new BlockPos(88, 150, 4)
    var dirtPos = new BlockPos(89, 150, 4)
    var tick = 400000
    var nanos = 0
    function later(ms) { nanos += ms * 1000000; return nanos }

    function clean() {
      fake.setGameMode(GameType.SURVIVAL)
      NeoForge.EVENT_BUS.post(new LivingDeathEvent(fake, level.damageSources().generic()))
      acts.list(fake).forEach(function (v) { acts.get(fake, v.kind(), v.key()).ifPresent(function (a) { a.end() }) })
      running.clearCooldown(fake, STRIKE)
      fake.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY)
    }
    K5_END = clean
    fake.setPos(88.5, 150, 2.5)
    clean()

    function grant(item) {
      var stack = new ItemStack(item)
      var outcome = rules.outcome(JsonParser.parseString('{ "type": "knack:grant", "knack": "faetouched:k_strike" }')).getOrThrow()
      var out = Outputs.ofItems(List.of(stack))
      outcome.apply(RuleContext.of(level).item(stack).build(), out)
      return out.items().get(0)
    }
    function hold(stack) { fake.setItemInHand(InteractionHand.MAIN_HAND, stack); return stack }
    function held() { return fake.getItemInHand(InteractionHand.MAIN_HAND) }
    function press() {
      var notes = new HashMap()
      // the note Knack's client sends (Activation.noteFor, one long since Knack 0.3.0 on Heddle 0.9.0), built with Knack's
      // own code as before (B-129); a note that came back changed from its trip through the script (a long held as a
      // double would lose its low bits) is reported, so a row never passes on a note the client would not send
      var Activation = Java.loadClass('dev.acemagex.knack.act.Activation')
      notes.put(id('knack:activate'), Activation.noteFor('active', id('faetouched:k_strike')))
      if (!Activation.agrees(notes.get(id('knack:activate')), 'active', id('faetouched:k_strike'))) console.error('[testworld] the knack:activate note changed on its way through the script')
      tick += 40
      return service.receive(fake, new Payload(Kind.BLOCK, near, Direction.SOUTH, Vec3.atCenterOf(near), 0, fake.getInventory().selected, false, notes), tick)
    }
    function input() {
      var all = HeddleApi.timedInputs().all(fake)
      for (var i = 0; i < all.size(); i++) if (String(all.get(i).kind()) == 'knack:timed_strike') return all.get(i)
      return null
    }
    function place(pos, block) { level.setBlock(pos, block.defaultBlockState(), 3) }
    function applies(pos) { return StrikeHandler.INSTANCE.applies(new TimedTarget(fake, input(), pos, level.getBlockState(pos), Direction.UP)) }
    function check(name, fn, describe) {
      var got
      try { got = fn() } catch (err) { t.row(name, 'error', 'threw ' + err); return }
      t.log(name + ': ' + got)
      t.row(name, got === true ? 'pass' : 'fail', describe + (got === true ? '' : ' (got ' + got + ')'))
    }
    var markEnded = K5_SEEN.ended.length

    t.after(12, function () {
      var pick = hold(grant(Items.IRON_PICKAXE))
      place(stonePos, Blocks.STONE)
      place(dirtPos, Blocks.DIRT)
      press()
      check('on', function () {
        var run = running.run(fake, STRIKE)
        var inp = input()
        if (inp == null) return 'run ' + run.isPresent() + ', no timed input'
        var spec = inp.spec()
        var data = spec.data()
        return run.isPresent() && inp.running() && spec.suppressesMining() && spec.beat().periodTicks() == 8 && spec.beat().windowTicks() == 2
          && data.getInt('fade_to') == (0xFF0000FF | 0) &&String(inp.owner().key()) == 'faetouched:k_strike'
          ? true : 'run ' + run.isPresent() + ', input ' + spec + ', fade_to ' + data.getInt('fade_to')
      }, 'a press starts the mode and its timed input knack:timed_strike (suppressing mining, beat 8 and 2, the file\'s colour in its data)')
      check('applies', function () {
        var stone = applies(stonePos)
        var dirt = applies(dirtPos)
        var bedrockPos = new BlockPos(90, 150, 4)
        place(bedrockPos, Blocks.BEDROCK)
        var bedrock = applies(bedrockPos)
        var obsidianPos = new BlockPos(91, 150, 4)
        place(obsidianPos, Blocks.OBSIDIAN)
        hold(grant(Items.DIAMOND_PICKAXE))
        var obsidian = applies(obsidianPos)
        var stoneDiamond = applies(stonePos)
        hold(pick)
        return stone && !dirt && !bedrock && !obsidian && stoneDiamond
          ? true : 'stone ' + stone + ', dirt ' + dirt + ', bedrock ' + bedrock + ', obsidian with a diamond pickaxe ' + obsidian + ', stone with it ' + stoneDiamond
      }, 'stone yes, dirt no (not the right tool), bedrock no; with a diamond pickaxe obsidian no (above the hardness limit) and stone yes')
      check('engaged', function () {
        hold(new ItemStack(Items.STICK))
        var off = StrikeHandler.INSTANCE.engaged(new TimedState(fake, input()))
        hold(pick)
        var on = StrikeHandler.INSTANCE.engaged(new TimedState(fake, input()))
        return !off && on ? true : 'with a stick ' + off + ', with the pickaxe ' + on
      }, 'another item held: not engaged; the pickaxe back: engaged')
      check('suppressed', function () {
        var onStone = new LeftClick(fake, stonePos, Direction.UP, Action.START)
        NeoForge.EVENT_BUS.post(onStone)
        var onDirt = new LeftClick(fake, dirtPos, Direction.UP, Action.START)
        NeoForge.EVENT_BUS.post(onDirt)
        return onStone.isCanceled() && !onDirt.isCanceled() ? true : 'stone cancelled ' + onStone.isCanceled() + ', dirt cancelled ' + onDirt.isCanceled()
      }, 'ordinary mining is suppressed on stone (START cancelled) and not on dirt')
      // the first beat falls one period (8 ticks) after the start; wait past it so beat 1 is the server's own count
      t.after(9, function () {
        check('hit breaks', function () {
          var before = held().getDamageValue()
          var why = timed.receiveHit(fake, new Hit(timed.wireOf(input()), 1, 0.5, stonePos, Direction.UP), later(400))
          var broken = level.getBlockState(stonePos).isAir()
          var worn = held().getDamageValue() - before
          return why == null && broken && worn == 2 ? true : 'refused ' + why + ', broken ' + broken + ', worn by ' + worn
        }, 'a hit at stone inside the window breaks it and wears the pickaxe by 2 (the strike\'s 1 and the game\'s 1)')
        t.after(8, function () {
          check('would break', function () {
            place(stonePos, Blocks.STONE)
            pick.setDamageValue(pick.getMaxDamage() - 2)
            var before = pick.getDamageValue()
            // Heddle takes the hit (null: its checks passed and the strike's handler ran), so the refusal is the strike's
            var why = timed.receiveHit(fake, new Hit(timed.wireOf(input()), 2, 0.5, stonePos, Direction.UP), later(400))
            var stays = !level.getBlockState(stonePos).isAir()
            return why == null && stays && held().getDamageValue() == before
              ? true : 'Heddle refused ' + why + ', stone stays ' + stays + ', wear ' + before + ' -> ' + held().getDamageValue()
          }, 'with the strike\'s 1 and the game\'s 1 taking the last of the pickaxe, a hit Heddle takes breaks nothing and takes nothing')
          check('off', function () {
            pick.setDamageValue(0)
            press()
            var ended = K5_SEEN.ended.slice(markEnded).indexOf('faetouched:k_strike ACTIVATED_AGAIN') >= 0
            return running.run(fake, STRIKE).isEmpty() && input() == null && ended
              ? true : 'run ' + running.run(fake, STRIKE).isPresent() + ', input ' + input() + ', ended ' + K5_SEEN.ended.slice(markEnded)
          }, 'a second press ends the mode (ACTIVATED_AGAIN) and its timed input')
          t.fromRows()
        })
      })
    })
  }
}
