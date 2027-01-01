package dev.acemagex.wicket.client.doorway;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlConst;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.acemagex.wicket.client.door.Beyond;
import dev.acemagex.wicket.doorway.Doorway;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector4f;

/**
 * The picture of the world beyond, drawn as the game draws any world, from where the player's eye would be over there. It is as
 * large as the window's or a share of it, and taken through the same lens, so each point of the doorway shows its own spot.
 */
public final class Sight {

    /** An eye this near to the plane has nothing before it that could be in the way. */
    private static final double AT_THE_DOOR = 0.1;
    /** The game tilts the view of a dead player from tick 0 on, and it adds up to one to this. */
    private static final int NOT_DEAD = -1;

    /** While the world beyond is being drawn; the game's hooks ask for it. */
    private static Sight drawing;
    /** The last one that began to build all of its land anew. */
    private static LevelRenderer anew;

    private final Portals portals;
    private final ShaderPacks packs;
    private final Cut cut = Cut.find();
    /** The game draws every world into one picture, and names it once and for all. */
    private final MethodHandle drawInto;
    private RenderTarget picture;

    private Doorway.Arrival to;
    private Vec3 eye = Vec3.ZERO, sill = Vec3.ZERO;
    private float yaw, pitch, roll;
    /** From the eye to the door's plane. */
    private double distance;
    /** The land before the door is left out by {@link #cut} and not by the near plane. */
    private boolean cutting;
    private boolean askingForWater;
    /** With which this picture was taken, before {@link #clip}, and what turns places about the eye into it. Null until then. */
    private Matrix4f lens, view;

    Sight(final Portals portals, final ShaderPacks packs) throws ReflectiveOperationException {
        this.portals = portals;
        this.packs = packs;
        final Field f = Minecraft.class.getDeclaredField("mainRenderTarget");
        f.setAccessible(true);
        drawInto = MethodHandles.lookup().unreflectSetter(f).asType(MethodType.methodType(void.class, Minecraft.class, RenderTarget.class));
    }

    private void drawInto(final RenderTarget t) {
        try {
            drawInto.invokeExact(Minecraft.getInstance(), t);
        } catch (final Throwable x) {
            throw new IllegalStateException(x);
        }
    }

    /** Null before the first picture. */
    RenderTarget picture() {
        return picture;
    }

    /**
     * The game binds the window itself whenever a target is let go, also in the middle of a frame, and the rest of that frame would
     * be lost. So whatever was drawn into before is bound again.
     */
    public static void free(final RenderTarget t) {
        final int into = GlStateManager.getBoundFramebuffer(), gone = t.frameBufferId;
        t.destroyBuffers();
        if (into != gone) GlStateManager._glBindFramebuffer(GlConst.GL_FRAMEBUFFER, into);
    }

    void forget() {
        if (picture != null) free(picture);
        picture = null;
        anew = null;
    }

    /**
     * If the castle's land is built anew, the land beyond must be too. A shader pack wants it built in a way of its own, and with
     * the other way it has the wrong light.
     */
    void renew(final Beyond beyond) {
        final Minecraft mc = Minecraft.getInstance();
        if (anew != mc.levelRenderer) return;
        anew = null;
        beyond.lookInto(() -> mc.levelRenderer.allChanged());
    }

    /** The game's camera as it will stand in this picture. */
    static Camera camera(final float part) {
        final Minecraft mc = Minecraft.getInstance();
        final Camera c = mc.gameRenderer.getMainCamera();
        c.setup(mc.level, mc.getCameraEntity() == null ? mc.player : mc.getCameraEntity(), !mc.options.getCameraType().isFirstPerson(), mc.options.getCameraType().isMirrored(), part);
        return c;
    }

    /** Whether anything of what lies beyond the door may be seen through it. */
    static boolean inView(final Doorway door, final Camera c) {
        final Vec3 at = c.getPosition();
        if (door.place(at).ahead() > door.deep()) return false;
        final Minecraft mc = Minecraft.getInstance();
        final Frustum f = new Frustum(new Matrix4f().rotation(c.rotation().conjugate(new Quaternionf())), mc.gameRenderer.getProjectionMatrix(Math.max(mc.options.fov().get(), 90)));
        f.prepare(at.x, at.y, at.z);
        return f.isVisible(door.box());
    }

