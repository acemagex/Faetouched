package dev.acemagex.nock.arrow;

import dev.acemagex.heddle.api.PickButton;
import dev.acemagex.heddle.api.PickEvent;
import dev.acemagex.heddle.api.PickHandler;
import dev.acemagex.heddle.api.PickPhase;
import dev.acemagex.heddle.api.PickReport;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.TouchKind;
import dev.acemagex.heddle.api.Touched;
import dev.acemagex.nock.Nock;
import dev.acemagex.nock.rules.Truing;
import dev.acemagex.nock.stick.StickBlock;
import dev.acemagex.stint.api.ActResult;
import dev.acemagex.stint.api.RecordView;
import dev.acemagex.stint.api.StepState;
import dev.acemagex.stint.api.StepView;
import dev.acemagex.stint.api.StintApi;
import dev.acemagex.stint.api.StintStart;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.TickRateManager;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;

/** Hears the taps on an arrow's parts and hands them to the stint on that table (server). */
public final class ArrowPicks implements PickHandler {

    /** The scene an arrow's three parts are picked in, each under its own name; the target is the stint's own. */
    public static final ResourceLocation SCENE = Nock.id("arrow");
    /** What an arrow is made on. */
    public static final TagKey<Block> TABLES = TagKey.create(Registries.BLOCK, Nock.id("arrow_tables"));

    @Override
    public void picked(final PickEvent event) {
        final ServerPlayer player = event.player();
        final PickReport r = event.report();
        if (r.phase() != PickPhase.CLICK || r.button() != PickButton.ATTACK || !(r.target().id() instanceof TargetId.AtBlock at)) return;
        // Heddle vouches for the form of a report and for where its hand was, not for the target: a changed client may name any
        if (!player.level().isLoaded(at.pos()) || !player.canInteractWithBlock(at.pos().above(), 1)) return;
        for (final Truing.Part part : Truing.Part.values()) if (part.key().equals(r.volume())) tap(player, at.pos(), part);
    }

    private static void tap(final ServerPlayer player, final BlockPos table, final Truing.Part part) {
        final Optional<RecordView> record = StintApi.records(player.server).at(player.level().dimension(), table);
        final Optional<String> step = record.flatMap(ArrowPicks::open);
        if (step.isEmpty() || !StickBlock.may(player, table, TouchKind.INTERACT)) return;
        // left alone for a minute the table is nobody's: the first tap takes it up again, and is not lost. Where the table no longer stands (a piston,
        // a command) nothing told Stint, which looks when it is touched: it ends the sheaf and drops the parts
        if (!record.get().holders().contains(player.getUUID()) || !player.level().getBlockState(table).is(TABLES)) {
            final StintStart start = StintApi.stints().touch(player, new Touched.Block(table, Direction.UP, Vec3.upFromBottomCenterOf(table, 1)));
            if (start instanceof StintStart.Refused no) {
                say(player, no.reason());
                return;
            }
        }
        final TickRateManager rate = player.server.tickRateManager();
        final long seen = Truing.seen(player.server.overworld().getGameTime(), player.connection.latency(), rate.tickrate(), rate.runsNormally());
        final double angle = Truing.angle(seen, 0);
        if (StintApi.stints().act(player, record.get().identity(), step.get(), new TrueStep.Act.Tap(part, angle)) instanceof ActResult.Refused no) say(player, no.reason());
    }

    /** The truing step waiting for a tap in a record. */
    private static Optional<String> open(final RecordView record) {
        return record.steps().stream().filter(s -> s.type().equals(TrueStep.ID) && s.state() == StepState.PENDING).map(StepView::id).findFirst();
    }

    private static void say(final ServerPlayer player, final Component line) {
        player.displayClientMessage(line, true);
    }
}
