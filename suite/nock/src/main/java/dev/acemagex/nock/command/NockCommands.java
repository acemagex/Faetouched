package dev.acemagex.nock.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.acemagex.heddle.api.TestSwitch;
import dev.acemagex.nock.arrow.TrueStep;
import dev.acemagex.nock.item.LongbowItem;
import dev.acemagex.nock.item.NockItems;
import dev.acemagex.nock.rules.Bow;
import dev.acemagex.nock.rules.Figures;
import dev.acemagex.nock.rules.Limbs;
import dev.acemagex.nock.rules.Shot;
import dev.acemagex.nock.rules.Truing;
import dev.acemagex.nock.stick.NockBlocks;
import dev.acemagex.nock.stick.StickBlock;
import dev.acemagex.nock.stick.StickEntity;
import dev.acemagex.nock.test.Rows;
import dev.acemagex.stint.api.ActResult;
import dev.acemagex.stint.api.RecordView;
import dev.acemagex.stint.api.StintApi;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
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
            // one part so many pixels off, the others true: for pictures and tests
            root.then(Commands.literal("test").then(Commands.literal("stand").then(Commands.argument("part", StringArgumentType.word())
                    .suggests((c, b) -> SharedSuggestionProvider.suggest(Arrays.stream(Truing.Part.values()).map(Truing.Part::key), b))
                    .then(Commands.argument("pixels", DoubleArgumentType.doubleArg(0, 4)).executes(NockCommands::stand)))));
        }
        dispatcher.register(root
                .then(Commands.literal("look").executes(c -> {
                    c.getSource().sendSuccess(() -> Describe.looked(c.getSource().getPlayer(), "server"), false);
                    return 1;
                }))
                .then(Commands.literal("arrows").executes(c -> {
                    final Optional<RecordView> arrow = arrow(c.getSource().getPlayerOrException());
                    c.getSource().sendSuccess(() -> arrow.map(r -> Component.literal("server: " + Describe.arrow(r))).orElseGet(() -> Component.translatable("nock.command.no_arrow")), false);
                    return arrow.isPresent() ? 1 : 0;
                }))
                .then(Commands.literal("bow").executes(c -> {
                    final ServerPlayer player = c.getSource().getPlayerOrException();
                    give(player, rough(c));
                    return 1;
                }))
                .then(Commands.literal("longbow").then(Commands.argument("weight", DoubleArgumentType.doubleArg(0.1, 2)).then(Commands.argument("trueness", DoubleArgumentType.doubleArg(0, 1)).executes(c -> {
                    give(c.getSource().getPlayerOrException(), NockItems.longbow(new Shot(DoubleArgumentType.getDouble(c, "weight"), DoubleArgumentType.getDouble(c, "trueness"))));
                    return 1;
                }))))
                .then(Commands.literal("setup")
                        .executes(c -> setup(c, "nock.command.setup", rough(c), new ItemStack(NockItems.DRAWKNIFE.get()), rough(c)))
                        .then(Commands.literal("tillered").executes(c -> setup(c, "nock.command.setup_tillered", tillered(), new ItemStack(NockItems.BOWSTRING.get(), 3), tillered())))
                        .then(Commands.literal("unstrung").executes(c -> setup(c, "nock.command.setup_unstrung", LongbowItem.withoutString(NockItems.longbow(new Shot(1, 0.95))),
                                new ItemStack(NockItems.BOWSTRING.get(), 3), nearlyWorn(), new ItemStack(Items.ARROW, 16))))
                        .then(Commands.literal("arrows").executes(NockCommands::setupArrows))
                        .then(Commands.literal("stave").executes(NockCommands::setupStave))));
    }

    /** The arrow being made nearest to a player. */
    private static Optional<RecordView> arrow(final ServerPlayer player) {
        return BlockPos.betweenClosedStream(player.blockPosition().offset(-5, -2, -5), player.blockPosition().offset(5, 2, 5)).map(BlockPos::immutable)
                .sorted(Comparator.comparingDouble(pos -> pos.distToCenterSqr(player.position())))
                .flatMap(pos -> StintApi.records(player.server).at(player.level().dimension(), pos).stream())
                .filter(r -> r.steps().stream().anyMatch(s -> s.type().equals(TrueStep.ID))).findFirst();
    }

    private static int stand(final CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        final Optional<RecordView> arrow = arrow(c.getSource().getPlayerOrException());
        if (arrow.isEmpty()) {
            c.getSource().sendFailure(Component.translatable("nock.command.no_arrow"));
            return 0;
        }
        final String part = StringArgumentType.getString(c, "part");
        final double pixels = DoubleArgumentType.getDouble(c, "pixels");
        final Truing stands = new Truing(Arrays.stream(Truing.Part.values()).map(p -> p.key().equals(part) ? new Truing.Off(pixels, 0) : Truing.Off.NONE).toList(), 0);
        if (StintApi.stints().act(c.getSource().getPlayerOrException(), arrow.get().identity(), arrow.get().steps().getFirst().id(), new TrueStep.Act.Stand(stands)) instanceof ActResult.Refused no) {
            c.getSource().sendFailure(no.reason());
            return 0;
        }
        c.getSource().sendSuccess(() -> Component.literal("server: " + part + " " + pixels + " pixels off"), false);
        return 1;
    }

    /** A fletching table two blocks ahead, and the parts of eight sheaves with a bow to shoot them. */
    private static int setupArrows(final CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        final ServerPlayer player = c.getSource().getPlayerOrException();
        final ServerLevel level = player.serverLevel();
        final BlockPos table = player.blockPosition().relative(player.getDirection(), 2);
        if (!level.getBlockState(table).canBeReplaced() || !level.getBlockState(table.above()).canBeReplaced()) {
            c.getSource().sendFailure(Component.translatable("nock.command.no_space"));
            return 0;
        }
        level.setBlockAndUpdate(table, Blocks.FLETCHING_TABLE.defaultBlockState());
        level.setBlockAndUpdate(table.above(), Blocks.AIR.defaultBlockState());
        for (final Item part : List.of(Items.FLINT, Items.STICK, Items.FEATHER)) give(player, new ItemStack(part, 8));
        give(player, NockItems.longbow(new Shot(1, 1)));
        c.getSource().sendSuccess(() -> Component.translatable("nock.command.setup_arrows"), false);
        return 1;
    }

    /** What a bow is begun with. The player sets a stave up where they like. */
    private static int setupStave(final CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        final ServerPlayer player = c.getSource().getPlayerOrException();
        give(player, new ItemStack(NockItems.BOW_STAVE.get(), 3));
        give(player, new ItemStack(NockItems.DRAWKNIFE.get()));
        c.getSource().sendSuccess(() -> Component.translatable("nock.command.setup_stave"), false);
        return 1;
    }

    private static ItemStack rough(final CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        return NockItems.roughBow(Bow.rough(new Random(c.getSource().getPlayerOrException().getRandom().nextLong()), Figures.PLACEHOLDER));
    }

    private static ItemStack tillered() {
        return NockItems.roughBow(new Bow(Limbs.even(1), 0, 0));
    }

    /** A longbow whose string bears one more shot. */
    private static ItemStack nearlyWorn() {
        final ItemStack bow = NockItems.longbow(new Shot(1, 0.95));
        bow.setDamageValue(bow.getMaxDamage() - 1);
        return bow;
    }

    private static void give(final ServerPlayer player, final ItemStack stack) {
        ItemHandlerHelper.giveItemToPlayer(player, stack); // the inventory's own add loses it when a creative player's is full
    }

    /** A stick two blocks ahead with a bow on it, and what is needed to work on it. */
    private static int setup(final CommandContext<CommandSourceStack> c, final String says, final ItemStack laid, final ItemStack... given) throws CommandSyntaxException {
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
        if (level.getBlockEntity(foot) instanceof StickEntity stick) stick.lay(laid);
        for (final ItemStack stack : given) give(player, stack);
        c.getSource().sendSuccess(() -> Component.translatable(says), false);
        return 1;
    }
}
