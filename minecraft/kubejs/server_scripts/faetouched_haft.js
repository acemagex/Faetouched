// `/haftandhelm kit`: Haft and Helm's test tools and all that mends them, from the loot table faetouched:haft_kit. The last
// pickaxe is nearly due for every symptom: five blocks of stone bring all but the lost head, which takes some 25 more. The items
// are startup_scripts/faetouched_haft.js.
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
