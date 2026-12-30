package net.faetouched.fixes.fix.small;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * For players a quarter as large or smaller: what other mods let anybody build at full reach with full blocks. One of their
 * clicks would lay a row of blocks each 16 times as tall as they are. Asks for the size alone and knows no mod that sets it.
 */
public final class TooSmall {

    /** At this size and below. */
    static final float SMALL = 0.25F;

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
}
