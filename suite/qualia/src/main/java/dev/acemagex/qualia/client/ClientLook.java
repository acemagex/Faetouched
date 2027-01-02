package dev.acemagex.qualia.client;

import com.google.gson.JsonElement;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import dev.acemagex.qualia.Qualia;
import dev.acemagex.qualia.QualiaCore;
import dev.acemagex.qualia.api.Quale;
import dev.acemagex.qualia.effect.EffectFile;
import dev.acemagex.qualia.effect.EffectLoader;
import dev.acemagex.qualia.effect.EffectPlan;
import dev.acemagex.qualia.look.ItemPropertyValues;
import dev.acemagex.qualia.look.LookFile;
import dev.acemagex.qualia.look.LookIndex;
import dev.acemagex.qualia.look.LookPlan;
import dev.acemagex.qualia.look.LookReader;
import dev.acemagex.qualia.look.RecolourCache;
import dev.acemagex.qualia.look.RecolourKey;
import dev.acemagex.qualia.look.TintMarks;
import dev.acemagex.qualia.quale.QualeSet;
import dev.acemagex.qualia.value.QualiaValues;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.SheepFurModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.Team;
import net.neoforged.neoforge.client.event.GatherSkippedAttributeTooltipsEvent;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;
import net.neoforged.neoforge.common.util.TriState;
import org.slf4j.Logger;

/**
 * The look on a client (suite/qualia/docs/look-tints.md and suite/qualia/docs/look-overlays-and-items.md): the look files as the resource reload read
 * them, bound late to the client's definitions into one immutable {@link LookIndex} published whole; the glow snapshot; the hooks'
 * decisions, each failing to vanilla's drawing; the status {@code /qualia look} reads. Every lookup a hook makes reads an
 * immutable snapshot through a volatile field, so it is safe from any thread (the glow's hook runs on EntityCulling's
 * thread too). The mark stack and the frame counter are touched only on the render thread. Internal.
 */
public final class ClientLook {

    private static final Logger LOG = LogUtils.getLogger();

    /** How the crosshair entity's tint was drawn in the last frame, for {@code /qualia look at}. */
    public record Route(int entityId, long frame, String how) {
    }

    /** What the tint wrap passes on: the consumer and colour to call the model with. */
    public record TintCall(VertexConsumer consumer, int colour) {
    }

    private record Resources(Map<ResourceLocation, JsonElement> json, Map<ResourceLocation, String> refused) {
    }

    private static volatile Resources resources = new Resources(Map.of(), Map.of());
    private static volatile LookIndex<EntityType<?>> index = LookIndex.empty();
    private static volatile Function<ResourceLocation, Optional<Quale>> qualia = id -> Optional.empty();
    private static volatile Map<Integer, Integer> glowSnapshot = Map.of();
    private static volatile int tagsGeneration;
    private static volatile Route route;
    /** How the crosshair entity's texture was chosen in the last frame, for {@code /qualia look at}. */
    private static volatile Route textureRoute;
    /**
     * The last frame the swap ran for the crosshair entity, whatever it decided: with {@code recolour = false},
     * {@code tint = false} or recolouring off it returns before recording {@link #textureRoute}, and {@code /qualia look at}
     * must still know the renderer asked {@code getRenderType} (the tiger: the swap runs, the wrap never does).
     */
    private static volatile Route swapSeen;

    // the bind's key and the item properties registered; render thread only
    private static Object boundResources;
    private static Object boundDefinitions;
    private static Object boundRegistries;
    private static int boundTags = -1;
    private static Object glowLevel;
    private static Object propertyDefinitions;
    private static final Set<ResourceLocation> PROPERTIES = new HashSet<>();
    /** The recolour swap's marks (suite/qualia/docs/look-tints.md): pushed by the swap, taken by the tint's wrap in the same render call. */
    private static final TintMarks<Entity> RECOLOURED = new TintMarks<>();
    private static long frame;
    private static final RandomSource RANDOM = RandomSource.create();
    /**
     * The game time particles last ran at (client thread only). The client tick event fires while the game is paused or
     * the tick rate frozen, when game time stands still and the particle engine does not tick: without this, a mob due a
     * burst at that time would get one every client tick, piling up in the engine's queue until the game resumes.
     */
    private static long particleTime = Long.MIN_VALUE;

