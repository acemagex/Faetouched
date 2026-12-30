package dev.acemagex.pollard.client;

import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.Blend;
import dev.acemagex.heddle.api.Drawing;
import dev.acemagex.heddle.api.Layer;
import dev.acemagex.heddle.api.PropLine;
import dev.acemagex.heddle.api.PropModel;
import dev.acemagex.heddle.api.PropPose;
import dev.acemagex.heddle.api.Scene;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.heddle.api.client.HeddleClientApi;
import dev.acemagex.heddle.api.client.SceneListener;
import dev.acemagex.pollard.item.PollardItems;
import dev.acemagex.pollard.rules.Bark;
import dev.acemagex.pollard.rules.Lean;
import dev.acemagex.pollard.tree.TreeKind;
import dev.acemagex.pollard.tree.Trunk;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/**
 * The plumb line hung on a tree, one at a time, seen by the one who hung it: a string beside the trunk on the side it leans
 * to, as far out as the tree leans over the string's length. It is taken in when the item is put away, the tree is gone or
 * out of reach, or after a while.
 */
final class PlumbView implements SceneListener {

    static final PlumbView INSTANCE = new PlumbView();
    static final ResourceLocation SCENE = ResourceLocation.fromNamespaceAndPath("pollard", "plumb");

    private static final int HANGS = 1200;
    private static final double FAR = 10;
    /** The most of a trunk the string is hung along, in blocks: longer, the top would be out of sight. */
    private static final int LONGEST = 4;
    private static final double THIN = 0.02;
    private static final double OFF_THE_GROUND = 0.15;
    private static final int STRING = 0xFFE8E0CC;
    private static final PropModel BOB = new PropModel.Model(ResourceLocation.fromNamespaceAndPath("pollard", PropModel.FOLDER + "/bob"));

    private BlockPos foot;
    private long until;

    private PlumbView() {
    }

    void hang(final BlockPos on) {
        final Minecraft mc = Minecraft.getInstance();
        final Optional<Bark> bark = mc.level == null ? Optional.empty() : Trunk.seen(mc.level, on);
        if (bark.isEmpty()) return;
        takeIn();
        foot = on;
        until = mc.level.getGameTime() + HANGS;
        HeddleClientApi.scenes().put(SCENE, scene(mc.level, bark.get(), Trunk.height(mc.level, on)));
        mc.level.playLocalSound(on, SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, 0.6F, 1.4F, false);
    }

    private static Scene scene(final ClientLevel level, final Bark bark, final int height) {
        final Lean lean = Lean.at(bark.base());
        final double high = Math.min(height, LONGEST);
        // out from the middle of a square trunk to its bark, the way it leans, and on by as much as it leans over the string's length
        final double edge = bark.half() / Math.max(Math.abs(lean.east()), Math.abs(lean.south()));
        final double out = edge + high * Math.tan(Math.toRadians(lean.degrees()));
        final Vec3 middle = Vec3.atBottomCenterOf(bark.base());
        final Vec3 way = new Vec3(lean.east(), 0, lean.south());
        final Vec3 top = middle.add(way.scale(out)).add(0, high, 0);
        final Vec3 end = middle.add(way.scale(out)).add(0, OFF_THE_GROUND, 0);
        final List<Drawing> lines = List.of(
                Lines.ribbon("peg", level, List.of(middle.add(way.scale(edge)).add(0, high, 0), top), new Vec3(0, 1, 0), THIN, STRING, Layer.DECAL, Blend.TINT),
                Lines.ribbon("string", level, List.of(top, end), new Vec3(0, 0, 1), THIN, STRING, Layer.DECAL, Blend.TINT),
                Lines.ribbon("string.across", level, List.of(top, end), new Vec3(1, 0, 0), THIN, STRING, Layer.DECAL, Blend.TINT));
        final PropLine bob = PropLine.of("bob", BOB, new Anchor.Point(level.dimension(), end.add(0, -OFF_THE_GROUND, 0)), PropPose.DEFAULT, "");
        return Scene.of(TargetIdentity.of(TreeKind.ID, level.dimension(), new TargetId.AtBlock(bark.base()))).withDrawings(lines).withProps(List.of(bob));
    }

    void tick(final LocalPlayer player) {
        if (foot == null) return;
        final boolean held = player.getMainHandItem().is(PollardItems.PLUMB_LINE.get()) || player.getOffhandItem().is(PollardItems.PLUMB_LINE.get());
        if (!held || player.level().getGameTime() > until || player.distanceToSqr(Vec3.atBottomCenterOf(foot)) > FAR * FAR || Trunk.seen(player.level(), foot).isEmpty()) takeIn();
    }

    void takeIn() {
        if (foot == null) return;
        foot = null;
        HeddleClientApi.scenes().removeAll(SCENE);
    }
}
