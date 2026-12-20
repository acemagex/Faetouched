// expect TS2367: a subject's kind compared with a name Subject.Kind does not have (always false in game)
(function () {
  var ctx = Heddle.context(level).blockSubject('hearth', pos).build()
  var isBlock = ctx.subject('hearth').get().kind() === 'BLOK'
})()
