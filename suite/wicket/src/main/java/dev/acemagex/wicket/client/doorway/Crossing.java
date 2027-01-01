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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import org.slf4j.Logger;

/**
 * The step through the doorway. Where the land allows it, whoever waits in the world goes on where, how and as fast as the one
 * from the castle walked. Where it might harm them, they stand exactly where they were last, without a push, and a key that was
 * held on the way in moves them again only once it was let go. {@link Footing} decides. Nothing else that was held or clicked in
 * the castle goes on over there: a mouse button that turned the wheel would break a block or throw what is in the hand.
 */
public final class Crossing {

    private static final Logger LOG = LogUtils.getLogger();
    /** Milliseconds in which the view makes up what the player was not moved. */
    private static final double MAKES_UP = 250;
    /** A jump's height, and what each step of the potion adds to it at the most. */
    private static final double JUMP = 1.25, POTION = 0.75;
    /** How much of the push goes the keys' way at the least, or it counts for nothing: beside them nobody looked. */
    private static final double ALONG = 0.7;
    /** Blocks a tick of somebody who sprints. */
    private static final double RUNS = 0.29;

    private static Vec3 rest = Vec3.ZERO;
    private static long since;
    /** Keys that don't count until they were let go. */
    private static final Set<KeyMapping> WAIT = new HashSet<>();

    private Crossing() {
    }

    /**
     * The keys of movement that are held. To be asked before the two worlds change places: from then on the waiting one's loading
     * screen counts as open, and while a screen is open the game calls no such key held.
     */
    public static Set<KeyMapping> held() {
        final Options o = Minecraft.getInstance().options;
        final Set<KeyMapping> s = new HashSet<>(List.of(o.keyUp, o.keyDown, o.keyLeft, o.keyRight, o.keyJump, o.keyShift));
        s.removeIf(k -> !k.isDown());
        return s;
    }

    /**
     * The way back into the castle. Its hall is even and nothing in it harms, so whoever walks goes on walking in any case. Where the
     * land over there lay higher or lower than its floor, or they sat on something, the view makes up the difference.
     */
    static void back(final Doorway door, final Doorway.Arrival to, final Portals portals, final LocalPlayer here, final LocalPlayer there) {
        final Vec3 now = door.through(here.position(), to), before = door.through(new Vec3(here.xo, here.yo, here.zo), to), push = door.throughTurned(here.getDeltaMovement(), to);
        final Vec3 at = Doorway.CASTLE.standing(now, there.getBbWidth(), there.getBbHeight()), missing = now.subtract(at), last = before.subtract(missing);
        there.setYRot(door.through(here.getYRot(), to));
        there.setXRot(here.getXRot());
        // no key has to wait in there
        hold(Minecraft.getInstance().options, Set.of(), false);
        there.setPos(at);
        there.xo = there.xOld = last.x;
        there.yo = there.yOld = last.y;
        there.zo = there.zOld = last.z;
        // on wings one would cross the hall in a blink
        final double speed = push.horizontalDistance();
        there.setDeltaMovement(new Vec3(push.x, 0, push.z).scale(speed > RUNS ? RUNS / speed : 1));
        rest = missing.lengthSqr() < 1e-8 ? Vec3.ZERO : missing;
        since = Util.getMillis();
        look(door, to, here, there);
        there.input = here.input;
        there.setSprinting(here.isSprinting());
        sway(here, there);
        portals.forgetTheStep();
    }

    /** What belongs to a look: where it came from, the head and the body, and how far the hands lag behind it. */
    private static void look(final Doorway door, final Doorway.Arrival to, final LocalPlayer here, final LocalPlayer there) {
        there.yRotO = door.through(here.yRotO, to);
        there.xRotO = here.xRotO;
        there.yHeadRot = there.yHeadRotO = there.getYRot();
        there.yBodyRot = there.yBodyRotO = there.getYRot();
        there.yBob = door.through(here.yBob, to);
        there.yBobO = door.through(here.yBobO, to);
        there.xBob = here.xBob;
        there.xBobO = here.xBobO;
    }

