#!/usr/bin/env node
// Anneal's rule mutants: proves that the plain tests catch each rule of the heat, the blows and the data readers that could
// break silently. One copy of suite/ in local/temp takes each mutant in turn: one replacement, which must occur
// exactly once, a run of Anneal's tests alone, which must fail in the test class the mutant names, and the file put back.
// The clean copy runs first and must pass.
//
//   node tools/anneal-mutants.js [--only <name prefix>] [--java <JDK folder>]
//
// About 15 s a mutant on this machine, after the first build of the copy.

const fs = require('fs');
const { tempDir } = require('./temp.js');
const path = require('path');
const { spawnSync } = require('child_process');
const { findJdk } = require('./fixes.js');
const { withBuildSlot, PIECE_MINUTES } = require('./headless-slots.js');
const { copySuite } = require('./suite.js');

const ROOT = path.resolve(__dirname, '..');
const JAVA = 'anneal/src/main/java/dev/acemagex/anneal/';

const MUTANTS = [
  { name: 'a hearth works a pull out from the last stored reading of the fire', file: JAVA + 'rules/Fire.java',
    from: 'soak, extra(blaze, piece.at()), fade)', to: 'soak, blaze.extra(), fade)', expect: 'CourseTest' },
  { name: 'an unattended hearth can burn', file: JAVA + 'rules/Fire.java',
    from: 'Math.min(stands, metal.burnsFrom() - SHORT_OF_BURNING)', to: 'stands', expect: 'CourseTest' },
  { name: 'the bellows take pulls without end', file: JAVA + 'rules/Fire.java',
    from: 'Math.min(most, extra(blaze, now) + pull)', to: 'extra(blaze, now) + pull', expect: 'FireTest' },
  { name: 'a stroke can be cut short', file: JAVA + 'rules/Fire.java',
    from: 'now - blaze.at() >= stroke || now < blaze.at()', to: 'true', expect: 'FireTest' },
  { name: 'the fire has no form for a fade as long as the soak', file: JAVA + 'rules/Course.java',
    from: 'return Math.abs(fade - soak) < 1e-6 * soak;', to: 'return false;', expect: 'CourseTest' },
  { name: 'the count of burning ticks misses the turn', file: JAVA + 'rules/Course.java',
    from: 'final double turn = course.turn();', to: 'final double turn = Double.NaN;', expect: 'CourseTest' },
  { name: 'the count of burning ticks is one off', file: JAVA + 'rules/Course.java',
    from: 'return atFirst ? same - first + 1 : last - other + 1;', to: 'return atFirst ? same - first : last - other + 1;', expect: 'CourseTest' },
  { name: 'a clock behind the reading heats the piece', file: JAVA + 'rules/Piece.java',
    from: 'return now <= at ? degrees : course.at(now - at);', to: 'return course.at(now - at);', expect: 'CourseTest' },
  { name: 'burning goes on past the limit', file: JAVA + 'rules/Piece.java',
    from: 'Math.min(shaping.burn().most(), burnt + Course.above', to: 'Math.max(0, burnt + Course.above', expect: 'PieceTest' },
  { name: 'a piece burnt to its limit is lost once cool', file: JAVA + 'rules/Piece.java',
    from: 'spent(shaping) && metal.band(degrees).burns()', to: 'spent(shaping)', expect: 'PieceTest' },
  { name: 'a piece is taken at the first word', file: JAVA + 'rules/Piece.java',
    from: 'at - told >= shaping.burn().most() - shaping.burn().warn()', to: 'true', expect: 'PieceTest' },
  { name: 'a word from a clock ahead of this one counts', file: JAVA + 'rules/Piece.java',
    from: 'told <= now ? told : UNTOLD', to: 'told', expect: 'PieceTest' },
  { name: 'a warning is forgotten out of the fire', file: JAVA + 'rules/Piece.java',
    from: 'heats, true, blows, cracks, told, quenched);', to: 'heats, true, blows, cracks, UNTOLD, quenched);', expect: 'PieceTest' },
  { name: 'every word is the first', file: JAVA + 'rules/Piece.java',
    from: 'if (told != UNTOLD || !spent(shaping)) return this;', to: 'if (!spent(shaping)) return this;', expect: 'PieceTest' },
  { name: 'metal too hot is called too cold', file: JAVA + 'rules/Metal.java',
    from: 'bands.subList(0, i).stream().anyMatch(Band::works)', to: 'false', expect: 'PieceTest' },
  { name: 'a client is sent another pace of cooling', file: JAVA + 'data/MetalFile.java',
    from: 'new Air(m.air(), m.slow())', to: 'new Air(m.air(), m.slow() + 1)', expect: 'CourseTest' },
  { name: 'a number loses what is after its point', file: JAVA + 'data/Strict.java',
    from: 'v == Math.rint(v) ? DataResult.success((int) (double) v)', to: 'true ? DataResult.success((int) (double) v)', expect: 'DefinitionsTest' },
  { name: 'a file that is no JSON is not counted', file: JAVA + 'data/Definitions.java',
    from: 'files.unread().forEach(refuse);', to: 'files.unread().forEach(log);', expect: 'DefinitionsTest' },
  { name: 'taking a piece out begins a heat', file: JAVA + 'rules/Piece.java',
    from: 'return new Piece(degrees, at, burnt, heats, true, blows, cracks, told, quenched);', to: 'return new Piece(degrees, at, burnt, heats + 1, true, blows, cracks, told, quenched);', expect: 'PieceTest' },
  { name: 'the score of a finished blade shows as a raw key', file: 'anneal/src/main/resources/assets/anneal/lang/en_us.json',
    from: '"quale.anneal.forging"', to: '"quale.anneal.forged"', expect: 'LangTest' },
  { name: 'a sound has no subtitle', file: 'anneal/src/main/resources/assets/anneal/lang/en_us.json',
    from: '"anneal.subtitle.sparks"', to: '"anneal.subtitle.spark"', expect: 'LangTest' },
  { name: 'the last warning before a piece breaks shows as a raw key', file: 'anneal/src/main/resources/assets/anneal/lang/en_us.json',
    from: '"anneal.strike.cracked.near"', to: '"anneal.strike.cracked.close"', expect: 'LangTest' },
  { name: 'every blow is a heat', file: JAVA + 'rules/Piece.java',
    from: 'fresh ? heats + 1 : heats, false,', to: 'heats + 1, false,', expect: 'PieceTest' },
  { name: 'a blow beside its mark shapes', file: JAVA + 'rules/Piece.java',
    from: 'well ? Math.min(shaping.blows(), blows + 1) : blows,', to: 'Math.min(shaping.blows(), blows + 1),', expect: 'PieceTest' },
  { name: 'a cold blow shapes', file: JAVA + 'rules/Piece.java',
    from: 'heats, fresh, blows, cracks + 1, told', to: 'heats, fresh, blows + 1, cracks + 1, told', expect: 'PieceTest' },
  { name: 'one crack more is borne', file: JAVA + 'rules/Piece.java',
    from: 'next.cracks() >= shaping.crack().most() ? Blow.BROKEN', to: 'next.cracks() > shaping.crack().most() ? Blow.BROKEN', expect: 'PieceTest' },
  { name: 'a blow takes no heat', file: JAVA + 'rules/Piece.java',
    from: 'Math.max(Math.min(degrees, metal.air()), degrees - shaping.chill())', to: 'degrees', expect: 'PieceTest' },
  { name: 'a blow can cool a piece below the air', file: JAVA + 'rules/Piece.java',
    from: 'Math.max(Math.min(degrees, metal.air()), degrees - shaping.chill())', to: 'degrees - shaping.chill()', expect: 'PieceTest' },
  { name: 'heats cost nothing', file: JAVA + 'rules/Shaping.java',
    from: 'forging.perHeat() * Math.max(0, piece.heats() - forging.heats())', to: '0', expect: 'PieceTest' },
  { name: 'cracks cost nothing', file: JAVA + 'rules/Shaping.java',
    from: 'forging.perCrack() * piece.cracks()', to: '0', expect: 'PieceTest' },
  { name: 'white heat leaves a dark thing dark', file: JAVA + 'rules/Metal.java',
    from: 'return glow(degrees) * least * least;', to: 'return 0;', expect: 'PieceTest' },
  { name: 'whatever glows turns white', file: JAVA + 'rules/Metal.java',
    from: 'return glow(degrees) * least * least;', to: 'return glow(degrees);', expect: 'PieceTest' },
  { name: 'the colour jumps at an edge', file: JAVA + 'rules/Metal.java',
    from: 'if (blend <= 0) return degrees >= from ? 1 : 0;', to: 'if (true) return degrees >= from ? 1 : 0;', expect: 'PieceTest' },
  { name: 'an unknown key passes', file: JAVA + 'data/Strict.java',
    from: 'if (own == null) wrong.add(', to: 'if (own == null) System.out.println(', expect: 'DefinitionsTest' },
  { name: 'the other spelling is not known', file: JAVA + 'data/Strict.java',
    from: 'Spelling.other(key).filter(known::contains).orElse(null)', to: 'null', expect: 'DefinitionsTest' },
  { name: 'both spellings pass', file: JAVA + 'data/Strict.java',
    from: 'else if (!seen.add(own)) wrong.add(', to: 'else if (!seen.add(own)) System.out.println(', expect: 'DefinitionsTest' },
  { name: 'bands in any order', file: JAVA + 'data/MetalFile.java',
    from: 'if (b.from() <= under.from()) {', to: 'if (false) {', expect: 'DefinitionsTest' },
  { name: 'a danger never shown', file: JAVA + 'data/WorkFile.java',
    from: 'validate(l -> l.warn() < l.limit()', to: 'validate(l -> true', expect: 'DefinitionsTest' },
  { name: 'a work of a metal that did not load', file: JAVA + 'data/Definitions.java',
    from: 'if (!metals.containsKey(w.metal()))', to: 'if (false)', expect: 'DefinitionsTest' },
  { name: 'two works of one blank', file: JAVA + 'data/Definitions.java',
    from: 'if (work.pattern().isEmpty() || other.pattern().isEmpty())', to: 'if (false)', expect: 'DefinitionsTest' },
  { name: 'two works of one blank may have one pattern', file: JAVA + 'data/Definitions.java',
    from: 'if (work.pattern().equals(other.pattern()))', to: 'if (false)', expect: 'DefinitionsTest' },
  { name: 'works of one blank may crack at other limits', file: JAVA + 'data/Definitions.java',
    from: 'if (!work.shaping().crack().equals(other.shaping().crack()))', to: 'if (false)', expect: 'DefinitionsTest' },
  { name: 'a blank of several works takes the first with no pattern', file: JAVA + 'data/Definitions.java',
    from: 'pattern.isPresent() && works.get(id).pattern().equals(pattern)', to: 'pattern.isEmpty() || works.get(id).pattern().equals(pattern)', expect: 'DefinitionsTest' },
  { name: 'a piece begun can still become something else', file: JAVA + 'data/Definitions.java',
    from: 'return blows == 0 && forks(work.blank());', to: 'return forks(work.blank());', expect: 'DefinitionsTest' },
  { name: 'only the first branch is followed back', file: JAVA + 'data/Definitions.java',
    from: 'all.allOfBlank(at.result().item())', to: 'all.ofBlank(at.result().item()).stream().toList()', expect: 'DefinitionsTest' },
  { name: 'a finish that cannot be read passes', file: JAVA + 'data/Definitions.java',
    from: 'read.isError() ? read.error().map(DataResult.Error::message) : end.error().map(DataResult.Error::message)', to: 'read.error().map(DataResult.Error::message)', expect: 'DefinitionsTest' },
  { name: 'a finish whose conditions fail is read all the same', file: JAVA + 'data/Definitions.java',
    from: 'if (!holds.test(json.getAsJsonObject())) return', to: 'if (false) return', expect: 'DefinitionsTest' },
  { name: 'a component sent short', file: JAVA + 'piece/PieceState.java',
    from: 'buf.writeVarInt(p.cracks());', to: 'buf.writeVarInt(0);', expect: 'PieceStateTest' },
  { name: 'a warning is not saved', file: JAVA + 'piece/PieceState.java',
    from: '.forGetter(Piece::told)', to: '.forGetter(p -> Piece.UNTOLD)', expect: 'PieceStateTest' },
  { name: 'the strike step rounds its interval down', file: JAVA + 'strike/StrikeStep.java',
    from: 'Strict.whole(1, 100).optionalFieldOf("interval", 5)', to: 'Codec.intRange(1, 100).optionalFieldOf("interval", 5)', expect: 'StrikeSettingsTest' },
  { name: 'laid down, a piece says nothing of its limit', file: JAVA + 'rules/Piece.java',
    from: 'burnt, heats, fresh, blows, cracks, at, quenched);', to: 'burnt, heats, fresh, blows, cracks, UNTOLD, quenched);', expect: 'PieceTest' },
  { name: 'the attack key undoes a stroke half drawn', file: JAVA + 'station/Visit.java',
    from: 'stroke.began().isPresent() && stroke.end().isEmpty()', to: 'false', expect: 'VisitTest' },
  { name: 'a stroke that is over still holds the smith', file: JAVA + 'station/Visit.java',
    from: 'stroke.began().isPresent() && stroke.end().isEmpty()', to: 'stroke.began().isPresent()', expect: 'VisitTest' },
  { name: 'at the trough burning hides the cracks', file: JAVA + 'piece/Reading.java',
    from: 'crackWord().or(() -> burnWord(brief))', to: 'burnWord(brief).or(this::crackWord)', expect: 'ReadingTest' },
  { name: 'a danger is said in full after the reason', file: JAVA + 'piece/Reading.java',
    from: 'brief ? "anneal.danger.spent.cut" : ', to: '', expect: 'PlungesTest' },
  { name: 'a stroke cut short is told only of a piece that hardened', file: JAVA + 'quench/Plunges.java',
    from: 'line("anneal.quench.soft", cut, after.hardening())', to: 'line("anneal.quench.soft", Optional.empty(), after.hardening())', expect: 'PlungesTest' },
  { name: 'a crack hides why the stroke was cut short', file: JAVA + 'quench/Plunges.java',
    from: 'line("anneal.quench.cracked", cut, cracks, most)', to: 'line("anneal.quench.cracked", Optional.empty(), cracks, most)', expect: 'PlungesTest' },
  { name: 'close to breaking, a stroke cut short has no reason', file: JAVA + 'quench/Plunges.java',
    from: 'line("anneal.quench.cracked.near", cut, cracks, most)', to: 'line("anneal.quench.cracked.near", Optional.empty(), cracks, most)', expect: 'PlungesTest' },
  { name: 'the last blow finishes what wants the quench', file: JAVA + 'rules/Piece.java',
    from: 'shaping.quench().isPresent() ? Blow.FORGED : Blow.FINISHED', to: 'Blow.FINISHED', expect: 'QuenchTest' },
  { name: 'a bath takes any colour as bright enough', file: JAVA + 'rules/Bath.java',
    from: 'if (degrees < metal.hardensFrom() - forgives) return Fit.TOO_DULL;', to: '', expect: 'QuenchTest' },
  { name: 'a bath takes no colour as too bright', file: JAVA + 'rules/Bath.java',
    from: 'degrees < metal.hardensTo() + forgives ? Fit.RIGHT : Fit.TOO_BRIGHT', to: 'Fit.RIGHT', expect: 'QuenchTest' },
  { name: 'oil forgives nothing', file: JAVA + 'rules/Bath.java',
    from: 'metal.hardensFrom() - forgives', to: 'metal.hardensFrom()', expect: 'QuenchTest' },
  { name: 'a dull dip takes the hardness away', file: JAVA + 'rules/Piece.java',
    from: 'new Quenched(warp, quenched.hardness(), quenched.peak())', to: 'new Quenched(warp, 0, 0)', expect: 'QuenchTest' },
  { name: 'oil hardens as water does', file: JAVA + 'rules/Piece.java',
    from: 'new Quenched(warp, bath.hardness(), is)', to: 'new Quenched(warp, 1, is)', expect: 'QuenchTest' },
  { name: 'too bright a quench cracks nothing', file: JAVA + 'rules/Piece.java',
    from: 'this.cracks + (cracks ? 1 : 0)', to: 'this.cracks', expect: 'QuenchTest' },
  { name: 'the last crack of a quench breaks nothing', file: JAVA + 'rules/Piece.java',
    from: '? Plunge.BROKEN : Plunge.CRACKED', to: '? Plunge.CRACKED : Plunge.CRACKED', expect: 'QuenchTest' },
  { name: 'a bath can warm a piece', file: JAVA + 'rules/Piece.java',
    from: 'Math.min(degrees, bath.to())', to: 'bath.to()', expect: 'QuenchTest' },
  { name: 'a second plunge straightens it', file: JAVA + 'rules/Piece.java',
    from: 'quenched.warp() + 1 - straight', to: '1 - straight', expect: 'QuenchTest' },
  { name: 'a temper colour goes as the edge cools', file: JAVA + 'rules/Quenched.java',
    from: 'Math.max(peak, degrees)', to: 'degrees', expect: 'QuenchTest' },
  { name: 'past blue it stays hard', file: JAVA + 'rules/Quenched.java',
    from: 'most >= metal.temper().gone()', to: 'false', expect: 'QuenchTest' },
  { name: 'losing its hardness straightens a piece', file: JAVA + 'rules/Quenched.java',
    from: 'new Quenched(warp, 0, 0) : ', to: 'new Quenched(0, 0, 0) : ', expect: 'QuenchTest' },
  { name: 'beside the fire is as in it', file: JAVA + 'rules/Fire.java',
    from: 'safe(beside.steady(), metal), beside.soak(), 0, fade)', to: 'safe(beside.steady(), metal), soak, 0, fade)', expect: 'QuenchTest' },
  { name: 'softness costs nothing', file: JAVA + 'rules/Shaping.java',
    from: 'q.soft() * (1 - piece.quenched().hardness())', to: '0', expect: 'QuenchTest' },
  { name: 'warp costs nothing', file: JAVA + 'rules/Shaping.java',
    from: 'q.warp() * piece.quenched().warp()', to: '0', expect: 'QuenchTest' },
  { name: 'a temper colour is drawn before its time', file: JAVA + 'rules/Metal.java',
    from: 'Math.clamp(1 - (next.from() - peak) / TURNS, 0, 1)', to: '1', expect: 'QuenchTest' },
  { name: 'a metal that hardens needs no temper', file: JAVA + 'data/MetalFile.java',
    from: 'if (colours.isEmpty()) return DataResult.error(', to: 'if (false) return DataResult.error(', expect: 'DefinitionsTest' },
  { name: 'a metal is hard where it can be hardened again', file: JAVA + 'data/MetalFile.java',
    from: 'if (m.temper().gone() > m.hardensFrom())', to: 'if (false)', expect: 'DefinitionsTest' },
  { name: 'the plunge takes any number of strokes', file: 'anneal/src/main/resources/data/anneal/stint/sequence/quench.json',
    from: ', "stroke": { "within": 20 }', to: '', expect: 'ShippedStintsTest' },
  { name: 'the plunge must be drawn before the visit can end', file: 'anneal/src/main/resources/data/anneal/stint/sequence/quench.json',
    from: '"stint:trace", "optional": true,', to: '"stint:trace",', expect: 'ShippedStintsTest' },
  { name: 'two baths of one fluid', file: JAVA + 'data/Definitions.java',
    from: 'if (other == null) baths.put(id, bath);', to: 'if (true) baths.put(id, bath);', expect: 'DefinitionsTest' },
  { name: 'a work is quenched whose metal never hardens', file: JAVA + 'data/Definitions.java',
    from: 'if (w.shaping().quench().isPresent() && !metals.get(w.metal()).hardens()) {', to: 'if (false) {', expect: 'DefinitionsTest' },
  { name: 'a piece forgets its hardness as it is sent', file: JAVA + 'piece/PieceState.java',
    from: 'buf.writeDouble(p.quenched().hardness());', to: 'buf.writeDouble(0);', expect: 'PieceStateTest' },
  { name: 'a piece forgets its temper as it is saved', file: JAVA + 'piece/PieceState.java',
    from: '.forGetter(Quenched::peak)', to: '.forGetter(q -> 0.0)', expect: 'PieceStateTest' },
  { name: 'straw is the lowest step of the temper, which is never shown', file: 'anneal/src/main/resources/data/anneal/qualia/quale/temper.json',
    from: '["untempered", "straw"', to: '["straw"', expect: 'LangTest' },
  { name: 'a blade carries a temper one step too low, straw as none at all', file: 'anneal/src/main/resources/data/anneal/anneal/work/plain_blade.json',
    from: '"number": { "type": "sum", "terms": [ { "type": "anneal:temper" }, 1 ] }', to: '"number": { "type": "anneal:temper" }', expect: 'LangTest' },
  { name: 'a layer burns away at the first pull after the word', file: JAVA + 'rules/Burn.java',
    from: 'if (told < smelt.grace()) return new Pulled(next, Pull.PULLED);', to: '', expect: 'BurnTest' },
  { name: 'the word that a layer can go is never said', file: JAVA + 'rules/Burn.java',
    from: 'if (told == UNTOLD || !heard) return new Pulled(next.with(charge, 0, burnt, 0, fuel), Pull.TOLD);', to: '', expect: 'BurnTest' },
  { name: 'the word counts on after the flame has left white', file: JAVA + 'rules/Burn.java',
    from: 'next.with(formed, idle, recovered, UNTOLD, fuel - 1)', to: 'next.with(formed, idle, recovered, told, fuel - 1)', expect: 'BurnTest' },
  { name: 'slag goes on forming in a fire at rest', file: JAVA + 'rules/Burn.java',
    from: ': next.with(charge, idle, recovered, UNTOLD, fuel);', to: ': next.with(charge.dulled(), idle, recovered, UNTOLD, fuel);', expect: 'BurnTest' },
  { name: 'a fire at rest burns fuel', file: JAVA + 'rules/Burn.java',
    from: ': next.with(charge, idle, recovered, UNTOLD, fuel);', to: ': next.with(charge, idle, recovered, UNTOLD, fuel - 1);', expect: 'BurnTest' },
  { name: 'a pull does not wake a fire at rest', file: JAVA + 'rules/Burn.java',
    from: 'furnace.stroke(), 0, burnt, white', to: 'furnace.stroke(), idle, burnt, white', expect: 'BurnTest' },
  { name: 'a layer that burns away takes metal below it', file: JAVA + 'rules/Charge.java',
    from: 'new Charge(ore - 1, made, gone + 1, 0, right, dull, white, seed)', to: 'new Charge(ore - 1, Math.max(0, made - 1), gone + 1, 0, right, dull, white, seed)', expect: 'BurnTest' },
  { name: 'every layer of a charge draws alike', file: JAVA + 'rules/Charge.java',
    from: 'chance(seed, over() ? gone : gone + 1)', to: 'chance(seed, 1)', expect: 'BurnTest' },
  { name: 'a dull flame spoils ore before there is metal', file: JAVA + 'rules/Charge.java',
    from: 'return right == 0 ? this : new Charge', to: 'return new Charge', expect: 'BurnTest' },
  { name: 'burning does not count against the Purity', file: JAVA + 'rules/Charge.java',
    from: '(long) right + dull + white', to: '(long) right + dull', expect: 'BurnTest' },
  { name: 'a hot enough file smelts by itself', file: JAVA + 'rules/Bloomery.java',
    from: 'Math.min(Math.max(draws + drifted, Math.min(draws, low(smelt))), smelt.from() - SHORT_OF_FORMING)', to: 'Math.max(draws + drifted, Math.min(draws, low(smelt)))', expect: 'BurnTest' },
  { name: 'a furnace is weighed on a key that presses every tick', file: JAVA + 'rules/Bloomery.java',
    from: 'Math.max(1, Math.ceilDiv(stroke, KEY)) * KEY', to: 'Math.max(1, stroke)', expect: 'BurnTest' },
  { name: 'any furnace suits any metal', file: JAVA + 'rules/Bloomery.java',
    from: 'return alone(smelt, -1, 0) >= low(smelt);', to: 'return true;', expect: 'BurnTest' },
  { name: 'a furnace is weighed on a layer that draws like the mean', file: JAVA + 'rules/Bloomery.java',
    from: 'alone(smelt, -1, 0)', to: 'alone(smelt, 0, 0)', expect: 'BurnTest' },
  { name: 'the word to one smith counts for every other', file: JAVA + 'rules/Burn.java',
    from: 'told == UNTOLD || !heard', to: 'told == UNTOLD', expect: 'BurnTest' },
  { name: 'the last layer takes the heat from the pieces', file: JAVA + 'rules/Burn.java',
    from: 'return charge.over() ? this : new Burn(', to: 'return new Burn(', expect: 'BurnTest' },
  { name: 'the pieces are as hot as a layer that never was', file: JAVA + 'rules/Charge.java',
    from: 'over() ? gone : gone + 1', to: 'gone + 1', expect: 'BurnTest' },
  { name: 'a charge with less than no time in a colour is read', file: JAVA + 'piece/ChargeState.java',
    from: 'Codec.intRange(0, Integer.MAX_VALUE)', to: 'Codec.INT', expect: 'ChargeStateTest' },
  // the hearth's fuel
  { name: 'a hearth burns more fuel than lies there', file: JAVA + 'rules/Embers.java',
    from: 'Math.min(Math.max(0, now - at), lasts())', to: 'Math.max(0, now - at)', expect: 'EmbersTest' },
  { name: 'the next fuel catches a tick late', file: JAVA + 'rules/Embers.java',
    from: 'Math.ceilDiv(gone - left, (long) worth)', to: 'Math.floorDiv(gone - left, (long) worth)', expect: 'EmbersTest' },
  { name: 'a hearth with nothing in it uses fuel', file: JAVA + 'rules/Embers.java',
    from: 'return new Embers(left, more, worth, now);', to: 'return burnt(now);', expect: 'EmbersTest' },
  { name: 'the bellows of another world drive the fire here', file: JAVA + 'rules/Fire.java',
    from: 'return at > now ? NONE : this;', to: 'return this;', expect: 'FireTest' },
  { name: 'a piece from another world keeps its clock', file: JAVA + 'rules/Piece.java',
    from: 'return at <= now ? this : new Piece(', to: 'return true ? this : new Piece(', expect: 'FireTest' },
  { name: 'fuel lasts in a hearth as in a furnace', file: JAVA + 'rules/Fire.java',
    from: 'Math.floor(furnaceTicks * fuel)', to: 'furnaceTicks', expect: 'FireTest' },
  { name: 'out of the fire a piece keeps its heat', file: JAVA + 'piece/Reading.java',
    from: 'now.settled(metal.cooling(now.degrees()), metal, work.shaping(), time)', to: 'now', expect: 'ReadingTest' },
  { name: 'what burns for a moment burns for nothing', file: JAVA + 'rules/Bloomery.java',
    from: 'Math.max(1, Math.floor(furnaceTicks * fuel))', to: 'Math.floor(furnaceTicks * fuel)', expect: 'BurnTest' },
  // how steady a fuel burns
  { name: 'the word goes on though the flame has drifted out of white', file: JAVA + 'rules/Burn.java',
    from: 'white ? told : UNTOLD', to: 'told', expect: 'BurnTest' },
  { name: 'an unsteady flame jumps', file: JAVA + 'rules/Charge.java',
    from: 'chance(~seed, time / DRIFTS + 1) * (1 - part) + chance(~seed, time / DRIFTS + 2) * part', to: 'chance(~seed, time / DRIFTS + 1)', expect: 'BurnTest' },
  { name: 'the next fuel burns as steady as the last', file: JAVA + 'rules/Burn.java',
    from: 'fuel + ticks, drift)', to: 'fuel + ticks, this.drift)', expect: 'BurnTest' },
  { name: 'on a wild fuel a key held down smelts', file: JAVA + 'rules/Bloomery.java',
    from: 'Math.max(draws + drifted, Math.min(draws, low(smelt)))', to: 'draws + drifted', expect: 'BurnTest' },
  { name: 'no fuel lets the flame drift down', file: JAVA + 'rules/Bloomery.java',
    from: 'Math.min(draws, low(smelt))', to: 'draws', expect: 'BurnTest' },
  { name: 'a furnace is weighed as if its pulls never sank', file: JAVA + 'rules/Bloomery.java',
    from: 'smelt.white() - together * left', to: 'smelt.white() - together', expect: 'BurnTest' },
  { name: 'a furnace may take its time to come to white', file: JAVA + 'rules/Bloomery.java',
    from: '(smelt.forms() - 1) / beat', to: '100_000', expect: 'BurnTest' },
  { name: 'two fuel files may name one fuel', file: JAVA + 'data/Definitions.java',
    from: 'if (other == null) fuels.put(id, fuel);', to: 'if (true) fuels.put(id, fuel);', expect: 'DefinitionsTest' },
  // a piece that goes on with its next work
  { name: 'hammered clean, a lump has lost its cracks', file: JAVA + 'rules/Piece.java',
    from: 'new Piece(degrees, at, burnt, 0, false, 0, cracks, burnt', to: 'new Piece(degrees, at, burnt, 0, false, 0, 0, burnt', expect: 'PieceTest' },
  { name: 'the heat a clean lump keeps is a heat of the blade', file: JAVA + 'rules/Piece.java',
    from: 'new Piece(degrees, at, burnt, 0, false, 0, cracks, burnt', to: 'new Piece(degrees, at, burnt, 0, true, 0, cracks, burnt', expect: 'PieceTest' },
  { name: 'the word of one limit counts for the next one', file: JAVA + 'rules/Piece.java',
    from: 'burnt < next.burn().most() ? UNTOLD : told', to: 'told', expect: 'PieceTest' },
  { name: 'a lump burnt nearly to its limit says so of its cracks alone', file: JAVA + 'piece/Reading.java',
    from: 'Stream.of(burnWord(), crackWord())', to: 'Stream.of(crackWord())', expect: 'ReadingTest' },
  { name: 'two dangers go after the long line', file: JAVA + 'piece/Reading.java',
    from: 'dangers.size() > 1 ? shorter : line', to: 'line', expect: 'ReadingTest' },
  { name: 'a work that wants the quench goes on under the hammer', file: JAVA + 'data/Definitions.java',
    from: 'work.shaping().quench().isPresent() ? Optional.empty() : ', to: '', expect: 'DefinitionsTest' },
  { name: 'one lump goes on as two blades', file: JAVA + 'data/Definitions.java',
    from: 'if (work.result().count() > 1)', to: 'if (false)', expect: 'DefinitionsTest' },
  { name: 'a lump goes on as a blade of another metal', file: JAVA + 'data/Definitions.java',
    from: 'if (!works.get(next.get()).metal().equals(work.metal()))', to: 'if (false)', expect: 'DefinitionsTest' },
  { name: 'a work may lead back to itself', file: JAVA + 'data/Definitions.java',
    from: 'if (then.equals(id))', to: 'if (false)', expect: 'DefinitionsTest' },
  // the best Forging a metal gives
  { name: 'poor iron forges as well as the smith can', file: JAVA + 'piece/Reading.java',
    from: 'work.shaping().score(now) * metal.best().at(purity)', to: 'work.shaping().score(now)', expect: 'ReadingTest' },
  { name: 'the purest iron forges no better than the poorest', file: JAVA + 'rules/Metal.java',
    from: 'return purity == 100 ? pure : poor + (pure - poor) * purity / 100;', to: 'return poor;', expect: 'ReadingTest' },
  { name: 'on poor iron no fault of the smith shows', file: JAVA + 'piece/Reading.java',
    from: 'work.shaping().score(now) * metal.best().at(purity)', to: 'Math.min(work.shaping().score(now), metal.best().at(purity))', expect: 'ReadingTest' },
  { name: 'the purest metal gives a little more than its best', file: JAVA + 'rules/Metal.java',
    from: 'purity == 100 ? pure : poor + (pure - poor)', to: 'poor + (pure - poor)', expect: 'ReadingTest' },
  { name: 'a smith reads one percent more than the blade carries', file: JAVA + 'piece/Reading.java',
    from: '? whole : Math.floor(value)', to: '? whole : whole', expect: 'ReadingTest' },
  { name: 'cleaner metal may be the worse', file: JAVA + 'data/MetalFile.java',
    from: 'b -> b.poor() <= b.pure()', to: 'b -> true', expect: 'DefinitionsTest' },
  { name: 'a layer may be more than a hand can hold', file: JAVA + 'data/Definitions.java',
    from: 'charge.count() > stack ?', to: 'false ?', expect: 'DefinitionsTest' },
  { name: 'two charge files may name one ore', file: JAVA + 'data/Definitions.java',
    from: ': ores.containsKey(charge.ore()) ?', to: ': false ?', expect: 'DefinitionsTest' },
  { name: 'a metal with no colour to hold is smelted', file: JAVA + 'data/Definitions.java',
    from: ': !Smelt.smeltable(metal) ?', to: ': false ?', expect: 'DefinitionsTest' },
  { name: 'the heat of the bloomery counts as a heat', file: JAVA + 'rules/Piece.java',
    from: 'new Piece(degrees, now, 0, 0, false, 0, 0, UNTOLD, Quenched.NEVER)', to: 'new Piece(degrees, now, 0, 0, true, 0, 0, UNTOLD, Quenched.NEVER)', expect: 'PieceTest' },
];

