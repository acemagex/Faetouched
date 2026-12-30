package dev.acemagex.stint.test;

import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.heddle.api.Touched;
import dev.acemagex.stint.Stint;
import dev.acemagex.stint.api.StintBegunEvent;
import dev.acemagex.stint.api.StintEndReason;
import dev.acemagex.stint.api.StintStart;
import dev.acemagex.stint.api.WorkpieceResult;
import dev.acemagex.stint.pattern.PatternConfig;
import dev.acemagex.stint.pattern.Patterns;
import dev.acemagex.stint.record.Rec;
import dev.acemagex.stint.run.Engine;
import dev.acemagex.stint.step.Carving;
import dev.acemagex.stint.work.Workpiece;
import dev.acemagex.stint.work.WorkpiecesImpl;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import org.slf4j.Logger;

/**
 * Stint 0.21.0's rows for how a stint begins: its inputs come from the held stack first ({@code begin-held}); one whose first
 * step refuses holds nothing, tells nobody and leaves no record, and its numbers wait ({@code begin-refused}); a random count
 * is worked out once, and what one step drew can be what the next one needs ({@code begin-asked}); and which target file a
 * workpiece goes by hangs on its item and its pattern ({@code begin-chosen}). Internal: test only.
 */
final class BeginRows {

    private static final Logger LOG = LogUtils.getLogger();
    private static final List<String> ROWS = List.of("begin-held", "begin-refused", "begin-chosen", "begin-asked");
    private static final int SLOT = 56;
    private static final ResourceLocation REFUSED = ResourceLocation.fromNamespaceAndPath("stint", "test/begin_refused");
    private static final ResourceLocation COUNT = ResourceLocation.fromNamespaceAndPath("stint", "test/begin_count");
    private static final ResourceLocation BY_WOOD = ResourceLocation.fromNamespaceAndPath("stint", "test/begin_wood");
    private static final ResourceLocation WOOD = ResourceLocation.fromNamespaceAndPath("stint", "test/chosen_wood");
    private static final ResourceLocation WOOD_PATTERN = ResourceLocation.fromNamespaceAndPath("stint", "test/chosen_wood_pattern");
    private static final ResourceLocation PATTERN = ResourceLocation.fromNamespaceAndPath("stint_test", "row/chosen");
    private static boolean listening;
    private static int begun;
    /** Run once inside the next begin. */
    private static Runnable onBegun;

    private BeginRows() {
    }

    static boolean run(final ServerLevel level, final String row) {
        final int at = ROWS.indexOf(row);
        if (at < 0) return false;
        final BlockPos pos = CarveRows.place(level, SLOT + at);
        CarveRows.once(row, () -> level.isPositionEntityTicking(pos), () -> check(level, row, pos));
        return true;
    }

    private static String check(final ServerLevel level, final String row, final BlockPos pos) {
        listen();
        begun = 0;
        try {
            return switch (row) {
                case "begin-held" -> held(level, pos);
                case "begin-refused" -> refused(level, pos);
                case "begin-asked" -> asked(level, pos);
                default -> chosen(level, pos);
            };
        } catch (final RuntimeException ex) {
            LOG.error("Stint: row {} threw", row, ex);
            return "threw " + ex;
        } finally {
            onBegun = null;
        }
    }

    private static void listen() {
        if (listening) return;
        listening = true;
        NeoForge.EVENT_BUS.addListener(StintBegunEvent.class, e -> {
            if (!e.record().targetFile().equals(REFUSED) && !e.record().targetFile().equals(COUNT)) return;
            begun++;
            final Runnable now = onBegun;
            onBegun = null;
            if (now != null) now.run();
        });
    }

    private static Optional<Rec> rec(final ServerLevel level, final BlockPos pos) {
        return Stint.engine().file().at(level.dimension(), pos);
    }

    private static StintStart touch(final FakePlayer p, final BlockPos pos) {
        return Stint.engine().touch(p, new Touched.Block(pos, Direction.SOUTH, Vec3.atCenterOf(pos)));
    }

    // ---- the held stack ------------------------------------------------------------------------------------------------

