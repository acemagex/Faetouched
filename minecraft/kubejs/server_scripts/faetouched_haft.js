// `/haftandhelm kit`: Haft and Helm's test tools and all that mends them, from the loot table faetouched:haft_kit. The last
// pickaxe is nearly due for every symptom: its edge is dull after two blocks of stone, its head loose after three, its haft cracked
// after four, its finish grimy after five. Once the head is loose, each block has 1 chance in 25 to send it off. The items are
// startup_scripts/faetouched_haft.js.
var HaftKitCommands = Java.loadClass('net.minecraft.commands.Commands')

ServerEvents.commandRegistry(function (event) {
  if (!Item.exists('faetouched:haft_pickaxe')) return
  event.register(HaftKitCommands.literal('haftandhelm').then(HaftKitCommands.literal('kit')
    .requires(function (src) { return src.hasPermission(2) })
    .executes(function (ctx) {
      var player = ctx.source.getPlayerOrException()
      ctx.source.server.runCommandSilent('loot give ' + player.username + ' loot faetouched:haft_kit')
      return 1
    })))
})
