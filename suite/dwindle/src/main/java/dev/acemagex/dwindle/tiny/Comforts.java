package dev.acemagex.dwindle.tiny;

import dev.acemagex.dwindle.body.Settings;
import dev.acemagex.heddle.api.SmallBodies;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.entity.living.LivingBreatheEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.entity.player.PlayerXpEvent;

/** What of the game's is too much for a small player: how deep water drowns, from how far things on the ground fly to them, how far below the eyes things are let go, and what a flight into a wall costs. */
public final class Comforts {

    /** So near below the surface a tiny player still breathes, in blocks. */
    private static final double SHALLOW = 0.2;
    /** So near a thing on the ground must be, in blocks. The game takes what lies within a block. */
    private static final double PICKS = 0.15;
    /** How far above the ground what they let go of begins. */
    private static final double LIFT = 0.02;

    private Comforts() {
    }

    public static void register(final IEventBus game) {
        game.addListener(LivingBreatheEvent.class, e -> {
            if (!e.canBreathe() && SmallBodies.tiny(e.getEntity()) && nearSurface(e.getEntity())) e.setCanBreathe(true);
        });
        game.addListener(LivingIncomingDamageEvent.class, Comforts::flownIntoAWall);
        game.addListener(ItemEntityPickupEvent.Pre.class, e -> {
            if (tooFar(e.getPlayer(), e.getItemEntity())) e.setCanPickup(TriState.FALSE);
        });
        game.addListener(PlayerXpEvent.PickupXp.class, e -> {
            if (tooFar(e.getEntity(), e.getOrb())) e.setCanceled(true);
        });
        // last: whoever gathers up what falls has had their turn
        game.addListener(EventPriority.LOWEST, ItemTossEvent.class, e -> lift(e.getEntity(), e.getPlayer()));
        game.addListener(EventPriority.LOWEST, LivingDropsEvent.class, e -> e.getDrops().forEach(item -> lift(item, e.getEntity())));
    }

    /** Whoever climbs falls no farther than from there. The server counts a fall by the way down alone, and knows no wall. */
    public static void tick(final ServerPlayer player) {
        if (player.fallDistance > 0 && (Rough.beside(player) || Rough.hangs(player))) player.resetFallDistance();
    }

    private static boolean tooFar(final Player player, final Entity thing) {
        return SmallBodies.tiny(player) && !player.getBoundingBox().inflate(PICKS).intersects(thing.getBoundingBox());
    }

    /** The harm goes by how much speed is lost, whoever loses it. For a small player it is the share that a fall has. */
    private static void flownIntoAWall(final LivingIncomingDamageEvent e) {
        if (!(e.getEntity() instanceof Player player) || !e.getSource().is(DamageTypes.FLY_INTO_WALL)) return;
        final double share = Settings.server().falls(player.getScale());
        if (share > 0) e.setAmount((float) (e.getAmount() * share));
        else e.setCanceled(true);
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
