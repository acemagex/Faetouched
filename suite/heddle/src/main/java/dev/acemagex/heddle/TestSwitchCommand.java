package dev.acemagex.heddle;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import dev.acemagex.heddle.api.TestSwitch;
import dev.acemagex.heddle.command.CommandPaths;
import java.io.IOException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

/**
 * {@code /heddle test [on|off]} (0.14.0, B-183, as {@code /heddletest}; under {@code /heddle} since 0.18.0): the suite's test switch set in the game, for the
 * next launch, so the author never edits a Java argument in Prism ({@link TestSwitch}). Registered always. Only a source
 * of permission level 4 may write it ({@code on}, {@code off}): the single-player host with cheats on, or a dedicated
 * server's console and its owners (the word-less status is level 2, as the rest of {@code /heddle}); it writes one
 * file in that machine's game folder ({@code local/heddle-test.json}) and changes nothing in the running game, so no
 * player of a server can turn anything on for themselves. With no word it says where the switch stands. Internal.
 */
final class TestSwitchCommand {

    private TestSwitchCommand() {
    }

    static void register(final CommandDispatcher<CommandSourceStack> d) {
        CommandPaths.under(d, 2, "heddletest", Commands.literal("test")
                // the level is on the two words that write, not on this node: Brigadier keeps the first-registered node's
                // requirement when /heddle test scene, carve and timed merge into it, and those are level 2 (B-201)
                .executes(TestSwitchCommand::status)
                .then(Commands.literal("on").requires(s -> s.hasPermission(4)).executes(c -> set(c, true)))
                .then(Commands.literal("off").requires(s -> s.hasPermission(4)).executes(c -> set(c, false))));
    }

    private static int status(final CommandContext<CommandSourceStack> c) {
        c.getSource().sendSuccess(() -> Component.literal(line(TestSwitch.on(), TestSwitch.byProperty(), TestSwitch.nextLaunch())), false);
        return 1;
    }

    private static int set(final CommandContext<CommandSourceStack> c, final boolean value) {
        try {
            TestSwitch.write(value, c.getSource().getTextName(), Instant.now().truncatedTo(ChronoUnit.SECONDS).toString());
        } catch (final IOException e) {
            c.getSource().sendFailure(Component.literal("[heddletest] Could not write " + TestSwitch.path() + ": " + e.getMessage()));
            return 0;
        }
        c.getSource().sendSuccess(() -> Component.literal(line(TestSwitch.on(), TestSwitch.byProperty(), value)), true);
        return 1;
    }

    /** What the command says: this launch, the next, and whether a restart is needed. */
    static String line(final boolean now, final boolean byProperty, final boolean next) {
        final String nowText = now ? "on in this launch" + (byProperty ? " (by the Java argument -Dheddle.test=true, which this command cannot turn off)" : "") : "off in this launch";
        final boolean nextOn = next || byProperty;
        final String nextText = nextOn ? "on at the next launch" : "off at the next launch";
        final String restart = nextOn == now ? "" : " Restart the game for it to take effect: the test commands and the test block are made at launch.";
        return "[heddletest] Heddle's test side is " + nowText + ", " + nextText + "." + restart;
    }
}
