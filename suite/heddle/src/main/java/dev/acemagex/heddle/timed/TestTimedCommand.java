package dev.acemagex.heddle.timed;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.acemagex.heddle.api.Activities;
import dev.acemagex.heddle.api.Activity;
import dev.acemagex.heddle.api.Beat;
import dev.acemagex.heddle.api.BeginRequest;
import dev.acemagex.heddle.api.TimedInputSpec;
import java.util.Optional;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * {@code /heddle test timed start [beats] | stop}: starts or stops the test timed input {@code heddle:test_beat} for the player
 * who types it, under the activity {@code heddle:test_timed} with the key {@code manual} (a beat every 10 ticks, a window
 * of 2.5 either side, suppressing mining on stone). Registered only under the test switch ({@code -Dheddle.test=true} or {@code /heddle test on}), for the author's
 * check (suite/heddle/docs/testing.md, section 4). Internal.
 */
public final class TestTimedCommand {

    private static final ResourceLocation KIND = ResourceLocation.fromNamespaceAndPath("heddle", "test_timed");
    private static final ResourceLocation BEAT = ResourceLocation.fromNamespaceAndPath("heddle", "test_beat");
    private static final String KEY = "manual";

    private final Activities activities;
    private final TimedInputsImpl timed;

    public TestTimedCommand(final Activities activities, final TimedInputsImpl timed) {
        this.activities = activities;
        this.timed = timed;
    }

    public void register(final CommandDispatcher<CommandSourceStack> dispatcher) {
        dev.acemagex.heddle.command.CommandPaths.underTest(dispatcher, 2, "heddletimed", Commands.literal("timed").requires(s -> s.hasPermission(2))
                .then(Commands.literal("start").executes(c -> start(c, 0))
                        .then(Commands.argument("beats", IntegerArgumentType.integer(1, 1000)).executes(c -> start(c, IntegerArgumentType.getInteger(c, "beats")))))
                .then(Commands.literal("stop").executes(this::stop)));
    }

    private int start(final CommandContext<CommandSourceStack> c, final int beats) throws CommandSyntaxException {
        final ServerPlayer player = c.getSource().getPlayerOrException();
        final Optional<Activity> old = activities.get(player, KIND, KEY);
        old.ifPresent(Activity::end);
        final var begun = activities.begin(player, BeginRequest.of(KIND, KEY));
        if (!(begun instanceof dev.acemagex.heddle.api.Begun.Started started)) {
            c.getSource().sendFailure(Component.literal("heddle:test_timed was not begun: " + begun));
            return 0;
        }
        TimedInputSpec spec = TimedInputSpec.of(new Beat(10, 2.5)).suppressMining();
        if (beats > 0) spec = spec.beats(beats);
        final boolean ok = timed.start(player, BEAT, started.activity(), spec).isPresent();
        c.getSource().sendSuccess(() -> Component.literal(ok ? "heddle:test_beat started" + (beats > 0 ? " for " + beats + " beats" : "") : "heddle:test_beat was refused"), false);
        return ok ? 1 : 0;
    }

    private int stop(final CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        final ServerPlayer player = c.getSource().getPlayerOrException();
        final Optional<Activity> a = activities.get(player, KIND, KEY);
        // the input first (its end is STOPPED), then the activity that held it
        a.ifPresent(act -> timed.all(player).stream().filter(in -> in.owner() == act).forEach(dev.acemagex.heddle.api.TimedInput::stop));
        a.ifPresent(Activity::end);
        c.getSource().sendSuccess(() -> Component.literal(a.isPresent() ? "heddle:test_beat stopped and heddle:test_timed ended" : "nothing to stop"), false);
        return a.isPresent() ? 1 : 0;
    }
}
