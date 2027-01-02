package dev.acemagex.cotter.contraption;

import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.content.contraptions.AssemblyException;
import com.simibubi.create.content.contraptions.Contraption;
import com.simibubi.create.content.contraptions.ControlledContraptionEntity;
import com.simibubi.create.content.contraptions.OrientedContraptionEntity;
import com.simibubi.create.content.contraptions.StructureTransform;
import com.simibubi.create.content.contraptions.bearing.BearingContraption;
import com.simibubi.create.content.contraptions.bearing.MechanicalBearingBlockEntity;
import com.simibubi.create.content.contraptions.mounted.CartAssemblerBlockEntity.CartMovementMode;
import com.simibubi.create.content.contraptions.mounted.MinecartContraptionItem;
import com.simibubi.create.content.contraptions.mounted.MountedContraption;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import dev.acemagex.cotter.test.Scene;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import org.slf4j.Logger;

/**
 * The server rows about contraptions (testing/world-qualia.json, with Qualia beside): wool that a player placed rides on
 * Create's own machines, and the row asks what it drops where it lands. Test only.
 */
public final class RideRows {

    private static final Logger LOG = LogUtils.getLogger();
    /** Enough for a piston to move one block. */
    private static final int A_MACHINES_TIME = 200;
    private static final int GOOD = 80;
    private static final int OTHER = 40;
    /** Of the cost row: how often each is done for one figure, and how often before that, so that it runs at its full pace. */
    private static final int TIMES = 200;
    private static final int BEFORE = 400;

    private RideRows() {
    }

    public static void put(final Map<String, Consumer<Scene>> rows) {
        rows.put("ride-turned", with(RideRows::turned));
        rows.put("ride-noroom", with(RideRows::noRoom));
        rows.put("ride-pushed", with(RideRows::pushed));
        rows.put("ride-saved", with(RideRows::saved));
        rows.put("ride-cart", with(RideRows::cart));
        rows.put("ride-cost", with(RideRows::cost));
    }

    private static Consumer<Scene> with(final Consumer<Scene> row) {
        return s -> {
            s.check(Keepers.current() != null, "nobody keeps the values of placed blocks: Qualia is not here, or was not found");
            clear(s);
            s.afterwards(() -> clear(s));
            row.accept(s);
        };
    }

    // ---- the rows ---------------------------------------------------------------------------------------------------------

    /** A bearing takes up two blocks of wool and sets them down a quarter turn on: each has its own, and the plain one nothing. */
    private static void turned(final Scene s) {
        final MechanicalBearingBlockEntity bearing = bearing(s);
        final BlockPos hub = s.base.above();
        s.later(3, () -> {
            bearing.assemble();
            final ControlledContraptionEntity entity = riding(s, 3);
            s.check(s.level.getBlockState(hub.east()).isAir() && s.level.getBlockState(hub.west()).isAir(), "the bearing did not take the wool up");
            // were the value still kept there, plain wool of that kind would drop with it
            s.set(hub.east(), "minecraft:white_wool");
            drops(s, hub.east(), new ItemStack(Items.WHITE_WOOL), "plain wool, where the good wool was taken up");
            s.level.setBlockAndUpdate(hub.east(), Blocks.AIR.defaultBlockState());
            // where the plain wool will land, wool of its kind stood, and went without a word
            for (final BlockPos p : List.of(hub.north(), hub.south())) {
                place(s, s.even("red_wool", OTHER), p);
                s.level.setBlockAndUpdate(p, Blocks.AIR.defaultBlockState());
            }
            entity.setAngle(90);
            bearing.disassemble();
            final BlockPos good = s.level.getBlockState(hub.north()).is(Blocks.WHITE_WOOL) ? hub.north() : hub.south();
            drops(s, good, s.even("white_wool", GOOD), "the good wool, a quarter turn on");
            drops(s, good.equals(hub.north()) ? hub.south() : hub.north(), new ItemStack(Items.RED_WOOL), "the plain wool, where good wool had stood");
            s.ok();
        });
    }

