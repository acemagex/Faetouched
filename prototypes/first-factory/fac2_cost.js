// FAC2: what factories cost the server, against the same work done by single millstones. Not in the pack: overlay.js --cost
// puts it into a run's overlay. Needs a quiet computer (headless-test.js whole).
//
// COUNT factories at 16 RPM, each with a barrel and hopper on either end, handle 4 raw goods in 100 ticks. The rival is a
// row of 4 millstones for each of them, with two hoppers and two barrels a millstone. All stand at the same place, one kind
// after the other, in three rounds; the first only warms the server up. Each figure is the median and mean of the server's
// own record of its last 100 ticks, in microseconds, and what was made in them.
// Then one recheck: a hopper of a formed factory is switched by a block state, as redstone would, against a hopper outside.
var TEST_WORLD_TESTS = typeof TEST_WORLD_TESTS == 'undefined' ? {} : TEST_WORLD_TESTS

TEST_WORLD_TESTS['FAC2'] = {
  id: 'FAC2', title: 'What factories cost', from: 'issue 2', timeout: 20 * 400, expect: 200,
  run: function (t) {
    var IMachine = Java.loadClass('com.lowdragmc.mbd2.api.machine.IMachine')
    var Clock = Java.loadClass('dev.acemagex.heddle.timed.TestTimedHandler')
    var it = FACTORY_FILE.bone_works, COUNT = 100, ACROSS = 10, EACH = it.raw_per_charge
    var X = t.x + 512, Z = t.z + 512, Y = t.y + 2, W = 9, D = 6
    var seen = {}

    t.cmd('forceload add ' + X + ' ' + Z + ' ' + (X + ACROSS * W) + ' ' + (Z + COUNT / ACROSS * D))
    function each(fn) { for (var i = 0; i < COUNT; i++) fn(X + (i % ACROSS) * W, Z + Math.floor(i / ACROSS) * D) }
    function fill(x, y, z) { for (var s = 0; s < 4; s++) t.putSlot(x, y, z, s, t.stack(it.raw, 64)) }
    function product(x, y, z) { var n = 0; t.contents(x, y, z).forEach(function (s) { if (s.id == it.product) n += s.count }); return n }
    function read(name, made) {
      var times = [], sum = 0, list = t.server.getTickTimesNanos()
      for (var i = 0; i < list.length; i++) { times.push(Number(list[i])); sum += Number(list[i]) }
      times.sort(function (a, b) { return a - b })
      seen[name] = { median_us: Math.round(times[50] / 1000), mean_us: Math.round(sum / 100 / 1000), made: made }
      t.log(name + ' ' + JSON.stringify(seen[name]))
    }
    function clear() {
      each(function (x, z) { t.cmd('fill ' + x + ' ' + (Y - 2) + ' ' + z + ' ' + (x + W - 1) + ' ' + (Y + 5) + ' ' + (z + D - 1) + ' minecraft:air') })
      t.cmd('kill @e[type=item]')
    }
    function factories() {
      each(function (x, z) {
        FAC_LAYERS.forEach(function (rows, y) {
          rows.forEach(function (row, back) { for (var i = 0; i < 3; i++) t.setblock(x + i, Y + y, z + back, FAC_BLOCKS[row.charAt(i)]) })
        })
        t.setblock(x + 1, Y - 2, z, 'minecraft:barrel')
        t.setblock(x + 1, Y - 1, z, 'minecraft:hopper[facing=down]')
        t.setblock(x + 1, Y + 4, z + 1, 'minecraft:hopper[facing=down]')
        t.setblock(x + 1, Y + 5, z + 1, 'minecraft:barrel')
        t.setblock(x + 1, Y + 1, z + 3, 'create:cogwheel[axis=y]')
        t.setblock(x + 1, Y, z + 3, 'create:creative_motor[facing=up]')
      })
    }
    function millstones() {
      each(function (x, z) {
        for (var i = 0; i < EACH; i++) {
          t.setblock(x + i, Y - 2, z, 'minecraft:barrel')
          t.setblock(x + i, Y - 1, z, 'minecraft:hopper[facing=down]')
          t.setblock(x + i, Y, z, 'create:millstone')
          t.setblock(x + i, Y + 1, z, 'minecraft:hopper[facing=down]')
          t.setblock(x + i, Y + 2, z, 'minecraft:barrel')
          t.putSlot(x + i, Y + 2, z, 0, t.stack(it.raw, 64))
        }
        t.setblock(x, Y, z + 1, 'create:cogwheel[axis=y]')
        t.setblock(x, Y - 1, z + 1, 'create:creative_motor[facing=up]')
      })
    }
    function machine(x, z) { return IMachine.ofMachine(t.level, t.pos(x, Y + 1, z)).orElse(null) }
    function formed() { var n = 0; each(function (x, z) { var m = machine(x, z); if (m != null && m.isFormed()) n++ }); return n }
    // in the barrel, in the hopper and still in the outlet: one hopper takes away less than a factory makes
    function madeByFactories() { var n = 0; each(function (x, z) { for (var y = Y - 2; y <= Y; y++) n += product(x + 1, y, z) }); return n }
    function madeByMillstones() { var n = 0; each(function (x, z) { for (var i = 0; i < EACH; i++) n += product(x + i, Y - 2, z) }); return n }
    // Mean time of one switch of the hopper at x y z, in microseconds. The first half warms it up.
    function flips(x, y, z) {
      var on = t.state(x, y, z), Property = Java.loadClass('net.minecraft.world.level.block.HopperBlock').ENABLED
      var off = on.cycle(Property), pos = t.pos(x, y, z), from = 0, N = 2000
      for (var i = 0; i < 2 * N; i++) {
        if (i == N) from = Number(Clock.nanos())
        t.level.setBlock(pos, i % 2 == 0 ? off : on, 2)
      }
      return Math.round((Number(Clock.nanos()) - from) / N / 10) / 100
    }

    function round(n) {
      var before = 0
      t.after(160, function () {
        read('empty_' + n, 0)
        factories()
        t.after(200, function () {
          read('idle_factories_' + n, 0)
          seen.formed = formed()
          each(function (x, z) { fill(x + 1, Y + 5, z + 1) })
          t.after(250, function () { before = madeByFactories() })
          t.after(350, function () {
            read('busy_factories_' + n, madeByFactories() - before)
            if (n == 3) checks()
            clear()
            t.after(20, function () {
              millstones()
              t.after(250, function () { before = madeByMillstones() })
              t.after(350, function () {
                read('busy_millstones_' + n, madeByMillstones() - before)
                clear()
                if (n < 3) { round(n + 1); return }
                t.cmd('forceload remove ' + X + ' ' + Z + ' ' + (X + ACROSS * W) + ' ' + (Z + COUNT / ACROSS * D))
                t.data(seen)
                t.row('formed', seen.formed == COUNT ? 'pass' : 'fail', seen.formed + ' of ' + COUNT)
                t.row('cost', 'pass', JSON.stringify(seen))
                t.fromRows()
              })
            })
          })
        })
      })
    }
    function checks() {
      var m = machine(X, Z), from = Number(Clock.nanos())
      for (var i = 0; i < 500; i++) m.checkPatternWithLock()
      seen.one_check_us = Math.round((Number(Clock.nanos()) - from) / 500 / 10) / 100
      seen.flip_inside_us = flips(X + 1, Y + 2, Z + 1)
      seen.flip_outside_us = flips(X + 1, Y + 4, Z + 1)
      seen.formed_after_flips = machine(X, Z).isFormed()
    }
    round(1)
  }
}
