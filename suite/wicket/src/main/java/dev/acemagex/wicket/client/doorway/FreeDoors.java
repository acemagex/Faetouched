package dev.acemagex.wicket.client.doorway;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.logging.LogUtils;
import dev.acemagex.wicket.client.door.Beyond;
import dev.acemagex.wicket.client.flight.Plates;
import dev.acemagex.wicket.doorway.Doorway;
import dev.acemagex.wicket.doorway.FreeDoor;
import dev.acemagex.wicket.doorway.Passing;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.Util;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.slf4j.Logger;

/**
 * The doors that stand free in the world the player is in, each where somebody came out of their castle. Whoever came by it sees
 * the hall through their own one and may walk back into it. In everybody else's there is mist, and from behind in one's own too.
 * Which doors stand there, and until when, is asked of {@link Beyond}.
 */
final class FreeDoors {

    private static final Logger LOG = LogUtils.getLogger();
    /** Nobody makes out a door from farther away, in blocks. */
    private static final double FAR = 96;
    /** A picture of the hall older than this many nanoseconds shows it from somewhere else. */
    private static final long STALE = 500_000_000;
    /** The castle's door, for somebody who comes back. */
    private static final Doorway.Arrival HALL = new Doorway.Arrival(Doorway.CASTLE.sill(), Doorway.CASTLE.yaw() + 180);

    private final Beyond beyond;
    /** Null if nothing can be seen through a door in this run. */
    @Nullable private final Sight sight;
    @Nullable private final Portals portals;
    private final Pane pane;
    private final Frame frame = new Frame();
    private final Map<Integer, Shown> shown = new HashMap<>();
    /** Of this picture, and of no other that is drawn on the way to it. */
    final Plates plates = new Plates();
    private Passing passing = new Passing();
    /** When the last picture was drawn with a door in it, and the last one of the hall; 0 for never. */
    private long last, hall;
    private boolean looked;

    /** One of them, and how it looks. */
    private static final class Shown {

        private final FreeDoor look;
        /** As for somebody who walks back through it. */
        private Doorway door;
        private boolean own;

        Shown(final FreeDoor look) {
            this.look = look;
        }
    }

    FreeDoors(final Beyond beyond, @Nullable final Sight sight, @Nullable final Portals portals, final Pane pane) {
        this.beyond = beyond;
        this.sight = sight;
        this.portals = portals;
        this.pane = pane;
    }

    /** Once a tick in the castle: its door is the one that will stand over there. */
    void inCastle(final ClientLevel castle) {
        if (!looked) looked = frame.look(castle);
    }

    void outOfCastle() {
        looked = false;
    }

    private static Doorway back(final Beyond.Standing s) {
        final Doorway c = Doorway.CASTLE;
        return new Doorway(s.sill(), s.yaw() + 180, c.wide(), c.high(), c.deep());
    }

    /** Just before a picture of a world is drawn. True if the player has gone back into the castle. */
    boolean beforeThePicture(final DeltaTracker t) {
        plates.drop();
        final Minecraft mc = Minecraft.getInstance();
        final float part = t.getGameTimeDeltaPartialTick(true);
        final List<Beyond.Standing> standing = mc.level == null || mc.player == null ? List.of() : beyond.standing(part);
        if (standing.isEmpty()) {
            if (last != 0) forget();
            return false;
        }
        final long now = Util.getNanos();
        final double seconds = last == 0 ? 0 : (now - last) / 1e9;
        last = now;
        final Camera c = Sight.camera(part);
        final Set<Integer> ids = new HashSet<>();
        Shown mine = null;
        for (final Beyond.Standing s : standing) {
            ids.add(s.id());
            final Doorway door = back(s);
            final Shown d = shown.computeIfAbsent(s.id(), id -> {
                final FreeDoor look = new FreeDoor(s.goes(), (now - s.since()) / 1e9);
                // whoever stepped through backwards has the hall before their eyes
                if (s.own() && !s.goes() && beyond.castle() != null && Sight.inView(door, c)) look.whole();
                return new Shown(look);
            });
            d.door = door;
            d.own = s.own();
            d.look.step(s.goes(), seconds);
            if (s.own()) mine = d;
        }
        shown.keySet().retainAll(ids);
        return mine != null && sight != null && own(mc, mine, t, part, c, now);
    }

    /** The one that the player came by: the hall behind it, and the way back. */
    private boolean own(final Minecraft mc, final Shown mine, final DeltaTracker t, final float part, final Camera c, final long now) {
        final Beyond.View castle = beyond.castle();
        if (castle == null) {
            passing = new Passing();
            return false;
        }
        sight.renew(beyond);
        // with a screen open nobody walks: whoever is pushed through then has only gone round the door
        if (passing.through(mine.door, mine.door.place(mc.player.getEyePosition(part))) && mc.screen == null && beyond.mayGoBack()) {
            LOG.info("Wicket: the player goes back through the door");
            final Doorway from = mine.door;
            beyond.goBack((here, there) -> Crossing.back(from, HALL, portals, here, there));
            forget();
            return true;
        }
        if (mine.look.isGone() || !Sight.inView(mine.door, c)) return false;
        sight.draw(beyond, mine.door, HALL, t, part, c);
        hall = now;
        return false;
    }

