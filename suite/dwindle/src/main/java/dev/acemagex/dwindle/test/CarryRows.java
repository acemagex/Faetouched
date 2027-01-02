package dev.acemagex.dwindle.test;

import com.mojang.logging.LogUtils;
import dev.acemagex.dwindle.cells.Carried;
import dev.acemagex.dwindle.cells.House;
import dev.acemagex.dwindle.cells.Spot;
import dev.acemagex.dwindle.cells.TinyBlock;
import dev.acemagex.dwindle.cells.TinyBlockEntity;
import dev.acemagex.dwindle.cells.TinyCells;
import dev.acemagex.dwindle.cells.TinyItem;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.IntFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.util.SimpleBitStorage;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.network.connection.ConnectionType;
import org.slf4j.Logger;

/** The rows about a tiny house that a large hand carries: whole, once, and never more than an item may be. Test only. */
final class CarryRows {

    private static final Logger LOG = LogUtils.getLogger();
    /** One message to a player holds 2 MB, and may bring a double chest's and a bag's items at once. */
    private static final int MOST = (2 << 20) / 90;

    private CarryRows() {
    }

    static void add(final Map<String, Consumer<Scene>> rows) {
        rows.put("tiny-carried", CarryRows::carried);
        rows.put("tiny-once", CarryRows::once);
        rows.put("tiny-full", CarryRows::full);
        rows.put("tiny-create", CarryRows::create);
    }

    // ---- whole ------------------------------------------------------------------------------------------------------

    /** Taken and set down by somebody who looks another way, it is seen from the same side, with all in it. Who was inside stays there, unhurt. */
    private static void carried(final Scene s) {
        final ServerPlayer small = s.who.player();
        final HolderLookup.Provider all = s.level.registryAccess();
        final Direction ahead = small.getDirection();
        final BlockPos in = CellRows.sets(s);
        final int chest = CellRows.chest(s, in);
        final TinyCells was = TinyBlock.in(s.level, in);
        CellRows.clicks(s, in, chest);
        final ChestMenu open = (ChestMenu) small.containerMenu;
        final Vec3 inside = small.position();
        final float health = small.getHealth();
        final ServerPlayer big = s.joinsToo("dw_b_carried").player();
        looks(s, big, Vec3.atBottomCenterOf(s.at.relative(ahead, -2)), ahead);
        final ItemStack taken = takes(s, big, in);
        s.check(open.getContainer().isEmpty() && !open.stillValid(small), "what lay in the chest can still be taken out of it");
        s.check(small.position().equals(inside) && small.getHealth() == health && s.level.noCollision(small), "who was in the house is at " + small.position() + " with " + small.getHealth() + " health");
        final List<ItemStack> lies = TinyItem.in(taken).orElseThrow().lies(all);
        s.check(lies.size() == 1 && lies.getFirst().is(Items.DIAMOND) && lies.getFirst().getCount() == 1, "in the item there lies " + lies);

        // with a name given to it, as it is saved and as it is sent
        taken.set(DataComponents.CUSTOM_NAME, Component.literal("Home"));
        final RegistryFriendlyByteBuf wire = new RegistryFriendlyByteBuf(Unpooled.buffer(), s.level.registryAccess(), ConnectionType.NEOFORGE);
        ItemStack.STREAM_CODEC.encode(wire, ItemStack.parse(all, taken.save(all)).orElseThrow());
        LOG.info("[dwindle-test] tiny-carried a house is sent in {} bytes", wire.readableBytes());
        final ItemStack came = ItemStack.STREAM_CODEC.decode(wire);
        s.check(ItemStack.matches(came, taken), "saved and sent it is another");

        final Direction other = ahead.getClockWise();
        final BlockPos to = s.at.offset(-3, 0, -3);
        looks(s, big, Vec3.atBottomCenterOf(to.relative(other, -2)), other);
        final List<ItemEntity> fell = CellRows.falls(() -> s.check(puts(s, big, came, to), "it can't be set down"));
        s.check(fell.isEmpty() && big.getMainHandItem().isEmpty(), "set down, there fell " + fell + " and in the hand there is " + big.getMainHandItem());
        s.check(CellRows.same(TinyBlock.in(s.level, to), was.turned(Rotation.CLOCKWISE_90)), "it isn't seen from the side it was seen from");
        s.near(s.level.getBlockState(to).getValue(TinyBlock.LIGHT), 4, 0, "the light it gives");
        final int there = Spot.turned(chest, Rotation.CLOCKWISE_90);
        s.stands(s.level, CellRows.foot(to, there).relative(TinyBlock.in(s.level, to).state(there).getValue(ChestBlock.FACING), 1.2 * CellRows.ONE));
        CellRows.finds(s, to, there);

        big.setGameMode(GameType.CREATIVE);
        final ItemStack again = takes(s, big, to);
        s.check(ItemStack.matches(again, taken), "taken a second time, in creative, it is another: " + again.getHoverName().getString() + ", " + again);
        CellRows.ends(s);
    }

