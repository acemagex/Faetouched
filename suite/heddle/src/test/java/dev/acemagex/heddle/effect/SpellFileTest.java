package dev.acemagex.heddle.effect;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;

/** A spell file taken apart into its moments, its colours put in, and what it may not hold. No Photon is here: the shape alone. */
class SpellFileTest {

    private static final String TOP = "00000000-0000-0000-0000-000000000000";

    private final ListTag objects = new ListTag();
    private final ListTag tracks = new ListTag();

    private static String id(final String name) {
        return UUID.nameUUIDFromBytes(name.getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString();
    }

    private static CompoundTag snbt(final String text) {
        return SpellFile.parse(text).getOrThrow();
    }

    /** An object as Photon saves one; {@code more} goes into its data. */
    private CompoundTag object(final String type, final String name, final String parent, final String more) {
        final CompoundTag data = snbt("{" + more + "}");
        data.putString("name", name);
        final CompoundTag place = new CompoundTag();
        place.putString("id", id(name));
        place.putString("_parentId", parent.isEmpty() ? TOP : id(parent));
        data.put("transform", place);
        final CompoundTag o = new CompoundTag();
        o.putString("type", type);
        o.put("data", data);
        objects.add(o);
        return o;
    }

    private void moment(final String word) {
        object("spell_moment", word, "", "moment: \"" + word + "\", most: 60");
    }

    private void emitter(final String name, final String parent, final String config) {
        object("particle_emitter", name, parent, "config: {" + config + "}");
    }

    private void track(final String type, final String target, final String data) {
        tracks.add(track(type, target, snbt("{" + data + "}")));
    }

    private static CompoundTag track(final String type, final String target, final CompoundTag data) {
        if (!target.isEmpty()) data.putUUID("target", UUID.fromString(id(target)));
        final CompoundTag t = new CompoundTag();
        t.putString("type", type);
        t.put("data", data);
        return t;
    }

    private CompoundTag effect() {
        final CompoundTag data = new CompoundTag();
        data.put("fxObjects", objects);
        if (!tracks.isEmpty()) {
            final CompoundTag timeline = new CompoundTag();
            timeline.put("tracks", tracks);
            data.put("timeline", timeline);
        }
        final CompoundTag fx = new CompoundTag();
        fx.put("fxData", data);
        return fx;
    }

    private SpellFile read() {
        return SpellFile.read(effect()).getOrThrow();
    }

    private void refused(final String... words) {
        final String why = SpellFile.read(effect()).error().orElseThrow(() -> new AssertionError("it was read")).message();
        for (final String w : words) assertTrue(why.contains(w), why + " does not say " + w);
    }

    private static List<String> names(final CompoundTag fx) {
        return fx.getCompound("fxData").getList("fxObjects", Tag.TAG_COMPOUND).stream().map(t -> ((CompoundTag) t).getCompound("data").getString("name")).collect(Collectors.toList());
    }

    private static ListTag tracks(final CompoundTag fx) {
        return fx.getCompound("fxData").getCompound("timeline").getList("tracks", Tag.TAG_COMPOUND);
    }

    @Test
    void eachMomentHoldsWhatLiesUnderItAtAnyDepth() {
        moment("release");
        moment("impact");
        emitter("flash", "release", "");
        emitter("sparks", "impact", "");
        emitter("embers", "sparks", "");
        final SpellFile f = read();
        assertEquals(java.util.Set.of(EffectMoment.RELEASE, EffectMoment.IMPACT), f.parts().keySet());
        assertEquals(List.of("release", "flash"), names(f.parts().get(EffectMoment.RELEASE).fx()));
        assertEquals(List.of("impact", "sparks", "embers"), names(f.parts().get(EffectMoment.IMPACT).fx()));
    }

    @Test
    void aPlainObjectStandsForTheMomentWithItsPlace() {
        object("spell_moment", "impact", "", "moment: \"impact\", most: 60, length: 12").getCompound("data").getCompound("transform").put("localScale", scale());
        emitter("sparks", "impact", "");
        final SpellFile.Part p = read().parts().get(EffectMoment.IMPACT);
        final CompoundTag stand = p.fx().getCompound("fxData").getList("fxObjects", Tag.TAG_COMPOUND).getCompound(0);
        assertEquals("empty", stand.getString("type"));
        assertEquals(id("impact"), stand.getCompound("data").getCompound("transform").getString("id"));
        assertEquals(scale(), stand.getCompound("data").getCompound("transform").get("localScale"));
        assertFalse(p.fx().toString().contains("moment"), "nothing of ours is handed to Photon");
        assertEquals(60, p.most());
        assertEquals(12, p.length());
    }

    private static ListTag scale() {
        final ListTag out = new ListTag();
        for (int i = 0; i < 3; i++) out.add(FloatTag.valueOf(2));
        return out;
    }

    @Test
    void aMomentWithNoNumberHasTheUsualCapAndASwitchedOffOneIsNotThere() {
        object("spell_moment", "impact", "", "moment: \"impact\"");
        emitter("sparks", "impact", "");
        object("spell_moment", "fade", "", "moment: \"fade\", _additional: {enabled: 0b}");
        emitter("embers", "fade", "");
        final SpellFile f = read();
        assertEquals(SpellFile.MOST, f.parts().get(EffectMoment.IMPACT).most());
        assertEquals(java.util.Set.of(EffectMoment.IMPACT), f.parts().keySet());
        assertFalse(f.fadesAfter(EffectMoment.IMPACT));
        objects.clear();
        object("spell_moment", "fade", "", "moment: \"fade\", _additional: {enabled: 0b}");
        refused("switched off");
    }

    @Test
    void theFadeFollowsTheLingerOrElseTheImpact() {
        moment("fade");
        moment("impact");
        moment("linger");
        emitter("embers", "fade", "");
        emitter("sparks", "impact", "");
        assertTrue(read().fadesAfter(EffectMoment.IMPACT), "a linger with nothing in it holds no fade back");
        emitter("glow", "linger", "");
        final SpellFile f = read();
        assertFalse(f.fadesAfter(EffectMoment.IMPACT));
        assertTrue(f.fadesAfter(EffectMoment.LINGER));
    }

    @Test
    void aMomentWithNothingInItIsAsIfItWereNotThere() {
        for (final EffectMoment m : EffectMoment.values()) moment(m.word());
        refused("nothing in it plays yet");
        emitter("sparks", "impact", "");
        assertEquals(java.util.Set.of(EffectMoment.IMPACT), read().parts().keySet());
    }

    @Test
    void aMomentThatHoldsOnlyWhatIsSwitchedOffIsNotThereEither() {
        moment("impact");
        emitter("sparks", "impact", "");
        moment("linger");
        object("empty", "group", "linger", "_additional: {enabled: 0b}");
        emitter("glow", "group", "");
        moment("fade");
        emitter("embers", "fade", "");
        assertEquals(java.util.Set.of(EffectMoment.IMPACT, EffectMoment.FADE), read().parts().keySet());
        assertTrue(read().fadesAfter(EffectMoment.IMPACT));
        object("empty", "other", "linger", "");
        assertTrue(read().fadesAfter(EffectMoment.IMPACT), "a plain empty object shows nothing");
        emitter("haze", "other", "");
        assertTrue(read().fadesAfter(EffectMoment.LINGER));
    }

    @Test
    void whatCannotPlayIsRefusedByName() {
        refused("no objects");
        emitter("sparks", "", "");
        refused("no Spell moment");
        moment("impact");
        refused("\"sparks\"", "under no Spell moment");
    }

    @Test
    void momentsLieAtTheTopAndOnce() {
        moment("impact");
        object("spell_moment", "second", "", "moment: \"impact\"");
        refused("two Spell moments", "impact");
        objects.clear();
        moment("impact");
        object("spell_moment", "inner", "impact", "moment: \"fade\"");
        refused("\"inner\"", "lies under", "\"impact\"");
        objects.clear();
        object("spell_moment", "boom", "", "moment: \"boom\"");
        refused("\"boom\"", "no moment");
    }

    @Test
    void anotherEffectInsideIsRefused() {
        moment("impact");
        object("fx_instance", "smoke", "impact", "");
        refused("\"smoke\"", "another effect");
        objects.clear();
        moment("impact");
        emitter("sparks", "impact", "subEmitters: {_enable: 1b, emitters: {payload: [{targetType: \"Resource\", fxLocation: \"x:smoke\", hierarchyTarget: \"\"}], uid: 1}}");
        refused("\"sparks\"", "x:smoke");
        objects.clear();
        moment("impact");
        emitter("sparks", "impact", "subEmitters: {_enable: 0b, emitters: {payload: [{targetType: \"Resource\", fxLocation: \"x:smoke\", hierarchyTarget: \"\"}], uid: 1}}");
        read();   // switched off, it plays nothing
    }

    @Test
    void aPointerIntoAnotherMomentIsRefusedAndOneWithinIsNot() {
        moment("impact");
        moment("fade");
        emitter("embers", "impact", "");
        final String to = "subEmitters: {_enable: 1b, emitters: {payload: [{targetType: \"Hierarchy\", hierarchyTarget: \"%s\"}], uid: 1}}";
        emitter("sparks", "impact", to.formatted(id("embers")));
        read();
        emitter("smoke", "fade", to.formatted(id("embers")));
        refused("\"smoke\"", "fade", "impact");
    }

    @Test
    void aPointerThatNothingUsesIsNoFault() {
        moment("impact");
        moment("fade");
        emitter("sparks", "impact", "");
        // both stay in the file when another setting leaves them without a use
        emitter("smoke", "fade", "simulationSpace: \"Local\", customSpace: \"" + id("sparks") + "\", subEmitters: {_enable: 1b, emitters: {payload: [{targetType: \"Resource\", fxLocation: \"\", hierarchyTarget: \""
                + id("sparks") + "\"}], uid: 1}}");
        read();
        emitter("drift", "fade", "velocityOverLifetime: {_enable: 1b, space: \"World\", customSpace: \"" + id("sparks") + "\"}, physics: {gravitySpace: \"World\", gravityCustomSpace: \"" + id("sparks") + "\"}");
        read();
        emitter("mist", "fade", "simulationSpace: \"Custom\", customSpace: \"" + id("sparks") + "\"");
        refused("\"mist\"");
    }

    @Test
    void aSpaceOfItsOwnInAnotherMomentIsRefusedWhateverItsSettingIsCalled() {
        moment("impact");
        moment("fade");
        emitter("sparks", "impact", "");
        emitter("drift", "fade", "velocityOverLifetime: {_enable: 1b, space: \"Custom\", customSpace: \"" + id("sparks") + "\"}");
        refused("\"drift\"", "fade", "impact");
    }

    @Test
    void sectionsAreRefused() {
        moment("impact");
        final CompoundTag fx = effect();
        fx.getCompound("fxData").put("timeline", snbt("{tracks: [], sections: [{name: \"loop\", start: 0.0d}]}"));
        assertTrue(SpellFile.read(fx).error().orElseThrow().message().contains("sections"));
    }

    @Test
    void aTrackGoesWithTheObjectItMoves() {
        moment("release");
        moment("impact");
        emitter("flash", "release", "");
        emitter("sparks", "impact", "");
        track("activator", "flash", "name: \"a\"");
        track("animation", "sparks", "name: \"b\"");
        track("animation", "impact", "name: \"the moment itself\"");
        track("animation", "sparks", "name: \"muted\", mute: 1b");
        track("speed", "", "name: \"moves nothing\"");
        final SpellFile f = read();
        assertEquals(1, tracks(f.parts().get(EffectMoment.RELEASE).fx()).size());
        assertEquals(List.of("b", "the moment itself"), tracks(f.parts().get(EffectMoment.IMPACT).fx()).stream().map(t -> ((CompoundTag) t).getCompound("data").getString("name")).toList());
    }

    @Test
    void aControlTrackIsSharedOutByItsClips() {
        moment("release");
        moment("impact");
        emitter("flash", "release", "");
        emitter("sparks", "impact", "");
        final ListTag clips = new ListTag();
        for (final String of : List.of("flash", "sparks", "sparks")) {
            final CompoundTag c = snbt("{start: 0.0d, duration: 5.0d}");
            c.putUUID("clipTarget", UUID.fromString(id(of)));
            clips.add(c);
        }
        final CompoundTag data = new CompoundTag();
        data.put("clips", clips);
        tracks.add(track("control", "", data));
        final SpellFile f = read();
        assertEquals(1, clips(f, EffectMoment.RELEASE));
        assertEquals(2, clips(f, EffectMoment.IMPACT));
    }

    private static int clips(final SpellFile f, final EffectMoment m) {
        return tracks(f.parts().get(m).fx()).getCompound(0).getCompound("data").getList("clips", Tag.TAG_COMPOUND).size();
    }

    @Test
    void aSoundGoesByTheGroupItLiesIn() {
        moment("release");
        moment("impact");
        final String sound = "{type: \"audio\", data: {name: \"boom\", clips: [{start: 0.0d, duration: 5.0d, sound: \"x:boom\"}]}}";
        track("group", "", "name: \"Impact\", children: [{type: \"group\", data: {name: \"sounds\", children: [" + sound + "]}}]");
        final SpellFile f = read();
        assertEquals(java.util.Set.of(EffectMoment.IMPACT), f.parts().keySet(), "a sound alone is something, and the release has nothing");
        assertTrue(tracks(f.parts().get(EffectMoment.IMPACT).fx()).toString().contains("x:boom"));
        tracks.add(snbt(sound));
        refused("audio", "\"boom\"", "group");
        tracks.clear();
        track("group", "", "name: \"Linger\", children: [" + sound + "]");
        refused("audio", "\"boom\"", "linger", "no Spell moment");
    }

    @Test
    void aTrackThatMovesTheWholeProjectIsRefusedAndOneOfAnObjectThatIsGoneGoesByItsGroup() {
        moment("impact");
        final CompoundTag whole = snbt("{name: \"spin\"}");
        whole.putUUID("target", UUID.fromString(TOP));
        tracks.add(track("animation", "", whole));
        refused("animation", "\"spin\"", "whole project");
        tracks.clear();
        final CompoundTag sound = snbt("{name: \"boom\", clips: [{start: 0.0d, duration: 5.0d, sound: \"x:boom\"}]}");
        sound.putUUID("target", UUID.fromString(id("gone")));
        tracks.add(track("audio", "", sound.copy()));
        refused("audio", "\"boom\"", "group");
        tracks.clear();
        final CompoundTag group = snbt("{name: \"impact\"}");
        final ListTag children = new ListTag();
        children.add(track("audio", "", sound.copy()));
        group.put("children", children);
        tracks.add(track("group", "", group));
        assertTrue(tracks(read().parts().get(EffectMoment.IMPACT).fx()).toString().contains("x:boom"));
    }

    @Test
    void aColourOfTheCastBecomesAGradient() {
        moment("impact");
        emitter("sparks", "impact", "colorOverLifetime: {_enable: 1b, color: {type: \"spell_colour\", data: {of: \"gem\", white: 0.5f, fade: 0.0f, glow: 2.0f}}},"
                + " two: [{type: \"spell_colour\", data: {of: \"wood\", white: 0.0f, fade: 1.0f, glow: 1.0f}}]");
        final CompoundTag fx = read().parts().get(EffectMoment.IMPACT).fx();
        final java.util.List<SpellColour.End> seen = new java.util.ArrayList<>();
        final int n = SpellColour.bind(fx, 0xFFFF0000, 0xFF0000FF, (a, b) -> {
            seen.add(a);
            seen.add(b);
            return new CompoundTag();
        });
        assertEquals(2, n);
        assertTrue(seen.contains(new SpellColour.End(2, 1, 1, 1)), "half towards white, and twice as bright: " + seen);
        assertTrue(seen.contains(new SpellColour.End(2, 0, 0, 0)), "the plain colour at the end, faded out: " + seen);
        assertTrue(seen.contains(new SpellColour.End(0, 0, 1, 1)), "the wood's: " + seen);
        assertFalse(fx.toString().contains("spell_"), "nothing of ours is left");
    }

    @Test
    void aCastWithoutAColourIsWhiteAndAWoodWithoutOneIsTheGems() {
        final java.util.List<SpellColour.End> seen = new java.util.ArrayList<>();
        final CompoundTag both = snbt("{a: {type: \"spell_colour\", data: {of: \"wood\"}}}");
        SpellColour.bind(both.copy(), 0xFF00FF00, 0, (a, b) -> {
            seen.add(a);
            return new CompoundTag();
        });
        SpellColour.bind(both.copy(), 0, 0, (a, b) -> {
            seen.add(a);
            return new CompoundTag();
        });
        assertEquals(List.of(new SpellColour.End(0, 1, 0, 1), new SpellColour.End(1, 1, 1, 1)), seen);
    }

    @Test
    void aColourOfNothingWeKnowIsRefused() {
        moment("impact");
        emitter("sparks", "impact", "color: {type: \"spell_colour\", data: {of: \"metal\"}}");
        refused("\"sparks\"", "metal");
    }

    @Test
    void textThatIsNoProjectSaysSo() {
        assertTrue(SpellFile.parse("{ data: ").error().isPresent());
        assertTrue(SpellFile.parse((char) 0xFEFF + "{}").result().isPresent());
    }

    @Test
    void alongALineOnlyThePlacesOfSpritesAreStretched() {
        moment("flight");
        emitter("tail", "flight", "scalingMode: \"Hierarchy\"");
        emitter("sparks", "flight", "scalingMode: \"Local\"");
        final SpellFile.Part p = read().parts().get(EffectMoment.FLIGHT);
        assertEquals(List.of("Shape", "Local"), modes(p.line()), "one that takes no size from above it is left as it is");
        assertEquals(List.of("Hierarchy", "Local"), modes(p.fx()));
    }

    @Test
    void aMomentsMostIsSharedOutAndNothingOfItLost() {
        assertArrayEquals(new int[] {100, 100}, SpellFile.shares(200, new int[] {2000, 2000}));
        assertArrayEquals(new int[] {170, 30}, SpellFile.shares(200, new int[] {2000, 30}), "what one leaves goes to the other");
        assertArrayEquals(new int[] {10, 20}, SpellFile.shares(200, new int[] {10, 20}), "none gets more than its own");
        assertArrayEquals(new int[] {33, 33, 34}, SpellFile.shares(100, new int[] {500, 500, 500}));
        assertArrayEquals(new int[] {0, 0}, SpellFile.shares(0, new int[] {5, 5}));
        assertArrayEquals(new int[0], SpellFile.shares(200, new int[0]));
    }

    @Test
    void aMomentsMostIsWrittenIntoItsEmitters() {
        moment("impact");
        emitter("sparks", "impact", "maxParticles: 2000");
        emitter("ring", "impact", "maxParticles: 10");
        final SpellFile.Part p = read().parts().get(EffectMoment.IMPACT);
        assertEquals(60, p.most());
        assertEquals(List.of(50, 10), p.fx().getCompound("fxData").getList("fxObjects", Tag.TAG_COMPOUND).stream()
                .map(t -> ((CompoundTag) t).getCompound("data").getCompound("config")).filter(c -> c.contains("maxParticles")).map(c -> c.getInt("maxParticles")).toList());
    }

    private static List<String> modes(final CompoundTag fx) {
        return fx.getCompound("fxData").getList("fxObjects", Tag.TAG_COMPOUND).stream()
                .map(t -> ((CompoundTag) t).getCompound("data").getCompound("config").getString("scalingMode")).filter(s -> !s.isEmpty()).toList();
    }

    @Test
    void unpackingGivesANewCopyEachTime() {
        moment("impact");
        emitter("sparks", "impact", "");
        final SpellFile.Part p = read().parts().get(EffectMoment.IMPACT);
        p.fx().getCompound("fxData").remove("fxObjects");
        assertEquals(List.of("impact", "sparks"), names(p.fx()));
    }
}
