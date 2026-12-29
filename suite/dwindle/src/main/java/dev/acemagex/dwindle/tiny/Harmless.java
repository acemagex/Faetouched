package dev.acemagex.dwindle.tiny;

import dev.acemagex.heddle.api.SmallBodies;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.VehicleEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.entity.PartEntity;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.level.ExplosionKnockbackEvent;

/**
 * A tiny player does nobody larger any harm, whatever it comes from (docs/tiny.md): no damage, push, fire or bad effect, and no anger
 * either. A full-size player feels a snowball instead ({@link SmallBodies#brush}).
 */
public final class Harmless {

    private Harmless() {
    }

    public static void register(final IEventBus game) {
        game.addListener(EventPriority.HIGH, AttackEntityEvent.class, Harmless::strikes);
        // first: whoever looks at a blow after this has none to look at
        game.addListener(EventPriority.HIGHEST, LivingIncomingDamageEvent.class, e -> {
            if (!(e.getSource().getEntity() instanceof Player from) || !SmallBodies.harmless(from, e.getEntity())) return;
            e.setCanceled(true);
            final Vec3 at = e.getSource().getSourcePosition();
            SmallBodies.brush(from, e.getEntity(), at == null ? from.position() : at);
        });
        game.addListener(ExplosionKnockbackEvent.class, e -> {
            if (SmallBodies.harmless(e.getExplosion().getIndirectSourceEntity(), e.getAffectedEntity())) e.setKnockbackVelocity(Vec3.ZERO);
        });
        game.addListener(EventPriority.LOWEST, MobEffectEvent.Applicable.class, e -> {
            if (e.getEffectInstance() != null && e.getEffectInstance().getEffect().value().getCategory() == MobEffectCategory.HARMFUL
                    && SmallBodies.harmless(e.getEffectSource(), e.getEntity())) e.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
        });
    }

    /** The swing itself, before the game works out a blow with its sweep, its push and its fire. */
    private static void strikes(final AttackEntityEvent e) {
        final Player from = e.getEntity();
        final Entity to = e.getTarget() instanceof PartEntity<?> part ? part.getParent() : e.getTarget();
        if (SmallBodies.harmless(from, to)) {
            e.setCanceled(true);
            SmallBodies.brush(from, (LivingEntity) to, from.position());
        } else if (SmallBodies.tiny(from) && (to instanceof HangingEntity || to instanceof VehicleEntity || to instanceof EndCrystal)) {
            e.setCanceled(true); // a boat, a painting: broken by hand, as a block is
            Refused.DIG.tell(from);
        }
    }
}
