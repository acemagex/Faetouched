package dev.acemagex.heddle.client.effect;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.heddle.effect.SpellColour;
import dev.acemagex.heddle.effect.SpellFile;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

/** Heddle 0.29.0: what an editor of spell files is told, with a stand-in for Photon. */
class SpellAnswersTest {

    private static final String SPARKS = "{type: \"particle_emitter\", data: {name: \"sparks\", transform: {id: \"b\", _parentId: \"a\"}, colour: {type: \"spell_colour\", data: {of: \"gem\"}}}}";

    /** Photon as far as it is asked here: it refuses what it is told to refuse. */
    private static final class Stand implements SpellHook {
        private final List<String> made = new ArrayList<>();
        private RuntimeException atReady;
        private RuntimeException atKnown;

        @Override
        public CompoundTag effect(final CompoundTag project) {
            return project.getCompound("fx");
        }

        @Override
        public void known(final CompoundTag fx) {
            if (atKnown != null) throw atKnown;
        }

        @Override
        public CompoundTag gradient(final SpellColour.End start, final SpellColour.End end) {
            final CompoundTag out = new CompoundTag();
            out.putFloat("red", start.red());
            return out;
        }

        @Override
        public Object ready(final CompoundTag fx, final int gem, final int wood) {
            if (atReady != null) throw atReady;
            made.add(fx.getCompound("fxData").getList("fxObjects", 10).getCompound(0).getCompound("data").getString("name"));
            return fx;
        }

        @Override
        public Played start(final Object ready, final ClientLevel level, final Where where) {
            throw new AssertionError("nothing is played to answer an editor");
        }
    }

    private final Stand photon = new Stand();
    private final SpellEffects spells = new SpellEffects(() -> Optional.of(photon), (id, why) -> { });

    private static CompoundTag project(final String objects) {
        return SpellFile.parse("{fx: {fxData: {fxObjects: [" + objects + "]}}}").getOrThrow();
    }

    private static String moment(final String word, final String id) {
        return "{type: \"spell_moment\", data: {name: \"" + word + "\", moment: \"" + word + "\", transform: {id: \"" + id + "\"}}}";
    }

    @Test
    void whatPlaysIsNotRefusedAndEachMomentWasTried() {
        final String embers = SPARKS.replace("\"b\"", "\"d\"").replace("\"a\"", "\"c\"");
        assertEquals(Optional.empty(), spells.refusal(project(moment("impact", "a") + "," + SPARKS + "," + moment("fade", "c") + "," + embers)));
        assertEquals(List.of("impact", "fade"), photon.made);
    }

    @Test
    void theFilesOwnFaultGoesFirstAndThenWhatPhotonSays() {
        photon.atReady = new IllegalStateException("this Photon doesn't know mist");
        assertTrue(spells.refusal(project(SPARKS)).orElseThrow().contains("no Spell moment"));
        assertEquals("this Photon doesn't know mist", spells.refusal(project(moment("impact", "a") + "," + SPARKS)).orElseThrow());
        photon.atReady = new NullPointerException("inside Photon");
        assertTrue(spells.refusal(project(moment("impact", "a") + "," + SPARKS)).orElseThrow().contains("inside Photon"), "a throw of Photon's is an answer too");
    }

    @Test
    void whatWouldBeLostIsAskedOfTheWholeFileWhateverItsMoments() {
        assertEquals(Optional.empty(), spells.unread(project(SPARKS)), "no moment, and yet all of it is read");
        photon.atKnown = new IllegalStateException("this Photon doesn't know mist");
        assertEquals("this Photon doesn't know mist", spells.unread(project(moment("impact", "a") + "," + SPARKS)).orElseThrow());
    }

    @Test
    void withoutPhotonAllIsRefusedAndNothingColoured() {
        final SpellEffects none = new SpellEffects(Optional::empty, (id, why) -> { });
        final CompoundTag p = project(moment("impact", "a") + "," + SPARKS);
        assertTrue(none.refusal(p).orElseThrow().contains("Photon"));
        assertTrue(none.unread(p).orElseThrow().contains("Photon"));
        assertEquals(0, none.colour(p, 0xFF0000, 0));
    }

    @Test
    void aColourIsPutInAsACastIsGivenIt() {
        final CompoundTag p = project(moment("impact", "a") + "," + SPARKS);
        assertEquals(1, spells.colour(p, 0xFF0000, 0));
        assertTrue(p.toString().contains("red:1.0f"), p.toString());
    }
}
