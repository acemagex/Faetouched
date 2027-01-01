package dev.acemagex.stint.test;

import com.mojang.authlib.GameProfile;
import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.PickButton;
import dev.acemagex.heddle.api.PickEvent;
import dev.acemagex.heddle.api.PickPhase;
import dev.acemagex.heddle.api.PickReport;
import dev.acemagex.heddle.api.PickSample;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.stint.Stint;
import dev.acemagex.stint.api.RecordView;
import dev.acemagex.stint.api.TraceSurface;
import dev.acemagex.stint.step.SurfaceGrid;
import dev.acemagex.stint.step.TracePicks;
import dev.acemagex.stint.table.Finished;
import dev.acemagex.stint.table.Front;
import dev.acemagex.stint.table.TablePicks;
import dev.acemagex.stint.table.TracingTableEntity;
import dev.acemagex.stint.table.TracingTables;
import dev.acemagex.stint.table.Way;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Stint 0.31.0's rows for the tracing table: {@code table-sides} traces a piece on five of its sides and is refused on the sixth,
 * {@code table-kept} turns away from, lifts, saves and breaks a table under a line half traced, {@code table-shared} has one player at it
 * and another beside. The test piece is a bone; each side done gives one more. Clicks and strokes go in where Heddle hands Stint a
 * player's. Run and logged as {@link CarveRows}' are. Internal: test only.
 */
final class TableRows {

    private static final List<String> ROWS = List.of("table-sides", "table-kept", "table-shared");
    private static final ResourceLocation TARGET = Stint.id("test/table");
    private static int players;
    private static int strokes;

    private TableRows() {
    }

    static boolean run(final ServerLevel level, final String row) {
        final int at = ROWS.indexOf(row);
        if (at < 0) return false;
        final BlockPos pos = CarveRows.place(level, 94 + at);
        level.setBlock(pos, TracingTables.BLOCK.get().defaultBlockState(), 3);
        final String why = switch (row) {
            case "table-sides" -> sides(level, pos);
            case "table-kept" -> kept(level, pos);
            default -> shared(level, pos);
        };
        if (why == null) CarveRows.ok(row);
        else CarveRows.fail(row, why);
        return true;
    }

