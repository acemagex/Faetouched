package lobbydoor;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.ClientHooks;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector4f;

/**
 * The doorway. It stands in the lobby's back wall: its sill at (0, FLOOR, PLANE), two blocks wide and three high, and the
 * player comes towards it from larger z. On the save's side it stands upright through the player's own eye, facing the way the
 * player faced when they left, so that a step through it ends where that player stands.
 */
public final class Door {
    static final double FLOOR = 101, PLANE = 0.5, HALF = 1, HEIGHT = 3, DEEP = 0.45; // the lobby's own backing begins half a block behind the plane
    private static final AABB OPENING = new AABB(-HALF, FLOOR, PLANE - DEEP, HALF, FLOOR + HEIGHT, PLANE);

    static ShaderInstance shader;
    private static RenderTarget picture;
    /** True while the save's picture is being drawn. */
    private static boolean drawing, askingForWater;
    private static Vec3 eye = Vec3.ZERO, seenFrom = Vec3.ZERO;
    private static float yaw, pitch, roll;
    private static double distance;
    /** Where the save's player stood when the door was opened. */
    private static Vec3 arrival;
    private static float arrivalYaw;
    private static long openSince;
    private static double lastZ = Double.NaN;
    /** Rest of a step that the save's land did not leave room for; the view makes it up in a quarter of a second. */
    private static Vec3 rest = Vec3.ZERO;
    private static long restSince;

    static boolean inView, clipped = true;
    /** The trial's: cross at the next picture from where the player stands. */
    static boolean crossNow;
    static int drawn, crossed;
    static long drawNanos;

    private Door() {}

    // ---------------------------------------------------------------- the two sides

    private static Vec3 forward() { double r = Math.toRadians(arrivalYaw); return new Vec3(-Math.sin(r), 0, Math.cos(r)); }
    private static Vec3 right() { double r = Math.toRadians(arrivalYaw); return new Vec3(-Math.cos(r), 0, -Math.sin(r)); }
    /** The lobby looks through the door towards -z, so its right hand is +x. */
    private static Vec3 turned(double x, double y, double z) { return right().scale(x).add(0, y, 0).add(forward().scale(-z)); }
    static Vec3 toSave(Vec3 lobby) { return arrival.add(turned(lobby.x, lobby.y - FLOOR, lobby.z - PLANE)); }
    static float yawInSave(float lobbyYaw) { return lobbyYaw - 180 + arrivalYaw; }

    private static boolean open() { return Sessions.back != null && Sessions.back.server != null && SaveOpener.stage.ordinal() >= SaveOpener.Stage.JOINED.ordinal() && SaveOpener.stage != SaveOpener.Stage.CLOSING && SaveOpener.lost == null; }
    static boolean passable() { return open() && SaveOpener.stage == SaveOpener.Stage.READY && openSince != 0 && System.nanoTime() - openSince > 1_500_000_000L; }

    // ---------------------------------------------------------------- before each picture of the game

    static void beforeFrame(DeltaTracker t) {
        if (!open()) { arrival = null; openSince = 0; lastZ = Double.NaN; inView = false; return; }
        Minecraft mc = Sessions.mc;
        LocalPlayer there = Sessions.playerOf(Sessions.back);
        if (there == null || mc.player == null || mc.level == null) return;
        if (arrival == null || SaveOpener.stage != SaveOpener.Stage.READY) { arrival = there.position(); arrivalYaw = there.getYRot(); }
        if (openSince == 0 && SaveOpener.stage == SaveOpener.Stage.READY) openSince = System.nanoTime();

        float part = t.getGameTimeDeltaPartialTick(true);
        Camera c = mc.gameRenderer.getMainCamera();
        c.setup(mc.level, mc.getCameraEntity() == null ? mc.player : mc.getCameraEntity(), !mc.options.getCameraType().isFirstPerson(), mc.options.getCameraType().isMirrored(), part);
        Vec3 at = c.getPosition();
        boolean through = lastZ > PLANE && at.z <= PLANE && Math.abs(at.x) < HALF && at.y > FLOOR && at.y < FLOOR + HEIGHT;
        if (passable() && (through || crossNow)) { crossNow = false; cross(at); return; }
        lastZ = at.z;

        Frustum f = new Frustum(new Matrix4f().rotation(c.rotation().conjugate(new Quaternionf())), mc.gameRenderer.getProjectionMatrix(Math.max(mc.options.fov().get(), 90)));
        f.prepare(at.x, at.y, at.z);
        inView = at.z > PLANE && f.isVisible(OPENING);
        if (inView || SaveOpener.stage != SaveOpener.Stage.READY) draw(t, part, c, at);
    }

