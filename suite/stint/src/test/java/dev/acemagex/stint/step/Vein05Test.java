package dev.acemagex.stint.step;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import dev.acemagex.stint.TestEnv;
import dev.acemagex.stint.api.StepSettings;
import dev.acemagex.stint.data.StintData;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** Stint 0.5.0's data and rules (B-171; docs/api-sketch-0.5.md): the flash's outline and the vein's tint. */
class Vein05Test {

    private static final ResourceLocation T = ResourceLocation.parse("mypack:vein");
    private static final ResourceLocation S = ResourceLocation.parse("mypack:seq");
    private static final String SEQ = "{ \"format\": 1, \"steps\": [ { \"id\": \"mark\", \"type\": \"stint:mark\" }, "
            + "{ \"id\": \"memory\", \"type\": \"stint:recall\", \"settings\": { \"length\": 4 } } ] }";

    private static StintData load(final String target, final List<String> log) {
        final Map<ResourceLocation, JsonElement> t = Map.of(T, TestEnv.json(target));
        return StintData.readAll(t, Map.of(S, TestEnv.json(SEQ)), TestEnv.ENV, log::add);
    }

    private static String blob(final String more) {
        return "{ \"format\": 1, \"kind\": \"block_blob\", \"floor\": \"ore\", \"sequence\": \"mypack:seq\"" + more + " }";
    }

    private static RecallStep.Settings recall(final String json) {
        return new RecallStep().settings(new StepSettings(TestEnv.json(json), TestEnv.RULES, S, "memory")).getOrThrow();
    }

    private static boolean recallRefused(final String json) {
        return new RecallStep().settings(new StepSettings(TestEnv.json(json), TestEnv.RULES, S, "memory")).error().isPresent();
    }

    @Test
    void aRecallHasNoOutlineUnlessItAsks() {
        assertTrue(recall("{ \"length\": 4 }").outline().isEmpty(), "0.4.0's drawings exactly");
        final RecallStep.Outline o = recall("{ \"length\": 4, \"outline\": { \"colour\": 4294952986 } }").outline().orElseThrow();
        assertEquals(0xFFFFC81A, o.colour(), "written unsigned");
        assertEquals(Recall.Width.MEDIUM, o.width(), "medium by default");
        assertTrue(o.through(), "seen through everything by default");
        final RecallStep.Outline thin = recall("{ \"length\": 4, \"outline\": { \"colour\": -14080, \"width\": \"thin\", \"through\": false } }").outline().orElseThrow();
        assertEquals(Recall.Width.THIN, thin.width());
        assertFalse(thin.through());
        assertEquals(-14080, thin.colour(), "written signed");
    }

    @Test
    void aBadOutlineIsRefused() {
        assertTrue(recallRefused("{ \"length\": 4, \"outline\": { \"width\": \"thin\" } }"), "no colour");
        assertTrue(recallRefused("{ \"length\": 4, \"outline\": { \"colour\": 1, \"width\": \"wide\" } }"), "an unknown width");
        assertTrue(recallRefused("{ \"length\": 4, \"outline\": { \"colour\": 1, \"glow\": true } }"), "an unknown key");
        assertTrue(recallRefused("{ \"length\": 4, \"outline\": \"gold\" }"), "not an object");
        assertTrue(recallRefused("{ \"length\": 4, \"outline\": { \"colour\": 1.5 } }"), "a fractional colour");
        // control: the plainest outline loads
        assertFalse(recallRefused("{ \"length\": 4, \"outline\": { \"colour\": 1 } }"));
    }

    @Test
    void theOutlineReachesTheShownDataAsWritten() {
        // a width, depth and colour none of which is a default or the pack's, so a build that pins any of them is caught
        final RecallStep.Settings s = recall("{ \"length\": 4, \"outline\": { \"colour\": 305419896, \"width\": \"thick\", \"through\": false } }");
        final net.minecraft.nbt.CompoundTag t = new net.minecraft.nbt.CompoundTag();
        RecallStep.putOutline(t, s.outline());
        assertEquals(0x12345678, t.getInt("outline_colour"));
        assertEquals("thick", t.getString("outline_width"));
        assertTrue(t.contains("outline_through"));
        assertFalse(t.getBoolean("outline_through"));
        final net.minecraft.nbt.CompoundTag thin = new net.minecraft.nbt.CompoundTag();
        RecallStep.putOutline(thin, recall("{ \"length\": 4, \"outline\": { \"colour\": 1, \"width\": \"thin\" } }").outline());
        assertEquals("thin", thin.getString("outline_width"));
        assertTrue(thin.getBoolean("outline_through"));
        // control: no outline writes no key, as 0.4.0
        final net.minecraft.nbt.CompoundTag none = new net.minecraft.nbt.CompoundTag();
        RecallStep.putOutline(none, java.util.Optional.empty());
        assertTrue(none.isEmpty());
    }

