package dev.acemagex.dwindle.tiny;

import dev.acemagex.heddle.api.SmallBodies;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.entity.living.LivingBreatheEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;

/** Two of the game's lengths that are longer than a tiny player: how deep water drowns, and how far below the eyes things are let go. */
public final class Comforts {

    /** So near below the surface a tiny player still breathes, in blocks: twice their own height. */
    private static final double SHALLOW = 0.2;
    /** How far above the ground what they let go of begins. */
    private static final double LIFT = 0.02;

    private Comforts() {
    }

    public static void register(final IEventBus game) {
        game.addListener(LivingBreatheEvent.class, e -> {
            if (!e.canBreathe() && SmallBodies.tiny(e.getEntity()) && nearSurface(e.getEntity())) e.setCanBreathe(true);
        });
        // last: whoever gathers up what falls has had their turn
        game.addListener(EventPriority.LOWEST, ItemTossEvent.class, e -> lift(e.getEntity(), e.getPlayer()));
        game.addListener(EventPriority.LOWEST, LivingDropsEvent.class, e -> e.getDrops().forEach(item -> lift(item, e.getEntity())));
    }

    /** The game lets things go 0.3 blocks below the eyes: for a tiny player that is in the ground. */
    private static void lift(final ItemEntity item, final Entity from) {
        if (SmallBodies.tiny(from) && item.getY() < from.getY() + LIFT) item.setPos(item.getX(), from.getY() + LIFT, item.getZ());
    }

    private static boolean nearSurface(final LivingEntity body) {
        final Level level = body.level();
        final double eyes = body.getEyeY();
        final BlockPos at = BlockPos.containing(body.getX(), eyes, body.getZ());
        final FluidState here = level.getFluidState(at);
        if (here.isEmpty()) return true;
        final FluidState over = level.getFluidState(at.above());
        final double top = over.getType().isSame(here.getType()) ? at.getY() + 1 + over.getHeight(level, at.above()) : at.getY() + here.getHeight(level, at);
        return top - eyes < SHALLOW;
    }
}
