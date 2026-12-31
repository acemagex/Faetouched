package dev.acemagex.stint.link;

import dev.acemagex.heddle.api.PickEvent;
import dev.acemagex.heddle.api.PickHandler;
import dev.acemagex.heddle.api.PickPhase;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.Touched;
import dev.acemagex.stint.api.StintApi;
import dev.acemagex.stint.api.StintStart;
import dev.acemagex.stint.work.HalfWorked;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * The server half of a sheet's scene (0.29.0): the press that begins a drag takes the stint up. How far the drag has come is the
 * client's to say ({@link LinkStep.To}); nothing of the stroke is read here.
 */
public final class LinkPicks implements PickHandler {

    /** The scene's ID, the same on the client and here. */
    public static final ResourceLocation SCENE = LinkStep.ID;

    @Override
    public void picked(final PickEvent event) {
        final ServerPlayer player = event.player();
        if (event.report().phase() != PickPhase.PRESS || HalfWorked.lifting(player)) return;
        if (!(event.report().target().id() instanceof TargetId.AtBlock at) || !player.serverLevel().isLoaded(at.pos())) return;
        if (!(player.serverLevel().getBlockEntity(at.pos()) instanceof LinkBoardEntity board) || !board.unfinished()) return;
        final LinkLie lie = board.lie();
        if (StintApi.stints().touch(player, new Touched.Block(at.pos(), lie.front(), lie.middle())) instanceof StintStart.Refused no) {
            player.displayClientMessage(no.reason(), true);
        }
    }
}
