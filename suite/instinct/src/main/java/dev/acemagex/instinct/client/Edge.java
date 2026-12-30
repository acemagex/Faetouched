package dev.acemagex.instinct.client;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.EffectCall;
import dev.acemagex.heddle.api.client.HeddleClientApi;
import dev.acemagex.instinct.Instinct;
import dev.acemagex.instinct.way.Area;
import dev.acemagex.instinct.way.Rim;
import dev.acemagex.instinct.world.GuardNet;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The edge of a guarded land as a player near it sees it: single motes that come and go on its sphere, where there is air. Which places
 * is chosen here; what a mote looks like is an effect file, {@code instinct:guardian/edge}, that a pack may replace.
 */
final class Edge implements GuardNet.Client {
    private static final ResourceLocation MOTE = ResourceLocation.fromNamespaceAndPath(Instinct.MOD_ID, "guardian/edge");
    /** Ticks over which the command counts. */
    private static final int SPAN = 100;

    private final Map<UUID, Area> lands = new HashMap<>();
    private final Random random = new Random();
    /** The world they are in: another one, and none of it is known. */
    @Nullable private ClientLevel in;
    // for the command: this span and the one before
    private int ticks;
    private int shown;
    private int shut;
    private long nanos;
    private String last = "nothing counted yet";

    @Override
    public void near(final GuardNet.Near land) {
        look();
        lands.put(land.guardian(), land.area());
    }

    @Override
    public void gone(final UUID guardian) {
        lands.remove(guardian);
    }

    private Minecraft look() {
        final Minecraft game = Minecraft.getInstance();
        if (game.level != in) {
            lands.clear();
            in = game.level;
        }
        return game;
    }

    void tick() {
        final Minecraft game = look();
        if (lands.isEmpty() || game.isPaused() || !in.tickRateManager().runsNormally()) return;
        final long from = System.nanoTime();
        final double share = switch (game.options.particles().get()) {
            case ALL -> 1;
            case DECREASED -> 0.5;
            case MINIMAL -> 0.2;
        };
        final Vec3 eye = game.gameRenderer.getMainCamera().getPosition();
        for (final Area a : lands.values()) Rim.pick(a, eye.x, eye.y, eye.z, share, random, this::mote);
        nanos += System.nanoTime() - from;
        if (++ticks < SPAN) return;
        last = String.format(Locale.ROOT, "%d motes and %d places shut by blocks in %d ticks, %.4f ms a tick to choose them", shown, shut, SPAN, nanos / 1e6 / SPAN);
        ticks = shown = shut = 0;
        nanos = 0;
    }

    private void mote(final double x, final double y, final double z) {
        final BlockPos at = BlockPos.containing(x, y, z);
        if (!in.hasChunkAt(at) || !in.getBlockState(at).getCollisionShape(in, at).isEmpty()) {
            shut++;
            return;
        }
        shown++;
        HeddleClientApi.effects().play(EffectCall.at(MOTE, new Anchor.Point(in.dimension(), new Vec3(x, y, z), Optional.empty())));
    }

    /** {@code /instinct guard edge}: what their own game knows and shows. */
    LiteralArgumentBuilder<CommandSourceStack> command() {
        return Commands.literal("instinct").then(Commands.literal("guard").then(Commands.literal("edge").executes(c -> {
            final Vec3 eye = look().gameRenderer.getMainCamera().getPosition();
            for (final Area a : lands.values()) {
                final double off = a.radius() - eye.distanceTo(new Vec3(a.x(), a.y(), a.z()));
                say(c.getSource(), String.format(Locale.ROOT, "A guarded land round %.0f, %.0f, %.0f, %.0f blocks to every side%s: its edge is %.1f blocks away, and you are %s of it",
                        a.x(), a.y(), a.z(), a.radius(), a.land() == null ? "" : ", with a floor", Math.abs(off), a.holds(eye.x, eye.y, eye.z) ? "inside" : "outside"));
            }
            say(c.getSource(), lands.isEmpty() ? "Your game knows of no guarded land near you" : last);
            return lands.size();
        })));
    }

    private static void say(final CommandSourceStack to, final String what) {
        to.sendSystemMessage(Component.literal(what));
    }
}
