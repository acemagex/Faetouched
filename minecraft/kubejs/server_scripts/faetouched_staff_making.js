// PLACEHOLDERS, all of it: how a survival player begins a staff, and recipes for what the way from a log to a cast needs (issue
// 125). The items are startup_scripts/faetouched_staff_making.js, the works data/faetouched/stint/{target,sequence}/staff/, and
// knowledge/technical/suite-bridges/cantrip-log-to-cast.md says what belongs to this and how to take it out.
//
//   1  the carving tool used on a stripped log with room above it: the log becomes a stave to carve, two blocks high
//   2  carved free, it is a staff; a chip out of the stave leaves a broken one
//   3  the staff used on the tracing table, and the line on it followed: a glyph
//   4  the line on the study followed: a cut learned
//   5  the workstation: the raw gem cut, set, and the staff made one's own

if (Item.exists('faetouched:cantrip_carving_tool')) {
  var SM_TOOL = 'faetouched:cantrip_carving_tool'
  var SM_PATTERN = 'faetouched:stave_1'        // the frame faetouched:f1 names it; the workshop will let a player choose
  var SM_CAUSE = 'faetouched:staff_making'
  var SM_WORDS = { NO_ROOM: 'no_room', IN_THE_WAY: 'in_the_way' }
  var SmStint = Java.loadClass('dev.acemagex.stint.api.StintApi')
  var SmDirection = Java.loadClass('net.minecraft.core.Direction')
  var SmOptional = Java.loadClass('java.util.Optional')
  var SmLocation = Java.loadClass('net.minecraft.resources.ResourceLocation')
  var SmStack = Java.loadClass('net.minecraft.world.item.ItemStack')
  var SmCollision = Java.loadClass('net.minecraft.world.phys.shapes.CollisionContext')
  var SmPiece = Java.loadClass('net.minecraft.core.registries.BuiltInRegistries').BLOCK.get(SmLocation.parse('stint:workpiece'))
  var SM_BEGUN = {}                             // a player's UUID, the tick they last used the tool on a log

  // Each function here is a var on purpose: KubeJS's Rhino never defines one that is declared inside an if block.
  var smTell = function (player, word) { player.displayClientMessage(Text.translate('message.faetouched.staff_making.' + word), true) }

  // Why no stave can stand here, or null: all of it asked before the log is touched. Two staves side by side are one piece to Stint,
  // too large for its work, so a second one cannot be begun beside the first.
  var smInTheWay = function (player, level, pos) {
    var top = pos.above()
    if (!level.getBlockState(top).canBeReplaced()) return 'no_room'
    var whole = SmPiece.defaultBlockState()
    if (!level.isUnobstructed(whole, pos, SmCollision.of(player)) || !level.isUnobstructed(whole, top, SmCollision.of(player))) return 'in_the_way'
    var beside = [pos.below(), top.above()]
    ;[pos, top].forEach(function (p) { beside.push(p.north(), p.south(), p.east(), p.west()) })
    return beside.some(function (p) { return level.getBlockState(p).getBlock() == SmPiece }) ? 'too_close' : null
  }

  // The log goes as the player's own break of it would, so what may not be broken stays; then the stave stands in its place, holding
  // the log. Should Stint still refuse, the log is set back.
  var smBegin = function (player, level, pos) {
    var state = level.getBlockState(pos)
    var why = smInTheWay(player, level, pos)
    if (why != null) { smTell(player, why); return }
    var broken = Heddle.actions.breakBlock(player, [pos.x, pos.y, pos.z], SM_CAUSE, { anyTool: true, collectDrops: true })
    if (String(broken).indexOf('Broken[') != 0) { smTell(player, 'refused'); return }
    var log = new SmStack(state.getBlock())
    var result = String(SmStint.workpieces().placeFrom(player, pos, SmDirection.UP, log, true, SmOptional.of(SmLocation.parse(SM_PATTERN))))
    if (result != 'DONE') {
      level.setBlockAndUpdate(pos, state)
      smTell(player, SM_WORDS[result] || 'refused')
      return
    }
    // One log is in the stave. Whatever else the block dropped (another mod's loot, a second log) is still the player's.
    var same = new SmStack(state.getBlock())
    var held = false
    broken.drops().forEach(function (stack) {
      if (!held && SmStack.isSameItem(stack, same)) {
        held = true
        stack.shrink(1)
      }
      if (!stack.isEmpty()) player.give(stack)
    })
  }

  // The game goes on to the off hand after a click the client saw no use for: what it holds is not used in the same moment.
  var smJustBegan = function (player) {
    var at = SM_BEGUN[String(player.getStringUuid())]
    return at != null && Math.abs(Number(player.level.getTime()) - at) <= 1
  }

  BlockEvents.rightClicked(function (e) {
    var player = e.entity
    if (String(e.hand) != 'MAIN_HAND') {
      if (smJustBegan(player)) e.cancel()
      return
    }
    if (e.item == null || String(e.item.id) != SM_TOOL || !e.block.hasTag('c:stripped_logs')) return
    SM_BEGUN[String(player.getStringUuid())] = Number(player.level.getTime())
    smBegin(player, e.block.level, e.block.pos)
    e.cancel()
  })
  ItemEvents.rightClicked(function (e) { if (String(e.hand) != 'MAIN_HAND' && smJustBegan(e.entity)) e.cancel() })

  // Stint takes a step's input from the first stack that fits, not from the hand: with two staves on a player, the other one could
  // be given the glyph, for good. Until it takes the held one, the table wants one staff only.
  HeddleEvents.registerTypes(function (event) {
    event.condition('faetouched:carries_one', function (ctx, settings) {
      var player = ctx.actor().orElse(null)
      if (player == null) return false
      var n = 0
      var inv = player.getInventory()
      for (var i = 0; i < inv.getContainerSize(); i++) {
        var stack = inv.getItem(i)
        if (String(stack.id) == String(settings.item)) n += Number(stack.getCount())
      }
      return n == 1
    })
  })

  ServerEvents.recipes(function (e) {
    e.shapeless(SM_TOOL, ['minecraft:iron_ingot', 'minecraft:flint', 'minecraft:stick']).id('faetouched:staff_making/carving_tool')
    e.shapeless('faetouched:cantrip_tracing_table', ['minecraft:crafting_table', 'minecraft:flint', 'minecraft:amethyst_shard']).id('faetouched:staff_making/tracing_table')
    e.shapeless('faetouched:cantrip_study', ['minecraft:bookshelf', 'minecraft:amethyst_shard']).id('faetouched:staff_making/study')
    e.shapeless('faetouched:cantrip_workstation', ['minecraft:crafting_table', 'minecraft:iron_ingot', 'minecraft:amethyst_shard']).id('faetouched:staff_making/workstation')
    e.shapeless('faetouched:cantrip_raw_j1', ['minecraft:amethyst_shard', 'minecraft:coal']).id('faetouched:staff_making/raw_gem')
    // The author's answer (102 A): a broken staff burns, and makes four sticks.
    e.shapeless('4x minecraft:stick', ['cantrip:broken_staff']).id('faetouched:staff_making/sticks_from_broken_staff')
  })
}
