#!/usr/bin/env node
// Stint's mechanic mutants (B-149; suite/stint/docs/api-sketch-0.2.md, section 9.2); 0.3.0's memory step and spike accuracy (B-151, api-sketch-0.3.md section 8): proves that the plain tests catch
// each rule of the vein's mechanics that could break silently: set_props' placement (spacing, buried faces, the grid),
// the web (its loop, its notches, its packed form), the beat's tally (once per beat, the wrong block, the share) and
// the drive's staggered timings. The runner is tools/knack-mutants.js' (each mutant a copy of suite/ of its own, one
// replacement that must occur exactly once, and a run of Stint's tests alone, which must fail in the test class the
// mutant names; the clean copy runs first and must pass).
//
//   node tools/stint-mutants.js [--only <name prefix>] [--java <JDK folder>]
//
// About 30 s a mutant on this machine (Gradle without its daemon).

const fs = require('fs');
const os = require('os');
const path = require('path');
const { spawnSync } = require('child_process');
const { findJdk } = require('./fixes.js');
const { withBuildSlot, PIECE_MINUTES } = require('./headless-slots.js');
const { mainFolder } = require('./game-guard.js');
const { SUITE_MODS } = require('./suite.js');

const ROOT = path.resolve(__dirname, '..');
const JAVA = 'stint/src/main/java/dev/acemagex/stint/';
const HEDDLE = 'heddle/src/main/java/dev/acemagex/heddle/';