    // whether each handler has run this session (a skipped injector says nothing in the log)
    static volatile boolean tintRan;
    static volatile boolean glowRan;
    static volatile boolean colourRan;
    static volatile boolean recolourRan;
    static volatile boolean fleeceRan;
    // what has drawn since the last resource reload
    static volatile boolean drewRecolour;
    static volatile boolean drewTint;
    static volatile boolean drewOverlay;
    static volatile boolean drewGlow;
    static volatile boolean spawnedParticles;
    static volatile boolean showedName;
    static volatile boolean drewFleece;
    // switched off for the session after a throw
    private static volatile boolean tintOff;
    private static volatile boolean recolourOff;
    private static volatile boolean glowOff;
    private static volatile boolean fleeceOff;
    private static final Set<EntityType<?>> LAYER_OFF = ConcurrentHashMap.newKeySet();
    private static final Set<ResourceLocation> PARTICLES_OFF = ConcurrentHashMap.newKeySet();
    private static final Set<String> LOGGED = ConcurrentHashMap.newKeySet();

    private ClientLook() {
    }

    private static QualiaCore core() {
        return Qualia.core();
    }

    /** Logs a warning once per key for the session. */
    static void warnOnce(final String key, final String message, final Object... args) {
        if (LOGGED.add(key)) LOG.warn(message, args);
    }

    // ---- files

    /** The resource reload read the look files for their form: the next client tick binds them again. */
    static void setResources(final Map<ResourceLocation, JsonElement> json, final Map<ResourceLocation, String> refused) {
        resources = new Resources(Map.copyOf(json), Map.copyOf(refused));
        // the game's own reload re-registers a dynamic texture without re-reading its pixels: drop every copy
        RecolourTextures.releaseAll();
        drewRecolour = false;
        drewTint = false;
        drewOverlay = false;
        drewGlow = false;
        spawnedParticles = false;
        showedName = false;
        drewFleece = false;
    }

    /** The client's tags changed: the next tick builds a new snapshot, whose tag cache starts empty. */
    static void tagsChanged() {
        tagsGeneration++;
    }

    /** Leaving a world: no look file applies until the next one's definitions arrive. */
    static void loggedOut() {
        index = LookIndex.empty();
        glowSnapshot = Map.of();
        boundResources = null;
        boundDefinitions = null;
        boundRegistries = null;
        glowLevel = null;
        route = null;
        textureRoute = null;
        swapSeen = null;
        particleTime = Long.MIN_VALUE;
        RECOLOURED.clear();
        RecolourTextures.releaseAll();
        // The recipe viewer's index belongs to no sync channel; the three channel views (definitions, effects, carry)
        // drop themselves through Heddle's SyncChannel.onClientCleared (B-114, H5).
        ViewerReport.hook = null;
    }

    static LookIndex<EntityType<?>> index() {
        return index;
    }

    static Function<ResourceLocation, Optional<Quale>> qualia() {
        return qualia;
    }

    static Route route() {
        return route;
    }

    static Route textureRoute() {
        return textureRoute;
    }

    static Route swapSeen() {
        return swapSeen;
    }

    static long currentFrame() {
        return frame;
    }

    static int resourceRefusals() {
        return resources.refused().size();
    }

