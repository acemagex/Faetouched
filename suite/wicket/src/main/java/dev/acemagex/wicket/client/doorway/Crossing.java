package dev.acemagex.wicket.client.doorway;

import com.mojang.logging.LogUtils;
import dev.acemagex.wicket.doorway.Doorway;
import dev.acemagex.wicket.doorway.Footing;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.Util;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import org.slf4j.Logger;

/**
 * The step through the doorway. Where the land allows it, whoever waits in the world goes on where, how and as fast as the one
 * from the castle walked. Where it might harm them, they stand exactly where they were last, without a push, and a key that was
 * held on the way in moves them again only once it was let go. {@link Footing} decides.
 */
public final class Crossing {

    private static final Logger LOG = LogUtils.getLogger();
    /** Milliseconds in which the view makes up what the player was not moved. */
    private static final double MAKES_UP = 250;
    /** Of the body's height: a block for a player of the usual size. */
    private static final double DROP = 0.6;

    private static Vec3 rest = Vec3.ZERO;
    private static long since;
    /** Keys that don't count until they were let go. */
    private static final Set<KeyMapping> WAIT = new HashSet<>();

    private Crossing() {
    }

    static void take(final Doorway door, final Portals portals, final LocalPlayer here, final LocalPlayer there) {
        final Vec3 saved = there.position();
        final Doorway.Arrival to = new Doorway.Arrival(saved, there.getYRot());
        final Vec3 now = door.through(here.position(), to), before = door.through(new Vec3(here.xo, here.yo, here.zo), to), push = door.throughTurned(here.getDeltaMovement(), to);
        there.setYRot(door.through(here.getYRot(), to));
        there.setXRot(here.getXRot());

        final Footing land = new Footing(new Ground(there.level(), there), there.getBoundingBox(), there.maxUpStep(), DROP * there.getBbHeight());
        final boolean sits = there.isPassenger() || there.getAbilities().flying;
        final boolean beside = !sits && land.beside(now.x - saved.x, now.z - saved.z);
        if (beside) there.move(MoverType.SELF, new Vec3(now.x - saved.x, 0, now.z - saved.z));
        final Vec3 at = there.position(), missing = now.subtract(at), last = before.subtract(missing);
        // which way a held key would take them
        final Vec3 way = push.horizontalDistance() > 0.01 ? push : Doorway.ahead(there.getYRot());
        final boolean goesOn = !there.isPassenger() && (there.getAbilities().flying || land.goesOn(at.x - saved.x, at.z - saved.z, way));
        final boolean walks = beside && goesOn;
        there.setDeltaMovement(walks ? new Vec3(push.x, 0, push.z) : Vec3.ZERO);
        WAIT.clear();
        if (!goesOn) for (final KeyMapping k : keys()) if (k.isDown()) WAIT.add(k);
        LOG.info("Wicket: the player comes out {} where they were last, and {}", beside ? "beside" : "exactly", walks ? "walks on" : goesOn ? "stands" : "stands, until a held key was let go");

        final Vec3 from = walks ? last : at;
        there.xo = there.xOld = from.x;
        there.yo = there.yOld = from.y;
        there.zo = there.zOld = from.z;
        rest = missing.lengthSqr() < 1e-8 ? Vec3.ZERO : missing;
        since = Util.getMillis();
        there.yRotO = door.through(here.yRotO, to);
        there.xRotO = here.xRotO;
        there.yHeadRot = there.yHeadRotO = there.getYRot();
        there.yBodyRot = there.yBodyRotO = there.getYRot();
        there.yBob = door.through(here.yBob, to);
        there.yBobO = door.through(here.yBobO, to);
        there.xBob = here.xBob;
        there.xBobO = here.xBobO;
        there.input = here.input;
        there.setSprinting(walks && here.isSprinting());
        sway(here, there);
        portals.forgetTheStep();
    }

    private static List<KeyMapping> keys() {
        final Options o = Minecraft.getInstance().options;
        return List.of(o.keyUp, o.keyDown, o.keyLeft, o.keyRight, o.keyJump);
    }

    /** Whoever comes to a dangerous place still has the key down that brought them through the door. */
    static void walk(final MovementInputUpdateEvent e) {
        if (WAIT.isEmpty()) return;
        WAIT.removeIf(k -> !k.isDown());
        final Options o = Minecraft.getInstance().options;
        final Input i = e.getInput();
        if (WAIT.contains(o.keyUp)) {
            i.up = false;
            i.forwardImpulse = Math.min(i.forwardImpulse, 0);
        }
        if (WAIT.contains(o.keyDown)) {
            i.down = false;
            i.forwardImpulse = Math.max(i.forwardImpulse, 0);
        }
        if (WAIT.contains(o.keyLeft)) {
            i.left = false;
            i.leftImpulse = Math.min(i.leftImpulse, 0);
        }
        if (WAIT.contains(o.keyRight)) {
            i.right = false;
            i.leftImpulse = Math.max(i.leftImpulse, 0);
        }
        if (WAIT.contains(o.keyJump)) i.jumping = false;
    }

    /** The view sways with the steps of the one who walks, on both sides of the door alike. */
    static void sway(final LocalPlayer from, final LocalPlayer to) {
        to.walkDist = from.walkDist;
        to.walkDistO = from.walkDistO;
        to.bob = from.bob;
        to.oBob = from.oBob;
    }

    /** How far the view still stands beside the player. Asked with every picture of any world. */
    public static Vec3 rest() {
        if (rest == Vec3.ZERO) return rest;
        final double k = (Util.getMillis() - since) / MAKES_UP;
        if (k >= 1) {
            rest = Vec3.ZERO;
            return rest;
        }
        return rest.scale(1 - k * k * (3 - 2 * k));
    }
}
