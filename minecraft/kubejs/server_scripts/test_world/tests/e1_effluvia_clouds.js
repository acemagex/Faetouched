// E1, Effluvia's cloud blocks registered from a startup script (EFF-0; suite/effluvia/docs/testing.md).
// Needs the Effluvia jar and the gate file minecraft/local/effluvia.json (startup_scripts/faetouched_effluvia.js); without
// both it says skipped. Rows:
//   registered   both ids are in the block registry and are the mod's own block class
//   layers       every layer count is placed by /setblock and read back
//   like live    each cloud answers the game as the live steam or miasma cloud beside it does
var TEST_WORLD_TESTS = typeof TEST_WORLD_TESTS == 'undefined' ? {} : TEST_WORLD_TESTS

var E1_LIQUIDS = Java.loadClass('net.minecraft.world.level.block.LiquidBlockContainer')
var E1_WATER = Java.loadClass('net.minecraft.world.level.material.Fluids').WATER

// What is asked of both clouds. Each takes the state, the level and the position.
var E1_QUESTIONS = {
  'can be replaced': (s, l, p) => s.canBeReplaced(),
  'piston': (s, l, p) => String(s.getPistonPushReaction()),
  'light given': (s, l, p) => Number(s.getLightEmission(l, p)),
  'light stopped': (s, l, p) => Number(s.getLightBlock(l, p)),
  'lets the sky down': (s, l, p) => s.propagatesSkylightDown(l, p),
  'hides faces': (s, l, p) => s.canOcclude(),
  'no outline': (s, l, p) => s.getShape(l, p).isEmpty(),
  'no collision': (s, l, p) => s.getCollisionShape(l, p).isEmpty(),
  'suffocates': (s, l, p) => s.isSuffocating(l, p),
  'conducts redstone': (s, l, p) => s.isRedstoneConductor(l, p),
  'blocks the view': (s, l, p) => s.isViewBlocking(l, p),
  'random ticks': (s, l, p) => s.isRandomlyTicking(),
  'hardness': (s, l, p) => Number(s.getDestroySpeed(l, p)),
  'refuses liquids': (s, l, p) => s.getBlock() instanceof E1_LIQUIDS && !s.getBlock().canPlaceLiquid(null, l, p, s, E1_WATER),
  'blast resistance': (s, l, p) => Number(s.getBlock().getExplosionResistance()),
  'shade': (s, l, p) => Number(s.getShadeBrightness(l, p))
}

TEST_WORLD_TESTS['E1'] = {
  id: 'E1',
  title: 'Effluvia: cloud blocks registered from a startup script',
  from: 'EFF-0',
  timeout: 20 * 20,
  expect: 1,
  run: function (t) {
    function skip(why) { t.row('registered', 'skipped', why); t.fromRows() }
    if (!Platform.isLoaded('effluvia')) { skip('Effluvia is not installed'); return }
    var blocks = Java.loadClass('net.minecraft.core.registries.BuiltInRegistries').BLOCK
    var Location = Java.loadClass('net.minecraft.resources.ResourceLocation')
    var pairs = [
      { java: 'faetouched:effluvia_rising_cloud', live: 'faetouched:steam_cloud' },
      { java: 'faetouched:effluvia_sinking_cloud', live: 'faetouched:bog_miasma_cloud' }
    ]
    if (!blocks.keySet().contains(Location.parse(pairs[0].java))) { skip('the gate is shut: minecraft/local/effluvia.json'); return }
    var x = t.x + 4, y = t.y + 4, z = t.z + 4

    var CloudBlock = Java.loadClass('dev.acemagex.effluvia.cloud.CloudBlock')
    var others = pairs.filter(p => !(blocks.get(Location.parse(p.java)) instanceof CloudBlock) || blocks.get(Location.parse(p.live)) instanceof CloudBlock)
    t.row('registered', others.length == 0 ? 'pass' : 'fail', others.length == 0 ? 'both are Effluvia cloud blocks, the live ones are not' : 'wrong class: ' + others.map(p => p.java).join(', '))

    var wrong = []
    var unlike = []
    pairs.forEach(p => {
      for (var n = 1; n <= 8; n++) {
        t.setblock(x, y, z, p.java + '[layers=' + n + ']')
        var got = String(t.state(x, y, z))
        if (got.indexOf(p.java) < 0 || got.indexOf('layers=' + n) < 0) wrong.push(p.java + ' ' + n + ' read ' + got)
      }
      t.setblock(x + 2, y, z, p.live + '[layers=8]')
      var mine = t.state(x, y, z), live = t.state(x + 2, y, z)
      if (t.blockId(x + 2, y, z) != p.live) wrong.push(p.live + ' was not placed')
      Object.keys(E1_QUESTIONS).forEach(q => {
        var a = String(E1_QUESTIONS[q](mine, t.level, t.pos(x, y, z)))
        var b = String(E1_QUESTIONS[q](live, t.level, t.pos(x + 2, y, z)))
        if (a != b) unlike.push(p.java + ', ' + q + ': ' + a + ', live ' + b)
      })
      t.setblock(x, y, z, 'minecraft:air')
      t.setblock(x + 2, y, z, 'minecraft:air')
    })
    t.row('layers', wrong.length == 0 ? 'pass' : 'fail', wrong.length == 0 ? '16 states placed and read back' : wrong.join('; '))
    t.row('like live', unlike.length == 0 ? 'pass' : 'fail', unlike.length == 0 ? Object.keys(E1_QUESTIONS).length + ' answers the same for each pair' : unlike.join('; '))
    t.fromRows()
  }
}