    /** Somebody at a side of the table. */
    private static FakePlayer tracer(final ServerLevel level, final BlockPos pos, final Direction side, final ItemStack held) {
        players++;
        final FakePlayer p = FakePlayerFactory.get(level, new GameProfile(new UUID(0x5717a7e500004000L, 0x8000000000007000L + players), "stint_trace_" + players));
        final Vec3 at = Vec3.atBottomCenterOf(pos).add(side.getStepX() * 1.5, 0, side.getStepZ() * 1.5);
        p.moveTo(at.x, at.y, at.z, side.getOpposite().toYRot(), 20F);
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

    private static PickSample on(final BlockPos pos, final int part) {
        return new PickSample(Optional.of(new Anchor.Face(pos, Direction.UP, 0.5F, 0.5F)), Direction.UP, part, 0);
    }

    /** A click on the piece or on an arrow. */
    private static void click(final FakePlayer p, final BlockPos pos, final String what) {
        final TargetIdentity on = TargetIdentity.of(TablePicks.SCENE, p.level().dimension(), new TargetId.AtBlock(pos));
        new TablePicks().picked(new PickEvent(p, new PickReport(TablePicks.SCENE, on, what, PickButton.USE, PickPhase.CLICK, ++strokes, List.of(on(pos, 0)))));
    }

    private static Optional<RecordView> record(final ServerLevel level, final BlockPos pos) {
        return Stint.engine().at(level.dimension(), pos);
    }

    private static TracingTableEntity at(final ServerLevel level, final BlockPos pos) {
        return (TracingTableEntity) level.getBlockEntity(pos);
    }

    private static void roll(final FakePlayer p, final BlockPos pos, final Way way) {
        click(p, pos, way.from(TracingTables.from(p, pos)).getSerializedName());
    }

    /** One stroke along the test line of the side that is up, from a share of it to another, through the cells a client's ray would hit, in reports as large as a client's. */
    private static void trace(final FakePlayer p, final BlockPos pos, final double from, final double to) {
        final Front front = at(p.serverLevel(), pos).front().orElse(null);
        final RecordView r = record(p.serverLevel(), pos).orElse(null);
        if (front == null || r == null) return;
        final TraceSurface s = front.surface();
        strokes++;
        for (int i = 0; i <= 30; i++) {
            final double d = -0.08 + 0.16 * (from + (to - from) * i / 30);
            stroke(p, r, i == 0 ? PickPhase.PRESS : PickPhase.SAMPLES, on(pos, cell(s, front.at(d, d))));
            // a line that is done has taken its record with it
            if (record(p.serverLevel(), pos).isEmpty()) return;
        }
        stroke(p, r, PickPhase.RELEASE, on(pos, 0));
    }

    private static void stroke(final FakePlayer p, final RecordView r, final PickPhase phase, final PickSample at) {
        new TracePicks().picked(new PickEvent(p, new PickReport(TracePicks.SCENE, r.identity(), SurfaceGrid.KEY, PickButton.USE, phase, strokes, List.of(at))));
    }

    private static int cell(final TraceSurface s, final Vec3 at) {
        int best = 0;
        double least = Double.MAX_VALUE;
        for (int i = 0; ; i++) {
            final Optional<Vec3> c = SurfaceGrid.at(s, i);
            if (c.isEmpty()) return best;
            final double d = c.get().distanceToSqr(at);
            if (d < least) {
                best = i;
                least = d;
            }
        }
    }

    private static List<Integer> done(final TracingTableEntity t) {
        return t.finished().stream().map(Finished::side).toList();
    }

    private static int bones(final FakePlayer p) {
        return p.getInventory().countItem(Items.BONE);
    }

    private static String sides(final ServerLevel level, final BlockPos pos) {
        final FakePlayer p = tracer(level, pos, Direction.NORTH, new ItemStack(Items.STICK));
        use(p, pos, false);
        final TracingTableEntity t = at(level, pos);
        if (!t.held().isEmpty()) return "a stick was set on";
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BONE, 2));
        use(p, pos, false);
        if (!t.held().is(Items.BONE) || t.held().getCount() != 1 || bones(p) != 1) return "set on: " + t.held() + ", left in the hand: " + p.getMainHandItem();
        if (record(level, pos).isEmpty()) return "setting it on did not light its first side up";
        final List<Way> ways = List.of(Way.UP, Way.UP, Way.UP, Way.UP, Way.LEFT);
        final List<Integer> want = List.of(1, 2, 3, 4, 1, 5);
        for (int i = 0; i < want.size(); i++) {
            if (t.side() != want.get(i)) return "turn " + i + " brought side " + t.side() + " up, not " + want.get(i);
            // the fifth is the first side come round again
            if (i != 4) {
                trace(p, pos, 0, 1);
                if (record(level, pos).isPresent()) return "side " + t.side() + " was followed from end to end, and its stint goes on: " + record(level, pos).get().steps();
                if (!done(t).contains(t.side()) || t.held().getCount() != 1) return "side " + t.side() + " is not done: " + done(t) + ", on the table " + t.held();
            }
            if (i < ways.size()) {
                roll(p, pos, ways.get(i));
                click(p, pos, TablePicks.PIECE);
            }
        }
        if (bones(p) != 6) return "five sides done gave " + (bones(p) - 1) + " bones";
        roll(p, pos, Way.LEFT);
        roll(p, pos, Way.LEFT);
        click(p, pos, TablePicks.PIECE);
        if (t.side() != 6) return "its foot is side " + t.side();
        return record(level, pos).isPresent() ? "the side its sequence refuses lit up" : null;
    }

    private static String kept(final ServerLevel level, final BlockPos pos) {
        final FakePlayer p = tracer(level, pos, Direction.EAST, new ItemStack(Items.BONE));
        final TracingTableEntity t = at(level, pos);
        use(p, pos, false);
        if (level.getCapability(Capabilities.ItemHandler.BLOCK, pos, Direction.DOWN) != null) return "a hopper reaches what lies here";
        trace(p, pos, 0, 0.55);
        roll(p, pos, Way.UP);
        if (record(level, pos).isPresent()) return "the stint outlived the turn";
        roll(p, pos, Way.DOWN);
        p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TORCH));
        use(p, pos, true);
        final ItemStack lifted = p.getMainHandItem();
        if (!t.held().isEmpty() || !lifted.is(Items.BONE) || !half(lifted, 1)) return "lifted " + lifted + " with " + lifted.getComponentsPatch();
        use(p, pos, false);
        trace(p, pos, 0.5, 1);
        if (record(level, pos).isPresent() || !done(t).equals(List.of(1))) return "set on again, its other half did not finish the line: " + done(t);
        if (half(t.held(), 1)) return "the line that is done is still half traced";
        roll(p, pos, Way.UP);
        click(p, pos, TablePicks.PIECE);
        trace(p, pos, 0, 0.5);
        roll(p, pos, Way.UP);
        // what the world keeps of it, read by a table that knows nothing
        final CompoundTag saved = t.saveWithFullMetadata(level.registryAccess());
        final TracingTableEntity read = new TracingTableEntity(pos, level.getBlockState(pos));
        read.loadWithComponents(saved, level.registryAccess());
        if (read.side() != 3 || !read.lie().equals(t.lie()) || !done(read).equals(List.of(1)) || !half(read.held(), 2)) {
            return "read back: side " + read.side() + ", lying " + read.lie() + ", done " + done(read) + ", " + read.held().getComponentsPatch();
        }
        level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(4)).forEach(ItemEntity::discard);
        // broken with a side in work: what is traced of it is on what falls
        click(p, pos, TablePicks.PIECE);
        trace(p, pos, 0, 0.5);
        level.destroyBlock(pos, true);
        final List<ItemStack> fell = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(2)).stream().map(ItemEntity::getItem).filter(s -> s.is(Items.BONE)).toList();
        if (fell.size() != 1 || fell.getFirst().getCount() != 1 || !half(fell.getFirst(), 2) || !half(fell.getFirst(), 3)) return "the broken table let fall " + fell;
        // what a tick ends with: a broken block's record is looked at only then
        Stint.engine().recheckAll();
        return record(level, pos).isPresent() ? "the stint outlived its table" : null;
    }

    private static boolean half(final ItemStack stack, final int side) {
        return TracingTables.halfTraced(stack).of(side, TARGET, "trace").isPresent();
    }

    private static String shared(final ServerLevel level, final BlockPos pos) {
        final FakePlayer one = tracer(level, pos, Direction.NORTH, new ItemStack(Items.BONE));
        final FakePlayer two = tracer(level, pos, Direction.SOUTH, ItemStack.EMPTY);
        final TracingTableEntity t = at(level, pos);
        use(one, pos, false);
        trace(one, pos, 0, 0.5);
        roll(two, pos, Way.UP);
        click(two, pos, TablePicks.PIECE);
        use(two, pos, true);
        if (t.held().isEmpty() || t.side() != 1) return "with somebody at it another lifted or turned it: " + t.held() + ", side " + t.side();
        if (record(level, pos).filter(r -> r.holders().contains(one.getUUID())).isEmpty()) return "the one at it lost it to another";
        NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerLoggedOutEvent(one));
        // a click names its table, and says where the ray met it: a made-up one may name a table far away
        final FakePlayer far = tracer(level, pos, Direction.EAST, ItemStack.EMPTY);
        far.moveTo(far.getX() + 12, far.getY(), far.getZ());
        far.setShiftKeyDown(true);
        click(far, pos, TablePicks.PIECE);
        far.setShiftKeyDown(false);
        roll(far, pos, Way.UP);
        if (t.held().isEmpty() || t.side() != 1) return "from twelve blocks away it was lifted or turned: " + t.held() + ", side " + t.side();
        click(two, pos, TablePicks.PIECE);
        trace(two, pos, 0.45, 1);
        return done(t).equals(List.of(1)) ? null : "the next one, from behind, went on with the line and did " + done(t);
    }
}