    boolean keepsPlates(final Level land) {
        return last != 0 && !shown.isEmpty() && land == Minecraft.getInstance().level && !Sight.isDrawing() && !pane.inShadow() && (portals == null || !portals.insideAPortal());
    }

    void forget() {
        shown.clear();
        passing = new Passing();
        last = 0;
        hall = 0;
        if (sight != null) sight.forget();
    }

    /** In the world's picture: the stones among the game's own blocks, the opening when the pane says so, and one that fades in at the very end. */
    void draw(final RenderLevelStageEvent e) {
        final ClientLevel level = Minecraft.getInstance().level;
        final boolean stones = e.getStage() == RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES, end = e.getStage() == RenderLevelStageEvent.Stage.AFTER_LEVEL;
        if (last == 0 || shown.isEmpty() || level == null || !stones && !end || Sight.isDrawing() || portals != null && portals.insideAPortal()) return;
        final Vec3 eye = e.getCamera().getPosition();
        final List<Shown> seen = shown.values().stream().filter(d -> !d.look.isGone() && d.door.sill().closerThan(eye, FAR) && e.getFrustum().isVisible(d.door.box().inflate(1))).toList();
        if (seen.isEmpty()) return;
        final List<Shown> whole = seen.stream().filter(d -> d.look.there() == 1).toList();
        if (stones) whole.forEach(d -> frame.draw(level, eye, d.door, d.look.size()));
        final boolean openings = pane.isTheMoment(e.getStage());
        Pane.plainly(e.getProjectionMatrix(), () -> {
            if (end) seen.stream().filter(d -> d.look.there() < 1).forEach(d -> faintly(level, e.getModelViewMatrix(), eye, d));
            // the stones appear in a pack's light all at once, so they come in under those that were there before
            if (end && pane.inAPack()) whole.stream().filter(d -> d.look.plain() > 0).forEach(d -> once(() -> plain(level, e.getModelViewMatrix(), eye, d)));
            if (openings) whole.forEach(d -> opening(level, e.getModelViewMatrix(), eye, d));
        });
    }

    /**
     * One that fades in, over the finished picture. Among the world's own blocks a shader pack would lose what can be seen through,
     * and water or a cloud behind it would be missing in it.
     */
    private void faintly(final ClientLevel level, final Matrix4f view, final Vec3 eye, final Shown d) {
        once(() -> {
            plain(level, view, eye, d);
            opening(level, view, eye, d);
        });
    }

    /** Draws it with each point covered by only the nearest of it, so that no stone shows through another. */
    private static void once(final Runnable drawing) {
        RenderSystem.colorMask(false, false, false, false);
        drawing.run();
        RenderSystem.colorMask(true, true, true, true);
        drawing.run();
    }

    private void plain(final ClientLevel level, final Matrix4f view, final Vec3 eye, final Shown d) {
        frame.plain(level, view, eye, d.door, d.look.plain(), d.look.size(), pane.stones());
    }

    private void opening(final ClientLevel level, final Matrix4f view, final Vec3 eye, final Shown d) {
        pane.draw(d.door, view, eye, through(d, eye), d.look.there(), d.look.size(), mist(level, d.door));
        plates.before(view, outline(d, view, eye), d.look.there());
    }

    /** The side of the opening that the eye looks into, or none for an eye in the doorway itself. */
    private static List<Vector3f> outline(final Shown d, final Matrix4f view, final Vec3 eye) {
        final Doorway o = d.door;
        final double ahead = o.place(eye).ahead(), z = ahead < 0 ? 0 : o.deep(), r = o.wide() / 2;
        if (ahead >= 0 && ahead <= o.deep()) return List.of();
        return Stream.of(o.point(-r, 0, z), o.point(r, 0, z), o.point(r, o.high(), z), o.point(-r, o.high(), z))
                .map(c -> view.transformPosition(o.middle().lerp(c, d.look.size()).subtract(eye).toVector3f())).toList();
    }

    /** By the light where the stones take theirs from. */
    private static double mist(final ClientLevel level, final Doorway door) {
        final BlockPos before = BlockPos.containing(door.point(0, 1, 0));
        final DimensionType in = level.dimensionType();
        // the game keeps a fifth of the sky's light at night
        final double day = (level.getSkyDarken(1) - 0.2) / 0.8;
        return FreeDoor.mist(LightTexture.getBrightness(in, level.getBrightness(LightLayer.BLOCK, before)), LightTexture.getBrightness(in, level.getBrightness(LightLayer.SKY, before)) * day);
    }

    /** What is seen in it: the hall, also for as long as the door shrinks after the castle was let go, or null for mist. */
    @Nullable private RenderTarget through(final Shown d, final Vec3 eye) {
        final boolean before = d.door.place(eye).ahead() <= d.door.deep();
        return d.own && before && sight != null && hall != 0 && last - hall < STALE ? sight.picture() : null;
    }
}
