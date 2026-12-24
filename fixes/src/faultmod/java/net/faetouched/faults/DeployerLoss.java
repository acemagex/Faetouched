package net.faetouched.faults;

import com.simibubi.create.content.contraptions.AssemblyException;
import com.simibubi.create.content.contraptions.OrientedContraptionEntity;
import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import com.simibubi.create.content.contraptions.glue.SuperGlueEntity;
import com.simibubi.create.content.contraptions.mounted.CartAssemblerBlockEntity.CartMovementMode;
import com.simibubi.create.content.contraptions.mounted.MountedContraption;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringBehaviour;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * A minecart carries a Deployer and a store of cobblestone. It gets a pickaxe in its hand, and after that the pickaxe is
 * looked for in the player's inventory, the Deployer's, the store and on the ground.
 */
final class DeployerLoss {

    private static final BlockPos DEPLOYER = new BlockPos(0, 1, 0);

    private final ServerLevel world;
    private final BlockPos base;
    private final Player player;
    private AbstractMinecart cart;
    private OrientedContraptionEntity contraption;

    static void run(ServerLevel world) throws AssemblyException {
        for (String store : new String[] {"minecraft:chest", "minecraft:barrel", "create:item_vault"}) {
            moving(world, store, true, false);
        }
        moving(world, "minecraft:chest", true, true);
        moving(world, "minecraft:chest", false, false);
        reloaded(world, false);
        reloaded(world, true);
    }

    /** Handed over on the way, then four more blocks. */
    private static void moving(ServerLevel world, String store, boolean filter, boolean full) throws AssemblyException {
        DeployerLoss rig = new DeployerLoss(world, store, filter, full);
        rig.move(3);
        rig.click(new ItemStack(Items.NETHERITE_PICKAXE));
        rig.move(4);
        Losses.report("deployer on the way (" + store + (full ? ", full" : "") + (filter ? ", with" : ", without")
                + " a filter): " + rig.where(), 1, rig.total());
    }

    /** Handed over, then the world is closed and opened, and a player with an empty hand takes the pickaxe back. */
    private static void reloaded(ServerLevel world, boolean movesFirst) throws AssemblyException {
        DeployerLoss rig = new DeployerLoss(world, "minecraft:chest", false, false);
        rig.move(1);
        rig.click(new ItemStack(Items.NETHERITE_PICKAXE));
        rig.reload();
        if (movesFirst) {
            rig.move(1);
        } else {
            rig.contraption.tick();
        }
        rig.click(ItemStack.EMPTY);
        Losses.report("deployer taken back after a reload (" + (movesFirst ? "it moved first" : "it stands still") + "): "
                + rig.where(), 1, rig.total());
    }