    private static void draw(DeltaTracker t, float part, Camera c, Vec3 at) {
        Minecraft mc = Sessions.mc;
        long begun = System.nanoTime();
        eye = toSave(at);
        seenFrom = toSave(new Vec3(0, at.y, PLANE));
        yaw = yawInSave(c.getYRot());
        pitch = c.getXRot();
        roll = c.getRoll();
        distance = at.z - PLANE;
        LocalPlayer here = mc.player;
        RenderTarget own = mc.getMainRenderTarget();
        if (picture == null) { picture = new TextureTarget(own.width, own.height, true, Minecraft.ON_OSX); }
        boolean other = picture.width != own.width || picture.height != own.height;
        if (other) picture.resize(own.width, own.height, Minecraft.ON_OSX);
        Sessions.in(Sessions.back, () -> {
            if (other) mc.levelRenderer.resize(own.width, own.height);
            sway(here, mc.player);
            boolean cull = mc.smartCull;
            drawing = true;
            try {
                Portals.drawInto(picture);
                picture.bindWrite(true);
                mc.gameRenderer.setRenderHand(false);
                mc.gameRenderer.setRenderBlockOutline(false);
                mc.smartCull = false; // the eye may lie in solid ground behind the door, from where the game would take the land for hidden
                Portals.before(part);
                mc.gameRenderer.renderLevel(t);
                Portals.after();
                mc.levelRenderer.doEntityOutline();
            } finally {
                drawing = false;
                mc.smartCull = cull;
                mc.gameRenderer.setRenderHand(true);
                mc.gameRenderer.setRenderBlockOutline(true);
                Portals.drawInto(own);
            }
        });
        own.bindWrite(true);
        RenderSystem.clear(16640, Minecraft.ON_OSX);
        drawn++;
        drawNanos += System.nanoTime() - begun;
    }

    /** The view sways with the steps of the one who walks, on both sides of the door alike. */
    private static void sway(LocalPlayer from, LocalPlayer to) {
        to.walkDist = from.walkDist;
        to.walkDistO = from.walkDistO;
        to.bob = from.bob;
        to.oBob = from.oBob;
    }

    // ---------------------------------------------------------------- called from the mixins while the save is drawn

    public static boolean isDrawing() { return drawing; }
    public static boolean asksForWater() { return drawing && !askingForWater && distance > 0.05; }
    public static void askingForWater(boolean b) { askingForWater = b; }
    /** The place just behind the door: whether the view is under water is decided there, not at the eye. */
    public static Vec3 behindTheDoor() { return seenFrom; }
    public static Vec3 eye() { return eye; }
    public static float yaw() { return yaw; }
    public static float pitch() { return pitch; }
    public static float roll() { return roll; }

    /** What the view still has to make up after the crossing. */
    public static Vec3 rest() {
        if (rest == Vec3.ZERO) return rest;
        double k = (System.nanoTime() - restSince) / 250e6;
        if (k >= 1) return rest = Vec3.ZERO;
        return rest.scale(1 - k * k * (3 - 2 * k));
    }

    /**
     * Whatever lies between the eye and the door on the save's side must not be drawn, so the near plane is laid into the door
     * (Lengyel's oblique near plane). The matrix may hold the sway of the view, hence the general form.
     */
    public static Matrix4f clip(Matrix4f p, Camera c) {
        if (!drawing || !clipped || distance < 0.1) return p;
        Vector3f n = forward().toVector3f();
        c.rotation().conjugate(new Quaternionf()).transform(n);
        Vector4f plane = new Vector4f(n.x, n.y, n.z, (float) -distance);
        Matrix4f back = p.invert(new Matrix4f());
        Vector4f clip = back.transpose(new Matrix4f()).transform(new Vector4f(plane));
        Vector4f far = back.transform(new Vector4f(Math.signum(clip.x), Math.signum(clip.y), 1, 1));
        float k = 2 / plane.dot(far);
        p.m02(plane.x * k - p.m03());
        p.m12(plane.y * k - p.m13());
        p.m22(plane.z * k - p.m23());
        p.m32(plane.w * k - p.m33());
        return p;
    }

    // ---------------------------------------------------------------- the picture in the doorway

