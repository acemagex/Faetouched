package net.faetouched.fixes.fix.flight;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

/** {@code /faetouched_flight}: shows how fast one flies on open wings, or changes it for everybody at once and for good. Operators only. */
final class FlightCommand {

    private FlightCommand() {
    }

    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        final LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("faetouched_flight").requires(source -> source.hasPermission(2))
                .executes(c -> {
                    final Component all = Component.literal(all(FlightSettings.server()));
                    c.getSource().sendSuccess(() -> all, false);
                    return 1;
                })
                .then(Commands.literal("back").executes(c -> {
                    final FlightNumbers back = FlightSettings.server().back();
                    return change(c.getSource(), back, all(back));
                }));
        for (FlightNumber n : FlightNumber.values()) {
            if (!n.inCommand()) continue;
            root.then(Commands.literal(n.key())
                    .executes(c -> change(c.getSource(), FlightSettings.server(), line(n, FlightSettings.server())))
                    .then(Commands.argument("value", DoubleArgumentType.doubleArg(n.least(), n.most())).executes(c -> {
                        final FlightNumbers to = FlightSettings.server().with(n, DoubleArgumentType.getDouble(c, "value"));
                        return change(c.getSource(), to, line(n, to));
                    })));
        }
        dispatcher.register(root);
    }

    /** A look alone changes nothing, and other operators aren't told of it. */
    private static int change(CommandSourceStack source, FlightNumbers to, String says) {
        final boolean other = !to.equals(FlightSettings.server());
        if (other) FlightSettings.change(source.getServer(), to);
        source.sendSuccess(() -> Component.literal(says), other);
        return 1;
    }

    static String all(FlightNumbers now) {
        final StringBuilder all = new StringBuilder("Flight on open wings, in blocks a second:");
        for (FlightNumber n : FlightNumber.values()) if (n.inCommand()) all.append('\n').append(line(n, now));
        return all.toString();
    }

    static String line(FlightNumber n, FlightNumbers now) {
        return n.key() + " " + FlightNumbers.shown(now.get(n)) + ": " + n.shortly()
                + (n == FlightNumber.SPEED ? ", and " + FlightNumbers.shown(now.ahead()) + " gliding straight ahead" : "")
                + " (ships as " + FlightNumbers.shown(n.shipped()) + "; " + FlightNumbers.shown(n.least()) + " to " + FlightNumbers.shown(n.most()) + ")";
    }
}
