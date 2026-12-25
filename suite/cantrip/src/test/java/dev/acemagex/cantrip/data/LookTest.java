package dev.acemagex.cantrip.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.cantrip.TestEnv;
import dev.acemagex.cantrip.data.Look.Cue;
import dev.acemagex.cantrip.data.Look.Moment;
import dev.acemagex.cantrip.data.Look.Sound;
import dev.acemagex.cantrip.staff.PartsValue;
import dev.acemagex.cantrip.world.Shows;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** How a spell looks and sounds: whose word counts for each part of it, and what a file may say. */
class LookTest {

    private static final String SPELL = "{'format':1,'tags':[%s],'damage_types':[%s],'stats':{'range':20,'max_charges':9},'recharge':'cantrip_test:heavy',"
            + "'cast':{'piece':'cantrip:bolt','on_hit':[{'piece':'cantrip:damage','element':'cantrip:fire','amount':1}]},'look':%s}";
    private static final String FIRE = "{'format':1,'damage_type':'cantrip:fire','colour':'#E8743A','default_resistance':0,'look':%s}";
    private static final String ICE = "{'format':1,'damage_type':'cantrip:ice','colour':'#8FD3F0','default_resistance':0,'look':%s}";

    private static DataReader.Result read(final String... kindIdJson) {
        final var files = TestEnv.modFiles();
        TestEnv.put(files, "recharge", "cantrip_test:heavy", "{\"format\":1,\"rest\":\"all\"}");
        for (int i = 0; i < kindIdJson.length; i += 3) TestEnv.put(files, kindIdJson[i], kindIdJson[i + 1], kindIdJson[i + 2].replace('\'', '"'));
        return DataReader.read(files, TestEnv.env());
    }

    private static Definitions clean(final String... kindIdJson) {
        final DataReader.Result r = read(kindIdJson);
        assertEquals(List.of(), r.log());
        return r.definitions();
    }

    private static void refused(final String why, final String look) {
        final DataReader.Result r = read("spell", "cantrip_test:x", String.format(SPELL, "", "", look));
        assertEquals(1, r.log().size(), r.log().toString());
        assertTrue(r.log().get(0).contains(why), r.log().get(0));
    }

    private static ResourceLocation id(final String of) {
        return ResourceLocation.parse(of);
    }

    private static Look of(final Definitions d, final String spell) {
        return Look.of(d, Optional.of(id(spell)));
    }

    private static Cue cue(final String sound, final String effect) {
        return new Cue(Optional.ofNullable(sound).map(s -> new Sound(id(s), 1, 1)), Optional.ofNullable(effect).map(LookTest::id));
    }

    @Test
    void eachPartIsTheSpellsThenItsFirstElements() {
        final Definitions d = clean("element", "cantrip:fire", String.format(FIRE, "{'cast':{'sound':'a:fire','effect':'a:fire'},'travel':{'item':'minecraft:coal'},'hit':{'effect':'a:burn'}}"),
                "element", "cantrip:ice", String.format(ICE, "{'hit':{'sound':'a:ice','effect':'a:ice'}}"),
                "spell", "cantrip_test:x", String.format(SPELL, "'cantrip:fire','cantrip:ice'", "'cantrip:fire','cantrip:ice'", "{'cast':{'sound':'a:own'},'zone':{'effect':'a:own'},'pool':{'effect':'a:under'}}"));
        final Look l = of(d, "cantrip_test:x");
        assertEquals(cue("a:own", "a:fire"), l.cue(Moment.CAST), "its own sound beside its element's effect");
        assertEquals(cue(null, "a:burn"), l.cue(Moment.HIT), "the first element's, and nothing of the second's");
        assertEquals(cue(null, "a:own"), l.cue(Moment.ZONE));
        assertEquals(cue(null, "a:under"), l.cue(Moment.POOL), "a pool's is its own, and not the zone's");
        assertEquals(Cue.NONE, l.cue(Moment.TRAVEL), "an item is no effect");
        assertEquals(Optional.of(id("minecraft:coal")), l.item());
        assertEquals(l, PartsValue.of(d).look(id("cantrip_test:x")), "what a client is told");
    }