    /**
     * The window's own picture is empty and bound again afterwards.
     *
     * @param door    the one that is looked through, in the world the player is in
     * @param arrival where it leads
     * @param c       the camera as it will stand in this picture
     */
    void draw(final Beyond beyond, final Doorway door, final Doorway.Arrival arrival, final DeltaTracker t, final float part, final Camera c) {
        final Minecraft mc = Minecraft.getInstance();
        final Vec3 at = c.getPosition();
        to = arrival;
        eye = door.through(at, to);
        sill = door.through(new Vec3(door.sill().x, at.y, door.sill().z), to);
        yaw = door.through(c.getYRot(), to);
        pitch = c.getXRot();
        roll = c.getRoll();
        distance = -door.place(at).ahead();
        cutting = distance >= AT_THE_DOOR && packs.inUse() && cut.isThere();
        lens = null;
        final LocalPlayer here = mc.player;
        final RenderTarget own = mc.getMainRenderTarget();
        final int wide = Math.max(1, Math.round(own.width * beyond.fineness())), high = Math.max(1, Math.round(own.height * beyond.fineness()));
        final boolean first = picture == null, other = first || picture.width != wide || picture.height != high;
        if (first) picture = new TextureTarget(wide, high, true, Minecraft.ON_OSX);
        else if (other) picture.resize(wide, high, Minecraft.ON_OSX);
        if (other) picture.setFilterMode(wide == own.width && high == own.height ? GlConst.GL_NEAREST : GlConst.GL_LINEAR);
        beyond.lookInto(() -> {
            if (other) mc.levelRenderer.resize(wide, high);
            final LocalPlayer there = mc.player;
            Crossing.sway(here, there, c.getPartialTickTime());
            // what tilts or twists the view of the one over there is not seen by the one who stands here, or the land would not fit the door
            final int hurt = there.hurtTime, dead = there.deathTime;
            final float spins = there.spinningEffectIntensity, span = there.oSpinningEffectIntensity;
            there.hurtTime = 0;
            there.deathTime = NOT_DEAD;
            there.spinningEffectIntensity = here.spinningEffectIntensity;
            there.oSpinningEffectIntensity = here.oSpinningEffectIntensity;
            final boolean cull = mc.smartCull;
            drawing = this;
            try {
                drawInto(picture);
                picture.bindWrite(true);
                mc.gameRenderer.setRenderHand(false);
                mc.gameRenderer.setRenderBlockOutline(false);
                // the eye may lie in solid ground behind the door, from where the game would take the land for hidden
                mc.smartCull = false;
                portals.before(part);
                mc.gameRenderer.renderLevel(t);
                portals.after();
                mc.levelRenderer.doEntityOutline();
                if (distance > 0 && lens != null) {
                    picture.bindWrite(true);
                    Rock.draw(lens, view, eye, distance, door, to);
                }
            } finally {
                drawing = null;
                there.hurtTime = hurt;
                there.deathTime = dead;
                there.spinningEffectIntensity = spins;
                there.oSpinningEffectIntensity = span;
                mc.smartCull = cull;
                mc.gameRenderer.setRenderHand(true);
                mc.gameRenderer.setRenderBlockOutline(true);
                drawInto(own);
            }
        });
        own.bindWrite(true);
        RenderSystem.clear(GlConst.GL_COLOR_BUFFER_BIT | GlConst.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
    }

    // ---------------------------------------------------------------- asked by the hooks

    public static void landAnew(final LevelRenderer r) {
        anew = r;
    }

    public static boolean isDrawing() {
        return drawing != null;
    }

    public static Vec3 eye() {
        return drawing.eye;
    }

    public static float yaw() {
        return drawing.yaw;
    }

    public static float pitch() {
        return drawing.pitch;
    }

    public static float roll() {
        return drawing.roll;
    }

    /** Whether the view is under water is decided just behind the door and not at the eye. */
    public static boolean asksForWater() {
        return drawing != null && !drawing.askingForWater && drawing.distance > 0.05;
    }

    public static void askingForWater(final boolean b) {
        drawing.askingForWater = b;
    }

    public static Vec3 behindTheDoor() {
        return drawing.sill;
    }

    /** Whether this is the picture itself, and not one inside a portal that is seen in it. */
    private static boolean cuts() {
        return drawing != null && drawing.cutting && !drawing.portals.insideAPortal();
    }

    /** Round each layer of the land. {@code view} turns places about the camera into the picture's. */
    public static void beforeLand(final Matrix4f view) {
        if (cuts()) drawing.cut.begin(drawing.to.at(), Doorway.ahead(drawing.to.yaw()), view);
    }

    public static void afterLand() {
        if (cuts()) drawing.cut.end();
    }

    /** Only land is cut, so what else stands wholly before the door over there is left out. It keeps its shadow. */
    public static boolean leavesOut(final AABB box) {
        return cuts() && drawing.to.isBefore(box) && !drawing.packs.inShadow();
    }

    /**
     * What lies between the eye and the door over there must not be drawn, so the near plane is laid into the door (Lengyel's
     * oblique near plane). The matrix may hold the sway of the view, hence the general form. It is changed in place.
     */
    public static Matrix4f clip(final Matrix4f p, final Camera c) {
        final Sight s = drawing;
        if (s == null) return p;
        if (s.lens == null && !s.portals.insideAPortal()) {
            s.lens = new Matrix4f(p);
            s.view = new Matrix4f().rotation(c.rotation().conjugate(new Quaternionf()));
        }
        if (s.distance < AT_THE_DOOR || s.cutting) return p;
        final Vector3f n = Doorway.ahead(s.to.yaw()).toVector3f();
        c.rotation().conjugate(new Quaternionf()).transform(n);
        final Vector4f plane = new Vector4f(n.x, n.y, n.z, (float) -s.distance);
        final Matrix4f back = p.invert(new Matrix4f());
        final Vector4f clip = back.transpose(new Matrix4f()).transform(new Vector4f(plane));
        final Vector4f far = back.transform(new Vector4f(Math.signum(clip.x), Math.signum(clip.y), 1, 1));
        final float k = 2 / plane.dot(far);
        p.m02(plane.x * k - p.m03());
        p.m12(plane.y * k - p.m13());
        p.m22(plane.z * k - p.m23());
        p.m32(plane.w * k - p.m33());
        return p;
    }
}
