package dev.acemagex.stint.test;

import com.mojang.authlib.GameProfile;
import dev.acemagex.heddle.api.PickButton;
import dev.acemagex.heddle.api.PickEvent;
import dev.acemagex.heddle.api.PickPhase;
import dev.acemagex.heddle.api.PickReport;
import dev.acemagex.heddle.api.PickSample;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.stint.Stint;
import dev.acemagex.stint.api.ActSource;
import dev.acemagex.stint.api.RecordView;
import dev.acemagex.stint.api.block.LinkBoardBlock;
import dev.acemagex.stint.link.LinkBoardEntity;
import dev.acemagex.stint.link.LinkBoards;
import dev.acemagex.stint.link.LinkPicks;
import dev.acemagex.stint.link.LinkStep;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Stint 0.29.0's rows for {@code stint:link}, on a board of their own: {@code link-sheet} links one whole, {@code link-kept} lifts,
 * lays, reads back and breaks one half linked, {@code link-shared} has one player leave it and another go on. The test sheet is
 * iron nuggets that become iron bars, 12 by 12. Presses and acts go in where Heddle and the network hand Stint a player's; uses
 * go through the game's own. Run and logged as {@link CarveRows}' are. Internal: test only.
 */
public final class LinkRows {

    private static final List<String> ROWS = List.of("link-sheet", "link-kept", "link-shared");
    private static final int TOTAL = 253;
    private static DeferredBlock<LinkBoardBlock> board;
    private static int players;

    private LinkRows() {
    }

    /** Called only under the test switch. */
    public static void register(final IEventBus modBus) {
        final DeferredRegister.Blocks blocks = DeferredRegister.createBlocks("stint");
        board = blocks.register("test_link_board", () -> new LinkBoardBlock(BlockBehaviour.Properties.of().strength(1), Stint.id("test/link")));
        blocks.register(modBus);
    }

    static boolean run(final ServerLevel level, final String row) {
        final int at = ROWS.indexOf(row);
        if (at < 0) return false;
        final BlockPos pos = CarveRows.place(level, 90 + at);
        level.setBlock(pos, board.get().defaultBlockState(), 3);
        final String why = switch (row) {
            case "link-sheet" -> sheet(level, pos);
            case "link-kept" -> kept(level, pos);
            default -> shared(level, pos);
        };
        if (CarveRows.GOING_ON.equals(why)) return true;
        if (why == null) CarveRows.ok(row);
        else CarveRows.fail(row, why);
        return true;
    }

    private static FakePlayer linker(final ServerLevel level, final BlockPos pos, final ItemStack held) {
        players++;
        final FakePlayer p = FakePlayerFactory.get(level, new GameProfile(new UUID(0x5717a7e500004000L, 0x8000000000006000L + players), "stint_link_" + players));
        final Vec3 at = Vec3.atBottomCenterOf(pos).add(0, 0, -1.5);
        p.moveTo(at.x, at.y, at.z, 0F, 45F);
        p.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        p.getInventory().clearContent();
        p.setItemInHand(InteractionHand.MAIN_HAND, held);
        return p;
    }

