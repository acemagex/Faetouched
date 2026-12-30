package dev.acemagex.instinct.world;

import com.google.gson.JsonParser;
import dev.acemagex.heddle.api.Condition;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.instinct.core.json.Json;
import dev.acemagex.instinct.way.Budget;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * A place near by that one fact of one creature is about: ground where a rule holds ({@code spot}), or something that the world
 * made and nobody has opened ({@code find}). It is looked for in the line of those who look for a way, one short turn a tick and only
 * on land that is loaded, in no order that could be told; and what was found is kept while it still holds.
 */
abstract class Spots {
    /** Ticks after a look that found nothing before the next. A placeholder. */
    private static final int RESTS = 200;

    /** What was found: where to go, and the block or the building that it is there for. */
    private record Found(Vec3 place, @Nullable BlockPos block, @Nullable Structure building) {
    }

    final Life life;
    final Json.Obj fact;
    @Nullable private Found found;
    @Nullable private Round look;
    private int rests;
    /** Nanoseconds that its looks took, and places they saw, for a row. */
    long took;
    int saw;

    private Spots(final Life life, final Json.Obj fact) {
        this.life = life;
        this.fact = fact;
    }

    static Spots of(final Life life, final Json.Obj fact) {
        return "find".equals(fact.get("type")) ? new Finds(life, fact) : new Grounds(life, fact);
    }

    /** The place, or null while there is none: then somebody has just asked for it, and so it looks. */
    @Nullable
    final String read() {
        if (found != null && !good(found)) found = null;
        if (look != null && look.over) {
            found = look.found;
            if (found == null) rests = life.age + RESTS;
            look = null;
            if (found != null && !good(found)) found = null;
        }
        // where the world has a ceiling there is no surface to look along
        if (found == null && look == null && life.age >= rests && !life.level().dimensionType().hasCeiling()) {
            look = new Round();
            life.finder.joins(look);
        }
        return found == null ? null : Life.place(found.place);
    }

    /** Nobody wants to know any more. */
    final void stop() {
        if (look != null) life.finder.leaves(look);
        look = null;
    }

    private double within() {
        return life.number(fact.get("within"), 0);
    }

    private double near() {
        return life.number(fact.get("near"), 0);
    }

    private boolean good(final Found f) {
        final double far = Tasks.flat(life.mob, f.place);
        return far <= within() && far >= near() && life.inArea(f.place) && loaded(f.place) != null && holds(f);
    }

    @Nullable
    final LevelChunk loaded(final Vec3 at) {
        return life.level().getChunkSource().getChunkNow(Mth.floor(at.x) >> 4, Mth.floor(at.z) >> 4);
    }

    /** The lowest block over ground and water there, on land that is loaded. */
    final int surface(final int x, final int z) {
        return life.level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
    }

    /** Whether what was found is still what it was. */
    abstract boolean holds(Found f);

    /** Steps to each side of a square round the creature that holds all it looks at. */
    abstract int reach(double within);

    /** What is there, so many steps to the east and south of where its look began; null for nothing. */
    @Nullable
    abstract Found at(Vec3 from, int east, int south);

    /** The greatest number that divides both. */
    private static int shared(final int a, final int b) {
        return b == 0 ? a : shared(b, a % b);
    }

    /** One look over the whole square, a step at a time. */
    final class Round implements Budget.Looks {
        private final Vec3 from = life.mob.position();
        private final int wide = 2 * reach(within()) + 1;
        /** It goes through the square by leaps of so many steps, which share no divisor with their number: so it comes to each one once, here and there. */
        private final int leap;
        private int next;
        private int left = wide * wide;
        private int had = -1;
        @Nullable private Found found;
        private boolean over;

        private Round() {
            final RandomSource random = life.mob.getRandom();
            next = random.nextInt(left);
            int by = 1 + random.nextInt(left);
            while (shared(by, left) != 1) by++;
            leap = by;
        }

        ServerLevel level() {
            return life.level();
        }

        @Override
        public boolean go(final long nanos) {
            had = life.finder.tick();
            final long began = System.nanoTime();
            final int before = left;
            final long until = life.finder.now() + nanos;
            try {
                do {
                    final Found f = at(from, next % wide - wide / 2, next / wide - wide / 2);
                    if (f != null && good(f)) found = f;
                    next = (next + leap) % (wide * wide);
                    over = found != null || --left == 0;
                } while (!over && life.finder.now() < until);
            } catch (final RuntimeException | LinkageError ex) { // a rule of another mod's may throw: this creature finds nothing, and the server goes on
                life.finder.tells(ex);
                over = true;
            }
            took += System.nanoTime() - began;
            saw += before - left;
            return over;
        }

