package dev.acemagex.haftandhelm.test;

import com.mojang.authlib.GameProfile;
import dev.acemagex.haftandhelm.HaftAndHelm;
import dev.acemagex.haftandhelm.mend.LaidTools;
import dev.acemagex.haftandhelm.wear.FlyingHead;
import dev.acemagex.haftandhelm.wear.PartWear;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** The rows of what wear does and how it is mended. Those that hold a use, or are saved, are done by a {@link StandIn}. */
final class MendRows {

    static final BlockPos BENCH = Rows.SPOT.east(2);

    /** What was heard near the rows since the last {@link #heard}. */
    final List<String> sounds = new ArrayList<>();

    MendRows() {
        NeoForge.EVENT_BUS.addListener(PlayLevelSoundEvent.AtPosition.class, e -> {
            if (!e.getLevel().isClientSide() && e.getSound() != null && e.getPosition().distanceTo(Vec3.atCenterOf(Rows.SPOT)) < 16) sounds.add(e.getSound().value().getLocation().toString());
        });
    }

    Map<String, Consumer<Rows.Row>> rows() {
        return Map.ofEntries(
                Map.entry("slower", joined(MendRows::slower)),
                Map.entry("weaker", joined(MendRows::weaker)),
                Map.entry("headless", joined(MendRows::headless)),
                Map.entry("rattle", this::rattle),
                Map.entry("begins", this::begins),
                Map.entry("slips", MendRows::slips),
                Map.entry("flies", joined(MendRows::flies)),
                Map.entry("flies-to-own", joined(MendRows::fliesToOwn)),
                Map.entry("flies-machine", joined(MendRows::fliesMachine)),
                Map.entry("head-lost", joined(MendRows::headLost)),
                Map.entry("whet", joined(MendRows::whet)),
                Map.entry("whet-cut-short", joined(MendRows::whetCutShort)),
                Map.entry("whet-swapped", joined(MendRows::whetSwapped)),
                Map.entry("whet-held", joined(MendRows::whetHeld)),
                Map.entry("whet-machine", joined(MendRows::whetMachine)),
                Map.entry("refit-only-off", joined(MendRows::refitOnlyOff)),
                Map.entry("bench", joined(MendRows::bench)),
                Map.entry("bench-spends", joined(MendRows::benchSpends)),
                Map.entry("bench-wrong", joined(MendRows::benchWrong)),
                Map.entry("strokes-heard", joined(this::strokesHeard)),
                Map.entry("bench-hands-full", joined(MendRows::benchHandsFull)),
                Map.entry("bench-broken", joined(MendRows::benchBroken)),
                Map.entry("bench-kept", joined(MendRows::benchKept)),
                Map.entry("bench-few", joined(MendRows::benchFew)),
                Map.entry("bench-rest", joined(MendRows::benchRest)),
                Map.entry("bench-held", joined(MendRows::benchHeld)),
                Map.entry("bench-machine", joined(MendRows::benchMachine)),
                Map.entry("bench-others", joined(MendRows::benchOthers)),
                Map.entry("bench-no-room", joined(MendRows::benchNoRoom)),
                Map.entry("bench-crash", joined(MendRows::benchCrash)),
                Map.entry("bench-older", joined(MendRows::benchOlder)),
                Map.entry("bench-unfit", joined(MendRows::benchUnfit)),
                Map.entry("bench-seen", joined(MendRows::benchSeen)),
                Map.entry("laid-kept", joined(MendRows::laidKept)),
                Map.entry("laid-death", joined(MendRows::laidDeath)),
                Map.entry("laid-nowhere", joined(MendRows::laidNowhere)),
                Map.entry("laid-unread", joined(MendRows::laidUnread)),
                Map.entry("ground", joined(MendRows::ground)),
                Map.entry("ground-most", joined(MendRows::groundMost)));
    }

    static Consumer<Rows.Row> joined(final BiConsumer<Rows.Row, StandIn> row) {
        return r -> {
            final StandIn who = StandIn.join(r.level, "HaftTester", Rows.SPOT.getX() + 0.5, Rows.SPOT.getY() + 1, Rows.SPOT.getZ() + 0.5);
            r.level.getEntitiesOfClass(FlyingHead.class, new AABB(Rows.SPOT).inflate(16)).forEach(FlyingHead::discard);
            r.level.setBlockAndUpdate(BENCH, Blocks.AIR.defaultBlockState());
            forget(who);
            r.level.getEntitiesOfClass(ItemEntity.class, new AABB(Rows.SPOT).inflate(16)).forEach(ItemEntity::discard);
            try {
                row.accept(r, who);
            } finally {
                who.leave();
            }
        };
    }

    // ---- what wear does ----