    /** Binds the files to the client's definitions, registries and tags when any of them changed. Render thread. */
    private static void rebind(final ClientLevel level) {
        final Resources r = resources;
        final QualeSet defs = core().definitions().client();
        final Object registries = level.registryAccess();
        final int tags = tagsGeneration;
        if (r == boundResources && defs == boundDefinitions && registries == boundRegistries && tags == boundTags) return;
        boundResources = r;
        boundDefinitions = defs;
        boundRegistries = registries;
        boundTags = tags;
        final Map<ResourceLocation, String> refused = new TreeMap<>(r.refused());
        final List<LookFile> files = new ArrayList<>();
        // Before any definitions arrive no look file applies.
        if (defs.size() > 0) {
            final RegistryOps<JsonElement> ops = RegistryOps.create(JsonOps.INSTANCE, level.registryAccess());
            final LookReader.Bind bind = new LookReader.Bind(defs.lookup(), BuiltInRegistries.ENTITY_TYPE::containsKey, j -> EffectLoader.particle(ops, j),
                    j -> ComponentSerialization.CODEC.parse(ops, j));
            for (final Map.Entry<ResourceLocation, JsonElement> e : r.json().entrySet()) {
                final DataResult<LookFile> read = LookReader.read(e.getKey(), e.getValue(), bind);
                if (read.error().isPresent()) {
                    final String why = read.error().get().message();
                    refused.put(e.getKey(), why);
                    LOG.warn("Qualia: the look file is left out until the definitions change: {}", why);
                } else {
                    final ResourceManager textures = Minecraft.getInstance().getResourceManager();
                    files.add(read.getOrThrow().withFleecesThatExist(t -> textures.getResource(t).isPresent(),
                            t -> LOG.warn("Qualia: {}: there is no texture {}, so that fleece entry is left out", LookReader.fileOf(e.getKey()), t)));
                }
            }
        }
        index = new LookIndex<>(files, refused, BuiltInRegistries.ENTITY_TYPE::getKey, (type, tag) -> type.is(TagKey.create(Registries.ENTITY_TYPE, tag)));
        qualia = defs.lookup();
    }

    // ---- the client tick and the frame

    /** The start of each frame: stale marks go. Render thread. */
    static void frame() {
        RECOLOURED.clear();
        frame++;
        RecolourTextures.frame(frame);
    }

    /** Each client tick (render thread): the bind, the item properties, the glow snapshot and the particles. */
    static void tick(final Minecraft mc) {
        final ClientLevel level = mc.level;
        if (level == null) {
            if (glowLevel != null) loggedOut();
            return;
        }
        rebind(level);
        registerProperties();
        if (level != glowLevel) {
            glowSnapshot = Map.of();
            glowLevel = level;
        }
        final LookIndex<EntityType<?>> idx = index;
        if (idx.isEmpty()) {
            glowSnapshot = Map.of();
            return;
        }
        final Function<ResourceLocation, Optional<Quale>> q = qualia;
        final QualiaCore core = core();
        if (ClientConfig.glow() && !glowOff) {
            try {
                glowSnapshot = LookPlan.glowSnapshot(level.entitiesForRendering(), Entity::getId, e -> idx.forType(e.getType()), core.entities()::get, q);
            } catch (final RuntimeException e) {
                glowOff = true;
                glowSnapshot = Map.of();
                LOG.error("Qualia: the client glow failed and is off for this session", e);
            }
        } else {
            glowSnapshot = Map.of();
        }
        if (ClientConfig.particles()) particles(mc, level, idx, q, core);
    }

    // ---- L4, particles

    private static void particles(final Minecraft mc, final ClientLevel level, final LookIndex<EntityType<?>> idx, final Function<ResourceLocation, Optional<Quale>> q,
            final QualiaCore core) {
        final Vec3 camera = mc.gameRenderer.getMainCamera().getPosition();
        final double max = (double) ClientConfig.particleDistance() * ClientConfig.particleDistance();
        final long time = level.getGameTime();
        if (time == particleTime) return; // paused or frozen: one pass per game tick, as the server's bursts
        particleTime = time;
        for (final Entity e : level.entitiesForRendering()) {
            final List<LookFile> files = idx.forType(e.getType());
            if (files.isEmpty() || e.distanceToSqr(camera) > max) continue;
            QualiaValues values = null;
            boolean read = false;
            for (final LookFile f : files) {
                if (f.particles().isEmpty() || PARTICLES_OFF.contains(f.id())) continue;
                try {
                    if (!read) {
                        values = core.entities().get(e);
                        read = true;
                    }
                    for (final EffectFile.ParticleEntry p : LookPlan.plan(List.of(f), q, values).particles()) {
                        if (Math.floorMod(time + e.getId(), (long) p.every()) == 0) burst(level, e, p);
                    }
                } catch (final RuntimeException ex) {
                    PARTICLES_OFF.add(f.id());
                    LOG.error("Qualia: the look file {}'s particles failed and are off for this session", f.id(), ex);
                }
            }
        }
    }