const MUTANTS = [
  // B-216: push/pull and how deep it goes
  { name: 'a patch goes on under what covers it', file: JAVA + 'pattern/PatternFaces.java',
    from: 'cells.has(size.index(c)) && !solid(cells, size, c.relative(face))', to: 'cells.has(size.index(c))', expect: 'PatternDepthTest' },
  { name: 'a pulled face goes through wood', file: JAVA + 'pattern/PatternFaces.java',
    from: 'if (!size.inside(at) || solid(cells, size, at) == adding) break;', to: 'if (!size.inside(at) || !adding && !solid(cells, size, at)) break;', expect: 'PatternDepthTest' },
  { name: 'a pushed face goes on past a gap', file: JAVA + 'pattern/PatternFaces.java',
    from: 'if (!size.inside(at) || solid(cells, size, at) == adding) break;', to: 'if (!size.inside(at) || adding && solid(cells, size, at)) break;', expect: 'PatternDepthTest' },
  { name: 'the depth followed though seen end on', file: JAVA + 'pattern/Depth.java',
    from: 'this.endOn = between(look) < END_ON;', to: 'this.endOn = false;', expect: 'PatternDepthTest' },
  { name: 'looking moves what the wheel set', file: JAVA + 'pattern/Depth.java',
    from: 'if (wheel) return false;', to: '', expect: 'PatternDepthTest' },
  { name: 'the first layer lost when the log turns', file: JAVA + 'pattern/Depth.java',
    from: 'through, going, layers, most, step);', to: 'through, going, 1, most, step);', expect: 'PatternDepthTest' },
  { name: 'spacing allows a prop just too close', file: JAVA + 'step/VeinFaces.java',
    from: 'if (s.world().distanceTo(w) < minSpacing - 1e-6) return Optional.of(Refusal.TOO_CLOSE);', to: 'if (s.world().distanceTo(w) < minSpacing - 0.02) return Optional.of(Refusal.TOO_CLOSE);', expect: 'VeinRulesTest' },
  { name: 'a face beside a full block counts as exposed', file: JAVA + 'step/VeinFaces.java',
    from: 'return !members.contains(side) && !full.test(side);', to: 'return !members.contains(side);', expect: 'VeinRulesTest' },
  // since 0.8.0 the shell leaves these faces out (VeinFaces.exposed over a list asks it)
  { name: 'a face beside another member counts as exposed', file: JAVA + 'step/Shell.java',
    from: 'return !set.contains(pos) && !pockets.contains(pos);', to: 'return !pockets.contains(pos);', expect: 'VeinRulesTest' },
  { name: 'the grid lets a cell past its edge through', file: JAVA + 'step/VeinFaces.java',
    from: 'if (cu < 0 || cv < 0 || cu >= grid || cv >= grid) return Optional.of(Refusal.OUTSIDE_GRID);', to: 'if (cu < 0 || cv < 0) return Optional.of(Refusal.OUTSIDE_GRID);', expect: 'VeinRulesTest' },
  { name: 'the web does not close back to the first prop', file: JAVA + 'step/Web.java',
    from: 'final Anchor.Face b = props.get((i + 1) % props.size());', to: 'if (i + 1 >= props.size()) break;\n            final Anchor.Face b = props.get(i + 1);', expect: 'VeinRulesTest' },
  { name: 'notches bunch at the start of each gap', file: JAVA + 'step/Web.java',
    from: 'notches.add((float) (at + len * (m + 1) / (perGap + 1)));', to: 'notches.add((float) (at + (m + 1) * 0.01));', expect: 'VeinRulesTest' },
  { name: 'the web lets more notches than a scene holds', file: JAVA + 'step/Web.java',
    from: 'public static final int MAX_NOTCHES = 63;', to: 'public static final int MAX_NOTCHES = 64;', expect: 'VeinRulesTest' },
  { name: 'a packed face byte is not checked', file: JAVA + 'step/Web.java',
    from: 'if (face[i] < 0 || face[i] > 5) return Optional.empty();', to: 'if (face[i] < 0 || face[i] > 5) face[i] = 1;', expect: 'VeinRulesTest' },
  { name: 'a beat is recorded twice', file: JAVA + 'step/BeatTally.java',
    from: 'if (beat < 0 || beat >= beats.length || beats[(int) beat] != UNPLAYED) return false;', to: 'if (beat < 0 || beat >= beats.length) return false;', expect: 'BeatAndDriveTest' },
  { name: 'a hit at the wrong block counts', file: JAVA + 'step/BeatTally.java',
    from: 'return record(beats, beat, rightBlock ? HIT : MISSED);', to: 'return record(beats, beat, HIT);', expect: 'BeatAndDriveTest' },
  { name: 'the score divides by the beats resolved', file: JAVA + 'step/BeatTally.java',
    from: 'return beats.length == 0 ? 0 : (double) hits(beats) / beats.length;', to: 'return resolved(beats) == 0 ? 0 : (double) hits(beats) / resolved(beats);', expect: 'BeatAndDriveTest' },
  { name: 'a notch beat takes any member', file: JAVA + 'step/BeatStep.java',
    from: 'return w.isPresent() && beat >= 0 && beat < w.get().notches().size() && w.get().notchBlock((int) beat).equals(pos);', to: 'return members.contains(pos);', expect: 'BeatAndDriveTest' },
  { name: 'the drive is not staggered', file: JAVA + 'step/Drive.java',
    from: 'return now + (long) i * stagger;', to: 'return now;', expect: 'BeatAndDriveTest' },
  { name: 'the props reach no client', file: JAVA + 'record/PropStore.java',
    from: 'out.add(t.getCompound("line").copy());', to: '', expect: 'VeinDataTest' },
  { name: 'a prop key is not bounded', file: JAVA + 'record/PropStore.java',
    from: 'if (line.key().length() > MAX_KEY) throw', to: 'if (false) throw', expect: 'VeinDataTest' },
  { name: 'along may name any step', file: JAVA + 'data/Readers.java',
    from: 'if (steps.get(j).id().equals(named.get()) && steps.get(j).typeId().equals(SET_PROPS)) found = true;', to: 'if (steps.get(j).id().equals(named.get())) found = true;', expect: 'VeinDataTest' },
  // 0.3.0 (B-151; docs/api-sketch-0.3.md, section 8): the memory step's rules, spike accuracy and set_props' new checks
  { name: 'recall: the same anchor may flash twice in a row under apart', file: JAVA + 'step/Recall.java',
    from: 'if (repeats == Repeats.APART && k > 0 && i == out[k - 1])', to: 'if (false)', expect: 'RecallRulesTest' },
  { name: 'recall: a frame loses its partial tick in an old world', file: JAVA + 'step/Recall.java',
    from: 'return gameTime + (double) partialTick;', to: 'return gameTime + partialTick;', expect: 'RecallRulesTest' },
  { name: 'recall: a target on the memory step is not named as deprecated', file: JAVA + 'data/StintData.java',
    from: 'd.typeId().equals(dev.acemagex.stint.step.RecallStep.ID)', to: 'false', expect: 'Vein03Test' },
  { name: 'recall: the flashes are not spaced by the gap', file: JAVA + 'step/Recall.java',
    from: 'return show + (long) k * (flash + gap);', to: 'return show + (long) k * flash;', expect: 'RecallRulesTest' },
  { name: 'recall: a notch is right anywhere on its block', file: JAVA + 'step/Recall.java',
    from: 'return a.distanceTo(hit.world()) <= radius + 1e-9;', to: 'return at.pos().equals(hit.pos());', expect: 'RecallRulesTest' },
  { name: 'recall: a miss does not end a one-shot attempt', file: JAVA + 'step/Recall.java',
    from: 'return onMiss == OnMiss.END && answers.contains(Boolean.FALSE);', to: 'return false;', expect: 'RecallRulesTest' },
  { name: 'recall: the score divides by the answers given', file: JAVA + 'step/Recall.java',
    from: 'return (double) right / n;', to: 'return answers.isEmpty() ? 0 : (double) right / answers.size();', expect: 'RecallRulesTest' },
  { name: 'accuracy: a far spike still scores', file: JAVA + 'step/Ideals.java',
    from: 'return Math.max(0, 1 - distance / radius);', to: 'return Math.max(0.25, 1 - distance / radius);', expect: 'RecallRulesTest' },
  { name: 'accuracy: an unset spike is left out of the mean', file: JAVA + 'step/Ideals.java',
    from: 'return Math.max(0, Math.min(1, sum / count));', to: 'return Math.max(0, Math.min(1, sum / Math.max(1, accuracies.size())));', expect: 'RecallRulesTest' },
  { name: 'accuracy: a taken ideal place is matched again', file: JAVA + 'step/Ideals.java',
    from: 'if (taken.contains(i)) continue;', to: '', expect: 'RecallRulesTest' },
  // 0.3.1 and Heddle 0.11.1 (B-168; docs/api-sketch-0.3.1.md): a touch that is not a stint's
  { name: 'input: an unloaded touched block refuses', file: HEDDLE + 'target/Kinds.java', mod: 'heddle',
    from: 'case BlobFill.Result.Unloaded u -> u.at().equals(touched) ? new TargetFound.NotThis()', to: 'case BlobFill.Result.Unloaded u -> false ? new TargetFound.NotThis()', expect: 'BlobAnswerTest' },
  { name: 'input: a miss touches its block', file: JAVA + 'Stint.java',
    from: 'return b.getType() == net.minecraft.world.phys.HitResult.Type.MISS ? Optional.empty()', to: 'return false ? Optional.empty()', expect: 'MissTest' },
  { name: 'input: any refusal is the stint\'s', file: JAVA + 'run/Engine.java',
    from: 'if (touchedBlock.isPresent()) return blocks.contains(touchedBlock.get());', to: 'if (touchedBlock.isPresent()) return true;', expect: 'InputTest' },
  { name: 'input: a spec naming no sets loses its refusals', file: JAVA + 'run/Engine.java',
    from: 'if (blocks.isEmpty() && entities.isEmpty()) return true;', to: 'if (blocks.isEmpty() && entities.isEmpty()) return false;', expect: 'InputTest' },
  { name: 'input: a released record keeps its claim', file: JAVA + 'run/Places.java',
    from: '        if (r.released) return Optional.empty();\n', to: '', expect: 'InputTest' },
  { name: 'input: a target file that throws naming its blocks stops the claim', file: JAVA + 'run/Places.java',
    from: '            } catch (final RuntimeException ex) {\n                failed.accept(f, ex);\n            }', to: '            } catch (final IllegalArgumentException ex) {\n                failed.accept(f, ex);\n            }', expect: 'InputTest' },
  { name: 'input: the session claims no use', file: JAVA + 'run/Sessions.java',
    from: 'Set.of(Claims.ATTACK, Claims.BEAT, Claims.USE)', to: 'Set.of(Claims.ATTACK, Claims.BEAT)', expect: 'InputTest' },
  // 0.4.0 (B-171; docs/api-sketch-0.4.md): the looping showing
  { name: 'recall: a looping showing plays once', file: JAVA + 'step/Recall.java',
    from: '        return litAt(time, passStart(time, show, n, flash, gap, loopGap), n, flash, gap);', to: '        return litAt(time, show, n, flash, gap);', expect: 'RecallRulesTest' },
  { name: 'recall: the pause between passes is ignored', file: JAVA + 'step/Recall.java',
    from: '        return n <= 0 ? 0 : showEnd(0, n, flash, gap) + Math.max(0, loopGap);', to: '        return n <= 0 ? 0 : showEnd(0, n, flash, gap);', expect: 'RecallRulesTest' },
  { name: 'recall: the loop goes on after the first answer', file: JAVA + 'step/Recall.java',
    from: '        return loopGap < 0 || !answered;', to: '        return true;', expect: 'RecallRulesTest' },
  { name: 'recall: a looping replay is refused', file: JAVA + 'step/Recall.java',
    from: '        if (looping) return ReplayAnswer.SILENT;', to: '        if (looping) return ReplayAnswer.REFUSED;', expect: 'RecallRulesTest' },
  { name: 'recall: a one-pass replay is silent', file: JAVA + 'step/Recall.java',
    from: '        if (answered || replaysLeft <= 0 || now < showEnd) return ReplayAnswer.REFUSED;', to: '        if (answered || replaysLeft <= 0 || now < showEnd) return ReplayAnswer.SILENT;', expect: 'RecallRulesTest' },
  { name: 'recall: every begun showing keeps a pause', file: JAVA + 'step/Recall.java',
    from: '        return loop ? loopGap : -1;', to: '        return loopGap;', expect: 'RecallRulesTest' },
  { name: 'recall: a showing loops by default', file: JAVA + 'step/RecallStep.java',
    from: 'j.bool("loop", false)', to: 'j.bool("loop", true)', expect: 'Vein03Test' },
  // 0.5.0 (B-171; docs/api-sketch-0.5.md): the flash's outline and the vein's tint
  { name: 'outline: drawn while the showing is not drawn', file: JAVA + 'step/Recall.java',
    from: '        return hasOutline && drawn && lit >= 0 ? lit : -1;', to: '        return hasOutline && lit >= 0 ? lit : -1;', expect: 'Vein05Test' },
  { name: 'outline: drawn for a step with none', file: JAVA + 'step/Recall.java',
    from: '        return hasOutline && drawn && lit >= 0 ? lit : -1;', to: '        return drawn && lit >= 0 ? lit : -1;', expect: 'Vein05Test' },
  { name: 'outline: dropped at load', file: JAVA + 'step/RecallStep.java',
    from: 'MAX_LOOP_GAP), outline(in), looks(in, j, hitColour)));', to: 'MAX_LOOP_GAP), Optional.empty(), looks(in, j, hitColour)));', expect: 'Vein05Test' },
  { name: 'outline: the width pinned to medium', file: JAVA + 'step/RecallStep.java',
    from: '            t.putString(\"outline_width\", o.width().name().toLowerCase(java.util.Locale.ROOT));', to: '            t.putString(\"outline_width\", \"medium\");', expect: 'Vein05Test' },
  { name: 'outline: always through', file: JAVA + 'step/RecallStep.java',
    from: '            t.putBoolean(\"outline_through\", o.through());', to: '            t.putBoolean(\"outline_through\", true);', expect: 'Vein05Test' },
  { name: 'outline: the colour pinned to the pack gold', file: JAVA + 'step/RecallStep.java',
    from: '            t.putInt(\"outline_colour\", o.colour());', to: '            t.putInt(\"outline_colour\", 0xFFFFC832);', expect: 'Vein05Test' },
  { name: 'reveal: a released record tinted', file: JAVA + 'step/Reveal.java',
    from: '        return released ? Optional.empty() : reveal;', to: '        return reveal;', expect: 'Vein05Test' },
  { name: 'reveal: a face beside a member tinted', file: JAVA + 'step/Reveal.java',
    from: 'for (final VeinFaces.FaceRef f : VeinFaces.exposed(shell, full)) out.get(f.pos()).add(f.face());', to: 'for (final BlockPos m : members) for (final Direction d : Direction.values()) out.get(m).add(d);', expect: 'Vein05Test' },
  { name: 'reveal: the beat face left tinted', file: JAVA + 'step/Reveal.java',
    from: '        less.remove(face);', to: '', expect: 'Vein05Test' },
  { name: 'reveal: the key handed to the target kind', file: JAVA + 'data/Readers.java',
    from: '"watch", "reveal", "session", "placed_from", "pattern");', to: '"watch", "session", "placed_from", "pattern");', expect: 'Vein05Test' },
  { name: 'reveal: the colour pinned to the pack teal', file: JAVA + 'data/Readers.java',
    from: 'return DataResult.success(Reveal.Look.tint(colour));', to: 'return DataResult.success(Reveal.Look.tint(0x3840D8C8));', expect: 'Vein05Test' },
  { name: 'reveal: dropped from the summary', file: JAVA + 'net/Summary.java',
    from: 'released, steps, numbers, preview, members, playing, reveal);', to: 'released, steps, numbers, preview, members, playing, Optional.empty());', expect: 'SummaryTest' },
  // 0.6.0 (B-172; docs/api-sketch-0.6.md): the flash's looks and the answer's note
  { name: 'looks: the spectrum ends back at red', file: JAVA + 'step/Recall.java',
    from: '    public static final double SPECTRUM_END = 270;', to: '    public static final double SPECTRUM_END = 360;', expect: 'Vein06Test' },
  { name: 'looks: the spectrum leaves the colour as it was', file: JAVA + 'step/Recall.java',
    from: '        return (argb & 0xFF000000) | (r << 16) | (g << 8) | b;', to: '        return argb;', expect: 'Vein06Test' },
  { name: 'looks: the fade without its exponent', file: JAVA + 'step/Recall.java',
    from: '        return (float) Math.pow(Math.max(0, litFor) / span, exponent);', to: '        return (float) (Math.max(0, litFor) / span);', expect: 'Vein06Test' },
  { name: 'looks: the note rises once, not each answer', file: JAVA + 'step/Recall.java',
    from: '        final double p = base * Math.pow(2, Math.max(0, k) * (double) step / 12);', to: '        final double p = base * Math.pow(2, Math.min(1, k) * (double) step / 12);', expect: 'Vein06Test' },
  { name: 'looks: the point flash on its face again', file: JAVA + 'step/Recall.java',
    from: '        return new Anchor.Point(dimension, inside.world().add(n.scale(LIFT)), java.util.Optional.of(n));', to: '        return new Anchor.Point(dimension, at.world(), java.util.Optional.of(n));', expect: 'Vein06Test' },
  { name: 'looks: a point flash on an edge left on it', file: JAVA + 'step/Recall.java',
    from: '        final Anchor.Face inside = new Anchor.Face(at.pos(), at.face(), Math.max(lo, Math.min(hi, at.u())), Math.max(lo, Math.min(hi, at.v())));', to: '        final Anchor.Face inside = at;', expect: 'Vein06Test' },
  { name: 'looks: a dot starting below 0', file: JAVA + 'step/Recall.java',
    from: '            out.add(new dev.acemagex.heddle.api.Drawing.Mark(Math.max(0, at - length / 2), length, argb));', to: '            out.add(new dev.acemagex.heddle.api.Drawing.Mark(at - length / 2, length, argb));', expect: 'Vein06Test' },
  { name: 'looks: the dots dropped', file: JAVA + 'step/Recall.java',
    from: '            if (out.size() >= max) break;', to: '            if (out.size() >= 0) break;', expect: 'Vein06Test' },
  { name: 'looks: a wrong answer highlighted', file: JAVA + 'step/Recall.java',
    from: '        for (int i = Math.max(0, seen); i < rights.size(); i++) if (Boolean.TRUE.equals(rights.get(i))) out.add(i);', to: '        for (int i = Math.max(0, seen); i < rights.size(); i++) out.add(i);', expect: 'Vein06Test' },
  { name: 'looks: a first sight highlights old answers', file: JAVA + 'step/Recall.java',
    from: '        for (int i = Math.max(0, seen); i < rights.size(); i++) if (Boolean.TRUE.equals(rights.get(i))) out.add(i);', to: '        for (int i = 0; i < rights.size(); i++) if (Boolean.TRUE.equals(rights.get(i))) out.add(i);', expect: 'Vein06Test' },
  { name: 'looks: dropped at load', file: JAVA + 'step/RecallStep.java',
    from: 'MAX_LOOP_GAP), outline(in), looks(in, j, hitColour)));', to: 'MAX_LOOP_GAP), outline(in), Looks.NONE));', expect: 'Vein06Test' },
  { name: 'looks: the highlight not in the hit colour by default', file: JAVA + 'step/RecallStep.java',
    from: 'new Highlight(o.argb("colour", hitColour),', to: 'new Highlight(o.argb("colour", 0xFFFFFFFF),', expect: 'Vein06Test' },
  { name: 'looks: the spectrum not shown', file: JAVA + 'step/RecallStep.java',
    from: '        if (l.spectrum()) t.putBoolean("spectrum", true);', to: '', expect: 'Vein06Test' },
  { name: 'looks: an outline in the flash colour refused', file: JAVA + 'step/RecallStep.java',
    from: '        return c != null && c.isJsonPrimitive() && c.getAsJsonPrimitive().isString() && "flash".equals(c.getAsString());', to: '        return false;', expect: 'Vein06Test' },
  { name: 'recall: a pause under 2 is taken', file: JAVA + 'step/RecallStep.java',
    from: '    public static final int MIN_LOOP_GAP = 2;', to: '    public static final int MIN_LOOP_GAP = 0;', expect: 'Vein03Test' },
  { name: 'recall: a take-up after leaving shows it again', file: JAVA + 'step/Recall.java',
    from: 'return !answered && !seen;', to: 'return !answered;', expect: 'RecallRulesTest' },
  { name: 'recall: the glow is as bright as the flash', file: JAVA + 'step/Recall.java',
    from: 'final int alpha = (argb >>> 24) / 4;', to: 'final int alpha = argb >>> 24;', expect: 'RecallRulesTest' },
  { name: 'recall: a flash sounds again when drawn again', file: JAVA + 'step/Recall.java',
    from: 'return flashKey != Long.MIN_VALUE && flashKey != soundedLast;', to: 'return flashKey != Long.MIN_VALUE;', expect: 'RecallRulesTest' },
  { name: 'accuracy: a spike refused softly scores 0 on its marker', file: JAVA + 'step/SetProps.java',
    from: '        final int ideal = Ideals.match(ideals, taken, here, radius);\n', to: '        if (refusedSoftly) return new Scored(-1, 0);\n        final int ideal = Ideals.match(ideals, taken, here, radius);\n', expect: 'RecallRulesTest' },
  { name: 'accuracy: a spike scoring 0 takes a marker', file: JAVA + 'step/Ideals.java',
    from: 'return i >= 0 && accuracy(ideals.get(i).world().distanceTo(at.world()), radius) > 0 ? i : -1;', to: 'return i;', expect: 'RecallRulesTest' },
  { name: 'set_props: draw each with no input loads', file: JAVA + 'data/Readers.java',
    from: 'sp3 && sp3.drawEach()) {', to: 'sp3 && false) {', expect: 'Vein03Test' },
  { name: 'recall: an unsigned colour is refused', file: JAVA + 'step/Json.java',
    from: 'final double d = number(key, def, Integer.MIN_VALUE, 4294967295.0);', to: 'final double d = number(key, def, Integer.MIN_VALUE, Integer.MAX_VALUE);', expect: 'Vein03Test' },
  { name: 'set_props: min_count with draw at begin loads', file: JAVA + 'data/Readers.java',
    from: '&& sp2.minCount() > 0 && !sp2.drawEach()) {', to: '&& false) {', expect: 'Vein03Test' },
  { name: 'recall: an optional recall loads', file: JAVA + 'data/Readers.java',
    from: 'if (d.typeId().equals(RECALL) && d.optional()) return err(', to: 'if (false) return err(', expect: 'Vein03Test' },
  // 0.7.0 (B-184; docs/api-sketch-0.7.md): carving and tracing. Run them alone with --only "0.7.0".
  { name: '0.7.0 carving: the cube goes out of the material, not into it', file: JAVA + 'step/Carving.java',
    from: 'if (normal[axis] > 0) c[axis] -= n - 1;', to: '', expect: 'CarvingTest' },
  { name: '0.7.0 carving: an even cube ignores the lean', file: JAVA + 'step/Carving.java',
    from: 'final boolean[] lean = {(tag & 4) != 0, (tag & 8) != 0};', to: 'final boolean[] lean = {false, false};', expect: 'CarvingTest' },
  { name: '0.7.0 carving: free is judged backwards', file: JAVA + 'step/Carving.java',
    from: 'if (j >= 0 && grid.solid(j) && !guide.has(j)) return false;', to: 'if (j >= 0 && grid.solid(j) && !guide.has(j)) return true;', expect: 'CarvingTest' },
  { name: '0.7.0 carving: a guide cell in a change is not counted', file: JAVA + 'step/Carving.java',
    from: 'for (int i = 0; i < removed.size(); i++) if (guide.has(removed.getInt(i))) n++;', to: 'for (int i = 0; i < removed.size(); i++) if (false) n++;', expect: 'CarvingTest' },
  { name: '0.7.0 tracing: an off sample keeps the last on-sample', file: JAVA + 'step/Tracing.java',
    from: 'if (n.path() < 0 || n.distance() > tolerance) return new Judged(false, null);', to: 'if (n.path() < 0 || n.distance() > tolerance) return new Judged(false, last);', expect: 'TracingTest' },
  { name: '0.7.0 tracing: accuracy over the on-samples only', file: JAVA + 'step/Tracing.java',
    from: 'return samples <= 0 ? 0 : Math.max(0, Math.min(1, coverage * on / samples));', to: 'return on <= 0 ? 0 : Math.max(0, Math.min(1, coverage * on / on));', expect: 'TracingTest' },
  { name: '0.7.0 sync: a run that stops short of the target is applied', file: JAVA + 'work/Sync.java',
    from: 'if (at != toVersion || run.isEmpty()) return null;', to: 'if (run.isEmpty()) return null;', expect: 'WorkpieceSyncTest' },
  { name: '0.7.0 sync: a run is applied to the grid as it is checked', file: JAVA + 'work/Sync.java',
    from: 'for (final CellChanges c : run) if (!trial.apply(c)) return null;', to: 'for (final CellChanges c : run) if (!grid.apply(c)) return null;', expect: 'WorkpieceSyncTest' },
  { name: '0.7.0 drag: an empty frame forgets the pair while predicting', file: JAVA + 'step/CarveDrag.java',
    from: 'if (current != null || !predicting) remember(current);', to: 'if (true) remember(current);', expect: 'CarveDragPredictTest' },
  // 0.7.2 (B-190): a held drag keeps every chip it shows. Run them alone with --only "0.7.2".
  { name: '0.7.2 drag: a chip taken on a hover that names another cell', file: JAVA + 'step/CarveFrames.java',
    from: 'if (aim == null || !aim.equals(hover)) return false;', to: 'if (aim == null) return false;', expect: 'CarveSweepTest' },
  { name: '0.7.2 drag: the rate past the server\'s', file: JAVA + 'step/CarveFrames.java',
    from: 'return taken + 1 <= limits.perSecond() * (1.0 + Math.max(0, nowMillis - pressMillis) / 1000.0);', to: 'return true;', expect: 'CarveSweepTest' },
  // 0.12.2 (B-204): a walking drag keeps to the face. Run them alone with --only "0.12.2".
  { name: '0.12.2 drag: a face the stroke laid bare counts as new', file: JAVA + 'step/CarveFrames.java',
    from: 'drag.frame(aim, moved, predicting, uncovered(start, aim))', to: 'drag.frame(aim, moved, predicting, false)', expect: 'CarveSweepTest' },
  { name: '0.12.2 drag: a face laid bare is never chipped', file: JAVA + 'step/CarveDrag.java',
    from: '(!uncovered || left.contains(current))', to: '!uncovered', expect: 'CarvingTest' },
  { name: '0.12.2 drag: a new stroke remembers what the last one left', file: JAVA + 'step/CarveDrag.java',
    from: '        left.clear();\n', to: '', expect: 'CarvingTest' },
  { name: '0.12.2 drag: the pair chipped is remembered, not the one past it', file: JAVA + 'step/CarveFrames.java',
    from: 'if (take.test(at.get())) chipped(aim.get().map(pair).orElse(null));', to: 'if (take.test(at.get())) chipped(at.map(pair).orElse(null));', expect: 'CarveSweepTest' },
  // 0.13.2: a frame drawn for a portal's view of another dimension changes nothing. Run them alone with --only "0.13.2".
  { name: '0.13.2 portal: the carving frame runs in another dimension', file: JAVA + 'client/CarveClient.java',
    from: 'if (!OwnView.drawn()) return;', to: 'if (mc.player == null) return;', expect: 'PortalFrameTest' },
  { name: '0.13.2 portal: the editor\'s frame runs in another dimension', file: JAVA + 'client/pattern/EditorClient.java',
    from: 'if (pos == null || !OwnView.drawn()) return;', to: 'if (pos == null || p == null) return;', expect: 'PortalFrameTest' },
  { name: '0.13.2 portal: the editor\'s lines drawn in another dimension', file: JAVA + 'client/pattern/EditorDraw.java',
    from: '!OwnView.drawn()) return;', to: 'Minecraft.getInstance().level == null) return;', expect: 'PortalFrameTest' },
  // 0.7.3 (B-194): the trace stroke is stamped, never put with the scene. Run it alone with --only "0.7.3".
  { name: '0.7.3 trace: the stroke put with the scene, as 0.7.2 did', file: JAVA + 'step/TraceStroke.java',
    from: '        c.put(drawings);',
    to: '        c.put(points.size() >= 2 ? java.util.stream.Stream.concat(drawings.stream(), java.util.stream.Stream.<Drawing>of(new Drawing.Ribbon(KEY, List.copyOf(points), width, argb, List.of(), Layer.MARK))).toList() : drawings);',
    expect: 'TraceStrokeTest' },
  { name: '0.7.3 trace: a stamp put over the last without taking it off', file: JAVA + 'step/TraceStroke.java',
    from: '        c.remove(KEY);\n', to: '', expect: 'TraceStrokeTest' },
  // 0.8.0 (B-182; docs/api-sketch-0.8.md): the outer shell, the sphere layout, the wrapped web and its legs, the clock, the outline
  { name: 'order: a pocket counts as the outside', file: JAVA + 'step/Shell.java',
    from: 'return !set.contains(pos) && !pockets.contains(pos);', to: 'return !set.contains(pos);', expect: 'Vein08Test' },
  { name: 'order: no pocket is looked for under 64 members', file: JAVA + 'step/Shell.java',
    from: 'private static final int CLOSING = 6;', to: 'private static final int CLOSING = 64;', expect: 'Vein08Test' },
  { name: 'order: a block open only into a pocket flashes', file: JAVA + 'step/RecallStep.java',
    from: 'if (shell.on(m, d) && !full.test(m.relative(d))) {', to: 'if (!members.contains(m.relative(d)) && !full.test(m.relative(d))) {', expect: 'Vein08Test' },
  { name: 'order: a spike may stand in a pocket', file: JAVA + 'step/VeinFaces.java',
    from: 'if (!exposed(m, full, pos, face) || !Shell.of(members).on(pos, face)) return', to: 'if (!exposed(m, full, pos, face)) return', expect: 'Vein08Test' },
  { name: 'order: the ideal places are not stretched to the vein', file: JAVA + 'step/Ideals.java',
    from: 'final Vec3 want = centre.add(d.x * half.x, d.y * half.y, d.z * half.z);', to: 'final Vec3 want = centre.add(d);', expect: 'Vein08Test' },
  { name: 'order: one place is given twice', file: JAVA + 'step/Ideals.java',
    from: '            taken[best] = true;\n', to: '', expect: 'Vein08Test' },
  { name: 'order: the sphere layout keeps to the open faces', file: JAVA + 'step/SetProps.java',
    from: 'Ideals.sphere(members, Shell.of(members).faces(), s.grid(), count, turn)', to: 'Ideals.sphere(members, VeinFaces.exposed(members, full), s.grid(), count, turn)', expect: 'Vein08Test' },
  { name: 'order: the web is not cut into legs', file: JAVA + 'step/Web.java',
    from: 'if (!leg.isEmpty() && a.prop) {', to: 'if (false) {', expect: 'Vein08Test' },
  { name: 'order: the web does not close', file: JAVA + 'step/Web.java',
    from: 'final int joints = loop.size() == 2 ? 1 : loop.size();', to: 'final int joints = loop.size() - 1;', expect: 'Vein08Test' },
  { name: 'order: the wrap points keep the lattice order', file: JAVA + 'step/Web.java',
    from: '        if (n <= 3) return points;', to: '        if (n <= 99) return points;', expect: 'Vein08Test' },
  { name: 'order: a web that cannot be laid is not tried through the spikes', file: JAVA + 'step/WebSource.java',
    from: 'if (web.isPresent() || s.wrap() == 0) return web;', to: 'if (s.wrap() >= 0) return web;', expect: 'Vein08Test' },
  { name: 'order: a vein with no web holds the stint up', file: JAVA + 'step/WebSource.java',
    from: '    public boolean passesWithoutPaths(final Object settings) {\n        return true;', to: '    public boolean passesWithoutPaths(final Object settings) {\n        return false;', expect: 'Vein08Test' },
  { name: 'order: a line two legs share is covered on one', file: JAVA + 'step/Tracing.java',
    from: '        twins(layout, touched, covered);\n', to: '', expect: 'Vein08Test' },
  { name: 'order: only what is newly covered is covered on both legs', file: JAVA + 'step/Tracing.java',
    from: '        covered.or(touched);\n', to: '        final BitSet had = (BitSet) covered.clone();\n        covered.or(touched);\n        touched.andNot(had);\n', expect: 'Vein08Test' },
  { name: 'order: a spike driven in is asked for more blows', file: JAVA + 'step/HammerStep.java',
    from: 'return l.state().equals(HOME) || (s.wedge()', to: 'return (s.wedge()', expect: 'Vein08Test' },
  { name: 'order: a trace passed over counts 0', file: JAVA + 'run/Engine.java',
    from: '                    if (!costs && s.state == StepState.PASSED && s.score.isEmpty()) continue;\n', to: '', expect: 'ClockTest' },
  { name: 'order: a clock run out costs nothing', file: JAVA + 'run/Engine.java',
    from: 'final Set<String> zero = r.clockOut ? ', to: 'final Set<String> zero = false ? ', expect: 'ClockTest' },
  { name: 'order: a clock run out is forgotten with the save', file: JAVA + 'record/Rec.java',
    from: '        if (clockOut) t.putBoolean("clock_out", true);\n', to: '', expect: 'ClockTest' },
  { name: 'order: ended_by may name any step', file: JAVA + 'data/Readers.java',
    from: 'if (d.optional() || next >= steps.size() || !steps.get(next).id().equals(d.endedBy().get())) {', to: 'if (false) {', expect: 'ClockTest' },
  { name: 'order: a clock may run through a step with a deadline', file: JAVA + 'data/Readers.java',
    from: 'if (steps.get(through).length().isPresent()) return', to: 'if (false) return', expect: 'ClockTest' },
  { name: 'order: an outline keeps the tint\'s faint colour', file: JAVA + 'step/Reveal.java',
    from: 'return colour | 0xFF000000;', to: 'return colour;', expect: 'Vein05Test' },
  { name: 'finish: blocks go in member order', file: JAVA + 'step/PopOrder.java',
    from: 'comparingLong(Key::along).thenComparingLong(Key::distance)', to: 'comparingLong(Key::distance)', expect: 'PopOrderTest' },
  { name: 'finish: a buried block goes before the one on it', file: JAVA + 'step/PopOrder.java',
    from: 'thenComparingLong(Key::distance)', to: 'thenComparingLong(k -> -k.distance())', expect: 'PopOrderTest' },
  { name: 'finish: a block waits for the end of its stretch', file: JAVA + 'step/PopOrder.java',
    from: 'if (distance(a, b, l) <= distance(a, b, h)) hi = h;', to: 'if (distance(a, b, l) < distance(a, b, h)) hi = h;', expect: 'PopOrderTest' },
  { name: 'finish: the last digits choose between two passes', file: JAVA + 'step/PopOrder.java',
    from: 'distance(a, b, t) <= best + NEAR', to: 'distance(a, b, t) <= best', expect: 'PopOrderTest' },
  { name: 'finish: places are measured from the world\'s middle', file: JAVA + 'step/PopOrder.java',
    from: 'final Vec3 p = a.lerp(b, t);', to: 'final Vec3 p = a.add(29_000_000, 0, 0).lerp(b.add(29_000_000, 0, 0), t).subtract(29_000_000, 0, 0);', expect: 'PopOrderTest' },
  { name: 'finish: each leg counts from its own start', file: JAVA + 'step/PopOrder.java',
    from: 'double before = 0;\n        for (final List<Vec3> p : paths) {', to: 'double before = 0;\n        for (final List<Vec3> p : paths) {\n            before = 0;', expect: 'PopOrderTest' },
  { name: 'finish: with no line the first prop is not asked', file: JAVA + 'step/PopOrder.java',
    from: 'start == null ? 0', to: 'true ? 0', expect: 'PopOrderTest' },
  { name: 'finish: a line stays where its block has gone', file: JAVA + 'step/WebLight.java',
    from: "return a >= lo && a <= hi;", to: "return true;", expect: 'WebLightTest' },
  { name: 'finish: the light never reaches the end', file: JAVA + 'step/WebLight.java',
    from: "ticks <= 0 || now >= start + ticks ? total", to: "ticks <= 0 ? total", expect: 'WebLightTest' },
  { name: 'finish: every path is lit from the start', file: JAVA + 'step/WebLight.java',
    from: "final double to = front - before;", to: "final double to = front;", expect: 'WebLightTest' },
  { name: 'finish: the head stays light once it is over', file: JAVA + 'step/WebLight.java',
    from: "over ? to : to - HEAD", to: "to - HEAD", expect: 'WebLightTest' },
  { name: 'finish: a cut stretch shows as uncut', file: JAVA + 'step/WebLight.java',
    from: "Math.min(s[1], d[1]), cutColour)", to: "Math.min(s[1], d[1]), guide)", expect: 'WebLightTest' },
  { name: 'finish: a refused block is no member', file: JAVA + 'record/Rec.java',
    from: "            in.addAll(refused);\n", to: "", expect: 'WebLightTest' },
  { name: 'finish: a finish read back runs at once', file: JAVA + 'record/Rec.java',
    from: "public boolean paused = true;", to: "public boolean paused;", expect: 'WebLightTest' },
  { name: 'finish: beside a hand-off', file: JAVA + 'data/Readers.java',
    from: 'if (handOff.isPresent()) return err(id, "\\"finish', to: 'if (false) return err(id, "\\"finish', expect: 'FinishReadTest' },
  { name: 'finish: with no harvest', file: JAVA + 'data/Readers.java',
    from: 'if (!harvest) return err(id, "\\"finish', to: 'if (false) return err(id, "\\"finish', expect: 'FinishReadTest' },
  { name: 'finish: along a step with no line', file: JAVA + 'data/Readers.java',
    from: 'if (!line) return err', to: 'if (false) return err', expect: 'FinishReadTest' },
  { name: 'finish: on a zone', file: JAVA + 'data/StintData.java',
    from: 'if (s.finish().isPresent() && (t.spec().kind().equals(ResourceLocation.fromNamespaceAndPath("heddle", "zone"))', to: 'if (s.finish().isPresent() && (false', expect: 'FinishReadTest' },
  { name: 'finish: on an entity', file: JAVA + 'data/StintData.java',
    from: '|| t.spec().kind().equals(ResourceLocation.fromNamespaceAndPath("heddle", "entity")))) {\n                refused.add("target " + t.id() + ": its sequence " + s.id() + " has a \\"finish\\"',
    to: '|| false)) {\n                refused.add("target " + t.id() + ": its sequence " + s.id() + " has a \\"finish\\"', expect: 'FinishReadTest' },
  // 0.11.0 (B-206; docs/api-sketch-0.11.md): the chisel, and a trace that keeps what is drawn
  { name: 'chisel: a click cuts its leg alone', file: JAVA + 'step/Chiselling.java',
    from: 'if (cut.get(i) || !clicked.get(i)', to: 'if (cut.get(i) || i < layout.first()[n.path()] || i >= layout.first()[n.path()] + layout.count()[n.path()] || !clicked.get(i)', expect: 'ChiselTest' },
  { name: 'chisel: a click between far stations is lost', file: JAVA + 'step/Chiselling.java',
    from: 'if (cut.get(i) || !clicked.get(i) && ', to: 'if (cut.get(i) || ', expect: 'ChiselTest' },
  { name: 'chisel: a click between far stations is lost on a second pass', file: JAVA + 'step/Tracing.java',
    from: 'distanceTo(place) <= 1e-6) {', to: 'distanceTo(place) <= 1e-6 && out.nextSetBit(layout.first()[p]) < 0) {', expect: 'ChiselTest' },
  { name: 'chisel: a corner between two stations answers for one', file: JAVA + 'step/Tracing.java',
    from: '                    out.set(layout.station(p, along - 1e-6));\n', to: '', expect: 'ChiselTest' },
  { name: '0.12.1 web: a leg run back over itself is drawn twice', file: JAVA + 'step/WebDrawing.java',
    from: 'if (under != null) left = without(left, under);', to: '', expect: 'WebDrawingTest' },
  { name: '0.12.1 web: a turn back counts as a bend', file: JAVA + 'step/WebDrawing.java',
    from: ' && s.dir.dot(e.dir) > -0.5) continue;', to: ') continue;', expect: 'WebDrawingTest' },
  { name: '0.12.1 web: a strip on another plane hides one', file: JAVA + 'step/WebDrawing.java',
    from: 'if (Math.abs(e.a.subtract(s.a).dot(s.n)) > PLANE) return null;', to: '', expect: 'WebDrawingTest' },
  { name: '0.12.1 web: the light lies over what it has passed', file: JAVA + 'step/WebDrawing.java',
    from: 'over ? Double.MAX_VALUE : front - before);', to: '-1);', expect: 'WebDrawingTest' },
  { name: '0.12.1 web: a cut stretch is drawn as uncut', file: JAVA + 'step/WebDrawing.java',
    from: 's.argb() == 1 ? cutColour : guide));', to: 'guide));', expect: 'WebDrawingTest' },
  { name: '0.12.1 web: past a ribbon\'s marks the rest is left out', file: JAVA + 'step/WebDrawing.java',
    from: 'if (x != between(all, least) ? x : all', to: 'if (all', expect: 'WebDrawingTest' },
  { name: '0.12.1 web: the cut is laid on as a tint', file: JAVA + 'step/WebDrawing.java',
    from: 'marks(cut, Blend.DARKEN, grain)', to: 'marks(cut, Blend.TINT, 0)', expect: 'WebDrawingTest' },
  { name: '0.12.1 web: the cut is a coat of colour', file: JAVA + 'step/ChiselStep.java',
    from: '0x66000000, 0.06F', to: '0xD8140F0C, 0.06F', expect: 'WebDrawingTest' },
  { name: '0.12.1 web: the chisel draws beside the light', file: JAVA + 'client/ChiselClient.java',
    from: 'if (LightClient.lit(steps).isPresent()) return Optional.empty();', to: '', expect: 'ChiselTest' },
  // 0.13.0 (B-223): a cut that spreads, and uneven dark
  { name: '0.13.0 spread: the far chunks first', file: JAVA + 'step/Spread.java',
    from: 'out[i] = chunk(middles[i].distanceTo(at), size);', to: 'out[i] = 3 - Math.min(3, chunk(middles[i].distanceTo(at), size));', expect: 'SpreadTest' },
  { name: '0.13.0 spread: every chunk at once', file: JAVA + 'step/Spread.java',
    from: 'if (chunks[i] > reached) out.clear(i);', to: 'if (chunks[i] > 9999) out.clear(i);', expect: 'SpreadTest' },
  { name: '0.13.0 spread: the first chunk waits for a slow clock', file: JAVA + 'step/Spread.java',
    from: 'return (int) Math.max(0, Math.min(', to: 'return (int) Math.max(-1, Math.min(', expect: 'SpreadTest' },
  { name: '0.13.0 spread: the end of a cut is a chunk of its own', file: JAVA + 'step/Spread.java',
    from: 'Math.max(0, (int) Math.ceil(distance / size - 1e-6) - 1)', to: '(int) Math.floor(distance / size + 1e-6)', expect: 'SpreadTest' },
  { name: '0.13.0 spread: two legs on one line chip twice', file: JAVA + 'step/Spread.java',
    from: '.distanceTo(middles[middle]) < near)', to: '.distanceTo(middles[middle]) < -1)', expect: 'SpreadTest' },
  { name: '0.13.0 spread: legs out of step chip twice', file: JAVA + 'step/Spread.java',
    from: 'layout.spacing() * 2.5;', to: 'layout.spacing() * 1.5;', expect: 'SpreadTest' },
  { name: '0.13.0 spread: a clock set back makes a chunk pale again', file: JAVA + 'step/Spread.java',
    from: 'Math.max(come.applyAsInt(s), s.reached(pace, now))', to: 's.reached(pace, now)', expect: 'SpreadTest' },
  { name: '0.13.0 spread: the step passes a chunk early', file: JAVA + 'step/Spread.java',
    from: '(last(layout, pace) + 1L) * pace.ticks', to: '(long) last(layout, pace) * pace.ticks', expect: 'SpreadTest' },
  { name: '0.13.0 spread: the oldest are shown where there is no room', file: JAVA + 'step/ChiselStep.java',
    from: 'list.add(0, running.get(i).shown());', to: 'list.add(0, running.get(running.size() - 1 - i).shown());', expect: 'SpreadTest' },
  { name: '0.13.0 spread: spreads push the line out of what is shown', file: JAVA + 'step/ChiselStep.java',
    from: 'if (bytes(t) > dev.acemagex.stint.net.Summary.MAX_SHOWN - ROOM) {', to: 'if (bytes(t) < 0) {', expect: 'SpreadTest' },
  { name: '0.13.0 grain: the cut is even', file: JAVA + 'step/WebDrawing.java',
    from: 'marks(cut, Blend.DARKEN, grain)', to: 'marks(cut, Blend.DARKEN, 0)', expect: 'SpreadTest' },
  { name: '0.13.0 grain: the band hangs from where it was', file: HEDDLE + 'scene/Grain.java', mod: 'heddle',
    from: '(0.5F - (grey & 0xFF) / 255F)', to: '(1F - (grey & 0xFF) / 255F)', expect: 'GrainTest' },
  { name: '0.13.0 grain: laid by the quad, not the world', file: HEDDLE + 'scene/Grain.java', mod: 'heddle',
    from: 'final double u0 = Math.floor(of(q.a(), u) / BLOCKS) * BLOCKS;', to: 'final double u0 = of(q.a(), u);', expect: 'GrainTest' },
  { name: '0.13.0 grain: smeared far from the middle of the world', file: HEDDLE + 'scene/Grain.java', mod: 'heddle',
    from: 'final double v0 = Math.floor(of(q.a(), v) / BLOCKS) * BLOCKS;', to: 'final double v0 = 0;', expect: 'GrainTest' },
  { name: '0.13.0 grain: a layer\'s lift moves it', file: HEDDLE + 'scene/Grain.java', mod: 'heddle',
    from: 'Math.round(of(q.a(), axis) * PIXELS)', to: 'Math.round(of(q.a(), axis) * 256 * PIXELS)', expect: 'GrainTest' },
  { name: 'chisel: the first line stays drawn', file: JAVA + 'client/ChiselClient.java',
    from: '            if (s.state() == StepState.PENDING) break;\n', to: '            break;\n', expect: 'ChiselTest' },
  { name: 'chisel: a click reaches a whole reach each way', file: JAVA + 'step/Chiselling.java',
    from: '.distanceTo(at) > reach / 2 + 1e-6) continue;', to: '.distanceTo(at) > reach + 1e-6) continue;', expect: 'ChiselTest' },
  { name: 'chisel: a click off the line cuts', file: JAVA + 'step/Chiselling.java',
    from: 'if (n.path() < 0 || n.distance() > tolerance) return null;', to: 'if (n.path() < 0) return null;', expect: 'ChiselTest' },
  { name: 'chisel: a click on cut line counts', file: JAVA + 'step/Chiselling.java',
    from: '        if (!any) return null;\n', to: '', expect: 'ChiselTest' },
  { name: 'chisel: slivers stay', file: JAVA + 'step/Chiselling.java',
    from: '        slivers(layout, cut, reach * SLIVER);\n', to: '', expect: 'ChiselTest' },
  { name: 'chisel: an untouched short path is cut', file: JAVA + 'step/Chiselling.java',
    from: 'final boolean beside = i > from || end < to;', to: 'final boolean beside = true;', expect: 'ChiselTest' },
  { name: 'trace: pieces past a ribbon\'s marks are not drawn', file: JAVA + 'step/Tracing.java',
    from: '            out.get(least - 1)[1] = out.get(least)[1];\n', to: '', expect: 'ChiselTest' },
  { name: 'order: a full summary drops the spikes with the rest', file: JAVA + 'net/Summary.java',
    from: 'if (shown.isEmpty() || !shown.get().contains(PROPS)) return withoutShown();', to: 'if (!shown.isEmpty()) return withoutShown();', expect: 'SummaryTest' },
  // 0.9.0 (B-199): live sessions. Run them alone with --only "0.9.0".
  { name: '0.9.0 live: a live session may be optional', file: JAVA + 'data/Readers.java',
    from: 'if (d.optional()) return "step " + d.id() + ": a stint:live_session step', to: 'if (false) return "step " + d.id() + ": a stint:live_session step', expect: 'LiveReadTest' },
  { name: '0.9.0 live: a live session may have a step after it', file: JAVA + 'data/Readers.java',
    from: 'if (i != steps.size() - 1) return', to: 'if (false) return', expect: 'LiveReadTest' },
  { name: '0.9.0 live: a live session may have no length', file: JAVA + 'data/Readers.java',
    from: 'if (d.length().isEmpty()) return', to: 'if (false) return', expect: 'LiveReadTest' },
  { name: '0.9.0 live: begin arguments taken behind any step', file: JAVA + 'data/Readers.java',
    from: 'final boolean first = i == 0 || i == 1 && steps.get(0).typeId().equals(MARK);', to: 'final boolean first = true;', expect: 'LiveReadTest' },
  { name: '0.9.0 live: a step may be ended by a live session', file: JAVA + 'data/Readers.java',
    from: 'if (steps.get(next).typeId().equals(dev.acemagex.stint.step.LiveSession.ID)) {', to: 'if (false) {', expect: 'LiveReadTest' },
  { name: '0.9.0 live: a live session on any target', file: JAVA + 'data/StintData.java',
    from: 'if (s.steps().stream().anyMatch(d -> d.typeId().equals(LIVE_SESSION)) && ', to: 'if (false && ', expect: 'LiveReadTest' },
  { name: '0.9.0 live: the rate past its bound', file: JAVA + 'step/LiveSession.java',
    from: 'if (!(v >= 1 && v <= MAX_CHANGES) || v != Math.rint(v))', to: 'if (!(v >= 1) || v != Math.rint(v))', expect: 'LiveReadTest' },
  { name: '0.9.0 live: the gap rounded down', file: JAVA + 'run/Latest.java',
    from: 'return Math.ceilDiv(20, Math.max(1, perSecond));', to: 'return 20 / Math.max(1, perSecond);', expect: 'LatestTest' },
  { name: '0.9.0 live: the last view dropped', file: JAVA + 'run/Latest.java',
    from: 'if (!waiting || sent && now - sentAt < gap) return Optional.empty();', to: 'if (!waiting) return Optional.empty();\n        if (sent && now - sentAt < gap) { waiting = false; return Optional.empty(); }', expect: 'LatestTest' },
  { name: '0.9.0 live: the bucket never empties', file: JAVA + 'net/ActBuckets.java',
    from: 'if (used >= SIZE) return false;', to: '', expect: 'ActBucketsTest' },
  { name: '0.9.0 live: the bucket filled whole each tick', file: JAVA + 'net/ActBuckets.java',
    from: 'spent.replaceAll((u, n) -> n - 1);', to: 'spent.clear();', expect: 'ActBucketsTest' },
  { name: '0.9.0 live: a join past the cap', file: JAVA + 'run/Holders.java',
    from: 'return in.size() < cap;', to: 'return in.size() <= cap;', expect: 'HoldersTest' },
  { name: '0.9.0 live: a holder whose session is over keeps the place', file: JAVA + 'run/Holders.java',
    from: 'in.values().removeIf(runs.negate());', to: '', expect: 'HoldersTest' },
  { name: '0.9.0 live: a client half not told of a reset', file: JAVA + 'net/LiveKnown.java',
    from: 'gone.removeAll(now);', to: 'gone.clear();', expect: 'LiveKnownTest' },
  // 0.21.0: how a stint begins, and which workpieces a target file is for
  { name: '0.21.0 begin: the held stack drawn from in its turn', file: JAVA + 'run/Inputs.java',
    from: 'if (selected > 0 && selected < out.size()) out.add(0, out.remove(selected));', to: '', expect: 'InputsTest' },
  { name: '0.21.0 begin: a refused first step goes by', file: JAVA + 'run/Begins.java',
    from: 'last = no;', to: 'last = Optional.empty();', expect: 'BeginsTest' },
  { name: '0.21.0 begin: one refusal of several is enough', file: JAVA + 'run/Begins.java',
    from: 'if (no.isEmpty()) return Optional.empty();', to: '', expect: 'BeginsTest' },
  { name: '0.21.0 begin: a step that is over counts as not begun', file: JAVA + 'run/Begins.java',
    from: 's.state == StepState.PENDING && !Engine.begun(s)', to: '!Engine.begun(s)', expect: 'BeginsTest' },
  { name: '0.21.0 begin: what a step said forgotten at once', file: JAVA + 'run/Begins.java',
    from: 'return untouched(r) ? Optional.ofNullable(asked.get(step)) : Optional.empty();', to: 'return Optional.empty();', expect: 'BeginsTest' },
  { name: '0.21.0 begin: a refusal stands after a step has drawn', file: JAVA + 'run/Begins.java',
    from: 'return untouched(r) ? Optional.ofNullable(asked.get(step)) : Optional.empty();', to: 'return Optional.ofNullable(asked.get(step));', expect: 'BeginsTest' },
  { name: '0.21.0 begin: a step that did not begin stays open', file: JAVA + 'run/Begins.java',
    from: 's.opened = OptionalLong.empty();', to: '', expect: 'BeginsTest' },
  { name: '0.21.0 begin: the time of a step that did not begin runs on', file: JAVA + 'run/Begins.java',
    from: 's.deadline = OptionalLong.empty();', to: '', expect: 'BeginsTest' },
  { name: '0.21.0 begin: numbers drawn at each touch', file: JAVA + 'run/Drawn.java',
    from: 'if (k != null && k.file() == file && k.of().equals(target)) return k.numbers();', to: '', expect: 'DrawnTest' },
  { name: '0.21.0 begin: numbers kept over a data load', file: JAVA + 'run/Drawn.java',
    from: 'k.file() == file && ', to: '', expect: 'DrawnTest' },
  { name: '0.21.0 begin: numbers kept for a target that has changed', file: JAVA + 'run/Drawn.java',
    from: ' && k.of().equals(target)', to: '', expect: 'DrawnTest' },
  { name: '0.21.0 begin: numbers wait on after the begin', file: JAVA + 'run/Drawn.java',
    from: 'void begun(final String key) {\n        kept.remove(key);', to: 'void begun(final String key) {', expect: 'DrawnTest' },
  { name: '0.21.0 begin: the numbers that wait are the caller\'s map', file: JAVA + 'run/Drawn.java',
    from: 'Map.copyOf(draw.get())', to: 'draw.get()', expect: 'DrawnTest' },
  { name: '0.21.0 begin: the oldest forgotten, asked for or not', file: JAVA + 'run/Drawn.java',
    from: '0.75f, true', to: '0.75f, false', expect: 'DrawnTest' },
  { name: '0.21.0 begin: numbers wait without end', file: JAVA + 'run/Drawn.java',
    from: 'return size() > MAX;', to: 'return false;', expect: 'DrawnTest' },
  { name: '0.21.0 begin: a log with values of its own is like any other', file: JAVA + 'work/Placed.java',
    from: 'return new Like(stack.getItem(), stack.getComponentsPatch());', to: 'return new Like(stack.getItem(), DataComponentPatch.EMPTY);', expect: 'PlacedTest' },
  { name: '0.21.0 begin: files asked by ID alone', file: JAVA + 'data/StintData.java',
    from: '.sorted(Comparator.comparingInt((TargetFile t) -> t.pieces().asks()).reversed())', to: '', expect: 'CraftReadTest' },
  { name: '0.21.0 begin: a workpiece of any wood', file: JAVA + 'data/Defs.java',
    from: '(from.isEmpty() || !items.contains(from.get()) && tags.stream().noneMatch(in))', to: 'from.isEmpty()', expect: 'CraftReadTest' },
  { name: '0.21.0 begin: a tag of woods never asked', file: JAVA + 'data/Defs.java',
    from: 'tags.stream().noneMatch(in)', to: 'true', expect: 'CraftReadTest' },
  { name: '0.21.0 begin: a workpiece of any pattern', file: JAVA + 'data/Defs.java',
    from: 'pattern.isPresent() && patterns.contains(pattern.get())', to: 'true', expect: 'CraftReadTest' },
  { name: '0.21.0 begin: a zone told its wood', file: JAVA + 'data/Readers.java',
    from: 'if (kind.equals(ResourceLocation.fromNamespaceAndPath("heddle", "zone")) || kind.equals(', to: 'if (kind.equals(', expect: 'CraftReadTest' },
  { name: '0.21.0 begin: an item no mod has', file: JAVA + 'data/Readers.java',
    from: 'if (from && !tag && !env.items().test(rl))', to: 'if (false)', expect: 'CraftReadTest' },
  // 0.20.0: a stint's acts recorded, and played at another piece
  { name: '0.20.0 turn: a quarter turn goes the other way for cells', file: JAVA + 'replay/Turn.java',
    from: "case CLOCKWISE_90 -> x * n + last - z;", to: "case CLOCKWISE_90 -> (last - x) * n + z;", expect: 'TurnTest' },
  { name: '0.20.0 turn: a point under a block read as one on it', file: JAVA + 'replay/Turn.java',
    from: "f.face() == Direction.UP ? p.z : 1 - p.z", to: "p.z", expect: 'TurnTest' },
  { name: '0.20.0 turn: a chip leans as it did, not with its piece', file: JAVA + 'step/Carving.java',
    from: "if (side.getAxisDirection() == Direction.AxisDirection.NEGATIVE) tag", to: "if (low) tag", expect: 'TurnTest' },
  { name: '0.20.0 replay: the eye of the carver not turned', file: JAVA + 'replay/ChipsForm.java',
    from: "there.out(k.eye())", to: "k.eye().add(Vec3.atLowerCornerOf(there.origin()))", expect: 'ReplayTest' },
  { name: '0.20.0 replay: judged by a longer reach', file: JAVA + 'replay/ChipsForm.java',
    from: "k.reach(), new ArrayList<>()", to: "64, new ArrayList<>()", expect: 'ReplayTest' },
  { name: '0.20.0 replay: each act a stroke of its own', file: JAVA + 'replay/ChipsForm.java',
    from: "strokes.tally(k.stroke())", to: "new dev.acemagex.heddle.api.CellReplay.StrokeTally()", expect: 'ReplayTest' },
  { name: '0.20.0 replay: every act at once', file: JAVA + 'replay/Replay.java',
    from: "begun + rec.acts().get(next).at() <= now", to: "true", expect: 'ReplayTest' },
  { name: '0.20.0 log: the acts of another player kept as its own', file: JAVA + 'replay/ActLog.java',
    from: "!by.equals(Optional.of(player))", to: "false", expect: 'ReplayTest' },
  { name: '0.20.0 recording: played though the steps changed', file: JAVA + 'replay/Recording.java',
    from: " || !steps.equals(stepsNow)", to: "", expect: 'ReplayTest' },
  { name: '0.20.0 recording: played on a piece that starts otherwise', file: JAVA + 'replay/Recording.java',
    from: "!start.cells().equals(there.cells())", to: "false", expect: 'ReplayTest' },
  { name: '0.20.0 recording: a newer format read as this one', file: JAVA + 'replay/Recording.java',
    from: "f == FORMAT ?", to: "true ?", expect: 'ReplayTest' },
  { name: '0.20.0 log: where the hand was not turned with the piece', file: JAVA + 'replay/ChipsForm.java',
    from: "Turn.face(f, r) : a), r.rotate(s.face())", to: "f : a), s.face()", expect: 'ReplayTest' },
  { name: '0.20.0 log: an end no act brought about', file: JAVA + 'replay/ActLog.java',
    from: "acts.get(acts.size() - 1).at() != now - begun", to: "false", expect: 'ReplayTest' },
  { name: '0.20.0 log: a step ended by another is kept as whole', file: JAVA + 'replay/Recorder.java',
    from: "d -> d.endedBy().isPresent()", to: "d -> false", expect: 'ReplayTest' },
  { name: '0.20.0 replay: an act that comes out another way goes by', file: JAVA + 'replay/Replay.java',
    from: "refused != a.refused()", to: "false", expect: 'ReplayTest' },
  { name: '0.20.0 replay: the finished pieces never compared', file: JAVA + 'replay/Replay.java',
    from: "if (++next == rec.acts().size()) stopped = differs();", to: "++next;", expect: 'ReplayTest' },
  // 0.19.0: what a workpiece was placed from
  { name: '0.19.0 placed: told while the piece stands', file: JAVA + 'work/Placed.java',
    from: ".filter(p -> !p.stands().getAsBoolean())", to: "", expect: 'PlacedTest' },
  { name: '0.19.0 placed: the last piece\'s item is read', file: JAVA + 'work/Placed.java',
    from: "pieces.stream().findFirst()", to: "pieces.stream().reduce((a, b) -> b)", expect: 'PlacedTest' },
  { name: '0.19.0 placed: an input may take its name', file: JAVA + 'data/Readers.java',
    from: "if (s.equals(Workpieces.PLACED_FROM)) return", to: "if (false) return", expect: 'CraftReadTest' },
  // 0.18.0: one flaw and one blow. Run them alone with --only "0.18.0".
  { name: '0.18.0 sound: a step not yet begun ends the one that is drawn', file: JAVA + 'client/SoundClient.java',
    from: "if (o == null || !o.step.id().equals(q.step().id())) return;", to: "if (o == null) return;", expect: 'TwoStepsTest' },
  { name: '0.18.0 props: a step not yet begun ends the one that is drawn', file: JAVA + 'client/SetPropsClient.java',
    from: "if (o == null || !o.step.id().equals(q.step().id())) return;", to: "if (o == null) return;", expect: 'TwoStepsTest' },
  { name: '0.18.0 sound: optional let through', file: JAVA + 'data/Readers.java',
    from: "d.typeId().equals(dev.acemagex.stint.step.SoundStep.ID) && d.optional()", to: "false", expect: 'SoundTest' },
  { name: '0.18.0 sound: a flaw asked of a zone', file: JAVA + 'data/StintData.java',
    from: "d.typeId().equals(dev.acemagex.stint.step.SoundStep.ID)", to: "false", expect: 'SoundTest' },
  { name: '0.18.0 sound: a covered face as likely as an open one', file: JAVA + 'step/SoundStep.java',
    from: "VeinFaces.exposed(members, full);", to: "Shell.of(members).faces();", expect: 'SoundTest' },
  { name: '0.18.0 sound: no flaw where every face is covered', file: JAVA + 'step/SoundStep.java',
    from: "if (faces.isEmpty()) faces = Shell.of(members).faces();", to: "", expect: 'SoundTest' },
  { name: '0.18.0 sound: a draw past the last cell', file: JAVA + 'step/SoundStep.java',
    from: "Math.min(cells.size() - 1, (int) (random.getAsDouble() * cells.size()))", to: "(int) (random.getAsDouble() * cells.size())", expect: 'SoundTest' },
  { name: '0.18.0 sound: the first cell always', file: JAVA + 'step/SoundStep.java',
    from: "random.getAsDouble() * cells.size()", to: "0 * random.getAsDouble()", expect: 'SoundTest' },
  { name: '0.18.0 sound: every blow scored against one block', file: JAVA + 'step/SoundStep.java',
    from: "Ideals.accuracy(f.world().distanceTo(at), radius)", to: "Ideals.accuracy(f.world().distanceTo(at), 1)", expect: 'SoundTest' },
  { name: '0.18.0 sound: what was heard not saved', file: JAVA + 'step/SoundStep.java',
    from: ".forGetter(State::heard)", to: ".forGetter(x -> false)", expect: 'SoundTest' },
  { name: '0.18.0 sound: its own answers unread', file: JAVA + 'step/SoundStep.java',
    from: "Sounding.of(in).orElse(Sounding.DEFAULT)", to: "Sounding.DEFAULT", expect: 'SoundTest' },
  { name: '0.18.0 sound: unknown settings let through', file: JAVA + 'step/SoundStep.java',
    from: "j.only(KEYS);", to: "", expect: 'SoundTest' },
  // 0.15.0: a vein by ear. Run them alone with --only "0.15.0".
  { name: '0.15.0 by ear: a tap judged from its very point', file: JAVA + 'step/Sounding.java',
    from: "return VeinFaces.cell(pos, face, grid, c[0], c[1]).world();", to: "return new Anchor.Face(pos, face, u, v).world();", expect: 'EarTest' },
  { name: '0.15.0 by ear: a tap that names no point', file: JAVA + 'step/SetPropsPicks.java',
    from: "return sample.at().isPresent() && sample.at().get() instanceof Anchor.Face a && a.pos().equals(p.pos) && a.face() == p.face;", to: "return true;", expect: 'EarTest' },
  { name: '0.15.0 by ear: every vein turned alike', file: JAVA + 'step/SetProps.java',
    from: "random.getAsDouble() * Math.PI * 2", to: "0", expect: 'EarTest' },
  { name: '0.15.0 by ear: a grip drawn again at every blow', file: JAVA + 'step/HammerStep.java',
    from: "grips.containsKey(prop) ? grips.get(prop) : Wedges.grip(w, random.getAsDouble())", to: "Wedges.grip(w, random.getAsDouble())", expect: 'EarTest' },
  { name: '0.15.0 by ear: a hammer step saved before it unreadable', file: JAVA + 'step/HammerStep.java',
    from: ".format(2).migrate(1, d -> d)", to: ".format(2)", expect: 'EarTest' },
  { name: '0.15.0 by ear: a taken flaw still heard', file: JAVA + 'step/Sounding.java',
    from: "if (taken.contains(i)) continue;", to: "", expect: 'EarTest' },
  { name: '0.15.0 by ear: the farthest flaw heard', file: JAVA + 'step/Sounding.java',
    from: "if (q < d) {", to: "if (near == null || q > d) {", expect: 'EarTest' },
  { name: '0.15.0 by ear: a flaw under rock hollow', file: JAVA + 'step/Sounding.java',
    from: "(!b.open() || open.test(near))", to: "true", expect: 'EarTest' },
  { name: '0.15.0 by ear: a band that ends short of its edge', file: JAVA + 'step/Sounding.java',
    from: "if (d <= b.within()", to: "if (d < b.within()", expect: 'EarTest' },
  { name: '0.15.0 by ear: taps never too soon', file: JAVA + 'step/Sounding.java',
    from: "now - last < every", to: "false", expect: 'EarTest' },
  { name: '0.15.0 by ear: another world waited for', file: JAVA + 'step/Sounding.java',
    from: "last != null && now >= last && ", to: "last != null && ", expect: 'EarTest' },
  { name: '0.15.0 by ear: bands in any order', file: JAVA + 'step/Sounding.java',
    from: "within <= bands.get(bands.size() - 1).within()", to: "false", expect: 'EarTest' },
  { name: '0.15.0 by ear: the layout never turned', file: JAVA + 'step/Ideals.java',
    from: "final double sin = StrictMath.sin(turn);", to: "final double sin = 0;", expect: 'EarTest' },
  { name: '0.15.0 by ear: sounding with a prop taken back', file: JAVA + 'step/SetProps.java',
    from: "s.sounding().isPresent() && s.takeBack()", to: "false", expect: 'EarTest' },
  { name: '0.15.0 by ear: sounding with no accuracy', file: JAVA + 'step/SetProps.java',
    from: "s.sounding().isPresent() && !s.accuracy()", to: "false", expect: 'EarTest' },
  { name: '0.15.0 by ear: every blow good', file: JAVA + 'step/Wedges.java',
    from: "return struck - slackest <= s.even() + 1e-9;", to: "return true;", expect: 'EarTest' },
  { name: '0.15.0 by ear: the slackest never looked for', file: JAVA + 'step/Wedges.java',
    from: "slackest = Math.min(slackest, t);", to: ";", expect: 'EarTest' },
  { name: '0.15.0 by ear: a ring that climbs past home', file: JAVA + 'step/Wedges.java',
    from: "Math.min(1, tight / s.home())", to: "tight / s.home()", expect: 'EarTest' },
  { name: '0.15.0 by ear: grips all alike', file: JAVA + 'step/Wedges.java',
    from: "(s.gripMax() - s.gripMin()) * random", to: "0", expect: 'EarTest' },
  { name: '0.15.0 by ear: a pair the wrong way round', file: JAVA + 'step/Wedges.java',
    from: "out[1] < out[0]", to: "false", expect: 'EarTest' },
  { name: '0.15.0 by ear: blows beside a wedge', file: JAVA + 'step/HammerStep.java',
    from: "j.has(\"wedge\") && j.has(\"blows\")", to: "false", expect: 'EarTest' },
  { name: '0.15.0 by ear: a strain counted good', file: JAVA + 'step/HammerStep.java',
    from: "good + (ok ? 1 : 0)", to: "good + 1", expect: 'EarTest' },
  { name: '0.15.0 by ear: tightness not saved', file: JAVA + 'step/HammerStep.java',
    from: ".optionalFieldOf(\"tight\", Map.of()).forGetter(State::tight)", to: ".optionalFieldOf(\"tight\", Map.of()).forGetter(x -> Map.of())", expect: 'EarTest' },
  { name: '0.14.0 data: a file that is not JSON is dropped unnamed', file: JAVA + 'data/StintData.java',
    from: 'new ArrayList<>(unread)', to: 'new ArrayList<>()', expect: 'StintLoaderTest' },
  { name: '0.14.0 crafts: a tag chooses before an item', file: JAVA + 'run/Inputs.java',
    from: "if (exact.test(k) != named) continue;", to: "if (!named) continue;", expect: 'InputsTest' },
  { name: '0.14.0 crafts: one stack counts for two inputs', file: JAVA + 'run/Inputs.java',
    from: "left[slot] -= n;", to: "", expect: 'InputsTest' },
  { name: '0.14.0 crafts: an input short is not noticed', file: JAVA + 'run/Inputs.java',
    from: "if (want > 0) return new Allotted(taken, k, wants[k] - want);", to: "", expect: 'InputsTest' },
  { name: '0.14.0 crafts: a target\'s idle time is dropped', file: JAVA + 'run/Sessions.java',
    from: "req = req.idleTicks(own.idleTicks().getAsInt());", to: "{ }", expect: 'SessionRequestTest' },
  { name: '0.14.0 crafts: a target\'s distance is dropped', file: JAVA + 'run/Sessions.java',
    from: "if (own.maxDistance().isPresent())", to: "if (false)", expect: 'SessionRequestTest' },
  { name: '0.14.0 crafts: a live session gets an idle time', file: JAVA + 'run/Sessions.java',
    from: " && !kind.equals(LIVE)", to: "", expect: 'SessionRequestTest' },
  { name: '0.14.0 crafts: an idle time on a live session loads', file: JAVA + 'data/StintData.java',
    from: "t.session().idleTicks().isPresent() && ", to: "false && ", expect: 'CraftReadTest' },
  { name: '0.14.0 crafts: set_props takes several inputs', file: JAVA + 'data/Readers.java',
    from: "if (inputs.size() > 1 && ", to: "if (false && ", expect: 'CraftReadTest' },
  { name: '0.14.0 crafts: a result that is no item loads', file: JAVA + 'data/Readers.java',
    from: "if (item == null || !env.items().test(item))", to: "if (item == null)", expect: 'CraftReadTest' },
  { name: '0.14.0 crafts: two inputs share a name', file: JAVA + 'data/Readers.java',
    from: "in.name().isPresent() && !names.add(in.name().get())", to: "in.name().isPresent() && !names.add(in.name().get()) && false", expect: 'CraftReadTest' },
  { name: '0.14.0 crafts: a result takes an input\'s name', file: JAVA + 'data/Readers.java',
    from: "r.name().isPresent() && !names.add(r.name().get())", to: "r.name().isPresent() && !names.add(r.name().get()) && false", expect: 'CraftReadTest' },
  { name: '0.14.0 crafts: results beside a finish load', file: JAVA + 'data/Readers.java',
    from: "if (finish.isPresent()) return err(id, \"\\\"results\\\"", to: "if (false) return err(id, \"\\\"results\\\"", expect: 'CraftReadTest' },
  { name: '0.14.0 lift: a line stays where its piece was', file: JAVA + 'step/Line.java',
    from: "(i % 3 == 0 ? by.getX() : i % 3 == 1 ? by.getY() : by.getZ())", to: "0", expect: 'ChiselTest' },
  { name: '0.14.0 lift: a tracing forgets where it was moved from', file: JAVA + 'step/TraceStep.java',
    from: "lastAlong, Line.moved(lastAt, by),", to: "lastAlong, lastAt,", expect: 'ChiselTest' },
  { name: '0.16.0 stroke: any player\'s report counts', file: JAVA + 'step/Stroke.java',
    from: 'number == n && by.equals(who)', to: 'number == n', expect: 'StrokeTest' },
  { name: '0.16.0 stroke: a second press counts', file: JAVA + 'step/Stroke.java',
    from: 'number == n && by.equals(who)', to: 'by.equals(who)', expect: 'StrokeTest' },
  { name: '0.16.0 stroke: it goes on once ended', file: JAVA + 'step/Stroke.java',
    from: 'end.isEmpty() && number', to: 'number', expect: 'StrokeTest' },
  { name: '0.16.0 stroke: a tick too many', file: JAVA + 'step/Stroke.java',
    from: 'now - s.at >= within', to: 'now - s.at > within', expect: 'StrokeTest' },
  { name: '0.16.0 stroke: no time of its own', file: JAVA + 'step/Stroke.java',
    from: 'if (now - s.at >= within) return', to: 'if (false) return', expect: 'StrokeTest' },
  { name: '0.16.0 stroke: any slip is looking away', file: JAVA + 'step/Stroke.java',
    from: 'now - since >= AWAY', to: 'now - since >= 0', expect: 'StrokeTest' },
  { name: '0.16.0 stroke: off since the press', file: JAVA + 'step/Stroke.java',
    from: 'off.orElse(now)', to: 'off.orElse(at)', expect: 'StrokeTest' },
  { name: '0.16.0 stroke: seeing the line again changes nothing', file: JAVA + 'step/Stroke.java',
    from: 'new Heard(s.off(Optional.empty()), true)', to: 'new Heard(s, true)', expect: 'StrokeTest' },
  { name: '0.16.0 stroke: a miss counts as a sample', file: JAVA + 'step/Stroke.java',
    from: 'new Heard(s.missed(now), false)', to: 'new Heard(s.missed(now), true)', expect: 'StrokeTest' },
  { name: '0.16.0 stroke: somebody is behind it after a restart', file: JAVA + 'step/Stroke.java',
    from: '(by, number, at, off, end) -> new Stroke(by, number, at, off, end, false)', to: '(by, number, at, off, end) -> new Stroke(by, number, at, off, end, true)', expect: 'StrokeTest' },
  { name: '0.16.0 stroke: a moved piece forgets it', file: JAVA + 'step/TraceStep.java',
    from: 'Line.moved(countedAt, by), stroke);', to: 'Line.moved(countedAt, by), Optional.empty());', expect: 'StrokeTest' },
  { name: '0.16.0 stroke: read without its time', file: JAVA + 'step/TraceStep.java',
    from: 'if (!k.has("within")) throw', to: 'if (false) throw', expect: 'TraceDataTest' },
  { name: '0.16.0 optional trace: every step looked at alone', file: JAVA + 'data/Readers.java',
    from: 'if (to < steps.size() && steps.get(to - 1).optional()) continue;', to: '', expect: 'OptionalTraceTest' },
  { name: '0.16.0 optional trace: looked for past the required step', file: JAVA + 'data/Readers.java',
    from: 'if (to < steps.size() && steps.get(to - 1).optional()) continue;', to: 'if (to < steps.size()) continue;', expect: 'OptionalTraceTest' },
  { name: '0.16.0 optional trace: beside a hammer', file: JAVA + 'data/Readers.java',
    from: 'dev.acemagex.stint.step.ChiselStep.ID, dev.acemagex.stint.step.HammerStep.ID, dev', to: 'dev.acemagex.stint.step.ChiselStep.ID, dev', expect: 'OptionalTraceTest' },
  { name: '0.16.0 optional trace: beside a sounding step', file: JAVA + 'data/Readers.java',
    from: 'dev.acemagex.stint.step.HammerStep.ID, dev.acemagex.stint.step.SoundStep.ID,\n', to: 'dev.acemagex.stint.step.HammerStep.ID,\n', expect: 'OptionalTraceTest' },
  { name: '0.16.0 optional trace: a finish along it', file: JAVA + 'data/Readers.java',
    from: 'd.id().equals(along) && !d.optional()', to: 'd.id().equals(along)', expect: 'OptionalTraceTest' },
  { name: '0.14.0 lift: a cut that spreads stays behind', file: JAVA + 'step/ChiselStep.java',
    from: "s.at().add(by.getX(), by.getY(), by.getZ())", to: "s.at()", expect: 'ChiselTest' },
];

