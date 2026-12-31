// Never part of the pack: overlay.js --look brings it into the test client. The server half of /factorypage (try_looks.js) asks
// for a page of EMI, and this opens it: what makes an item, what uses it, or its n-th information page alone.
NetworkEvents.dataReceived('factorypage', function (e) {
  var EmiApi = Java.loadClass('dev.emi.emi.api.EmiApi'), EmiStack = Java.loadClass('dev.emi.emi.api.stack.EmiStack')
  var stack = EmiStack['of(net.minecraft.world.item.ItemStack)'](Item.of(e.data.getString('id'))), what = String(e.data.getString('what'))
  if (what == 'makes') EmiApi.displayRecipes(stack)
  else if (what == 'uses') EmiApi.displayUses(stack)
  else {
    var Info = Java.loadClass('dev.emi.emi.api.recipe.EmiInfoRecipe'), pages = []
    EmiApi.getRecipeManager().getRecipesByOutput(stack).forEach(function (recipe) { if (recipe instanceof Info) pages.push(recipe) })
    console.info('factorypage: ' + pages.length + ' information pages of ' + e.data.getString('id'))
    EmiApi.displayRecipe(pages[Number(what) - 1])
  }
})
