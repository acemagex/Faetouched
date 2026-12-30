package dev.acemagex.rote.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.acemagex.rote.Rote;
import dev.acemagex.rote.RoteThings;
import dev.acemagex.rote.golem.Golem;
import dev.acemagex.rote.test.Rows;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/** {@code /rote}: for trying the mod out and for seeing how a golem fares. Operators only. */
public final class RoteCommands {

    private RoteCommands() {
    }

    public static void register(final CommandDispatcher<CommandSourceStack> dispatcher) {
        final LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("rote").requires(s -> s.hasPermission(2));
        if (Rote.testing()) {
            root.then(Commands.literal("test").then(Commands.literal("row").then(Commands.argument("row", StringArgumentType.word())
                    .suggests((c, b) -> SharedSuggestionProvider.suggest(Rows.names(), b))
                    .executes(c -> {
                        final String row = StringArgumentType.getString(c, "row");
                        if (Rows.run(c.getSource().getServer().overworld(), row)) return 1;
                        c.getSource().sendFailure(Component.literal("Rote has no row " + row));
                        return 0;
                    }))));
        }
        root.then(Commands.literal("setup").executes(c -> setup(c.getSource())));
        root.then(Commands.literal("look").executes(c -> look(c.getSource())));
        dispatcher.register(root);
    }

    /** A place to try it: a fletching table two blocks ahead, a chest and a hearth beside where a golem would stand, and what it takes in the player's pack. */
    private static int setup(final CommandSourceStack source) throws CommandSyntaxException {
        final ServerPlayer p = source.getPlayerOrException();
        final ServerLevel level = p.serverLevel();
        final Direction ahead = p.getDirection();
        final BlockPos golem = p.blockPosition().relative(ahead);
        level.setBlock(golem.relative(ahead), Blocks.FLETCHING_TABLE.defaultBlockState(), 3);
        final BlockPos chest = golem.relative(ahead.getClockWise());
        level.setBlock(chest, Blocks.CHEST.defaultBlockState(), 3);
        if (level.getBlockEntity(chest) instanceof ChestBlockEntity c) {
            int slot = 0;
            for (final var part : List.of(Items.FLINT, Items.STICK, Items.FEATHER)) c.setItem(slot++, new ItemStack(part, 16));
        }
        level.setBlock(golem.relative(ahead.getCounterClockWise()), RoteThings.HEARTH.get().defaultBlockState(), 3);
        for (final ItemStack s : List.of(new ItemStack(Items.COAL, 4), new ItemStack(RoteThings.CHARM.get()), new ItemStack(RoteThings.BLANK.get(), 4), new ItemStack(RoteThings.BODY.get()),
                new ItemStack(Items.FLINT, 4), new ItemStack(Items.STICK, 4), new ItemStack(Items.FEATHER, 4))) ItemHandlerHelper.giveItemToPlayer(p, s);
        source.sendSuccess(() -> Component.literal("Wear the charm or hold it in your other hand, make one sheaf at the table, use a blank recording, light the hearth with coal,"
                + " set the body between chest and hearth, and lay the recording in it."), false);
        return 1;
    }

    private static int look(final CommandSourceStack source) {
        final Optional<Golem> near = source.getLevel().getEntitiesOfClass(Golem.class, net.minecraft.world.phys.AABB.ofSize(source.getPosition(), 32, 32, 32)).stream()
                .min(Comparator.comparingDouble(g -> g.distanceToSqr(source.getPosition())));
        if (near.isEmpty()) {
            source.sendFailure(Component.literal("No golem within 16 blocks."));
            return 0;
        }
        final Golem g = near.get();
        final String hands = g.work().hands().stream().map(ItemStack::toString).collect(Collectors.joining(", "));
        source.sendSuccess(() -> Component.empty().append(g.says()).append(Component.literal("; acts played: " + g.work().played() + "; in its hands: " + (hands.isEmpty() ? "nothing" : hands))), false);
        return 1;
    }
}
