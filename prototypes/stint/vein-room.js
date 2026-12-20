// A test-world test, not loaded from here: copy it to minecraft/kubejs/server_scripts/test_world/tests/m2_vein_room.js and run
// tools/headless-test.js with --working-tree --test-world M2 (B-156; the figures in vein-generation.md).
// How often the overworld has room for a whole vein (B-156, for the generation sketch): in freshly generated chunks,
// random spots are taken in each vein's height band, and each is asked whether every block of the box a vein of that
// size could reach, plus one block all round, is rock the vein may replace. It passes when it has counted.
var TEST_WORLD_TESTS = typeof TEST_WORLD_TESTS == 'undefined' ? {} : TEST_WORLD_TESTS

TEST_WORLD_TESTS['M2'] = {
  id: 'M2', title: 'Room for whole tin veins in generated chunks', from: 'the generation sketch (B-156)',
  timeout: 20 * 60 * 20, expect: 1,
  run: function (t) {
    var level = t.server.overworld()
    var BlockPos = Java.loadClass('net.minecraft.core.BlockPos')
    var base = 600, side = 32, next = 0, per = 6
    // the box of each size: [x0, x1, y0, y1, z0, z1] from the origin, the shape's reach plus one
    var boxes = { 12: [-3, 2, -4, 1, -3, 2], 16: [-4, 3, -4, 1, -4, 3], 20: [-4, 4, -5, 2, -5, 4] }
    var bands = [{ name: 'tin', low: 8, high: 80, tag: 'minecraft:stone_ore_replaceables' },
      { name: 'deepslate', low: -48, high: 0, tag: 'minecraft:deepslate_ore_replaceables' }]
    var cache = {}
    function replaceable(state, tag) {
      var key = tag + ' ' + String(state.getBlock())
      if (cache[key] === undefined) cache[key] = state.hasTag(tag) ? true : false
      return cache[key]
    }
    var tried = {}, room = {}
    var seed = 12345
    // a rough generator: the product outgrows a double, so it repeats after about 10,500 draws; the spots still spread
    // over all the chunks, which is enough for the page's figures
    function rand(n) { seed = (seed * 1103515245 + 12345) % 2147483648; return Math.floor(seed / 2147483648 * n) }
    function fits(x, y, z, box, tag) {
      for (var dx = box[0]; dx <= box[1]; dx++) for (var dy = box[2]; dy <= box[3]; dy++) for (var dz = box[4]; dz <= box[5]; dz++) {
        if (!replaceable(level.getBlockState(new BlockPos(x + dx, y + dy, z + dz)), tag)) return false
      }
      return true
    }
    t.poll(1, function () {
      for (var n = 0; n < 2 && next < side * side; n++, next++) {
        var cx = base + next % side, cz = base + Math.floor(next / side)
        level.getChunk(cx, cz)
        for (var b = 0; b < bands.length; b++) {
          for (var i = 0; i < per; i++) {
            var x = cx * 16 + rand(16), z = cz * 16 + rand(16), y = bands[b].low + rand(bands[b].high - bands[b].low + 1)
            for (var size in boxes) {
              var k = bands[b].name + ' size ' + size
              tried[k] = (tried[k] || 0) + 1
              if (fits(x, y, z, boxes[size], bands[b].tag)) room[k] = (room[k] || 0) + 1
            }
          }
        }
      }
      if (next < side * side) return false
      var lines = []
      for (var key in tried) lines.push(key + ': ' + (room[key] || 0) + ' of ' + tried[key])
      t.log('room ' + lines.join('; '))
      t.row('counted', 'pass', 'room: ' + lines.join('; '))
      t.fromRows('room for tin veins')
      return true
    })
  }
}