    /** A burst, spread as a server's particle packet is spread on the client that receives it. */
    private static void burst(final ClientLevel level, final Entity e, final EffectFile.ParticleEntry p) {
        final double x = e.getX();
        final double y = e.getY() + e.getBbHeight() / 2.0;
        final double z = e.getZ();
        final double dx = p.spreadX() * e.getBbWidth();
        final double dy = p.spreadY() * e.getBbHeight();
        final double dz = p.spreadZ() * e.getBbWidth();
        if (p.count() == 0) {
            level.addParticle(p.particle(), x, y, z, p.speed() * dx, p.speed() * dy, p.speed() * dz);
        } else {
            for (int i = 0; i < p.count(); i++) {
                level.addParticle(p.particle(), x + RANDOM.nextGaussian() * dx, y + RANDOM.nextGaussian() * dy, z + RANDOM.nextGaussian() * dz,
                        RANDOM.nextGaussian() * p.speed(), RANDOM.nextGaussian() * p.speed(), RANDOM.nextGaussian() * p.speed());
            }
        }
        spawnedParticles = true;
    }

    // ---- the texture route's swap (LivingEntityRendererMixin; suite/qualia/docs/look-tints.md)

    /** Whether the texture route may recolour now (every mode): look on, the tint on, the recolour switch on, not off after a throw. */
    static boolean recolourAllowed() {
        return !recolourOff && ClientConfig.recolour() && ClientConfig.tint();
    }

    /** A lookup gave no texture: a failure is logged once per source texture; a deferral or a full cache says nothing. */
    static void missed(final RecolourKey key, final RecolourCache.Answer<ResourceLocation> a) {
        if (a.miss().isEmpty()) return;
        switch (a.miss().get()) {
            case FAILED -> warnOnce("recolour " + key.source(), "Qualia: cannot recolour {} ({}); drawing it with the colour multiplied instead", key.source(), a.reason());
            case SCRIPT_KEYS -> warnOnce("recolour-script-keys", "Qualia: Qualia.recoloured has made {} distinct textures this session, its bound; it answers further ones unchanged",
                    RecolourCache.SCRIPT_KEYS);
            default -> {
            }
        }
    }

    /** A throw on the way: the texture route off for the session, the colour route standing in (suite/qualia/docs/look-overlays-and-items.md). */
    static void recolourFailed(final Object on, final Throwable e) {
        recolourOff = true;
        LOG.error("Qualia: recolouring failed on {} and is off for this session (the colour route stands in)", on, e);
    }

