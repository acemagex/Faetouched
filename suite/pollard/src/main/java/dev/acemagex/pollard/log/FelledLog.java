package dev.acemagex.pollard.log;

import dev.acemagex.pollard.rules.Soundness;
import dev.acemagex.pollard.rules.Split;
import dev.acemagex.pollard.rules.Timber;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockCollisions;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.entity.PartEntity;
import org.jetbrains.annotations.Nullable;

/**
 * A felled tree's wood lying on the ground: solid to walk on, saved with the world, and there until somebody works it up or
 * chops it to pieces. It stands at the middle of its butt, at the height of its underside, and is touched and walked on by a
 * few boxes along its stem. Lying still it only looks now and then whether something still bears it.
 *
 * <p>While somebody moves it ({@link Carriers}) it is the same thing in the same level still, and goes where they go: nothing
 * can touch it, and who holds it is never saved. So whatever becomes of them, there is one log, and it lies where they were.
 */
public final class FelledLog extends Entity {

    /** How many boxes its stem is made of, at most. */
    static final int BOLES = 4;

    private static final EntityDataAccessor<CompoundTag> TIMBER = SynchedEntityData.defineId(FelledLog.class, EntityDataSerializers.COMPOUND_TAG);
    /** Who holds it, by the number the game gives an entity while it is loaded; 0 while it lies. */
    private static final EntityDataAccessor<Integer> HOLDER = SynchedEntityData.defineId(FelledLog.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Byte> GRIP = SynchedEntityData.defineId(FelledLog.class, EntityDataSerializers.BYTE);
    private static final String WOOD = "timber";
    private static final String CHOPPED = "chopped";
    /** The ticks between two looks at what bears it. */
    private static final int LOOKS = 20;
    private static final double GRAVITY = 0.04;
    private static final double FASTEST = 2;
    /** Less than this it does not count as falling, or as moved. */
    private static final double A_HAIR = 1e-3;
    /** The game's own allowance between two things that touch: more, and what bears the log would be let through. */
    private static final double TOUCHING = 1e-7;
    /** From how far it is drawn, in blocks, at the game's own distance for entities. */
    private static final double SEEN = 96;
    /** How far a log that is held may be drawn from the line between whoever holds it and where it is, and one on a shoulder by its length more. */
    private static final double ABOUT = 4;
    private static final AABB NOWHERE = new AABB(Vec3.ZERO, Vec3.ZERO);

    private final Bole[] boles = new Bole[BOLES];
    @Nullable
    private Timber timber;
    private AABB whole = NOWHERE;
    private double falls;
    /** The share of the blows that take it to pieces that it has had, 0 to 1. */
    private double chopped;
    /** On a client, while it is held: where it goes to, and in how many ticks it is there. */
    private Vec3 goes = Vec3.ZERO;
    private int steps;

    public FelledLog(final EntityType<? extends FelledLog> type, final Level level) {
        super(type, level);
        for (int i = 0; i < BOLES; i++) boles[i] = new Bole(this);
        // the boxes go by the numbers after the log's own, on both sides, so a click on one is understood (as with the dragon)
        setId(ENTITY_COUNTER.getAndAdd(BOLES + 1) + 1);
    }

    @Override
    public void setId(final int id) {
        super.setId(id);
        if (boles != null) for (int i = 0; i < BOLES; i++) boles[i].setId(id + i + 1);
    }

    // ---- its wood --------------------------------------------------------------------------------------------------------

    /** Its wood; none before a client has heard of it. */
    public Optional<Timber> timber() {
        return Optional.ofNullable(timber);
    }

    void timber(final Timber wood) {
        entityData.set(TIMBER, wood.write());
    }

    @Override
    protected void defineSynchedData(final SynchedEntityData.Builder builder) {
        builder.define(TIMBER, new CompoundTag());
        builder.define(HOLDER, 0);
        builder.define(GRIP, (byte) 0);
    }

    @Override
    public void onSyncedDataUpdated(final EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (HOLDER.equals(key)) {
            for (final Bole bole : boles) bole.blocksBuilding = !held();
            // let go it is where the server says, and not on the way there: it is walked on
            if (!held() && steps > 0) setPos(goes);
            steps = 0;
        }
        if (!TIMBER.equals(key)) return;
        timber = Timber.read(entityData.get(TIMBER)).orElse(null);
        whole = timber == null ? NOWHERE : timber.whole();
        final List<AABB> lie = timber == null ? List.of() : timber.boxes(BOLES);
        for (int i = 0; i < BOLES; i++) boles[i].lies = i < lie.size() ? lie.get(i) : null;
        place();
    }

    @Override
    protected void addAdditionalSaveData(final CompoundTag tag) {
        // read back, nobody holds it: so it is written as it would lie, were it let go now, and not where it is held
        final Optional<Landing.Spot> spot = level().isClientSide || !held() ? Optional.empty() : Carriers.spot(this);
        if (timber != null) tag.put(WOOD, spot.map(Landing.Spot::timber).orElse(timber).write());
        tag.putDouble(CHOPPED, chopped);
        spot.ifPresent(lies -> tag.put("Pos", newDoubleList(lies.at().x, lies.at().y, lies.at().z)));
    }

    @Override
    protected void readAdditionalSaveData(final CompoundTag tag) {
        Timber.read(tag.getCompound(WOOD)).ifPresent(this::timber);
        chopped = tag.getDouble(CHOPPED);
    }

    /** A blow struck into it, as a share of what it holds out against; true when it comes apart. */
    boolean chopped(final double share) {
        chopped += share;
        return chopped >= 1;
    }

    /** One of its limbs comes off, and its wood drops where it was cut. */
    void limb(final Timber.Cut cut, final int limb, final ItemStack tool) {
        if (timber == null || !(level() instanceof ServerLevel level)) return;
        final Timber was = timber;
        final Vec3 at = position().add(was.lying(cut.at()));
        timber(was.without(limb));
        Logs.drop(level, was, was.off(limb), at, tool);
        Handling.splinters(level, was, at);
    }

    /** It is cut in two so many blocks from its butt: this goes on as the butt, and the rest lies on where it is as a log of its own. */
    void buck(final Timber.Cut cut, final int up) {
        if (timber == null || !(level() instanceof ServerLevel level)) return;
        final FelledLog rest = Logs.FELLED_LOG.get().create(level);
        if (rest == null) return;
        final Timber was = timber;
        final Vec3 at = position();
        final Timber butt = was.below(up);
        final Timber top = was.above(up);
        rest.chopped = chopped;
        rest.timber(top);
        rest.setPos(at.add(was.offset(up)));
        timber(butt);
        setPos(at.add(0, was.rests() - butt.rests(), 0));
        if (!level.addFreshEntity(rest)) Logs.drop(level, top, top.wood(), rest.position(), ItemStack.EMPTY);
        Handling.splinters(level, was, at.add(was.lying(cut.at())));
    }

    /** It is split along its grain: what it is split into drops, and the wood that is left over, and nothing of it lies on. */
    void split(final Timber.Cut cut, final Split into, final ItemStack tool) {
        if (timber == null || !(level() instanceof ServerLevel level)) return;
        final Vec3 at = position().add(timber.lying(cut.at()));
        final Timber.Riven riven = Logs.riven(level, timber, into, tool);
        Logs.drop(level, timber, timber.wood(), riven, into.stacks(riven.pieces()), at, tool);
        Handling.splinters(level, timber, at);
        discard();
    }

    // ---- in somebody's hands ---------------------------------------------------------------------------------------------

    /** Whether somebody is moving it. */
    public boolean held() {
        return entityData.get(HOLDER) != 0;
    }

    /** Whoever moves it, where this side knows them. */
    @Nullable
    public Entity holder() {
        return held() ? level().getEntity(entityData.get(HOLDER)) : null;
    }

    public Grip grip() {
        return Grip.values()[entityData.get(GRIP)];
    }

    void take(final Entity by, final Grip grip) {
        entityData.set(GRIP, (byte) grip.ordinal());
        entityData.set(HOLDER, by.getId());
    }

    /** It is moved along with whoever holds it. */
    void carry(final Vec3 at) {
        // the clients hear of it at once and not only now and then
        if (at.distanceToSqr(position()) > A_HAIR * A_HAIR) hasImpulse = true;
        setPos(at);
    }

    /** It is let go, and lies here as this wood does: the same wood, turned. */
    void lay(final Timber turned, final Vec3 at) {
        timber(turned);
        setPos(at);
        entityData.set(HOLDER, 0);
        entityData.set(GRIP, (byte) Grip.NONE.ordinal());
        // it looks at once whether something bears it
        falls = A_HAIR;
        hasImpulse = true;
    }

    /** While it is held a client moves it there over a few ticks, or its end would jerk each time the server's word comes. */
    @Override
    public void lerpTo(final double x, final double y, final double z, final float yaw, final float pitch, final int ticks) {
        if (!held()) {
            super.lerpTo(x, y, z, yaw, pitch, ticks);
            return;
        }
        goes = new Vec3(x, y, z);
        steps = ticks;
    }

    // ---- where it lies ---------------------------------------------------------------------------------------------------

    @Override
    public void setPos(final double x, final double y, final double z) {
        super.setPos(x, y, z);
        place();
    }

    private void place() {
        // the game places an entity before its own constructor has made the boxes
        if (boles != null) for (final Bole bole : boles) if (bole != null) bole.follow();
    }

    /** Whether there is room for it where it is: nothing solid but leaves, and no other log. */
    boolean fits() {
        return timber == null || fits(timber, position());
    }

    /** The same for this wood here. */
    boolean fits(final Timber wood, final Vec3 at) {
        for (final AABB box : wood.boxes(BOLES)) if (!solid(box.move(at).deflate(TOUCHING)).isEmpty()) return false;
        return true;
    }

    /** Whether all the ground it lies on is loaded. */
    private boolean loaded() {
        return loaded(whole.move(position()));
    }

    boolean loaded(final AABB on) {
        // by columns: asked by places, the game says no wherever there is no building, and what lies under the world would hang there
        return level().hasChunksAt(Mth.floor(on.minX), Mth.floor(on.minZ), Mth.floor(on.maxX), Mth.floor(on.maxZ));
    }

    private List<VoxelShape> solid(final AABB box) {
        final List<VoxelShape> out = new ArrayList<>(level().getEntityCollisions(this, box));
        new BlockCollisions<VoxelShape>(level(), this, box, false, (pos, shape) -> level().getBlockState(pos).is(BlockTags.LEAVES) ? Shapes.empty() : shape).forEachRemaining(shape -> {
            if (!shape.isEmpty()) out.add(shape);
        });
        return out;
    }

    /** Nothing but another log bears it or is in its way: creatures are not. */
    @Override
    public boolean canCollideWith(final Entity other) {
        return other instanceof Bole bole && bole.getParent() != this && bole.canBeCollidedWith();
    }

    @Override
    public void tick() {
        if (level().isClientSide) {
            if (steps > 0) setPos(position().lerp(goes, 1.0 / steps--));
            return;
        }
        if (timber == null) {
            discard();
            return;
        }
        // whoever holds it moves it
        if (held()) return;
        if (falls > 0 || tickCount <= 1 || (tickCount + getId()) % LOOKS == 0) settle();
        checkBelowWorld();
    }

    private void settle() {
        if (!loaded()) return;
        final double want = Math.min(FASTEST, falls + GRAVITY);
        double down = want;
        for (final Bole bole : boles) {
            if (bole.lies == null) continue;
            final AABB box = bole.getBoundingBox();
            down = -Shapes.collide(Direction.Axis.Y, box, solid(box.expandTowards(0, -down, 0)), -down);
        }
        falls = down < want - A_HAIR ? 0 : want;
        if (down < A_HAIR) return;
        setPos(getX(), getY() - down, getZ());
        hasImpulse = true;
    }

    // ---- as the game sees it ---------------------------------------------------------------------------------------------

    @Override
    public boolean isMultipartEntity() {
        return true;
    }

    @Override
    public PartEntity<?>[] getParts() {
        return boles;
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        final Entity by = holder();
        return by == null ? whole.move(position()) : new AABB(position(), by.position()).inflate(ABOUT + (timber == null || grip() != Grip.SHOULDER ? 0 : timber.length()));
    }

    /** All of it is drawn as light as it is at this one place. Pulled that is where its holder's eyes are: its own is its far end, which may be in a block it goes through, and there it is dark. */
    @Override
    public Vec3 getLightProbePosition(final float partialTick) {
        final Entity by = holder();
        return by == null || grip() == Grip.SHOULDER ? super.getLightProbePosition(partialTick) : by.getLightProbePosition(partialTick);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(final double far) {
        final double most = SEEN * getViewScale();
        return far < most * most;
    }

    @Override
    public PushReaction getPistonPushReaction() {
        return PushReaction.IGNORE;
    }

    @Override
    public boolean ignoreExplosion(final Explosion explosion) {
        return true;
    }

    /** What it is called says how well its tree was felled, wherever something tells what one looks at. */
    @Override
    protected Component getTypeName() {
        return switch (timber == null ? Soundness.PLAIN : timber.soundness()) {
            case PLAIN -> super.getTypeName();
            case SOUND -> Component.translatable("pollard.log.sound");
            case CLEAR -> Component.translatable("pollard.log.clear");
        };
    }

    // ---- hands on it -----------------------------------------------------------------------------------------------------

    /** With an axe and sneaking, work on it is begun or gone on with. The server decides; the client only keeps the click from doing something else as well. */
    private InteractionResult touched(final Player player, final InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || timber == null) return InteractionResult.PASS;
        final Vec3 on = position().add(whole.getCenter().x, whole.maxY, whole.getCenter().z);
        if (player instanceof ServerPlayer there) return Carriers.again(there) || Carriers.put(there, on) || Carriers.take(this, there) || Handling.begin(this, there) ? InteractionResult.CONSUME : InteractionResult.PASS;
        return player.isSecondaryUseActive() && (Carriers.meant(player, true) || player.getMainHandItem().is(ItemTags.AXES)) ? InteractionResult.SUCCESS : InteractionResult.PASS;
    }

    /** One of the boxes along its stem: what is walked on, looked at, clicked and struck. All of it is the log's. */
    public static final class Bole extends PartEntity<FelledLog> {

        /** Where it lies from the log's own place; none when the log is too short to need it. */
        @Nullable
        private AABB lies;

        private Bole(final FelledLog log) {
            super(log);
            // no block is set down inside it
            blocksBuilding = true;
            follow();
        }

        private void follow() {
            final Vec3 at = getParent().position();
            final AABB box = lies == null ? new AABB(at, at) : lies.move(at);
            setPosRaw(box.getCenter().x, box.minY, box.getCenter().z);
            setOldPosAndRot();
            setBoundingBox(box);
        }

        /** The log's: whoever asks by what is touched, claims on it and work on it, finds the log. */
        @Override
        public UUID getUUID() {
            // asked by listeners before this box knows its log
            final FelledLog log = getParent();
            return log == null ? super.getUUID() : log.getUUID();
        }

        @Override
        public boolean is(final Entity other) {
            return this == other || getParent() == other;
        }

        @Override
        public boolean isPickable() {
            return lies != null && !getParent().held();
        }

        @Override
        public boolean canBeCollidedWith() {
            return lies != null && !getParent().isRemoved() && !getParent().held();
        }

        @Override
        public InteractionResult interact(final Player player, final InteractionHand hand) {
            return getParent().touched(player, hand);
        }

        /** A blow is the axe's to answer for, and nothing of the game's own way of hurting comes after it. */
        @Override
        public boolean skipAttackInteraction(final Entity by) {
            if (by instanceof ServerPlayer player) Handling.strike(getParent(), player);
            return true;
        }

        @Override
        public PushReaction getPistonPushReaction() {
            return PushReaction.IGNORE;
        }

        @Override
        public boolean ignoreExplosion(final Explosion explosion) {
            return true;
        }

        @Override
        public boolean shouldBeSaved() {
            return false;
        }

        @Override
        protected void defineSynchedData(final SynchedEntityData.Builder builder) {
        }

        @Override
        protected void readAdditionalSaveData(final CompoundTag tag) {
        }

        @Override
        protected void addAdditionalSaveData(final CompoundTag tag) {
        }
    }
}
