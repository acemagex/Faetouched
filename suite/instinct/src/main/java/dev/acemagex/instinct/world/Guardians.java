package dev.acemagex.instinct.world;

import com.mojang.logging.LogUtils;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * The guardians of one world and their land, saved with the world and not with the land's chunks: {@code data/instinct_guardians.dat}.
 * Each chunk knows whose land reaches into it, so asking about a block costs one look into a map where there is no guardian.
 */
final class Guardians extends SavedData {
    private static final Logger LOG = LogUtils.getLogger();
    static final String FILE = "instinct_guardians";
    private static final Factory<Guardians> FACTORY = new Factory<>(Guardians::new, Guardians::read);

    private final Map<UUID, Guarded> all = new LinkedHashMap<>();
    private final Long2ObjectOpenHashMap<List<Guarded>> chunks = new Long2ObjectOpenHashMap<>();
    /** Those that were beaten: a copy of one that a crash has left with its land is not let in again. */
    private final Set<UUID> beaten = new LinkedHashSet<>();
    /** What nobody could read stays in the file as it is. */
    private final List<Tag> unread = new ArrayList<>();

    static Guardians of(final ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, FILE);
    }

    boolean none() {
        return all.isEmpty();
    }

    Collection<Guarded> all() {
        return all.values();
    }

    /** The land of a creature, or null for one that guards none. */
    @Nullable
    Guarded by(final UUID guardian) {
        return all.get(guardian);
    }

    boolean beaten(final UUID guardian) {
        return beaten.contains(guardian);
    }

    /** Whose locked land a block is in, or null: land that lies open is nobody's. */
    @Nullable
    Guarded at(final BlockPos at) {
        if (all.isEmpty()) return null;
        final List<Guarded> here = chunks.get(ChunkPos.asLong(at));
        if (here != null) for (final Guarded g : here) if (!g.open && g.holds(at)) return g;
        return null;
    }

    /** The same for a place that need not be the middle of a block. */
    @Nullable
    Guarded at(final Vec3 at) {
        if (all.isEmpty()) return null;
        final List<Guarded> here = chunks.get(ChunkPos.asLong(BlockPos.containing(at)));
        if (here != null) for (final Guarded g : here) if (!g.open && g.holds(at)) return g;
        return null;
    }

    /** Whose land a place is in, open or not. */
    @Nullable
    Guarded whose(final Vec3 at) {
        for (final Guarded g : all.values()) if (g.holds(at)) return g;
        return null;
    }

    /** It stood well there. */
    void stood(final Guarded one, final Vec3 at) {
        if (at.equals(one.stood)) return;
        one.stood = at;
        setDirty();
    }

    /** Whether any land reaches into the chunk of a block, or into one beside it. */
    boolean near(final BlockPos at) {
        if (all.isEmpty()) return false;
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) if (chunks.containsKey(ChunkPos.asLong((at.getX() >> 4) + x, (at.getZ() >> 4) + z))) return true;
        return false;
    }

    void add(final Guarded one) {
        beaten.remove(one.guardian);
        all.put(one.guardian, one);
        each(one, key -> chunks.computeIfAbsent(key, k -> new ArrayList<>(1)).add(one));
        setDirty();
    }

    /** Its land is free, for good. One that is dead is never let in again. */
    void free(final Guarded one, final String why, final boolean dead) {
        if (all.remove(one.guardian) == null) return;
        if (dead) beaten.add(one.guardian);
        each(one, key -> {
            final List<Guarded> here = chunks.get(key);
            here.remove(one);
            if (here.isEmpty()) chunks.remove(key);
        });
        setDirty();
        LOG.info("Instinct: {} ({}) is free: {}", one.say(), one.guardian, why);
    }

    private static void each(final Guarded one, final Consumer<Long> chunk) {
        final double r = one.whole.radius();
        for (int x = (int) Math.floor(one.home.x - r) >> 4; x <= (int) Math.floor(one.home.x + r) >> 4; x++) {
            for (int z = (int) Math.floor(one.home.z - r) >> 4; z <= (int) Math.floor(one.home.z + r) >> 4; z++) chunk.accept(ChunkPos.asLong(x, z));
        }
    }

    /** Reads what is still unread of the land about them, a chunk of each in a tick, as it is loaded. */
    void tick(final ServerLevel level) {
        for (final Guarded g : all.values()) {
            if (g.land == null || g.land.unread() == 0) continue;
            final int before = g.land.unread();
            g.land.more(new Bare(level));
            if (g.land.unread() != before) setDirty();
        }
    }

    /**
     * Writes it down at once, and not with the next save: the land's creatures are written whenever a chunk of it unloads. A crash in
     * between would leave land without a guardian, or bring back one that was beaten.
     */
    void now(final ServerLevel level) {
        write(level, this, FILE);
    }

    /** Writes what is saved with a world to its file, if there is anything new. */
    static void write(final ServerLevel level, final SavedData what, final String file) {
        final Path world = DimensionType.getStorageFolder(level.dimension(), level.getServer().getWorldPath(LevelResource.ROOT));
        what.save(world.resolve("data").resolve(file + ".dat").toFile(), level.registryAccess());
    }

    /** Those that are in the world are written as they are now. */
    @Override
    public CompoundTag save(final CompoundTag tag, final HolderLookup.Provider registries) {
        final ListTag out = new ListTag();
        for (final Guarded g : all.values()) {
            Keeper.seen(g);
            out.add(g.write());
        }
        out.addAll(unread);
        tag.put("guardians", out);
        final ListTag dead = new ListTag();
        for (final UUID who : beaten) dead.add(NbtUtils.createUUID(who));
        tag.put("beaten", dead);
        return tag;
    }

    static Guardians read(final CompoundTag tag, final HolderLookup.Provider registries) {
        final Guardians out = new Guardians();
        for (final Tag t : tag.getList("guardians", Tag.TAG_COMPOUND)) {
            final Guarded g = Guarded.read((CompoundTag) t);
            if (g == null) {
                LOG.error("Instinct: a guardian can't be read from {}.dat, so its land is open: {}", FILE, t);
                out.unread.add(t);
            } else {
                out.add(g);
            }
        }
        for (final Tag t : tag.getList("beaten", Tag.TAG_INT_ARRAY)) out.beaten.add(NbtUtils.loadUUID(t));
        out.setDirty(false);
        return out;
    }
}