    /** An open gate comes round to where closed ones stand, and drops: those never moved, and get nothing of it. */
    private static void noRoom(final Scene s) {
        final BlockPos hub = s.base.above();
        final MechanicalBearingBlockEntity bearing = (MechanicalBearingBlockEntity) s.set(s.base, "create:mechanical_bearing[facing=up]");
        s.set(hub, "minecraft:slime_block");
        place(s, s.even("oak_fence_gate", GOOD), hub.east());
        s.level.setBlockAndUpdate(hub.east(), s.level.getBlockState(hub.east()).setValue(FenceGateBlock.OPEN, true));
        s.later(3, () -> {
            bearing.assemble();
            final ControlledContraptionEntity entity = riding(s, 2);
            for (final BlockPos p : List.of(hub.north(), hub.south())) s.set(p, "minecraft:oak_fence_gate");
            entity.setAngle(90);
            bearing.disassemble();
            final List<ItemStack> dropped = s.level.getEntitiesOfClass(ItemEntity.class, new AABB(s.base).inflate(6)).stream().map(ItemEntity::getItem).toList();
            s.check(dropped.size() == 1 && ItemStack.matches(dropped.getFirst(), new ItemStack(Items.OAK_FENCE_GATE)), "the gate that found no room dropped as " + told(dropped));
            for (final BlockPos p : List.of(hub.north(), hub.south())) drops(s, p, new ItemStack(Items.OAK_FENCE_GATE), "a plain gate that never moved");
            s.ok();
        });
    }

    /** A sticky piston pushes the wool out by one and draws it back: it starts once drawn in, and once stretched out. */
    private static void pushed(final Scene s) {
        final BlockPos near = s.base.east();
        final BlockPos far = s.base.east(2);
        s.set(s.base, "create:sticky_mechanical_piston[facing=east,axis_along_first=true,state=retracted]");
        s.set(s.base.west(), "create:piston_extension_pole[facing=east]");
        place(s, s.even("white_wool", GOOD), near);
        final CreativeMotorBlockEntity motor = s.motor(s.base.below(), "up");
        motor.generatedSpeed.setValue(-CreativeMotorBlockEntity.MAX_SPEED);
        s.until(A_MACHINES_TIME, () -> s.level.getBlockState(far).is(Blocks.WHITE_WOOL), "the piston never pushed the wool out", () -> {
            motor.generatedSpeed.setValue(CreativeMotorBlockEntity.MAX_SPEED);
            s.until(A_MACHINES_TIME, () -> s.level.getBlockState(near).is(Blocks.WHITE_WOOL), "the piston never drew the wool back", () -> {
                drops(s, near, s.even("white_wool", GOOD), "the wool that was pushed out and drawn back");
                s.ok();
            });
        });
    }

    /** The contraption goes through what the world saves of it; what the clients are sent says nothing of a value. */
    private static void saved(final Scene s) {
        final MechanicalBearingBlockEntity bearing = bearing(s);
        final BlockPos hub = s.base.above();
        s.later(3, () -> {
            bearing.assemble();
            final ControlledContraptionEntity entity = riding(s, 3);
            final CompoundTag sent = entity.getContraption().writeNBT(s.level.registryAccess(), true);
            s.check(!sent.contains("cotter:placed"), "the clients are sent " + sent.get("cotter:placed"));
            final CompoundTag file = new CompoundTag();
            s.check(entity.save(file), "the contraption is not saved");
            entity.discard();
            final Entity read = EntityType.loadEntityRecursive(file, s.level, e -> e);
            s.check(read instanceof AbstractContraptionEntity && read != entity && s.level.addFreshEntity(read), "the contraption does not come back");
            ((AbstractContraptionEntity) read).disassemble();
            drops(s, hub.east(), s.even("white_wool", GOOD), "the good wool from the save");
            drops(s, hub.west(), new ItemStack(Items.RED_WOOL), "the plain wool from the save");
            s.ok();
        });
    }

