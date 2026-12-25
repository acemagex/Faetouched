package dev.acemagex.tendon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import dev.acemagex.tendon.core.CreatureFile;
import dev.acemagex.tendon.core.Rig;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;

/** A creature's file and its fit to a model: every fault named, with the bone or key it is about. */
class FileTest {

    private static final String GOOD = Giant.file(false, 1.25);

    private static void refused(final String from, final String to, final String... says) {
        assertTrue(GOOD.contains(from), "the good file holds " + from);
        final List<String> problems = new ArrayList<>();
        final CreatureFile file = CreatureFile.read(JsonParser.parseString(GOOD.replace(from, to)), problems);
        final Rig rig = file == null ? null : Rig.fit(file, new Giant(0, 1.25).bones, problems);
        assertNull(rig, to);
        for (final String s : says) assertTrue(problems.stream().anyMatch(p -> p.contains(s)), to + ": no \"" + s + "\" in " + problems);
    }

    @Test
    void aGoodFileIsRead() {
        final List<String> problems = new ArrayList<>();
        final CreatureFile f = CreatureFile.read(JsonParser.parseString(GOOD), problems);
        assertEquals(List.of(), problems);
        assertEquals(1.25, f.crouch());
        assertEquals(4, f.limbs().size());
        assertNotNull(Rig.fit(f, new Giant(0, 1.25).bones, problems));
        assertEquals(List.of(), problems);
    }

    @Test
    void faultsInTheFile() {
        refused("\"crouch\": 1.25", "\"crouch\": -1", "\"crouch\" is not a number from 0.0 to 4.0");
        refused("\"crouch\": 1.25", "\"crouch\": \"deep\"", "\"crouch\" is not a number");
        refused("\"crouch\"", "\"crouhc\"", "unknown key \"crouhc\"");
        refused("\"entity\": \"test:giant\"", "\"entity\": \"Giant\"", "\"entity\" is \"Giant\"");
        refused("\"top\": \"leshy\", ", "", "\"top\" is missing");
        refused("\"kind\": \"leg\", \"upper\": \"left_leg\"", "\"kind\": \"tail\", \"upper\": \"left_leg\"", "limb \"left\": \"kind\" is \"tail\"");
        refused("\"kind\": \"leg\", \"upper\": \"left_leg\"", "\"kind\": \"arm\", \"upper\": \"left_leg\"", "limb \"left\": unknown key \"sole\"", "limb \"left\": \"end\" is missing", "limb \"left\": \"tips\" is missing");
        refused("[-19, 10, -6.5]", "[-19, 10]", "limb \"left arm\": \"tips\" is missing or not a list of 1 to 16 points");
        refused("[[-19, 10, -6.5], [-19, 10, -1.5], [-12, 13, -6.5]], \"fold\": 125.0", "[[-19, 10, -6.5]], \"fold\": 5", "limb \"left arm\": \"fold\" is not a number from 10.0 to 170.0");
        refused("\"points\": \"forward\", \"sole\": [-8, 8], \"width\": 8}, ", "\"points\": \"up\", \"sole\": [8, -8], \"width\": -1}, ", "\"points\" is \"up\"", "\"sole\" is [8.0, -8.0]", "limb \"left\": \"width\" is not a number from 0.0 to 256.0");
        final String fold = "[-12, 13, -6.5]], \"fold\": 125.0";
        refused(fold, fold + ", \"palm\": [[-14, 21, -7]]", "limb \"left arm\": \"palm\" is not two opposite corners of a flat face");
        refused(fold, fold + ", \"palm\": [[-14, 21, -7], [-13, 26, -1]]", "limb \"left arm\": \"palm\" is not two opposite corners");
        refused(fold, fold + ", \"palm\": [[-14, 21, -7], [-14, 21, -1]]", "limb \"left arm\": \"palm\" is not two opposite corners");
        refused("\"sole\": [-8, 8], \"width\": 8}, ", "\"sole\": [-8, 8], \"width\": 8, \"palm\": [[-14, 21, -7], [-14, 26, -1]]}, ", "limb \"left\": unknown key \"palm\"");
        final List<String> problems = new ArrayList<>();
        assertNull(CreatureFile.read(JsonParser.parseString("[]"), problems));
        assertFalse(problems.isEmpty());
    }

