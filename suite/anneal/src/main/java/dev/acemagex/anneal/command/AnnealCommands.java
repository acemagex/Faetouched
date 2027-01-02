package dev.acemagex.anneal.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.acemagex.anneal.data.AnnealData;
import dev.acemagex.anneal.data.Definitions;
import dev.acemagex.anneal.data.WorkFile;
import dev.acemagex.anneal.piece.AnnealItems;
import dev.acemagex.anneal.rules.Metal;
import dev.acemagex.anneal.station.AnnealBlocks;
import dev.acemagex.anneal.station.AnvilEntity;
import dev.acemagex.anneal.station.BloomeryBlock;
import dev.acemagex.anneal.station.HearthEntity;
import dev.acemagex.anneal.station.StationBlock;
import dev.acemagex.anneal.station.TroughEntity;
import dev.acemagex.anneal.test.Rows;
import dev.acemagex.heddle.api.TestSwitch;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;

/** {@code /anneal}: for trying the mod out and for checking what the server holds. Operators only. */
public final class AnnealCommands {

    private AnnealCommands() {
    }

    public static void register(final CommandDispatcher<CommandSourceStack> dispatcher) {
        final LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("anneal").requires(s -> s.hasPermission(2));
        if (TestSwitch.on()) {
            root.then(Commands.literal("test").then(Commands.literal("row").then(Commands.argument("row", StringArgumentType.word())
                    .suggests((c, b) -> SharedSuggestionProvider.suggest(Rows.names(), b))
                    .executes(c -> {
                        final String row = StringArgumentType.getString(c, "row");
                        if (Rows.run(c.getSource().getServer().overworld(), row)) return 1;
                        c.getSource().sendFailure(Component.literal("Anneal has no row " + row));
                        return 0;
                    }))));
        }
        dispatcher.register(root
                .then(Commands.literal("look").executes(c -> {
                    c.getSource().sendSuccess(() -> Describe.looked(c.getSource().getPlayer(), "server"), false);
                    return 1;
                }))
                .then(Commands.literal("piece").then(Commands.argument("work", ResourceLocationArgument.id())
                        .suggests((c, b) -> SharedSuggestionProvider.suggestResource(AnnealData.server().works().keySet(), b))
                        .executes(c -> piece(c, Double.NaN))
                        .then(Commands.argument("degrees", DoubleArgumentType.doubleArg(-300, 10_000)).executes(c -> piece(c, DoubleArgumentType.getDouble(c, "degrees"))))))
                .then(Commands.literal("setup").executes(AnnealCommands::setup)));
    }

    private static int piece(final CommandContext<CommandSourceStack> c, final double degrees) throws CommandSyntaxException {
        final ServerPlayer player = c.getSource().getPlayerOrException();
        final ResourceLocation id = ResourceLocationArgument.getId(c, "work");
        final Definitions<Item> defs = AnnealData.server();
        final WorkFile<Item> work = defs.works().get(id);
        final Metal metal = work == null ? null : defs.metals().get(work.metal());
        if (metal == null) {
            c.getSource().sendFailure(Component.translatable("anneal.command.no_work", id.toString()));
            return 0;
        }
        final ItemStack stack = AnnealItems.piece(id, Double.isNaN(degrees) ? metal.air() : degrees, player.level().getGameTime());
        if (!player.getInventory().add(stack)) player.drop(stack, false);
        return 1;
    }

    /** A small forge three blocks ahead, a blade's pattern at its anvil, a hammer, blanks, ore and fuel, and survival mode, which the visits need. */
    private static int setup(final CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        final ServerPlayer player = c.getSource().getPlayerOrException();
        final ServerLevel level = player.serverLevel();
        final Direction ahead = player.getDirection();
        final BlockPos middle = player.blockPosition().relative(ahead, 3);
        final BlockPos hearth = middle.relative(ahead.getCounterClockWise());
        final BlockPos anvil = middle.relative(ahead.getClockWise());
        final BlockPos bloomery = hearth.relative(ahead.getCounterClockWise());
        for (final BlockPos pos : new BlockPos[] {bloomery, hearth, middle, anvil}) {
            if (!level.getBlockState(pos).canBeReplaced() || !level.getBlockState(pos.above()).canBeReplaced()) {
                c.getSource().sendFailure(Component.translatable("anneal.command.no_space"));
                return 0;
            }
        }
        for (final BlockPos pos : new BlockPos[] {bloomery, hearth, middle, anvil}) {
            if (level.getBlockState(pos.below()).canBeReplaced()) level.setBlockAndUpdate(pos.below(), Blocks.STONE_BRICKS.defaultBlockState());
            level.setBlockAndUpdate(pos.above(), Blocks.AIR.defaultBlockState());
        }
        level.setBlockAndUpdate(bloomery, AnnealBlocks.BLOOMERY.get().defaultBlockState().setValue(BloomeryBlock.FACING, ahead.getOpposite()));
        level.setBlockAndUpdate(hearth, AnnealBlocks.FORGE_HEARTH.get().defaultBlockState().setValue(StationBlock.FACING, ahead.getOpposite()));
        if (level.getBlockEntity(hearth) instanceof HearthEntity fire) fire.setFuel(new ItemStack(Items.CHARCOAL, 16));
        level.setBlockAndUpdate(anvil, AnnealBlocks.SMITHS_ANVIL.get().defaultBlockState().setValue(StationBlock.FACING, ahead.getClockWise()));
        if (level.getBlockEntity(anvil) instanceof AnvilEntity stands) stands.setPattern(new ItemStack(AnnealItems.BLADE_PATTERN.get()), ahead.getOpposite());
        level.setBlockAndUpdate(middle, AnnealBlocks.QUENCH_TROUGH.get().defaultBlockState().setValue(StationBlock.FACING, ahead.getOpposite()));
        if (level.getBlockEntity(middle) instanceof TroughEntity trough) trough.fill(new FluidStack(Fluids.WATER, FluidType.BUCKET_VOLUME));
        player.setGameMode(GameType.SURVIVAL);
        for (final ItemStack stack : new ItemStack[] {new ItemStack(AnnealItems.SMITHS_HAMMER.get()), new ItemStack(AnnealItems.RAW_LUMP.get(), 4), new ItemStack(AnnealItems.BLADE_BLANK.get(), 8),
                new ItemStack(Items.RAW_IRON, 16), new ItemStack(Items.CHARCOAL, 32), new ItemStack(Items.COAL, 16), new ItemStack(Items.FLINT_AND_STEEL)}) {
            if (!player.getInventory().add(stack)) player.drop(stack, false);
        }
        c.getSource().sendSuccess(() -> Component.translatable("anneal.command.setup"), false);
        return 1;
    }
}
