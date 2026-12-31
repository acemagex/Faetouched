package net.faetouched.faults;

import java.lang.reflect.Method;

import com.google.common.base.Stopwatch;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The server row of {@code astages_stopwatch} (tools/fixes-server.js). {@code stopwatch leave} leaves AStages' one stopwatch
 * running, as an error in its list for EMI does. {@code stopwatch join} then has a player join as any does, and says whether
 * they came in or which error put them out.
 */
final class LeftRunning {

    private static final Logger LOG = LoggerFactory.getLogger("faetouched_faults");

    private LeftRunning() {
    }

    static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("stopwatch")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("leave").executes(c -> leave()))
                .then(Commands.literal("join").executes(c -> join(c.getSource()))));
    }

    private static int leave() {
        try {
            final Stopwatch shared = shared();
            if (!shared.isRunning()) shared.start();
            // its half for EMI has no work on a server: only loading it shows whether the mixin finds its place
            final Method list = Class.forName("com.alessandro.astages.api.viewer.EntryViewerManager").getDeclaredMethod("buildCache");
            LOG.info("[stopwatch] left running, {} is loaded", list);
            return 1;
        } catch (ReflectiveOperationException | LinkageError e) {
            LOG.error("[stopwatch] FAIL", e);
            return 0;
        }
    }

    private static int join(CommandSourceStack source) {
        String put = null;
        try {
            Guest.join(source);
        } catch (RuntimeException e) {
            put = e.toString();
        }
        try {
            LOG.info("[stopwatch] {}, shared one running: {}", put == null ? "the player is in" : "the player is put out: " + put, shared().isRunning());
            return 1;
        } catch (ReflectiveOperationException e) {
            LOG.error("[stopwatch] FAIL", e);
            return 0;
        }
    }

    private static Stopwatch shared() throws ReflectiveOperationException {
        final var field = Class.forName("com.alessandro.astages.AStages").getDeclaredField("TIMER");
        field.setAccessible(true);
        return (Stopwatch) field.get(null);
    }
}
