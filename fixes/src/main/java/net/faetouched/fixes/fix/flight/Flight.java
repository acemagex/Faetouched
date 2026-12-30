package net.faetouched.fixes.fix.flight;

import net.faetouched.fixes.fix.small.SmallPace;
import net.minecraft.Util;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** How slow and how fast a player on open wings flies, by the numbers of {@link FlightSettings} and by their own size. */
public final class Flight {

    private Flight() {
    }

    /** The share of the game's own speeds that a glide has here; 1 for whoever doesn't glide. */
    public static double pace(LivingEntity body) {
        return body instanceof Player && body.isFallFlying() && FlightSettings.there() ? FlightSettings.pace() : 1;
    }

    /** The share of a push through the air that is right for this player: by their size, and by the pace if they glide. */
    public static double push(Player player) {
        return SmallPace.air(player) * pace(player);
    }

    /**
     * What a gliding player's next step may be.
     *
     * @param last their speed in the tick before, or less than 0 if they didn't glide then
     */
    public static Vec3 hold(LivingEntity body, double last, Vec3 step) {
        if (!(body instanceof Player) || !FlightSettings.there()) return step;
        final double now = step.length();
        final double held = brake(body).hold(last < 0 ? now : last, step.horizontalDistance(), step.y);
        return held < now ? step.scale(held / now) : step;
    }

    /** Whether the server lets a gliding player make this step. */
    public static boolean lets(FlightAllowance allowance, ServerPlayer player, double x, double y, double z) {
        if (!FlightSettings.there()) return true;
        return allowance.takes(brake(player).share(Math.sqrt(x * x + z * z), y), Util.getMillis(),
                player.server.tickRateManager().millisecondsPerTick(), FlightSettings.patience(), FlightSettings.spare());
    }

    private static AirBrake brake(LivingEntity body) {
        final double size = SmallPace.air(body);
        return size > 0 ? FlightSettings.brake().at(size) : FlightSettings.brake();
    }
}
