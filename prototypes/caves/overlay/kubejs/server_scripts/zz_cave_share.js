// Prototype (caves proposal, 2026-11-21): measures cave volume and cave biome shares underground.
// Lives in prototypes/caves/overlay/ and reaches only the headless server (tools/headless-test.js --overlay);
// the game never loads it from here.
//
// /caveshare [radius] [step]   noise only, no chunks generated. For each column on a grid (default radius 12000,
//   step 96) reads the generator's base column (getBaseColumn: the noise router and aquifers, before carvers and
//   features), takes the surface as the highest solid block, and every 4th block below it (quart centres) counts
//   solid, air, water and lava by Y band. For each open (non-solid) cell it asks the biome source for the biome there.
//   Writes local/caves/cave-share.json.
// /cavechunks [patches] [size]   real chunks: generates `patches` square patches of size x size chunks (default 8 x 6x6)
//   on a ring 2,500 blocks out, and counts the same things from the finished chunks (carvers, Better Caves, Underground
//   Rivers, structures included), every other column, every block below the noise surface, plus the noise-only count
//   for the same columns, so the carvers' share shows. Writes local/caves/cave-chunks.json.
// Biome IDs come from the game at runtime; the only IDs written here are the three tags in CAVE_TAGS. Cave biomes are those in the
// common tags c:is_cave or c:is_underground, plus any biome of the alexscaves namespace; the script records the
// tags per biome and the reader decides.
// Rhino rejects const/let redeclared inside loop bodies, so this file uses var.

var CaveCommands = Java.loadClass('net.minecraft.commands.Commands')
var CaveInteger = Java.loadClass('com.mojang.brigadier.arguments.IntegerArgumentType')
var CaveJsonParser = Java.loadClass('com.google.gson.JsonParser')
var CaveComponent = Java.loadClass('net.minecraft.network.chat.Component')
var CaveFluids = Java.loadClass('net.minecraft.world.level.material.Fluids')
var CaveChunkStatus = Java.loadClass('net.minecraft.world.level.chunk.status.ChunkStatus')

var CAVE_BANDS = [-64, -32, 0, 32, 64] // band i is [CAVE_BANDS[i], CAVE_BANDS[i+1]); the last is 64 up to the surface
var CAVE_TAGS = ['c:is_cave', 'c:is_underground', 'minecraft:is_overworld']
var CAVE_TILES = 8

function caveBand(y) {
  for (var b = CAVE_BANDS.length - 1; b >= 0; b--) if (y >= CAVE_BANDS[b]) return b
  return 0
}

function caveNewBands() {
  var a = []
  for (var b = 0; b < CAVE_BANDS.length; b++) a.push({ cells: 0, air: 0, water: 0, lava: 0 })
  return a
}

// kind of a block state: 0 solid, 1 air, 2 water, 3 lava (other fluids count as water)
function caveKind(state) {
  if (state.isAir()) return 1
  var fluid = state.getFluidState()
  if (fluid.isEmpty()) return 0
  // FluidState.is(TagKey) is ambiguous to Rhino (TagKey or HolderSet), so compare the fluid type
  var type = fluid.getType()
  return type == CaveFluids.LAVA || type == CaveFluids.FLOWING_LAVA ? 3 : 2
}

function caveAdd(bands, b, kind) {
  var r = bands[b]
  r.cells++
  if (kind == 1) r.air++
  else if (kind == 2) r.water++
  else if (kind == 3) r.lava++
}

function caveBiomeInfo(store, holder) {
  var id = String(holder.unwrapKey().get().location())
  var info = store[id]
  if (!info) {
    // Holder.is(TagKey) can't be called from Rhino: it picks the ResourceLocation overload and KubeJS fails to
    // turn the TagKey into an ID (2026-11-21). Walk holder.tags() instead.
    var tags = []
    var it = holder.tags().iterator()
    while (it.hasNext()) {
      var name = String(it.next().location())
      if (CAVE_TAGS.indexOf(name) >= 0) tags.push(name)
    }
    info = { biome: id, tags: tags, open: 0, bands: [0, 0, 0, 0, 0], tiles: [] }
    for (var t = 0; t < CAVE_TILES * CAVE_TILES; t++) info.tiles.push(0)
    store[id] = info
  }
  return info
}

function caveWrite(file, report) {
  JsonIO.write(file, CaveJsonParser.parseString(JSON.stringify(report)))
}

function caveSay(ctx, msg) {
  console.info(msg)
  ctx.source.sendSystemMessage(CaveComponent.literal(msg))
}

// highest solid block of a noise column at or below top, or minY - 1
function caveSurface(col, minY, top) {
  for (var y = top; y >= minY; y--) if (caveKind(col.getBlock(y)) == 0) return y
  return minY - 1
}

