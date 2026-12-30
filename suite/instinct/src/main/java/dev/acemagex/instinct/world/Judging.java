package dev.acemagex.instinct.world;

import dev.acemagex.instinct.core.Haunt;
import dev.acemagex.instinct.way.Area;
import dev.acemagex.instinct.way.Judge;
import dev.acemagex.instinct.way.Search;
import dev.acemagex.instinct.way.Surface;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.LongSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Looks at one place, a little of it in each tick, whether a guardian of a kind would do there: what its file asks of the land about
 * it, and then whether it can move in it ({@link Judge}). It loads no land, and only a look at it: nothing in the world is changed.
 */
final class Judging {
    /** Blocks beyond the area that must be there too, for whoever leaps out of it. */
    private static final int MORE = 16;
    /** Places about the home looked at in a tick, and places of the judge's between two looks at the clock. */
    private static final int STANDS = 40;
    private static final int BIT = 10;

    final ServerLevel level;
    final Trees.Haunted by;
    final int x;
    final int z;
    /** Why it would not do. The first of them ends it, unless all are wanted. */
    final List<String> against = new ArrayList<>();
    /** What was found, in words. */
    final List<String> says = new ArrayList<>();
    private final Trees.Grown grown;
    private final Finder finder;
    private final boolean all;
    private final double radius;
    private int stage;
    @Nullable private Stands stands;
    @Nullable private Vec3 home;
    @Nullable private Surface land;
    @Nullable private Judge judge;
    /** Ticks it has worked in, all it took, and the most in one, in ns. */
    int ticks;
    long took;
    long most;

    /** @param all whether it goes on past the first thing that is against it, to name every one */
    Judging(final ServerLevel level, final Trees.Haunted by, final Trees.Grown grown, final Finder finder, final int x, final int z, final boolean all) {
        this.level = level;
        this.by = by;
        this.grown = grown;
        this.finder = finder;
        this.x = x;
        this.z = z;
        this.all = all;
        radius = grown.tree().area.get("radius");
    }

    /** Blocks from its middle over the ground within which its land lies, wherever its home will be, and some more. */
    double wide() {
        return radius + MORE;
    }

    /** Whether all the land it looks at is there. */
    boolean ready() {
        return ready(level, x, z, radius);
    }

    static boolean ready(final ServerLevel level, final int x, final int z, final double radius) {
        final int far = (int) Math.ceil(radius) + MORE;
        for (int cx = x - far >> 4; cx <= x + far >> 4; cx++) for (int cz = z - far >> 4; cz <= z + far >> 4; cz++) if (!Ground.ready(level, cx, cz)) return false;
        return true;
    }

    /** Goes on until the clock says so. True once it is done; then {@link #against} says whether it would do. Ask {@link #ready} before each time. */
    boolean go(final LongSupplier clock, final long until) {
        final long from = System.nanoTime();
        boolean done = false;
        while (!done && clock.getAsLong() < until) {
            done = step();
            if (!against.isEmpty() && !all) done = true;
        }
        final long is = System.nanoTime() - from;
        ticks++;
        took += is;
        most = Math.max(most, is);
        return done;
    }

    /** One thing after the other, the cheap ones first. True where there is no more to be found out. */
    private boolean step() {
        switch (stage) {
            case 0 -> {
                asks();
                stage++;
            }
            case 1 -> {
                if (stands == null) {
                    if (!(BuiltInRegistries.ENTITY_TYPE.get(grown.creature()).create(level) instanceof Mob mob)) {
                        against.add("no such creature can be made");
                        return true;
                    }
                    final Vec3 at = new Vec3(x + 0.5, new Bare(level).top(x, z), z + 0.5);
                    mob.moveTo(at);
                    stands = new Stands(mob, grown.tree(), p -> true, at, null);
                }
                if (!stands.seek(STANDS)) return false;
                home = stands.found;
                if (home == null) {
                    against.add("it can't stand there, nor within 8 blocks");
                    return true;
                }
                says.add("its home would be at " + BlockPos.containing(home).toShortString());
                land = new Surface(home.x, home.z, radius, null);
                stage++;
            }
            case 2 -> {
                land.more(new Bare(level));
                if (land.unread() > 0) return false;
                judge = new Judge(Walks.body(stands.mob, grown), Area.of(grown.tree().area, home.x, home.y, home.z).on(land), home.x, home.y, home.z, by.haunt().reach);
                stage++;
            }
            default -> {
                final Search.Now now = judge.work(BIT);
                if (now == Search.Now.WANTS) {
                    final int[] at = judge.wants();
                    judge.land().set(at[0], at[1], at[2], finder.land(level).take(at[0], at[1], at[2]));
                }
                if (now != Search.Now.DONE) return false;
                judged(judge.verdict());
                return true;
            }
        }
        return false;
    }

