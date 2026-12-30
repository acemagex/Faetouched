// The textile craft's machines (knowledge/gameplay/textiles.md), the startup half: a recipe type for each, so that each has its
// own page in EMI. The machines are mbd2/machines/{scutcher,hackler,textile_drum}.json, what they do is
// server_scripts/faetouched_textile_machines.js.
if (Platform.isLoaded('mbd2')) {
  MBDRegistryEvents.recipeType(function (event) {
    var machines = JSON.parse(String(JsonIO.readString('kubejs/data/faetouched/textile_machines.json'))).machines
    Object.keys(machines).forEach(function (id) { event.createRecipeType('faetouched:' + machines[id].type) })
  })
}