function caveShare(ctx, radius, step) {
  var started = Date.now()
  var level = ctx.source.getServer().overworld()
  var chunks = level.getChunkSource()
  var generator = chunks.getGenerator()
  var source = generator.getBiomeSource()
  var randomState = chunks.randomState()
  var sampler = randomState.sampler()
  var minY = level.getMinBuildHeight()
  var top = level.getMaxBuildHeight() - 1
  var bands = caveNewBands()
  var biomes = {}
  var tileOpen = []
  for (var t = 0; t < CAVE_TILES * CAVE_TILES; t++) tileOpen.push(0)
  var side = Math.floor((2 * radius) / step) + 1
  var columns = 0
  var i = 0
  for (var x = -radius; x <= radius; x += step, i++) {
    var ti = Math.min(CAVE_TILES - 1, Math.floor((i * CAVE_TILES) / side))
    var j = 0
    for (var z = -radius; z <= radius; z += step, j++) {
      var tile = ti * CAVE_TILES + Math.min(CAVE_TILES - 1, Math.floor((j * CAVE_TILES) / side))
      var col = generator.getBaseColumn(x, z, level, randomState)
      var surface = caveSurface(col, minY, top)
      columns++
      // quart centres strictly below the surface block
      for (var y = minY + 2; y < surface; y += 4) {
        var kind = caveKind(col.getBlock(y))
        var b = caveBand(y)
        caveAdd(bands, b, kind)
        if (kind == 0) continue
        var info = caveBiomeInfo(biomes, source.getNoiseBiome(x >> 2, y >> 2, z >> 2, sampler))
        info.open++
        info.bands[b]++
        info.tiles[tile]++
        tileOpen[tile]++
      }
    }
  }
  var rows = Object.keys(biomes).map(function (k) { return biomes[k] })
  rows.sort(function (p, q) { return q.open - p.open })
  var seconds = Math.round((Date.now() - started) / 100) / 10
  var report = { mode: 'noise', radius: radius, step: step, columns: columns, ySpacing: 4, bands: CAVE_BANDS, tiles: CAVE_TILES, seconds: seconds, byBand: bands, tileOpen: tileOpen, biomes: rows }
  caveWrite('local/caves/cave-share.json', report)
  var cells = 0, open = 0
  bands.forEach(function (r) { cells += r.cells; open += r.air + r.water + r.lava })
  caveSay(ctx, '[caveshare] ' + columns + ' columns in ' + seconds + ' s, open ' + Math.round((1000 * open) / cells) / 10 + '% of ' + cells + ' cells below the surface, ' + rows.length + ' biomes')
  return 1
}

