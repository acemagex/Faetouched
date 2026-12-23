package dev.acemagex.heddle.hold;

import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.HoldLimit;
import dev.acemagex.heddle.api.HoldState;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.saveddata.SavedData;
import org.slf4j.Logger;

/**
 * The saved line of chunk holds (0.22.0): {@code data/heddle_holds.dat} in the overworld's storage, one list for every
 * dimension, since the caps count across them. A frozen hold is saved as frozen, so a reload never counts its time.
 * NeoForge saves the tickets too; those are thrown away at load and made again from this list.
 *
 * <p>An entry that cannot be read is left out with a log line. A file of a newer format is not read and not written over.
 */
final class HoldFile extends SavedData {

    static final String NAME = "heddle_holds";
    static final int FORMAT = 1;
    private static final Logger LOG = LogUtils.getLogger();

    final HoldBook book = new HoldBook();
    /** The file on disk is of a newer format: never written over. */
    private boolean foreign;

    static SavedData.Factory<HoldFile> factory() {
        return new SavedData.Factory<>(HoldFile::new, HoldFile::load, null);
    }

    static HoldFile load(final CompoundTag tag, final HolderLookup.Provider registries) {
        final HoldFile f = new HoldFile();
        final int format = tag.getInt("format");
        if (format > FORMAT) {
            LOG.error("Heddle: the chunk holds are saved in format {}, newer than this version reads ({}). None are read, and the file is not written over.", format, FORMAT);
            f.foreign = true;
            return f;
        }
        for (final Tag e : tag.getList("holds", Tag.TAG_COMPOUND)) {
            try {
                f.book.read(read((CompoundTag) e));
            } catch (final RuntimeException ex) {
                LOG.error("Heddle: a saved chunk hold could not be read and is left out ({}): {}", ex.getMessage(), e);
            }
        }
        return f;
    }

    private static HoldBook.Hold read(final CompoundTag t) {
        final int[] at = t.getIntArray("at");
        if (at.length != 3) throw new IllegalArgumentException("no place");
        final HoldBook.Key key = new HoldBook.Key(ResourceLocation.parse(t.getString("service")),
                ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(t.getString("dimension"))), new BlockPos(at[0], at[1], at[2]));
        final boolean held = t.getBoolean("held");
        return new HoldBook.Hold(key, Math.max(0, t.getInt("margin")), t.hasUUID("player") ? Optional.of(t.getUUID("player")) : Optional.empty(),
                held ? HoldState.HELD : HoldState.FROZEN, HoldLimit.NONE, t.getLong("since"));
    }

    @Override
    public CompoundTag save(final CompoundTag tag, final HolderLookup.Provider registries) {
        if (foreign) throw new IllegalStateException("Heddle: the saved chunk holds are of a newer format and are not written over");
        tag.putInt("format", FORMAT);
        final ListTag list = new ListTag();
        for (final HoldBook.Hold h : book.all()) {
            final CompoundTag t = new CompoundTag();
            t.putString("service", h.key.service().toString());
            t.putString("dimension", h.key.dimension().location().toString());
            t.putIntArray("at", new int[] {h.key.at().getX(), h.key.at().getY(), h.key.at().getZ()});
            t.putInt("margin", h.margin);
            h.player.ifPresent(p -> t.putUUID("player", p));
            t.putBoolean("held", h.state == HoldState.HELD);
            t.putLong("since", h.since);
            list.add(t);
        }
        tag.put("holds", list);
        return tag;
    }

    @Override
    public void setDirty(final boolean dirty) {
        super.setDirty(dirty && !foreign);
    }
}
