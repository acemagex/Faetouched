package dev.acemagex.effluvia.test;

import static dev.acemagex.effluvia.test.LiveRows.AT;
import static dev.acemagex.effluvia.test.LiveRows.box;
import static dev.acemagex.effluvia.test.LiveRows.layers;
import static dev.acemagex.effluvia.test.TestCommand.require;

import dev.acemagex.effluvia.cloud.CloudBlock;
import dev.acemagex.effluvia.gear.Detecting;
import dev.acemagex.effluvia.gear.GearTypes;
import dev.acemagex.effluvia.test.LiveRows.Scene;
import dev.acemagex.effluvia.world.GasService;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;

/** The rows on collectors, filters, masks, detectors and sensors. */
final class GearRows {

    private GearRows() {
    }

    private static void cloud(final ServerLevel level, final BlockPos pos, final CloudBlock cloud, final int layers) {
        level.setBlock(pos, cloud.defaultBlockState().setValue(CloudBlock.LAYERS, layers), Block.UPDATE_ALL);
    }

    private static FluidStack held(final ServerLevel level, final BlockPos pos) {
        final IFluidHandler tank = level.getCapability(Capabilities.FluidHandler.BLOCK, pos, null);
        require(tank != null, "the tank does not answer where no side is named");
        return tank.getFluidInTank(0);
    }

    /** A cloud on one side of the collector and a block that gives gas at every turn on the other. */
    static Scene collector() {
        final BlockPos at = AT.east();
        return new Scene("collector", "a layer a turn from the cloud and one from the ice, reached and saved as it should be")
                .then(1, level -> {
                    box(level, at.east());
                    level.setBlock(at, TestClouds.COLLECTOR.get().defaultBlockState(), Block.UPDATE_ALL);
                    level.setBlock(at.east(), Blocks.PACKED_ICE.defaultBlockState(), Block.UPDATE_ALL);
                    cloud(level, AT, TestClouds.RISING.get(), 8);
                })
                .then(45, level -> {
                    final FluidStack has = held(level, at);
                    final int left = layers(level, AT, TestClouds.RISING.get());
                    require(has.is(Fluids.WATER), "the tank holds " + has);
                    require(left <= 5 && left >= 3, "in 45 ticks the cloud went from 8 layers to " + left);
                    require(has.getAmount() == (8 - left) * 250, "the tank holds " + has.getAmount() + " mB, and the cloud lost " + (8 - left) + " layers");
                    require(level.getBlockState(at.east()).is(Blocks.PACKED_ICE), "the ice was used up");
                    for (final Direction side : Direction.values()) {
                        require(level.getCapability(Capabilities.FluidHandler.BLOCK, at, side) != null, "no pipe reaches the tank from " + side);
                        final IItemHandler filter = level.getCapability(Capabilities.ItemHandler.BLOCK, at, side);
                        require((filter != null) == (side.getAxis() == Direction.Axis.Y), "a hopper at " + side + " gets " + filter);
                    }
                    require(level.getCapability(Capabilities.ItemHandler.BLOCK, at, null) == null, "the filter answers where no side is named");
                    saved(level, at, has);
                });
    }

