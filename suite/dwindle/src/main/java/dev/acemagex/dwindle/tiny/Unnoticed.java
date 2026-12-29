package dev.acemagex.dwindle.tiny;

import dev.acemagex.heddle.api.SmallBodies;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.EndPodiumFeature;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.entity.PartEntity;
import net.neoforged.neoforge.event.entity.living.EnderManAngerEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent.LivingVisibilityEvent;

/**
 * Creatures that weren't made to notice a tiny player don't (docs/tiny.md): they can't see them, can't go for them, and forget the one
 * they were after. Which ones do notice is the entity type tag {@link SmallBodies#NOTICES}.
 */
public final class Unnoticed {

    /** How often a tiny player is looked for in the minds of those near, in ticks, and how far off. */
    private static final int EVERY = 10;
    private static final double NEAR = 64;
    /** Whom the dragon spits at: the nearest to the fountain, at any distance and through anything. The game's own question. */
    private static final TargetingConditions SPAT_AT = TargetingConditions.forCombat().ignoreLineOfSight();

    private Unnoticed() {
    }

    public static void register(final IEventBus game) {
        game.addListener(LivingVisibilityEvent.class, e -> {
            if (e.getLookingEntity() != null && SmallBodies.overlooks(e.getLookingEntity(), e.getEntity())) e.modifyVisibility(0);
        });
        // last: whatever another listener would have them go for instead counts
        game.addListener(EventPriority.LOWEST, LivingChangeTargetEvent.class, e -> {
            if (SmallBodies.overlooks(e.getEntity(), e.getNewAboutToBeSetTarget())) e.setCanceled(true);
        });
        game.addListener(EnderManAngerEvent.class, e -> {
            if (SmallBodies.overlooks(e.getEntity(), e.getPlayer())) e.setCanceled(true);
        });
    }

    /**
     * Has everybody near forget a tiny player: those who were after them as they shrank, and those a mod sets on them without asking the
     * game.
     */
    public static void tick(final ServerPlayer player) {
        if (player.tickCount % EVERY == 0) forget(player);
        // every tick, since the dragon spits after five; found by its head, so that no other creature is looked at
        for (final PartEntity<?> part : player.serverLevel().getPartEntities()) {
            if (part.getParent() instanceof EnderDragon dragon && part == dragon.head && SmallBodies.overlooks(dragon, player)) fliesOn(dragon, player);
        }
    }

    /** The dragon asks none of the questions above when it picks a player to spit at: it goes back to its rounds. */
    private static void fliesOn(final EnderDragon dragon, final ServerPlayer player) {
        if (dragon.getPhaseManager().getCurrentPhase().getPhase() != EnderDragonPhase.STRAFE_PLAYER) return;
        final BlockPos fountain = dragon.level().getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(EndPodiumFeature.getLocation(dragon.getFightOrigin())));
        if (dragon.level().getNearestPlayer(SPAT_AT, dragon, fountain.getX(), fountain.getY(), fountain.getZ()) == player) dragon.getPhaseManager().setPhase(EnderDragonPhase.HOLDING_PATTERN);
    }

    public static void forget(final ServerPlayer player) {
        for (final Mob mob : player.serverLevel().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(NEAR), m -> SmallBodies.overlooks(m, player))) forgets(mob, player);
    }

    private static void forgets(final Mob mob, final ServerPlayer player) {
        final UUID who = player.getUUID();
        if (mob instanceof NeutralMob neutral && who.equals(neutral.getPersistentAngerTarget())) neutral.stopBeingAngry();
        if (mob instanceof Warden warden) warden.clearAnger(player);
        // the side heads each keep a target of their own, and tell nobody
        if (mob instanceof WitherBoss wither) for (int head = 1; head < 3; head++) if (wither.getAlternativeTarget(head) == player.getId()) wither.setAlternativeTarget(head, 0);
        if (mob.getLastHurtByMob() == player) mob.setLastHurtByMob(null);
        final Brain<?> brain = mob.getBrain();
        if (brain.hasMemoryValue(MemoryModuleType.ATTACK_TARGET) && holds(brain, MemoryModuleType.ATTACK_TARGET, player)) brain.eraseMemory(MemoryModuleType.ATTACK_TARGET);
        if (brain.hasMemoryValue(MemoryModuleType.ROAR_TARGET) && holds(brain, MemoryModuleType.ROAR_TARGET, player)) brain.eraseMemory(MemoryModuleType.ROAR_TARGET);
        if (brain.hasMemoryValue(MemoryModuleType.ANGRY_AT) && brain.getMemory(MemoryModuleType.ANGRY_AT).filter(who::equals).isPresent()) brain.eraseMemory(MemoryModuleType.ANGRY_AT);
        if (mob.getTarget() == player) mob.setTarget(null);
    }

    private static boolean holds(final Brain<?> brain, final MemoryModuleType<LivingEntity> memory, final ServerPlayer player) {
        return brain.getMemory(memory).filter(e -> e == player).isPresent();
    }
}
