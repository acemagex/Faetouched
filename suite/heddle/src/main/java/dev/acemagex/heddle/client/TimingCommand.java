package dev.acemagex.heddle.client;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

/**
 * {@code /heddle timing}, a client command (B-138; a branch of {@code /heddle} since 0.18.0, was {@code /heddletiming}): with no word, the timing
 * readout's running means and spreads, whether it is on, and where its file is; {@code reset} starts the figures
 * again (the file goes on). The readout itself is switched by the client setting {@code timing.timing_readout}.
 */
final class TimingCommand {

    private final TimingReadout readout;

    TimingCommand(final TimingReadout readout) {
        this.readout = readout;
    }

    void register(final CommandDispatcher<CommandSourceStack> dispatcher) {
        dev.acemagex.heddle.command.CommandPaths.under(dispatcher, 0, "heddletiming", Commands.literal("timing").executes(this::show)
                .then(Commands.literal("reset").executes(this::reset)));
    }

    private int show(final CommandContext<CommandSourceStack> ctx) {
        final String state = readout.on() ? "on" : "off (set timing_readout = true under [timing] in config/heddle-client.toml)";
        ctx.getSource().sendSystemMessage(Component.literal("[timing] readout " + state));
        ctx.getSource().sendSystemMessage(Component.literal("[timing] mean " + readout.summary()));
        if (readout.logPath() != null) ctx.getSource().sendSystemMessage(Component.literal("[timing] file " + readout.logPath()));
        return 1;
    }

    private int reset(final CommandContext<CommandSourceStack> ctx) {
        readout.reset();
        ctx.getSource().sendSystemMessage(Component.literal("[timing] figures reset"));
        return 1;
    }
}
