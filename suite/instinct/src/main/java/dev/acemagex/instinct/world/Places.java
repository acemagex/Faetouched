package dev.acemagex.instinct.world;

import com.mojang.logging.LogUtils;
import dev.acemagex.instinct.core.Haunt;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * Chooses where guardians appear by themselves, in one world: {@code data/instinct_places.dat}. Every square of the land has a few
 * places thought of beforehand ({@link Haunt#middles}). As the land of one is made, it waits here until all of its area is there at
 * once and nobody is in it; then it is judged ({@link Judging}), and the first good one of a square gets a guardian. So land that was
 * explored before never gets one, nor while the file says that none appears.
 */
final class Places extends SavedData {
    private static final Logger LOG = LogUtils.getLogger();
    private static final String FILE = "instinct_places";
    private static final Factory<Places> FACTORY = new Factory<>(Places::new, Places::read);
    /** Ticks between two looks at those that wait, and ns of a tick that judging may take. Placeholders. */
    private static final int SELDOM = 20;
    static final long TIME = 500_000;

    private record Place(ResourceLocation file, int x, int z) {
    }

    private record Square(ResourceLocation file, int x, int z) {
    }

    private record Asked(Judging what, Consumer<Judging> tells) {
    }

    private final List<Place> waiting = new ArrayList<>();
    /** The squares that have or had a guardian, each with where that was put. */
    private final Map<Square, ChunkPos> taken = new HashMap<>();

    // while the server runs
    /** The one that is judged now, and those that commands ask about. */
    @Nullable private Judging now;
    private final List<Asked> asked = new ArrayList<>();
    /** One creature of each kind, to measure land by: to make one takes longer than any other step. None ever comes into the world. */
    private final Map<ResourceLocation, Mob> measures = new HashMap<>();
    /** How many were judged since the world was opened, and how many of them were good. */
    int judged;
    int good;
    /** How many were found in new land since then. */
    int thought;

    static Places of(final ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, FILE);
    }

    private static Square square(final ResourceLocation file, final Haunt by, final int x, final int z) {
        return new Square(file, Math.floorDiv(x, by.square), Math.floorDiv(z, by.square));
    }

    /** New land was made: the places in it wait from now on. */
    static void made(final ServerLevel level, final ChunkPos chunk, final Trees trees) {
        for (final Trees.Haunted h : trees.haunts()) {
            final Haunt by = h.haunt();
            if (!by.appears || !level.dimension().location().toString().equals(by.dimension)) continue;
            final double radius = trees.of(h).tree().area.get("radius");
            final Square in = square(h.file(), by, chunk.getMinBlockX(), chunk.getMinBlockZ());
            // a square need not begin at a chunk's edge
            for (int sx = in.x; sx <= Math.floorDiv(chunk.getMaxBlockX(), by.square); sx++) {
                for (int sz = in.z; sz <= Math.floorDiv(chunk.getMaxBlockZ(), by.square); sz++) {
                    final int[] at = by.middles(level.getSeed(), sx, sz, radius);
                    for (int i = 0; i < at.length; i += 2) {
                        if (at[i] >> 4 != chunk.x || at[i + 1] >> 4 != chunk.z) continue;
                        final Places here = of(level);
                        final Place one = new Place(h.file(), at[i], at[i + 1]);
                        if (here.taken.containsKey(new Square(h.file(), sx, sz)) || here.waiting.contains(one)) continue;
                        here.waiting.add(one);
                        here.thought++;
                        here.setDirty();
                    }
                }
            }
        }
    }

    /** Somebody wants to know of a place, however things stand with it. They are told once it is judged. */
    void ask(final Judging what, final Consumer<Judging> tells) {
        asked.add(new Asked(what, tells));
    }

    /** The creature of a kind to measure by; null if there is none that could be a guardian. */
    @Nullable
    Mob measure(final ServerLevel level, final ResourceLocation kind) {
        Mob one = measures.get(kind);
        if (one == null && BuiltInRegistries.ENTITY_TYPE.get(kind).create(level) instanceof Mob made) measures.put(kind, one = made);
        return one;
    }

    void tick(final ServerLevel level, final Minds minds, final int tick) {
        final long until = System.nanoTime() + TIME;
        if (!asked.isEmpty()) {
            final Asked a = asked.get(0);
            if (!a.what.ready()) a.what.against.add("some of the land is not loaded");
            else if (!a.what.go(System::nanoTime, until)) return;
            asked.remove(0);
            a.tells.accept(a.what);
            return;
        }
        if (now == null && !waiting.isEmpty() && tick % SELDOM == 0) now = next(level, minds);
        if (now == null) return;
        if (!minds.trees.haunts().contains(now.by) || !now.ready() || visited(level, now)) {
            now = null; // it waits on
            return;
        }
        if (!now.go(System::nanoTime, until)) return;
        final Judging done = now;
        now = null;
        judged++;
        waiting.remove(new Place(done.by.file(), done.x, done.z));
        setDirty();
        final String why = done.against.isEmpty() ? puts(level, done) : String.join("; ", done.against);
        if (why != null) LOG.debug("Instinct: no guardian by {} at {}, {}: {}", done.by.file(), done.x, done.z, why);
    }

    /** The next that can be looked at. Those that nobody asks for any more are forgotten; while their file can't be read they only wait. */
    @Nullable
    private Judging next(final ServerLevel level, final Minds minds) {
        for (final Iterator<Place> all = waiting.iterator(); all.hasNext();) {
            final Place p = all.next();
            final Trees.Haunted by = minds.trees.haunt(p.file);
            if (by == null) continue;
            if (!by.haunt().appears || taken.containsKey(square(p.file, by.haunt(), p.x, p.z))) {
                all.remove();
                setDirty();
                continue;
            }
            if (!Ground.ready(level, p.x >> 4, p.z >> 4)) continue;
            final Judging one = new Judging(level, by, minds.trees.of(by), minds.finder, p.x, p.z, false);
            if (one.ready() && !visited(level, one)) return one;
        }
        return null;
    }

    /** Whether a player is in the area, or close to it: it never closes about anybody. */
    private static boolean visited(final ServerLevel level, final Judging what) {
        return level.players().stream().anyMatch(p -> !p.isSpectator() && Math.hypot(p.getX() - what.x, p.getZ() - what.z) < what.wide());
    }

    /** It gets its guardian: the record alone, which puts the creature there ({@link Keeper}). Gives why not, or null. */
    @Nullable
    String puts(final ServerLevel level, final Judging what) {
        final Guarded g = what.guarded();
        final Guardians there = Guardians.of(level);
        for (final Guarded other : there.all()) if (g.touches(other)) return "it would touch " + other.say(); // one that came while this was looked at
        there.add(g);
        taken.put(square(what.by.file(), what.by.haunt(), what.x, what.z), new ChunkPos(what.x >> 4, what.z >> 4));
        good++;
        setDirty();
        Guardians.write(level, this, FILE); // or a crash would have the square get another
        there.now(level);
        LOG.info("Instinct: {} ({}) is guarded from now on, by {}: {}", g.say(), g.guardian, what.by.file(), String.join("; ", what.says));
        return null;
    }

    /** How many places wait in such a square of land. */
    int waits(final int x, final int z, final int wide) {
        return (int) waiting.stream().filter(p -> p.x >= x && p.x < x + wide && p.z >= z && p.z < z + wide).count();
    }

    String say() {
        return waiting.size() + " places wait for their land to be there, " + taken.size() + " squares have or had a guardian; " + judged + " judged since the world was opened, " + good + " of them good";
    }

    // ---- saved with the world ----

    @Override
    public CompoundTag save(final CompoundTag tag, final HolderLookup.Provider registries) {
        final ListTag wait = new ListTag();
        for (final Place p : waiting) wait.add(write(p.file, p.x, p.z));
        tag.put("waiting", wait);
        final ListTag had = new ListTag();
        taken.forEach((s, at) -> {
            final CompoundTag t = write(s.file, s.x, s.z);
            t.putLong("at", at.toLong());
            had.add(t);
        });
        tag.put("taken", had);
        return tag;
    }

    private static CompoundTag write(final ResourceLocation file, final int x, final int z) {
        final CompoundTag t = new CompoundTag();
        t.putString("file", file.toString());
        t.putInt("x", x);
        t.putInt("z", z);
        return t;
    }

    static Places read(final CompoundTag tag, final HolderLookup.Provider registries) {
        final Places out = new Places();
        for (final Tag t : tag.getList("waiting", Tag.TAG_COMPOUND)) {
            final CompoundTag c = (CompoundTag) t;
            final ResourceLocation file = ResourceLocation.tryParse(c.getString("file"));
            if (file != null) out.waiting.add(new Place(file, c.getInt("x"), c.getInt("z")));
        }
        for (final Tag t : tag.getList("taken", Tag.TAG_COMPOUND)) {
            final CompoundTag c = (CompoundTag) t;
            final ResourceLocation file = ResourceLocation.tryParse(c.getString("file"));
            if (file != null) out.taken.put(new Square(file, c.getInt("x"), c.getInt("z")), new ChunkPos(c.getLong("at")));
        }
        return out;
    }
}
