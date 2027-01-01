package dev.acemagex.stint.golem;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.acemagex.stint.Stint;
import dev.acemagex.stint.golem.test.Rows;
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

/** {@code /stint golem}: the switch, a place to try golems, and how one fares. Operators only. */
public final class GolemCommands {

    private GolemCommands() {
    }

    public static void register(final CommandDispatcher<CommandSourceStack> dispatcher) {
        final LiteralArgumentBuilder<CommandSourceStack> golem = Commands.literal("golem");
        if (Stint.TEST) {
            golem.then(Commands.literal("test").then(Commands.literal("row").then(Commands.argument("row", StringArgumentType.word())
                    .suggests((c, b) -> SharedSuggestionProvider.suggest(Rows.names(), b))
                    .executes(c -> {
                        final String row = StringArgumentType.getString(c, "row");
                        if (Rows.run(c.getSource().getServer().overworld(), row)) return 1;
                        c.getSource().sendFailure(Component.literal("golems have no row " + row));
                        return 0;
                    }))));
        }
        golem.then(Commands.literal("setup").executes(c -> setup(c.getSource())));
        golem.then(Commands.literal("look").executes(c -> look(c.getSource())));
        golem.then(Commands.literal("on").executes(c -> turn(c.getSource(), true, "Golems are switched on. Who joins from now on finds their things in the creative menu, too.")));
        golem.then(Commands.literal("off").executes(c -> turn(c.getSource(), false, "Golems are switched off. What the world holds of them stands still.")));
        dispatcher.register(Commands.literal("stint").requires(s -> s.hasPermission(2)).then(golem));
    }

    private static int turn(final CommandSourceStack source, final boolean on, final String said) {
        Switch.set(on);
        source.sendSuccess(() -> Component.literal(said), true);
        return 1;
    }

    /** A place to try it: a fletching table two blocks ahead, a chest and a hearth beside where a golem would stand, and what it takes in the player's pack. */
    private static int setup(final CommandSourceStack source) throws CommandSyntaxException {
        if (!Switch.on()) {
            source.sendFailure(Component.literal("Golems are switched off: /stint golem on"));
            return 0;
        }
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
        level.setBlock(golem.relative(ahead.getCounterClockWise()), GolemThings.HEARTH.get().defaultBlockState(), 3);
        for (final ItemStack s : List.of(new ItemStack(Items.COAL, 4), new ItemStack(GolemThings.CHARM.get()), new ItemStack(GolemThings.BLANK.get(), 4), new ItemStack(GolemThings.BODY.get()),
                new ItemStack(Items.FLINT, 4), new ItemStack(Items.STICK, 4), new ItemStack(Items.FEATHER, 4))) ItemHandlerHelper.giveItemToPlayer(p, s);
        source.sendSuccess(() -> Component.literal("Wear the charm or hold it in your other hand, make one sheaf at the table, use a blank recording, light the hearth with coal,"
                + " set the body between chest and hearth, and show it the recording."), false);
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
        source.sendSuccess(() -> Component.empty().append(g.says()).append(Component.literal("; acts played: " + g.work().played() + (g.work().waiting() ? ", and it waits for the right moment" : "") + "; in its hands: " + (hands.isEmpty() ? "nothing" : hands))), false);
        return 1;
    }
}
