package net.faetouched.fixes.fix.small;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * For players a quarter as large or smaller: what other mods let anybody do with fixed pushes and at full reach. A push that
 * lifts a full-size player over a wall throws a small one many times their height, and one of their clicks would lay a row
 * of blocks each 16 times as tall as they are. Asks for the size alone and knows no mod that sets it.
 */
public final class TooSmall {

    /** At this size and below. */
    static final float SMALL = 0.25F;

    /** The game's own speeds on a ladder, down and up. */
    private static final double DOWN = -0.15;
    private static final double UP = 0.2;

    private TooSmall() {
    }

    public static boolean is(LivingEntity body) {
        return is(body.getScale());
    }

    static boolean is(float size) {
        return size > 0 && size <= SMALL;
    }

    /** Whether this is refused to a player; they read why over the hotbar. */
    public static boolean refused(Player player) {
        if (!is(player)) return false;
        player.displayClientMessage(Component.translatableWithFallback("faetouched_fixes.too_small", "You are too small for that"), true);
        return true;
    }

    /** How fast a body moves on after a tick, when it is on something it can climb. */
    public static Vec3 climbs(Vec3 own, LivingEntity body) {
        return body instanceof Player && is(body) && body.onClimbable() ? climbs(own) : own;
    }

    static Vec3 climbs(Vec3 own) {
        final double y = Math.max(DOWN, Math.min(UP, own.y));
        return y == own.y ? own : new Vec3(own.x, y, own.z);
    }
}
