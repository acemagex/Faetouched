package dev.acemagex.lode.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.acemagex.lode.gen.Generator;
import dev.acemagex.lode.test.LodeTestCommand;
import java.util.function.Supplier;
import dev.acemagex.lode.api.GeneratorStats;
import dev.acemagex.lode.api.LodeApi;
import dev.acemagex.lode.api.VeinRecord;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.chunk.LevelChunk;
import dev.acemagex.lode.Lode;
import dev.acemagex.lode.rod.DowsingServer;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * {@code /lode stats}, {@code /lode here}, {@code /lode rod <file>} (B-173: a dowsing rod attuned to that
 * {@code lode:rod} file) and {@code /lode rod} (B-180: what the held rod knows), for operators (sketch section 9).
 * Plain text, for logs and tests.
 */
public final class LodeCommands {

    private LodeCommands() {
    }

    /** @param test the generator for {@code /lode test}, or {@code null} outside a test server (-Dlode.test=true) */
    public static void register(final CommandDispatcher<CommandSourceStack> dispatcher, final Supplier<Generator> test) {
        final LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("lode").requires(s -> s.hasPermission(2));
        if (test != null) {
            root.then(LodeTestCommand.node(test));
        }
        dispatcher.register(root
                .then(Commands.literal("stats").executes(c -> {
                    final GeneratorStats s = LodeApi.stats();
                    final String text = String.format(java.util.Locale.ROOT,
                            "[lode] chunks %d, with veins %d, veins %d, failed searches %d, recheck failures %d, pending marked %d, finished %d, given up %d, write failures %d, mean %.1f us, max %.1f us",
                            s.chunks(), s.chunksWithVeins(), s.veins(), s.failedSearches(), s.recheckFailures(),
                            s.pendingMarked(), s.pendingFinished(), s.gaveUp(), s.writeFailures(),
                            s.meanMicrosPerChunk(), s.maxNanos() / 1000.0);
                    c.getSource().sendSuccess(() -> Component.literal(text), false);
                    return (int) Math.min(Integer.MAX_VALUE, s.veins());
                }))
                .then(Commands.literal("rod").executes(c -> {
                    // B-180: what the held rod knows, so a rod that finds nothing is never silent
                    final List<String> lines = Lode.dowsing().report(c.getSource().getPlayerOrException());
                    for (final String line : lines) {
                        c.getSource().sendSuccess(() -> Component.literal(line), false);
                    }
                    return lines.size();
                }).then(Commands.argument("file", ResourceLocationArgument.id()).executes(c -> {
                    // B-173: a dowsing rod attuned to a lode:rod file, into the player's hands
                    final ResourceLocation file = ResourceLocationArgument.getId(c, "file");
                    if (DowsingServer.rodSpec(c.getSource().getLevel(), file) == null) {
                        c.getSource().sendFailure(Component.literal("[lode] no lode:rod file " + file));
                        return 0;
                    }
                    final ItemStack rod = new ItemStack(Lode.DOWSING_ROD.get());
                    rod.set(Lode.ATTUNEMENT.get(), file);
                    c.getSource().getPlayerOrException().getInventory().placeItemBackInInventory(rod);
                    c.getSource().sendSuccess(() -> Component.literal("[lode] a dowsing rod attuned to " + file), false);
                    return 1;
                })))
                .then(Commands.literal("here").executes(c -> {
                    final BlockPos at = BlockPos.containing(c.getSource().getPosition());
                    final LevelChunk chunk = c.getSource().getLevel().getChunkAt(at);
                    final List<VeinRecord> v = LodeApi.veinsIn(chunk);
                    final StringBuilder b = new StringBuilder("[lode] chunk " + chunk.getPos() + ": " + v.size() + " vein(s)");
                    if (LodeApi.pending(chunk)) {
                        b.append(", marked to finish");
                    }
                    for (final VeinRecord r : v) {
                        b.append("; ").append(r.ore()).append(" size ").append(r.size()).append(" at ").append(r.centre().toShortString());
                    }
                    c.getSource().sendSuccess(() -> Component.literal(b.toString()), false);
                    return v.size();
                })));
    }
}
