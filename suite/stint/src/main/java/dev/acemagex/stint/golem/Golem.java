package dev.acemagex.stint.golem;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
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

/** A golem's body: it stands where it was woken, says how it fares, and moves its arm as its {@link Work} goes on. A placeholder in look and size. */
public final class Golem extends PathfinderMob {

    private static final EntityDataAccessor<Component> SAYS = SynchedEntityData.defineId(Golem.class, EntityDataSerializers.COMPONENT);

    private final Work work = new Work(this);

    public Golem(final EntityType<? extends Golem> type, final Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.MOVEMENT_SPEED, 0);
    }

    public Work work() {
        return work;
    }

    /** What it says to whoever looks at it. */
    public Component says() {
        return entityData.get(SAYS);
    }

    void says(final Component words) {
        entityData.set(SAYS, words);
    }

    /** Woken by a hearth. */
    void wake(final BlockPos hearth) {
        work.wake(hearth);
    }

    @Override
    protected void defineSynchedData(final SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SAYS, Component.empty());
    }

    // ---- its work -------------------------------------------------------------------------------------------------

    @Override
    public void tick() {
        super.tick();
        if (level() instanceof ServerLevel server && isAlive()) work.tick(server);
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
        if (shown != null) {
            work.learn(shown);
            player.displayClientMessage(Component.translatable("stint.golem.learnt", shown.name()), true);
        } else if (player.isSecondaryUseActive()) {
            work.forget();
            player.displayClientMessage(Component.translatable("stint.golem.forgets"), true);
        } else {
            work.again();
            player.displayClientMessage(says(), true);
        }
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
