package dev.acemagex.trellis.core.world;

import dev.acemagex.trellis.core.rules.DamageRule;
import dev.acemagex.trellis.core.rules.Defs.PestType;
import dev.acemagex.trellis.core.rules.GardenAct;
import dev.acemagex.trellis.core.rules.GardenSession;
import dev.acemagex.trellis.core.rules.Kinds.Mode;
import dev.acemagex.trellis.core.rules.Kinds.Movement;
import dev.acemagex.trellis.core.rules.Kinds.Pattern;
import dev.acemagex.trellis.core.rules.PestState;
import dev.acemagex.trellis.core.rules.Tile;
import java.util.EnumSet;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * A pest: Trellis's own entity, one Java class per movement, its type's numbers from data (the contract's "Pests"). Its
 * health is the rules'; the entity only moves, reports and filters damage. Not a monster (peaceful keeps it), no drops,
 * no despawning, never saved with its chunk: the host makes it again from the rules' state when the chunk loads.
 */
public abstract class PestEntity extends PathfinderMob {

    /** Its type's data ID, for the client that draws it by it. */
    private static final EntityDataAccessor<String> KIND = SynchedEntityData.defineId(PestEntity.class, EntityDataSerializers.STRING);

    private Board board;
    /** The speed probe's entity (test switch only): bound to no board, moved only by vanilla's navigation. */
    boolean probe;
    /** How many times the goal has started a path: a goal that restarts paths too often would show here (test readout). */
    static int pathsStarted;
    private PestType def;

    protected PestEntity(final EntityType<? extends PestEntity> t, final Level level) {
        super(t, level);
        setPersistenceRequired();
    }

    /** How often any pest has set out since the server started: once a look while its plant is out of reach. For the test host's rows. */
    public static int pathsStarted() {
        return pathsStarted;
    }

    public static AttributeSupplier.Builder attributes() {
        // follow range 40: a path across a 26 x 26 board's diagonal (about 37 blocks); vanilla's default 16 refuses it
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.MOVEMENT_SPEED, WALK_ATTRIBUTE).add(Attributes.FLYING_SPEED, FLY_ATTRIBUTE)
                .add(Attributes.FOLLOW_RANGE, 40);
    }

    void bind(final Board to, final String typeId, final PestType pt) {
        board = to;
        entityData.set(KIND, typeId);
        def = pt;
    }

    @Override
    protected void defineSynchedData(final SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(KIND, "");
    }

    /** Its type's data ID; either side. */
    public String kind() {
        return entityData.get(KIND);
    }

    @Override
    protected SoundEvent getHurtSound(final DamageSource source) {
        return TileEffect.Sounds.PEST_HIT.get();
    }

    /** What the rules know of it; empty too while its garden cannot be read. */
    Optional<PestState> state() {
        return board == null ? Optional.empty() : board.play().flatMap(s -> s.pest(getUUID()));
    }

    /** Its garden is over, or is there to be read and does not know it. A garden that cannot be read now keeps it, still. */
    private boolean stray() {
        if (board == null) return true;
        final Optional<GardenSession> s = board.play();
        return s.isPresent() ? s.get().pest(getUUID()).isEmpty() : board.gone();
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(1, new PestGoal(this));
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) return;
        // a pest whose board ended, or that the rules no longer keep, goes (G7)
        if (tickCount > 5 && !probe && stray()) discard();
    }

    /** The filter: only a holder's attack with the gardening tool in its fist mode hits; /kill and the void remove. */
    @Override
    public boolean hurt(final DamageSource source, final float amount) {
        if (level().isClientSide) return false;
        final String damageType = source.typeHolder().unwrapKey().map(k -> k.location().toString()).orElse("");
        final Player player = source.getDirectEntity() instanceof Player p ? p : null;
        final boolean fist = player != null && player.getMainHandItem().getItem() instanceof GardeningTool
                && GardeningTool.mode(player.getMainHandItem()) == Mode.FIST;
        final boolean holder = player != null && board != null && board.play().isPresent() && board.holds(player);
        switch (DamageRule.of(damageType, player != null, fist, holder)) {
            case HIT -> {
                final int before = state().map(PestState::health).orElse(0);
                if (player instanceof ServerPlayer p) board.act(p, new GardenAct.HitPest(getUUID()));
                // the rules took it: red for a moment, and its sound, as vanilla shows a hit, though its own health is untouched
                if (!isRemoved() && state().map(PestState::health).orElse(0) < before) {
                    level().broadcastDamageEvent(this, source);
                    playHurtSound(source);
                }
                return false;
            }
            case REMOVE -> {
                // not heard while nobody holds the garden: the pest is then made again when somebody takes it up
                if (board != null && board.play().isPresent()) board.report(getUUID(), new PestState.Report.Gone());
                discard();
                return true;
            }
            default -> {
                return false;
            }
        }
    }

    @Override
    public boolean removeWhenFarAway(final double distance) {
        return false;
    }

    @Override
    protected boolean shouldDropLoot() {
        return false;
    }

    /** Nothing shoves it, and no boat or cart takes it up: they ask this first. */
    @Override
    public boolean isPushable() {
        return false;
    }

    /** A garden's pest stays in it: no lead holds it. */
    @Override
    public boolean canBeLeashed() {
        return false;
    }

    /** The navigation modifier that makes this pest travel at its data's blocks a second, times factor. */
    double speedModifier(final double factor) {
        if (def == null) {
            return factor;
        }
        return modifierFor(def.movement(), def.speed() * factor);
    }

    static final double WALK_ATTRIBUTE = 0.25;
    static final double FLY_ATTRIBUTE = 0.4;
    /**
     * Above this a flier's input passes length 1 and vanilla normalises it: FlyingMoveControl sets both the forward and
     * the vertical input to s, and LivingEntity.aiStep damps only the forward one by 0.98, so the length is
     * s x sqrt(1 + 0.98^2) (1.786 here; the cap is then 3.11 blocks a second, as measured).
     */
    static final double FLY_MAX_MODIFIER = 1 / (Math.sqrt(1 + 0.98 * 0.98) * FLY_ATTRIBUTE);

    /**
     * Vanilla's own relation between a mob's navigation modifier and its steady speed (B-163, measured on a dry, flat run).
     * The move control sets speed s = attribute x modifier, and Mob.setSpeed also sets the forward input to s, so on
     * the ground each tick adds 0.98 s x s x (0.216 / f^3) and keeps (f x 0.91) of the motion, f = 0.6 on grass and soil:
     * blocks a second = 20 x 0.98 s^2 / 0.454, square in the modifier (measured 0.675, 2.698, 10.79 at 0.5, 1, 2).
     * In the air each tick adds 0.02 x 0.98 s and keeps 0.91: blocks a second = 20 x 0.0196 s / 0.09, linear
     * (measured 0.865, 1.73 at 0.5, 1) up to FLY_MAX_MODIFIER, 3.11 blocks a second, past which it stops rising.
     */
    static double modifierFor(final Movement movement, final double blocksPerSecond) {
        final double perTick = blocksPerSecond / 20;
        if (movement == Movement.FLYING) {
            return Math.min(perTick * 0.09 / 0.0196 / FLY_ATTRIBUTE, FLY_MAX_MODIFIER);
        }
        final double f = 0.6;
        final double keep = f * 0.91;
        final double s = Math.sqrt(perTick * (1 - keep) / (0.98 * (0.21600002 / (f * f * f))));
        return s / WALK_ATTRIBUTE;
    }

    /** Goes for the nearest plant (a swarm: the plant nearest its centre) and reports; flees a near player first; stands still while the plot is unheld (C5). */
    static final class PestGoal extends Goal {
        /** Game ticks between two looks about. A look may find a path, so it comes once a second and no more often. */
        private static final int LOOK_EVERY = 20;
        private final PestEntity pest;
        private int wait;

        PestGoal(final PestEntity pest) {
            this.pest = pest;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return true;
        }

        @Override
        public void tick() {
            final Board h = pest.board;
            if (h == null) return;
            final PathNavigation nav = pest.getNavigation();
            final Optional<GardenSession> play = h.play();
            if (play.isEmpty() || !h.held()) {
                nav.stop();
                return;
            }
            if (--wait > 0) return;
            // vanilla ticks a running goal every other tick only
            wait = adjustedTickDelay(LOOK_EVERY);
            final GardenSession s = play.get();
            final BoardWorld w = h.world();
            final BlockPos origin = w.origin();
            final Optional<PestState> st = s.pest(pest.getUUID());
            if (st.isEmpty()) return;
            final double bx = pest.getX() - origin.getX() - 0.5;
            final double bz = pest.getZ() - origin.getZ() - 0.5;
            h.report(pest.getUUID(), new PestState.Report.At(bx, bz));
            if (pest.def != null && pest.def.pattern() == Pattern.FLEE) {
                final Player near = pest.level().getNearestPlayer(pest, 3);
                Vec3 from = near != null ? near.position() : null;
                // the test host's lure stands in for a player on a headless server (test switch only)
                final Vec3 lure = h.lure();
                if (from == null && lure != null && pest.position().distanceTo(lure) <= 3) from = lure;
                if (from != null) {
                    leave(h, st.get());
                    // away from the player, to an interior tile: a fleeing pest never leaves its board
                    final Vec3 away = pest.position().subtract(from).normalize().scale(4);
                    final double tx = clamp(bx + away.x, 1, w.width() - 2);
                    final double tz = clamp(bz + away.z, 1, w.depth() - 2);
                    pathsStarted++;
                    nav.moveTo(origin.getX() + tx + 0.5, origin.getY() + 1, origin.getZ() + tz + 0.5, pest.speedModifier(1.5));
                    return;
                }
            }
            // where the pest looks for its plant from: itself, or, for a swarm, the swarm's centre, so the swarm goes for
            // one plant together instead of pulling apart towards each member's nearest
            double fromX = bx;
            double fromZ = bz;
            if (pest.def != null && pest.def.pattern() == Pattern.SWARM) {
                // a swarm keeps within 2 blocks of its centre: the mean of the pests of its type on this board
                double sx = 0;
                double sz = 0;
                int n = 0;
                for (final PestState o : s.pests()) {
                    if (!o.type().equals(st.get().type())) continue;
                    sx += o.x();
                    sz += o.z();
                    n++;
                }
                if (n > 1 && Math.hypot(sx / n - bx, sz / n - bz) > 2) {
                    leave(h, st.get());
                    pathsStarted++;
                    nav.moveTo(origin.getX() + sx / n + 0.5, origin.getY() + 1, origin.getZ() + sz / n + 0.5, pest.speedModifier(1));
                    return;
                }
                if (n > 1) {
                    fromX = sx / n;
                    fromZ = sz / n;
                }
            }
            final Optional<Tile> target = s.nearestPlant(fromX, fromZ);
            if (target.isEmpty()) {
                nav.stop();
                return;
            }
            final Tile t = target.get();
            final double d = Math.hypot(t.x() - bx, t.z() - bz);
            // a plant stands in its tile, so the path ends on the tile beside it, and vanilla counts a waypoint reached
            // up to its tolerance short of the node (0.75 - width / 2 for a narrow mob): beside it, plus that tolerance
            final double wide = pest.getBbWidth();
            final double reach = 1 + (wide > 0.75 ? wide / 2 : 0.75 - wide / 2) + 0.05;
            if (d <= reach) {
                nav.stop();
                if (!t.equals(st.get().eating())) {
                    // a burrowing pest surfaces beside its plant to eat (the rules mark it above ground)
                    h.report(pest.getUUID(), new PestState.Report.Eating(t));
                    pest.setInvisible(false);
                }
                return;
            }
            leave(h, st.get());
            final BlockPos goal = w.ground(t).above();
            pathsStarted++;
            nav.moveTo(goal.getX() + 0.5, goal.getY(), goal.getZ() + 0.5, pest.speedModifier(1));
        }

        /**
         * Every move away from a plant, whichever pattern makes it (fleeing, keeping with a swarm, going for another
         * plant): the meal stops, and a burrowing pest goes back under ground, unseen and not to be hit.
         */
        private void leave(final Board h, final PestState st) {
            if (st.eating() != null) h.report(pest.getUUID(), new PestState.Report.StoppedEating());
            if (pest instanceof Burrowing && !st.under()) {
                h.report(pest.getUUID(), new PestState.Report.Burrowed());
                pest.setInvisible(true);
            }
        }

        private static double clamp(final double v, final double lo, final double hi) {
            return Math.max(lo, Math.min(hi, v));
        }
    }

    /** {@code trellis:walking_pest}: easy pests, and walking swarms. */
    public static final class Walking extends PestEntity {
        public Walking(final EntityType<? extends PestEntity> t, final Level level) {
            super(t, level);
        }
    }

    /** {@code trellis:flying_pest}: the medium pests (the author: "Flying pests are medium pests."). */
    public static final class Flying extends PestEntity {
        public Flying(final EntityType<? extends PestEntity> t, final Level level) {
            super(t, level);
            moveControl = new FlyingMoveControl(this, 10, true);
            setNoGravity(true);
        }

        @Override
        protected PathNavigation createNavigation(final Level level) {
            final FlyingPathNavigation n = new FlyingPathNavigation(this, level);
            n.setCanOpenDoors(false);
            n.setCanFloat(true);
            return n;
        }
    }

    /**
     * {@code trellis:burrowing_pest}: the hard pests ("Burrowing pests are hard."). Under ground it is unseen and the rules
     * refuse a hit; it surfaces beside its plant to eat.
     */
    public static final class Burrowing extends PestEntity {
        /** As last ticked; null before the first. */
        private Boolean under;

        public Burrowing(final EntityType<? extends PestEntity> t, final Level level) {
            super(t, level);
        }

        @Override
        public boolean isPickable() {
            // a client's pest knows no garden, and it is there that a click picks what it hits: there the flag it is sent answers
            return state().map(s -> !s.under()).orElseGet(() -> !isInvisible());
        }

        /**
         * A burrowing pest is unseen exactly while its state is under, set each server tick after vanilla's own: vanilla
         * sets invisibility from potion effects on a new entity's first tick (and whenever its effects change), which
         * undid the spawn's hiding, and the rules send it under when a meal ends. The client gets the synced flag.
         */
        @Override
        public void tick() {
            super.tick();
            if (!(level() instanceof ServerLevel sl) || isRemoved()) return;
            final boolean now = state().map(PestState::under).orElse(false);
            setInvisible(now);
            // the ground stirs where it comes up and where it goes down, never where it travels unseen
            if (under != null && under != now) {
                sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, TrellisRegistry.SOIL.get().defaultBlockState()), getX(), getY() + 0.1, getZ(), 16, 0.3, 0.1, 0.3, 0.05);
            }
            under = now;
        }
    }
}
