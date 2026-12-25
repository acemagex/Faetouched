package dev.acemagex.nock.arrow;

import dev.acemagex.nock.rules.Flight;
import dev.acemagex.nock.stick.NockSounds;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;

/**
 * An arrow made at the fletching table, in flight. It is the game's arrow in every way but four, which its parts set: what it hits with, how fast
 * it flies, how far it strays, and whether it is whole after a shot into a wall. Any bow, crossbow or dispenser may send it.
 */
public final class FlyingArrow extends AbstractArrow {

    public FlyingArrow(final EntityType<? extends FlyingArrow> type, final Level level) {
        super(type, level);
    }

    FlyingArrow(final Level level, final LivingEntity archer, final ItemStack arrow, final ItemStack weapon) {
        super(Arrows.FLYING.get(), archer, level, arrow, weapon);
        setBaseDamage(flight().damage());
    }

    FlyingArrow(final Level level, final double x, final double y, final double z, final ItemStack arrow) {
        super(Arrows.FLYING.get(), x, y, z, level, arrow, null);
        setBaseDamage(flight().damage());
    }

    /** It hit a wall in this very tick and does not outlast it. */
    private boolean breaking;

    private Flight flight() {
        return Fittings.flight(getPickupItemStackOrigin());
    }

    @Override
    public void shoot(final double x, final double y, final double z, final float velocity, final float inaccuracy) {
        final Flight flight = flight();
        super.shoot(x, y, z, (float) (velocity * flight.speed()), (float) (inaccuracy * flight.spread()));
    }

    /** One that nobody in survival could pick up (shot in creative mode, or by a skeleton) is left as it is. It breaks at the end of the tick, once it has pressed a button it hit. */
    @Override
    protected void onHitBlock(final BlockHitResult hit) {
        super.onHitBlock(hit);
        if (level().isClientSide() || pickup != Pickup.ALLOWED || isRemoved() || !flight().breaks(getUUID().getLeastSignificantBits())) return;
        breaking = true;
    }

    @Override
    public void tick() {
        super.tick();
        if (!breaking || isRemoved() || !(level() instanceof ServerLevel level)) return;
        NockSounds.play(level, blockPosition(), NockSounds.ARROW_BREAKS, 0.6F, 1.2F);
        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, getPickupItemStackOrigin()), getX(), getY(), getZ(), 6, 0.05, 0.05, 0.05, 0.05);
        discard();
    }

    @Override
    protected ItemStack getDefaultPickupItem() {
        return new ItemStack(Arrows.ARROW.get());
    }
}
