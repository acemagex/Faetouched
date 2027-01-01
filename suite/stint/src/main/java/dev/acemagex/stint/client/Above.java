package dev.acemagex.stint.client;

import java.util.function.BiFunction;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.util.ObfuscationReflectionHelper;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The view straight down onto what lies before the player (0.31.0). Only the camera goes there: it swings about the point looked at, so the
 * crosshair stays on what the player's own eye aims at, and nothing that is aimed, clicked or traced knows of it. Client thread only.
 */
final class Above {

    private static final Logger LOG = LoggerFactory.getLogger("stint");
    /** Eased with this time constant, in seconds, as {@link Closer} is. */
    private static final double EASE = 0.08;
    /** The camera is at most so far over the work, in blocks: there may be a ceiling two blocks over the floor. */
    private static final double HIGHEST = 1.0;
    private static final Method PLACE = ObfuscationReflectionHelper.findMethod(Camera.class, "setPosition", Vec3.class);

    /** What an eye and its look meet of the work; null for nothing. */
    private final BiFunction<Vec3, Vec3, Vec3> meets;
    /** 0 in the player's own eye, 1 above. */
    private double there;
    private float yaw;
    private double far = 1;
    private long lastFrame;
    /** Where this frame's camera goes, once the game has put it into the player's eye. */
    private Vec3 to;
    private boolean broken;

    Above(final BiFunction<Vec3, Vec3, Vec3> meets) {
        this.meets = meets;
    }

    /** Each frame, before the camera is set up. */
    void frame(final boolean on) {
        final long at = System.nanoTime();
        final double dt = lastFrame == 0 ? 0 : Math.min(0.1, (at - lastFrame) / 1e9);
        lastFrame = at;
        final double share = 1 - Math.exp(-dt / EASE);
        final LocalPlayer player = Minecraft.getInstance().player;
        if (player != null) {
            // up on the screen is a way of the compass, so that what lies square on a block is seen square
            final float square = Direction.fromYRot(player.getYRot()).toYRot();
            yaw = there == 0 ? square : yaw + (float) (Mth.wrapDegrees(square - yaw) * share);
        }
        there += ((on ? 1 : 0) - there) * share;
        if (Math.abs((on ? 1 : 0) - there) < 0.001) there = on ? 1 : 0;
    }

    void angles(final ViewportEvent.ComputeCameraAngles e) {
        to = null;
        final Minecraft mc = Minecraft.getInstance();
        if (there == 0 || broken || !OwnView.drawn() || e.getCamera() != mc.gameRenderer.getMainCamera() || mc.getCameraEntity() != mc.player || !mc.options.getCameraType().isFirstPerson()) return;
        final float partial = (float) e.getPartialTick();
        final Vec3 eye = mc.player.getEyePosition(partial);
        final Vec3 look = mc.player.getViewVector(partial);
        final Vec3 met = meets.apply(eye, look);
        if (met != null) far = eye.distanceTo(met);
        final Vec3 at = met != null ? met : eye.add(look.scale(far));
        final double back = eye.distanceTo(at);
        final float pitch = (float) Mth.lerp(there, e.getPitch(), 90);
        final float turned = e.getYaw() + (float) (Mth.wrapDegrees(yaw - e.getYaw()) * there);
        e.setPitch(pitch);
        e.setYaw(turned);
        to = at.subtract(Vec3.directionFromRotation(pitch, turned).scale(Mth.lerp(there, back, Math.min(back, HIGHEST))));
    }

    /** The first thing the game asks once the camera stands, and the last before anything is drawn from there. */
    void place(final ViewportEvent.ComputeFov e) {
        if (to == null || !e.usedConfiguredFov() || e.getCamera() != Minecraft.getInstance().gameRenderer.getMainCamera()) return;
        try {
            PLACE.invoke(e.getCamera(), to);
        } catch (final IllegalAccessException | InvocationTargetException ex) {
            broken = true;
            LOG.error("Stint: the camera can't be moved, so a closer look stays a slanted one: {}", ex.toString());
        }
        to = null;
    }

    /** The hand is at the eye, and the eye is elsewhere. */
    void hand(final RenderHandEvent e) {
        if (there > 0.2 && !broken) e.setCanceled(true);
    }
}
