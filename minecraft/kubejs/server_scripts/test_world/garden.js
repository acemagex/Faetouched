// A garden to play by hand, for Trellis (issue 124; prototypes/test-world/README.md, "A garden to play").
// Laid by /testworld garden in faetouched:testlab, far from the test plots and the showcase (z = 768): a field of grass
// blocks just large enough for a small plot, what a first garden takes, and the steps in chat. Test G1 asks Trellis whether all that can be played.

var GP_DIM = 'faetouched:testlab'
var GP_X = 0
var GP_Y = -60                          // the player's feet; the field lies one block lower
var GP_Z = 768
var GP_SIZE = 12                        // blocks along each side of the plot: its outermost edge and 10 by 10 tiles
var GP_PATH = 4                         // the floor around it
var GP_SEEDS = ['faetouched:dewcap', 'faetouched:glimmerbean', 'faetouched:thimbleroot', 'faetouched:hushmoss']
var GP_GARDENS = 4                      // so many gardens the seeds last for

var GP_STEPS = [
  'Right-click the grass block in one corner of the field with the gardening tool, then the one in the opposite corner.',
  'Four pots hang before you. With a seed in hand right-click a pot, one kind of seed for each pot.',
  'Hold right-click on the tool above the pots for a second: the garden begins. Now take your own tool in hand.',
  'Sneak and right-click the air to change its mode. Mattock: right-click soil to till it, rocks to break them. Scythe: grass.',
  'Right-click an empty tilled tile: a ring of seeds opens. Look at one and click. Two quick clicks plant the last kind again.',
  'Water the plants before they dry out. Right-click full-grown ones with the fist for mana. Hold right-click on a tile to spend it.',
  'With 30 mana, brush a full-grown Dewcap and a Glimmerbean beside it, one click each. In time you get a Moonbell seed.',
  'Plant it and keep it watered. Once it is full grown, before the time runs out, the garden is won.'
]

function gpFill(server, x1, y1, z1, x2, y2, z2, block) {
  twCmd(server, GP_DIM, 'fill ' + [x1, y1, z1, x2, y2, z2].join(' ') + ' ' + block)
}

function gpForceload(server, verb) {
  twCmd(server, GP_DIM, 'forceload ' + verb + ' ' + [GP_X - GP_PATH, GP_Z - GP_PATH, GP_X + GP_SIZE + GP_PATH, GP_Z + GP_SIZE + GP_PATH].join(' '))
}

// A floor with a low wall, since the lab is void, a light in each corner, and the field.
function gpLay(server) {
  var x = GP_X - GP_PATH, z = GP_Z - GP_PATH
  var x2 = GP_X + GP_SIZE + GP_PATH - 1, z2 = GP_Z + GP_SIZE + GP_PATH - 1
  gpFill(server, x, GP_Y, z, x2, GP_Y + 5, z2, 'minecraft:air')
  gpFill(server, x, GP_Y - 2, z, x2, GP_Y - 1, z2, 'minecraft:smooth_stone')
  gpFill(server, x, GP_Y, z, x2, GP_Y, z, 'minecraft:stone_brick_wall')
  gpFill(server, x, GP_Y, z2, x2, GP_Y, z2, 'minecraft:stone_brick_wall')
  gpFill(server, x, GP_Y, z, x, GP_Y, z2, 'minecraft:stone_brick_wall')
  gpFill(server, x2, GP_Y, z, x2, GP_Y, z2, 'minecraft:stone_brick_wall')
  ;[[x, z], [x, z2], [x2, z], [x2, z2]].forEach(function (c) {
    twCmd(server, GP_DIM, 'setblock ' + c[0] + ' ' + (GP_Y + 1) + ' ' + c[1] + ' minecraft:lantern')
  })
  gpFill(server, GP_X, GP_Y - 1, GP_Z, GP_X + GP_SIZE - 1, GP_Y - 1, GP_Z + GP_SIZE - 1, 'minecraft:grass_block')
}

// What is missing for GP_GARDENS gardens, never more: the command may be given again to try anew.
function gpGive(server, player) {
  var who = player.getGameProfile().getName()
  var items = player.getInventory().items
  var tool = 0
  var seeds = {}
  for (var i = 0; i < items.size(); i++) {
    var stack = items.get(i)
    var id = twItemId(stack)
    if (id == 'trellis:gardening_tool') tool++
    if (id == 'trellis:seed') {
      GP_SEEDS.forEach(function (s) {
        if (String(stack.getComponents()).indexOf(s) >= 0) seeds[s] = (seeds[s] || 0) + Number(stack.getCount())
      })
    }
  }
  if (!tool) server.runCommandSilent('give ' + who + ' trellis:gardening_tool')
  GP_SEEDS.forEach(function (s) {
    var short = GP_GARDENS - (seeds[s] || 0)
    if (short > 0) server.runCommandSilent('give ' + who + ' trellis:seed[trellis:species="' + s + '"] ' + short)
  })
}

// Entry point, called by /testworld garden in runner.js
function twGardenBuild(ctx) {
  var server = ctx.source.getServer()
  if (!twActive(server)) { ctx.source.sendFailure(Text.of('Not a test world.')); return 0 }
  if (!Platform.isLoaded('trellis')) { ctx.source.sendFailure(Text.of('Trellis must be installed to lay a garden.')); return 0 }
  var player = null
  try { player = ctx.source.getPlayerOrException() } catch (err) { player = null }

  gpForceload(server, 'add')
  // twice: the first ends a garden that still plays there, and as it ends it may lay some of its tiles once more
  server.scheduleInTicks(10, function () {
    try { gpLay(server) } catch (err) { twLog('garden: not cleared: ' + err) }
  })
  server.scheduleInTicks(20, function () {
    try {
      gpLay(server)
      twLog('garden: laid at ' + [GP_X, GP_Y - 1, GP_Z].join(' ') + ', ' + GP_SIZE + ' by ' + GP_SIZE)
      if (player != null) {
        gpGive(server, player)
        var who = player.getGameProfile().getName()
        server.runCommandSilent('gamemode survival ' + who)   // a plot is staked in survival only
        twTeleport(server, who, { dim: GP_DIM, x: GP_X + GP_SIZE / 2, y: GP_Y, z: GP_Z - 1.5, look: ' 0 35' })
        player.tell(twLine([Text.of('A garden to play. The field is fresh ground: give the command again to start over.').white()]))
        GP_STEPS.forEach(function (step, i) { player.tell(Text.of((i + 1) + '. ' + step).white()) })
      }
    } catch (err) {
      twLog('garden: not laid: ' + err)
    } finally {
      server.scheduleInTicks(10, function () { gpForceload(server, 'remove') })
    }
  })
  return 1
}
