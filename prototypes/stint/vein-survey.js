// A test-world test, not loaded from here: copy it to minecraft/kubejs/server_scripts/test_world/tests/m1_vein_survey.js and run
// tools/headless-test.js with --working-tree --test-world M1 (B-156; the figures in vein-generation.md).
// A survey of the tin veins in freshly generated overworld (B-156, for the generation sketch): generates a square of
// chunks, reads the vein blocks in it, groups them face to face as a stint's mark does, and logs the sizes. It passes
// when it has counted; it judges nothing. Veins reaching the square's outer ring of chunks are left out as possibly cut
// by the survey itself.
var TEST_WORLD_TESTS = typeof TEST_WORLD_TESTS == 'undefined' ? {} : TEST_WORLD_TESTS

TEST_WORLD_TESTS['M1'] = {
  id: 'M1', title: 'Tin vein survey over generated chunks', from: 'the generation sketch (B-156)',
  timeout: 20 * 60 * 20, expect: 1,
  run: function (t) {
    var level = t.server.overworld()
    var Built = Java.loadClass('net.minecraft.core.registries.BuiltInRegistries')
    var ResourceLocation = Java.loadClass('net.minecraft.resources.ResourceLocation')
    var BlockPos = Java.loadClass('net.minecraft.core.BlockPos')
    var stone = Built.BLOCK.get(ResourceLocation.parse('faetouched:tin_vein'))
    var deep = Built.BLOCK.get(ResourceLocation.parse('faetouched:deepslate_tin_vein'))
    var base = 400, side = 48, next = 0
    var cells = {}
    var min = level.getMinBuildHeight()
    t.poll(1, function () {
      for (var n = 0; n < 4 && next < side * side; n++, next++) {
        var cx = base + next % side, cz = base + Math.floor(next / side)
        var sections = level.getChunk(cx, cz).getSections()
        for (var i = 0; i < sections.length; i++) {
          var section = sections[i]
          if (!section.maybeHas(function (s) { return s.getBlock() == stone || s.getBlock() == deep })) continue
          for (var x = 0; x < 16; x++) for (var y = 0; y < 16; y++) for (var z = 0; z < 16; z++) {
            var block = section.getBlockState(x, y, z).getBlock()
            if (block != stone && block != deep) continue
            var wx = cx * 16 + x, wy = min + i * 16 + y, wz = cz * 16 + z
            // vein blocks only, by position; touching between the two kinds is not measured
            cells[wx + ',' + wy + ',' + wz] = { kind: block == stone ? 'tin' : 'deepslate', x: wx, y: wy, z: wz }
          }
        }
        if (next % 256 == 0) t.log('generated ' + next + ' chunks')
      }
      if (next < side * side) return false

      var seen = {}
      var census = { small: { blobs: 0, open: 0, touch: {} }, fit: { blobs: 0, open: 0, touch: {} } }
      var out = { tin: [], deepslate: [] }
      var corner = { tin: 0, deepslate: 0 }
      var inRing = function (c) {
        var cx = Math.floor(c.x / 16) - base, cz = Math.floor(c.z / 16) - base
        return cx <= 0 || cz <= 0 || cx >= side - 1 || cz >= side - 1
      }
      for (var key in cells) {
        if (seen[key]) continue
        var kind = cells[key].kind
        var stack = [cells[key]], members = []
        seen[key] = true
        var ring = false
        while (stack.length > 0) {
          var c = stack.pop()
          members.push(c)
          if (inRing(c)) ring = true
          var near = [[1, 0, 0], [-1, 0, 0], [0, 1, 0], [0, -1, 0], [0, 0, 1], [0, 0, -1]]
          for (var k = 0; k < 6; k++) {
            var nk = (c.x + near[k][0]) + ',' + (c.y + near[k][1]) + ',' + (c.z + near[k][2])
            var m = cells[nk]
            if (m && m.kind == kind && !seen[nk]) { seen[nk] = true; stack.push(m) }
          }
        }
        if (!ring) {
          out[kind].push(members.length)
          var touches = {}
          for (var a = 0; a < members.length; a++) for (var d = 0; d < 6; d++) {
            var n2 = [[1, 0, 0], [-1, 0, 0], [0, 1, 0], [0, -1, 0], [0, 0, 1], [0, 0, -1]][d]
            var px = members[a].x + n2[0], py = members[a].y + n2[1], pz = members[a].z + n2[2]
            if (cells[px + ',' + py + ',' + pz]) continue
            var id = String(Built.BLOCK.getKey(level.getBlockState(new BlockPos(px, py, pz)).getBlock()))
            touches[id] = 1
          }
          var group = members.length < 8 ? 'small' : 'fit'
          census[group].blobs++
          var open = touches['minecraft:air'] || touches['minecraft:cave_air'] || touches['minecraft:water'] || touches['minecraft:lava']
          if (open) census[group].open++
          for (var name in touches) census[group].touch[name] = (census[group].touch[name] || 0) + 1
        }
      }
      var kinds = ['tin', 'deepslate']
      for (var j = 0; j < kinds.length; j++) {
        var sizes = out[kinds[j]]
        sizes.sort(function (a, b) { return a - b })
        t.log('survey ' + kinds[j] + ': ' + sizes.length + ' blobs; under 8: ' + sizes.filter(function (s) { return s < 8 }).length
          + '; over 64: ' + sizes.filter(function (s) { return s > 64 }).length + '; sizes ' + sizes.join(' '))
      }
      var groups = ['small', 'fit']
      for (var g = 0; g < groups.length; g++) {
        var c2 = census[groups[g]]
        var top = Object.keys(c2.touch).sort(function (a, b) { return c2.touch[b] - c2.touch[a] }).slice(0, 14)
        t.log('census ' + groups[g] + ': ' + c2.blobs + ' blobs, ' + c2.open + ' touch air or fluid; touched by: ' + top.map(function (k) { return k + ' ' + c2.touch[k] }).join(', '))
      }
      t.row('counted', 'pass', 'surveyed ' + (side * side) + ' chunks: tin ' + out.tin.join(' ') + ' | deepslate ' + out.deepslate.join(' '))
      t.fromRows('tin vein survey')
      return true
    })
  }
}
