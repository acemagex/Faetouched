package dev.acemagex.cantrip.client;

import com.mojang.brigadier.CommandDispatcher;
import dev.acemagex.cantrip.cast.Timings;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

/** {@code /cantrip timing}: how long this client's last presses took to be seen. */
final class TimingCommand {

    /** An effect waits for the client's next tick to be made; it is drawn in the frame after that. */
    private static boolean ticked;

    private TimingCommand() {
    }

    static void register(final CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("cantrip").then(Commands.literal("timing").executes(c -> {
            final Timings t = CastClient.TIMINGS;
            c.getSource().sendSystemMessage(Component.literal("Cantrip, " + t.count() + " casts, ms (least/middle/most): HUD " + of(t, Timings.What.HUD) + ", effect " + of(t, Timings.What.EFFECT)
                    + ", answer " + of(t, Timings.What.ANSWER) + ", hurt " + of(t, Timings.What.HURT)));
            return t.count();
        }).then(Commands.literal("reset").executes(c -> {
            CastClient.TIMINGS.clear();
            c.getSource().sendSystemMessage(Component.literal("Cantrip: the timings start again"));
            return 1;
        }))));
    }

    private static String of(final Timings t, final Timings.What what) {
        final List<Integer> ms = t.of(what);
        return ms.isEmpty() ? "none" : ms.get(0) + "/" + ms.get(1) + "/" + ms.get(2);
    }

    static void tick() {
        ticked = true;
    }

    /** At each frame's end, only while a press still waits to be seen. */
    static void frame() {
        final Timings t = CastClient.TIMINGS;
        final long now = System.nanoTime();
        if (ticked && t.waits(Timings.What.EFFECT, now) && CastClient.sinceCast() >= 1) t.seen(Timings.What.EFFECT, now);
        ticked = false;
        if (!t.waits(Timings.What.HURT, now)) return;
        final Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        for (final Entity e : mc.level.entitiesForRendering()) {
            // The tick in the same frame may have counted it down by one already. A spell's hit has no body that dealt it; a sword's has.
            if (e instanceof LivingEntity l && l != mc.player && l.hurtTime > 0 && l.hurtTime >= l.hurtDuration - 1 && l.getLastDamageSource() != null
                    && l.getLastDamageSource().getEntity() == mc.player && l.getLastDamageSource().getDirectEntity() == null) {
                t.hurt(now);
                return;
            }
        }
    }
}
