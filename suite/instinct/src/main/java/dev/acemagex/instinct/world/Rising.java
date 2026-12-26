package dev.acemagex.instinct.world;

import dev.acemagex.instinct.way.Soil;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * One that comes up out of the ground (docs/groups.md, "Calling others in"). It is moved here, a little each tick, and has
 * neither a mind nor a group until it is out: so it can't bite, and nobody sends it anywhere. Its body may have a clip for it.
 */
final class Rising {
    /** The clip that is played meanwhile, for a body file that has one. */
    static final String CLIP = "rise";
    /** What one may come out of: the land's own earth and stone. A data pack may add to it. */
    private static final TagKey<Block> EARTH = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("instinct", "rises_from"));
    /** What may lie over it, as leaves may: the boughs of a tree. */
    private static final TagKey<Block> NO_ROOF = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("instinct", "no_roof"));
    /** Ticks from one sound of digging to the next. A placeholder, as all of {@link #cover}. */
    private static final int DIGS = 4;
    /** Blocks from where it was put beyond which something else has moved it. */
    private static final double MOVED = 1;

    private final Mob one;
    /** Where it will stand. */
    private final Vec3 out;
    private final int ticks;
    /** The block it comes through. */
    private final BlockState earth;
    private Vec3 at;
    private int age;

    /** Puts it under the ground, before it joins the world or while it stands there. */
    Rising(final Mob one, final Vec3 out, final int ticks) {
        this.one = one;
        this.out = out;
        this.ticks = ticks;
        earth = one.level().getBlockState(BlockPos.containing(out.x, out.y - 0.5, out.z));
        one.noPhysics = true; // no block holds it, pushes it out or smothers it
        one.setOnGround(false);
        put();
    }

    /** Why it could not come up there, or null if it could. */
    @Nullable
    static String refuses(final Mob one, final Vec3 at) {
        final ServerLevel level = (ServerLevel) one.level();
        if (!new Ground(one).room(at.x, at.y, at.z)) return "it has no room there";
        final Soil.Land land = new Soil.Land() {
            @Override
            public Soil.Fill at(final int x, final int y, final int z) {
                return fill(level, new BlockPos(x, y, z));
            }

            @Override
            public boolean roofed(final int x, final int y, final int z) {
                final Heightmap.Types lid = Heightmap.Types.MOTION_BLOCKING_NO_LEAVES;
                for (int at = level.getHeight(lid, x, z) - 1; at >= y; at--) {
                    final BlockState s = level.getBlockState(new BlockPos(x, at, z));
                    if (lid.isOpaque().test(s) && !s.is(NO_ROOF)) return true;
                }
                return false;
            }
        };
        return Soil.refuses(land, at.x, at.y, at.z, one.getBbWidth() / 2, one.getBbHeight());
    }

    private static Soil.Fill fill(final ServerLevel level, final BlockPos p) {
        if (!Ground.ready(level, p.getX() >> 4, p.getZ() >> 4)) return Soil.Fill.OTHER;
        final BlockState s = level.getBlockState(p);
        if (!s.getFluidState().isEmpty()) return Soil.Fill.OTHER;
        if (s.getCollisionShape(level, p).isEmpty()) return Soil.Fill.OPEN;
        if (!s.is(EARTH) || !s.isCollisionShapeFullBlock(level, p)) return Soil.Fill.OTHER;
        return s.is(BlockTags.BASE_STONE_OVERWORLD) ? Soil.Fill.STONE : Soil.Fill.EARTH;
    }

    private void put() {
        at = out.subtract(0, Soil.deep(one.getBbHeight()) * (1 - (double) age / ticks), 0);
        one.setPos(at);
        one.setDeltaMovement(Vec3.ZERO);
    }

    /**
     * After its body's own tick, in which it falls a little. Gives whether it is out, or was moved elsewhere: then it is let go
     * there. A hard blow throws it into the earth beside it, where it has no room: from there it goes on where it was.
     */
    boolean tick() {
        if (one.position().distanceToSqr(at) > MOVED * MOVED && new Ground(one).room(one.getX(), one.getY(), one.getZ())) {
            one.noPhysics = false;
            return true;
        }
        age++;
        put();
        cover();
        if (age < ticks) return false;
        out();
        return true;
    }

    /** Where it will stand. */
    Vec3 where() {
        return out;
    }

    /** Stands where it was to come out, at once. */
    void out() {
        one.setPos(out);
        one.setOnGround(true);
        one.resetFallDistance();
        one.noPhysics = false;
    }

    /** What hides it: the block it comes through flies up round it, with the sound of digging in it. The author's effect goes here. */
    private void cover() {
        final ServerLevel level = (ServerLevel) one.level();
        final double wide = one.getBbWidth() / 2;
        final double up = one.getBbHeight() * age / ticks / 2;
        for (final ServerPlayer p : level.players()) {
            if (p.distanceToSqr(out) > Life.FAR * Life.FAR) continue;
            // forced: the game shows no other farther off than 32 blocks, or to one who has turned them down
            level.sendParticles(p, new BlockParticleOption(ParticleTypes.BLOCK, earth), true, out.x, out.y + up, out.z, 20, wide, up / 2 + 0.05, wide, 0.1);
            level.sendParticles(p, new BlockParticleOption(ParticleTypes.DUST_PILLAR, earth), true, out.x, out.y + 0.1, out.z, 6, wide, 0, wide, 0.1);
        }
        if (age % DIGS != 1) return;
        final var sound = earth.getSoundType(level, BlockPos.containing(out.x, out.y - 0.5, out.z), one).getBreakSound();
        level.playSound(null, out.x, out.y, out.z, sound, SoundSource.HOSTILE, 1.5f, 0.7f + one.getRandom().nextFloat() * 0.2f);
    }
}
