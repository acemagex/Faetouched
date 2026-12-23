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
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

/** What a hand on the bow means: held on the string it draws, pressed on a part of a limb it scrapes. Heddle has checked the reach. */
public final class StickPicks implements PickHandler {

    /** The scene a stick's bow is picked in, and the kind of its target. */
    public static final ResourceLocation SCENE = Nock.id("tillering_stick");
    /** The string's pick, held. */
    public static final String STRING = "string";
    /** A part's pick, clicked: this and the part's number, from 0 at the root of the first limb. */
    public static final String PART = "part_";

    public static TargetIdentity target(final ResourceKey<Level> dimension, final BlockPos foot) {
        return TargetIdentity.of(SCENE, dimension, new TargetId.AtBlock(foot));
    }

    @Override
    public void picked(final PickEvent event) {
        final ServerPlayer player = event.player();
        final PickReport r = event.report();
        if (!(r.target().id() instanceof TargetId.AtBlock at) || !(player.level().getBlockEntity(at.pos()) instanceof StickEntity stick)) return;
        if (r.volume().equals(STRING)) {
            if (r.phase() == PickPhase.PRESS) press(player, stick);
            else if (r.phase() == PickPhase.RELEASE || r.phase() == PickPhase.CANCEL) stick.letGo(player);
        } else if (r.volume().startsWith(PART) && r.button() == PickButton.ATTACK && r.phase() == PickPhase.CLICK && StickBlock.may(player, at.pos(), TouchKind.INTERACT)) {
            try {
                stick.scrape(player, Integer.parseInt(r.volume().substring(PART.length())));
            } catch (final NumberFormatException e) {
                // no part of ours: a client may send any name
            }
        }
    }

    private static void press(final ServerPlayer player, final StickEntity stick) {
        if (StickBlock.lifting(player)) StickBlock.take(player, stick);
        else if (!stick.stillHeld(player) && StickBlock.may(player, stick.getBlockPos(), TouchKind.INTERACT)) stick.draw(player);
    }
}
