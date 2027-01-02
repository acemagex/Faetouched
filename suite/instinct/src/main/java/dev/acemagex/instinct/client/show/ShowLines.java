package dev.acemagex.instinct.client.show;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import dev.acemagex.instinct.client.tune.TuneClient;
import dev.acemagex.instinct.core.show.Pose;
import dev.acemagex.instinct.core.show.Shot;
import dev.acemagex.instinct.core.tune.Dial;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.joml.Vector3f;
import org.joml.Vector4f;

/**
 * The lines of the debug view, drawn once the level is finished, a shader pack's last pass included: solid where nothing is
 * before them, faint through what is. Each is a strip turned to the eye, as wide on the screen near and far, and drawn with the
 * game's plain colour shader, which no shader pack replaces.
 */
final class ShowLines {
    /** Half a line's width, as a share of the picture's height. */
    private static final double HALF = 0.0013;
    /** How much of a line's colour shows through what is before it. */
    private static final float FAINT = 0.22f;
    private static final int GL_DEPTH_TEST = 0x0B71;
    private static final int GL_LEQUAL = 0x0203;

    private static final int WAY = 0xFF33CCFF;
    private static final int GONE = 0xFF1F5566;
    private static final int LINE = 0xFFFFFFFF;
    private static final int LEAP = 0xFFFF66FF;
    private static final int GOAL = 0xFF44EE66;
    private static final int SHORT = 0xFFFF4444;
    private static final int STANDS = 0xFFFFE066;
    private static final int CROUCHES = 0xFFFF9933;
    private static final int BEHIND = 0xFFBB6622;
    private static final int KEEPS = 0xFF888888;
    private static final int PREY = 0xFFFF3333;
    private static final int HOME = 0xFFFFCC00;
    private static final int LAND = 0xFF55DD88;
    private static final int PLACE = 0xFFBB88FF;
    private static final int TURN = 0xFFFFAA33;
    /** The ways of going of one that finds its own way, beside walking; any other is a leap. */
    private static final int WADES = 0xFF4477FF;
    private static final int SWIMS = 0xFF33FFCC;
    private static final int UNDER = 0xFF8866FF;
    private static final int DROPS = 0xFFFF9933;
    private static final int CLIMBS = 0xFFFFE066;
    /** Where it makes for while it does not know yet whether a way leads there. */
    private static final int GUESSED = 0xFFFFCC55;
    /** Where one stood whom they had pinned, and one whom that one spoke of. */
    private static final int STOOD = 0xFFFFFFFF;
    private static final int OTHER = 0xFF999999;

    /** Steps of a ring round a creature, and of the edge of its land. */
    private static final int RING = 64;
    private static final int EDGE = 160;
    /** Blocks the ground may lie above or below its feet for a ring to follow it. */
    private static final double SLOPE = 12;
    /** Blocks looked down through a tree for the ground, at the most. */
    private static final int CROWN = 48;
    /** Ticks for which the edge of its land is kept as it was worked out. */
    private static final int KEPT = 40;

    private final ShowClient view;
    /** The player's own camera, as the frame began: Immersive Portals draws other views as whole levels in between. */
    @Nullable private Camera own;
    private Vec3 eye = Vec3.ZERO;
    private double wide;
    /** From a place beside the eye to where it is on the screen, as the level was last drawn; null before that. */
    @Nullable private Matrix4f onto;

    // the corners of this frame's strips, and one colour for every four
    private float[] corners = new float[4096];
    private int[] colours = new int[512];
    private int strips;
    private final ShowPlaces places = new ShowPlaces();

    // what is worked out of the land, kept for a while
    @Nullable private Moment ringsIn;
    private int ringsOf = -1;
    private long ringsAt;
    private final List<Vec3[]> rings = new ArrayList<>();
    private final List<Integer> ringColours = new ArrayList<>();
    private Shot.@Nullable Land edgeOf;
    private long edgeAt;
    private Vec3[] edge = {};
    /** The same of the area whose radius somebody tunes. */
    private Shot.@Nullable Land tunedOf;
    private long tunedAt;
    private Vec3[] tunedEdge = {};

    ShowLines(final ShowClient view) {
        this.view = view;
    }

    void frame() {
        own = Minecraft.getInstance().gameRenderer.getMainCamera();
        onto = null;
        view.cost.frame();
    }

