package dev.acemagex.stint.table;

import dev.acemagex.heddle.api.PickEvent;
import dev.acemagex.heddle.api.PickHandler;
import dev.acemagex.heddle.api.PickPhase;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.stint.work.HalfWorked;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/** The server half of a tracing table's scene (0.31.0): a click on the piece, or on one of the arrows beside it. */
public final class TablePicks implements PickHandler {

    /** The scene's ID, the same on the client and here. */
    public static final ResourceLocation SCENE = ResourceLocation.fromNamespaceAndPath("stint", TracingTables.NAME);
    /** The piece among what can be picked. */
    public static final String PIECE = "piece";

    @Override
    public void picked(final PickEvent event) {
        final ServerPlayer player = event.player();
        if (event.report().phase() != PickPhase.CLICK) return;
        if (!(event.report().target().id() instanceof TargetId.AtBlock at) || !TracingTables.reaches(player, at.pos())) return;
        final TracingTableEntity table = TracingTables.at(player.serverLevel(), at.pos()).orElse(null);
        if (table == null) return;
        if (event.report().volume().equals(PIECE)) {
            if (HalfWorked.lifting(player)) TracingTables.lift(player, table);
            else TracingTables.work(player, table);
        } else {
            // an arrow is named for the way of the compass it points
            TracingTables.turn(player, table, Direction.byName(event.report().volume()));
        }
    }
}
