package dev.acemagex.heddle.action;

import dev.acemagex.heddle.api.GameCauses;
import dev.acemagex.heddle.api.TouchActor;
import dev.acemagex.heddle.api.TouchKind;
import dev.acemagex.heddle.api.TouchOrigin;
import dev.acemagex.heddle.api.TouchQuery;
import dev.acemagex.heddle.api.Verdict;
import java.util.Iterator;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import org.jetbrains.annotations.Nullable;

/**
 * H2 (suite/heddle/docs/actions-and-guards.md): Heddle's touch guards asked from the game's own events, with origin
 * {@link TouchOrigin#GAME}: a break, the blocks an explosion would take, a block placed, and a block a fluid makes. A
 * fluid spreading is not asked: there is no event for it, and the author ruled out a server-side mixin (2026-12-11: a
 * held zone that is disturbed fails its stint instead). The game's own checks are not asked again: the game made them.
 * Internal.
 */
public final class GameGuards {

    private final PlayerActionsImpl actions;

    public GameGuards(final PlayerActionsImpl actions) {
        this.actions = actions;
    }

    private Verdict ask(final TouchActor actor, final ServerLevel level, final BlockPos pos, final TouchKind kind, final ResourceLocation cause,
            final Optional<BlockState> placing) {
        return actions.askGuards(new TouchQuery(actor, level, pos, kind, cause, TouchOrigin.GAME, placing));
    }

    private static TouchActor actorOf(@Nullable final Entity e) {
        return e instanceof ServerPlayer p ? new TouchActor.Player(p) : new TouchActor.None();
    }

    private static void tell(@Nullable final Entity e, final Verdict v) {
        if (e instanceof ServerPlayer p && !(p instanceof FakePlayer)) v.reason().ifPresent(r -> p.displayClientMessage(r, true));
    }

    /** BlockEvent.BreakEvent, at high priority: not Heddle's own break (asked as SUITE already). */
    public void onBreak(final BlockEvent.BreakEvent e) {
        if (e.isCanceled() || !(e.getLevel() instanceof ServerLevel level) || !(e.getPlayer() instanceof ServerPlayer player)) return;
        if (actions.isOwnBreak(level, e.getPos())) return;
        final Verdict v = ask(new TouchActor.Player(player), level, e.getPos(), TouchKind.BREAK, GameCauses.BREAK, Optional.empty());
        if (!v.passed()) {
            e.setCanceled(true);
            tell(player, v);
        }
    }

    /** ExplosionEvent.Detonate: each refused position is taken off the affected list. */
    public void onDetonate(final ExplosionEvent.Detonate e) {
        if (!(e.getLevel() instanceof ServerLevel level)) return;
        final TouchActor actor = actorOf(e.getExplosion().getIndirectSourceEntity());
        for (final Iterator<BlockPos> it = e.getAffectedBlocks().iterator(); it.hasNext();) {
            final BlockPos p = it.next();
            if (!ask(actor, level, p, TouchKind.BREAK, GameCauses.EXPLOSION, Optional.empty()).passed()) it.remove();
        }
    }

    /**
     * BlockEvent.EntityPlaceEvent (and EntityMultiPlaceEvent): cancelled whole when any position is refused. What is placed
     * is known only for a player (for others the event's state is the block before placement), so placing is empty then.
     */
    public void onPlace(final BlockEvent.EntityPlaceEvent e) {
        if (e.isCanceled() || !(e.getLevel() instanceof ServerLevel level)) return;
        final Entity who = e.getEntity();
        final TouchActor actor = actorOf(who);
        final boolean player = who instanceof ServerPlayer;
        final Iterable<BlockSnapshot> snapshots = e instanceof BlockEvent.EntityMultiPlaceEvent multi ? multi.getReplacedBlockSnapshots()
                : java.util.List.of(e.getBlockSnapshot());
        for (final BlockSnapshot s : snapshots) {
            final Optional<BlockState> placing = player ? Optional.of(s.getCurrentState()) : Optional.empty();
            final Verdict v = ask(actor, level, s.getPos(), TouchKind.PLACE, GameCauses.PLACE, placing);
            if (!v.passed()) {
                e.setCanceled(true);
                tell(who, v);
                return;
            }
        }
    }

    /**
     * BlockEvent.FluidPlaceBlockEvent, at the lowest priority: its cancel is ignored by the game
     * (EventHooks.fireFluidPlaceBlockEvent places the event's new state whatever), so a refusal sets the new state back to
     * the original, last, so no later listener undoes it and the guard judges the state that would be placed.
     */
    public void onFluidPlace(final BlockEvent.FluidPlaceBlockEvent e) {
        if (!(e.getLevel() instanceof ServerLevel level)) return;
        if (!ask(new TouchActor.None(), level, e.getPos(), TouchKind.PLACE, GameCauses.FLUID, Optional.of(e.getNewState())).passed()) {
            e.setNewState(e.getOriginalState());
        }
    }
}