    @Test
    void duringABeatTheTintLeavesTheLookedAtFace() {
        final BlockPos a = new BlockPos(0, 64, 0);
        final Map<BlockPos, Set<Direction>> faces = Reveal.faces(List.of(a), p -> false);
        final Map<BlockPos, Set<Direction>> less = Reveal.without(faces, a, Direction.UP);
        assertFalse(less.get(a).contains(Direction.UP));
        assertEquals(5, less.get(a).size(), "only that face");
        assertEquals(6, faces.get(a).size(), "the faces it was given are left as they were");
        // control: a face that is not open, or a block that is not a member, changes nothing
        assertEquals(faces, Reveal.without(faces, a.above(5), Direction.UP));
        final Map<BlockPos, Set<Direction>> two = Reveal.faces(List.of(a, a.above()), p -> false);
        assertFalse(two.get(a).contains(Direction.UP), "the face between two members is not open");
        assertEquals(two, Reveal.without(two, a, Direction.UP));
    }

    @Test
    void aFlashIsOutlinedOnlyWhileItIsLit() {
        assertEquals(2, Recall.outlined(2, true, true), "the lit flash's block");
        assertEquals(-1, Recall.outlined(-1, true, true), "dark between flashes or in the pause");
        assertEquals(-1, Recall.outlined(2, false, true), "after the first answer of a looping showing");
        assertEquals(-1, Recall.outlined(2, true, false), "a step with no outline");
        assertEquals(0, Recall.outlined(0, true, true), "the first flash too");
    }

    @Test
    void aTargetFileMayAskForTheTint() {
        final List<String> log = new ArrayList<>();
        final StintData plain = load(blob(""), log);
        assertEquals(List.of(), log);
        assertTrue(plain.target(T).orElseThrow().reveal().isEmpty(), "no reveal: no tint, 0.4.0's summary");
        final StintData tinted = load(blob(", \"reveal\": { \"colour\": 2131763248 }"), log);
        assertEquals(List.of(), log);
        assertEquals(java.util.Optional.of(Reveal.Look.tint(0x7F102030)), tinted.target(T).orElseThrow().reveal(), "the file's own colour, not the pack's teal; a tint unless it says otherwise");
        // 0.8.0: an outline, every key of it written, none at its default
        final StintData outlined = load(blob(", \"reveal\": { \"colour\": 2131763248, \"style\": \"outline\", \"edges\": \"facing\", \"flat_joins\": true, \"width\": \"thick\" }"), log);
        assertEquals(List.of(), log);
        final Reveal.Look look = outlined.target(T).orElseThrow().reveal().orElseThrow();
        assertEquals(new Reveal.Look(0x7F102030, Reveal.Style.OUTLINE, Reveal.Edges.FACING, true, Reveal.Width.THICK), look);
        assertEquals(0xFF102030, look.line(), "its lines are opaque");
        assertEquals(new Reveal.Look(5, Reveal.Style.OUTLINE, Reveal.Edges.NEAR, false, Reveal.Width.THIN),
                load(blob(", \"reveal\": { \"colour\": 5, \"style\": \"outline\" }"), log).target(T).orElseThrow().reveal().orElseThrow(), "the defaults: the frontmost edges, the shape, thin");
        // reveal is Stint's key, held back from the target kind: Heddle's block_blob refuses keys it does not know, so a
        // key missing here would stop the pack's tin targets loading (the test env's kind cannot show that by itself)
        assertTrue(dev.acemagex.stint.data.Readers.TARGET_KEYS.contains("reveal"));
    }

    @Test
    void aBadRevealIsRefused() {
        final String[] refused = {
            blob(", \"reveal\": { \"colour\": 1.5 }"),
            blob(", \"reveal\": { \"colour\": 4294967296 }"),
            blob(", \"reveal\": { \"tint\": 1 }"),
            blob(", \"reveal\": { }"),
            blob(", \"reveal\": 1"),
            // 0.8.0: a style there is none of, an outline's keys on a tint, and values there are none of
            blob(", \"reveal\": { \"colour\": 1, \"style\": \"glow\" }"),
            blob(", \"reveal\": { \"colour\": 1, \"edges\": \"near\" }"),
            blob(", \"reveal\": { \"colour\": 1, \"style\": \"outline\", \"edges\": \"far\" }"),
            blob(", \"reveal\": { \"colour\": 1, \"style\": \"outline\", \"width\": 2 }"),
            blob(", \"reveal\": { \"colour\": 1, \"style\": \"outline\", \"flat_joins\": \"yes\" }"),
            // a zone has no members to tint
            "{ \"format\": 1, \"kind\": \"zone\", \"floor\": \"none\", \"sequence\": \"mypack:seq\", \"reveal\": { \"colour\": 1 } }",
        };
        for (final String target : refused) {
            final List<String> log = new ArrayList<>();
            assertTrue(load(target, log).target(T).isEmpty(), "refused: " + target);
        }
        // an entity has no members either; another mod's kind is not known at load, so its file is taken
        final List<String> log = new ArrayList<>();
        assertTrue(load("{ \"format\": 1, \"kind\": \"entity\", \"floor\": \"none\", \"sequence\": \"mypack:seq\", \"reveal\": { \"colour\": 1 } }", log).target(T).isEmpty());
        assertTrue(load("{ \"format\": 1, \"kind\": \"othermod:vein\", \"floor\": \"ore\", \"sequence\": \"mypack:seq\", \"reveal\": { \"colour\": 1 } }", log).target(T).isPresent(), log.toString());
    }

