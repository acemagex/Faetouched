package dev.acemagex.wicket.client.doorway;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.logging.LogUtils;
import dev.acemagex.wicket.Wicket;
import dev.acemagex.wicket.client.door.Beyond;
import dev.acemagex.wicket.client.newworld.Land;
import dev.acemagex.wicket.doorway.Doorway;
import dev.acemagex.wicket.doorway.Opening;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.Util;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.InterModProcessEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Matrix4f;
import org.slf4j.Logger;

/**
 * The castle's doorway as the player sees it: a night with stars while nothing is chosen, a whirl and gold while a world is on its way,
 * then that world itself, alive, and the step into it. What is chosen and how it comes is asked of {@link Beyond}.
 */
public final class Doorstep {

    private static final Logger LOG = LogUtils.getLogger();
    /** For the hook; null with the castle switched off. */
    private static FreeDoors names;

    private final Beyond beyond;
    private final Orbs orbs;
    /** Null if there can be no door in this run. */
    private Portals portals;
    private Sight sight;
    private final Doorway door = Doorway.CASTLE;
    private final ShaderPacks packs = ShaderPacks.find();
    private final Pane pane = new Pane(packs);
    private final Stars stars = new Stars(pane);
    /** The same door where it stands in a world that the player came into by it. */
    private FreeDoors free;
    private Opening opening = new Opening();
    private Beyond.State state = Beyond.State.NOTHING;
    /** When the last picture was drawn, 0 outside the castle. */
    private long last;
    /** Behind the doorway lies a picture of the world, not only mist. */
    private boolean seen;
    /** One step is one crossing: with a server the castle may stay for some pictures more, behind the game's own way in. */
    private boolean stepped;
    /** The player has gone out of the castle, and the game's own drawer has not been set right since. */
    private boolean left;
    /** The player walks back into the castle out of the world behind its door. */
    private boolean back;
    /** What was said of it for the last picture. */
    private Beyond.Left land = Beyond.Left.NO;
    /** The land that the player came out of has faded, and whoever keeps it was told. */
    private boolean faded;

    private Doorstep(final Beyond beyond) {
        this.beyond = beyond;
        orbs = new Orbs(beyond);
    }