    @Test
    void aSpellOfNoElementAndADeedOfNoSpellHaveNoneOfAnElements() {
        final Definitions d = clean("element", "cantrip:fire", String.format(FIRE, "{'cast':{'sound':'a:fire'}}"),
                "spell", "cantrip_test:x", String.format(SPELL, "", "", "{'hit':{'sound':'a:own'}}"));
        assertEquals(Map.of(Moment.HIT, cue("a:own", null)), of(d, "cantrip_test:x").cues());
        assertEquals(Look.NONE, Look.of(d, Optional.empty()));
        assertEquals(Look.NONE, of(d, "cantrip_test:gone"));
        assertEquals(Look.NONE, PartsValue.of(d).look(id("cantrip_test:gone")));
    }

    @Test
    void noneIsAWordOfItsOwnAndNotAGap() {
        final Definitions d = clean("element", "cantrip:fire", String.format(FIRE, "{'cast':{'sound':'a:fire','effect':'a:fire'}}"),
                "spell", "cantrip_test:x", String.format(SPELL, "'cantrip:fire'", "'cantrip:fire'", "{'cast':{'sound':'cantrip:none','effect':'cantrip:none'},'travel':{'item':'cantrip:none'}}"));
        final Cue cast = of(d, "cantrip_test:x").cue(Moment.CAST);
        assertTrue(cast.sound().isPresent() && cast.effect().isPresent(), "said, so that nothing usual takes its place");
        assertEquals(Optional.empty(), cast.heard());
        assertEquals(Optional.empty(), cast.seen());
        assertEquals(Optional.of(Look.NOTHING), of(d, "cantrip_test:x").item());
        assertEquals(cue("a:b", "a:c").sound(), cue("a:b", "a:c").heard());
        assertEquals(Optional.of(id("a:c")), cue("a:b", "a:c").seen());
    }

    @Test
    void oneEffectStandsForEachMomentThatNamesNone() {
        final String fire = String.format(FIRE, "{'cast':{'sound':'a:fire','effect':'a:fire'},'hit':{'effect':'a:burn'},'break':{'effect':'a:broken'}}");
        final Definitions d = clean("element", "cantrip:fire", fire,
                "spell", "cantrip_test:x", String.format(SPELL, "'cantrip:fire'", "'cantrip:fire'", "{'effect':'a:whole','hit':{'effect':'a:own'},'travel':{'item':'minecraft:coal'}}"),
                "spell", "cantrip_test:y", String.format(SPELL, "'cantrip:fire'", "'cantrip:fire'", "{'effect':'cantrip:none'}"));
        final Look l = of(d, "cantrip_test:x");
        assertEquals(cue("a:fire", "a:whole/release"), l.cue(Moment.CAST), "its element's sound still, and nothing else of it");
        assertEquals(cue(null, "a:whole/flight"), l.cue(Moment.TRAVEL), "also of a moment that names something else");
        assertEquals(cue(null, "a:own"), l.cue(Moment.HIT), "a moment's own goes before it");
        assertEquals(cue(null, "a:whole/linger"), l.cue(Moment.ZONE));
        assertEquals(cue(null, "a:whole/linger"), l.cue(Moment.POOL));
        assertEquals(cue(null, "a:whole/charge"), l.cue(Moment.CHARGE));
        assertEquals(cue(null, "a:broken"), l.cue(Moment.BREAK), "no part of the cast: its element's");
        assertEquals(cue("a:fire", "cantrip:none"), of(d, "cantrip_test:y").cue(Moment.CAST), "none at all");
        assertEquals(cue(null, "a:all/impact"), of(clean("element", "cantrip:fire", String.format(FIRE, "{'effect':'a:all'}"),
                "spell", "cantrip_test:x", String.format(SPELL, "'cantrip:fire'", "'cantrip:fire'", "{'cast':{'sound':'a:own'}}")), "cantrip_test:x").cue(Moment.HIT), "an element's");
    }

    @Test
    void aStreamIsNotWoundUp() {
        final String held = SPELL.replace("'range':20", "'range':20,'cast_time':40,'pulse':10").replace("'cast':", "'channel':'%s','cast':");
        assertEquals(cue("a:b", null), of(clean("spell", "cantrip_test:x", String.format(held, "", "", "windup", "{'charge':{'sound':'a:b'}}")), "cantrip_test:x").cue(Moment.CHARGE));
        clean("spell", "cantrip_test:x", String.format(held, "", "", "stream", "{'effect':'a:whole'}"));
        final DataReader.Result r = read("spell", "cantrip_test:x", String.format(held, "", "", "stream", "{'charge':{'sound':'a:b'}}"));
        assertEquals(1, r.log().size(), r.log().toString());
        assertTrue(r.log().get(0).contains("\"look.charge\" shows a spell being wound up, and a stream is not"), r.log().get(0));
    }

