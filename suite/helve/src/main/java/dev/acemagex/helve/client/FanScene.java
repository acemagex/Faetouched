package dev.acemagex.helve.client;

import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.Drawing;
import dev.acemagex.heddle.api.PropLine;
import dev.acemagex.heddle.api.PropModel;
import dev.acemagex.heddle.api.PropPose;
import dev.acemagex.heddle.api.Scene;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.helve.Helve;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * The ring as Heddle draws it in front of the world: each choice before a dark sheet of its own, with its tag at the sheet's
 * lower edge, and a mark on what can't be had. The sizes, the sheet and the mark are placeholders.
 */
final class FanScene {

    private static final ResourceLocation SHEET = ResourceLocation.fromNamespaceAndPath(Helve.MOD_ID, PropModel.FOLDER + "/fan_sheet");
    private static final Vec3 MIDDLE = new Vec3(0.5, 0.5, 0.5);
    /** Blocks. A block looked at is a cube that wide, so the sheet and the words stand clear of half of it. */
    static final double ICON = 0.22;
    static final double LOOKED = 1.3;   // times as large, and still within its sheet
    static final double CLEAR = 0.15;
    private static final float ROW = 0.05F;
    private static final float MARK = 0.12F;
    private static final float SHEET_SEEN = 0.75F;
    private static final float GREY_SEEN = 0.35F;
    private static final int BACKING = 0xC0101010;
    private static final int RED = 0xFFFF7070;

    private FanScene() {
    }

    /** How much smaller a thing nearer the eye must be to look as large as it would on the ring. */
    static double size(final double nearer) {
        return (FanRing.REACH - nearer) / FanRing.REACH;
    }

    /** What is drawn of a choice. {@code tag} is nothing for none. */
    record Thing(PropModel icon, Component tag, boolean grey) {
    }

    /** How the ring stands: away from the eye that opened it, and its own right and up. */
    record Facing(Vec3 ahead, Vec3 right, Vec3 up) {

        /** Degrees about x and y that turn a thing's front, its +z, to the eye. */
        Vector3f turn() {
            final Vec3 back = ahead.reverse();
            final Vector3f turn = new Vector3f((float) -Math.toDegrees(Math.asin(Mth.clamp(back.y, -1, 1))), (float) Math.toDegrees(Math.atan2(back.x, back.z)), 0);
            if (back.horizontalDistance() < 0.1) turn.y = (float) Math.toDegrees(Math.atan2(up.x, up.z)) + (back.y > 0 ? 180 : 0);
            return turn;
        }

        /** {@code nearer} the eye than the ring, and seen in the same place on it. */
        Vec3 at(final double r, final double u, final double nearer) {
            return right.scale(r * size(nearer)).add(up.scale(u * size(nearer))).subtract(ahead.scale(nearer));
        }
    }

    /** @param looked which one the player looks at, or -1 */
    static Scene of(final TargetIdentity target, final Anchor middle, final Facing facing, final FanRing ring, final List<Thing> things, final int looked) {
        final Vector3f turn = facing.turn();
        final Vector3f upright = new Vector3f(turn.x + 90, turn.y, 0);   // a text lies on its back until it is turned up
        final List<PropLine> props = new ArrayList<>();
        final List<Drawing> words = new ArrayList<>();
        final double sheet = ring.sheet();
        final double icon = Math.min(ICON, sheet / LOOKED);
        for (int i = 0; i < things.size(); i++) {
            final Thing t = things.get(i);
            final FanRing.Spot s = ring.spots().get(i);
            // keys by place, since a choice may be named anything: the order never changes while a fan is open
            props.add(PropLine.of("sheet" + i, new PropModel.Model(SHEET), middle, new PropPose(facing.at(s.right(), s.up(), -CLEAR), turn, (float) (sheet * size(-CLEAR)), MIDDLE), "").withAlpha(SHEET_SEEN));
            props.add(PropLine.of("choice" + i, t.icon(), middle, new PropPose(facing.at(s.right(), s.up(), 0), turn, (float) (icon * (i == looked ? LOOKED : 1)), MIDDLE), "")
                    .withAlpha(t.grey() ? GREY_SEEN : 1));
            if (t.grey()) words.add(word("mark" + i, middle, facing.at(s.right(), s.up() + MARK / 2, CLEAR), upright, Component.literal("✖"), sheet, MARK).withArgb(RED));
            if (!t.tag().getString().isEmpty()) {
                words.add(word("tag" + i, middle, facing.at(s.right(), s.up() - sheet / 2 + ROW, CLEAR), upright, t.tag(), sheet, ROW).withBacking(BACKING));
            }
        }
        return Scene.of(target).withProps(props).withDrawings(words);
    }

    private static Drawing.Text word(final String key, final Anchor middle, final Vec3 top, final Vector3f turn, final Component what, final double wide, final float row) {
        return Drawing.Text.of(key, middle, List.of(what), (float) (wide * size(CLEAR)), (float) (row * size(CLEAR))).withPose(PropPose.DEFAULT.withOffset(top).withTurn(turn)).withCentred(true);
    }
}
