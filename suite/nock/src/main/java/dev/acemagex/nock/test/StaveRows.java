package dev.acemagex.nock.test;

import dev.acemagex.heddle.api.Touched;
import dev.acemagex.heddle.api.UnusedUseEvent;
import dev.acemagex.nock.Nock;
import dev.acemagex.nock.item.NockItems;
import dev.acemagex.nock.rules.Bow;
import dev.acemagex.stint.api.ActResult;
import dev.acemagex.stint.api.RecordView;
import dev.acemagex.stint.api.StintApi;
import dev.acemagex.stint.api.StintStart;
import dev.acemagex.stint.api.WorkpieceResult;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;

/** The rows of the stave: that it stands and is carved by its own sequence, and what comes of it. The carving itself is Stint's and has Stint's rows. Test only. */
final class StaveRows {

    /** Its yield is the shipped sequence's own, after one click in place of the carving (data/stint/stint/, read under Heddle's test switch only). */
    private static final ResourceLocation ONE_CLICK = ResourceLocation.fromNamespaceAndPath("stint", "test/nock_stave");

    /** The same, and its yield evens the limbs of whatever it is asked about, if that is a stave. */
    private static final ResourceLocation ONE_CLICK_EVENED = ResourceLocation.fromNamespaceAndPath("stint", "test/nock_clear_stave");

    private StaveRows() {
    }

    static void addTo(final Map<String, Consumer<Scene>> rows) {
        rows.put("stave-stands", StaveRows::stands);
        rows.put("stave-tells", StaveRows::tells);
        rows.put("staves-apart", StaveRows::apart);
        rows.put("roughs-out", StaveRows::roughsOut);
        rows.put("clear-stave", StaveRows::evened);
    }

    private static ItemStack stave() {
        final ItemStack out = new ItemStack(NockItems.BOW_STAVE.get());
        out.set(DataComponents.CUSTOM_NAME, Component.literal("Old Yew"));
        out.set(DataComponents.LORE, new ItemLore(List.of(Component.literal("Cut at the ford"))));
        return out;
    }

    private static ItemStack knife() {
        return new ItemStack(NockItems.DRAWKNIFE.get());
    }

    private static void clear(final Scene s, final BlockPos foot) {
        s.level.setBlock(foot.above(), Blocks.AIR.defaultBlockState(), 3);
        s.level.setBlock(foot, Blocks.AIR.defaultBlockState(), 3);
    }

