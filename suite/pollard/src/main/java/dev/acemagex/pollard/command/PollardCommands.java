package dev.acemagex.pollard.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import dev.acemagex.heddle.api.TestSwitch;
import dev.acemagex.pollard.rules.Lean;
import dev.acemagex.pollard.rules.Toward;
import dev.acemagex.pollard.rules.Worked;
import dev.acemagex.pollard.test.Rows;
import dev.acemagex.pollard.tree.FellOutcome;
import dev.acemagex.pollard.tree.Felling;
import dev.acemagex.pollard.tree.Trunk;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.BlockHitResult;

/**
 * {@code /pollard tree} reads a tree and {@code /pollard fell <way>} fells it: the one looked at, or the one at a position.
 * Operators only.
 */
public final class PollardCommands {

    private static final double SIGHT = 32;
    private static final SimpleCommandExceptionType NO_TREE = new SimpleCommandExceptionType(Component.translatable("pollard.command.no_tree"));

    private PollardCommands() {
    }

    public static void register(final CommandDispatcher<CommandSourceStack> dispatcher) {
        final LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("pollard").requires(s -> s.hasPermission(2));
        if (TestSwitch.on()) {
            root.then(Commands.literal("test").then(Commands.literal("row").then(Commands.argument("row", StringArgumentType.word())
                    .suggests((c, b) -> SharedSuggestionProvider.suggest(Rows.names(), b))
                    .executes(c -> {
                        final String row = StringArgumentType.getString(c, "row");
                        if (Rows.run(c.getSource().getServer().overworld(), row)) return 1;
                        c.getSource().sendFailure(Component.literal("Pollard has no row " + row));
                        return 0;
                    }))));
        }
        root.then(Commands.literal("tree")
                .executes(c -> read(c, seen(c)))
                .then(Commands.argument("at", BlockPosArgument.blockPos()).executes(c -> read(c, BlockPosArgument.getLoadedBlockPos(c, "at")))));
        final LiteralArgumentBuilder<CommandSourceStack> fell = Commands.literal("fell");
        for (final Toward way : Toward.values()) {
            if (way == Toward.AIMED) continue;
            fell.then(Commands.literal(way.getSerializedName())
                    .executes(c -> fell(c, way, seen(c)))
                    .then(Commands.argument("at", BlockPosArgument.blockPos()).executes(c -> fell(c, way, BlockPosArgument.getLoadedBlockPos(c, "at")))));
        }
        dispatcher.register(root.then(fell));
    }

    private static int read(final CommandContext<CommandSourceStack> c, final BlockPos at) throws CommandSyntaxException {
        final Trunk tree = tree(c, at);
        final Lean lean = tree.lean();
        final BlockPos base = tree.base();
        c.getSource().sendSuccess(() -> Component.translatable("pollard.command.tree", tree.species().getTextComponent(), base.getX(), base.getY(), base.getZ(),
                tree.radius() * 2, tree.height(), String.format(Locale.ROOT, "%.1f", lean.degrees()), Component.translatable("pollard.point." + lean.point())), false);
        return 1;
    }

    private static int fell(final CommandContext<CommandSourceStack> c, final Toward toward, final BlockPos at) throws CommandSyntaxException {
        final Trunk tree = tree(c, at);
        final ServerPlayer player = c.getSource().getPlayer();
        final Direction way = toward.from(tree.lean(), player == null ? null : player.getDirection());
        final Optional<Component> why = Felling.fell(tree, way, false, player, FellOutcome.ID, Worked.NOTHING);
        if (why.isPresent()) {
            c.getSource().sendFailure(why.get());
            return 0;
        }
        c.getSource().sendSuccess(() -> Component.translatable("pollard.command.fell", Component.translatable("pollard.way." + way.getSerializedName())), true);
        return 1;
    }

    private static Trunk tree(final CommandContext<CommandSourceStack> c, final BlockPos at) throws CommandSyntaxException {
        return Trunk.anywhere(c.getSource().getLevel(), at).orElseThrow(NO_TREE::create);
    }

    private static BlockPos seen(final CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        final ServerPlayer player = c.getSource().getPlayerOrException();
        if (player.pick(SIGHT, 1, false) instanceof BlockHitResult hit && hit.getType() == BlockHitResult.Type.BLOCK) return hit.getBlockPos();
        throw NO_TREE.create();
    }
}