    private static void use(final FakePlayer p, final BlockPos pos, final boolean sneaking) {
        p.setShiftKeyDown(sneaking);
        p.gameMode.useItemOn(p, p.serverLevel(), p.getMainHandItem(), InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
        p.setShiftKeyDown(false);
    }

    private static void press(final FakePlayer p, final BlockPos pos) {
        final TargetIdentity on = TargetIdentity.of(LinkPicks.SCENE, p.level().dimension(), new TargetId.AtBlock(pos));
        new LinkPicks().picked(new PickEvent(p, new PickReport(LinkPicks.SCENE, on, "board", PickButton.USE, PickPhase.PRESS, 1,
                List.of(new PickSample(Optional.empty(), Direction.UP, 0, 0)))));
    }

    private static Optional<RecordView> record(final ServerLevel level, final BlockPos pos) {
        return Stint.engine().at(level.dimension(), pos);
    }

    /** What a client says of how far it has come. */
    private static void link(final FakePlayer p, final BlockPos pos, final int links) {
        record(p.serverLevel(), pos).ifPresent(r -> Stint.engine().act(p, r.identity(), "link", new LinkStep.To(links), ActSource.CLIENT));
    }

    private static LinkBoardEntity at(final ServerLevel level, final BlockPos pos) {
        return (LinkBoardEntity) level.getBlockEntity(pos);
    }

    private static String is(final ServerLevel level, final BlockPos pos, final Item item, final int done) {
        final LinkBoardEntity b = at(level, pos);
        return b.held().is(item) && b.held().getCount() == 1 && b.done() == done ? null : "on the board: " + b.held() + " with " + b.done() + " links, not " + item + " with " + done;
    }

    private static String sheet(final ServerLevel level, final BlockPos pos) {
        final FakePlayer p = linker(level, pos, new ItemStack(Items.STICK));
        use(p, pos, false);
        if (!at(level, pos).held().isEmpty()) return "a stick was laid down";
        press(p, pos);
        if (record(level, pos).isPresent()) return "an empty board began a stint";
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_NUGGET, 3));
        use(p, pos, false);
        use(p, pos, false);
        String why = is(level, pos, Items.IRON_NUGGET, 0);
        if (why != null) return why;
        if (p.getMainHandItem().getCount() != 2) return p.getMainHandItem() + " left in the hand of 3 nuggets, one of them laid";
        link(p, pos, 5);
        if (at(level, pos).done() != 0) return "linked with no stint begun";
        press(p, pos);
        if (record(level, pos).isEmpty()) return "the press began nothing";
        link(p, pos, 23);
        link(p, pos, 7);
        link(p, pos, 200);
        link(p, pos, TOTAL + 1);
        link(p, pos, -4);
        why = is(level, pos, Items.IRON_NUGGET, 23);
        if (why != null) return "after a first row, then fewer links, far too many and none at all: " + why;
        for (int n = 46; n < TOTAL; n += 23) link(p, pos, n);
        why = is(level, pos, Items.IRON_NUGGET, 230);
        if (why != null) return why;
        link(p, pos, TOTAL);
        why = is(level, pos, Items.IRON_BARS, TOTAL);
        if (why != null) return "with the last link " + why;
        if (record(level, pos).isPresent()) return "the stint goes on with the sheet done";
        press(p, pos);
        return record(level, pos).isPresent() ? "a finished sheet began a stint" : null;
    }

    private static String kept(final ServerLevel level, final BlockPos pos) {
        final FakePlayer p = linker(level, pos, new ItemStack(Items.IRON_NUGGET));
        use(p, pos, false);
        press(p, pos);
        link(p, pos, 40);
        p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TORCH));
        use(p, pos, true);
        final ItemStack lifted = p.getMainHandItem();
        if (!at(level, pos).held().isEmpty() || !lifted.is(Items.IRON_NUGGET) || LinkBoards.links(lifted).done() != 40) return "lifted " + lifted + " with " + LinkBoards.links(lifted);
        if (record(level, pos).isPresent()) return "the stint outlived the lifting";
        use(p, pos, false);
        String why = is(level, pos, Items.IRON_NUGGET, 40);
        if (why != null) return "laid again: " + why;
        press(p, pos);
        link(p, pos, 41);
        // what the world keeps of it, read by a board that knows nothing
        final CompoundTag saved = at(level, pos).saveWithFullMetadata(level.registryAccess());
        level.setBlock(pos.above(3), board.get().defaultBlockState(), 3);
        at(level, pos.above(3)).loadWithComponents(saved, level.registryAccess());
        why = is(level, pos.above(3), Items.IRON_NUGGET, 41);
        if (why != null) return "read back: " + why;
        level.destroyBlock(pos, true);
        final List<ItemStack> fell = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(2)).stream().map(ItemEntity::getItem).filter(s -> s.is(Items.IRON_NUGGET)).toList();
        if (fell.size() != 1 || fell.getFirst().getCount() != 1 || LinkBoards.links(fell.getFirst()).done() != 41) return "the broken board let fall " + fell;
        CarveRows.later("link-kept", 3, () -> record(level, pos).isPresent() ? "the stint outlived its board" : null);
        return CarveRows.GOING_ON;
    }

    private static String shared(final ServerLevel level, final BlockPos pos) {
        final FakePlayer one = linker(level, pos, new ItemStack(Items.IRON_NUGGET));
        final FakePlayer two = linker(level, pos, ItemStack.EMPTY);
        use(one, pos, false);
        press(one, pos);
        link(one, pos, 30);
        press(two, pos);
        link(two, pos, 31);
        use(two, pos, true);
        String why = is(level, pos, Items.IRON_NUGGET, 30);
        if (why != null) return "with somebody else at it: " + why;
        NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedOutEvent(one));
        why = is(level, pos, Items.IRON_NUGGET, 30);
        if (why != null) return "left behind: " + why;
        press(two, pos);
        link(two, pos, 31);
        why = is(level, pos, Items.IRON_NUGGET, 31);
        if (why != null) return "the next one at it: " + why;
        // who leaves for creative can't be paid, so their visit waits, over: the next press ends it and begins its own
        two.gameMode.changeGameModeForPlayer(GameType.CREATIVE);
        NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(two));
        if (record(level, pos).filter(r -> r.holders().isEmpty()).isEmpty()) return "the visit left for creative is " + record(level, pos);
        final FakePlayer three = linker(level, pos, ItemStack.EMPTY);
        press(three, pos);
        link(three, pos, 32);
        why = is(level, pos, Items.IRON_NUGGET, 32);
        return why == null ? null : "after one who left for creative: " + why;
    }
}
