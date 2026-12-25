package dev.acemagex.nock.stick;

import dev.acemagex.heddle.api.PickButton;
import dev.acemagex.heddle.api.PickEvent;
import dev.acemagex.heddle.api.PickHandler;
import dev.acemagex.heddle.api.PickPhase;
import dev.acemagex.heddle.api.PickReport;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.heddle.api.TouchKind;
import dev.acemagex.nock.Nock;
import dev.acemagex.nock.item.NockItems;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

/** What a hand on the bow means: held on the string it draws, held with a bowstring it bends the bow for it, pressed on a part of a limb it scrapes. */
public final class StickPicks implements PickHandler {

    /** The scene a stick's bow is picked in, and the kind of its target. */
    public static final ResourceLocation SCENE = Nock.id("tillering_stick");
    /** The string is taken in hand on the post or anywhere on the bow: two picks, held. */
    public static final String STRING = "string";
    public static final String LIMBS = "limbs";
    /** A part's pick, clicked: this and the part's number, from 0 at the root of the first limb. */
    public static final String PART = "part_";

    public static TargetIdentity target(final ResourceKey<Level> dimension, final BlockPos foot) {
        return TargetIdentity.of(SCENE, dimension, new TargetId.AtBlock(foot));
    }

    @Override
    public void picked(final PickEvent event) {
        final ServerPlayer player = event.player();
        final PickReport r = event.report();
        final Level level = player.level();
        // Heddle vouches for the form of a report and for where its hand was, not for the target: a changed client may name any
        if (!(r.target().id() instanceof TargetId.AtBlock at) || !r.target().equals(target(level.dimension(), at.pos())) || !level.isLoaded(at.pos())) return;
        final boolean ends = r.phase() == PickPhase.RELEASE || r.phase() == PickPhase.CANCEL;
        if (!ends && !reaches(player, at.pos())) return;
        if (!(level.getBlockEntity(at.pos()) instanceof StickEntity stick)) return;
        if (r.volume().equals(STRING) || r.volume().equals(LIMBS)) {
            if (r.phase() == PickPhase.PRESS) press(player, stick);
            else if (r.phase() == PickPhase.SAMPLES) stick.holds(player);
            else if (r.phase() == PickPhase.RELEASE) stick.letGo(player);
            else if (ends) stick.loses(player);
        } else if (r.volume().startsWith(PART) && r.button() == PickButton.ATTACK && r.phase() == PickPhase.CLICK && StickBlock.may(player, at.pos(), TouchKind.INTERACT)) {
            try {
                stick.scrape(player, Integer.parseInt(r.volume().substring(PART.length())));
            } catch (final NumberFormatException e) {
                // no part of ours: a client may send any name
            }
        }
    }

    private static boolean reaches(final ServerPlayer player, final BlockPos foot) {
        return player.canInteractWithBlock(foot, 1) || player.canInteractWithBlock(foot.above(), 1);
    }

    /** A press is always a fresh one: Heddle never makes one of a key held down. */
    private static void press(final ServerPlayer player, final StickEntity stick) {
        if (StickBlock.lifting(player)) StickBlock.take(player, stick);
        else if (!StickBlock.may(player, stick.getBlockPos(), TouchKind.INTERACT)) return;
        else if (!player.getMainHandItem().is(NockItems.BOWSTRINGS)) stick.draw(player);
        // the bow leaves the stick for their hand once it is strung
        else if (StickBlock.may(player, stick.getBlockPos(), TouchKind.EXTRACT)) stick.string(player);
    }
}