    /** Birch lies in the first slot and spruce is held: "any planks" takes the spruce, and with the hand on something else, the birch. */
    private static String held(final ServerLevel level, final BlockPos pos) {
        final FakePlayer p = CraftRows.player(level, pos);
        try {
            String wrong = drawn(level, p, pos, 4, Items.SPRUCE_PLANKS, Items.BIRCH_PLANKS);
            if (wrong != null) return "with the spruce held, " + wrong;
            wrong = drawn(level, p, pos.east(2), 2, Items.BIRCH_PLANKS, Items.SPRUCE_PLANKS);
            return wrong == null ? null : "with the stick held, " + wrong;
        } finally {
            p.getInventory().selected = 0;
        }
    }

    private static String drawn(final ServerLevel level, final FakePlayer p, final BlockPos at, final int selected, final Item taken, final Item left) {
        level.setBlock(at, Blocks.LODESTONE.defaultBlockState(), 3);
        p.getInventory().clearContent();
        p.getInventory().setItem(0, new ItemStack(Items.BIRCH_PLANKS, 2));
        p.getInventory().setItem(1, new ItemStack(Items.OAK_PLANKS));
        p.getInventory().setItem(2, new ItemStack(Items.STICK));
        p.getInventory().setItem(4, new ItemStack(Items.SPRUCE_PLANKS, 2));
        p.getInventory().selected = selected;
        touch(p, at);
        final List<Rec.Input> in = rec(level, at).map(r -> r.inputs).orElse(List.of());
        final int n = in.stream().filter(i -> i.name().equals(Optional.of("wood")) && i.stack().is(taken)).mapToInt(i -> i.stack().getCount()).sum();
        return n == 2 && p.getInventory().countItem(left) == 2 ? null : "the input named wood was drawn as " + in;
    }

    // ---- a first step that refuses -------------------------------------------------------------------------------------

    private static String refused(final ServerLevel level, final BlockPos pos) {
        final Engine e = Stint.engine();
        level.setBlock(pos, Blocks.PURPUR_BLOCK.defaultBlockState(), 3);
        final BlockPos other = pos.east(2);
        level.setBlock(other, Blocks.LODESTONE.defaultBlockState(), 3);
        final FakePlayer one = CraftRows.player(level, pos);
        final FakePlayer two = CraftRows.second(level, pos);
        touch(one, other);
        final Rec busy = rec(level, other).orElse(null);
        if (busy == null || !e.sessions().holds(one, busy)) return "the first player holds no other target, so this shows less";
        // no stick held: refused, and nothing has begun
        StintStart s = touch(one, pos);
        if (!(s instanceof StintStart.Refused)) return "a first step that refuses was answered " + s;
        if (begun != 0) return "a refused begin was told " + begun + " time(s)";
        if (rec(level, pos).isPresent()) return "a refused begin left a record, released " + rec(level, pos).get().released;
        if (!e.sessions().holds(one, busy)) return "a refused begin ended the player's other session";
        final TargetIdentity id = TargetIdentity.of(ResourceLocation.fromNamespaceAndPath("heddle", "block"), level.dimension(), new TargetId.AtBlock(pos));
        final Double luck = e.waitingNumbers(REFUSED, id).get("luck");
        if (luck == null) return "the number drawn does not wait for the next begin";
        touch(one, pos);
        if (begun != 0 || rec(level, pos).isPresent() || !luck.equals(e.waitingNumbers(REFUSED, id).get("luck"))) return "asked again, the number is no longer " + luck + " but " + e.waitingNumbers(REFUSED, id);
        // whoever can begin does so at once, on the numbers drawn first
        supply(two);
        s = touch(two, pos);
        final Rec now = rec(level, pos).orElse(null);
        if (!(s instanceof StintStart.Begun) || begun != 1 || now == null || !e.sessions().holds(two, now)) return "a second player with all of it was answered " + s + ", told " + begun + " time(s)";
        if (!luck.equals(now.numbers.get("luck")) || now.inputs.size() != 1 || !e.waitingNumbers(REFUSED, id).isEmpty()) return "it began with " + now.numbers + " for " + luck + ", and drew " + now.inputs;
        // reset, and refused again: still released, its numbers as they were
        e.end(now, StintEndReason.RESET_BY_COMMAND, Optional.empty(), Optional.of(two));
        two.getInventory().clearContent();
        touch(two, pos);
        if (begun != 1 || rec(level, pos).filter(x -> x.released && luck.equals(x.numbers.get("luck"))).isEmpty()) return "refused on a reset target, it is no longer as the reset left it";
        // a listener of the begin takes what the step draws: nobody holds what did not begin
        supply(two);
        onBegun = () -> two.getInventory().setItem(1, ItemStack.EMPTY);
        s = touch(two, pos);
        final Rec left = rec(level, pos).orElse(null);
        if (onBegun != null || left == null || left.released) return "no begin was told, so the listener shows nothing: " + s;
        if (!(s instanceof StintStart.Refused) || !e.sessions().holders(left).isEmpty()) return "with its string gone at the last moment it was answered " + s + ", held by " + e.sessions().holders(left).size();
        if (left.steps.get(0).deadline.isPresent()) return "the time of a step nobody could begin runs on";
        // in play and held by nobody: still asked before anyone holds it
        one.getInventory().setItem(0, new ItemStack(Items.STICK));
        s = touch(one, pos);
        if (!(s instanceof StintStart.Refused) || !e.sessions().holds(one, busy)) return "taken up with no string it was answered " + s + ", and the other session " + (e.sessions().holds(one, busy) ? "stands" : "ended");
        supply(one);
        s = touch(one, pos);
        if (!(s instanceof StintStart.Resumed) || !e.sessions().holds(one, left) || left.inputs.size() != 1 || left.steps.get(0).deadline.isEmpty()) {
            return "taken up with all of it, it was answered " + s + ", its time " + left.steps.get(0).deadline;
        }
        return otherLog(level, pos.above(3), two);
    }

