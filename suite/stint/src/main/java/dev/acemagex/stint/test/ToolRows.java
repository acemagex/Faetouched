package dev.acemagex.stint.test;

import dev.acemagex.heddle.api.CellChip;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.stint.Stint;
import dev.acemagex.stint.api.ActResult;
import dev.acemagex.stint.api.RecordView;
import dev.acemagex.stint.api.WorkpieceResult;
import dev.acemagex.stint.data.HandRule;
import dev.acemagex.stint.record.Rec;
import dev.acemagex.stint.run.Engine;
import dev.acemagex.stint.step.Carving;
import dev.acemagex.stint.work.Workpiece;
import dev.acemagex.stint.work.WorkpiecesImpl;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.util.FakePlayer;

/**
 * A carving whose needs name a tool, here the shears of {@code test/tool.json} (0.24.0, {@code carve-tool}). A chip cut with
 * anything else in hand takes no cell, not even one of the guide, counts for nothing and says what is needed; the tool back in
 * hand, the next one cuts; one that arrives just after the tool was put away was cut with it and counts. And a client reads
 * the same of the tool as the server, before the work has begun and after. Internal: test only.
 */
final class ToolRows {

    private static final int SLOT = 65;
    /** The reason in {@code test/tool.json}: plain text, which its key is too. */
    private static final String SAYS = "the test asks for shears";

    private ToolRows() {
    }

    static boolean run(final ServerLevel level, final String row) {
        if (!row.equals("carve-tool")) return false;
        final BlockPos pos = CarveRows.place(level, SLOT);
        final String why = work(level, row, pos);
        if (why != null) CarveRows.fail(row, why);
        return true;
    }

    private static void hold(final FakePlayer p, final net.minecraft.world.item.Item item) {
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
    }

    /** What a client says of a stack when it was sent this: nothing, or why the stack will not do. */
    private static String read(final ServerLevel level, final CompoundTag sent, final net.minecraft.world.item.Item held) {
        final List<String> rules = HandRule.get(sent);
        if (rules.size() != 1) return "it was sent " + rules;
        return HandRule.read(rules, HeddleApi.rules(level.registryAccess())).lacks(RuleContext.of(level).item(new ItemStack(held)).build()).map(Component::getString).orElse("nothing");
    }

    private static String told(final ServerLevel level, final CompoundTag sent, final String when) {
        final String stick = read(level, sent, Items.STICK);
        final String shears = read(level, sent, Items.SHEARS);
        return stick.equals(SAYS) && shears.equals("nothing") ? null : when + " a client says of a stick: " + stick + ", and of shears: " + shears;
    }

    private static String work(final ServerLevel level, final String row, final BlockPos pos) {
        final Engine e = Stint.engine();
        final FakePlayer p = CraftRows.player(level, pos);
        p.getInventory().selected = 0;
        final WorkpieceResult placed = WorkpiecesImpl.INSTANCE.placeFrom(p, pos, Direction.UP, new ItemStack(Items.ACACIA_LOG), false, Optional.empty());
        if (placed != WorkpieceResult.DONE) return "the piece did not place: " + placed;
        final Workpiece.Entity piece = Workpiece.at(level, pos).orElseThrow();
        String wrong = told(level, piece.getUpdateTag(level.registryAccess()), "before the work has begun");
        if (wrong != null) return wrong;
        hold(p, Items.SHEARS);
        final RecordView r = CarveRows.mark(e, p, pos, Direction.SOUTH).orElse(null);
        if (r == null) return "with the shears in hand no carving began: " + CarveRows.lastStart;
        wrong = told(level, shown(e, r), "at the work");
        if (wrong != null) return wrong;

        // into the guide, which reaches the south face here: a cut would fail the stint
        hold(p, Items.STICK);
        wrong = refused(e, r, piece, chip(p, r, pos, piece, 8, 8, 15, 100));
        if (wrong != null) return wrong;
        hold(p, Items.SHEARS);
        final int whole = piece.grid().solidCount();
        final ActResult cut = chip(p, r, pos, piece, 2, 8, 15, 150);
        if (!(cut instanceof ActResult.Taken) || piece.grid().solidCount() >= whole) return "with the shears back in hand a chip took nothing: " + cut;
        // a tick with the shears in hand, so that they were seen there
        CarveRows.later(row, 2, () -> {
            hold(p, Items.STICK);
            final int before = piece.grid().solidCount();
            final ActResult late = chip(p, r, pos, piece, 2, 4, 15, 300);
            if (!(late instanceof ActResult.Taken) || piece.grid().solidCount() >= before) return "a chip that arrives just after the shears were put away took nothing: " + late;
            CarveRows.later(row, 20, () -> refused(e, r, piece, chip(p, r, pos, piece, 13, 8, 15, 1300)));
            return CarveRows.GOING_ON;
        });
        return null;
    }

    private static CompoundTag shown(final Engine e, final RecordView r) {
        final Rec rec = e.recordByKey(r.identity().asKey()).orElseThrow();
        return e.shown(rec, 0).orElse(new CompoundTag());
    }

    private static ActResult chip(final FakePlayer p, final RecordView r, final BlockPos pos, final Workpiece.Entity piece, final int x, final int y, final int z, final int millis) {
        final CellChip c = new CellChip(piece.grid().index(x, y, z), Direction.SOUTH, Carving.tag(3, 0.5, 0.5));
        chipsBefore = shown(Stint.engine(), r).getInt("chips");
        solidBefore = piece.grid().solidCount();
        return Stint.CARVE_PICKS.replayForTest(p, r, CarveRows.sample(pos, Direction.SOUTH, List.of(c), millis), 65);
    }

    /** As the last chip found the work. */
    private static int chipsBefore;
    private static int solidBefore;

    /** Null when that last chip was refused for want of the shears and left all as it was. */
    private static String refused(final Engine e, final RecordView r, final Workpiece.Entity piece, final ActResult last) {
        if (!(last instanceof ActResult.Refused no) || !no.reason().getString().equals(SAYS)) return "a chip cut with a stick was answered " + last;
        if (e.recordByKey(r.identity().asKey()).isEmpty()) return "a chip cut with a stick ended the stint";
        final int chips = shown(e, r).getInt("chips");
        return piece.grid().solidCount() == solidBefore && chips == chipsBefore ? null
                : "a chip cut with a stick took " + (solidBefore - piece.grid().solidCount()) + " cell(s) and counted as " + (chips - chipsBefore);
    }
}
