package dev.acemagex.cantrip.world;

import dev.acemagex.cantrip.data.Look;
import dev.acemagex.cantrip.staff.CantripItems;
import dev.acemagex.heddle.api.EffectRun;
import java.util.Optional;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** {@code cantrip:spell_zone} [contract 3.5]: what shows a zone, and nothing more. The engine's zone does the work; each client
 *  shows its spell's own look, else the ring's and the floor's dust by its radius and colour. Never saved. */
public final class SpellZone extends Entity {

    private static final EntityDataAccessor<Float> RADIUS = SynchedEntityData.defineId(SpellZone.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> COLOUR = SynchedEntityData.defineId(SpellZone.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> WOOD = SynchedEntityData.defineId(SpellZone.class, EntityDataSerializers.INT);
    /** Its spell, by whose look a client shows it; empty for a zone of no spell's. */
    private static final EntityDataAccessor<String> SPELL = SynchedEntityData.defineId(SpellZone.class, EntityDataSerializers.STRING);

    private int lasts;
    private Look.@Nullable Cue lies;

    public SpellZone(final EntityType<? extends SpellZone> type, final Level level) {
        super(type, level);
        noPhysics = true;
    }

    /** Server: shows a zone for this long. */
    void show(final Vec3 at, final double radius, final Shows.Hues hues, final Optional<ResourceLocation> spell, final int ticks) {
        setPos(at);
        entityData.set(RADIUS, (float) radius);
        entityData.set(COLOUR, hues.gem());
        entityData.set(WOOD, hues.wood());
        entityData.set(SPELL, spell.map(ResourceLocation::toString).orElse(""));
        lasts = ticks;
    }

    public float radius() {
        return entityData.get(RADIUS);
    }

    public Shows.Hues hues() {
        return new Shows.Hues(entityData.get(COLOUR), entityData.get(WOOD));
    }

    /** Its spell's ID; the empty one's for a zone of no spell's, which is nobody's. */
    public ResourceLocation spell() {
        return ResourceLocation.parse(entityData.get(SPELL));
    }

    @Override
    protected void defineSynchedData(final SynchedEntityData.Builder b) {
        b.define(RADIUS, 1F);
        b.define(COLOUR, 0xFFFFFF);
        b.define(WOOD, 0);
        b.define(SPELL, "");
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide) {
            if (tickCount >= lasts) discard();
            return;
        }
        if (lies == null) {
            lies = CantripItems.sentParts().look(spell()).cue(Look.Moment.ZONE);
            Shows.follow(this, lies, hues(), radius(), EffectRun.MAX_TICKS);
        }
        if (lies.effect().isEmpty()) ring(level(), position(), radius(), entityData.get(COLOUR), 3 + Mth.ceil(radius() * 3));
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