    /**
     * Once, with the castle switched on. False: something of the game or of Immersive Portals isn't as it was, and there can be
     * no door in this run. The orbs beside it are there all the same.
     */
    public static boolean listen(final IEventBus modBus, final Beyond beyond) {
        final Doorstep d = new Doorstep(beyond);
        try {
            final Portals p = Portals.find();
            d.sight = new Sight(p, d.packs);
            d.portals = p;
        } catch (final ReflectiveOperationException e) {
            LOG.error("Wicket: no world can be seen through the doorway in this run", e);
        }
        d.free = new FreeDoors(beyond, d.sight, d.portals, d.pane);
        names = d.free;
        modBus.addListener(RegisterShadersEvent.class, d::shaders);
        // another mod may say that World Preview's map is right: without that word there is none in the castle
        modBus.addListener(InterModProcessEvent.class, e -> e.getIMCStream("true_map"::equals).forEach(m -> Land.vouch(m.senderModId(), m.messageSupplier().get())));
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> d.tick());
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, RenderFrameEvent.Pre.class, e -> {
            d.beforeThePicture(e.getPartialTick());
            // whatever makes or drops a target in there leaves the game drawing into the window, and this picture's land would go nowhere
            Minecraft.getInstance().getMainRenderTarget().bindWrite(true);
        });
        NeoForge.EVENT_BUS.addListener(RenderLevelStageEvent.class, d::draw);
        NeoForge.EVENT_BUS.addListener(InputEvent.InteractionKeyMappingTriggered.class, d.orbs::click);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, ScreenEvent.Opening.class, d.orbs::opening);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, RenderHighlightEvent.Block.class, d.orbs::outline);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, MovementInputUpdateEvent.class, Crossing::walk);
        return d.sight != null;
    }

    /** For the hook: whether a door that stands free may be painted over the plates behind the names in this land. */
    public static boolean keepsPlates(final Level land) {
        return names != null && names.keepsPlates(land);
    }

    /** For the hook: a name is about to be drawn there, so many of its own units wide. */
    public static void plate(final Matrix4f at, final int wide) {
        names.plates.keep(at, wide);
    }

    private void tick() {
        state = beyond.inCastle() ? beyond.state() : Beyond.State.NOTHING;
        orbs.tick(state);
        final ClientLevel level = Minecraft.getInstance().level;
        if (beyond.inCastle() && level != null) free.inCastle(level);
        else free.outOfCastle();
    }

    private void shaders(final RegisterShadersEvent e) {
        shader(e, "doorway", DefaultVertexFormat.POSITION_TEX_COLOR, pane::shader);
        shader(e, "stars", DefaultVertexFormat.POSITION, stars::paint);
        shader(e, "leaf", DefaultVertexFormat.POSITION_TEX, stars::leaf);
        shader(e, "soft", DefaultVertexFormat.POSITION_COLOR, s -> Ink.soft = s);
    }

    private static void shader(final RegisterShadersEvent e, final String name, final VertexFormat format, final Consumer<ShaderInstance> loaded) {
        try {
            e.registerShader(new ShaderInstance(e.getResourceProvider(), ResourceLocation.fromNamespaceAndPath(Wicket.MOD_ID, name), format), loaded);
        } catch (final IOException x) {
            throw new UncheckedIOException(x);
        }
    }

    private static Opening.Way way(final Beyond.Left l, final Beyond.Stage s) {
        return switch (l) {
            case OPEN -> Opening.Way.LEFT;
            case FADES -> Opening.Way.FADING;
            case NO -> switch (s) {
                case NOTHING -> Opening.Way.SHUT;
                case LOADING -> Opening.Way.COMING;
                case READY -> Opening.Way.THERE;
                case FAILED -> Opening.Way.LOST;
            };
        };
    }

    /** The world beyond is drawn before the castle, since each of the two needs the game's whole picture for itself. */
    private void beforeThePicture(final DeltaTracker t) {
        final Minecraft mc = Minecraft.getInstance();
        if (!beyond.inCastle() || mc.level == null || mc.player == null) {
            if (last != 0) forget();
            if (left && !beyond.inCastle() && mc.level != null) settle(mc);
            if (beyond.inCastle() || !free.beforeThePicture(t)) return;
            back = true;
            if (!beyond.inCastle()) return;
        }
        if (last == 0) enter(mc);
        final long now = Util.getNanos();
        final double seconds = last == 0 ? 0 : (now - last) / 1e9;
        final Beyond.Left said = beyond.left();
        // the state is asked once a tick, but the two belong together: a world just let go is no longer one to step into
        if (said != land) {
            state = beyond.state();
            // whoever comes out into the niche has to leave it first, or they would be back at once
            if (said == Beyond.Left.OPEN) stepped = true;
        }
        land = said;
        opening.step(way(land, state.stage()), state.choice(), state.progress(), seconds);
        stars.frame(opening, seconds);
        last = now;
        if (land != Beyond.Left.FADES) faded = false;
        else if (!faded && opening.isCovered()) {
            faded = true;
            beyond.faded();
        }

        final float part = t.getGameTimeDeltaPartialTick(true);
        orbs.frame(part, opening, seconds);
        final Beyond.View view = sight == null ? null : beyond.view();
        if (view != null) sight.renew(beyond);
        // asked anew: the world may have been lost since the last tick
        final boolean within = door.within(mc.player.getEyePosition(part));
        if (!within) stepped = false;
        if (land == Beyond.Left.OPEN) beyond.nearTheDoor(door.away(mc.player.getPosition(part)) < Doorway.NEAR);
        final boolean open = opening.passable() || land == Beyond.Left.OPEN && beyond.mayStepBack();
        // with one of the game's screens open nobody walks: the step waits until it is closed
        // a server needs no view through the door, so it is joined without one too
        final boolean way = sight != null || state.choice() instanceof Beyond.Server;
        if (way && within && !stepped && mc.screen == null && open && beyond.state().stage() == Beyond.Stage.READY) {
            stepped = true;
            LOG.info("Wicket: the player steps through the door{}", view == null ? ", to the game's own way in" : "");
            final Set<KeyMapping> held = Crossing.held();
            beyond.cross((here, there) -> Crossing.take(door, portals, held, here, there));
            if (!beyond.inCastle()) {
                forget();
                if (mc.level != null) settle(mc);
                // the door behind them stands there from the first picture on
                free.beforeThePicture(t);
                return;
            }
        }
        if (view == null) {
            // the last picture stays until it is covered
            if (opening.isCovered()) seen = false;
            return;
        }
        final Camera c = Sight.camera(part);
        // the game builds the land only while it is drawn, so until it is there nobody has to look
        if (state.stage() != Beyond.Stage.LOADING && !Sight.inView(door, c)) return;
        final float over = view.still() ? view.at() : part;
        sight.draw(beyond, door, new Doorway.Arrival(view.player().getPosition(over), view.player().getViewYRot(over)), view.still() ? new Still(over) : t, over, c);
        seen = true;
    }

    /** The game's time for a world in which nothing moves. */
    private record Still(float at) implements DeltaTracker {

        @Override
        public float getGameTimeDeltaTicks() {
            return 0;
        }

        @Override
        public float getGameTimeDeltaPartialTick(final boolean runs) {
            return at;
        }

        @Override
        public float getRealtimeDeltaTicks() {
            return 0;
        }
    }

    /** The first picture of the castle. Whoever walks back into it from a world looks on into that world, with no stars before it. */
    private void enter(final Minecraft mc) {
        free.forget();
        final Beyond.State now = beyond.state();
        if (back && now.stage() == Beyond.Stage.READY) {
            state = now;
            opening = Opening.open(now.choice());
            // they stand right at the plane
            stepped = true;
            settle(mc);
        }
        back = false;
    }

    /** The game's own drawer of worlds may have been given the size of the door's picture, or missed a change of the window's while the castle had its own. */
    private void settle(final Minecraft mc) {
        left = false;
        mc.levelRenderer.resize(mc.getMainRenderTarget().width, mc.getMainRenderTarget().height);
    }

    private void forget() {
        last = 0;
        left = true;
        seen = false;
        stepped = false;
        faded = false;
        land = Beyond.Left.NO;
        state = Beyond.State.NOTHING;
        opening = new Opening();
        stars.forget();
        if (sight != null) sight.forget();
        orbs.forget();
    }

    // ---------------------------------------------------------------- in the castle's picture

    private void draw(final RenderLevelStageEvent e) {
        if (last == 0) {
            free.draw(e);
            return;
        }
        if (!pane.isTheMoment(e.getStage()) || Sight.isDrawing() || portals != null && portals.insideAPortal()) return;
        final Vec3 at = e.getCamera().getPosition();
        if (door.place(at).ahead() > door.deep()) return;
        Pane.plainly(e.getProjectionMatrix(), () -> {
            final RenderTarget picture = seen ? sight.picture() : null;
            // without a picture of the land that was left there is nothing to fade: no mist either
            final double cover = picture == null && opening.isLeft() ? 1 : opening.cover();
            pane.draw(door, e.getModelViewMatrix(), at, picture, stars.picture(), cover);
            stars.onTheStones(door, Minecraft.getInstance().level, e.getModelViewMatrix(), at);
            final Ink ink = new Ink(e.getModelViewMatrix(), at);
            orbs.draw(ink, at);
            ink.dry();
        });
    }
}
