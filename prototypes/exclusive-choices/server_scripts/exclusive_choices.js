// Prototype for F5 "How exclusive choices would work". NOT loaded by the pack:
// copy it to minecraft/kubejs/server_scripts/ in a test instance (see ../README.md).
//
// What it does:
//   1. Adds two cheap test recipes per choice, each with an explicit faetouched: ID.
//   2. Locks each recipe behind an Astages stage (path.<choice>.<side>).
//   3. Turns a "pick" (the KubeJS stage pick.<choice>.<side>, which an FTB Quests stage
//      reward, an Easy NPC command or /kubejs stages add can all set) into the Astages
//      stage, and refuses the pick when the other side is already held.
//   4. Unlocks every side when pick.all arrives (the end of the story).
//
// Every call below was read in the installed jars (Astages 2.5.3, KubeJS 2101.7.2);
// nothing here has run in game. Lines marked TO TEST are the ones most likely to need
// a different spelling.

// 'player': each player picks for themselves. 'world': one pick counts for everybody.
const SCOPE = 'player'

// The stage that means "the story is over, everything is unlocked".
const END_PICK = 'pick.all'

// Each choice has two sides. A side lists the crafting recipes it unlocks.
const CHOICES = {
  smith: {
    a: ['faetouched:proto/smith_a_compass'],
    b: ['faetouched:proto/smith_b_clock']
  },
  weaver: {
    a: ['faetouched:proto/weaver_a_spyglass'],
    b: ['faetouched:proto/weaver_b_lantern']
  }
}

function pathStage(choice, side) {
  return 'path.' + choice + '.' + side
}

function otherSide(side) {
  return side == 'a' ? 'b' : 'a'
}

// --- 1. Test recipes (vanilla crafting, so Astages can lock them) -------------------

ServerEvents.recipes(event => {
  event.shapeless('minecraft:compass', ['minecraft:paper', 'minecraft:copper_ingot']).id('faetouched:proto/smith_a_compass')
  event.shapeless('minecraft:clock', ['minecraft:paper', 'minecraft:gold_ingot']).id('faetouched:proto/smith_b_clock')
  event.shapeless('minecraft:spyglass', ['minecraft:paper', 'minecraft:amethyst_shard']).id('faetouched:proto/weaver_a_spyglass')
  event.shapeless('minecraft:lantern', ['minecraft:paper', 'minecraft:torch']).id('faetouched:proto/weaver_b_lantern')
})

// --- 2. Locks ------------------------------------------------------------------------
// Astages clears its restrictions when a reload starts, so they are added again each time
// this script loads. TO TEST: that top-level calls in a server script are the right place,
// and that the recipe type converts from a string. If the log (logs/kubejs/server.log)
// shows a conversion error for 'minecraft:crafting', the fallback below is tried.

function lockRecipe(restrictionId, stage, recipeId) {
  try {
    AStages.addRestrictionForRecipe(restrictionId, stage, 'minecraft:crafting', recipeId)
  } catch (e) {
    console.warn('[choices] recipe type as a string failed, trying the class: ' + e)
    let RecipeType = Java.loadClass('net.minecraft.world.item.crafting.RecipeType')
    AStages.addRestrictionForRecipe(restrictionId, stage, RecipeType.CRAFTING, recipeId)
  }
}

Object.keys(CHOICES).forEach(choice => {
  ['a', 'b'].forEach(side => {
    CHOICES[choice][side].forEach((recipeId, i) => {
      // One restriction per recipe: the Java method takes varargs, and one value is the
      // form that needs no array conversion.
      lockRecipe('faetouched_choice/' + choice + '_' + side + '_' + i, pathStage(choice, side), recipeId)
    })
  })
})

// A hard lock on an item (it can't be picked up, held, placed or used without the stage)
// looks like this. Off by default: it stops a friend handing the item over, which the
// proposal argues against for this pack.
// AStages.addRestrictionForItem('faetouched_choice/smith_a_item', 'path.smith.a', 'minecraft:compass')

// --- 3. Picks ------------------------------------------------------------------------

function holds(player, stage) {
  return SCOPE == 'world' ? AStages.serverHasStage(stage) : AStages.playerHasStage(player, stage)
}

function grant(player, stage) {
  if (SCOPE == 'world') {
    AStages.addStageToServer(stage)
  } else {
    AStages.addStageToPlayer(player, stage)
  }
}

function grantEverything(player) {
  Object.keys(CHOICES).forEach(choice => {
    grant(player, pathStage(choice, 'a'))
    grant(player, pathStage(choice, 'b'))
  })
}

// KubeJS stages are player tags. FTB Quests' stage reward (through FTB XMod Compat),
// Easy NPC's player-tag condition and /kubejs stages add all use them, so the pick
// arrives here whichever of those set it.
PlayerEvents.stageAdded(event => {
  let player = event.player
  let name = String(event.stage)

  if (name == END_PICK) {
    grantEverything(player)
    player.tell(Text.gold('Every path is open to you now.'))
    return
  }

  let m = /^pick\.([a-z0-9_]+)\.(a|b)$/.exec(name)
  if (m == null) return
  let choice = m[1]
  let side = m[2]
  if (CHOICES[choice] == undefined) {
    console.warn('[choices] unknown choice in stage ' + name)
    return
  }

  if (holds(player, pathStage(choice, otherSide(side))) && !player.stages.has(END_PICK)) {
    // The other side is taken: refuse, and take the request back so it can't linger.
    player.stages.remove(name)
    player.tell(Text.red('That path is closed: the other one was chosen for "' + choice + '".'))
    return
  }

  grant(player, pathStage(choice, side))
  player.tell(Text.green('Path chosen: ' + choice + ' ' + side.toUpperCase() + '.'))
})

// --- 4. Guard ------------------------------------------------------------------------
// If someone gets both sides another way (an operator's /astages command, a mistake in a
// quest), take the newer one back. Astages only bridges player stages to KubeJS, so in
// 'world' scope this guard does nothing and the pick handler above is the only gate.
AStageEvents.added(event => {
  let player = event.player
  let m = /^path\.([a-z0-9_]+)\.(a|b)$/.exec(String(event.stage))
  if (m == null || CHOICES[m[1]] == undefined) return
  if (player.stages.has(END_PICK)) return
  if (AStages.playerHasStage(player, pathStage(m[1], otherSide(m[2])))) {
    AStages.removeStageFromPlayer(player, String(event.stage))
    player.tell(Text.red('Both sides of "' + m[1] + '" at once is not allowed; the newer one was removed.'))
  }
})