    // ---- once -------------------------------------------------------------------------------------------------------

    /** Whatever happens to it, there is one of it afterwards: blown up, forbidden, moved by others, in the way, with a full bag. */
    private static void once(final Scene s) {
        final ServerPlayer small = s.who.player();
        final HolderLookup.Provider all = s.level.registryAccess();
        final BlockPos in = CellRows.sets(s);
        CellRows.chest(s, in);
        final TinyCells was = TinyBlock.in(s.level, in);
        final BlockState state = s.level.getBlockState(in);
        final Vec3 inside = small.position().subtract(Vec3.atLowerCornerOf(in));
        final Vec3 away = Vec3.atBottomCenterOf(s.at.offset(5, 0, 5));
        final Vec3 aside = Vec3.atBottomCenterOf(s.at.offset(-5, 0, 5));
        s.stands(s.level, away);
        // the garden would be blown up as well, and leave an item of its own
        CellRows.falls(() -> s.level.removeBlock(s.at, false)).forEach(ItemEntity::discard);
        final ServerPlayer big = s.joinsToo("dw_b_once").player();
        // who looks north sets it down as it stood where nobody took it
        looks(s, big, aside, Direction.NORTH);

        final ItemEntity blown = blown(s, in);
        for (final DamageSource by : List.of(s.level.damageSources().explosion(null, null), s.level.damageSources().lava(), s.level.damageSources().cactus())) {
            s.check(!blown.hurt(by, 1000) && !blown.isRemoved(), "the item is ended by " + by.getMsgId());
        }
        s.check(blown.lifespan == Integer.MAX_VALUE, "the item is gone after " + blown.lifespan + " ticks");
        final ItemStack house = blown.getItem().copy();
        blown.discard();
        s.check(!house.canFitInsideContainerItems(), "it fits into a shulker box");

        final BlockPos to = s.at.offset(-3, 0, -3);
        final GameRules.BooleanValue leave = s.level.getGameRules().getRule(GameRules.RULE_DOBLOCKDROPS);
        final Consumer<BlockEvent.EntityPlaceEvent> forbids = e -> e.setCanceled(true);
        // where blocks leave nothing, what lies in the chests would fall by itself
        for (final boolean leaves : new boolean[] {true, false}) {
            NeoForge.EVENT_BUS.addListener(BlockEvent.EntityPlaceEvent.class, forbids);
            leave.set(leaves, s.server);
            final List<ItemEntity> forbidden;
            try {
                forbidden = CellRows.falls(() -> s.check(!puts(s, big, house.copy(), to), "it can be set down where that is forbidden"));
            } finally {
                NeoForge.EVENT_BUS.unregister(forbids);
                leave.set(true, s.server);
            }
            s.check(forbidden.isEmpty(), "where it may not be set down there falls " + forbidden);
            s.check(s.level.getBlockState(to).isAir() && ItemStack.matches(big.getMainHandItem(), house), "it isn't in the hand any more that may not set it down");
        }

        // a wall in somebody, large or tiny; and round a tiny one whom the room fits
        looks(s, big, Vec3.atBottomCenterOf(to), Direction.NORTH);
        s.check(!puts(s, big, house.copy(), to), "it can be set down onto who carries it");
        looks(s, big, aside, Direction.NORTH);
        s.stands(s.level, CellRows.foot(to, was.where(TinyCells::solid)[0]));
        s.check(!puts(s, big, house.copy(), to), "a wall can be set down onto a tiny player");
        small.setGameMode(GameType.SPECTATOR);
        s.check(puts(s, big, house.copy(), to), "who only watches is in its way");
        takes(s, big, to);
        small.setGameMode(GameType.SURVIVAL);
        s.stands(s.level, Vec3.atLowerCornerOf(to).add(inside));
        s.check(puts(s, big, house.copy(), to) && s.level.noCollision(small), "it can't be set down round a tiny player");
        whole(s, to, was);
        s.stands(s.level, away);

        // as Create and its like take a block along
        final CompoundTag tag = s.level.getBlockEntity(to).saveWithFullMetadata(all);
        final List<ItemEntity> moved = CellRows.falls(() -> {
            s.level.removeBlockEntity(to);
            s.level.setBlock(to, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_MOVE_BY_PISTON);
        });
        s.check(moved.isEmpty(), "taken along by others it leaves " + moved);
        s.check(!state.getCollisionShape(s.level, to).isEmpty(), "who sets it down again takes it for air");
        s.level.setBlock(to, state, Block.UPDATE_ALL);
        s.level.getBlockEntity(to).loadWithComponents(tag, all);
        whole(s, to, was);
        s.check(!PistonBaseBlock.isPushable(state, s.level, to, Direction.EAST, true, Direction.EAST), "a piston pushes it");

        // by command: broken it falls, replaced it is gone, as a chest is with what lies in it
        final String at = to.getX() + " " + to.getY() + " " + to.getZ();
        s.check(ItemStack.matches(one(s, CellRows.falls(() -> s.types("setblock " + at + " air destroy"))), house), "a command breaks it and another falls");
        s.check(puts(s, big, house.copy(), to), "it can't be set down again");
        s.check(CellRows.falls(() -> s.types("setblock " + at + " air replace")).isEmpty(), "what a command replaces falls");
        s.check(puts(s, big, house.copy(), to), "it can't be set down a third time");

        // where blocks leave nothing, what lay in the chest still falls
        final List<ItemEntity> bare;
        leave.set(false, s.server);
        try {
            bare = CellRows.falls(() -> big.gameMode.destroyBlock(to));
        } finally {
            leave.set(true, s.server);
        }
        s.check(bare.size() == 1 && bare.getFirst().getItem().is(Items.DIAMOND), "where blocks leave nothing there falls " + bare);
        bare.forEach(ItemEntity::discard);

        bag(s, big, house);
        CellRows.ends(s);
    }

