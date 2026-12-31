package dev.acemagex.stint.golem;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootTable;

/** A golem's body: it stands where it was woken, moves its arm as its {@link Work} goes on, and shows by its stance why it stands still. A placeholder in look and size. */
public final class Golem extends PathfinderMob {

    private static final EntityDataAccessor<Byte> STANCE = SynchedEntityData.defineId(Golem.class, EntityDataSerializers.BYTE);
    /** What is missing, or what it holds out before a full chest. */
    private static final EntityDataAccessor<ItemStack> SHOWN = SynchedEntityData.defineId(Golem.class, EntityDataSerializers.ITEM_STACK);
    /** Where its chest is. */
    private static final EntityDataAccessor<Direction> TOWARDS = SynchedEntityData.defineId(Golem.class, EntityDataSerializers.DIRECTION);
    private static final byte NODS = 70;
    private static final int NOD_TICKS = 14;
    /** From so far it turns to a player, when it asks for a recording. */
    private static final double SEES = 8;
    /** Degrees a tick. */
    private static final float TURNS = 12;

    private final Work work = new Work(this);
    /** In words, for operators. Not sent to anybody. */
    private Component says = Component.empty();

    // a client's: from which stance to which, since when, and how far its body is turned from its station
    private Fares.Stance stance = Fares.Stance.WORKS;
    private Fares.Stance stanceBefore = Fares.Stance.WORKS;
    private int stanceSince = -100;
    private int nodsSince = -100;
    private float turned;
    private float turnedBefore;

    public Golem(final EntityType<? extends Golem> type, final Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.MOVEMENT_SPEED, 0);
    }

    public Work work() {
        return work;
    }

    /** How it fares in words, for operators; on the server alone. */
    public Component says() {
        return says;
    }

    /** How its work goes: in words for operators, by its body for everybody. */
    void fares(final Fares how, final Direction towards, final ItemStack shown, final Object... args) {
        says = Component.translatable(how.key(), args);
        entityData.set(STANCE, (byte) how.stance().ordinal());
        entityData.set(TOWARDS, towards);
        if (!ItemStack.matches(entityData.get(SHOWN), shown)) entityData.set(SHOWN, shown.copy());
    }

    public Fares.Stance stance() {
        final Fares.Stance[] all = Fares.Stance.values();
        return all[Math.floorMod(entityData.get(STANCE), all.length)];
    }

    /** What is missing from the chest, or what it made and holds; else empty. */
    public ItemStack shown() {
        return entityData.get(SHOWN);
    }

    public Direction towards() {
        return entityData.get(TOWARDS);
    }

    // ---- how a client draws it -------------------------------------------------------------------------------------

    public Fares.Stance stanceBefore() {
        return stanceBefore;
    }

    /** So many ticks it has stood as it stands. */
    public float inStance(final float age) {
        return age - stanceSince;
    }

    /** How far its head is down in a nod, in radians. */
    public float nods(final float age) {
        final float at = (age - nodsSince) / NOD_TICKS;
        return at <= 0 || at >= 1 ? 0 : 0.45F * Mth.sin(at * Mth.PI);
    }

    /** How far its body is turned from its station, in degrees. */
    public float turned(final float partial) {
        return Mth.rotLerp(partial, turnedBefore, turned);
    }

    @Override
    public void onSyncedDataUpdated(final EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (!STANCE.equals(key) || !level().isClientSide || stance() == stance) return;
        stanceBefore = stance;
        stance = stance();
        stanceSince = tickCount;
    }

    @Override
    public void handleEntityEvent(final byte id) {
        if (id == NODS) nodsSince = tickCount;
        else super.handleEntityEvent(id);
    }

    private void turn() {
        turnedBefore = turned;
        final float to = switch (stance()) {
            case SEEKS, HOLDS -> towards().toYRot() - getYRot();
            case ASKS -> {
                final Player near = level().getNearestPlayer(this, SEES);
                yield near == null ? 0 : (float) Math.toDegrees(Math.atan2(getX() - near.getX(), near.getZ() - getZ())) - getYRot();
            }
            default -> 0;
        };
        turned = Mth.wrapDegrees(turned + Mth.clamp(Mth.wrapDegrees(to - turned), -TURNS, TURNS));
    }

    /** Woken by a hearth. */
    void wake(final BlockPos hearth) {
        work.wake(hearth);
    }

    @Override
    protected void defineSynchedData(final SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(STANCE, (byte) 0);
        builder.define(SHOWN, ItemStack.EMPTY);
        builder.define(TOWARDS, Direction.NORTH);
    }

    // ---- its work -------------------------------------------------------------------------------------------------

    @Override
    public void tick() {
        super.tick();
        if (level() instanceof ServerLevel server && isAlive()) work.tick(server);
        else if (level().isClientSide) turn();
    }

    @Override
    public void aiStep() {
        updateSwingTime();
        super.aiStep();
    }

    @Override
    protected InteractionResult mobInteract(final Player player, final InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || !player.mayBuild()) return InteractionResult.PASS;
        final ItemStack held = player.getItemInHand(hand);
        final Craft shown = held.get(GolemThings.CRAFT);
        if (!held.isEmpty() && shown == null || !Switch.on(level())) return InteractionResult.PASS;
        if (level().isClientSide) return InteractionResult.SUCCESS;
        if (shown != null) work.learn(shown);
        else if (player.isSecondaryUseActive()) work.forget();
        else work.again();
        // it has understood; one without fire hears nothing
        if (stance() != Fares.Stance.SLUMPS) level().broadcastEntityEvent(this, NODS);
        return InteractionResult.SUCCESS;
    }

    // ---- coming and going -----------------------------------------------------------------------------------------

    @Override
    public void addAdditionalSaveData(final CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.put("work", work.save(registryAccess()));
    }

    @Override
    public void readAdditionalSaveData(final CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        work.load(tag.getCompound("work"), registryAccess());
    }

    @Override
    public void die(final DamageSource source) {
        final boolean before = dead;
        super.die(source);
        // another mod may have kept it alive
        if (!before && dead && !level().isClientSide) {
            for (final ItemStack stack : work.spill()) spawnAtLocation(stack);
            spawnAtLocation(new ItemStack(GolemThings.BODY.get()));
        }
    }

    @Override
    public void onRemovedFromLevel() {
        super.onRemovedFromLevel();
        if (!level().isClientSide) work.rest();
    }

    @Override
    protected ResourceKey<LootTable> getDefaultLootTable() {
        return BuiltInLootTables.EMPTY;
    }

    @Override
    public ItemStack getPickResult() {
        return new ItemStack(GolemThings.BODY.get());
    }

    // ---- it stands ------------------------------------------------------------------------------------------------

    @Override
    public boolean requiresCustomPersistence() {
        return true;
    }

    @Override
    public boolean removeWhenFarAway(final double distance) {
        return false;
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    public boolean canChangeDimensions(final Level from, final Level to) {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void pushEntities() {
    }

    @Override
    protected void doPush(final Entity other) {
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }
}
