package dev.acemagex.tendon.client;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.util.Locale;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.loading.FMLPaths;
import org.slf4j.Logger;

/** {@code /tendon on|off}, {@code show on|off}, {@code record start|stop} and {@code cost}, on the player's own computer. Internal. */
final class TendonCommand {

    private static final Logger LOG = LogUtils.getLogger();
    static boolean show;

    private TendonCommand() {}

    static void register(final CommandDispatcher<CommandSourceStack> to, final Creatures creatures) {
        final LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("tendon");
        root.then(Commands.literal("on").executes(c -> fitting(c.getSource(), creatures, true)));
        root.then(Commands.literal("off").executes(c -> fitting(c.getSource(), creatures, false)));
        root.then(Commands.literal("show")
            .then(Commands.literal("on").executes(c -> showing(c.getSource(), true)))
            .then(Commands.literal("off").executes(c -> showing(c.getSource(), false))));
        root.then(Commands.literal("record")
            .then(Commands.literal("start").executes(c -> {
                creatures.recorder.start();
                say(c.getSource(), "tendon.command.record_start");
                return 1;
            }))
            .then(Commands.literal("stop").executes(c -> stop(c.getSource(), creatures))));
        root.then(Commands.literal("cost").executes(c -> cost(c.getSource(), creatures)));
        to.register(root);
    }

    private static int fitting(final CommandSourceStack to, final Creatures creatures, final boolean on) {
        ClientConfig.switchTo(on);
        // switched on again, every creature starts afresh rather than easing from where it stood long ago
        creatures.forget();
        if (on && !ClientConfig.enabledInFile()) say(to, "tendon.command.off_in_file", ClientConfig.FILE);
        else say(to, on ? "tendon.command.on" : "tendon.command.off");
        return 1;
    }

    private static int showing(final CommandSourceStack to, final boolean on) {
        show = on;
        say(to, on ? "tendon.command.show_on" : "tendon.command.show_off");
        return 1;
    }

    private static int stop(final CommandSourceStack to, final Creatures creatures) {
        if (!creatures.recorder.on()) {
            say(to, "tendon.command.record_none");
            return 0;
        }
        try {
            say(to, "tendon.command.record_stop", creatures.recorder.stop(FMLPaths.GAMEDIR.get()).getFileName().toString());
            return 1;
        } catch (final IOException e) {
            LOG.error("Tendon: writing the record failed", e);
            say(to, "tendon.command.record_failed");
            return 0;
        }
    }

    private static int cost(final CommandSourceStack to, final Creatures creatures) {
        final double[] r = Cost.report();
        say(to, "tendon.command.cost", number(r[0], 3), number(r[1], 3), number(r[2], 1), number(r[3], 1), (int) r[4], creatures.files());
        return 1;
    }

    private static String number(final double v, final int places) {
        return String.format(Locale.ROOT, "%." + places + "f", v);
    }

    private static void say(final CommandSourceStack to, final String key, final Object... args) {
        to.sendSuccess(() -> Component.translatable(key, args), false);
    }
}
