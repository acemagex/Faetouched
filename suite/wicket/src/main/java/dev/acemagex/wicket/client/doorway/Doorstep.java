package dev.acemagex.wicket.client.doorway;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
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
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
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
import org.joml.Matrix4fStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.slf4j.Logger;

/**
 * The castle's doorway as the player sees it: dark while nothing is chosen, light that rises in it while a world is on its way,
 * then that world itself, alive, and the step into it. What is chosen and how it comes is asked of {@link Beyond}.
 */
public final class Doorstep {

    private static final Logger LOG = LogUtils.getLogger();
    /** The walls of the opening, drawn a little before the stones they lie on. */
    private static final float NEARER = -1, NEARER_STILL = -10;
    /**
     * With a shader pack, the share of the way to the eye by which they are nearer. A pack moves its picture by a part of a point
     * from frame to frame to smooth it, and the stones in the corners would come through as thin lines that flicker.
     */
    private static final float NEARER_IN_A_PACK = 0.02F;

    private final Beyond beyond;
    private final Orbs orbs;
    /** Null if there can be no door in this run. */
    private Portals portals;
    private Sight sight;
    private final Doorway door = Doorway.CASTLE;
    private final ShaderPacks packs = ShaderPacks.find();
    private Opening opening = new Opening();
    private Beyond.State state = Beyond.State.NOTHING;
    private ShaderInstance shader;
    /** When the last picture was drawn, 0 outside the castle. */
    private long last;
    /** Behind the doorway lies a picture of the world, not only mist. */
    private boolean seen;
    /** One step is one crossing: with a server the castle may stay for some pictures more, behind the game's own way in. */
    private boolean stepped;
    /** The player has gone out of the castle, and the game's own drawer has not been set right since. */
    private boolean left;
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
            d.sight = new Sight(d.door, p, d.packs);
            d.portals = p;
        } catch (final ReflectiveOperationException e) {
            LOG.error("Wicket: no world can be seen through the doorway in this run", e);
        }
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

    private void tick() {
        state = beyond.inCastle() ? beyond.state() : Beyond.State.NOTHING;
        orbs.tick(state);
    }

    private void shaders(final RegisterShadersEvent e) {
        shader(e, "doorway", DefaultVertexFormat.POSITION_TEX, s -> shader = s);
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
            return;
        }
        final long now = Util.getNanos();
        final double seconds = last == 0 ? 0 : (now - last) / 1e9;
        final Beyond.Left said = beyond.left();
        // the state is asked once a tick, but the two belong together: a world just let go is no longer one to step into
        if (said != land) state = beyond.state();
        land = said;
        opening.step(way(land, state.stage()), state.choice(), state.progress(), seconds);
        last = now;
        if (land != Beyond.Left.FADES) faded = false;
        else if (!faded && opening.veil() == 1) {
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
        // with one of the game's screens open nobody walks: the step waits until it is closed
        // a server needs no view through the door, so it is joined without one too
        final boolean way = sight != null || state.choice() instanceof Beyond.Server;
        if (way && within && !stepped && mc.screen == null && opening.passable() && beyond.state().stage() == Beyond.Stage.READY) {
            stepped = true;
            LOG.info("Wicket: the player steps through the door{}", view == null ? ", to the game's own way in" : "");
            final Set<KeyMapping> held = Crossing.held();
            beyond.cross((here, there) -> Crossing.take(door, portals, held, here, there));
            if (!beyond.inCastle()) {
                forget();
                if (mc.level != null) settle(mc);
                return;
            }
        }
        if (view == null) {
            // the last picture stays until it is covered
            if (opening.veil() == 1) seen = false;
            return;
        }
        final Entity from = mc.getCameraEntity() == null ? mc.player : mc.getCameraEntity();
        final Camera c = mc.gameRenderer.getMainCamera();
        c.setup(mc.level, from, !mc.options.getCameraType().isFirstPerson(), mc.options.getCameraType().isMirrored(), part);
        // the game builds the land only while it is drawn, so until it is there nobody has to look
        if (state.stage() != Beyond.Stage.LOADING && !inView(mc, c)) return;
        final float over = view.still() ? view.at() : part;
        sight.draw(beyond, new Doorway.Arrival(view.player().getPosition(over), view.player().getViewYRot(over)), view.still() ? new Still(over) : t, over, c);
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

    private boolean inView(final Minecraft mc, final Camera c) {
        final Vec3 at = c.getPosition();
        if (door.place(at).ahead() > door.deep()) return false;
        final Frustum f = new Frustum(new Matrix4f().rotation(c.rotation().conjugate(new Quaternionf())), mc.gameRenderer.getProjectionMatrix(Math.max(mc.options.fov().get(), 90)));
        f.prepare(at.x, at.y, at.z);
        return f.isVisible(door.box());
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
        if (sight != null) sight.forget();
        orbs.forget();
    }

    // ---------------------------------------------------------------- in the castle's picture

    private void draw(final RenderLevelStageEvent e) {
        // with a shader pack the castle's own picture is done only at the very end, and what is drawn before that is lost
        if (e.getStage() != (packs.inUse() ? RenderLevelStageEvent.Stage.AFTER_LEVEL : RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) || last == 0 || Sight.isDrawing() || portals != null && portals.insideAPortal()) return;
        final Vec3 at = e.getCamera().getPosition();
        if (door.place(at).ahead() > door.deep()) return;
        final Matrix4fStack stack = RenderSystem.getModelViewStack();
        stack.pushMatrix();
        stack.identity();
        RenderSystem.applyModelViewMatrix();
        RenderSystem.backupProjectionMatrix();
        RenderSystem.setProjectionMatrix(e.getProjectionMatrix(), VertexSorting.DISTANCE_TO_ORIGIN);
        // the pack's last picture leaves it off
        RenderSystem.depthMask(true);
        if (shader != null) opening(e.getModelViewMatrix(), at);
        final Ink ink = new Ink(e.getModelViewMatrix(), at);
        orbs.draw(ink, at);
        ink.dry();
        RenderSystem.restoreProjectionMatrix();
        stack.popMatrix();
        RenderSystem.applyModelViewMatrix();
    }

    private void opening(final Matrix4f view, final Vec3 at) {
        final RenderTarget picture = seen ? sight.picture() : null;
        shader.safeGetUniform("Level").set((float) opening.level());
        shader.safeGetUniform("Glow").set((float) opening.glow());
        // without a picture of the land that was left there is nothing to fade: no mist either
        shader.safeGetUniform("Veil").set(picture == null && opening.isLeft() ? 1F : (float) opening.veil());
        shader.safeGetUniform("Seen").set(picture == null ? 0F : 1F);
        // a float counts seconds finely for some hours only
        shader.safeGetUniform("Seconds").set((float) (Util.getMillis() % 3_600_000 / 1000.0));

        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        RenderSystem.disableCull();
        RenderSystem.disableBlend();
        RenderSystem.enablePolygonOffset();
        RenderSystem.polygonOffset(NEARER, NEARER_STILL);
        RenderSystem.setShader(() -> shader);
        // a texture must be there for the shader even where it isn't read
        RenderSystem.setShaderTexture(0, picture == null ? Minecraft.getInstance().getTextureManager().getTexture(MissingTextureAtlasSprite.getLocation()).getId() : picture.getColorTextureId());
        BufferUploader.drawWithShader(walls(view, at).buildOrThrow());
        RenderSystem.polygonOffset(0, 0);
        RenderSystem.disablePolygonOffset();
        RenderSystem.enableCull();
    }

    /** The end, floor, ceiling and sides of the opening and not its plane, so that an eye right in the plane still sees it. */
    private BufferBuilder walls(final Matrix4f view, final Vec3 at) {
        final BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        final double l = -door.wide() / 2, r = door.wide() / 2, u = door.high(), k = door.deep();
        final float nearer = packs.inUse() ? 1 - NEARER_IN_A_PACK : 1;
        final double[][] corners = {
                {l, 0, k}, {r, 0, k}, {r, u, k}, {l, u, k},
                {l, 0, 0}, {r, 0, 0}, {r, 0, k}, {l, 0, k},
                {l, u, 0}, {r, u, 0}, {r, u, k}, {l, u, k},
                {l, 0, 0}, {l, 0, k}, {l, u, k}, {l, u, 0},
                {r, 0, 0}, {r, 0, k}, {r, u, k}, {r, u, 0}};
        for (final double[] c : corners) {
            final Vector3f p = view.transformPosition(door.point(c[0], c[1], c[2]).subtract(at).toVector3f()).mul(nearer);
            b.addVertex(p.x, p.y, p.z).setUv((float) (c[0] / door.wide() + 0.5), (float) (c[1] / u));
        }
        return b;
    }
}
