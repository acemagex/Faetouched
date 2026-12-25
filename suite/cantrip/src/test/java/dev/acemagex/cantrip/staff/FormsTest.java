package dev.acemagex.cantrip.staff;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import dev.acemagex.cantrip.data.Defs;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** The forms that hold no item stack, so need no game (those that do are server rows: {@code StaffRows}). */
class FormsTest {

    private record Toy(int known, CompoundTag rest) {
        static final Codec<Toy> CODEC = new KeepUnknown<Toy>(RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.INT.optionalFieldOf("known", 0).forGetter(Toy::known)).apply(i, n -> new Toy(n, new CompoundTag()))), Toy::rest, (t, rest) -> new Toy(t.known(), rest)).codec();
    }

    private static JsonElement json(final String s) {
        return JsonParser.parseString(s.replace('\'', '"'));
    }

    @Test
    void aFieldThisVersionDoesNotKnowIsWrittenBackAsItWas() {
        final JsonElement in = json("{'known':3,'later':{'a':[1,2],'b':'x'},'more':'y'}");
        final Toy t = Toy.CODEC.parse(JsonOps.INSTANCE, in).getOrThrow();
        assertEquals(3, t.known());
        assertEquals(Set.of("later", "more"), t.rest().getAllKeys());
        assertEquals(in, Toy.CODEC.encodeStart(JsonOps.INSTANCE, t).getOrThrow());
        assertTrue(Toy.CODEC.parse(JsonOps.INSTANCE, json("{'known':3}")).getOrThrow().rest().isEmpty());
    }

    @Test
    void aCasterIsReadAsWrittenAndAnEmptyFormIsANewCaster() {
        final CasterData c = new CasterData(Set.of(ResourceLocation.parse("a:b"), ResourceLocation.parse("a:a")), Optional.of(new UUID(1, 2)), 3, 40, 50);
        assertEquals(c, CasterData.CODEC.parse(JsonOps.INSTANCE, CasterData.CODEC.encodeStart(JsonOps.INSTANCE, c).getOrThrow()).getOrThrow());
        assertEquals(CasterData.EMPTY, CasterData.CODEC.parse(JsonOps.INSTANCE, json("{}")).getOrThrow());
        assertFalse(CasterData.CODEC.parse(JsonOps.INSTANCE, json("{'selected':4}")).isSuccess());
    }

    @Test
    void theSelectionGoesRoundBothWays() {
        assertEquals(0, CasterData.EMPTY.withSelected(4).selected());
        assertEquals(3, CasterData.EMPTY.withSelected(-1).selected());
    }

    @Test
    void aCutGemOfALaterFormatStillNamesItsSpell() {
        final CutGem g = CutGem.CODEC.parse(JsonOps.INSTANCE, json("{'format':2,'spell':'a:s'}")).getOrThrow();
        assertEquals(ResourceLocation.parse("a:s"), g.spell());
        assertEquals(2, g.format());
        final JsonElement later = json("{'format':2,'spell':'a:s','flaw':'cloudy'}");
        assertEquals(later, CutGem.CODEC.encodeStart(JsonOps.INSTANCE, CutGem.CODEC.parse(JsonOps.INSTANCE, later).getOrThrow()).getOrThrow());
        assertEquals(json("{'format':1,'spell':'a:s'}"), CutGem.CODEC.encodeStart(JsonOps.INSTANCE, CutGem.of(ResourceLocation.parse("a:s"))).getOrThrow());
        assertEquals(CutGem.of(ResourceLocation.parse("a:s")), CutGem.CODEC.parse(JsonOps.INSTANCE, json("{'spell':'a:s'}")).getOrThrow());
    }

    @Test
    void theClientsPartsComeThroughTheWireAndSayWhatHasADesign() {
        final ResourceLocation s1 = ResourceLocation.parse("a:s1");
        final ResourceLocation j1 = ResourceLocation.parse("a:j1");
        final PartsValue v = new PartsValue(new TreeMap<>(Map.of(s1, new PartsValue.Spell(0x4A7FD6, Optional.of(j1), 2, dev.acemagex.cantrip.data.Look.NONE))),
                new TreeMap<>(Map.of(j1, new PartsValue.Gem(new Defs.Things(List.of(), Optional.of(ResourceLocation.parse("a:raw"))), ResourceLocation.parse("a:cut"), 5))),
                new TreeSet<>(Set.of(ResourceLocation.parse("a:l1"))), Set.of("a:s1|a:l1"));
        final ByteBuf b = Unpooled.buffer();
        PartsValue.STREAM_CODEC.encode(b, v);
        final PartsValue back = PartsValue.STREAM_CODEC.decode(b);
        assertEquals(v, back);
        assertTrue(back.designed(s1, ResourceLocation.parse("a:l1")));
        assertFalse(back.designed(s1, ResourceLocation.parse("a:l2")));
        assertEquals(0x4A7FD6, back.colour(s1));
        assertEquals(0xFFFFFF, back.colour(ResourceLocation.parse("a:s2")));
        assertEquals(List.of(s1), back.cuts(j1));
    }

    @Test
    void whatPairsAndCuriosSayComesThroughTheWire() {
        final var defs = dev.acemagex.cantrip.data.DataReader.read(dev.acemagex.cantrip.TestEnv.sliceFiles(), dev.acemagex.cantrip.TestEnv.env()).definitions();
        final ByteBuf b = Unpooled.buffer();
        PairWords.STREAM_CODEC.encode(b, PairWords.of(defs));
        assertEquals(PairWords.of(defs), PairWords.STREAM_CODEC.decode(b));
        CurioParts.STREAM_CODEC.encode(b, CurioParts.of(defs));
        assertEquals(CurioParts.of(defs), CurioParts.STREAM_CODEC.decode(b));
        final MadeParts made = MadeParts.of(defs);
        assertEquals(List.of(defs.spells().size(), defs.frames().size(), defs.woods().size(), defs.enchantments().size()),
                List.of(made.cuts().size(), made.frames().size(), made.woods().size(), made.enchantments().size()));
        MadeParts.STREAM_CODEC.encode(b, made);
        assertEquals(made, MadeParts.STREAM_CODEC.decode(b));
        assertEquals(0, b.readableBytes());
    }

    @Test
    void aPairsWordsAreItsFiles() {
        final var defs = dev.acemagex.cantrip.data.DataReader.read(dev.acemagex.cantrip.TestEnv.sliceFiles(), dev.acemagex.cantrip.TestEnv.env()).definitions();
        final PairWords w = PairWords.of(defs);
        final PairWords.Pair split = pair(w, "s1", "l1");
        assertEquals(List.of("damage -2.0", "num_projectiles 2.0"), split.changes().stream().map(c -> c.stat().getPath() + " " + c.flat()).toList());
        assertEquals(List.of(new PairWords.Setting("spread", "8")), split.settings());
        assertFalse(split.triggers());
        final PairWords.Pair longer = pair(w, "s3", "l6");
        assertEquals(List.of(new PairWords.Setting("extra_duration", "60")), longer.settings(), "all this one does: it must say so");
        assertEquals(List.of(), longer.changes());
        assertEquals(List.of(), pair(w, "s3", "l2").tags(), "a tag that is a damage type is said once");
        assertEquals(List.of(ResourceLocation.parse("cantrip:lightning")), pair(w, "s3", "l2").elements());
        assertEquals(List.of(ResourceLocation.parse("cantrip_test:burning")), pair(w, "s1", "l5").statuses());
        assertEquals(List.of(), pair(w, "s1", "l5").pieces(), "a status is named by its own name, not by its piece's");
        assertTrue(pair(w, "s2", "l3").triggers());
        assertTrue(w.of(ResourceLocation.parse("cantrip_test:s2"), ResourceLocation.parse("cantrip_test:l1")).isEmpty());
    }

    private static PairWords.Pair pair(final PairWords w, final String spell, final String glyph) {
        return w.of(ResourceLocation.parse("cantrip_test:" + spell), ResourceLocation.parse("cantrip_test:" + glyph)).orElseThrow();
    }

    @Test
    void thePartsAreTakenFromTheFiles() {
        final var defs = dev.acemagex.cantrip.data.DataReader.read(dev.acemagex.cantrip.TestEnv.sliceFiles(), dev.acemagex.cantrip.TestEnv.env()).definitions();
        final PartsValue v = PartsValue.of(defs);
        assertEquals(defs.spells().size(), v.spells().size());
        assertEquals(defs.pairs().size(), v.pairs().size());
        assertEquals(0xE8743A, v.colour(ResourceLocation.parse("cantrip_test:s1")), "its gem type's");
    }
}
