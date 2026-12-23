package dev.acemagex.nock.client;

import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.PickButton;
import dev.acemagex.heddle.api.PickInput;
import dev.acemagex.heddle.api.PickShape;
import dev.acemagex.heddle.api.PickVolume;
import dev.acemagex.heddle.api.PropPose;
import dev.acemagex.heddle.api.Scene;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.heddle.api.client.HeddleClientApi;
import dev.acemagex.nock.rules.Bow;
import dev.acemagex.nock.rules.Figures;
import dev.acemagex.nock.rules.Limbs;
import dev.acemagex.nock.stick.StickEntity;
import dev.acemagex.nock.stick.StickFrame;
import dev.acemagex.nock.stick.StickPicks;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Hands Heddle what can be picked on the bows close to the player: the string to hold and, while nobody draws, the eight parts
 * to scrape. A scene is made again only when its bow changed; far from any bow there is none, and nothing is done.
 */
final class StickScenes {

    /** A little more than anyone reaches. */
    private static final double NEAR = 8;
    private static final double PIXEL = 1 / 16.0;
    /** The string is taken anywhere on the post, which this box covers with a little to spare (the bow lies before it). */
    private static final AABB STRING = new AABB(-3.6 * PIXEL, -StickFrame.TOP / 2, -2.1 * PIXEL, 3.6 * PIXEL, StickFrame.TOP / 2 + 1.6 * PIXEL, 5.1 * PIXEL);
    /** And anywhere on the bow, from its back to its lowest tips. */
    private static final AABB LIMBS = new AABB(-17 * PIXEL, -9 * PIXEL, -2 * PIXEL, 17 * PIXEL, 3 * PIXEL, 2 * PIXEL);
    /** Half the height and depth of a part's box: thicker than the wood, so it is easy to aim at. */
    private static final double ROUND = 1.6 * PIXEL;

    /** What a scene was made from. */
    private record Shown(StickEntity stick, Bow bow, boolean drawn, Direction facing) { }

    private static final Map<TargetIdentity, Shown> SHOWN = new HashMap<>();

    private StickScenes() {
    }

    static int count() {
        return SHOWN.size();
    }

    /** A stick with a bow, once a tick. */
    static void tick(final StickEntity stick) {
        if (!near(stick) || stick.bow().isEmpty()) return;
        final Shown s = SHOWN.get(target(stick));
        if (s == null || s.stick() != stick) show(stick);
    }

    /** The bows shown now: any that changed, or whose scene Heddle dropped (at a respawn), is shown again; any that is gone or far off is taken back. */
    static void tick() {
        if (SHOWN.isEmpty()) return;
        for (final Map.Entry<TargetIdentity, Shown> e : List.copyOf(SHOWN.entrySet())) {
            final Shown s = e.getValue();
            final StickEntity stick = s.stick();
            if (!near(stick) || stick.bow().isEmpty()) {
                SHOWN.remove(e.getKey());
                HeddleClientApi.scenes().remove(StickPicks.SCENE, e.getKey());
            } else if (!stick.bow().get().equals(s.bow()) || stick.pull().isPresent() != s.drawn() || stick.facing() != s.facing()
                    || HeddleClientApi.scenes().get(StickPicks.SCENE, e.getKey()).isEmpty()) {
                show(stick);
            }
        }
    }

    private static TargetIdentity target(final StickEntity stick) {
        return StickPicks.target(stick.getLevel().dimension(), stick.getBlockPos());
    }

    private static boolean near(final StickEntity stick) {
        final Minecraft mc = Minecraft.getInstance();
        return mc.player != null && !stick.isRemoved() && stick.getLevel() == mc.level && stick.getBlockPos().closerToCenterThan(mc.player.position(), NEAR);
    }

    private static void show(final StickEntity stick) {
        final Bow bow = stick.bow().orElseThrow();
        final boolean drawn = stick.pull().isPresent();
        final BlockPos foot = stick.getBlockPos();
        final Direction facing = stick.facing();
        // a top face has the world's axes, its middle at the block's
        final Anchor at = new Anchor.Face(foot, Direction.UP, 0.5F, 0.5F);
        final List<PickVolume> picks = new ArrayList<>();
        picks.add(new PickVolume(StickPicks.STRING, at, pose(facing, 0, -StickFrame.TOP / 2, 0), new PickShape.Box(STRING), PickInput.hold(PickButton.USE)));
        picks.add(new PickVolume(StickPicks.LIMBS, at, pose(facing, 0, 0, 0), new PickShape.Box(LIMBS), PickInput.hold(PickButton.USE)));
        if (!drawn) {
            for (int part = 0; part < Limbs.PARTS; part++) {
                final StickFrame.Place p = StickFrame.part(bow.limbs(), part, bow.draw(Figures.PLACEHOLDER));
                final AABB box = new AABB(-p.length() / 2, -ROUND, -ROUND, p.length() / 2, ROUND, ROUND);
                picks.add(new PickVolume(StickPicks.PART + part, at, pose(facing, p.x(), p.y(), p.slope()), new PickShape.Box(box), PickInput.click(PickButton.ATTACK)));
            }
        }
        final TargetIdentity target = target(stick);
        HeddleClientApi.scenes().put(StickPicks.SCENE, Scene.of(target).withPicks(picks));
        SHOWN.put(target, new Shown(stick, bow, drawn, facing));
    }

    /** A place of the bow's frame as a pose on the top of the stick's foot. */
    private static PropPose pose(final Direction facing, final double x, final double y, final float slope) {
        return new PropPose(StickFrame.offset(facing, x, y, 0).add(0, -1, 0), new Vector3f(0, StickFrame.yaw(facing), slope), 1, Vec3.ZERO);
    }
}