    /** The one item that is left of it after a blast. */
    private static ItemEntity blown(final Scene s, final BlockPos in) {
        final Vec3 middle = Vec3.atCenterOf(in);
        final List<ItemEntity> fell = CellRows.falls(() -> s.level.explode(null, middle.x, middle.y, middle.z, 2, Level.ExplosionInteraction.TNT));
        final List<ItemEntity> houses = fell.stream().filter(e -> e.getItem().is(TinyItem.ITEM)).toList();
        s.check(houses.size() == 1 && fell.stream().noneMatch(e -> e.getItem().is(Items.DIAMOND)), "of a blast there is left " + fell);
        return houses.getFirst();
    }

    /** In creative the game takes up what there is no room for, and throws it away. */
    private static void bag(final Scene s, final ServerPlayer big, final ItemStack house) {
        big.setGameMode(GameType.CREATIVE);
        for (int i = 0; i < 36; i++) big.getInventory().setItem(i, new ItemStack(Items.STONE, 64));
        final ItemEntity lies = new ItemEntity(s.level, big.getX(), big.getY(), big.getZ(), house.copy());
        lies.setNoPickUpDelay();
        s.level.addFreshEntity(lies);
        lies.playerTouch(big);
        s.check(!lies.isRemoved() && ItemStack.matches(lies.getItem(), house), "a full bag swallows it");
        big.getInventory().setItem(5, ItemStack.EMPTY);
        lies.playerTouch(big);
        s.check(lies.isRemoved() && ItemStack.matches(big.getInventory().getItem(5), house), "a bag with room doesn't take it");
    }