    /**
     * The swap's decision for one call of {@code getTextureLocation} inside {@code getRenderType}: the recoloured
     * texture's location when a tint (a multiply, a texture mode or both) holds and it can be made, else
     * {@code original}. Never throws: the first throw switches the texture route off for the session. The caller made
     * the original call exactly once, outside.
     */
    public static ResourceLocation textureFor(final Entity entity, final ResourceLocation original) {
        if (!recolourRan) recolourRan = true; // read before writing: no memory fence on every draw
        if (original == null) return original;
        try {
            final List<LookFile> files = index.forType(entity.getType());
            if (files.isEmpty() || !RenderSystem.isOnRenderThread()) return original;
            final boolean looked = Minecraft.getInstance().crosshairPickEntity == entity;
            if (looked) swapSeen = new Route(entity.getId(), frame, "the swap ran");
            if (recolourOff) return original;
            final LookPlan.Plan plan = LookPlan.plan(files, qualia, core().entities().get(entity));
            if (!LookPlan.recolours(plan, ClientConfig.tint(), ClientConfig.recolour())) return original;
            // the one texture the plan asks for: the winning texture mode and the combined multiply (suite/qualia/docs/look-tints.md)
            final RecolourKey key = plan.key(original);
            if (key == null) return original;
            final RecolourCache.Answer<ResourceLocation> a = RecolourTextures.get(key, false);
            if (a.handle().isPresent()) {
                RECOLOURED.push(entity);
                if (!drewRecolour) drewRecolour = true;
                if (looked) textureRoute = new Route(entity.getId(), frame, key.describe() + ", recoloured (" + a.handle().get() + ")");
                return a.handle().get();
            }
            missed(key, a);
            if (looked) textureRoute = new Route(entity.getId(), frame, key.describe() + ", not recoloured: " + a.reason());
            return original;
        } catch (final RuntimeException | LinkageError e) {
            recolourFailed(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()), e);
            return original;
        }
    }

    // ---- L8, the tint wrap: the colour route (LivingEntityRendererMixin)

    /**
     * The tint wrap's decision for one call of the base model (suite/qualia/docs/look-tints.md): nothing when the swap
     * recoloured this entity's texture in this render call (the colour is in the texture: never tinted twice); else the
     * colour the model is passed multiplied by the multiply entries and a texture mode's stand-in. Records how it drew the
     * crosshair's entity for {@code /qualia look at}. Never throws: the first throw switches the tint off for the session.
     * The caller makes the model's call exactly once, outside this method.
     */
    public static TintCall tintFor(final LivingEntity entity, final VertexConsumer consumer, final int colour) {
        if (!tintRan) tintRan = true; // read before writing: no memory fence on every draw
        if (tintOff) return null;
        try {
            final List<LookFile> files = index.forType(entity.getType());
            if (files.isEmpty() || !RenderSystem.isOnRenderThread()) return null;
            final boolean recoloured = RECOLOURED.take(entity);
            final boolean looked = Minecraft.getInstance().crosshairPickEntity == entity;
            if (!ClientConfig.tint()) {
                if (looked) route = new Route(entity.getId(), frame, "no tint: tint = false or look = false");
                return null;
            }
            final LookPlan.Plan plan = LookPlan.plan(files, qualia, core().entities().get(entity));
            final LookPlan.Multiply m = plan.multiply(recoloured);
            if (looked) {
                final String how = recoloured ? "not needed: the texture was recoloured" : m != null ? String.format("by the colour route, multiply #%06X", m.rgb()) : "no tint wanted";
                route = new Route(entity.getId(), frame, how);
            }
            if (m == null) return null;
            if (!drewTint) drewTint = true;
            return new TintCall(consumer, LookPlan.tintArgb(colour, m.rgb()));
        } catch (final RuntimeException | LinkageError e) {
            tintOff = true;
            LOG.error("Qualia: the tint failed on {} and is off for this session (recoloured textures still draw)", BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()), e);
            return null;
        }
    }

    // ---- L2, Qualia's layer

    /** Qualia's layer for one entity: its overlays (suite/qualia/docs/look-overlays-and-items.md); since 0.7.0 nothing else. */
    static <T extends LivingEntity, M extends EntityModel<T>> void layer(final RenderLayerParent<T, M> parent, final M model, final PoseStack pose,
            final MultiBufferSource buffers, final int light, final T entity) {
        final List<LookFile> files = index.forType(entity.getType());
        if (files.isEmpty()) return;
        if (!ClientConfig.look() || LAYER_OFF.contains(entity.getType())) return;
        try {
            final LookPlan.Plan plan = LookPlan.plan(files, qualia, core().entities().get(entity));
            if ((plan.texture().isPresent() || plan.tintWanted()) && !recolourRan && recolourAllowed()) {
                // a skipped injector says nothing in the log
                warnOnce("recolour-no-swap", "Qualia: a tint held but nothing was recoloured, because the recolour mixin never ran this session (another mod may have taken the call, or mixins = false); the colour route draws it where it can");
            }
            if (entity.isInvisible() || !ClientConfig.overlays()) return;
            final int overlay = LivingEntityRenderer.getOverlayCoords(entity, 0.0F);
            for (final LookFile.Overlay o : plan.overlays()) {
                final boolean emissive = o.render() == LookFile.Render.EMISSIVE;
                final RenderType type = switch (o.render()) {
                    case CUTOUT -> RenderType.entityCutoutNoCull(o.texture());
                    case TRANSLUCENT -> RenderType.entityTranslucent(o.texture());
                    case EMISSIVE -> RenderType.eyes(o.texture());
                };
                // as vanilla's EyesLayer: full bright, no hurt overlay
                model.renderToBuffer(pose, buffers.getBuffer(type), emissive ? 0xF00000 : light, emissive ? OverlayTexture.NO_OVERLAY : overlay, -1);
                drewOverlay = true;
            }
        } catch (final RuntimeException e) {
            LAYER_OFF.add(entity.getType());
            LOG.error("Qualia: the look layer failed on {} and is off for that type this session", BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()), e);
        }
    }

    // ---- the fleece (SheepFurLayerMixin)

    /**
     * The texture a sheep's wool, or its outline, is drawn with: the first fleece entry that holds, else {@code original}.
     * Never throws: the first throw switches the fleece off for the session.
     */
    public static ResourceLocation fleeceFor(final Entity sheep, final ResourceLocation original) {
        final LookFile.Fleece fleece = fleece(sheep);
        return fleece == null ? original : fleece.texture().orElse(original);
    }

    /** The one colour that wool is multiplied by: the dye's, or the rainbow's of this moment, shifted as the entry asks. Never throws, as above. */
    public static int fleeceColourFor(final Entity sheep, final int original) {
        final LookFile.Fleece fleece = fleece(sheep);
        return fleece == null ? original : fleece.colour().shift(original);
    }

    /** The model of that wool: a thicker one if the entry asks for it, else {@code original}. Never throws, as above. */
    public static SheepFurModel<Sheep> fleeceModelFor(final Sheep sheep, final SheepFurModel<Sheep> original) {
        final LookFile.Fleece fleece = fleece(sheep);
        if (fleece == null || fleece.thicker() == 0) return original;
        try {
            return ThickFleece.by(fleece.thicker());
        } catch (final RuntimeException | LinkageError e) {
            fleeceFailed(sheep, e);
            return original;
        }
    }

    @Nullable
    private static LookFile.Fleece fleece(final Entity sheep) {
        if (!fleeceRan) fleeceRan = true; // read before writing: no memory fence on every draw
        if (fleeceOff || !ClientConfig.fleece()) return null;
        try {
            final List<LookFile> files = index.forType(sheep.getType());
            if (files.isEmpty()) return null;
            final LookFile.Fleece fleece = LookPlan.fleece(files, qualia, core().entities().get(sheep));
            if (fleece != null && !drewFleece) drewFleece = true;
            return fleece;
        } catch (final RuntimeException | LinkageError e) {
            fleeceFailed(sheep, e);
            return null;
        }
    }

    private static void fleeceFailed(final Entity sheep, final Throwable e) {
        fleeceOff = true;
        LOG.error("Qualia: the fleece failed on {} and is off for this session", BuiltInRegistries.ENTITY_TYPE.getKey(sheep.getType()), e);
    }

    // ---- L7, the glow (MinecraftMixin, LevelRendererMixin)

    /** Whether a look file's glow holds for the entity: one get on the snapshot, safe from any thread. */
    public static boolean glows(final Entity entity) {
        if (!glowRan) glowRan = true;
        if (glowOff || !ClientConfig.glow()) return false;
        final Map<Integer, Integer> m = glowSnapshot;
        if (m.isEmpty() || !m.containsKey(entity.getId())) return false;
        if (!drewGlow) drewGlow = true;
        return true;
    }

    /** The outline's colour: a look file's glow colour when one holds with a colour, else the game's. */
    public static int glowColour(final Entity entity, final int original) {
        if (!colourRan) colourRan = true;
        if (glowOff || !ClientConfig.glow()) return original;
        final Integer c = glowSnapshot.get(entity.getId());
        return c == null || c == LookPlan.NO_COLOUR ? original : c;
    }

    // ---- L5, the name tag

    static void onNameTag(final RenderNameTagEvent e) {
        if (!ClientConfig.names() || !(e.getEntity() instanceof LivingEntity entity) || e.canRender().isFalse()) return;
        final List<LookFile> files = index.forType(entity.getType());
        if (files.isEmpty()) return;
        try {
            final LookPlan.Plan plan = LookPlan.plan(files, qualia, core().entities().get(entity));
            if (plan.name().isEmpty()) return;
            final Minecraft mc = Minecraft.getInstance();
            if (!LookPlan.nameShows(plan.name().get(), vanillaChecks(entity, mc), entity.hasCustomName(), mc.crosshairPickEntity == entity)) return;
            e.setContent(plan.name().get().text());
            e.setCanRender(TriState.TRUE);
            showedName = true;
        } catch (final RuntimeException ex) {
            warnOnce("name " + entity.getType(), "Qualia: a look name failed on {}: {}", BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()), ex.toString());
        }
    }

    /** {@code LivingEntityRenderer.shouldShowName}'s checks, apart from "has a custom name" (knowledge/archive/suite-api-sketches/qualia/api-sketch-0.6.md, choice 25). */
    static boolean vanillaChecks(final LivingEntity entity, final Minecraft mc) {
        final double d = mc.getEntityRenderDispatcher().distanceToSqr(entity);
        final float f = entity.isDiscrete() ? 32.0F : 64.0F;
        if (d >= (double) (f * f)) return false;
        final LocalPlayer player = mc.player;
        if (player == null) return false;
        final boolean visible = !entity.isInvisibleTo(player);
        if (entity != player) {
            final Team team = entity.getTeam();
            final Team own = player.getTeam();
            if (team != null) {
                return switch (team.getNameTagVisibility()) {
                    case ALWAYS -> visible;
                    case NEVER -> false;
                    case HIDE_FOR_OTHER_TEAMS -> own == null ? visible : team.isAlliedTo(own) && (team.canSeeFriendlyInvisibles() || visible);
                    case HIDE_FOR_OWN_TEAM -> own == null ? visible : !team.isAlliedTo(own) && visible;
                };
            }
        }
        return Minecraft.renderNames() && entity != mc.getCameraEntity() && visible && !entity.isVehicle();
    }

    // ---- L9, item properties

    /** Registers a property for each item quale and label the client now declares; once registered, never removed. Render thread. */
    private static void registerProperties() {
        final QualeSet defs = core().definitions().client();
        if (defs == propertyDefinitions) return;
        propertyDefinitions = defs;
        final List<String> skipped = new ArrayList<>();
        for (final ItemPropertyValues.Property p : ItemPropertyValues.properties(defs.all(), skipped)) {
            if (PROPERTIES.add(p.id())) ItemProperties.registerGeneric(p.id(), (stack, lvl, holder, seed) -> itemValue(p, stack));
        }
        for (final String s : skipped) warnOnce("property " + s, "Qualia: no item property for {}: not a valid ID", s);
    }

    private static float itemValue(final ItemPropertyValues.Property p, final ItemStack stack) {
        if (!ClientConfig.look()) return ItemPropertyValues.NONE;
        try {
            final QualiaCore core = core();
            return ItemPropertyValues.value(p, core.definitions().client().get(p.quale()), core.valuesOf(stack));
        } catch (final RuntimeException e) {
            warnOnce("item " + p.id(), "Qualia: the item property {} failed: {}", p.id(), e.toString());
            return ItemPropertyValues.NONE;
        }
    }

    // ---- the tooltip

    /** Skips each of Qualia's item modifiers at exactly 0 from the tooltip, so the merged base line stays green. Not look. */
    static void onSkips(final GatherSkippedAttributeTooltipsEvent e) {
        try {
            final List<AttributeModifier> mods = new ArrayList<>();
            for (final ItemAttributeModifiers.Entry entry : e.getStack().getAttributeModifiers().modifiers()) mods.add(entry.modifier());
            for (final ResourceLocation id : EffectPlan.tooltipSkips(mods)) e.skipId(id);
        } catch (final RuntimeException ex) {
            warnOnce("skips", "Qualia: the tooltip's zero-bonus skip failed: {}", ex.toString());
        }
    }

    // ---- status

    static boolean tintOff() {
        return tintOff;
    }

    static boolean recolourOff() {
        return recolourOff;
    }

    static boolean glowOff() {
        return glowOff;
    }

    static boolean fleeceOff() {
        return fleeceOff;
    }

    static Set<EntityType<?>> layersOff() {
        return Set.copyOf(LAYER_OFF);
    }

    static Set<ResourceLocation> particlesOff() {
        return Set.copyOf(PARTICLES_OFF);
    }
}
