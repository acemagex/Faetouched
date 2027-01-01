package dev.acemagex.wicket.client.doorway;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.logging.LogUtils;
import dev.acemagex.wicket.client.door.Beyond;
import dev.acemagex.wicket.doorway.Doorway;
import dev.acemagex.wicket.doorway.FreeDoor;
import dev.acemagex.wicket.doorway.Passing;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.Util;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.jetbrains.annotations.Nullable;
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

    void forget() {
        shown.clear();
        passing = new Passing();
        last = 0;
        hall = 0;
        if (sight != null) sight.forget();
    }

    /** In the world's picture: the stones among the game's own blocks, the opening when the pane says so. */
    void draw(final RenderLevelStageEvent e) {
        final ClientLevel level = Minecraft.getInstance().level;
        final boolean stones = e.getStage() == RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES, openings = pane.isTheMoment(e.getStage());
        if (last == 0 || shown.isEmpty() || level == null || !stones && !openings || Sight.isDrawing() || portals != null && portals.insideAPortal()) return;
        final Vec3 eye = e.getCamera().getPosition();
        final List<Shown> seen = shown.values().stream().filter(d -> !d.look.isGone() && d.door.sill().closerThan(eye, FAR) && e.getFrustum().isVisible(d.door.box().inflate(1))).toList();
        if (seen.isEmpty()) return;
        if (stones) seen.forEach(d -> frame.draw(level, eye, d.door, d.look.there(), d.look.size()));
        if (openings) Pane.plainly(e, () -> seen.forEach(d -> pane.draw(d.door, e.getModelViewMatrix(), eye, through(d, eye), Pane.Light.NONE, d.look.there(), d.look.size())));
    }

    /** What is seen in it: the hall, also for as long as the door shrinks after the castle was let go, or null for mist. */
    @Nullable private RenderTarget through(final Shown d, final Vec3 eye) {
        final boolean before = d.door.place(eye).ahead() <= d.door.deep();
        return d.own && before && sight != null && hall != 0 && last - hall < STALE ? sight.picture() : null;
    }
}