const USAGE = `usage: node tools/anneal-mutants.js [--only <name prefix>] [--java <JDK folder>]
With no option, all ${MUTANTS.length} mutants run, about 15 s each.`;

function args() {
  const a = process.argv.slice(2);
  if (a.includes('--help') || a.includes('-h')) return { help: true };
  const opts = {};
  for (let i = 0; i < a.length; i += 2) {
    if (a[i] !== '--only' && a[i] !== '--java') throw new Error(`anneal-mutants: unknown option ${a[i]}\n${USAGE}`);
    if (!a[i + 1] || a[i + 1].startsWith('--')) throw new Error(`anneal-mutants: ${a[i]} needs a value\n${USAGE}`);
    opts[a[i].slice(2)] = a[i + 1];
  }
  return opts;
}

function annealTests(jdk, dir) {
  const all = ['--no-daemon', `-Dorg.gradle.java.installations.paths=${jdk.home.split(path.sep).join('/')}`, '-PsourceTree=unstamped', ':anneal:test'];
  const env = { ...process.env, JAVA_HOME: jdk.home };
  const r = withBuildSlot('anneal mutants', (mark) => process.platform === 'win32'
    ? spawnSync('cmd.exe', ['/d', '/s', '/c', `"${[path.join(dir, 'gradlew.bat'), ...mark, ...all].map((x) => `"${x}"`).join(' ')}"`], { cwd: dir, env, encoding: 'utf8', windowsVerbatimArguments: true, maxBuffer: 1 << 26 })
    : spawnSync(path.join(dir, 'gradlew'), [...mark, ...all], { cwd: dir, env, encoding: 'utf8', maxBuffer: 1 << 26 }), { keep: true, minutes: PIECE_MINUTES });
  return { status: r.status, timedOut: r.timedOut, out: (r.stdout || '') + (r.stderr || '') };
}

