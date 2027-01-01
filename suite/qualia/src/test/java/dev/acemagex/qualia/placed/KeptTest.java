package dev.acemagex.qualia.placed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.Codec;
import dev.acemagex.qualia.value.QualiaValues;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** A chunk's list of its placed blocks' values: the places, what is shared, and the saved form. A block is its ID here. */
class KeptTest {

    private static final ResourceLocation WOOL = ResourceLocation.parse("minecraft:white_wool");
    private static final ResourceLocation SLAB = ResourceLocation.parse("minecraft:oak_slab");
    private static final ResourceLocation GONE = ResourceLocation.parse("lostmod:block");
    private static final Codec<Kept<ResourceLocation>> CODEC = Kept.codec(id -> id.equals(GONE) ? Optional.empty() : Optional.of(id), id -> id);

    private static QualiaValues pure(final int value) {
        return QualiaValues.of(Map.of(ResourceLocation.parse("mypack:purity"), value));
    }

    private static Kept.Entry<ResourceLocation> wool(final int value) {
        return new Kept.Entry<>(WOOL, List.of(pure(value)));
    }

    @Test
    void aPlaceIsOneNumberFromTheLowestToTheHighestBlock() {
        for (final int y : new int[] {-2032, -64, -1, 0, 319, 2031}) {
            final int at = Kept.at(-1, y, 4097);
            assertTrue(at >= 0, "the save sorts them as they are");
            assertEquals(List.of(15, y, 1), List.of(Kept.x(at), Kept.y(at), Kept.z(at)));
        }
    }

    @Test
    void equalGradesAreOneObject() {
        final Kept<ResourceLocation> kept = new Kept<>();
        kept.put(1, wool(90));
        kept.put(2, wool(90));
        assertSame(kept.get(1), kept.get(2));
        assertFalse(kept.put(2, wool(90)), "the same again changes nothing, and the chunk needs no saving");
        assertTrue(kept.put(2, wool(40)));
        assertEquals(wool(90), kept.get(1));
        // Many grades come and go at one place: what is shared may be let go of, and what is kept stays right.
        for (int v = 0; v <= 100; v++) kept.put(3, wool(v));
        kept.put(4, wool(90));
        assertEquals(List.of(wool(90), wool(40), wool(100), wool(90)), List.of(kept.get(1), kept.get(2), kept.get(3), kept.get(4)));
    }

    @Test
    void nothingLeftIsEmpty() {
        final Kept<ResourceLocation> kept = new Kept<>();
        assertFalse(kept.put(1, null));
        kept.put(1, wool(90));
        assertTrue(kept.put(1, null));
        assertTrue(kept.isEmpty());
        assertNull(kept.get(1));
        assertThrows(IllegalArgumentException.class, () -> new Kept.Entry<>(WOOL, List.of()));
    }

    @Test
    void itIsSavedAsPlacesAndTheEntriesTheyShare() {
        final Kept<ResourceLocation> kept = new Kept<>();
        kept.put(Kept.at(3, 70, 5), wool(90));
        kept.put(Kept.at(0, -64, 0), new Kept.Entry<>(SLAB, List.of(pure(90))).and(pure(40)));
        kept.put(Kept.at(2, 70, 5), wool(90));
        final Tag saved = CODEC.encodeStart(NbtOps.INSTANCE, kept).getOrThrow();
        assertEquals("{at:[I;507904,542290,542291],entries:["
                + "{block:\"minecraft:oak_slab\",each:[{format:1,values:{\"mypack:purity\":90}},{format:1,values:{\"mypack:purity\":40}}]},"
                + "{block:\"minecraft:white_wool\",each:[{format:1,values:{\"mypack:purity\":90}}]}],format:1,which:[I;0,1,1]}", saved.toString());
        final Kept<ResourceLocation> back = CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
        assertEquals(3, back.size());
        assertEquals(wool(90), back.get(Kept.at(3, 70, 5)));
        assertEquals(List.of(pure(90), pure(40)), back.get(Kept.at(0, -64, 0)).each(), "a slab on a slab keeps both, in their order");
    }

    @Test
    void aBlockThatIsGoneTakesOnlyItsOwnPlaces() {
        final Kept<ResourceLocation> kept = new Kept<>();
        kept.put(1, new Kept.Entry<>(GONE, List.of(pure(10))));
        kept.put(2, wool(90));
        final Kept<ResourceLocation> back = CODEC.parse(NbtOps.INSTANCE, CODEC.encodeStart(NbtOps.INSTANCE, kept).getOrThrow()).getOrThrow();
        assertNull(back.get(1));
        assertEquals(wool(90), back.get(2));
    }

    @Test
    void whatCannotBeReadIsRefusedWithAReason() {
        final Kept<ResourceLocation> kept = new Kept<>();
        kept.put(1, wool(90));
        refused(kept, "format", tag -> tag.putInt("format", 2), "newer than this version of Qualia");
        refused(kept, "which", tag -> tag.putIntArray("which", new int[] {1}), "names entry 1 of 1");
        refused(kept, "at", tag -> tag.putIntArray("at", new int[] {1, 2}), "2 places and 1 entries");
    }

    private static void refused(final Kept<ResourceLocation> kept, final String what, final java.util.function.Consumer<CompoundTag> broken, final String why) {
        final CompoundTag tag = (CompoundTag) CODEC.encodeStart(NbtOps.INSTANCE, kept).getOrThrow();
        broken.accept(tag);
        final String said = CODEC.parse(NbtOps.INSTANCE, tag).error().orElseThrow(() -> new AssertionError(what + " was read")).message();
        assertTrue(said.contains(why), said);
    }

    @Test
    void whatIsOutOfDateGoes() {
        final Kept<ResourceLocation> kept = new Kept<>();
        kept.put(1, wool(90));
        kept.put(2, new Kept.Entry<>(SLAB, List.of(pure(40))));
        assertTrue(kept.removeIf((at, entry) -> entry.block().equals(WOOL) && at == 1));
        assertFalse(kept.removeIf((at, entry) -> entry.block().equals(WOOL)));
        assertEquals(1, kept.size());
    }
}
