package dev.acemagex.instinct.world;

import dev.acemagex.instinct.Instinct;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/**
 * Keeps one that flies in the air as long as its tree runs: it has no weight, and stays where no task takes it on. Its weight is taken
 * by a modifier that is never saved, and so it has it again wherever Instinct lets go of it, and after any end of the server.
 */
final class Aloft {
    private static final ResourceLocation WEIGHTLESS = ResourceLocation.fromNamespaceAndPath(Instinct.MOD_ID, "weightless");
    /** What is left in each tick of its motion up or down while no task takes it on: the game leaves nearly all of it, and it would drift on for blocks. A placeholder. */
    static final double STAYS = 0.6;

    private final Life life;
    /** When a task last took it on. */
    private int flown = -1;
    private boolean holds;

    Aloft(final Life life) {
        this.life = life;
    }

    /** A tick begins: it is kept in the air, or let go if its files now say that it walks. */
    void holds() {
        final Mob mob = life.mob;
        if (life.grown.tree().body.fly == null) {
            drops();
            return;
        }
        holds = true;
        final AttributeInstance weight = mob.getAttribute(Attributes.GRAVITY);
        if (weight != null && !weight.hasModifier(WEIGHTLESS)) weight.addTransientModifier(new AttributeModifier(WEIGHTLESS, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        mob.resetFallDistance(); // it goes down, and does not fall
    }

    /** A task has given it its motion for this tick. */
    void flies() {
        flown = life.age;
    }

    /** Its tasks had their turn: where none took it on, it comes to rest. */
    void rests() {
        if (!holds || flown == life.age || life.mob.isPassenger() || life.crossing != null) return;
        final Vec3 goes = life.mob.getDeltaMovement();
        life.mob.setDeltaMovement(goes.x, goes.y * STAYS, goes.z);
    }

    /** It has its weight again. */
    void drops() {
        if (!holds) return;
        holds = false;
        final AttributeInstance weight = life.mob.getAttribute(Attributes.GRAVITY);
        if (weight != null) weight.removeModifier(WEIGHTLESS);
    }
}
