package dev.acemagex.nock.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.acemagex.heddle.api.TestSwitch;
import dev.acemagex.nock.item.NockItems;
import dev.acemagex.nock.rules.Bow;
import dev.acemagex.nock.rules.Figures;
import dev.acemagex.nock.rules.Limbs;
import dev.acemagex.nock.rules.Shot;
import dev.acemagex.nock.stick.NockBlocks;
import dev.acemagex.nock.stick.StickBlock;
import dev.acemagex.nock.stick.StickEntity;
import dev.acemagex.nock.test.Rows;
import java.util.Collections;
import java.util.Random;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/** {@code /nock}: for trying the mod out and for checking what the server holds. Operators only. */
public final class NockCommands {

    private NockCommands() {
    }

    public static void register(final CommandDispatcher<CommandSourceStack> dispatcher) {
        final LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("nock").requires(s -> s.hasPermission(2));
        if (TestSwitch.on()) {
            root.then(Commands.literal("test").then(Commands.literal("row").then(Commands.argument("row", StringArgumentType.word())
                    .suggests((c, b) -> SharedSuggestionProvider.suggest(Rows.names(), b))
                    .executes(c -> {
                        final String row = StringArgumentType.getString(c, "row");
                        if (Rows.run(c.getSource().getServer().overworld(), row)) return 1;
                        c.getSource().sendFailure(Component.literal("Nock has no row " + row));
                        return 0;
                    }))));
        }
        dispatcher.register(root
                .then(Commands.literal("look").executes(c -> {
                    c.getSource().sendSuccess(() -> Describe.looked(c.getSource().getPlayer(), "server"), false);
                    return 1;
                }))
                .then(Commands.literal("bow").executes(c -> {
                    final ServerPlayer player = c.getSource().getPlayerOrException();
                    give(player, rough(player));
                    return 1;
                }))
                .then(Commands.literal("longbow").then(Commands.argument("weight", DoubleArgumentType.doubleArg(0.1, 2)).then(Commands.argument("trueness", DoubleArgumentType.doubleArg(0, 1)).executes(c -> {
                    give(c.getSource().getPlayerOrException(), NockItems.longbow(new Shot(DoubleArgumentType.getDouble(c, "weight"), DoubleArgumentType.getDouble(c, "trueness"))));
                    return 1;
                }))))
                .then(Commands.literal("setup").executes(c -> setup(c, false)).then(Commands.literal("tillered").executes(c -> setup(c, true)))));
    }

    private static ItemStack rough(final ServerPlayer player) {
        return NockItems.roughBow(Bow.rough(new Random(player.getRandom().nextLong()), Figures.PLACEHOLDER));
    }

    private static void give(final ServerPlayer player, final ItemStack stack) {
        ItemHandlerHelper.giveItemToPlayer(player, stack); // the inventory's own add loses it when a creative player's is full
    }

    /** A stick two blocks ahead with a rough bow on it, a knife and a second rough bow; or one that is tillered, and strings for it. */
    private static int setup(final CommandContext<CommandSourceStack> c, final boolean tillered) throws CommandSyntaxException {
        final ServerPlayer player = c.getSource().getPlayerOrException();
        final ServerLevel level = player.serverLevel();
        final Direction ahead = player.getDirection();
        final BlockPos foot = player.blockPosition().relative(ahead, 2);
        if (!level.getBlockState(foot).canBeReplaced() || !level.getBlockState(foot.above()).canBeReplaced()) {
            c.getSource().sendFailure(Component.translatable("nock.command.no_space"));
            return 0;
        }
        final BlockState state = NockBlocks.TILLERING_STICK.get().defaultBlockState().setValue(StickBlock.FACING, ahead.getOpposite());
        level.setBlockAndUpdate(foot, state);
        level.setBlockAndUpdate(foot.above(), state.setValue(StickBlock.HALF, DoubleBlockHalf.UPPER));
        final ItemStack bow = tillered ? NockItems.roughBow(new Bow(new Limbs(Collections.nCopies(Limbs.PARTS, 1.0)), 0, 0)) : rough(player);
        if (level.getBlockEntity(foot) instanceof StickEntity stick) stick.lay(bow);
        if (tillered) {
            give(player, new ItemStack(NockItems.BOWSTRING.get(), 3));
            give(player, bow);
        } else {
            give(player, new ItemStack(NockItems.DRAWKNIFE.get()));
            give(player, rough(player));
        }
        c.getSource().sendSuccess(() -> Component.translatable(tillered ? "nock.command.setup_tillered" : "nock.command.setup"), false);
        return 1;
    }
}