function caveChunks(ctx, patches, size) {
  var started = Date.now()
  var level = ctx.source.getServer().overworld()
  var chunks = level.getChunkSource()
  var generator = chunks.getGenerator()
  var randomState = chunks.randomState()
  var minY = level.getMinBuildHeight()
  var top = level.getMaxBuildHeight() - 1
  var real = caveNewBands()
  var noise = caveNewBands()
  var biomes = {}
  var columns = 0
  var generated = 0
  var genMs = 0 // time inside getChunk: generation (with its neighbours) only, not the sampling
  var patchRows = []
  // open runs: the size of the opening an open block sits in, as sum(len^2) / sum(len) (vertical: ceiling height;
  // horizontal: width along x)
  var vSum = 0, vSum2 = 0, hSum = 0, hSum2 = 0
  var floatPieces = 0, floatBlocks = 0
  for (var p = 0; p < patches; p++) {
    var angle = (2 * Math.PI * p) / patches
    var pcx = Math.round((2500 * Math.cos(angle)) / 16) - Math.floor(size / 2)
    var pcz = Math.round((2500 * Math.sin(angle)) / 16) - Math.floor(size / 2)
    var pOpen = 0, pCells = 0
    for (var cx = pcx; cx < pcx + size; cx++) {
      for (var cz = pcz; cz < pcz + size; cz++) {
        var genStart = Date.now()
        var chunk = level.getChunk(cx, cz, CaveChunkStatus.FULL, true)
        genMs += Date.now() - genStart
        generated++
        for (var lx = 0; lx < 16; lx += 2) {
          for (var lz = 0; lz < 16; lz += 2) {
            var x = cx * 16 + lx
            var z = cz * 16 + lz
            var col = generator.getBaseColumn(x, z, level, randomState)
            var surface = caveSurface(col, minY, top)
            columns++
            var vRun = 0
            // floating pieces: runs of 1-6 non-air, non-fluid blocks with open space directly below and above (cut-off
            // pillars, stalactites, slabs, but also lichen, vines and other wall plants), per column below the noise surface
            var sRun = 0, openBelow = false
            for (var y = minY + 1; y < surface; y++) {
              var b = caveBand(y)
              var nk = caveKind(col.getBlock(y))
              caveAdd(noise, b, nk)
              // section reads avoid MutableBlockPos.set, whose int and double overloads Rhino may find ambiguous
              var rk = caveKind(chunk.getSection(chunk.getSectionIndex(y)).getBlockState(lx, y & 15, lz))
              caveAdd(real, b, rk)
              pCells++
              if (rk == 0) {
                if (vRun > 0) { vSum += vRun; vSum2 += vRun * vRun; vRun = 0 }
                sRun++
                continue
              }
              if (sRun > 0 && sRun <= 6 && openBelow) { floatPieces++; floatBlocks += sRun }
              sRun = 0
              openBelow = true
              vRun++
              pOpen++
              if ((y & 3) != 2) continue // biomes at quart centres only
              var info = caveBiomeInfo(biomes, chunk.getNoiseBiome(x >> 2, y >> 2, z >> 2))
              info.open++
              info.bands[b]++
            }
            if (vRun > 0) { vSum += vRun; vSum2 += vRun * vRun }
          }
        }
      }
    }
    // horizontal runs along x across the whole patch, every 4th row and every 4th level from Y -60 to 48
    // (mostly underground); runs cut by the patch edge count as they are, so this is a relative measure
    for (var hz = pcz * 16 + 2; hz < (pcz + size) * 16; hz += 4) {
      for (var hy = -60; hy <= 48; hy += 4) {
        var hRun = 0
        for (var hx = pcx * 16; hx < (pcx + size) * 16; hx++) {
          var hc = level.getChunk(hx >> 4, hz >> 4, CaveChunkStatus.FULL, true)
          var hk = caveKind(hc.getSection(hc.getSectionIndex(hy)).getBlockState(hx & 15, hy & 15, hz & 15))
          if (hk == 0) {
            if (hRun > 0) { hSum += hRun; hSum2 += hRun * hRun; hRun = 0 }
          } else hRun++
        }
        if (hRun > 0) { hSum += hRun; hSum2 += hRun * hRun }
      }
    }
    patchRows.push({ chunkX: pcx, chunkZ: pcz, size: size, open: Math.round((1000 * pOpen) / pCells) / 10 })
  }
  var rows = Object.keys(biomes).map(function (k) { return biomes[k] })
  rows.forEach(function (r) { delete r.tiles })
  rows.sort(function (a, c) { return c.open - a.open })
  var seconds = Math.round((Date.now() - started) / 100) / 10
  var report = { mode: 'chunks', patches: patchRows, chunks: generated, genSeconds: Math.round(genMs / 100) / 10, columns: columns, columnStep: 2, bands: CAVE_BANDS, seconds: seconds, real: real, noise: noise,
    openRuns: { vertical: vSum ? Math.round((10 * vSum2) / vSum) / 10 : 0, horizontal: hSum ? Math.round((10 * hSum2) / hSum) / 10 : 0 },
    floating: { pieces: floatPieces, blocks: floatBlocks, perThousandColumns: Math.round((10000 * floatPieces) / columns) / 10 }, biomes: rows }
  caveWrite('local/caves/cave-chunks.json', report)
  var rc = 0, ro = 0, nc = 0, no = 0
  real.forEach(function (r) { rc += r.cells; ro += r.air + r.water + r.lava })
  noise.forEach(function (r) { nc += r.cells; no += r.air + r.water + r.lava })
  caveSay(ctx, '[cavechunks] ' + generated + ' chunks in ' + seconds + ' s (' + Math.round(genMs / 100) / 10 + ' s generating), open ' + Math.round((1000 * ro) / rc) / 10 + '% real vs ' + Math.round((1000 * no) / nc) / 10 + '% noise only; open runs v ' + report.openRuns.vertical + ' h ' + report.openRuns.horizontal)
  return 1
}

ServerEvents.commandRegistry(function (event) {
  event.register(CaveCommands.literal('caveshare')
    .requires(function (src) { return src.hasPermission(2) })
    .executes(function (ctx) { return caveShare(ctx, 12000, 96) })
    .then(CaveCommands.argument('radius', CaveInteger.integer(256, 60000))
      .executes(function (ctx) { return caveShare(ctx, CaveInteger.getInteger(ctx, 'radius'), 96) })
      .then(CaveCommands.argument('step', CaveInteger.integer(16, 1024))
        .executes(function (ctx) { return caveShare(ctx, CaveInteger.getInteger(ctx, 'radius'), CaveInteger.getInteger(ctx, 'step')) }))))
  event.register(CaveCommands.literal('cavechunks')
    .requires(function (src) { return src.hasPermission(2) })
    .executes(function (ctx) { return caveChunks(ctx, 8, 6) })
    .then(CaveCommands.argument('patches', CaveInteger.integer(1, 64))
      .executes(function (ctx) { return caveChunks(ctx, CaveInteger.getInteger(ctx, 'patches'), 6) })
      .then(CaveCommands.argument('size', CaveInteger.integer(1, 16))
        .executes(function (ctx) { return caveChunks(ctx, CaveInteger.getInteger(ctx, 'patches'), CaveInteger.getInteger(ctx, 'size')) }))))
})
