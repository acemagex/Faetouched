package dev.acemagex.heddle.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/**
 * {@link PlayerData}'s saved form without the game (suite/heddle/docs/player-data.md): the round trip, a newer format
 * refused, an older one lifted through two migrations, a format with no path refused, and the builder's checks.
 */
class PlayerDataTest {

    /** Format 3's value: a name and a count. Format 2 had only a name; format 1 was a bare string under "n". */
    record State(String name, int count) {
        static final Codec<State> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("name").forGetter(State::name),
                Codec.INT.fieldOf("count").forGetter(State::count)).apply(i, State::new));
    }

    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("heddle", "test_state");

    private static PlayerData.Builder<State> builder() {
        return PlayerData.builder(State.CODEC, ByteBufCodecs.STRING_UTF8.map(s -> new State(s, 0), State::name), () -> new State("", 0));
    }

    private static PlayerData<State> current() {
        return PlayerData.unregistered(builder().format(3)
                .migrate(1, d -> d.emptyMap().set("name", d.get("n").orElseEmptyMap()))           // 1 -> 2: "n" becomes "name"
                .migrate(2, d -> d.set("count", d.createInt(7))), ID);                              // 2 -> 3: a count, 7 by default
    }

    private static CompoundTag saved(final int format, final Tag value) {
        final CompoundTag c = new CompoundTag();
        c.putInt("format", format);
        c.put("value", value);
        return c;
    }

    @Test
    void roundTrip() {
        final PlayerData<State> data = current();
        final Tag tag = data.write(new State("ore", 4), null);
        assertEquals(3, ((CompoundTag) tag).getInt("format"));
        assertEquals(new State("ore", 4), data.read(tag, null).getOrThrow());
    }

    @Test
    void newerFormatIsRefused() {
        final CompoundTag value = new CompoundTag();
        value.putString("name", "x");
        value.putInt("count", 1);
        assertTrue(current().read(saved(4, value), null).error().isPresent());
    }

    @Test
    void olderFormatsAreLiftedStepByStep() {
        final CompoundTag v1 = new CompoundTag();
        v1.putString("n", "vein");
        assertEquals(new State("vein", 7), current().read(saved(1, v1), null).getOrThrow());
        final CompoundTag v2 = new CompoundTag();
        v2.putString("name", "seam");
        assertEquals(new State("seam", 7), current().read(saved(2, v2), null).getOrThrow());
    }

    @Test
    void aFormatWithNoPathIsRefused() {
        final PlayerData<State> gap = PlayerData.unregistered(builder().format(3).migrate(2, d -> d.set("count", d.createInt(0))), ID);
        final CompoundTag v1 = new CompoundTag();
        v1.putString("n", "x");
        assertTrue(gap.read(saved(1, v1), null).error().isPresent());
    }

    @Test
    void notASavedValueIsRefused() {
        assertTrue(current().read(IntTag.valueOf(3), null).error().isPresent());
        assertTrue(current().read(new CompoundTag(), null).error().isPresent());
        assertTrue(current().read(saved(0, new CompoundTag()), null).error().isPresent());
    }

    @Test
    void theBuilderChecksItsFormats() {
        assertThrows(IllegalArgumentException.class, () -> builder().format(0));
        assertThrows(IllegalArgumentException.class, () -> builder().migrate(0, d -> d));
        assertThrows(IllegalArgumentException.class, () -> builder().migrate(1, d -> d).migrate(1, d -> d));
        assertThrows(IllegalArgumentException.class, () -> PlayerData.unregistered(builder().format(2).migrate(2, d -> d), ID));
    }

    /**
     * A value its own codec cannot write is left out with a log line: NeoForge copies attachments to the new player at a
     * respawn by writing them, with nothing around it, so a throw there would leave the player unable to respawn.
     */
    @Test
    void aValueThatCannotBeWrittenIsLeftOut() {
        final Codec<State> picky = State.CODEC.validate(s -> s.count() >= 0 ? DataResult.success(s) : DataResult.error(() -> "a count is 0 or more"));
        final PlayerData<State> data = PlayerData.unregistered(PlayerData.builder(picky, ByteBufCodecs.STRING_UTF8.map(s -> new State(s, 0), State::name),
                () -> new State("", 0)), ID);
        assertNull(data.writeOrNull(new State("ore", -1), null));
        assertEquals(new State("ore", 4), data.read(data.writeOrNull(new State("ore", 4), null), null).getOrThrow());
        final PlayerData<State> throwing = PlayerData.unregistered(PlayerData.builder(State.CODEC.xmap(s -> s, s -> {
            throw new IllegalArgumentException("no");
        }), ByteBufCodecs.STRING_UTF8.map(s -> new State(s, 0), State::name), () -> new State("", 0)), ID);
        assertNull(throwing.writeOrNull(new State("ore", 1), null));
    }
}