    @Test
    void faultsAgainstTheModel() {
        refused("\"bend\": \"left_shin\"", "\"bend\": \"left_knee\"", "limb \"left\" \"bend\" names the bone \"left_knee\", which the model does not have");
        refused("\"bend\": \"left_shin\"", "\"bend\": \"right_shin\"", "\"right_shin\" is not under \"left_leg\"");
        refused("\"top\": \"leshy\"", "\"top\": \"body\"", "\"top\" is \"body\"");
        refused("\"end\": \"left_hand\"", "\"end\": \"right_hand\"", "limb \"left arm\": \"right_hand\" is not under \"left_forearm\"");
        refused("[\"body\", \"left_leg\", \"right_leg\"]", "[\"body\"]", "limb \"left\": neither \"left_leg\" nor a bone that carries it is in \"lower\"");
        refused("[\"body\", \"left_leg\", \"right_leg\"]", "[\"left_leg\", \"left_shin\", \"right_leg\"]", "it would be lowered twice");
        refused("[\"body\", \"left_leg\", \"right_leg\"]", "[\"body\", \"left_leg\", \"right_leg\", \"body\"]", "\"lower\" names \"body\" more than once");
        refused("[\"body\", \"left_leg\", \"right_leg\"]", "[\"leshy\"]", "names the top bone");
        final String fold = "[-12, 13, -6.5]], \"fold\": 125.0";
        refused(fold, fold + ", \"palm\": [[-17, 21, -7], [-17, 26, -1]]", "limb \"left arm\": the face of \"palm\" goes through the pivot of \"left_hand\"");
        final Giant g = new Giant(0, 1.25);
        g.bone("leshy").getCubes().add(new GeoCube(null, null, null, null, 0, false));
        final List<String> problems = new ArrayList<>();
        assertNull(Rig.fit(g.rig.file, g.bones, problems));
        assertTrue(problems.getFirst().contains("the top bone \"leshy\" has boxes of its own"), problems.toString());
    }

    @Test
    void aWidthWithNoSoleIsReadUnderTheFoot() {
        // the ground is read where toe and heel lie along the model: with neither named, that is where the foot is, not the model's middle
        final List<String> problems = new ArrayList<>();
        final Giant g = new Giant(0, 1.25);
        final CreatureFile f = CreatureFile.read(JsonParser.parseString(GOOD.replace("\"sole\": [-8, 8], ", "")), problems);
        g.bone("left_shin").updatePivot(-7, 22, 20);
        final Rig rig = Rig.fit(f, g.bones, problems);
        assertEquals(List.of(), problems);
        assertEquals(20, rig.legs.getFirst().limb().tip().z);
        assertEquals(20, rig.legs.getFirst().toe());
        assertEquals(20, rig.legs.getFirst().heel());
    }

    @Test
    void nothingStaysInABoneForTheNextMoment() {
        // GeckoLib resets a bone its animation does not move only while the bone is not marked as changed
        final Giant g = new Giant(0, 1.25);
        for (int i = 0; i < 30; i++) {
            g.animate(0.5);
            g.fit(i / 60.0, new org.joml.Vector3d(0, 0.5, 0.5), -90, true, true, (x, z, highest, lowest) -> z > 0.5 ? 0 : 0.5);
        }
        assertTrue(g.walker.lowered() > 0.1, "it was fitted");
        for (final String name : g.rig.bones) {
            final GeoBone b = g.bone(name);
            assertFalse(b.hasRotationChanged() || b.hasPositionChanged() || b.hasScaleChanged(), name + " is left marked");
        }
    }
}