    static void drawInLobby(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES || drawing || arrival == null || picture == null || Sessions.back == null || Portals.insideAPortal()) return;
        double veil = openSince == 0 ? 1 : 1 - (System.nanoTime() - openSince) / 1.5e9;
        Vec3 at = e.getCamera().getPosition();
        if (at.z < PLANE - DEEP) return;
        Matrix4fStack stack = RenderSystem.getModelViewStack();
        stack.pushMatrix();
        stack.identity();
        RenderSystem.applyModelViewMatrix();
        RenderSystem.backupProjectionMatrix();
        RenderSystem.setProjectionMatrix(e.getProjectionMatrix(), VertexSorting.DISTANCE_TO_ORIGIN);
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        RenderSystem.disableCull();
        RenderSystem.disableBlend();
        RenderSystem.enablePolygonOffset();
        RenderSystem.polygonOffset(-1, -10); // its sides lie on the stones of the doorway
        RenderSystem.setShader(() -> shader);
        RenderSystem.setShaderTexture(0, picture.getColorTextureId());
        BufferUploader.drawWithShader(box(e.getModelViewMatrix(), at, DefaultVertexFormat.POSITION, 0).buildOrThrow());
        RenderSystem.polygonOffset(0, 0);
        RenderSystem.disablePolygonOffset();
        if (veil > 0) {
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableDepthTest();
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
            BufferUploader.drawWithShader(front(e.getModelViewMatrix(), at, (float) veil).buildOrThrow());
            RenderSystem.enableDepthTest();
            RenderSystem.disableBlend();
        }
        RenderSystem.enableCull();
        RenderSystem.restoreProjectionMatrix();
        stack.popMatrix();
        RenderSystem.applyModelViewMatrix();
    }

    /** The far wall, floor, ceiling and sides of a shallow box behind the door's plane, so that an eye right at the plane still sees it. */
    private static BufferBuilder box(Matrix4f view, Vec3 at, VertexFormat f, float unused) {
        BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, f);
        double l = -HALF, r = HALF, d = FLOOR, u = FLOOR + HEIGHT, n = PLANE, k = PLANE - DEEP;
        double[][] q = {
                {l, d, k}, {r, d, k}, {r, u, k}, {l, u, k},
                {l, d, n}, {r, d, n}, {r, d, k}, {l, d, k},
                {l, u, n}, {r, u, n}, {r, u, k}, {l, u, k},
                {l, d, n}, {l, d, k}, {l, u, k}, {l, u, n},
                {r, d, n}, {r, d, k}, {r, u, k}, {r, u, n}};
        for (double[] v : q) { Vector3f p = place(view, at, v[0], v[1], v[2]); b.addVertex(p.x, p.y, p.z); }
        return b;
    }

    private static BufferBuilder front(Matrix4f view, Vec3 at, float alpha) {
        BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        float w = (float) (0.85 + 0.1 * Math.sin(System.nanoTime() / 6e8));
        double[][] q = {{-HALF, FLOOR}, {HALF, FLOOR}, {HALF, FLOOR + HEIGHT}, {-HALF, FLOOR + HEIGHT}};
        for (double[] v : q) { Vector3f p = place(view, at, v[0], v[1], PLANE); b.addVertex(p.x, p.y, p.z).setColor(w * 0.68F, w * 0.76F, w, alpha); }
        return b;
    }

    private static Vector3f place(Matrix4f view, Vec3 at, double x, double y, double z) { return view.transformPosition(new Vector3f((float) (x - at.x), (float) (y - at.y), (float) (z - at.z))); }

    // ---------------------------------------------------------------- the crossing

    private static void cross(Vec3 at) {
        Minecraft mc = Sessions.mc;
        long begun = System.nanoTime();
        LocalPlayer here = mc.player;
        ClientHooks.firePlayerLogout(mc.gameMode, here);
        NeoForge.EVENT_BUS.post(new LevelEvent.Unload(mc.level));
        mc.getSoundManager().stop();
        long told = System.nanoTime();
        Session save = Sessions.back;
        Vec3 stood = arrival;
        Sessions.cross();

        LocalPlayer there = mc.player;
        Vec3 now = toSave(here.position()), before = toSave(new Vec3(here.xo, here.yo, here.zo)), motion = here.getDeltaMovement();
        // the save's player takes the step themself, so that no step ends in a wall
        there.move(MoverType.SELF, now.subtract(there.position()));
        Vec3 missing = now.subtract(there.position());
        Vec3 last = before.subtract(missing);
        there.xo = there.xOld = last.x;
        there.yo = there.yOld = last.y;
        there.zo = there.zOld = last.z;
        rest = missing.lengthSqr() < 1e-8 ? Vec3.ZERO : missing;
        restSince = System.nanoTime();
        there.setDeltaMovement(turned(motion.x, motion.y, motion.z));
        there.setYRot(yawInSave(here.getYRot()));
        there.setXRot(here.getXRot());
        there.yRotO = yawInSave(here.yRotO);
        there.xRotO = here.xRotO;
        there.yHeadRot = there.yHeadRotO = there.getYRot();
        there.yBodyRot = there.yBodyRotO = there.getYRot();
        there.yBob = yawInSave(here.yBob);
        there.yBobO = yawInSave(here.yBobO);
        there.xBob = here.xBob;
        there.xBobO = here.xBobO;
        there.input = here.input;
        there.setSprinting(here.isSprinting());
        sway(here, there);
        Portals.forgetTheStep();

        Screen waited = mc.screen;
        mc.screen = null;
        if (waited != null && !(waited instanceof ReceivingLevelScreen)) mc.setScreen(waited);
        long moved = System.nanoTime();
        int in = Held.release(save);
        mc.updateTitle();
        long end = System.nanoTime();
        crossed++;
        Out.line("crossing", "ms", ms(begun, end), "goodbyeMs", ms(begun, told), "swapAndPlaceMs", ms(told, moved), "helloMs", ms(moved, end), "heldForMods", in,
                "eye", at, "step", now.distanceTo(stood), "missing", missing.length(), "yaw", there.getYRot());
        lastZ = Double.NaN;
        inView = false;
        arrival = null;
        openSince = 0;
        SaveOpener.closeBack();
    }

    private static double ms(long a, long b) { return Mth.floor((b - a) / 1e4) / 100.0; }
}