    private static void whole(final Scene s, final BlockPos in, final TinyCells was) {
        s.check(CellRows.same(TinyBlock.in(s.level, in), was), "other tiny blocks stand there than were taken");
        s.check(s.level.getBlockEntity(in).saveWithFullMetadata(s.level.registryAccess()).toString().split("minecraft:diamond", -1).length == 2, "the diamond in its chest is not there, or there twice");
    }

    // ---- full -------------------------------------------------------------------------------------------------------

    /** Eight chests of ordinary goods go along. Of goods that weigh more than an item may, what has no room falls, and nothing is missing. */
    private static void full(final Scene s) {
        final BlockPos in = s.at.offset(2, 0, 2);
        final ServerPlayer big = s.joinsToo("dw_b_full").player();
        looks(s, big, Vec3.atBottomCenterOf(s.at.offset(2, 0, 5)), Direction.NORTH);
        final RandomSource random = RandomSource.create(11);
        final ItemStack light = holds(s, big, in, "ordinary goods", n -> {
            final ItemStack one = new ItemStack(BuiltInRegistries.ITEM.byId(1 + 4 * n));
            one.setCount(one.getMaxStackSize());
            return one;
        }, true);
        s.check(puts(s, big, light.copy(), in), "it can't be set down again");
        s.check(ItemStack.matches(takes(s, big, in), light), "eight full chests don't come back as they were");
        holds(s, big, in, "heavy goods", n -> {
            final byte[] ballast = new byte[300];
            for (int i = 0; i < ballast.length; i++) ballast[i] = (byte) random.nextInt();
            final ItemStack one = new ItemStack(Items.PAPER);
            one.update(DataComponents.CUSTOM_DATA, CustomData.EMPTY, d -> d.update(t -> t.putByteArray("ballast", ballast)));
            return one;
        }, false);

        // as many kinds as one real block takes, all mixed up
        final int kinds = 1024;
        final Map<Integer, BlockState> mixed = new HashMap<>();
        final int every = Block.BLOCK_STATE_REGISTRY.size() / kinds;
        for (int i = 0; i < TinyCells.SIZE; i++) mixed.put(i, Block.BLOCK_STATE_REGISTRY.byId(1 + every * (i < kinds ? i : random.nextInt(kinds))));
        House.set(s.level, in, TinyCells.of(mixed));
        final BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(in), Direction.UP, in, false);
        final Carried copy = TinyItem.in(s.level.getBlockState(in).getCloneItemStack(hit, s.level, in, big)).orElseThrow();
        LOG.info("[dwindle-test] tiny-full {} kinds are {} bytes", kinds, copy.size());
        s.check(copy.size() <= MOST, "as many kinds as there may be make an item of " + copy.size() + " bytes");
        // one kind more, as somebody may write it into an item by hand
        final ListTag many = new ListTag();
        for (int i = 0; i <= kinds; i++) many.add(NbtUtils.writeBlockState(Block.BLOCK_STATE_REGISTRY.byId(1 + i)));
        final SimpleBitStorage each = new SimpleBitStorage(11, TinyCells.SIZE);
        for (int i = 0; i < TinyCells.SIZE; i++) each.set(i, i % many.size());
        final CompoundTag crowd = new CompoundTag();
        crowd.put("states", many);
        crowd.putLongArray("cells", each.getRaw());
        s.check(TinyCells.load(crowd, s.level.registryAccess()) == TinyCells.NONE, many.size() + " kinds are read");