    void forget() {
        onto = null;
        ringsOf = -1;
        ringsIn = null;
        edgeOf = null;
        places.forget();
    }

    void render(final RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL || own == null || event.getCamera() != own) return;
        final Moment is = view.moment();
        final TuneClient.Ring tuned = TuneClient.ring();
        if (is.shots().isEmpty() && tuned == null) {
            places.forget();
            return;
        }
        final long since = System.nanoTime();
        final Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.options.hideGui) return;
        eye = own.getPosition();
        onto = new Matrix4f(event.getProjectionMatrix()).mul(event.getModelViewMatrix());
        wide = HALF * 2 / event.getProjectionMatrix().m11();
        strips = 0;
        places.begin();
        final float part = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        for (final Map.Entry<Integer, Shot> e : is.shots().entrySet()) {
            final Pose who = is.pinned(e.getKey()) ? is.pose(e.getKey(), part) : null;
            if (who == null) continue;
            final Shot s = e.getValue();
            places.show(e.getKey(), s);
            for (final Shot.Track t : s.route()) track(t, feet(who));
            for (final Shot.Mate m : s.pack()) mate(is, m, part);
            if (s.sight() != null) sight(mc.level, is, e.getKey(), who, s.sight(), part, e.getKey() == view.focus());
        }
        if (is != view.live) stood(is);
        if (tuned != null) tuned(mc.level, is, tuned, part);
        if (places.end() | strips > 0) draw(mc, event);
        view.cost.add(since);
    }

    /** Where a place is on the screen, in parts of its width and height from the upper left; null for one behind the eye, or before a level was drawn. */
    @Nullable
    double[] at(final Vec3 place) {
        if (onto == null) return null;
        final Vector4f p = new Vector4f((float) (place.x - eye.x), (float) (place.y - eye.y), (float) (place.z - eye.z), 1).mul(onto);
        return p.w <= 0.05f ? null : new double[] {(p.x / p.w + 1) / 2, (1 - p.y / p.w) / 2, place.distanceTo(eye)};
    }

    // ---- the layers ----

    static Vec3 vec(final Shot.Point p) {
        return new Vec3(p.x(), p.y(), p.z());
    }

    static Vec3 feet(final Pose p) {
        return new Vec3(p.x(), p.y(), p.z());
    }

    /** The outline of each as it stood, with a line out of its eyes to where it was turned: the world itself stays as it is now. */
    private void stood(final Moment is) {
        final Set<Integer> all = new HashSet<>(is.shots().keySet());
        for (final Shot s : is.shots().values()) {
            for (final Shot.Mate m : s.pack()) all.add(m.entity());
            if (s.sight() != null) all.add(s.sight().prey());
        }
        for (final int id : all) {
            final Pose p = is.pose(id, 1);
            if (p == null) continue;
            final int colour = is.pinned(id) ? STOOD : OTHER;
            final double w = p.wide() / 2;
            final Vec3 up = new Vec3(0, p.high(), 0);
            final Vec3[] foot = {feet(p).add(-w, 0, -w), feet(p).add(w, 0, -w), feet(p).add(w, 0, w), feet(p).add(-w, 0, w)};
            for (int i = 0; i < 4; i++) {
                line(foot[i], foot[(i + 1) % 4], colour);
                line(foot[i].add(up), foot[(i + 1) % 4].add(up), colour);
                line(foot[i], foot[i].add(up), colour);
            }
            final double turn = Math.toRadians(p.yaw());
            final Vec3 eyes = feet(p).add(0, p.eye(), 0);
            line(eyes, eyes.add(-Math.sin(turn) * (w + 0.6), 0, Math.cos(turn) * (w + 0.6)), colour);
        }
    }

    private void track(final Shot.Track t, final Vec3 who) {
        final List<Vec3> p = new ArrayList<>();
        for (final Shot.Point q : t.points()) p.add(vec(q).add(0, 0.1, 0));
        if (t.kind() == Shot.CROSSING && p.size() == 2) {
            arc(p.get(0), p.get(1), LEAP, !t.reaches());
            post(p.get(1), 0.6, LEAP);
            return;
        }
        if (t.kind() == Shot.OWN || t.kind() == Shot.GUESS) {
            own(t, p, who.add(0, 0.1, 0));
            return;
        }
        final int colour = t.kind() == Shot.STRAIGHT ? LINE : WAY;
        for (int i = 1; i < p.size(); i++) if (i != t.at()) line(p.get(i - 1), p.get(i), i < t.at() ? GONE : colour);
        if (t.at() > 0 && t.at() < p.size()) line(p.get(t.at() - 1), who.add(0, 0.1, 0), GONE);
        if (t.at() < p.size()) {
            line(who.add(0, 0.1, 0), p.get(t.at()), colour);
            for (int i = t.at(); i < p.size(); i++) cross(p.get(i), i == t.at() ? 0.3 : 0.12, colour);
        }
        if (t.goal() == null) return;
        final Vec3 goal = vec(t.goal()).add(0, 0.1, 0);
        post(goal, 1.5, t.reaches() ? GOAL : SHORT);
        if (!t.reaches() && !p.isEmpty()) dashed(p.get(p.size() - 1), goal, SHORT);
    }

    /** One stretch of a way that it found itself, in the colour of how it goes there; dashed while it is only the best so far. */
    private void own(final Shot.Track t, final List<Vec3> p, final Vec3 who) {
        final boolean guess = t.kind() == Shot.GUESS;
        final int colour = way(t.word());
        for (int i = 1; i < p.size(); i++) if (i != t.at()) piece(p.get(i - 1), p.get(i), i < t.at() ? GONE : colour, guess);
        if (t.at() > 0 && t.at() < p.size()) { // the one that it is on
            line(p.get(t.at() - 1), who, GONE);
            piece(who, p.get(t.at()), colour, guess);
            cross(p.get(t.at()), 0.3, colour);
        }
        if (t.goal() == null) return;
        final Vec3 goal = vec(t.goal()).add(0, 0.1, 0);
        post(goal, 1.5, t.reaches() ? GOAL : guess ? GUESSED : SHORT);
        if (!t.reaches() && !guess) dashed(p.isEmpty() ? who : p.get(p.size() - 1), goal, SHORT);
    }

    private void piece(final Vec3 from, final Vec3 to, final int colour, final boolean dashed) {
        if (dashed) dashed(from, to, colour);
        else line(from, to, colour);
    }

    static int way(final String word) {
        return switch (word) {
            case "walk" -> WAY;
            case "wade" -> WADES;
            case "swim" -> SWIMS;
            case "under" -> UNDER;
            case "drop", "down" -> DROPS;
            case "climb" -> CLIMBS;
            default -> LEAP;
        };
    }

    static int turn(final int turn) {
        return turn == Shot.STRIKES ? PREY : turn == Shot.GIVEN ? TURN : PLACE;
    }

    private void mate(final Moment is, final Shot.Mate m, final float part) {
        final Pose who = m.to() == null ? null : is.pose(m.entity(), part);
        if (who == null) return;
        final Vec3 to = vec(m.to()).add(0, 0.1, 0);
        dashed(feet(who).add(0, who.high() / 2, 0), to, turn(m.turn()));
        post(to, 1, turn(m.turn()));
    }

    private void sight(final ClientLevel level, final Moment is, final int creature, final Pose who, final Shot.Sight s, final float part, final boolean whole) {
        final Pose prey = s.prey() < 0 ? null : is.pose(s.prey(), part);
        if (prey != null) line(feet(who).add(0, who.eye(), 0), feet(prey).add(0, prey.high() / 2, 0), PREY);
        if (!whole) return; // the ranges of seven at once are a tangle
        final long now = is.time();
        if (ringsIn != is || ringsOf != creature || ringsAt != now) {
            final Pose at = is.pose(creature, 1);
            ringsIn = is;
            ringsOf = creature;
            ringsAt = now;
            rings.clear();
            ringColours.clear();
            for (final Shot.Eye e : s.eyes()) {
                ring(level, at, e.stands(), 0, 360, STANDS);
                ring(level, at, e.crouches(), -90, 90, CROUCHES);
                ring(level, at, e.behind(), 90, 270, BEHIND);
                if (e.keeps() > e.stands()) ring(level, at, e.keeps(), 0, 360, KEEPS);
            }
        }
        for (int i = 0; i < rings.size(); i++) strip(rings.get(i), ringColours.get(i));
        if (s.home() != null) post(vec(s.home()), 3, HOME);
        if (s.land() == null) return;
        if (!s.land().equals(edgeOf) || now - edgeAt >= KEPT || now < edgeAt) {
            edgeOf = s.land();
            edgeAt = now;
            edge = edge(level, s.land());
        }
        strip(edge, LAND);
    }

    /** The distance that somebody tunes, as it is while they drag it: round the creature, or the edge of its area. */
    private void tuned(final ClientLevel level, final Moment is, final TuneClient.Ring ring, final float part) {
        final Pose who = is.pose(ring.creature(), part);
        if (who == null || ring.radius() <= 0) return;
        if (!ring.how().equals(Dial.HOME)) {
            strip(ring.how().equals(Dial.BEHIND) ? around(level, who, ring.radius(), 90, 270) : around(level, who, ring.radius(), 0, 360), TuneClient.TURNED);
            return;
        }
        final Shot s = is.shots().get(ring.creature());
        if (s == null || s.sight() == null || s.sight().land() == null) return; // where its home is, is known with its senses alone
        final Shot.Land own = s.sight().land();
        final Shot.Land land = new Shot.Land(own.home(), ring.radius(), own.under(), own.free());
        final long now = is.time();
        if (!land.equals(tunedOf) || now - tunedAt >= KEPT || now < tunedAt) {
            tunedOf = land;
            tunedAt = now;
            tunedEdge = edge(level, land);
        }
        strip(tunedEdge, TuneClient.TURNED);
    }

    private void ring(final ClientLevel level, final Pose who, final double radius, final int from, final int to, final int colour) {
        if (radius <= 0) return;
        rings.add(around(level, who, radius, from, to));
        ringColours.add(colour);
    }

    /** Part of a ring round its feet, along the ground where that is near; degrees from where it faces. */
    private static Vec3[] around(final ClientLevel level, final Pose who, final double radius, final int from, final int to) {
        final int steps = RING * (to - from) / 360;
        final Vec3[] at = new Vec3[steps + 1];
        for (int i = 0; i <= steps; i++) {
            final double turn = Math.toRadians(who.yaw() + from + (double) (to - from) * i / steps);
            final double x = who.x() - Math.sin(turn) * radius;
            final double z = who.z() + Math.cos(turn) * radius;
            final double ground = ground(level, Mth.floor(x), Mth.floor(z));
            at[i] = new Vec3(x, (Math.abs(ground - who.y()) <= SLOPE ? ground : who.y()) + 0.15, z);
        }
        return at;
    }

    /** The top of the ground as it lies there now, leaves passed over: a client is sent no such map, only the one that counts them. */
    private static int ground(final ClientLevel level, final int x, final int z) {
        final int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
        final BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos(x, top - 1, z);
        while (at.getY() > level.getMinBuildHeight() && top - at.getY() < CROWN && !Heightmap.Types.MOTION_BLOCKING_NO_LEAVES.isOpaque().test(level.getBlockState(at))) at.move(0, -1, 0);
        return at.getY() + 1;
    }

    /** Where the ground leaves the sphere it keeps to; for one that lives beneath, the sphere's middle. */
    private static Vec3[] edge(final ClientLevel level, final Shot.Land land) {
        final Vec3 home = vec(land.home());
        final Vec3[] at = new Vec3[EDGE + 1];
        for (int i = 0; i <= EDGE; i++) {
            final double turn = Math.PI * 2 * i / EDGE;
            double r = land.radius();
            double y = home.y;
            for (int again = 0; again < 3 && !Double.isNaN(land.under()); again++) {
                final int x = Mth.floor(home.x + Math.cos(turn) * r);
                final int z = Mth.floor(home.z + Math.sin(turn) * r);
                if (!level.hasChunk(x >> 4, z >> 4)) break;
                y = ground(level, x, z);
                r = Math.sqrt(Math.max(0, land.radius() * land.radius() - (y - home.y) * (y - home.y)));
            }
            at[i] = new Vec3(home.x + Math.cos(turn) * r, y + 0.15, home.z + Math.sin(turn) * r);
        }
        return at;
    }

    // ---- shapes ----

    private void strip(final Vec3[] at, final int colour) {
        for (int i = 1; i < at.length; i++) line(at[i - 1], at[i], colour);
    }

    private void cross(final Vec3 at, final double half, final int colour) {
        line(at.add(-half, 0, 0), at.add(half, 0, 0), colour);
        line(at.add(0, 0, -half), at.add(0, 0, half), colour);
    }

    private void post(final Vec3 at, final double high, final int colour) {
        line(at, at.add(0, high, 0), colour);
        cross(at, 0.4, colour);
    }

    private void dashed(final Vec3 a, final Vec3 b, final int colour) {
        final double far = a.distanceTo(b);
        final int n = Mth.clamp((int) Math.ceil(far * 1.5), 1, 60);
        for (int i = 0; i < n; i++) line(a.lerp(b, (double) i / n), a.lerp(b, (i + 0.55) / n), colour);
    }

    private void arc(final Vec3 a, final Vec3 b, final int colour, final boolean dashed) {
        final double high = Math.max(1, a.distanceTo(b) * 0.25);
        final int n = 24;
        for (int i = 0; i < n; i++) if (!dashed || i % 2 == 0) line(bow(a, b, high, (double) i / n), bow(a, b, high, (i + 1.0) / n), colour);
    }

    private static Vec3 bow(final Vec3 a, final Vec3 b, final double high, final double part) {
        return a.lerp(b, part).add(0, 4 * high * part * (1 - part), 0);
    }

    /** A strip that shows its flat side to the eye. */
    private void line(final Vec3 from, final Vec3 to, final int colour) {
        final Vec3 a = from.subtract(eye);
        final Vec3 b = to.subtract(eye);
        final Vec3 way = b.subtract(a);
        final Vec3 atA = way.cross(a);
        final Vec3 atB = way.cross(b);
        if (way.lengthSqr() < 1e-8 || atA.lengthSqr() < 1e-10 || atB.lengthSqr() < 1e-10) return;
        final Vec3 sideA = atA.normalize().scale(wide * Math.max(1, a.length()));
        final Vec3 sideB = atB.normalize().scale(wide * Math.max(1, b.length()));
        if (strips == colours.length) {
            colours = Arrays.copyOf(colours, strips * 2);
            corners = Arrays.copyOf(corners, colours.length * 12);
        }
        if (corners.length < colours.length * 12) corners = Arrays.copyOf(corners, colours.length * 12);
        colours[strips] = colour;
        int i = strips++ * 12;
        for (final Vec3 p : new Vec3[] {a.subtract(sideA), a.add(sideA), b.add(sideB), b.subtract(sideB)}) {
            corners[i++] = (float) p.x;
            corners[i++] = (float) p.y;
            corners[i++] = (float) p.z;
        }
    }

    // ---- drawing ----

    private void draw(final Minecraft mc, final RenderLevelStageEvent event) {
        final Matrix4f projection = RenderSystem.getProjectionMatrix();
        final VertexSorting sorting = RenderSystem.getVertexSorting();
        final Matrix4fStack model = RenderSystem.getModelViewStack();
        final boolean tested = GlStateManager._getInteger(GL_DEPTH_TEST) != 0;
        model.pushMatrix();
        try {
            model.mul(event.getModelViewMatrix());
            RenderSystem.applyModelViewMatrix();
            RenderSystem.setProjectionMatrix(event.getProjectionMatrix(), VertexSorting.DISTANCE_TO_ORIGIN);
            mc.getMainRenderTarget().bindWrite(false);
            RenderSystem.depthMask(false);
            RenderSystem.disableCull();
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
            RenderSystem.disableDepthTest();
            RenderSystem.setShaderColor(1, 1, 1, FAINT);
            places.draw(eye, true);
            pour();
            RenderSystem.enableDepthTest();
            RenderSystem.depthFunc(GL_LEQUAL);
            RenderSystem.setShaderColor(1, 1, 1, 1);
            places.draw(eye, false);
            pour();
        } finally {
            RenderSystem.setShaderColor(1, 1, 1, 1);
            RenderSystem.disableBlend();
            RenderSystem.enableCull();
            RenderSystem.depthMask(true);
            if (!tested) RenderSystem.disableDepthTest();
            model.popMatrix();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.setProjectionMatrix(projection, sorting);
        }
    }

    private void pour() {
        if (strips == 0) return;
        final BufferBuilder to = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        final Vector3f p = new Vector3f();
        for (int i = 0; i < strips * 4; i++) {
            p.set(corners[i * 3], corners[i * 3 + 1], corners[i * 3 + 2]);
            to.addVertex(p.x, p.y, p.z).setColor(colours[i / 4]);
        }
        BufferUploader.drawWithShader(to.buildOrThrow());
    }
}