    /** Numbers that hang on the log wait for that log alone: another laid in its place draws its own. */
    private static String otherLog(final ServerLevel level, final BlockPos at, final FakePlayer p) {
        final Engine e = Stint.engine();
        p.getInventory().clearContent();
        String wrong = put(p, at, Items.CHERRY_LOG, Optional.empty());
        if (wrong != null) return wrong;
        touch(p, at);
        final TargetIdentity id = TargetIdentity.of(ResourceLocation.fromNamespaceAndPath("heddle", "block_blob"), level.dimension(), new TargetId.AtBlock(at));
        final Double hard = e.waitingNumbers(BY_WOOD, id).get("hard");
        if (rec(level, at).isPresent() || hard == null || hard != 7) return "a refused cherry log left " + rec(level, at) + ", and waits with " + hard;
        level.removeBlock(at, false);
        wrong = put(p, at, Items.MANGROVE_LOG, Optional.empty());
        if (wrong != null) return wrong;
        supply(p);
        touch(p, at);
        final Rec now = rec(level, at).orElse(null);
        return now != null && Double.valueOf(0).equals(now.numbers.get("hard")) ? null : "a mangrove log laid where the cherry was began on " + (now == null ? "nothing" : now.numbers);
    }

    // ---- a step asked once, and one asked after another drew ---------------------------------------------------------------

    /**
     * A first step draws 1 to 4 strings, at random, and the player has 2: each touch either begins a stint, or is refused with
     * nothing told. Worked out again at the draw, half of those begun would be refused then: 40 rounds do not all miss that.
     */
    private static String asked(final ServerLevel level, final BlockPos pos) {
        final Engine e = Stint.engine();
        final FakePlayer p = CraftRows.player(level, pos);
        level.setBlock(pos, Blocks.QUARTZ_BRICKS.defaultBlockState(), 3);
        int stints = 0;
        for (int n = 0; n < 40; n++) {
            p.getInventory().clearContent();
            p.getInventory().setItem(0, new ItemStack(Items.STRING, 2));
            final StintStart s = touch(p, pos);
            final Rec r = rec(level, pos).orElse(null);
            final boolean yes = s instanceof StintStart.Begun;
            if (yes) stints++;
            if (begun != stints) return "round " + n + ": told " + begun + " time(s) of " + stints + " begun, and answered " + s;
            if (!yes) continue;
            final int drew = r == null ? -1 : r.inputs.stream().mapToInt(i -> i.stack().getCount()).sum();
            if (drew < 1 || drew + p.getInventory().countItem(Items.STRING) != 2) return "round " + n + ": it drew " + drew + " and left " + p.getInventory().countItem(Items.STRING);
            e.end(r, StintEndReason.RESET_BY_COMMAND, Optional.empty(), Optional.of(p));
        }
        if (stints == 0 || stints == 40) return "of 40 rounds " + stints + " began, so the count is not random";
        // the work needs the oil which the optional step before it draws: one touch begins both
        final BlockPos next = pos.east(2);
        level.setBlock(next, Blocks.CHISELED_QUARTZ_BLOCK.defaultBlockState(), 3);
        p.getInventory().clearContent();
        p.getInventory().setItem(0, new ItemStack(Items.HONEY_BOTTLE));
        final StintStart s = touch(p, next);
        final Rec both = rec(level, next).orElse(null);
        if (!(s instanceof StintStart.Begun) || both == null || both.inputs.size() != 1) return "with the oil at hand it was answered " + s;
        return both.steps.stream().allMatch(x -> x.data != null || x.value != null) ? null : "the step that needs the oil did not begin with the one that drew it";
    }

