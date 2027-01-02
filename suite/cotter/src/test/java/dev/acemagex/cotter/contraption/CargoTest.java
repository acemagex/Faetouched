package dev.acemagex.cotter.contraption;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;

/** What rides on a contraption, and its saved form. */
class CargoTest {

    private static CompoundTag kept(final int value) {
        final CompoundTag tag = new CompoundTag();
        tag.putInt("value", value);
        return tag;
    }

    private static Cargo three() {
        final Cargo cargo = new Cargo();
        cargo.put(new BlockPos(0, 0, 0), kept(80));
        cargo.put(new BlockPos(-5, -64, 300), kept(40));
        cargo.put(new BlockPos(1, 2, 3), kept(80));
        return cargo;
    }

    @Test
    void comesBackFromTheSaveAsItWas() {
        final Cargo read = Cargo.read(three().write());
        assertEquals(3, read.size());
        assertEquals(kept(80), read.get(new BlockPos(0, 0, 0)));
        assertEquals(kept(40), read.get(new BlockPos(-5, -64, 300)));
        assertEquals(kept(80), read.get(new BlockPos(1, 2, 3)));
        assertNull(read.get(new BlockPos(9, 9, 9)));
    }

    @Test
    void theSameValuesAreSavedOnce() {
        assertEquals(2, three().write().getList("kept", Tag.TAG_COMPOUND).size());
    }

    /** A place that Create goes on to change must not change what is kept under it. */
    @Test
    void aPlaceIsKeptAsItWas() {
        final BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos(1, 2, 3);
        final Cargo cargo = new Cargo();
        cargo.put(at, kept(80));
        at.set(4, 5, 6);
        assertEquals(kept(80), cargo.get(new BlockPos(1, 2, 3)));
    }

    @Test
    void whatCannotBeReadIsNothing() {
        final CompoundTag newer = three().write();
        newer.putInt("format", Cargo.FORMAT + 1);
        assertNull(Cargo.read(newer));
        final CompoundTag cut = three().write();
        cut.putIntArray("at", new int[] {0, 0, 0});
        assertNull(Cargo.read(cut));
        final CompoundTag lost = three().write();
        lost.put("kept", new ListTag());
        assertNull(Cargo.read(lost));
        assertNull(Cargo.read(new CompoundTag()));
    }
}