    /** What takes no walking about. */
    private void asks() {
        final Haunt h = by.haunt();
        if (!level.dimension().location().toString().equals(h.dimension)) against.add("this is " + level.dimension().location() + ", and it lives in " + h.dimension);
        final BlockPos begins = level.getSharedSpawnPos();
        final double off = Math.hypot(x - begins.getX(), z - begins.getZ()) - radius;
        if (off < h.fromSpawn) against.add("its land would begin " + Math.round(Math.max(0, off)) + " blocks from where the world begins, and " + Math.round(h.fromSpawn) + " is the least");
        for (final Guarded g : Guardians.of(level).all()) if (Math.hypot(x - g.home.x, z - g.home.z) < radius + g.whole.radius() + 8) against.add("it would touch " + g.say());

        final Registry<Structure> structures = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        final Set<String> near = new HashSet<>();
        long lived = 0;
        int in = 0;
        int of = 0;
        final Bare bare = new Bare(level);
        for (int cx = (int) Math.floor(x - radius) >> 4; cx <= (int) Math.floor(x + radius) >> 4; cx++) {
            for (int cz = (int) Math.floor(z - radius) >> 4; cz <= (int) Math.floor(z + radius) >> 4; cz++) {
                final LevelChunk chunk = level.getChunk(cx, cz);
                lived = Math.max(lived, chunk.getInhabitedTime());
                chunk.getAllReferences().forEach((s, starts) -> {
                    if (!starts.isEmpty() && named(structures.wrapAsHolder(s), Registries.STRUCTURE, h.notWith)) near.add(String.valueOf(structures.getKey(s)));
                });
                for (int k = 0; k < 4; k++) {
                    final int px = cx * 16 + 4 + 8 * (k & 1);
                    final int pz = cz * 16 + 4 + 8 * (k >> 1);
                    if (Math.hypot(px - x, pz - z) > radius) continue;
                    of++;
                    if (named(chunk.getNoiseBiome(px >> 2, bare.top(px, pz) >> 2, pz >> 2), Registries.BIOME, h.biomes)) in++;
                }
            }
        }
        if (lived > h.livedIn) against.add("somebody was near for " + lived / 20 + " seconds, and " + h.livedIn / 20 + " is the most");
        for (final String s : near) against.add("there is a " + s);
        final double share = (double) in / of;
        says.add(percent(share) + " of it is in its biomes");
        if (share < h.biomeShare) against.add("only " + percent(share) + " of it is in its biomes, and " + percent(h.biomeShare) + " is the least");
    }

    /** Whether something is in such a list, by its own ID or by a tag. */
    private static <T> boolean named(final Holder<T> what, final ResourceKey<Registry<T>> of, final List<String> list) {
        for (final String s : list) {
            if (s.startsWith("#") ? what.is(TagKey.create(of, ResourceLocation.parse(s.substring(1)))) : what.is(ResourceLocation.parse(s))) return true;
        }
        return false;
    }

    private void judged(final Judge.Verdict v) {
        final Haunt h = by.haunt();
        if (!v.whole()) {
            against.add("some of the land was not there to be looked at");
            return;
        }
        says.add("it comes to " + percent(v.share()) + " of its ground and back");
        if (v.share() < h.ground) against.add("it comes to only " + percent(v.share()) + " of its ground and back, and " + percent(h.ground) + " is the least");
        says.add(blocks(v.unreached(), v.unreachedAt()) + " where it can't reach a player");
        if (v.unreached() > h.unreached) against.add(blocks(v.unreached(), v.unreachedAt()) + " where it can't reach a player, and " + h.unreached + " is the most");
        says.add(blocks(v.pits(), v.pitAt()) + " in pits nobody climbs out of");
        if (v.pits() > h.pits) against.add(blocks(v.pits(), v.pitAt()) + " in pits nobody climbs out of, and " + h.pits + " is the most");
        says.add(String.format(Locale.ROOT, "looked at %d places in %d ticks, %.1f ms in all and %.2f at the most in one", v.looked(), ticks + 1, took / 1e6, most / 1e6));
    }

    private static String percent(final double share) {
        return Math.round(share * 100) + " %";
    }

    private static String blocks(final int many, final int @Nullable [] at) {
        return many + (many == 1 ? " block" : " blocks") + (at == null ? "" : " (one at " + at[0] + ", " + at[1] + ", " + at[2] + ")");
    }

    /** The guardian that would do there: only its record, for the creature comes by that. */
    Guarded guarded() {
        return Guarded.of(stands.mob.getUUID(), grown.creature(), home, grown.tree().area, false, land.heights());
    }
}
