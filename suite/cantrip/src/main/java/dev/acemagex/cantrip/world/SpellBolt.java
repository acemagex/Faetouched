package dev.acemagex.cantrip.world;

import dev.acemagex.cantrip.Cantrip;
import dev.acemagex.cantrip.data.Look;
import dev.acemagex.cantrip.staff.CantripItems;
import dev.acemagex.heddle.api.EffectRun;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;
import org.jetbrains.annotations.Nullable;

/**
 * {@code cantrip:spell_bolt} [contract 3.5]: one step a tick, the first in the tick it is made, through {@code pierce}
 * creatures and into the next, or a block, or its range's end. The server alone says what it meets; a client flies it on by
 * its last known speed. Never saved.
 */
public final class SpellBolt extends Projectile implements ItemSupplier {

    /** What it met and where: each creature as it strikes it, or, where it met none, the place it ended. */
    @FunctionalInterface
    interface Landed {
        void at(Optional<Aim.Met> met, Vec3 point);
    }

    /** Which bolt of which press it is, as its caster's client counts them; 0 and 0 for one no press let go. */
    public record Press(int number, int nth) {
        static final Press NONE = new Press(0, 0);
    }

    private static final EntityDataAccessor<ItemStack> ITEM = SynchedEntityData.defineId(SpellBolt.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<Integer> COLOUR = SynchedEntityData.defineId(SpellBolt.class, EntityDataSerializers.INT);
    /** Its staff's wood's colour, 0 for none ({@link Shows.Hues}). */
    private static final EntityDataAccessor<Integer> WOOD = SynchedEntityData.defineId(SpellBolt.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> FALLS = SynchedEntityData.defineId(SpellBolt.class, EntityDataSerializers.BOOLEAN);
    /** Its spell, by whose look a client shows it; empty for a bolt of no spell's. */
    private static final EntityDataAccessor<String> SPELL = SynchedEntityData.defineId(SpellBolt.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> PRESS = SynchedEntityData.defineId(SpellBolt.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> NTH = SynchedEntityData.defineId(SpellBolt.class, EntityDataSerializers.INT);
    /** Its caster's as it left them, by which its gem is drawn ({@link Shows#size}); its trail and what it strikes don't ask. */
    private static final EntityDataAccessor<Float> SIZE = SynchedEntityData.defineId(SpellBolt.class, EntityDataSerializers.FLOAT);
    /** An arrow's, in blocks a tick each tick. */
    static final double GRAVITY = 0.05;
    /** A bolt that gets nowhere (turned round and round, or with no speed) ends all the same. */
    private static final int LIFE = 200;

    private @Nullable Landed landed;
    /** Server: those of its spell as cast. */
    private Set<ResourceLocation> elements = Set.of();
    private Look.@Nullable Cue flies;
    /** Client: whether the client itself drew it at a press, and moves it. */
    private boolean drawn;
    private double left;
    private int through;
    private boolean metAny;
    /** Whom it has passed or struck: nobody twice. */
    private final Set<UUID> met = new HashSet<>();

    public SpellBolt(final EntityType<? extends SpellBolt> type, final Level level) {
        super(type, level);
        noPhysics = true;
    }

    /** Client: one drawn at its caster's press, which the client moves; the server knows nothing of it. */
    public static SpellBolt drawn(final Level level, final Entity by, final Vec3 from, final Vec3 way, final boolean falls, final ItemStack looks, final Shows.Hues hues, final ResourceLocation spell) {
        final SpellBolt b = new SpellBolt(CantripEntities.BOLT.get(), level);
        b.drawn = true;
        b.setPos(from);
        b.setDeltaMovement(way);
        b.look(looks, hues, falls, Optional.of(spell), by);
        b.updateRotation();
        return b;
    }

    private void look(final ItemStack looks, final Shows.Hues hues, final boolean falls, final Optional<ResourceLocation> spell, final @Nullable Entity by) {
        entityData.set(ITEM, looks);
        entityData.set(COLOUR, hues.gem());
        entityData.set(WOOD, hues.wood());
        entityData.set(FALLS, falls);
        entityData.set(SPELL, spell.map(ResourceLocation::toString).orElse(""));
        entityData.set(SIZE, (float) Shows.size(by));
    }

    /** Server: sets it off. */
    void launch(final @Nullable Entity shooter, final Press by, final Vec3 from, final Vec3 dir, final double speed, final double range, final boolean falls, final int pierce,
            final ItemStack looks, final Shows.Hues hues, final Optional<ResourceLocation> spell, final List<ResourceLocation> of, final Landed to) {
        setOwner(shooter);
        setPos(from);
        setDeltaMovement(dir.scale(speed));
        look(looks, hues, falls, spell, shooter);
        entityData.set(PRESS, by.number());
        entityData.set(NTH, by.nth());
        left = range;
        through = pierce;
        landed = to;
        elements = Set.copyOf(of);
        updateRotation();
    }

    /** Server: whom it goes through, as if it had passed them already. */
    void passes(final Set<UUID> whom) {
        met.addAll(whom);
    }

    @Override
    protected void defineSynchedData(final SynchedEntityData.Builder b) {
        b.define(ITEM, ItemStack.EMPTY);
        b.define(COLOUR, 0xFFFFFF);
        b.define(WOOD, 0);
        b.define(FALLS, false);
        b.define(SPELL, "");
        b.define(PRESS, Press.NONE.number());
        b.define(NTH, Press.NONE.nth());
        b.define(SIZE, 1F);
    }

    @Override
    public ItemStack getItem() {
        return entityData.get(ITEM);
    }

    public Shows.Hues hues() {
        return new Shows.Hues(entityData.get(COLOUR), entityData.get(WOOD));
    }

    /** What its gem's size is multiplied by. */
    public float size() {
        return entityData.get(SIZE);
    }

    /** Its spell's ID; the empty one's for a bolt of no spell's, which is nobody's. */
    public ResourceLocation spell() {
        return ResourceLocation.parse(entityData.get(SPELL));
    }

    Set<ResourceLocation> elements() {
        return elements;
    }

    /** Whether it is this one's, by ID: after a respawn the player is another object, and the game finds no owner. */
    public boolean by(final @Nullable Entity who) {
        return who != null && ownedBy(who);
    }

    public Press press() {
        return new Press(entityData.get(PRESS), entityData.get(NTH));
    }

    @Override
    protected double getDefaultGravity() {
        return entityData.get(FALLS) ? GRAVITY : 0;
    }

    @Override
    public void tick() {
        super.tick();
        step();
    }

    /** One tick's way. */
    void step() {
        if (isRemoved()) return;
        if (!level().isClientSide) {
            if (landed == null || tickCount > LIFE) {                                     // none of ours made it, or it goes nowhere
                end(position());
                return;
            }
            travel();
        } else if (!drawn) {
            final Vec3 to = position().add(getDeltaMovement());
            setPos(Aim.clear(level(), position(), to) ? to : Aim.toBlock(level(), position(), getDeltaMovement().normalize(), getDeltaMovement().length()).at());
        }
        applyGravity();
        updateRotation();
        if (level().isClientSide && !Shows.covered(this) && !shownByItsOwn()) {
            level().addParticle(new DustParticleOptions(Vec3.fromRGB24(hues().gem()).toVector3f(), 0.7F), getX(), getY() + 0.1 * size(), getZ(), 0, 0, 0);
        }
    }

    /** Client: whether its spell's look has an effect for its way, begun with the bolt's first tick here. */
    private boolean shownByItsOwn() {
        if (flies == null) {
            flies = CantripItems.sentParts().look(spell()).cue(Look.Moment.TRAVEL);
            Shows.follow(this, flies, hues(), 1, EffectRun.MAX_TICKS);
        }
        return flies.effect().isPresent();
    }

    private void travel() {
        final double way = Math.min(left, getDeltaMovement().length());
        if (way < 1.0E-4) {
            end(position());
            return;
        }
        final Vec3 from = position();
        final Vec3 dir = getDeltaMovement().normalize();
        final Aim.Ray wall = Aim.toBlock(level(), from, dir, way);
        for (final Aim.Met m : Aim.along(level(), getOwner(), from, wall.at(), Aim.ASSIST)) {
            if (!met.add(m.creature().getUUID())) continue;
            final Vec3 at = from.add(dir.scale(m.distance()));
            final EntityHitResult hit = new EntityHitResult(m.part() != null ? m.part() : m.creature(), at);
            if (EventHooks.onProjectileImpact(this, hit)) continue;                       // dodged: it flies on
            final ProjectileDeflection turned = hit.getEntity().deflection(this);
            if (turned != ProjectileDeflection.NONE) {
                setPos(at);
                final Entity shooter = getOwner();
                deflect(turned, hit.getEntity(), shooter, false);
                return;
            }
            final Optional<Vec3> aside = Cantrip.worlds().at((ServerLevel) level()).behaves.bolt(m.creature(), this, dir);
            if (aside.isPresent()) {
                setPos(at);
                left -= m.distance();
                setDeltaMovement(aside.get().normalize().scale(getDeltaMovement().length()));
                hasImpulse = true;                                                        // else its new way is told only now and then
                hurtMarked = true;                                                        // and in its first tick not even so
                return;
            }
            metAny = true;
            setPos(at);
            if (landed != null) landed.at(Optional.of(m), at);
            if (isRemoved()) return;
            if (through-- <= 0) {
                discard();
                return;
            }
        }
        setPos(wall.at());
        left -= way;
        if (wall.block().isPresent()) {
            if (!EventHooks.onProjectileImpact(this, wall.block().get())) onHitBlock(wall.block().get());
            end(wall.centre());   // off the face: in it, what it lays there would lie in the wall
        } else if (left <= 1.0E-4) end(wall.at());
        else if (!((ServerLevel) level()).isPositionEntityTicking(blockPosition())) discard();   // it would hang there, and fly on once somebody came near
    }

    /** It is over; where it met nobody, that place is where it landed. */
    private void end(final Vec3 at) {
        final Landed to = landed;
        landed = null;
        discard();
        if (to != null && !metAny) to.at(Optional.empty(), at);
    }

    /** Seen as far as a bolt flies: by its size it would vanish at 24 blocks. */
    @Override
    public boolean shouldRenderAtSqrDistance(final double distance) {
        return distance < 128 * 128;
    }

    @Override
    public boolean isOnFire() {
        return false;
    }
}