    private DeployerLoss(ServerLevel world, String store, boolean filter, boolean full) throws AssemblyException {
        this.world = world;
        this.base = world.getSharedSpawnPos().atY(220);
        this.player = FakePlayerFactory.getMinecraft(world);
        player.getInventory().clearContent();
        AABB room = new AABB(base).inflate(24);
        world.getEntitiesOfClass(Entity.class, room, entity -> !(entity instanceof Player)).forEach(Entity::discard);
        for (BlockPos pos : BlockPos.betweenClosed(base.offset(-2, -2, -2), base.offset(2, 6, 12))) {
            world.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }

        BlockPos deployer = base.offset(DEPLOYER);
        BlockPos storeAt = deployer.east();
        world.setBlock(base, block("create:cart_assembler"), Block.UPDATE_CLIENTS);
        world.setBlock(deployer, block("create:deployer").setValue(BlockStateProperties.FACING, Direction.UP), Block.UPDATE_CLIENTS);
        world.setBlock(storeAt, block(store), Block.UPDATE_CLIENTS);
        world.addFreshEntity(new SuperGlueEntity(world, SuperGlueEntity.span(deployer, storeAt)));
        IItemHandler items = world.getCapability(Capabilities.ItemHandler.BLOCK, storeAt, null);
        for (int stacks = full ? items.getSlots() + 1 : 1; stacks > 0; stacks--) {
            ItemHandlerHelper.insertItem(items, new ItemStack(Items.COBBLESTONE, 64), false);
        }
        if (filter) {
            ((SmartBlockEntity) world.getBlockEntity(deployer)).getBehaviour(FilteringBehaviour.TYPE)
                    .setFilter(new ItemStack(Items.COBBLESTONE));
        }

        MountedContraption mounted = new MountedContraption(CartMovementMode.ROTATION_LOCKED);
        if (!mounted.assemble(world, base)) {
            throw new IllegalStateException("not assembled");
        }
        mounted.removeBlocksFromWorld(world, BlockPos.ZERO);
        mounted.startMoving(world);
        cart = EntityType.MINECART.create(world);
        cart.setPos(base.getX() + .5, base.getY(), base.getZ() + .5);
        world.addFreshEntity(cart);
        contraption = OrientedContraptionEntity.create(world, mounted, Direction.SOUTH);
        contraption.setPos(cart.position());
        world.addFreshEntity(contraption);
        contraption.startRiding(cart, true);
        contraption.tick();
        if (mounted.getActorAt(DEPLOYER) == null || mounted.getStorage().getAllItems().getSlots() == 0) {
            throw new IllegalStateException("the Deployer or the store was left behind: " + mounted.getBlocks().keySet());
        }
    }

    private void move(int blocks) {
        for (int i = 0; i < blocks; i++) {
            cart.setPos(cart.getX(), cart.getY(), cart.getZ() + 1);
            cart.positionRider(contraption);
            contraption.tick();
        }
    }

    private void click(ItemStack inHand) {
        player.setItemInHand(InteractionHand.MAIN_HAND, inHand);
        contraption.handlePlayerInteraction(player, DEPLOYER, Direction.UP, InteractionHand.MAIN_HAND);
    }

    private void reload() {
        CompoundTag saved = new CompoundTag();
        contraption.saveAsPassenger(saved);
        contraption.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
        contraption = (OrientedContraptionEntity) EntityType.create(saved, world).orElseThrow();
        world.addFreshEntity(contraption);
        contraption.startRiding(cart, true);
    }

    private int total() {
        return inPlayer() + inDeployer() + inStore() + onGround();
    }

    private String where() {
        int cobblestone = 0;
        for (BlockPos pos : BlockPos.betweenClosed(base.offset(-2, -2, -2), base.offset(2, 6, 12))) {
            cobblestone += world.getBlockState(pos).is(Blocks.COBBLESTONE) ? 1 : 0;
        }
        return "player " + inPlayer() + ", Deployer " + inDeployer() + ", store " + inStore() + ", ground " + onGround()
                + "; " + cobblestone + " cobblestone placed";
    }

    private int inPlayer() {
        return pickaxes(player.getInventory());
    }

    private int inDeployer() {
        MovementContext deployer = contraption.getContraption().getActorAt(DEPLOYER).right;
        return deployer.temporaryData instanceof Player hand ? pickaxes(hand.getInventory()) : 0;
    }

    private int inStore() {
        IItemHandler items = contraption.getContraption().getStorage().getAllItems();
        int found = 0;
        for (int slot = 0; slot < items.getSlots(); slot++) {
            found += items.getStackInSlot(slot).is(Items.NETHERITE_PICKAXE) ? 1 : 0;
        }
        return found;
    }

    private int onGround() {
        return world.getEntitiesOfClass(ItemEntity.class, new AABB(base).inflate(24),
                item -> item.getItem().is(Items.NETHERITE_PICKAXE)).size();
    }

    private static int pickaxes(Inventory inventory) {
        return inventory.countItem(Items.NETHERITE_PICKAXE);
    }

    private static BlockState block(String name) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.parse(name)).defaultBlockState();
    }
}