        /** One turn a tick: nobody waits for it. */
        @Override
        public boolean waits() {
            return had == life.finder.tick();
        }

        @Override
        public int every() {
            return life.far() ? Life.SELDOM : 1;
        }
    }

    /** {@code spot}: every second block of the ground is asked about. */
    private static final class Grounds extends Spots {
        private static final int APART = 2;
        private final Condition where;

        private Grounds(final Life life, final Json.Obj fact) {
            super(life, fact);
            where = HeddleApi.rules().condition(JsonParser.parseString(Json.write(fact.get("where")))).getOrThrow();
        }

        @Override
        int reach(final double within) {
            return Mth.ceil(within / APART);
        }

        @Override
        @Nullable
        Found at(final Vec3 from, final int east, final int south) {
            final int x = Mth.floor(from.x) + east * APART;
            final int z = Mth.floor(from.z) + south * APART;
            final Vec3 middle = new Vec3(x + 0.5, 0, z + 0.5);
            if (loaded(middle) == null) return null;
            final BlockPos over = new BlockPos(x, surface(x, z), z);
            return new Found(middle.add(0, over.getY(), 0), over, null);
        }

        @Override
        boolean holds(final Found f) {
            return where.test(RuleContext.of(life.level()).entity(life.mob).position(f.block).build()).passed();
        }
    }

    /** {@code find}: a chest or a barrel whose loot nobody has rolled yet, or a building of a tag. Each chunk of land has a list of both. */
    private static final class Finds extends Spots {
        private Finds(final Life life, final Json.Obj fact) {
            super(life, fact);
        }

        @Override
        int reach(final double within) {
            return Mth.ceil(within / 16);
        }

        @Override
        @Nullable
        Found at(final Vec3 from, final int east, final int south) {
            final LevelChunk chunk = life.level().getChunkSource().getChunkNow((Mth.floor(from.x) >> 4) + east, (Mth.floor(from.z) >> 4) + south);
            if (chunk == null) return null;
            for (final BlockEntity e : chunk.getBlockEntities().values()) {
                if (!unopened(e)) continue;
                final BlockPos at = e.getBlockPos();
                final Found f = new Found(new Vec3(at.getX() + 0.5, surface(at.getX(), at.getZ()), at.getZ() + 0.5), at, null);
                if (super.good(f)) return f;
            }
            if (fact.get("structures") == null) return null;
            final Registry<Structure> all = life.level().registryAccess().registryOrThrow(Registries.STRUCTURE);
            final TagKey<Structure> these = TagKey.create(Registries.STRUCTURE, ResourceLocation.parse(String.valueOf(fact.get("structures"))));
            for (final StructureStart start : chunk.getAllStarts().values()) {
                if (!start.isValid() || !all.wrapAsHolder(start.getStructure()).is(these)) continue;
                // its nearest side, for a large one
                final BoundingBox box = start.getBoundingBox();
                final double x = Mth.clamp(from.x, box.minX() + 0.5, box.maxX() + 0.5);
                final double z = Mth.clamp(from.z, box.minZ() + 0.5, box.maxZ() + 0.5);
                if (loaded(new Vec3(x, 0, z)) == null || deep(Mth.floor(x), box.maxY(), Mth.floor(z))) continue;
                final Found f = new Found(new Vec3(x, surface(Mth.floor(x), Mth.floor(z)), z), null, start.getStructure());
                if (super.good(f)) return f;
            }
            return null;
        }

        private static boolean unopened(@Nullable final BlockEntity e) {
            return (e instanceof ChestBlockEntity || e instanceof BarrelBlockEntity) && ((RandomizableContainerBlockEntity) e).getLootTable() != null;
        }

        /** Whether it lies too far under the ground to be found from above. */
        private boolean deep(final int x, final int y, final int z) {
            return surface(x, z) - 1 - y > life.number(fact.get("deep"), 3);
        }

        /** A building is not looked for again: nothing takes it out of its chunk's list. */
        @Override
        boolean holds(final Found f) {
            return f.block == null || unopened(life.level().getBlockEntity(f.block)) && !deep(f.block.getX(), f.block.getY(), f.block.getZ());
        }
    }
}
