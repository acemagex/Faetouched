package dev.acemagex.cantrip.world;

import java.util.EnumSet;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;

/** What a summon does, whatever creature it is [contract 3.5]: three goals in place of all its own. It follows its owner, and
 *  fights what its owner fights or what is after them. */
final class SummonGoals {

    private SummonGoals() {
    }

    /** How far from its owner it looks for a fight, and how near it stays without one. */
    private static final double REACH = 20;
    private static final double FAR = 6;
    private static final double NEAR = 3;
    private static final int BETWEEN_BLOWS = 20;

    static void give(final Mob m, final World world, final UUID owner) {
        m.goalSelector.removeAllGoals(g -> true);
        m.targetSelector.removeAllGoals(g -> true);
        m.goalSelector.addGoal(0, new FloatGoal(m));
        m.goalSelector.addGoal(1, new Fight(m, world));
        m.goalSelector.addGoal(2, new Follow(m, world, owner));
        m.targetSelector.addGoal(0, new OwnersFoe(m, world, owner));
    }

    private static final class OwnersFoe extends Goal {
        private final Mob mob;
        private final World world;
        private final UUID owner;
        private LivingEntity next;

        OwnersFoe(final Mob mob, final World world, final UUID owner) {
            this.mob = mob;
            this.world = world;
            this.owner = owner;
            setFlags(EnumSet.of(Flag.TARGET));
        }

        @Override
        public boolean canUse() {
            final Optional<LivingEntity> foe = world.foeOf(owner, REACH);
            if (foe.isEmpty() || foe.get() == mob.getTarget()) return false;
            next = foe.get();
            return true;
        }

        @Override
        public boolean canContinueToUse() {
            return false;                                                                 // picked; the next look may pick another
        }

        @Override
        public void start() {
            mob.setTarget(next);
        }
    }

    private static final class Fight extends Goal {
        private final Mob mob;
        private final World world;
        private int wait;
        private int path;

        Fight(final Mob mob, final World world) {
            this.mob = mob;
            this.world = world;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return mob.getTarget() != null && mob.getTarget().isAlive() && mob.distanceToSqr(mob.getTarget()) < REACH * REACH * 4;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            mob.setAggressive(true);
            path = 0;
        }

        @Override
        public void stop() {
            mob.setAggressive(false);
            mob.setTarget(null);
            mob.getNavigation().stop();
        }

        @Override
        public void tick() {
            final LivingEntity foe = mob.getTarget();
            if (foe == null) return;
            mob.getLookControl().setLookAt(foe, 30, 30);
            if (--path <= 0) {
                path = 6;
                mob.getNavigation().moveTo(foe, 1.2);
            }
            if (--wait > 0 || !mob.isWithinMeleeAttackRange(foe) || !mob.getSensing().hasLineOfSight(foe)) return;
            wait = BETWEEN_BLOWS;
            mob.swing(InteractionHand.MAIN_HAND);
            // Its own blow, so that it moves as it does when it strikes; the hit itself is turned into the spell's (GameHits).
            if (mob.getAttributes().hasAttribute(Attributes.ATTACK_DAMAGE)) mob.doHurtTarget(foe);
            else world.battle.minionHit(mob.getUUID(), foe.getUUID());
        }
    }

    private static final class Follow extends Goal {
        private final Mob mob;
        private final World world;
        private final UUID owner;
        private int path;

        Follow(final Mob mob, final World world, final UUID owner) {
            this.mob = mob;
            this.world = world;
            this.owner = owner;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        private boolean beyond(final double distance) {
            return world.living(owner).filter(o -> mob.distanceToSqr(o) > distance * distance).isPresent();
        }

        @Override
        public boolean canUse() {
            return beyond(FAR);
        }

        @Override
        public boolean canContinueToUse() {
            return beyond(NEAR);
        }

        @Override
        public void start() {
            path = 0;
        }

        @Override
        public void stop() {
            mob.getNavigation().stop();
        }

        @Override
        public void tick() {
            if (--path > 0) return;
            path = 5;
            world.living(owner).ifPresent(o -> {
                mob.getLookControl().setLookAt(o, 10, mob.getMaxHeadXRot());
                mob.getNavigation().moveTo(o, 1.2);
            });
        }
    }
}