const USAGE = `usage: node tools/stint-mutants.js [--only <name prefix>] [--java <JDK folder>]
With no option, all ${MUTANTS.length} mutants run, about 30 s each.`;

// An option it does not know stops it: --help once started the whole run (B-206).
function args() {
  const a = process.argv.slice(2);
  if (a.includes('--help') || a.includes('-h')) return { help: true };
  const opts = {};
  for (let i = 0; i < a.length; i += 2) {
    if (a[i] !== '--only' && a[i] !== '--java') throw new Error(`stint-mutants: unknown option ${a[i]}\n${USAGE}`);
    if (!a[i + 1] || a[i + 1].startsWith('--')) throw new Error(`stint-mutants: ${a[i]} needs a value\n${USAGE}`);
    opts[a[i].slice(2)] = a[i + 1];
  }
  return opts;
}

// -P<id>Jar for every optional mod a suite mod compiles against (Gradle evaluates every subproject, so Qualia's Jade and
// EMI too): the installed jars, by mod ID in the main folder's reference/modlist.csv, as tools/suite.js does.
function compileJarArgs() {
  const main = mainFolder();
  const csv = fs.readFileSync(path.join(main, 'reference', 'modlist.csv'), 'utf8').split(/\r?\n/);
  const header = csv[0].split(',').map((h) => h.replace(/"/g, ''));
  const col = (n) => header.indexOf(n);
  const ids = [...new Set(SUITE_MODS.flatMap((m) => m.compileAgainst || []))];
  return ids.map((id) => {
    const row = csv.slice(1).map((l) => (l.match(/"([^"]*)"/g) || []).map((x) => x.slice(1, -1)))
      .find((f) => (f[col('mod_ids')] || '').split(/[;, ]+/).includes(id) && f[col('enabled')] === 'True');
    if (!row) throw new Error(`stint-mutants: ${id} is not an enabled mod in the main folder's modlist.csv`);
    return `-P${id}Jar=${path.join(main, 'minecraft', 'mods', row[col('file')]).split(path.sep).join('/')}`;
  });
}

function copySuite(dir, suite = path.join(ROOT, 'suite')) {
  const spike = path.join(suite, 'spike');
  const skip = new Set(['build', '.gradle', 'run']);
  // build output sits at the suite's top or a mod's top; a Java package of the same name (Knack's run/) is copied
  const outputAt = (src) => skip.has(path.basename(src)) && path.relative(suite, src).split(path.sep).length <= 2;
  fs.cpSync(suite, dir, { recursive: true, filter: (src) => path.resolve(src) !== spike && !outputAt(src) });
}

// the Gradle test tasks of the mods named (a mutant's `mod`, default stint)
function stintTests(jdk, dir, jars, mods = ['stint']) {
  const wrapper = path.join(dir, 'gradlew.bat');
  const home = jdk.home.split(path.sep).join('/');
  const all = ['--no-daemon', `-Dorg.gradle.java.installations.paths=${home}`, '-PsourceTree=unstamped', ...jars, ...mods.map((m) => `:${m}:test`)];
  const env = { ...process.env, JAVA_HOME: jdk.home };
  const r = withBuildSlot('stint mutants', (mark) => process.platform === 'win32'
    ? spawnSync('cmd.exe', ['/d', '/s', '/c', `"${[wrapper, ...mark, ...all].map((x) => `"${x}"`).join(' ')}"`], { cwd: dir, env, encoding: 'utf8', windowsVerbatimArguments: true, maxBuffer: 1 << 26 })
    : spawnSync(path.join(dir, 'gradlew'), [...mark, ...all], { cwd: dir, env, encoding: 'utf8', maxBuffer: 1 << 26 }), { keep: true, minutes: PIECE_MINUTES });
  return { status: r.status, timedOut: r.timedOut, out: (r.stdout || '') + (r.stderr || '') };
}

function main() {
  const opts = args();
  if (opts.help) {
    console.log(USAGE);
    return;
  }
  const chosen = MUTANTS.filter((m) => !opts.only || m.name.startsWith(opts.only));
  // none chosen would end in "OK, each of the 0 mutant(s)"
  if (!chosen.length) throw new Error(`stint-mutants: no mutant's name starts with "${opts.only}"`);
  const jdk = findJdk(opts.java);
  const jars = compileJarArgs();
  // every mutant's text first, the ones not chosen too: a stale one used to stop a full run only when its turn came (B-182)
  const stale = MUTANTS.filter((m) => fs.readFileSync(path.join(ROOT, 'suite', m.file), 'utf8').split(m.from).length !== 2);
  if (stale.length) throw new Error(`stint-mutants: the text to replace is not in its file exactly once:\n${stale.map((m) => `  ${m.name} (${m.file})`).join('\n')}`);
  const base = fs.mkdtempSync(path.join(os.tmpdir(), 'stint-mutants-'));
  let failed = 0;
  try {
    // the clean copy first: a mutant's failure means nothing if the tests fail without it
    const clean = path.join(base, 'clean');
    copySuite(clean);
    const c = stintTests(jdk, clean, jars, [...new Set(chosen.map((m) => m.mod || 'stint'))]);
    if (c.status !== 0) {
      console.log(c.out.split(/\r?\n/).slice(-40).join('\n'));
      throw new Error('stint-mutants: the clean copy\'s tests fail; fix them first');
    }
    console.log('stint-mutants: the clean copy passes');
    chosen.forEach((m, i) => {
      const dir = path.join(base, `m${i}`);
      copySuite(dir, clean); // not the folder again: a merge into it meanwhile would test code the clean run never saw
      const file = path.join(dir, m.file);
      const text = fs.readFileSync(file, 'utf8');
      if (text.split(m.from).length !== 2) throw new Error(`stint-mutants: "${m.name}": the text to replace is not in ${m.file} exactly once`);
      fs.writeFileSync(file, text.split(m.from).join(m.to));
      const r = stintTests(jdk, dir, jars, [m.mod || 'stint']);
      const caught = r.status !== 0 && new RegExp(`^${m.expect} > .* FAILED`, 'm').test(r.out);
      if (!caught) failed++;
      console.log(`${caught ? 'BITES ' : 'MISSED'} ${m.name} (expected a failure in ${m.expect}${r.timedOut ? '; it ran past its time limit' : r.status === 0 ? '; every test passed' : ''})`);
      fs.rmSync(dir, { recursive: true, force: true });
    });
  } finally {
    fs.rmSync(base, { recursive: true, force: true });
  }
  if (failed) {
    console.log(`stint-mutants: ${failed} of ${chosen.length} mutant(s) not caught`);
    process.exit(1);
  }
  console.log(`stint-mutants: OK, each of the ${chosen.length} mutant(s) failed its test`);
}

try {
  main();
} catch (e) {
  console.error(e.message);
  process.exit(e.exit || 2);
}
