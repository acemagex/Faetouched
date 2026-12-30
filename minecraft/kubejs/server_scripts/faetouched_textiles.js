// Flax: how its stations are made, and how linen is woven (knowledge/gameplay/textiles.md). Everything between is worked at the
// stations themselves (data/faetouched/handandhearth/process/).
ServerEvents.recipes(function (event) {
  // without them the startup script made nothing
  if (!Item.exists('faetouched:linen_thread') || !Item.exists('faetouched:spinning_wheel')) return

  event.shaped('faetouched:retting_vat', ['P P', 'NPN', 'PPP'], { P: '#minecraft:planks', N: '#c:nuggets/iron' }).id('faetouched:retting_vat')
  event.shaped('faetouched:retting_frame', ['SSS', 'T T', 'SSS'], { S: '#c:rods/wooden', T: '#c:strings' }).id('faetouched:retting_frame')
  event.shaped('faetouched:scutching_board', ['PS', 'P ', 'BB'], { P: '#minecraft:planks', S: '#c:rods/wooden', B: '#minecraft:wooden_slabs' }).id('faetouched:scutching_board')
  event.shaped('faetouched:hackle', ['NNN', 'BBB'], { N: '#c:nuggets/iron', B: '#minecraft:wooden_slabs' }).id('faetouched:hackle')
  event.shaped('faetouched:spinning_wheel', ['SPS', 'PTP', 'BSB'], { S: '#c:rods/wooden', P: '#minecraft:planks', T: '#c:strings', B: '#minecraft:wooden_slabs' }).id('faetouched:spinning_wheel')
  event.shapeless('minecraft:bone_meal', ['faetouched:rotten_stalks', 'faetouched:rotten_stalks', 'faetouched:rotten_stalks']).id('faetouched:bone_meal_from_rotten_stalks')

  // The warp is a thread, and each pass lays another across it; the press beats it close. Cotter tells Qualia all that went in
  // (data/faetouched/qualia/carry/weave_linen.json).
  event.recipes.create.sequenced_assembly(['faetouched:linen'], 'faetouched:linen_thread', [
    event.recipes.create.deploying('faetouched:linen_on_the_loom', ['faetouched:linen_on_the_loom', 'faetouched:linen_thread']),
    event.recipes.create.pressing('faetouched:linen_on_the_loom', 'faetouched:linen_on_the_loom')
  ]).transitionalItem('faetouched:linen_on_the_loom').loops(3).id('faetouched:weave_linen')
})
