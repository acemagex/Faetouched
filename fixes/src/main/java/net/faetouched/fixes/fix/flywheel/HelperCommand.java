package net.faetouched.fixes.fix.flywheel;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.common.NeoForge;

/** {@code /flywheel_helpers}: says which state {@link HelperThreads} is in, or changes it until the game closes. */
public final class HelperCommand {

    private HelperCommand() {
    }

    public static void setup() {
        NeoForge.EVENT_BUS.addListener(RegisterClientCommandsEvent.class, event -> event.getDispatcher().register(command()));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> command() {
        final LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("flywheel_helpers")
                .executes(context -> tell(context.getSource()));
        for (HelperThreads.State state : HelperThreads.State.values()) {
            root.then(Commands.literal(state.word()).executes(context -> {
                HelperThreads.use(state);
                return tell(context.getSource());
            }));
        }
        return root;
    }

    private static int tell(CommandSourceStack source) {
        source.sendSuccess(() -> Component.literal("Flywheel's helper threads: " + HelperThreads.describe()), false);
        return 1;
    }
}