    /** @param held from {@link #held()} */
    static void take(final Doorway door, final Portals portals, final Set<KeyMapping> held, final LocalPlayer here, final LocalPlayer there) {
        final Vec3 saved = there.position(), old = new Vec3(there.xo, there.yo, there.zo), own = there.getDeltaMovement();
        final Doorway.Arrival to = new Doorway.Arrival(saved, there.getYRot());
        final Vec3 now = door.through(here.position(), to), before = door.through(new Vec3(here.xo, here.yo, here.zo), to), push = door.throughTurned(here.getDeltaMovement(), to);
        there.setYRot(door.through(here.getYRot(), to));
        there.setXRot(here.getXRot());

        // held back until the land has said yes, so also if anything below fails
        final Options o = Minecraft.getInstance().options;
        final boolean rides = there.isPassenger();
        hold(o, held, rides);
        if (rides) here.input.shiftKeyDown = false;

        // whoever waits is never ticked, and it is a tick that gives them their own size
        there.refreshDimensions();
        final MobEffectInstance potion = there.getEffect(MobEffects.JUMP);
        final double jump = JUMP + (potion == null ? 0 : POTION * (potion.getAmplifier() + 1));
        final Footing land = new Footing(new Ground(there.level(), there), there.getBoundingBox(), there.maxUpStep(), Math.max(jump, there.maxUpStep()));
        final boolean beside = !rides && !there.getAbilities().flying && land.beside(now.x - saved.x, now.z - saved.z);
        if (beside) there.move(MoverType.SELF, new Vec3(now.x - saved.x, 0, now.z - saved.z));
        final Vec3 at = there.position(), missing = now.subtract(at), last = before.subtract(missing);
        // where the keys lead, never where the last push went: a wall in the doorway may have turned that aside
        final Vec3 way = Footing.way(there.getYRot(), side(held, o.keyUp, o.keyDown), side(held, o.keyLeft, o.keyRight));
        final boolean led = way.horizontalDistance() > 0.01;
        final boolean goesOn = led && !rides && (there.getAbilities().flying && there.getAbilities().invulnerable || land.goesOn(at.x - saved.x, at.z - saved.z, way));
        final boolean walks = beside && goesOn;
        // whoever jumps through the door doesn't jump on
        if (goesOn) WAIT.retainAll(Set.of(o.keyJump));
        there.setDeltaMovement(walks && push.x * way.x + push.z * way.z > ALONG * push.horizontalDistance() * way.horizontalDistance() ? new Vec3(push.x, 0, push.z) : own);
        LOG.info("Wicket: the player comes out {} where they were last, and {}", beside ? "beside" : "exactly", goesOn ? "walks on" : led ? "stands until the keys were let go" : "stands");

        // whoever falls or is carried goes on as they did
        final Vec3 from = walks ? last : at.subtract(saved).add(old);
        there.xo = there.xOld = from.x;
        there.yo = there.yOld = from.y;
        there.zo = there.zOld = from.z;
        rest = missing.lengthSqr() < 1e-8 ? Vec3.ZERO : missing;
        since = Util.getMillis();
        look(door, to, here, there);
        there.input = here.input;
        there.setSprinting(walks && here.isSprinting());
        sway(here, there);
        portals.forgetTheStep();
    }

    /** Somebody who was brought through and didn't walk. They stand where they are already; what is left is their look, their hands and the keys. */
    public static void brought(final Set<KeyMapping> held, final LocalPlayer here, final LocalPlayer there) {
        hold(Minecraft.getInstance().options, held, there.isPassenger());
        there.setXRot(here.getXRot());
        there.xRotO = there.xBob = there.xBobO = there.getXRot();
        there.yRotO = there.yBob = there.yBobO = there.getYRot();
        there.yHeadRot = there.yHeadRotO = there.yBodyRot = there.yBodyRotO = there.getYRot();
        if (there.isPassenger()) here.input.shiftKeyDown = false;
        there.input = here.input;
        rest = Vec3.ZERO;
    }

    private static int side(final Set<KeyMapping> held, final KeyMapping one, final KeyMapping other) {
        return (held.contains(one) ? 1 : 0) - (held.contains(other) ? 1 : 0);
    }

    /** @param rides then the key for sneaking waits too, since it would throw them off, perhaps over lava. On foot it keeps them from an edge */
    private static void hold(final Options o, final Set<KeyMapping> held, final boolean rides) {
        WAIT.clear();
        WAIT.addAll(held);
        if (!rides) WAIT.remove(o.keyShift);
        o.keyAttack.setDown(false);
        o.keyUse.setDown(false);
        // clicks since the last tick
        for (final KeyMapping k : o.keyMappings) while (k.consumeClick()) continue;
    }

    /** Whoever comes to a dangerous place still has the key down that brought them through the door. */
    static void walk(final MovementInputUpdateEvent e) {
        if (WAIT.isEmpty()) return;
        final Minecraft mc = Minecraft.getInstance();
        // a greeting of the world may open a screen, and while one is open the game calls no key held. Once it is closed the game
        // asks the keyboard anew, and one that was never let go would lead on
        if (mc.screen == null) WAIT.removeIf(k -> !k.isDown());
        final Options o = mc.options;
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
        if (WAIT.contains(o.keyShift)) i.shiftKeyDown = false;
    }

    /**
     * The view sways with the steps of the one who walks, on both sides of the door alike. As it is so far between two ticks,
     * whatever moment the other world is drawn at.
     */
    static void sway(final LocalPlayer from, final LocalPlayer to, final float part) {
        to.walkDist = to.walkDistO = from.walkDist + (from.walkDist - from.walkDistO) * part;
        to.bob = to.oBob = from.oBob + (from.bob - from.oBob) * part;
    }

    /** And the same for one who goes on walking over there. */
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