        // one that can't be read any more, with something in its chest: nobody builds over that
        final CompoundTag lost = new CompoundTag();
        lost.put("chests", lies(s, new ItemStack(Items.EMERALD)));
        House.set(s.level, in, TinyCells.NONE);
        s.level.getBlockEntity(in).loadWithComponents(lost, s.level.registryAccess());
        s.check(!puts(s, big, light.copy(), in), "a house is set onto goods");
        final List<ItemEntity> goods = CellRows.falls(() -> s.level.destroyBlock(in, false));
        s.check(goods.size() == 1 && goods.getFirst().getItem().is(Items.EMERALD), "of the goods there is left " + goods);
        goods.forEach(ItemEntity::discard);

        House.set(s.level, in, TinyCells.NONE);
        s.check(CellRows.falls(() -> s.check(puts(s, big, light.copy(), in), "nothing can be set down where an empty one is")).isEmpty(), "an empty one leaves something");
        // as the game copies a block with all its data
        final ItemStack copied = new ItemStack(TinyItem.ITEM.get());
        s.level.getBlockEntity(in).saveToItem(copied, s.level.registryAccess());
        s.check(!copied.has(DataComponents.BLOCK_ENTITY_DATA), "who copies it with its data gets " + copied.get(DataComponents.BLOCK_ENTITY_DATA));
        s.check(new ItemStack(TinyBlockEntity.BLOCK.get()).isEmpty(), "who asks for the block's item is given an empty one");
        s.check(!puts(s, big, new ItemStack(TinyItem.ITEM.get()), in.above()) && !big.getMainHandItem().isEmpty(), "an item with nothing in it can be set down");
        CellRows.ends(s);
    }

    /** One chest with this in it, as it is saved. */
    private static ListTag lies(final Scene s, final ItemStack goods) {
        final CompoundTag one = ContainerHelper.saveAllItems(new CompoundTag(), NonNullList.of(ItemStack.EMPTY, goods), s.level.registryAccess());
        one.putInt("cell", 0);
        final ListTag all = new ListTag();
        all.add(one);
        return all;
    }

    /** Eight chests are filled and the house is taken: every thing is in the item or beside it. Gives back the item. */
    private static ItemStack holds(final Scene s, final ServerPlayer big, final BlockPos in, final String what, final IntFunction<ItemStack> goods, final boolean all) {
        final HolderLookup.Provider registries = s.level.registryAccess();
        final Map<Integer, BlockState> eight = new HashMap<>();
        final ListTag chests = new ListTag();
        int given = 0;
        for (int n = 0; n < 8; n++) {
            final int spot = Spot.small(4 * n, 0, 4);
            eight.put(spot, Blocks.CHEST.defaultBlockState());
            final NonNullList<ItemStack> lies = NonNullList.withSize(27, ItemStack.EMPTY);
            for (int i = 0; i < 27; i++) {
                lies.set(i, goods.apply(27 * n + i));
                given += lies.get(i).getCount();
            }
            final CompoundTag one = ContainerHelper.saveAllItems(new CompoundTag(), lies, registries);
            one.putInt("cell", spot);
            chests.add(one);
        }
        House.set(s.level, in, TinyCells.of(eight));
        final CompoundTag tag = new CompoundTag();
        tag.put("tiny", TinyCells.of(eight).save());
        tag.put("chests", chests);
        s.level.getBlockEntity(in).loadWithComponents(tag, registries);
        final List<ItemEntity> fell = CellRows.falls(() -> s.check(big.gameMode.destroyBlock(in), "it can't be taken"));
        final List<ItemStack> houses = fell.stream().map(ItemEntity::getItem).filter(i -> i.is(TinyItem.ITEM)).toList();
        s.check(houses.size() == 1, "of " + what + " there fall " + houses.size() + " houses");
        final Carried house = TinyItem.in(houses.getFirst()).orElseThrow();
        final int inside = house.lies(registries).stream().mapToInt(ItemStack::getCount).sum();
        final int beside = fell.stream().map(ItemEntity::getItem).filter(i -> !i.is(TinyItem.ITEM)).mapToInt(ItemStack::getCount).sum();
        LOG.info("[dwindle-test] tiny-full {}: {} in {} bytes, {} beside", what, inside, house.size(), beside);
        s.check(inside + beside == given, "of " + given + " " + what + " there are " + inside + " in it and " + beside + " beside it");
        s.check(all ? beside == 0 : inside > 0 && beside > 0, "of " + what + " there lie " + beside + " beside it and " + inside + " in it");
        s.check(house.size() <= MOST, "with " + what + " it is " + house.size() + " bytes");
        fell.forEach(ItemEntity::discard);
        return houses.getFirst();
    }

    // ---- with Create ------------------------------------------------------------------------------------------------

    /** On a bearing of Create's it turns along, and stands there afterwards with all in it, even where a stone has come in its way. */
    private static void create(final Scene s) {
        if (!ModList.get().isLoaded("create")) {
            s.fail("this row needs Create beside Dwindle");
            return;
        }
        final BlockPos in = CellRows.sets(s);
        CellRows.chest(s, in);
        final TinyCells was = TinyBlock.in(s.level, in);
        s.stands(s.level, Vec3.atBottomCenterOf(s.at.offset(5, 0, 5)));
        final BlockPos top = s.at.offset(-3, 2, -3);
        final ServerPlayer big = s.joinsToo("dw_b_create").player();
        looks(s, big, Vec3.atBottomCenterOf(s.at.offset(-5, 0, 5)), Direction.NORTH);
        final ItemStack house = takes(s, big, in);
        final String motor = at(top.below(2));
        s.types("setblock " + at(top.below()) + " create:mechanical_bearing[facing=up]");
        s.check(puts(s, big, house, top), "it can't be set onto the bearing");
        s.types("setblock " + motor + " create:creative_motor[facing=up]");
        s.until(200, () -> s.level.getBlockState(top).isAir(), "the bearing to take it along", () -> s.later(20, () -> {
            s.level.setBlock(top, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
            final List<ItemEntity> fell = new ArrayList<>();
            NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class, e -> {
                if (e.getEntity() instanceof ItemEntity i) fell.add(i);
            });
            s.types("setblock " + motor + " air");
            s.until(200, () -> s.level.getBlockState(top).is(TinyBlockEntity.BLOCK.get()), "it to stand there again", () -> {
                s.check(fell.stream().noneMatch(e -> e.getItem().is(TinyItem.ITEM) || e.getItem().is(Items.DIAMOND)), "set down by Create it also leaves " + fell);
                whole(s, top, was);
                CellRows.ends(s);
            });
        }));
    }

    private static String at(final BlockPos p) {
        return p.getX() + " " + p.getY() + " " + p.getZ();
    }

    // ---- hands ------------------------------------------------------------------------------------------------------

    private static void looks(final Scene s, final ServerPlayer p, final Vec3 feet, final Direction way) {
        p.teleportTo(s.level, feet.x, feet.y, feet.z, way.toYRot(), 0);
        p.setOnGround(true);
    }

    /** Breaks it by hand, and takes up the one item that falls. */
    private static ItemStack takes(final Scene s, final ServerPlayer p, final BlockPos in) {
        return one(s, CellRows.falls(() -> s.check(p.gameMode.destroyBlock(in), "a large hand can't break it")));
    }

    private static ItemStack one(final Scene s, final List<ItemEntity> fell) {
        s.check(fell.size() == 1 && fell.getFirst().getItem().is(TinyItem.ITEM), "taken away, there fell " + fell);
        final ItemStack out = fell.getFirst().getItem().copy();
        fell.getFirst().discard();
        return out;
    }

    /** Uses it on the ground below this place; whether something came of it. */
    private static boolean puts(final Scene s, final ServerPlayer p, final ItemStack house, final BlockPos to) {
        p.setItemInHand(InteractionHand.MAIN_HAND, house);
        final BlockHitResult ground = new BlockHitResult(Vec3.atBottomCenterOf(to), Direction.UP, to.below(), false);
        return p.gameMode.useItemOn(p, s.level, house, InteractionHand.MAIN_HAND, ground).consumesAction();
    }
}