    /** The use key on the floor under it, as the game's own handler takes it. */
    private static void place(final Scene s, final FakePlayer p, final BlockPos foot, final ItemStack stave) {
        p.setItemInHand(InteractionHand.MAIN_HAND, stave);
        final BlockPos floor = foot.below();
        p.gameMode.useItemOn(p, s.level, stave, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(floor).add(0, 0.5, 0), Direction.UP, floor, false));
    }

    /** The use key on a piece, as Heddle tells of a click that nothing else took. */
    private static void click(final FakePlayer p, final BlockPos pos, final ItemStack hand) {
        p.setItemInHand(InteractionHand.MAIN_HAND, hand);
        NeoForge.EVENT_BUS.post(new UnusedUseEvent(p, new BlockHitResult(Vec3.atCenterOf(pos).add(0, 0, 0.5), Direction.SOUTH, pos, false), false, Map.of()));
    }

    /** Sneaking with an empty hand; what then is in it. */
    private static ItemStack take(final Scene s, final FakePlayer p, final BlockPos pos) {
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        final WorkpieceResult taken = StintApi.workpieces().take(p, pos);
        s.check(taken == WorkpieceResult.DONE && !piece(s, pos), "it can be taken along: " + taken);
        return p.getMainHandItem();
    }

    private static Optional<RecordView> record(final Scene s, final BlockPos pos) {
        return StintApi.records(s.level.getServer()).at(s.level.dimension(), pos);
    }

    /** Whether a bow is being carved out of the piece here. */
    private static boolean carved(final Scene s, final BlockPos pos) {
        return record(s, pos).flatMap(RecordView::sequence).filter(Nock.id("rough_bow")::equals).isPresent();
    }

    private static boolean piece(final Scene s, final BlockPos pos) {
        return StintApi.workpieces().is(s.level.getBlockState(pos));
    }

    private static void stands(final Scene s) {
        clear(s, s.at);
        final FakePlayer p = s.bowyer("nock-stave");
        s.level.setBlock(s.at.above(), Blocks.STONE.defaultBlockState(), 3);
        place(s, p, s.at, stave());
        s.check(!piece(s, s.at) && p.getMainHandItem().getCount() == 1, "under one free block it is not set up");
        clear(s, s.at);
        place(s, p, s.at, stave());
        s.check(piece(s, s.at) && piece(s, s.at.above()) && p.getMainHandItem().isEmpty(), "it stands two blocks high, and is out of the hand: " + p.getMainHandItem());
        for (final BlockPos pos : List.of(s.at, s.at.above())) {
            click(p, pos, ItemStack.EMPTY);
            s.check(record(s, pos).isEmpty(), "an empty hand begins nothing: " + record(s, pos));
        }
        final WorldBorder border = s.level.getWorldBorder();
        final WorldBorder.Settings was = border.createSettings();
        border.setCenter(s.at.getX() + 1000, s.at.getZ());
        border.setSize(16);
        click(p, s.at, knife());
        border.applySettings(was);
        s.check(record(s, s.at).isEmpty(), "where nobody may touch anything, here past the world's border, a knife begins nothing either: " + record(s, s.at));
        final ItemStack whole = take(s, p, s.at.above());
        s.check(ItemStack.isSameItemSameComponents(whole, stave()), "nobody worked it, so it is the stave it was: " + whole + " " + whole.getComponentsPatch());
        place(s, p, s.at, whole);
        click(p, s.at.above(), knife());
        s.check(carved(s, s.at) && carved(s, s.at.above()), "a knife begins the carving of a bow: " + record(s, s.at));
        // it stands open: an act that is no carving is refused for what it is
        final ActResult act = StintApi.stints().act(p, record(s, s.at).get().identity(), "carve", new Object());
        s.check(act instanceof ActResult.Refused no && no.reason().getContents() instanceof TranslatableContents t && t.getKey().equals("stint.act.wrong_type"), "and waits for the first stroke: " + act);
        final ItemStack begun = take(s, p, s.at).copy();
        s.check(!begun.isEmpty() && !begun.is(NockItems.BOW_STAVE) && !begun.is(NockItems.ROUGH_BOW), "begun it is no stave any more and no bow yet: " + begun);
        s.check(StintApi.workpieces().placeFrom(p, s.at, Direction.UP, begun, true, Optional.empty()) == WorkpieceResult.DONE, "it can be set down again");
        s.check(StintApi.workpieces().placedFrom(s.level, s.at).filter(i -> ItemStack.isSameItemSameComponents(i, stave())).isPresent(), "with its stave in it: " + StintApi.workpieces().placedFrom(s.level, s.at));
        click(p, s.at, knife());
        s.check(carved(s, s.at), "and its carving goes on: " + record(s, s.at));
        take(s, p, s.at);
        // a workpiece of another mod's
        s.check(StintApi.workpieces().placeFrom(p, s.at, Direction.UP, new ItemStack(Items.OAK_LOG), true, Optional.empty()) == WorkpieceResult.DONE, "another thing can be a workpiece too");
        click(p, s.at, knife());
        s.check(!carved(s, s.at), "and is carved to no bow: " + record(s, s.at));
        clear(s, s.at);
        s.ok("");
    }

    private static void tells(final Scene s) {
        clear(s, s.at);
        final List<String> told = new ArrayList<>();
        final FakePlayer p = s.listener("nock-tells", told);
        place(s, p, s.at, stave());
        click(p, s.at, ItemStack.EMPTY);
        s.check(told.equals(List.of("nock.stave.knife")), "without a knife they are told to take one: " + told);
        told.clear();
        click(p, s.at, knife());
        s.check(carved(s, s.at) && told.equals(List.of("nock.stave.carve")), "with one, how it carves and what the wheel does: " + told);
        told.clear();
        click(p, s.at, knife());
        s.check(told.isEmpty(), "and not at every click after that: " + told);
        final ItemStack begun = take(s, p, s.at).copy();
        s.check(StintApi.workpieces().placeFrom(p, s.at, Direction.UP, begun, true, Optional.empty()) == WorkpieceResult.DONE, "it can be set down again");
        told.clear();
        click(p, s.at, knife());
        s.check(carved(s, s.at) && told.equals(List.of("nock.stave.carve")), "whoever sets a stave half carved down again is told too: " + told);
        // a player works one stave at a time, so the second takes them off the first, which stays as it is
        final BlockPos beside = s.at.east();
        place(s, p, beside, stave());
        click(p, beside, knife());
        s.check(carved(s, beside) && record(s, s.at).get().holders().isEmpty(), "they have gone over to another stave: " + record(s, s.at));
        told.clear();
        click(p, s.at, knife());
        s.check(told.equals(List.of("nock.stave.carve")) && record(s, s.at).get().holders().contains(p.getUUID()), "and whoever comes back to one that still stands is told too: " + told);
        take(s, p, beside);
        take(s, p, s.at);
        s.ok("");
    }

    private static void apart(final Scene s) {
        clear(s, s.at);
        final BlockPos beside = s.at.east();
        final FakePlayer one = s.bowyer("nock-apart-one");
        final FakePlayer two = s.bowyer("nock-apart-two");
        place(s, one, s.at, stave());
        place(s, two, beside, stave());
        s.check(piece(s, s.at) && piece(s, beside), "two staves stand side by side");
        click(one, s.at, knife());
        s.check(carved(s, s.at) && record(s, beside).isEmpty(), "one of them is begun alone: " + record(s, s.at) + ", " + record(s, beside));
        click(two, beside.above(), knife());
        s.check(carved(s, beside), "and the other by somebody else: " + record(s, beside));
        s.check(!record(s, s.at).get().identity().equals(record(s, beside).get().identity()), "each on its own");
        take(s, one, s.at);
        s.check(piece(s, beside) && piece(s, beside.above()) && carved(s, beside), "and stays when the first is taken away: " + record(s, beside));
        take(s, two, beside);
        s.ok("");
    }

    private static void roughsOut(final Scene s) {
        clear(s, s.at);
        final FakePlayer p = s.bowyer("nock-roughs-out");
        place(s, p, s.at, stave());
        s.check(piece(s, s.at), "the stave stands");
        final StintStart start = StintApi.stints().begin(p, ONE_CLICK, new Touched.Block(s.at, Direction.SOUTH, Vec3.atCenterOf(s.at).add(0, 0, 0.5)));
        s.later(2, () -> {
            final ItemStack made = p.getInventory().items.stream().filter(i -> i.is(NockItems.ROUGH_BOW)).findFirst().orElse(ItemStack.EMPTY);
            s.check(made.getCount() == 1, "a rough bow comes of it: " + start + ", " + p.getInventory().items.subList(0, 4));
            s.check(made.getComponentsPatch().equals(stave().getComponentsPatch()), "with the stave's name and all else that was put on it: " + made.getComponentsPatch());
            s.check(p.getInventory().items.stream().noneMatch(i -> i.is(NockItems.BOW_STAVE)) && s.dropped(NockItems.BOW_STAVE.get()) == 0 && s.dropped(NockItems.ROUGH_BOW.get()) == 0, "and the stave is used up");
            s.check(!piece(s, s.at) && !piece(s, s.at.above()) && record(s, s.at).isEmpty(), "nothing of it stands: " + s.level.getBlockState(s.at));
            s.ok("");
        });
    }

    /** A yield that asks about the stave: the limbs are made at once, as even as it says. */
    private static void evened(final Scene s) {
        clear(s, s.at);
        final FakePlayer p = s.bowyer("nock-clear-stave");
        place(s, p, s.at, stave());
        final StintStart start = StintApi.stints().begin(p, ONE_CLICK_EVENED, new Touched.Block(s.at, Direction.SOUTH, Vec3.atCenterOf(s.at).add(0, 0, 0.5)));
        s.later(2, () -> {
            final ItemStack made = p.getInventory().items.stream().filter(i -> i.is(NockItems.ROUGH_BOW)).findFirst().orElse(ItemStack.EMPTY);
            final Bow bow = made.get(NockItems.BOW.get());
            s.check(bow != null && bow.limbs().unevenness() < 1e-9 && bow.strokes() == 0, "the limbs are as even as the yield says: " + start + ", " + made + " " + made.getComponentsPatch());
            s.check(made.getHoverName().equals(stave().getHoverName()), "and it has the stave's name: " + made.getHoverName());
            s.ok("");
        });
    }
}