    /** A cart with its contraption is picked up as an item, and put on the rails again. */
    private static void cart(final Scene s) {
        // it is a rail, and pops off where nothing is below it
        s.set(s.base.below(), "minecraft:stone");
        s.set(s.base, "create:cart_assembler[shape=east_west]");
        place(s, s.even("white_wool", GOOD), s.base.above());
        final MountedContraption contraption = new MountedContraption(CartMovementMode.ROTATE);
        assembled(s, () -> contraption.assemble(s.level, s.base));
        contraption.removeBlocksFromWorld(s.level, BlockPos.ZERO);
        s.check(s.level.getBlockState(s.base.above()).isAir(), "the cart did not take the wool up");
        final ItemStack made = MinecartContraptionItem.create(AbstractMinecart.Type.RIDEABLE, OrientedContraptionEntity.create(s.level, contraption, Direction.EAST));
        final ItemStack item = ItemStack.parse(s.level.registryAccess(), made.save(s.level.registryAccess())).orElseThrow();
        final Vec3 on = Vec3.atBottomCenterOf(s.base);
        final AbstractMinecart cart = AbstractMinecart.createMinecart(s.level, on.x, on.y, on.z, AbstractMinecart.Type.RIDEABLE, item, null);
        s.level.addFreshEntity(cart);
        MinecartContraptionItem.addContraptionToMinecart(s.level, item, cart, null);
        s.check(cart.getFirstPassenger() instanceof OrientedContraptionEntity, "the cart carries " + cart.getFirstPassenger());
        ((OrientedContraptionEntity) cart.getFirstPassenger()).disassemble();
        drops(s, s.base.above(), s.even("white_wool", GOOD), "the wool that was an item");
        s.ok();
    }

    /** What it costs, in the log; the row itself asks only that plain blocks have nothing riding along. */
    private static void cost(final Scene s) {
        final MechanicalBearingBlockEntity bearing = (MechanicalBearingBlockEntity) s.set(s.base, "create:mechanical_bearing[facing=up]");
        final List<BlockPos> cube = BlockPos.betweenClosedStream(s.base.offset(-3, 1, -3), s.base.offset(3, 3, 3)).map(BlockPos::immutable).toList();
        final BlockState slime = Blocks.SLIME_BLOCK.defaultBlockState();
        cube.forEach(p -> s.level.setBlock(p, slime, Block.UPDATE_CLIENTS));
        final BearingContraption contraption = new BearingContraption(false, Direction.UP);
        final long start = System.nanoTime();
        assembled(s, () -> contraption.assemble(s.level, s.base));
        final long found = System.nanoTime();
        s.check(contraption.getBlocks().size() == cube.size(), contraption.getBlocks().size() + " blocks ride, not " + cube.size());
        final StructureTransform still = new StructureTransform(contraption.anchor, 0, 0, 0);
        final String plain = each(s, contraption, cube, slime, still, null);
        for (final BlockPos p : cube) Riding.taken(contraption, s.level, p, BlockPos.ZERO, slime, false);
        s.check(Riding.unload(contraption).size() == 0, "something rides with plain slime");
        final BlockPos last = cube.getLast();
        s.level.removeBlock(last, false);
        place(s, s.even("slime_block", GOOD), last);
        final CompoundTag good = Keepers.current().lift(s.level, last);
        s.check(good != null, "nothing is kept for good slime");
        final String graded = each(s, contraption, cube, slime, still, good);
        final long before = System.nanoTime();
        contraption.removeBlocksFromWorld(s.level, BlockPos.ZERO);
        final long gone = System.nanoTime();
        // Create makes the contraption's storage ready with its entity, and sets no block down before
        ControlledContraptionEntity.create(s.level, bearing, contraption);
        final long ready = System.nanoTime();
        contraption.addBlocksToWorld(s.level, still);
        final long set = System.nanoTime();
        LOG.info("[cotter-test] ride-cost: {} blocks; Create finds them in {} us, takes them in {}, sets them down in {}; of Cotter, plain: {}; graded: {}",
                cube.size(), (found - start) / 1000, (gone - before) / 1000, (set - ready) / 1000, plain, graded);
        s.ok();
    }

