package dev.acemagex.haftandhelm.wear;

import dev.acemagex.heddle.api.BodySize;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundTakeItemEntityPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * A part seen to fly off a tool. It <b>holds nothing</b>: the tool in its owner's hand knows that the part is off, and this is
 * only where it fell. Its owner has the part back on by walking into it. It is never saved, and one lost to lava, the void, a
 * logout or a crash costs its owner the walk, since a mend may put the part back without it.
 */
public final class FlyingHead extends Entity implements ItemSupplier {

    /** Puts the part back on the tool it left, as that was then; false when its owner carries none like it with that part off. */
    @FunctionalInterface
    public interface Refit {
        boolean on(Player owner, ItemStack lost, String place);
    }

    /** How long it lies there, in ticks, and how soon it can be had back. */
    static final int LASTS = 1200;
    private static final int UNTOUCHED = 10;

    private static final EntityDataAccessor<ItemStack> SHOWS = SynchedEntityData.defineId(FlyingHead.class, EntityDataSerializers.ITEM_STACK);

    private final Refit refit;
    private Optional<UUID> owner = Optional.empty();
    private ItemStack tool = ItemStack.EMPTY;
    private String place = "";

    public FlyingHead(final EntityType<?> type, final Level level, final Refit refit) {
        super(type, level);
        this.refit = refit;
    }

    /** Sends it off from what its owner is looking at, up and a little aside. A machine's is nobody's: whoever built it may carry a tool like it. */
    void thrownBy(final LivingEntity who, final ItemStack shows, final ItemStack tool, final String place) {
        entityData.set(SHOWS, shows);
        owner = who instanceof Player player && player.isFakePlayer() ? Optional.empty() : Optional.of(who.getUUID());
        this.tool = tool;
        this.place = place;
        final Vec3 look = who.getLookAngle();
        final double size = BodySize.length(BodySize.of(who));
        setPos(who.getX() + look.x * 0.6 * size, who.getEyeY() - 0.2 * size, who.getZ() + look.z * 0.6 * size);
        setDeltaMovement(look.x * 0.35 + random.triangle(0, 0.12), 0.35, look.z * 0.35 + random.triangle(0, 0.12));
    }

    @Override
    public ItemStack getItem() {
        return entityData.get(SHOWS);
    }

    @Override
    protected void defineSynchedData(final SynchedEntityData.Builder builder) {
        builder.define(SHOWS, ItemStack.EMPTY);
    }

    @Override
    protected double getDefaultGravity() {
        return 0.04;
    }

    @Override
    public void tick() {
        super.tick();
        applyGravity();
        move(MoverType.SELF, getDeltaMovement());
        final double drag = onGround() ? 0.5 : 0.98;
        setDeltaMovement(getDeltaMovement().multiply(drag, 0.98, drag));
        if (!level().isClientSide() && tickCount > LASTS) discard();
    }

    @Override
    public void playerTouch(final Player player) {
        if (!(level() instanceof ServerLevel server) || tickCount < UNTOUCHED || !owner.equals(Optional.of(player.getUUID())) || !refit.on(player, tool, place)) return;
        server.getChunkSource().broadcast(this, new ClientboundTakeItemEntityPacket(getId(), player.getId(), 1));
        server.sendParticles(ParticleTypes.CRIT, getX(), getY() + 0.2, getZ(), 4, 0.1, 0.1, 0.1, 0.05);
        discard();
    }

    @Override
    public boolean fireImmune() {
        return true;
    }

    @Override
    public boolean isAttackable() {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(final CompoundTag tag) { }

    @Override
    protected void addAdditionalSaveData(final CompoundTag tag) { }
}
