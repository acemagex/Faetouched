// expect TS2345: a touch kind TouchKind does not have (KubeJS would throw converting it in game)
(function () {
  var may = Heddle.actions.mayTouch(player, pos, 'brake', 'mypack:quarry')
})()
