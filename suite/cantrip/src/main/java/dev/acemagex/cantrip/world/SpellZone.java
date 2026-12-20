package dev.acemagex.cantrip.world;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** {@code cantrip:spell_zone} [contract 3.5]: what shows a zone, and nothing more. The engine's zone does the work; each client
 *  draws the ring's and the floor's dust from its radius and colour. Never saved. */
public final class SpellZone extends Entity {

    private static final EntityDataAccessor<Float> RADIUS = SynchedEntityData.defineId(SpellZone.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> COLOUR = SynchedEntityData.defineId(SpellZone.class, EntityDataSerializers.INT);

    private int lasts;

    public SpellZone(final EntityType<? extends SpellZone> type, final Level level) {
        super(type, level);
        noPhysics = true;
    }

    /** Server: shows a zone for this long. */
    void show(final Vec3 at, final double radius, final int colour, final int ticks) {
        setPos(at);
        entityData.set(RADIUS, (float) radius);
        entityData.set(COLOUR, colour);
        lasts = ticks;
    }

    public float radius() {
        return entityData.get(RADIUS);
    }

    @Override
    protected void defineSynchedData(final SynchedEntityData.Builder b) {
        b.define(RADIUS, 1F);
        b.define(COLOUR, 0xFFFFFF);
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide) {
            if (tickCount >= lasts) discard();
            return;
        }
        ring(level(), position(), radius(), entityData.get(COLOUR), 3 + Mth.ceil(radius() * 3));
    }

    /** Client: a tick's dust, most of it on the edge, which is what has to be seen. */
    public static void ring(final Level level, final Vec3 at, final double radius, final int colour, final int count) {
        final DustParticleOptions dust = new DustParticleOptions(Vec3.fromRGB24(colour).toVector3f(), 1F);
        for (int i = 0; i < count; i++) {
            final double turn = level.random.nextDouble() * Math.PI * 2;
            final double out = i % 4 == 0 ? Math.sqrt(level.random.nextDouble()) * radius : radius;
            level.addParticle(dust, at.x + Math.cos(turn) * out, at.y + 0.1 + level.random.nextDouble() * 0.15, at.z + Math.sin(turn) * out, 0, 0, 0);
        }
    }

    @Override
    protected void readAdditionalSaveData(final CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(final CompoundTag tag) {
    }
}