function main() {
  const opts = args();
  if (opts.help) return console.log(USAGE);
  const chosen = MUTANTS.filter((m) => !opts.only || m.name.startsWith(opts.only));
  if (!chosen.length) throw new Error(`anneal-mutants: no mutant's name starts with "${opts.only}"`);
  const stale = MUTANTS.filter((m) => fs.readFileSync(path.join(ROOT, 'suite', m.file), 'utf8').split(m.from).length !== 2);
  if (stale.length) throw new Error(`anneal-mutants: the text to replace is not in its file exactly once:\n${stale.map((m) => `  ${m.name} (${m.file})`).join('\n')}`);
  const jdk = findJdk(opts.java);
  const base = tempDir('anneal-mutants-');
  const dir = path.join(base, 'suite');
  let missed = 0;
  try {
    copySuite(path.join(ROOT, 'suite'), dir);
    const clean = annealTests(jdk, dir);
    if (clean.status !== 0) {
      console.log(clean.out.split(/\r?\n/).slice(-40).join('\n'));
      throw new Error("anneal-mutants: the clean copy's tests fail; fix them first");
    }
    console.log('anneal-mutants: the clean copy passes');
    for (const m of chosen) {
      const file = path.join(dir, m.file);
      const text = fs.readFileSync(file, 'utf8');
      fs.writeFileSync(file, text.split(m.from).join(m.to));
      const r = annealTests(jdk, dir);
      fs.writeFileSync(file, text);
      const caught = r.status !== 0 && new RegExp(`^${m.expect} > .* FAILED`, 'm').test(r.out);
      if (!caught) missed++;
      const why = r.timedOut ? '; it ran past its time limit' : r.status === 0 ? '; every test passed' : /error: /.test(r.out) ? '; it did not compile' : '';
      console.log(`${caught ? 'BITES ' : 'MISSED'} ${m.name} (expected a failure in ${m.expect}${caught ? '' : why})`);
    }
  } finally {
    fs.rmSync(base, { recursive: true, force: true });
  }
  if (missed) {
    console.log(`anneal-mutants: ${missed} of ${chosen.length} mutant(s) not caught`);
    process.exit(1);
  }
  console.log(`anneal-mutants: OK, each of the ${chosen.length} mutant(s) failed its test`);
}

module.exports = { planted: { in: 'suite', faults: MUTANTS } }; // for tools/check-faults.js
if (require.main === module) {
  try {
    main();
  } catch (e) {
    console.error(e.message);
    process.exit(e.exit || 2);
  }
}