    /** The stick its step needs held, and the string it draws. */
    private static void supply(final FakePlayer p) {
        p.getInventory().clearContent();
        p.getInventory().selected = 0;
        p.getInventory().setItem(0, new ItemStack(Items.STICK));
        p.getInventory().setItem(1, new ItemStack(Items.STRING));
    }

    // ---- which file a workpiece goes by ----------------------------------------------------------------------------------

    private static String chosen(final ServerLevel level, final BlockPos pos) {
        final int n = Workpiece.RESOLUTION;
        try {
            // a pattern file is always two blocks tall, whatever piece it is for
            Patterns.save(PatternConfig.path(), PATTERN, Carving.guide(n, n, 2 * n, n, List.of(new int[] {7, 1, 7, 9, 13, 9}), new IntArrayList()), Map.of(), true);
        } catch (final Patterns.Refused ex) {
            return "the pattern was not saved: " + ex.getMessage();
        }
        final FakePlayer p = CraftRows.player(level, pos);
        final String plain = file(level, p, pos, Items.BIRCH_LOG, Optional.empty());
        if (plain.equals(WOOD.toString()) || plain.equals(WOOD_PATTERN.toString()) || plain.equals("none")) return "a birch log goes by " + plain;
        String got = file(level, p, pos.east(2), Items.JUNGLE_LOG, Optional.empty());
        if (!got.equals(WOOD.toString())) return "a jungle log goes by " + got + ", not " + WOOD;
        got = file(level, p, pos.west(2), Items.JUNGLE_LOG, Optional.of(PATTERN));
        if (!got.equals(WOOD_PATTERN.toString())) return "a jungle log to be carved into the pattern goes by " + got + ", not " + WOOD_PATTERN;
        got = file(level, p, pos.north(2), Items.BIRCH_LOG, Optional.of(PATTERN));
        if (!got.equals(plain)) return "a birch log to be carved into the pattern goes by " + got + ", not " + plain;
        // named outright, a file takes no other piece either
        final BlockPos named = pos.above(3);
        final String wrong = put(p, named, Items.BIRCH_LOG, Optional.empty());
        if (wrong != null) return wrong;
        final StintStart s = Stint.engine().begin(p, WOOD, new Touched.Block(named, Direction.SOUTH, Vec3.atCenterOf(named)));
        return s instanceof StintStart.NotThis && rec(level, named).isEmpty() ? null : "begun outright on a birch log it was answered " + s;
    }

    private static String put(final FakePlayer p, final BlockPos at, final Item log, final Optional<ResourceLocation> pattern) {
        final WorkpieceResult put = WorkpiecesImpl.INSTANCE.placeFrom(p, at, Direction.UP, new ItemStack(log), false, pattern);
        return put == WorkpieceResult.DONE ? null : "a piece did not place: " + put;
    }

    /** The target file a touch of a piece placed so begins under, or "none". */
    private static String file(final ServerLevel level, final FakePlayer p, final BlockPos at, final Item log, final Optional<ResourceLocation> pattern) {
        final String wrong = put(p, at, log, pattern);
        if (wrong != null) return wrong;
        touch(p, at);
        return rec(level, at).map(r -> r.file.toString()).orElse("none");
    }
}