    @Test
    void aWoodMayHaveAColour() {
        final Definitions d = TestEnv.slice().definitions();
        assertEquals(Optional.of(0xC98A4B), d.woods().get(id("cantrip_test:w1")).colour());
        assertEquals(Optional.empty(), d.woods().get(id("cantrip_test:w2")).colour());
        assertEquals(0xFFC98A4B, Shows.Hues.of(0x112233, Optional.of(0xC98A4B)).wood());
        assertEquals(0xFF000000, Shows.Hues.of(0x112233, Optional.of(0)).wood(), "black is a colour");
        assertEquals(0, Shows.Hues.of(0x112233, Optional.empty()).wood());
    }

    @Test
    void aBreakIsShownByTheElementThatBrokeIt() {
        final Definitions d = clean("element", "cantrip:fire", String.format(FIRE, "{'break':{'sound':'a:fire','effect':'a:fire'}}"),
                "element", "cantrip:ice", String.format(ICE, "{'break':{'effect':'a:ice'}}"),
                "spell", "cantrip_test:x", String.format(SPELL, "'cantrip:fire','cantrip:ice'", "'cantrip:fire','cantrip:ice'", "{'break':{'sound':'a:own'}}"));
        assertEquals(cue("a:own", "a:ice"), Look.ofBreak(d, Optional.of(id("cantrip_test:x")), id("cantrip:ice")));
        assertEquals(cue("a:fire", "a:fire"), Look.ofBreak(d, Optional.empty(), id("cantrip:fire")), "a weapon's");
        assertEquals(Cue.NONE, Look.ofBreak(d, Optional.empty(), id("cantrip:holy")));
    }

    @Test
    void aSoundMayBeGivenItsVolumeAndPitch() {
        final Definitions d = clean("spell", "cantrip_test:x", String.format(SPELL, "", "", "{'hit':{'sound':{'id':'a:b','volume':0.5,'pitch':1.5}},'cast':{'sound':{'id':'a:c'}}}"));
        assertEquals(Optional.of(new Sound(id("a:b"), 0.5F, 1.5F)), of(d, "cantrip_test:x").cue(Moment.HIT).sound());
        assertEquals(Optional.of(new Sound(id("a:c"), 1, 1)), of(d, "cantrip_test:x").cue(Moment.CAST).sound());
    }

    @Test
    void whatALookMayNotSay() {
        refused("unknown key \"land\": a look holds effect, cast, travel, hit, zone, break, charge, pool", "{'land':{'sound':'a:b'}}");
        refused("unknown key \"item\": \"look.hit\" holds sound, effect", "{'hit':{'item':'minecraft:coal'}}");
        refused("\"look.cast\" says nothing: leave it out", "{'cast':{}}");
        refused("no item other:thing", "{'travel':{'item':'other:thing'}}");
        refused("\"look.cast.sound.volume\" is 0.0 to 4.0, not 5.0", "{'cast':{'sound':{'id':'a:b','volume':5}}}");
        refused("\"look.cast.sound.pitch\" is 0.5 to 2.0, not 0.1", "{'cast':{'sound':{'id':'a:b','pitch':0.1}}}");
        refused("no \"id\"", "{'cast':{'sound':{'volume':1}}}");
        refused("\"look\" must be an object", "'red'");
    }

    @Test
    void itComesThroughTheWire() {
        final Look l = new Look(Map.of(Moment.CAST, new Cue(Optional.of(new Sound(id("a:b"), 0.5F, 2)), Optional.empty()), Moment.CHARGE, cue("a:f", "a:g"), Moment.BREAK, cue("a:c", "a:d")), Optional.of(id("a:e")));
        final ByteBuf b = Unpooled.buffer();
        Look.CODEC.encode(b, l);
        Look.CODEC.encode(b, Look.NONE);
        assertEquals(l, Look.CODEC.decode(b));
        assertEquals(Look.NONE, Look.CODEC.decode(b));
        assertEquals(0, b.readableBytes());
    }
}
