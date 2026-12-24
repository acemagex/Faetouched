package dev.acemagex.nock.test;

import dev.acemagex.heddle.api.Touched;
import dev.acemagex.nock.Nock;
import dev.acemagex.nock.item.NockItems;
import dev.acemagex.stint.api.RecordView;
import dev.acemagex.stint.api.StintApi;
import dev.acemagex.stint.api.StintStart;
import dev.acemagex.stint.api.WorkpieceResult;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;

/** The rows of the stave: that it stands and is carved by its own sequence, and what comes of it. The carving itself is Stint's and has Stint's rows. Test only. */
final class StaveRows {

    /** Its yield is the shipped sequence's own, after one click in place of the carving (data/stint/stint/, read under Heddle's test switch only). */
    private static final ResourceLocation ONE_CLICK = ResourceLocation.fromNamespaceAndPath("stint", "test/nock_stave");

    private StaveRows() {
    }

    static void addTo(final Map<String, Consumer<Scene>> rows) {
        rows.put("stave-stands", StaveRows::stands);
        rows.put("roughs-out", StaveRows::roughsOut);
    }

    private static ItemStack stave() {
        final ItemStack out = new ItemStack(NockItems.BOW_STAVE.get());
        out.set(DataComponents.CUSTOM_NAME, Component.literal("Old Yew"));
        return out;
    }

    private static void clear(final Scene s) {
        s.level.setBlock(s.at.above(), Blocks.AIR.defaultBlockState(), 3);
        s.level.setBlock(s.at, Blocks.AIR.defaultBlockState(), 3);
    }

    /** The use key on the floor under it, as the game's own handler takes it. */
    private static void place(final Scene s, final FakePlayer p, final ItemStack stave) {
        p.setItemInHand(InteractionHand.MAIN_HAND, stave);
        final BlockPos floor = s.at.below();
        p.gameMode.useItemOn(p, s.level, stave, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(floor).add(0, 0.5, 0), Direction.UP, floor, false));
    }

    private static Touched touched(final Scene s) {
        return new Touched.Block(s.at, Direction.SOUTH, Vec3.atCenterOf(s.at).add(0, 0, 0.5));
    }

    private static Optional<ResourceLocation> worked(final Scene s) {
        return StintApi.records(s.level.getServer()).at(s.level.dimension(), s.at).flatMap(RecordView::sequence);
    }

    private static boolean piece(final Scene s, final BlockPos pos) {
        return StintApi.workpieces().is(s.level.getBlockState(pos));
    }

    private static void stands(final Scene s) {
        clear(s);
        final FakePlayer p = s.bowyer("nock-stave");
        s.level.setBlock(s.at.above(), Blocks.STONE.defaultBlockState(), 3);
        place(s, p, stave());
        s.check(!piece(s, s.at) && p.getMainHandItem().getCount() == 1, "under one free block it is not set up");
        clear(s);
        place(s, p, stave());
        s.check(piece(s, s.at) && piece(s, s.at.above()) && p.getMainHandItem().isEmpty(), "it stands two blocks high, and is out of the hand: " + p.getMainHandItem());
        final StintStart bare = StintApi.stints().touch(p, touched(s));
        s.check(!(bare instanceof StintStart.Begun), "an empty hand begins nothing: " + bare);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(NockItems.DRAWKNIFE.get()));
        final StintStart knife = StintApi.stints().touch(p, touched(s));
        s.check(knife instanceof StintStart.Begun && worked(s).filter(Nock.id("rough_bow")::equals).isPresent(), "a knife begins the carving of a bow: " + knife + ", " + worked(s));
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        s.check(StintApi.workpieces().take(p, s.at) == WorkpieceResult.DONE && !piece(s, s.at), "it can be taken along, begun as it is");
        s.check(!p.getMainHandItem().isEmpty() && !p.getMainHandItem().is(NockItems.ROUGH_BOW), "and is no bow yet: " + p.getMainHandItem());
        // a workpiece of another mod's
        final ItemStack log = new ItemStack(Items.OAK_LOG);
        s.check(StintApi.workpieces().placeFrom(p, s.at, Direction.UP, log, true, Optional.empty()) == WorkpieceResult.DONE, "another thing can be a workpiece too");
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(NockItems.DRAWKNIFE.get()));
        StintApi.stints().touch(p, touched(s));
        s.check(worked(s).filter(Nock.id("rough_bow")::equals).isEmpty(), "and is carved to no bow: " + worked(s));
        clear(s);
        s.ok("");
    }

    private static void roughsOut(final Scene s) {
        clear(s);
        final FakePlayer p = s.bowyer("nock-roughs-out");
        place(s, p, stave());
        s.check(piece(s, s.at), "the stave stands");
        final StintStart start = StintApi.stints().begin(p, ONE_CLICK, touched(s));
        s.later(2, () -> {
            final ItemStack made = p.getInventory().items.stream().filter(i -> i.is(NockItems.ROUGH_BOW)).findFirst().orElse(ItemStack.EMPTY);
            s.check(made.getCount() == 1, "a rough bow comes of it: " + start + ", " + p.getInventory().items.subList(0, 4));
            s.check(made.getHoverName().getString().equals("Old Yew"), "with the stave's name: " + made.getHoverName().getString());
            s.check(p.getInventory().items.stream().noneMatch(i -> i.is(NockItems.BOW_STAVE)) && s.dropped(NockItems.BOW_STAVE.get()) == 0 && s.dropped(NockItems.ROUGH_BOW.get()) == 0, "and the stave is used up");
            s.check(!piece(s, s.at) && !piece(s, s.at.above()) && worked(s).isEmpty(), "nothing of it stands: " + s.level.getBlockState(s.at));
            s.ok("");
        });
    }
}
