package dev.acemagex.cantrip.world;

import dev.acemagex.cantrip.data.Look;
import dev.acemagex.cantrip.engine.AreaKind;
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

/** {@code cantrip:spell_zone} and {@code cantrip:spell_pool} [contract 3.5]: what shows a zone or a pool, and nothing more. The
 *  engine's own does the work; each client shows its spell's look, else dust by its radius and colour. Never saved. */
public final class SpellArea extends Entity {

    private static final EntityDataAccessor<Float> RADIUS = SynchedEntityData.defineId(SpellArea.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> COLOUR = SynchedEntityData.defineId(SpellArea.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> WOOD = SynchedEntityData.defineId(SpellArea.class, EntityDataSerializers.INT);
    /** Its spell, by whose look a client shows it; empty for one of no spell's. */
    private static final EntityDataAccessor<String> SPELL = SynchedEntityData.defineId(SpellArea.class, EntityDataSerializers.STRING);

    private int lasts;
    private Look.@Nullable Cue lies;

    public SpellArea(final EntityType<? extends SpellArea> type, final Level level) {
        super(type, level);
        noPhysics = true;
    }

    /** Server: shows it for this long. */
    void show(final Vec3 at, final double radius, final Shows.Hues hues, final Optional<ResourceLocation> spell, final int ticks) {
        setPos(at);
        entityData.set(RADIUS, (float) radius);
        entityData.set(COLOUR, hues.gem());
        entityData.set(WOOD, hues.wood());
        entityData.set(SPELL, spell.map(ResourceLocation::toString).orElse(""));
        lasts = ticks;
    }

    private AreaKind kind() {
        return getType() == CantripEntities.POOL.get() ? AreaKind.POOL : AreaKind.ZONE;
    }

    public float radius() {
        return entityData.get(RADIUS);
    }

    public Shows.Hues hues() {
        return new Shows.Hues(entityData.get(COLOUR), entityData.get(WOOD));
    }

    /** Its spell's ID; the empty one's for one of no spell's, which is nobody's. */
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
            lies = CantripItems.sentParts().look(spell()).cue(kind() == AreaKind.POOL ? Look.Moment.POOL : Look.Moment.ZONE);
            Shows.follow(this, lies, hues(), radius(), EffectRun.MAX_TICKS);
        }
        if (lies.effect().isEmpty()) dust(kind(), level(), position(), radius(), entityData.get(COLOUR));
    }

    /** Client: a tick's dust, most of it on the edge, which is what has to be seen: a pool's a ring on the ground, a zone's a ball. */
    public static void dust(final AreaKind kind, final Level level, final Vec3 at, final double radius, final int colour) {
        final DustParticleOptions dust = new DustParticleOptions(Vec3.fromRGB24(colour).toVector3f(), 1F);
        final boolean ball = kind == AreaKind.ZONE;
        for (int i = 0; i < 3 + Mth.ceil(radius * (ball ? 6 : 3)); i++) {
            final double turn = level.random.nextDouble() * Math.PI * 2;
            if (ball) {
                final double up = level.random.nextDouble() * 2 - 1;
                final double out = Math.sqrt(1 - up * up) * radius;
                level.addParticle(dust, at.x + Math.cos(turn) * out, at.y + up * radius, at.z + Math.sin(turn) * out, 0, 0, 0);
                continue;
            }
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