    /** The whole dig is slower, with what an enchantment adds: Efficiency II adds 5 to the tool's 8. */
    private static void slower(final Rows.Row r, final StandIn who) {
        r.hold("test_pick").give(who.player);
        who.tick(1);
        r.wearTo("edge", 19.5);
        r.want("speed while worn", 8F, digs(who, Blocks.STONE));
        r.wearTo("edge", 20);
        r.want("speed once dull", 4F, digs(who, Blocks.STONE));
        r.want("speed on what it is no tool for", 1F, digs(who, Blocks.DIRT));
        r.want("right tool still", true, r.stack.isCorrectToolForDrops(Blocks.STONE.defaultBlockState()));
        r.stack.enchant(r.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.EFFICIENCY), 2);
        who.tick(1);
        r.want("speed once dull, enchanted", 6.5F, digs(who, Blocks.STONE));
        r.wearTo("edge", 0);
        r.want("speed once keen, enchanted", 13F, digs(who, Blocks.STONE));
    }

    static float digs(final StandIn who, final Block block) {
        who.player.setOnGround(true);
        return who.player.getDigSpeed(block.defaultBlockState(), Rows.SPOT);
    }

    /** A test tool hits for 5 while sound; a dull edge leaves a quarter of that. */
    private static void weaker(final Rows.Row r, final StandIn who) {
        r.hold("test_pick").give(who.player);
        who.tick(1);
        r.want("damage while keen", 5.0, who.player.getAttributeValue(Attributes.ATTACK_DAMAGE));
        r.wearTo("edge", 20);
        who.tick(1);
        r.want("damage once dull", 1.25, who.player.getAttributeValue(Attributes.ATTACK_DAMAGE));
        r.wearTo("edge", 0);
        who.tick(1);
        r.want("damage once mended", 5.0, who.player.getAttributeValue(Attributes.ATTACK_DAMAGE));
    }

    /** Off is off: it digs and hits as an empty hand, brings no stone, strips no log, and nothing wears it more. */
    private static void headless(final Rows.Row r, final StandIn who) {
        r.hold("test_maul").give(who.player);
        r.wearTo("head", 10);
        who.tick(1);
        r.want("speed", 1F, r.stack.getDestroySpeed(Blocks.STONE.defaultBlockState()));
        r.want("right tool", false, r.stack.isCorrectToolForDrops(Blocks.STONE.defaultBlockState()));
        r.want("damage", 1.0, who.player.getAttributeValue(Attributes.ATTACK_DAMAGE));
        r.hold("test_maul").wearTo("head", 10);
        r.uses(Blocks.OAK_LOG);
        r.want("the log", Blocks.OAK_LOG, r.level.getBlockState(Rows.SPOT).getBlock());
        r.mines(Blocks.STONE);
        r.want("head", 10.0, r.wear().part("head").wear());
    }

    private void rattle(final Rows.Row r) {
        r.hold("test_maul").wearTo("head", 1);
        sounds.clear();
        r.mines(Blocks.STONE);
        r.want("a tight head rattled", false, sounds.contains("minecraft:block.chain.step"));
        r.wearTo("head", 2);
        sounds.clear();
        r.mines(Blocks.STONE);
        r.want("a loose head rattled", true, sounds.contains("minecraft:block.chain.step"));
    }

    private void begins(final Rows.Row r) {
        r.hold("test_maul");
        sounds.clear();
        r.mines(Blocks.STONE);
        r.want("heard at the first block", false, sounds.contains("minecraft:block.chain.place"));
        r.mines(Blocks.STONE);
        r.want("the head", "loose", r.state("head"));
        r.want("heard as it came loose", true, sounds.contains("minecraft:block.chain.place"));
    }

    /** Loose, it slips at the next use whatever its wear; tight, never. */
    private static void slips(final Rows.Row r) {
        r.hold("test_maul").mines(Blocks.STONE);
        r.want("a tight head", "tight", r.state("head"));
        r.wearTo("head", 2);
        r.mines(Blocks.STONE);
        r.want("a loose head", "off", r.state("head"));
        r.want("its wear", 10.0, r.wear().part("head").wear());
        r.want("the tool's count", 1, r.stack.getCount());
    }

    /** The head is seen to fly, only its owner has it back, and the tool is the same one all along. */
    private static void flies(final Rows.Row r, final StandIn who) {
        r.hold("test_maul").give(who.player);
        r.wearTo("head", 2);
        r.level.setBlockAndUpdate(Rows.SPOT, Blocks.STONE.defaultBlockState());
        who.player.gameMode.destroyBlock(Rows.SPOT);
        final List<FlyingHead> heads = heads(r);
        r.want("heads in the air", 1, heads.size());
        if (heads.isEmpty()) return;
        final FlyingHead head = heads.getFirst();
        r.want("what flies", Items.IRON_INGOT, head.getItem().getItem());
        r.want("it starts before their eyes", true, head.position().distanceTo(who.player.getEyePosition()) > 0.2);
        for (int i = 0; i < 20; i++) head.tick();
        head.tickCount = 20;                                                               // the level counts, not the entity
        head.playerTouch(r.player);
        r.want("another's touch", "off", r.state("head"));
        for (int slot = 1; slot < who.player.getInventory().items.size(); slot++) who.player.getInventory().setItem(slot, new ItemStack(Items.DIRT, 64));
        head.playerTouch(who.player);
        r.want("its owner's touch, their hands full", "loose", r.state("head"));
        r.want("the head is gone", 0, heads(r).size());
        r.want("what is held", r.stack, who.player.getMainHandItem());
        r.want("the tool's count", 1, r.stack.getCount());
        // from a small hand it starts as much nearer, not in the wall beyond
        who.player.getAttribute(Attributes.SCALE).setBaseValue(0.0625);
        try {
            r.wearTo("head", 2);
            r.level.setBlockAndUpdate(Rows.SPOT, Blocks.STONE.defaultBlockState());
            who.player.gameMode.destroyBlock(Rows.SPOT);
            r.want("heads of a small one", 1, heads(r).size());
            heads(r).forEach(h -> r.want("it starts near a small one's eyes", true, h.position().distanceTo(who.player.getEyePosition()) < 0.05));
        } finally {
            who.player.getAttribute(Attributes.SCALE).setBaseValue(1);
            heads(r).forEach(FlyingHead::discard);
        }
    }

    /** Two mauls without a head, the other one first in the pack: it goes back on the one it left. */
    private static void fliesToOwn(final Rows.Row r, final StandIn who) {
        final ItemStack other = r.hold("test_maul").wearTo("head", 10).stack;
        other.set(DataComponents.CUSTOM_NAME, Component.literal("the other"));
        who.player.getInventory().selected = 1;
        r.hold("test_maul").give(who.player);
        who.player.getInventory().setItem(0, other);
        r.wearTo("head", 2);
        r.level.setBlockAndUpdate(Rows.SPOT, Blocks.STONE.defaultBlockState());
        who.player.gameMode.destroyBlock(Rows.SPOT);
        r.want("heads in the air", 1, heads(r).size());
        for (final FlyingHead head : heads(r)) {
            head.tickCount = 20;
            head.playerTouch(who.player);
        }
        r.want("the one it left", "loose", r.state("head"));
        r.stack = other;
        r.want("the other", "off", r.state("head"));
    }

    /** A machine goes by the name of whoever built it: its head is not theirs to put on their own maul. */
    private static void fliesMachine(final Rows.Row r, final StandIn who) {
        final FakePlayer machine = machine(r, who);
        r.hold("test_maul").wearTo("head", 2).give(machine);
        r.level.setBlockAndUpdate(Rows.SPOT, Blocks.STONE.defaultBlockState());
        machine.gameMode.destroyBlock(Rows.SPOT);
        r.want("heads in the air", 1, heads(r).size());
        r.hold("test_maul").wearTo("head", 10).give(who.player);
        for (final FlyingHead head : heads(r)) {
            head.tickCount = 20;
            head.playerTouch(who.player);
        }
        r.want("its builder's own maul", "off", r.state("head"));
    }

    private static FakePlayer machine(final Rows.Row r, final StandIn who) {
        final FakePlayer machine = FakePlayerFactory.get(r.level, new GameProfile(who.player.getUUID(), "[haft-machine]"));
        machine.setGameMode(GameType.SURVIVAL);
        machine.moveTo(Rows.SPOT.getX() + 0.5, Rows.SPOT.getY() + 1, Rows.SPOT.getZ() + 0.5);
        return machine;
    }

    /** The head gone for good (a crash, lava): bare hands put it back on, only slower. */
    private static void headLost(final Rows.Row r, final StandIn who) {
        r.hold("test_maul").give(who.player);
        r.wearTo("head", 10);
        r.want("begun", true, uses(r, who));
        who.tick(3);
        r.want("after three ticks", "off", r.state("head"));
        who.tick(1);
        r.want("after four", "loose", r.state("head"));
    }

    // ---- mended in the hand ----

    private static void whet(final Rows.Row r, final StandIn who) {
        r.hold("test_pick").give(who.player);
        r.wearTo("edge", 25);
        r.want("with an empty other hand", false, uses(r, who));
        who.player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.FLINT, 3));
        r.want("with a flint", true, uses(r, who));
        who.tick(6);
        r.want("edge", 10.0, r.wear().part("edge").wear());
        r.want("flints left", 2, who.player.getOffhandItem().getCount());
        r.want("once it is only worn", false, uses(r, who));
    }

    private static void whetCutShort(final Rows.Row r, final StandIn who) {
        whets(r, who);
        who.tick(5);
        who.player.releaseUsingItem();
        who.tick(5);
        r.want("edge", 25.0, r.wear().part("edge").wear());
        r.want("flints left", 3, who.player.getOffhandItem().getCount());
    }

    /** The stone is put away at the last moment: neither it nor what came in its place is spent. */
    private static void whetSwapped(final Rows.Row r, final StandIn who) {
        whets(r, who);
        who.tick(5);
        who.player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.DIAMOND, 3));
        who.tick(5);
        r.want("edge", 25.0, r.wear().part("edge").wear());
        r.want("diamonds left", 3, who.player.getOffhandItem().getCount());
        r.want("still at it", false, who.player.isUsingItem());
        r.stack.finishUsingItem(r.level, who.player);                                      // as when another mod ends a use early
        r.want("edge when it is ended for them", 25.0, r.wear().part("edge").wear());
        r.want("diamonds left then", 3, who.player.getOffhandItem().getCount());
    }

    /** Use held on after a mend: no next one begins, though the edge is dull again, and no line is written over the last, until it is let go. */
    private static void whetHeld(final Rows.Row r, final StandIn who) {
        whets(r, who);
        who.tick(5);
        who.told();
        who.tick(1);
        for (int i = 0; i < 3; i++) {
            who.player.tickCount += 4;
            r.stack.use(r.level, who.player, InteractionHand.MAIN_HAND);
        }
        r.want("told while it is held", List.of("Edge: worn"), who.told());
        r.wearTo("edge", 25);
        who.player.tickCount += 4;
        r.want("left for the other hand while it is held", InteractionResult.CONSUME, r.stack.use(r.level, who.player, InteractionHand.MAIN_HAND).getResult());
        r.want("begun while it is held", false, who.player.isUsingItem());
        r.wearTo("edge", 10);
        uses(r, who);
        r.want("told once it is used anew", List.of("Flint mends nothing on this as it is"), who.told());
        who.player.tickCount += 4;
        r.want("left for the other hand after a line", false, r.stack.use(r.level, who.player, InteractionHand.MAIN_HAND).getResult().consumesAction());
    }

    /** A machine uses an item to its end at once, so a mend would take it no time at all. */
    private static void whetMachine(final Rows.Row r, final StandIn who) {
        final FakePlayer machine = machine(r, who);
        r.hold("test_pick").wearTo("edge", 25).give(machine);
        machine.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.FLINT, 3));
        r.want("begun", false, r.stack.use(r.level, machine, InteractionHand.MAIN_HAND).getResult().consumesAction());
    }

    /** A dull pick and three flints, and the mend begun. */
    private static void whets(final Rows.Row r, final StandIn who) {
        r.hold("test_pick").wearTo("edge", 25).give(who.player);
        who.player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.FLINT, 3));
        r.want("begun", true, uses(r, who));
    }

    /** Presses use anew with what is in the main hand; whether something began. */
    private static boolean uses(final Rows.Row r, final StandIn who) {
        who.player.tickCount += 20;
        return who.player.getMainHandItem().use(r.level, who.player, InteractionHand.MAIN_HAND).getResult().consumesAction();
    }

    /** Bare hands put a head back on, and do nothing for one that is only loose. */
    private static void refitOnlyOff(final Rows.Row r, final StandIn who) {
        r.hold("test_maul").give(who.player);
        r.wearTo("head", 5);
        r.want("begun", false, uses(r, who));
    }

    // ---- mended at a bench ----

    private static void bench(final Rows.Row r, final StandIn who) {
        r.hold("test_pick").give(who.player);
        r.wearTo("edge", 25);
        clickBench(r, who, true);
        r.want("the hand once it is laid down", true, who.player.getMainHandItem().isEmpty());
        r.want("tools in their save", 1, laid(who).size());
        r.want("what is seen there", "haftandhelm:test_pick", seen(r).getString("id"));
        who.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.RED_WOOL, 5));
        click(r, who);
        click(r, who);
        r.want("strokes so far", 2, benchData(r).getCompound("begun").getInt("strokes"));
        click(r, who);
        r.want("the wool", 5, who.player.getMainHandItem().getCount());
        who.player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        click(r, who);
        r.stack = who.player.getMainHandItem();
        r.want("count", 1, r.stack.getCount());
        r.want("edge", 0.0, r.wear().part("edge").wear());
        r.want("metal lost", 0.1, r.wear().part("edge").lost());
        r.want("marks", Map.of("seam", 1), r.wear().part("edge").marks());
        r.want("tooltip", List.of("Edge: keen, 10% ground away, a gold seam", "Haft: sound"), r.tooltip());
        r.want("the bench once it is taken", true, seen(r).isEmpty());
        r.want("tools in their save once it is taken", 0, laid(who).size());
    }

    /** What a mend is done with is spent as its file says, and only once the last stroke is done. */
    private static void benchSpends(final Rows.Row r, final StandIn who) {
        r.hold("test_pick").give(who.player);
        r.wearTo("edge", 25);
        clickBench(r, who, true);
        final ItemStack shears = new ItemStack(Items.SHEARS);
        who.player.setItemInHand(InteractionHand.MAIN_HAND, shears);
        click(r, who);
        click(r, who);
        r.want("the shears before the last stroke", 0, shears.getDamageValue());
        click(r, who);
        r.want("the shears after it", 2, shears.getDamageValue());

        r.hold("test_maul").give(who.player);
        r.wearTo("head", 10);
        clickBench(r, who, true);
        who.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK, 4));
        click(r, who);
        r.want("sticks left", 2, who.player.getMainHandItem().getCount());
        who.player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        click(r, who);
        r.stack = who.player.getMainHandItem();
        r.want("the head", 0.0, r.wear().part("head").wear());
    }

    /** A stroke with what mends another part, or on a tool that needs nothing, does nothing and spends nothing. */
    private static void benchWrong(final Rows.Row r, final StandIn who) {
        r.hold("test_pick").give(who.player);
        r.wearTo("edge", 25);
        clickBench(r, who, true);
        who.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK, 4));
        click(r, who);
        r.want("sticks left", 4, who.player.getMainHandItem().getCount());
        r.want("begun", false, benchData(r).contains("begun"));
        r.want("still there", "haftandhelm:test_pick", seen(r).getString("id"));

        who.player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        click(r, who);
        r.stack = who.player.getMainHandItem();
        r.wearTo("edge", 0);
        click(r, who);
        who.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SHEARS));
        who.told();
        for (int i = 0; i < 3; i++) click(r, who);
        r.want("told of one that is keen", Collections.nCopies(3, "Shears mends nothing on this as it is"), who.told());
        r.want("the shears", 0, who.player.getMainHandItem().getDamageValue());
        r.want("begun on it", false, benchData(r).contains("begun"));
    }

    private void strokesHeard(final Rows.Row r, final StandIn who) {
        r.hold("test_pick").give(who.player);
        r.wearTo("edge", 25);
        who.player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.FLINT));
        sounds.clear();
        uses(r, who);
        who.tick(1);
        r.want("heard in the hand", true, sounds.contains("minecraft:block.grindstone.use"));
        who.player.releaseUsingItem();
        clickBench(r, who, true);
        who.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.RED_WOOL));
        sounds.clear();
        click(r, who);
        r.want("heard at the bench", true, sounds.contains("minecraft:block.grindstone.use"));
    }

    /** Taken only into an empty hand, so an inventory with no room never comes into it; and what the hand holds stays there. */
    private static void benchHandsFull(final Rows.Row r, final StandIn who) {
        r.hold("test_pick").give(who.player);
        clickBench(r, who, true);
        for (int slot = 0; slot < who.player.getInventory().items.size(); slot++) who.player.getInventory().setItem(slot, new ItemStack(Items.DIRT, 64));
        r.want("the click was used up", true, click(r, who).consumesAction());
        r.want("still there", "haftandhelm:test_pick", seen(r).getString("id"));
        r.want("in the hand", 64, who.player.getMainHandItem().getCount());
        r.want("on the bench", Blocks.AIR, r.level.getBlockState(BENCH.above()).getBlock());
        who.player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        click(r, who);
        r.want("in the hand once it is free", "haftandhelm:test_pick", BuiltInRegistries.ITEM.getKey(who.player.getMainHandItem().getItem()).toString());
    }

    /** Its bench is gone: nothing falls, and the tool is back in its owner's pack as it was. */
    private static void benchBroken(final Rows.Row r, final StandIn who) {
        r.hold("test_pick").give(who.player);
        r.wearTo("edge", 7);
        clickBench(r, who, true);
        who.looks();
        r.want("tools in their save while the bench stands", 1, laid(who).size());
        r.level.destroyBlock(BENCH, false);
        who.looks();
        r.want("tools on the ground", 0, r.level.getEntitiesOfClass(ItemEntity.class, new AABB(BENCH).inflate(3)).size());
        r.stack = who.player.getInventory().getItem(0);
        r.want("in the pack", "haftandhelm:test_pick", BuiltInRegistries.ITEM.getKey(r.stack.getItem()).toString());
        r.want("its count", 1, r.stack.getCount());
        r.want("its wear", 7.0, r.wear().part("edge").wear());
        r.want("tools in their save then", 0, laid(who).size());
    }

    /** With no room in the pack it waits in the save, and comes back once there is. */
    private static void benchNoRoom(final Rows.Row r, final StandIn who) {
        final String name = r.hold("test_pick").give(who.player).stack.getHoverName().getString();
        clickBench(r, who, true);
        for (int slot = 0; slot < who.player.getInventory().items.size(); slot++) who.player.getInventory().setItem(slot, new ItemStack(Items.DIRT, 64));
        r.level.destroyBlock(BENCH, false);
        who.told();
        who.looks();
        r.want("told", List.of("There is no room in your pack for " + name + ", and its bench is gone"), who.told());
        r.want("tools in their save", 1, laid(who).size());
        r.want("dirt", 36 * 64, who.player.getInventory().countItem(Items.DIRT));
        r.want("tools on the ground", 0, r.level.getEntitiesOfClass(ItemEntity.class, new AABB(BENCH).inflate(3)).size());
        who.player.getInventory().setItem(20, ItemStack.EMPTY);
        who.looks();
        r.want("in the slot that came free", "haftandhelm:test_pick", BuiltInRegistries.ITEM.getKey(who.player.getInventory().getItem(20).getItem()).toString());
        r.want("tools in their save then", 0, laid(who).size());
    }

    /** With one stick, where wedging takes two: nothing is done and nothing spent. */
    private static void benchFew(final Rows.Row r, final StandIn who) {
        r.hold("test_maul").give(who.player);
        r.wearTo("head", 10);
        clickBench(r, who, true);
        who.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
        who.told();
        click(r, who);
        r.want("sticks left", 1, who.player.getMainHandItem().getCount());
        r.want("told", List.of("That takes 2 of them"), who.told());
        r.want("tools in their save", 1, laid(who).size());
        who.player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        click(r, who);
        r.stack = who.player.getMainHandItem();
        r.want("the head", "off", r.state("head"));
    }

    /** A name and an enchantment are there after a mend, as is what no mend touched. */
    private static void benchRest(final Rows.Row r, final StandIn who) {
        r.hold("test_pick").give(who.player);
        r.wearTo("edge", 25).wearTo("haft", 3);
        r.stack.set(DataComponents.CUSTOM_NAME, Component.literal("Old Faithful"));
        r.stack.enchant(r.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.EFFICIENCY), 2);
        final Object enchantments = r.stack.get(DataComponents.ENCHANTMENTS);
        clickBench(r, who, true);
        who.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.RED_WOOL));
        for (int i = 0; i < 3; i++) click(r, who);
        who.player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        click(r, who);
        r.stack = who.player.getMainHandItem();
        r.want("name", "Old Faithful", r.stack.getHoverName().getString());
        r.want("enchantments", enchantments, r.stack.getOrDefault(DataComponents.ENCHANTMENTS, "none"));
        r.worn(0, 3);
    }

    /** Use held down: the tool is not taken up again, a finished mend is not followed by the next, and its line stays. */
    private static void benchHeld(final Rows.Row r, final StandIn who) {
        r.hold("test_pick").give(who.player);
        r.wearTo("edge", 25);
        clickBench(r, who, true);
        for (int i = 0; i < 3; i++) hold(r, who);
        r.want("still there while use is held", "haftandhelm:test_pick", seen(r).getString("id"));
        who.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.RED_WOOL));
        for (int i = 0; i < 2; i++) hold(r, who);
        r.want("strokes with use held", 2, benchData(r).getCompound("begun").getInt("strokes"));
        who.told();
        for (int i = 0; i < 4; i++) hold(r, who);
        r.want("told from the last stroke on", List.of("Edge: keen, 10% ground away, a gold seam"), who.told());
        click(r, who);
        r.want("told once it is used anew", List.of("Red Wool mends nothing on this as it is"), who.told());
    }

    /** A machine lays nothing down: it would be in no save. */
    private static void benchMachine(final Rows.Row r, final StandIn who) {
        r.level.setBlockAndUpdate(BENCH, BuiltInRegistries.BLOCK.get(HaftAndHelm.id("test_bench")).defaultBlockState());
        r.hold("test_pick");
        click(r, r.player);
        r.want("its hand", 1, r.player.getMainHandItem().getCount());
        r.want("the bench", true, seen(r).isEmpty());
    }

    /** Another may work it while its owner is there, and never take it up. */
    private static void benchOthers(final Rows.Row r, final StandIn who) {
        r.hold("test_pick").give(who.player);
        r.wearTo("edge", 25);
        clickBench(r, who, true);
        final StandIn other = StandIn.join(r.level, "HaftOther", Rows.SPOT.getX() + 0.5, Rows.SPOT.getY() + 1, Rows.SPOT.getZ() + 0.5);
        try {
            other.told();
            click(r, other);
            r.want("the other's hand", true, other.player.getMainHandItem().isEmpty());
            r.want("told", List.of("That is HaftTester's"), other.told());
            other.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.RED_WOOL));
            click(r, other);
            r.want("strokes", 1, benchData(r).getCompound("begun").getInt("strokes"));
            who.leave();
            other.told();
            click(r, other);
            r.want("strokes once its owner is away", 1, benchData(r).getCompound("begun").getInt("strokes"));
            r.want("told then", List.of("HaftTester is away, and the tool is theirs"), other.told());
            who.back();
            click(r, other);
            click(r, other);
            click(r, who);
            r.stack = who.player.getMainHandItem();
            r.want("edge", 0.0, r.wear().part("edge").wear());
        } finally {
            other.leave();
        }
    }

    /** After a crash the block may be older or newer than the player's file. Either way there is one tool, where the file has it. */
    private static void benchCrash(final Rows.Row r, final StandIn who) {
        r.hold("test_pick").give(who.player);
        r.wearTo("edge", 7);
        clickBench(r, who, true);
        final CompoundTag laid = r.level.getBlockEntity(BENCH).saveWithoutMetadata(r.level.registryAccess());
        click(r, who);
        final CompoundTag bare = r.level.getBlockEntity(BENCH).saveWithoutMetadata(r.level.registryAccess());
        r.want("in the hand", 1, who.player.getMainHandItem().getCount());

        r.level.getBlockEntity(BENCH).loadWithComponents(laid, r.level.registryAccess());
        who.player.getInventory().setItem(5, who.player.getMainHandItem());
        who.player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        click(r, who);
        r.want("taken from a bench that shows what its owner has", true, who.player.getMainHandItem().isEmpty());
        r.want("that bench then", true, seen(r).isEmpty());

        r.level.getBlockEntity(BENCH).loadWithComponents(laid, r.level.registryAccess());
        who.player.setItemInHand(InteractionHand.MAIN_HAND, who.player.getInventory().removeItemNoUpdate(5));
        click(r, who);
        r.want("laid on a bench that still shows it", 1, laid(who).size());
        r.want("the hand then", true, who.player.getMainHandItem().isEmpty());

        r.level.getBlockEntity(BENCH).loadWithComponents(bare, r.level.registryAccess());
        who.looks();
        r.want("seen on a bench that forgot it", "haftandhelm:test_pick", seen(r).getString("id"));
        click(r, who);
        r.stack = who.player.getMainHandItem();
        r.want("its count", 1, r.stack.getCount());
        r.want("its wear", 7.0, r.wear().part("edge").wear());
        r.want("tools in their save", 0, laid(who).size());
    }

    /** The block is older than the player's file, and shows the tool as it was before its mend. */
    private static void benchOlder(final Rows.Row r, final StandIn who) {
        r.hold("test_pick").give(who.player);
        r.wearTo("edge", 25);
        clickBench(r, who, true);
        final CompoundTag old = r.level.getBlockEntity(BENCH).saveWithoutMetadata(r.level.registryAccess());
        who.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.RED_WOOL));
        for (int i = 0; i < 3; i++) click(r, who);
        r.level.getBlockEntity(BENCH).loadWithComponents(old, r.level.registryAccess());
        r.want("the old picture first", true, seen(r).equals(old.getCompound("tool")));
        who.told();
        click(r, who);
        r.want("told", List.of("Red Wool mends nothing on this as it is"), who.told());
        r.want("the old picture still", false, seen(r).equals(old.getCompound("tool")));
    }

    /** One that the game cannot write stays in the hand: laid down, it would be gone from its owner's file. */
    private static void benchUnfit(final Rows.Row r, final StandIn who) {
        r.hold("test_pick").give(who.player);
        r.stack.set(DataComponents.MAX_STACK_SIZE, 1000);
        who.told();
        clickBench(r, who, true);
        r.want("in the hand", 1, who.player.getMainHandItem().getCount());
        r.want("told", List.of(r.stack.getHoverName().getString() + " cannot be left here"), who.told());
        forget(who);
        r.level.setBlockAndUpdate(BENCH, Blocks.AIR.defaultBlockState());
        who.player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);               // or their own file is not written either
    }

    /** What a client is sent once the tool is taken: it stops showing it. */
    private static void benchSeen(final Rows.Row r, final StandIn who) {
        r.hold("test_pick").give(who.player);
        clickBench(r, who, true);
        final BlockEntity client = BlockEntity.loadStatic(BENCH, r.level.getBlockState(BENCH), r.level.getBlockEntity(BENCH).saveWithFullMetadata(r.level.registryAccess()), r.level.registryAccess());
        r.want("while it lies there", false, client.saveCustomOnly(r.level.registryAccess()).isEmpty());
        click(r, who);
        client.onDataPacket(null, (ClientboundBlockEntityDataPacket) r.level.getBlockEntity(BENCH).getUpdatePacket(), r.level.registryAccess());
        r.want("once it is taken", new CompoundTag(), client.saveCustomOnly(r.level.registryAccess()));
    }

    /** Saved with its chunk and read again: the tool, and the strokes it has had. */
    private static void benchKept(final Rows.Row r, final StandIn who) {
        r.hold("test_pick").give(who.player);
        r.wearTo("edge", 25);
        clickBench(r, who, true);
        who.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.RED_WOOL));
        click(r, who);
        final CompoundTag before = benchData(r);
        final CompoundTag saved = r.level.getBlockEntity(BENCH).saveWithFullMetadata(r.level.registryAccess());
        final BlockEntity read = BlockEntity.loadStatic(BENCH, r.level.getBlockState(BENCH), saved, r.level.registryAccess());
        r.level.setBlockEntity(read);
        r.want("what was read", before, benchData(r));
        r.want("strokes", 1, benchData(r).getCompound("begun").getInt("strokes"));
    }

    /** In the player's file with everything else of theirs: they leave, come back and take it up. */
    private static void laidKept(final Rows.Row r, final StandIn who) {
        r.hold("test_pick").give(who.player);
        r.wearTo("edge", 7);
        clickBench(r, who, true);
        who.rejoin();
        r.want("tools in the file", 1, laid(who.file()).size());
        r.want("tools in their save", 1, laid(who).size());
        click(r, who);
        r.stack = who.player.getMainHandItem();
        r.want("its count", 1, r.stack.getCount());
        r.want("its wear", 7.0, r.wear().part("edge").wear());
    }

    /** Whoever dies has it lying there still, though their last click comes in after it and their bench is broken: the pack that took it would be lost. */
    private static void laidDeath(final Rows.Row r, final StandIn who) {
        r.hold("test_pick").give(who.player);
        clickBench(r, who, true);
        who.dies();
        click(r, who);
        r.want("in the hand of the dead", true, who.player.getMainHandItem().isEmpty());
        r.level.setBlockAndUpdate(BENCH, Blocks.AIR.defaultBlockState());
        who.looks();
        who.comesBack();
        r.want("tools in their save", 1, laid(who).size());
        who.looks();
        r.want("in the pack of the living", 1, who.player.getInventory().countItem(BuiltInRegistries.ITEM.get(HaftAndHelm.id("test_pick"))));
    }

    /** Two from a file whose places cannot be read: both come back to the pack. So do two that it has at one place. */
    private static void laidNowhere(final Rows.Row r, final StandIn who) {
        final Item pick = BuiltInRegistries.ITEM.get(HaftAndHelm.id("test_pick"));
        reads(r, who, laidPick(r), laidPick(r));
        who.looks();
        r.want("in the pack", 2, who.player.getInventory().countItem(pick));

        r.level.setBlockAndUpdate(BENCH, Blocks.AIR.defaultBlockState());
        final CompoundTag one = laidPick(r);
        one.put("at", GlobalPos.CODEC.encodeStart(NbtOps.INSTANCE, GlobalPos.of(r.level.dimension(), BENCH)).getOrThrow());
        reads(r, who, one, one.copy());
        who.looks();
        r.want("in the pack with two of one place", 4, who.player.getInventory().countItem(pick));
    }

    /** One whose component throws as it is read, as another mod's may: it takes no other with it, and stays in the file as it was. */
    private static void laidUnread(final Rows.Row r, final StandIn who) {
        final CompoundTag bad = laidPick(r);
        final ListTag bundle = new ListTag();
        for (final int most : new int[] {97, 89, 83, 79, 73, 71}) {                        // the game adds their weights up as fractions, which overflow
            final CompoundTag stone = (CompoundTag) new ItemStack(Items.STONE).save(r.level.registryAccess());
            final CompoundTag components = new CompoundTag();
            components.putInt("minecraft:max_stack_size", most);
            stone.put("components", components);
            bundle.add(stone);
        }
        final CompoundTag components = new CompoundTag();
        components.put("minecraft:bundle_contents", bundle);
        bad.getCompound("tool").put("components", components);
        reads(r, who, bad.copy(), laidPick(r));
        who.looks();
        r.want("in the pack", 1, who.player.getInventory().countItem(BuiltInRegistries.ITEM.get(HaftAndHelm.id("test_pick"))));
        r.want("in the file", List.of(bad), List.copyOf(laid(who)));
        forget(who);
    }

    private static CompoundTag laidPick(final Rows.Row r) {
        final CompoundTag one = new CompoundTag();
        one.put("tool", new ItemStack(BuiltInRegistries.ITEM.get(HaftAndHelm.id("test_pick"))).save(r.level.registryAccess()));
        return one;
    }

    /** Has them come back from a file that says this of their tools. */
    @SuppressWarnings("unchecked")
    private static void reads(final Rows.Row r, final StandIn who, final CompoundTag... laid) {
        final ListTag file = new ListTag();
        file.addAll(List.of(laid));
        who.player.setData((AttachmentType<LaidTools>) NeoForgeRegistries.ATTACHMENT_TYPES.get(HaftAndHelm.id("laid_tools")), LaidTools.SAVED.read(who.player, file, r.level.registryAccess()));
    }

    // ---- metal ground away ----

    /** With a tenth of its metal gone the edge is dull at 18, where a new one is at 20, and it stops at 27. */
    private static void ground(final Rows.Row r, final StandIn who) {
        r.hold("test_pick").setPart("edge", new PartWear(17.9, 0.1, Map.of())).give(who.player);
        r.want("at 17.9", "worn", r.state("edge"));
        r.setPart("edge", new PartWear(18, 0.1, Map.of()));
        r.want("at 18", "dull", r.state("edge"));
        r.want("its speed", 4F, digs(who, Blocks.STONE));
        for (int i = 0; i < 20; i++) r.mines(Blocks.STONE);
        r.want("the most", 27.0, r.wear().part("edge").wear());
    }

    /** However often it is ground, no more goes than the part may lose, and each time it is as keen as it can be. */
    private static void groundMost(final Rows.Row r, final StandIn who) {
        r.hold("test_pick").give(who.player);
        for (int time = 0; time < 5; time++) {
            r.wearTo("edge", 15);
            clickBench(r, who, time == 0);
            r.want("hand once it is laid down, time " + time, true, who.player.getMainHandItem().isEmpty());
            who.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.RED_WOOL));
            for (int i = 0; i < 3; i++) click(r, who);
            who.player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            click(r, who);
            r.stack = who.player.getMainHandItem();
        }
        r.want("metal lost", 0.25, r.wear().part("edge").lost());
        r.want("edge", "keen", r.state("edge"));
        r.want("marks", Map.of("seam", 5), r.wear().part("edge").marks());
    }

    // ---- hands ----

    static List<FlyingHead> heads(final Rows.Row r) {
        return r.level.getEntitiesOfClass(FlyingHead.class, new AABB(Rows.SPOT).inflate(16));
    }

    /** Nothing of theirs lies on any bench. */
    static void forget(final StandIn who) {
        who.player.removeData(NeoForgeRegistries.ATTACHMENT_TYPES.get(HaftAndHelm.id("laid_tools")));
    }

    /** Clicks the bench with what is held, on a new bench if asked. */
    static void clickBench(final Rows.Row r, final StandIn who, final boolean anew) {
        if (anew) {
            forget(who);
            r.level.setBlockAndUpdate(BENCH, Blocks.AIR.defaultBlockState());
            r.level.getEntitiesOfClass(ItemEntity.class, new AABB(BENCH).inflate(3)).forEach(ItemEntity::discard);
            r.level.setBlockAndUpdate(BENCH, BuiltInRegistries.BLOCK.get(HaftAndHelm.id("test_bench")).defaultBlockState());
        }
        click(r, who);
    }

    /** A press of use on the bench, as the server takes it from a client. */
    static InteractionResult click(final Rows.Row r, final StandIn who) {
        who.player.tickCount += 20;
        return click(r, who.player);
    }

    /** What use held down sends every four ticks. */
    private static void hold(final Rows.Row r, final StandIn who) {
        who.player.tickCount += 4;
        click(r, who.player);
    }

    private static InteractionResult click(final Rows.Row r, final ServerPlayer who) {
        final BlockHitResult at = new BlockHitResult(Vec3.atCenterOf(BENCH), Direction.UP, BENCH, false);
        return who.gameMode.useItemOn(who, r.level, who.getMainHandItem(), InteractionHand.MAIN_HAND, at);
    }

    static CompoundTag benchData(final Rows.Row r) {
        final BlockEntity bench = r.level.getBlockEntity(BENCH);
        return bench == null ? new CompoundTag() : bench.saveCustomOnly(r.level.registryAccess());
    }

    /** What the bench shows. */
    static CompoundTag seen(final Rows.Row r) {
        return benchData(r).getCompound("tool");
    }

    /** The tools on benches as they would be saved with the player now. */
    static ListTag laid(final StandIn who) {
        return laid(who.player.saveWithoutId(new CompoundTag()));
    }

    static ListTag laid(final CompoundTag player) {
        return player.getCompound("neoforge:attachments").getList("haftandhelm:laid_tools", Tag.TAG_COMPOUND);
    }

}
