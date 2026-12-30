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
        if (!(body instanceof Player) || !body.isFallFlying()) return 1;
        final FlightNumbers numbers = numbers(body);
        return numbers == null ? 1 : numbers.pace();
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
        final FlightNumbers numbers = body instanceof Player ? numbers(body) : null;
        if (numbers == null) return step;
        final double now = step.length();
        final double held = brake(numbers, body).hold(last < 0 ? now : last, step.horizontalDistance(), step.y);
        return held < now ? step.scale(held / now) : step;
    }

    /** Whether the server lets a gliding player make this step. */
    public static boolean lets(FlightAllowance allowance, ServerPlayer player, double x, double y, double z) {
        final FlightNumbers numbers = numbers(player);
        if (numbers == null) return true;
        return allowance.takes(brake(numbers, player).share(Math.sqrt(x * x + z * z), y), Util.getMillis(),
                player.server.tickRateManager().millisecondsPerTick(), numbers.patience(), numbers.get(FlightNumber.SPARE));
    }

    private static FlightNumbers numbers(LivingEntity body) {
        return FlightSettings.of(body.level().isClientSide());
    }

    private static AirBrake brake(FlightNumbers numbers, LivingEntity body) {
        final double size = SmallPace.air(body);
        return size > 0 ? numbers.brake().at(size) : numbers.brake();
    }
}