    @Test
    void theTintColoursOnlyARecordInPlay() {
        final java.util.Optional<Reveal.Look> five = java.util.Optional.of(Reveal.Look.tint(5));
        assertEquals(five, Reveal.look(five, false));
        assertTrue(Reveal.look(five, true).isEmpty(), "a released record is not shown");
        assertTrue(Reveal.look(java.util.Optional.empty(), false).isEmpty(), "no reveal, nothing shown");
    }

    @Test
    void theTintLiesOnEveryOpenFaceAndNoOther() {
        // two members side by side along x, a full block above the first, the rest air
        final BlockPos a = new BlockPos(0, 64, 0);
        final BlockPos b = a.east();
        final Set<BlockPos> full = Set.of(a.above());
        final Map<BlockPos, Set<Direction>> faces = Reveal.faces(List.of(a, b), full::contains);
        assertEquals(List.of(a, b), List.copyOf(faces.keySet()), "member order");
        assertFalse(faces.get(a).contains(Direction.EAST), "shut beside another member");
        assertFalse(faces.get(b).contains(Direction.WEST));
        assertFalse(faces.get(a).contains(Direction.UP), "shut beside a full block");
        assertTrue(faces.get(b).contains(Direction.UP), "open beside air");
        assertEquals(4, faces.get(a).size());
        assertEquals(5, faces.get(b).size());
        // a member walled in on every side has no open face, and draws nothing
        final Map<BlockPos, Set<Direction>> buried = Reveal.faces(List.of(a), p -> true);
        assertTrue(buried.get(a).isEmpty());
        // agrees with the open-face rule the flashes' pool uses
        for (final Direction d : Direction.values()) assertEquals(VeinFaces.exposed(Set.of(a, b), full::contains, b, d), faces.get(b).contains(d));
    }

    /** 0.13.1: every colour of a recall in either spelling; both together are refused. */
    @Test
    void aRecallsColoursReadInEitherSpellingAndNotInBoth() {
        final String all = "{ \"length\": 4, \"colour\": 1, \"hit_colour\": 2, \"miss_colour\": 3, \"outline\": { \"colour\": 4 }, \"highlight\": { \"colour\": 5 }, \"dots\": { \"colour\": 6 } }";
        final RecallStep.Settings american = recall(all.replace("colour", "color"));
        final RecallStep.Settings british = recall(all);
        assertEquals(List.of(1, 2, 3, 4, 5, 6), List.of(american.colour(), american.hitColour(), american.missColour(), american.outline().orElseThrow().colour(),
                american.looks().highlight().orElseThrow().colour(), american.looks().dots().orElseThrow().colour()));
        assertEquals(british.outline(), american.outline());
        assertEquals(british.looks(), american.looks());
        assertTrue(recall("{ \"length\": 4, \"outline\": { \"color\": \"flash\" } }").looks().outlineFlash());
        for (final String two : List.of("\"colour\": 1, \"color\": 1", "\"hit_colour\": 1, \"hit_color\": 1", "\"miss_colour\": 1, \"miss_color\": 1",
                "\"outline\": { \"colour\": 1, \"color\": 1 }", "\"highlight\": { \"colour\": 1, \"color\": 1 }", "\"dots\": { \"colour\": 1, \"color\": 1 }")) {
            assertTrue(recallRefused("{ \"length\": 4, " + two + " }"), two);
        }
    }

    /** 0.13.1: a target file's reveal likewise. */
    @Test
    void aRevealReadsInEitherSpellingAndNotInBoth() {
        final List<String> log = new java.util.ArrayList<>();
        assertEquals(load(blob(", \"reveal\": { \"colour\": 7 }"), log).target(T).orElseThrow().reveal(), load(blob(", \"reveal\": { \"color\": 7 }"), log).target(T).orElseThrow().reveal());
        assertEquals(List.of(), log);
        assertTrue(load(blob(", \"reveal\": { \"colour\": 7, \"color\": 7 }"), log).target(T).isEmpty());
        assertTrue(log.toString().contains("two spellings of one key"), log.toString());
    }
}