    private static void saved(final ServerLevel level, final BlockPos at, final FluidStack has) {
        final IItemHandler filter = level.getCapability(Capabilities.ItemHandler.BLOCK, at, Direction.UP);
        require(!filter.insertItem(0, new ItemStack(Items.STONE), true).isEmpty(), "the slot takes a stone");
        require(filter.insertItem(0, imprinted(Fluids.WATER), false).isEmpty(), "the slot takes no filter");
        final CompoundTag tag = level.getBlockEntity(at).saveWithFullMetadata(level.registryAccess());
        level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        discardDrops(level);
        level.setBlock(at, TestClouds.COLLECTOR.get().defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlockEntity(BlockEntity.loadStatic(at, level.getBlockState(at), tag, level.registryAccess()));
        require(FluidStack.matches(held(level, at), has), "saved with " + has + ", loaded with " + held(level, at));
        final ItemStack back = level.getCapability(Capabilities.ItemHandler.BLOCK, at, Direction.UP).getStackInSlot(0);
        require(ItemStack.matches(back, imprinted(Fluids.WATER)), "saved with a filter, loaded with " + back);
    }

    private static ItemStack imprinted(final Fluid fluid) {
        final ItemStack stack = new ItemStack(TestClouds.IMPRINTED.get());
        stack.set(GearTypes.FILTERS, BuiltInRegistries.FLUID.getKey(fluid));
        return stack;
    }

    /** At the collector, with what is in the hand, as the game does it for a player. */
    private static void click(final ServerLevel level, final FakePlayer player) {
        player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(AT), Direction.EAST, AT, false));
    }

    private static List<ItemEntity> drops(final ServerLevel level) {
        return level.getEntitiesOfClass(ItemEntity.class, new AABB(AT).inflate(4));
    }

    private static void discardDrops(final ServerLevel level) {
        drops(level).forEach(ItemEntity::discard);
    }

    static Scene filter() {
        final BlockPos beside = AT.east();
        return new Scene("filter", "a filter is imprinted at a gas in sight, rules what its collector draws, and drops with it")
                .then(1, level -> {
                    box(level, AT.east(4));
                    level.setBlock(AT, TestClouds.COLLECTOR.get().defaultBlockState(), Block.UPDATE_ALL);
                    cloud(level, AT.east(2), TestClouds.RISING.get(), 4);
                    final FakePlayer player = FakePlayerFactory.getMinecraft(level);
                    player.getInventory().clearContent();
                    player.setShiftKeyDown(false);
                    final Vec3 eye = Vec3.atCenterOf(AT.east(4));
                    player.moveTo(eye.x, eye.y - player.getEyeHeight(), eye.z, 90, 0);
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(TestClouds.FILTER.get(), 2));
                    player.gameMode.useItem(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND);
                    require(layers(level, AT.east(2), TestClouds.RISING.get()) == 3, "the cloud of 4 layers has " + layers(level, AT.east(2), TestClouds.RISING.get()));
                    require(player.getMainHandItem().getCount() == 1, "of 2 blank filters " + player.getMainHandItem().getCount() + " are left");
                    require(player.getInventory().contains(imprinted(Fluids.WATER)), "no filter for the gas in sight");
                    player.getInventory().clearContent();
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(TestClouds.FILTER.get()));
                    player.gameMode.useItem(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND);
                    require(ItemStack.matches(player.getMainHandItem(), imprinted(Fluids.WATER)), "the last blank filter became " + player.getMainHandItem());
                    player.setShiftKeyDown(true);
                    click(level, player);
                    require(player.getMainHandItem().isEmpty(), "the filter stayed in the hand: " + player.getMainHandItem());
                    click(level, player);
                    require(ItemStack.matches(player.getMainHandItem(), imprinted(Fluids.WATER)), "sneaking with empty hands took out " + player.getMainHandItem());
                    player.setItemInHand(InteractionHand.MAIN_HAND, imprinted(Fluids.LAVA));
                    click(level, player);
                    player.setItemInHand(InteractionHand.MAIN_HAND, imprinted(Fluids.WATER));
                    click(level, player);
                    require(ItemStack.matches(player.getMainHandItem(), imprinted(Fluids.LAVA)), "for the new filter it gave back " + player.getMainHandItem());
                    player.setShiftKeyDown(false);
                    player.getInventory().clearContent();
                    level.setBlock(AT.east(2), Blocks.GLASS.defaultBlockState(), Block.UPDATE_ALL);
                    cloud(level, beside, TestClouds.SINKING.get(), 4);
                })
                .then(25, level -> {
                    require(held(level, AT).isEmpty(), "with a filter for another gas it drew " + held(level, AT));
                    require(layers(level, beside, TestClouds.SINKING.get()) == 4, "the other gas lost layers");
                    cloud(level, beside, TestClouds.RISING.get(), 8);
                })
                .then(15, level -> {
                    require(held(level, AT).is(Fluids.WATER), "with a filter for this gas it holds " + held(level, AT));
                    discardDrops(level);
                    level.destroyBlock(AT, false);
                    final List<ItemEntity> dropped = drops(level);
                    require(dropped.size() == 1 && ItemStack.matches(dropped.getFirst().getItem(), imprinted(Fluids.WATER)), "broken, it dropped " + dropped);
                    discardDrops(level);
                });
    }

    /** The gas of row {@code inside}, with a mask on and then off. */
    static Scene mask() {
        final Pig[] pig = new Pig[1];
        return new Scene("mask", "a pig with the mask on is neither poisoned nor hurt, and is once it is off")
                .then(1, level -> {
                    box(level, AT.above());
                    pig[0] = EntityType.PIG.spawn(level, AT, MobSpawnType.COMMAND);
                    require(pig[0] != null, "no pig");
                    pig[0].setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
                    cloud(level, AT, TestClouds.SINKING.get(), 4);
                })
                .then(60, level -> {
                    require(!pig[0].hasEffect(MobEffects.POISON), "the pig was poisoned through its mask");
                    require(pig[0].getHealth() == pig[0].getMaxHealth(), "the pig was hurt through its mask");
                    pig[0].setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
                })
                .then(30, level -> {
                    final boolean poisoned = pig[0].hasEffect(MobEffects.POISON);
                    pig[0].discard();
                    require(poisoned, "with the mask off the pig is not poisoned");
                });
    }

    /** A stand-in player is on no list the service goes through, so the row gives it the look itself. */
    static Scene lamp() {
        return new Scene("lamp", "a lamp turns blue for a gas at the edge of what it sees, and back when the gas is one block farther")
                .then(1, level -> {
                    final FakePlayer player = FakePlayerFactory.getMinecraft(level);
                    player.moveTo(AT.getX() + 0.5, AT.getY(), AT.getZ() + 0.5, 0, 0);
                    player.tickCount = 0;
                    player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.LANTERN));
                    player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.LANTERN));
                    require(!isBlue(level, player), "the lamp is blue in clean air");
                    cloud(level, AT.offset(1, 3, 1), TestClouds.RISING.get(), 1);
                    require(isBlue(level, player), "the lamp is not blue near its gas");
                    level.setBlock(AT.offset(1, 3, 1), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    cloud(level, AT.offset(2, 0, 0), TestClouds.RISING.get(), 1);
                    cloud(level, AT.offset(-1, -1, 0), TestClouds.SINKING.get(), 1);
                    require(!isBlue(level, player), "the lamp stays blue with its gas out of sight");
                    require(Detecting.look(player.blockPosition(), GasService.INSTANCE.of(level), GasService.INSTANCE.gear().detectors().get(Items.LANTERN)).keySet()
                            .equals(Set.of("gutter")), "the gas below the feet is not seen");
                    player.getInventory().clearContent();
                });
    }

    private static boolean isBlue(final ServerLevel level, final FakePlayer player) {
        Detecting.tick(player, GasService.INSTANCE.of(level), GasService.INSTANCE.gear());
        final boolean blue = player.getMainHandItem().has(DataComponents.CUSTOM_MODEL_DATA);
        require(player.getOffhandItem().has(DataComponents.CUSTOM_MODEL_DATA) == blue, "the lamp in the other hand differs");
        return blue;
    }

    /**
     * The furnace never burns: only the sensor file has it lit. The smoker spends a layer every 40 ticks, and the game is
     * stopped on the very tick of the first, for 60 ticks in which it must not spend another.
     */
    static Scene sensor() {
        final BlockPos at = AT.east();
        final String met = "effluvia:met/effluvia_test:lit";
        final boolean[] stopped = new boolean[1];
        final Scene scene = new Scene("sensor", "a furnace is lit while its gas is against it and keeps the reading, and a smoker spends gas in its time, but none while the game stands still");
        return scene
                .then(1, level -> {
                    box(level, at);
                    level.setBlock(at, Blocks.FURNACE.defaultBlockState(), Block.UPDATE_ALL);
                    cloud(level, AT, TestClouds.RISING.get(), 2);
                })
                .then(22, level -> {
                    require(level.getBlockState(at).getValue(BlockStateProperties.LIT), "the furnace is not lit beside its gas");
                    require(level.getBlockEntity(at).getPersistentData().getBoolean(met), "the reading is not kept: " + level.getBlockEntity(at).getPersistentData());
                    require(layers(level, AT, TestClouds.RISING.get()) == 2, "a sensor that spends nothing took gas");
                    level.setBlock(AT, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                })
                .then(22, level -> {
                    require(!level.getBlockState(at).getValue(BlockStateProperties.LIT), "the furnace is still lit with the gas gone");
                    require(!level.getBlockEntity(at).getPersistentData().getBoolean(met), "the reading was not changed");
                    level.setBlock(at, Blocks.SMOKER.defaultBlockState(), Block.UPDATE_ALL);
                    cloud(level, AT, TestClouds.RISING.get(), 8);
                    scene.listen(ServerTickEvent.Post.class, e -> {
                        if (!stopped[0] && layers(level, AT, TestClouds.RISING.get()) == 7) {
                            stopped[0] = true;
                            e.getServer().tickRateManager().setFrozen(true);
                        }
                    });
                })
                .then(100, level -> {
                    level.getServer().tickRateManager().setFrozen(false);
                    require(stopped[0], "in 40 ticks the smoker spent no layer, or more than one at once");
                    require(layers(level, AT, TestClouds.RISING.get()) == 7, "with the game stopped the cloud went on to " + layers(level, AT, TestClouds.RISING.get()) + " layers");
                })
                .then(70, level -> require(layers(level, AT, TestClouds.RISING.get()) == 6, "70 ticks later there are " + layers(level, AT, TestClouds.RISING.get()) + " layers, not 6"));
    }
}
