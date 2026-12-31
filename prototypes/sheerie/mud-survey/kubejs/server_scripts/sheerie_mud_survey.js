// How often a building that a Sheerie leads to has deep mud in reach. For a headless server with the pack's world, never for the game:
// what it said is in knowledge/world/creatures/sheerie.md. As the --overlay of `node tools/headless-test.js run`, with commands.json beside it as --commands. It finds buildings of each kind from many places far apart, loads
// the land round each and counts the places that the Sheerie's own search would take (Instinct's Spots: every second block, the top of the
// ground or water, tag faetouched:deep_mud one and two below).
//   /sheerie_mud_survey     begins it; the log then has one line a building, and "[mud] over" at the end

(function () {
  var KINDS = ['minecraft:swamp_hut', 'minecraft:ruined_portal_swamp', 'biomeswevegone:bog_trial']
  var EACH = 10 // buildings of each kind
  var APART = 5000 // blocks between the places it looks from
  var FAR = 48, NEAR = 16
  var BlockPos = Java.loadClass('net.minecraft.core.BlockPos')
  var Registries = Java.loadClass('net.minecraft.core.registries.Registries')
  var HolderSet = Java.loadClass('net.minecraft.core.HolderSet')
  var ArrayList = Java.loadClass('java.util.ArrayList')
  var Heightmap = Java.loadClass('net.minecraft.world.level.levelgen.Heightmap$Types')
  var todo = null, now = null, level = null, seen = {}, kinds = {}

  // by the server's own clock and not by a tick handler, which may live in another copy of this script than the command
  function later(server) {
    server.scheduleInTicks(1, function () {
      try { step() } catch (err) { console.error('[mud] FAIL ' + err); return }
      if (todo != null) later(server)
    })
  }

  ServerEvents.commandRegistry(function (event) {
    var Commands = Java.loadClass('net.minecraft.commands.Commands')
    event.register(Commands.literal('sheerie_mud_survey').requires(function (src) { return src.hasPermission(2) }).executes(function (ctx) {
      level = ctx.source.getServer().overworld()
      level.registryAccess().registryOrThrow(Registries.STRUCTURE).holders().toList().forEach(function (h) { kinds[String(h.unwrapKey().get().location())] = h })
      todo = []
      for (var i = 0; i < EACH; i++) for (var k = 0; k < KINDS.length; k++) todo.push({ kind: KINDS[k], x: (i % 4 - 2) * APART + 700, z: (Math.floor(i / 4) - 1) * APART + 300 })
      console.info('[mud] begun, ' + todo.length + ' to look for')
      later(ctx.source.getServer())
      return 1
    }))
  })

  function find(at) {
    var one = new ArrayList()
    one.add(kinds[at.kind])
    var hit = level.getChunkSource().getGenerator().findNearestMapStructure(level, HolderSet['direct(java.util.List)'](one), new BlockPos(at.x, 64, at.z), 60, false)
    return hit == null ? null : hit.getFirst()
  }

  function force(on) {
    for (var x = -3; x <= 3; x++) for (var z = -3; z <= 3; z++) level.setChunkForced(now.cx + x, now.cz + z, on)
  }

  function ready() {
    for (var x = -3; x <= 3; x++) for (var z = -3; z <= 3; z++) if (level.getChunkSource().getChunkNow(now.cx + x, now.cz + z) == null) return false
    return true
  }

  function count() {
    var mud = 0, inReach = 0, of = 0
    for (var x = -FAR; x <= FAR; x += 2) {
      for (var z = -FAR; z <= FAR; z += 2) {
        var off = Math.sqrt(x * x + z * z)
        if (off > FAR) continue
        of++
        var y = level.getHeight(Heightmap.MOTION_BLOCKING_NO_LEAVES, now.x + x, now.z + z)
        if (!level.getBlock(new BlockPos(now.x + x, y - 1, now.z + z)).hasTag('faetouched:deep_mud')) continue
        if (!level.getBlock(new BlockPos(now.x + x, y - 2, now.z + z)).hasTag('faetouched:deep_mud')) continue
        mud++
        if (off >= NEAR) inReach++
      }
    }
    var ground = level.getHeight(Heightmap.MOTION_BLOCKING_NO_LEAVES, now.x, now.z)
    var biome = String(level.getBiome(new BlockPos(now.x, ground, now.z)).unwrapKey().get().location())
    console.info('[mud] ' + JSON.stringify({ kind: now.kind, x: now.x, z: now.z, biome: biome, mud: mud, from16: inReach, of: of }))
  }

  function step() {
    if (now != null) {
      if (ready()) { count(); force(false); now = null } else if (++now.waited > 2400) { console.info('[mud] never loaded: ' + now.kind); force(false); now = null }
      return
    }
    if (todo.length == 0) {
      todo = null
      console.info('[mud] over')
      return
    }
    var at = todo.shift(), hit = find(at)
    if (hit == null) return console.info('[mud] none near ' + at.x + ' ' + at.z + ': ' + at.kind)
    var x = Number(hit.getX()) + 8, z = Number(hit.getZ()) + 8, key = at.kind + x + ' ' + z
    if (seen[key]) return console.info('[mud] the same one again: ' + at.kind)
    seen[key] = true
    now = { kind: at.kind, x: x, z: z, cx: x >> 4, cz: z >> 4, waited: 0 }
    force(true)
  }
})()