    /** One round for every block, the blocks standing where they are: taken up, and set down. */
    private static String each(final Scene s, final Contraption c, final List<BlockPos> cube, final BlockState block, final StructureTransform still, final CompoundTag kept) {
        long up = 0;
        long down = 0;
        for (int i = -BEFORE; i < TIMES; i++) {
            if (kept != null) cube.forEach(p -> Keepers.current().lay(s.level, p, kept));
            final long start = System.nanoTime();
            for (final BlockPos p : cube) Riding.taken(c, s.level, p, BlockPos.ZERO, block, false);
            final long between = System.nanoTime();
            Riding.setDown(c, Riding.unload(c), s.level, still);
            final long end = System.nanoTime();
            if (i < 0) continue;
            up += between - start;
            down += end - between;
        }
        final long all = (long) TIMES * cube.size();
        return up / all + " ns to take one up, " + down / all + " to set it down";
    }

    // ---- what they share --------------------------------------------------------------------------------------------------

    /** What Create throws when it can't build a contraption is a fault of the row. */
    private interface Assembling {
        boolean run() throws AssemblyException;
    }

    private static void assembled(final Scene s, final Assembling what) {
        try {
            s.check(what.run(), "Create builds no contraption");
        } catch (final AssemblyException ex) {
            throw new IllegalStateException("Create builds no contraption: " + ex.component.getString(), ex);
        }
    }

    private static void clear(final Scene s) {
        final AABB near = new AABB(s.base).inflate(8);
        s.level.getEntitiesOfClass(AbstractContraptionEntity.class, near).forEach(Entity::discard);
        s.level.getEntitiesOfClass(AbstractMinecart.class, near).forEach(Entity::discard);
    }

    /** A bearing that looks up, with slime on it, good white wool at its east and plain red wool at its west. */
    private static MechanicalBearingBlockEntity bearing(final Scene s) {
        final BlockPos hub = s.base.above();
        final MechanicalBearingBlockEntity bearing = (MechanicalBearingBlockEntity) s.set(s.base, "create:mechanical_bearing[facing=up]");
        s.set(hub, "minecraft:slime_block");
        place(s, s.even("white_wool", GOOD), hub.east());
        place(s, new ItemStack(Items.RED_WOOL), hub.west());
        return bearing;
    }

    private static ControlledContraptionEntity riding(final Scene s, final int want) {
        final List<ControlledContraptionEntity> all = s.level.getEntitiesOfClass(ControlledContraptionEntity.class, new AABB(s.base).inflate(8));
        s.check(all.size() == 1, all.size() + " contraptions are there, not one");
        final int blocks = all.getFirst().getContraption().getBlocks().size();
        s.check(blocks == want, blocks + " blocks ride, not " + want);
        return all.getFirst();
    }

    /** As a player does, on top of a block that is taken away again. */
    private static void place(final Scene s, final ItemStack stack, final BlockPos at) {
        final FakePlayer hand = FakePlayerFactory.get(s.level, new GameProfile(UUID.nameUUIDFromBytes("cotter-test".getBytes(StandardCharsets.UTF_8)), "[cotter-test]"));
        hand.setGameMode(GameType.SURVIVAL);
        hand.setItemInHand(InteractionHand.MAIN_HAND, stack);
        final BlockPos on = at.below();
        final boolean held = s.level.getBlockState(on).isAir();
        if (held) s.level.setBlockAndUpdate(on, Blocks.STONE.defaultBlockState());
        stack.useOn(new UseOnContext(hand, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atBottomCenterOf(on).add(0, 1, 0), Direction.UP, on, false)));
        if (held) s.level.removeBlock(on, false);
        s.check(!s.level.getBlockState(at).isAir(), "the row could not place its block");
    }

    /** What a block drops if it were broken now. Ask each place once: Qualia gives a value back with the first roll. */
    private static void drops(final Scene s, final BlockPos at, final ItemStack want, final String what) {
        final List<ItemStack> there = Block.getDrops(s.level.getBlockState(at), s.level, at, null);
        s.check(there.size() == 1 && ItemStack.matches(there.getFirst(), want), what + " drops " + told(there) + ", not " + told(List.of(want)));
    }

    private static String told(final List<ItemStack> stacks) {
        return stacks.stream().map(i -> i + " " + i.getComponentsPatch()).toList().toString();
    }
}
