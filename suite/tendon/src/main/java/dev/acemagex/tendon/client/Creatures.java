package dev.acemagex.tendon.client;

import com.google.common.collect.MapMaker;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.logging.LogUtils;
import dev.acemagex.tendon.core.CreatureFile;
import dev.acemagex.tendon.core.Pose;
import dev.acemagex.tendon.core.Rig;
import dev.acemagex.tendon.core.Walker;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Matrix4d;
import org.joml.Matrix4f;
import org.joml.Vector3d;
import org.slf4j.Logger;

/**
 * The creatures that have a file, each one's legs while it is in view, and the one call a hook makes ({@link #fit}). The
 * files are {@code assets/<namespace>/tendon/<name>.json}, read again on F3+T. A creature whose file does not fit its model is
 * drawn as if Tendon were not there, with one line in the log. Client thread. Internal.
 */
public final class Creatures extends SimpleJsonResourceReloadListener {

    private static final Logger LOG = LogUtils.getLogger();
    public static final String FOLDER = "tendon";
    /** Full detail within this many of the creature's heights, and nothing beyond the second number of them. */
    private static final double FINE = 6;
    private static final double SEEN = 12;

    /** One creature in view: its legs, and the pose they were last given. */
    static final class Shown {
        final Rig rig;
        final Walker walker;
        final Pose pose;
        /** The model's own bones, in the pose's order. */
        final Object[] bones;
        double time = Double.NaN;
        long frame;
        final Matrix4d place = new Matrix4d();
        final Vector3d position = new Vector3d();

        Shown(final Rig rig, final Object[] bones) {
            this.rig = rig;
            this.bones = bones;
            this.walker = new Walker(rig);
            this.pose = rig.newPose();
        }
    }

    private Map<ResourceLocation, CreatureFile> files = Map.of();
    private Map<EntityType<?>, ResourceLocation> byType = Map.of();
    /** Per file, the rig fitted to each model met; empty when it did not fit. */
    private final Map<ResourceLocation, Map<Object, Optional<Rig>>> rigs = new HashMap<>();
    private final Map<Entity, Shown> shown = new MapMaker().weakKeys().makeMap();
    private long frames;
    final Recorder recorder = new Recorder();
    private LevelGround ground;
    private Object groundLevel;

    public Creatures() {
        super(new Gson(), FOLDER);
    }

    @Override
    protected void apply(final Map<ResourceLocation, JsonElement> found, final ResourceManager manager, final ProfilerFiller profiler) {
        final Map<ResourceLocation, CreatureFile> read = new TreeMap<>();
        final Map<EntityType<?>, ResourceLocation> types = new HashMap<>();
        for (final Map.Entry<ResourceLocation, JsonElement> e : new TreeMap<>(found).entrySet()) {
            final List<String> problems = new ArrayList<>();
            final CreatureFile file = CreatureFile.read(e.getValue(), problems);
            if (file != null) {
                final ResourceLocation id = ResourceLocation.parse(file.entity());
                final Optional<EntityType<?>> type = BuiltInRegistries.ENTITY_TYPE.getOptional(id);
                if (type.isEmpty()) problems.add("there is no entity " + id);
                else if (types.containsKey(type.get())) problems.add("the entity " + id + " already has a file, " + types.get(type.get()));
                else {
                    read.put(e.getKey(), file);
                    types.put(type.get(), e.getKey());
                }
            }
            for (final String p : problems) LOG.warn("Tendon: {} is left out: {}", path(e.getKey()), p);
        }
        files = read;
        byType = types;
        rigs.clear();
        shown.clear();
        LOG.info("Tendon: {} creature files read, {} left out", read.size(), found.size() - read.size());
    }

    private static String path(final ResourceLocation file) {
        return file.getNamespace() + ":" + FOLDER + "/" + file.getPath() + ".json";
    }

    /** Leaving a world: nothing is remembered of its creatures. */
    void forget() {
        shown.clear();
        ground = null;
        groundLevel = null;
    }

    /** A new frame begins. */
    void frame() {
        frames++;
        // into another dimension: the level left behind goes at once, whether or not a creature is drawn in the new one
        if (groundLevel != Minecraft.getInstance().level) {
            ground = null;
            groundLevel = null;
        }
        if (ground != null) ground.forget();
        recorder.frame(Cost.frame());
    }

    /** The creatures drawn in this frame: one removed, unloaded or hidden behind a hill is not among them. */
    List<Shown> shown() {
        return shown.values().stream().filter(s -> s.frame == frames).toList();
    }

    int files() {
        return files.size();
    }

    /** Whether this creature has a file at all: the cheap question a hook asks of everything it draws. */
    public boolean has(final Entity entity) {
        return ClientConfig.on() && byType.containsKey(entity.getType());
    }

    /**
     * Fits one creature's bones for this drawing.
     *
     * @param partial how far into the tick this drawing is
     * @param before  the drawing position before the renderer turned the model, its size already in it
     * @param top     the drawing position of the model's top bone
     */
    public void fit(final Entity entity, final float partial, final Matrix4f before, final Matrix4f top, final Bones bones) {
        final Minecraft game = Minecraft.getInstance();
        // a creature drawn in a screen stands nowhere
        if (game.level == null || entity.level() != game.level || game.level.getEntity(entity.getId()) != entity) return;
        // a world that was left is drawn once more: nobody can say any longer whether the creature climbs
        if (!ServerSettings.there()) return;
        final Shown s = of(entity, bones);
        if (s == null) return;
        final long start = System.nanoTime();
        s.frame = frames;
        final double time = (entity.tickCount + (double) partial) / 20;
        if (time != s.time) {
            bones.read(s.bones, s.pose);
            s.time = time;
            Frames.place(before, top, s.place);
            s.position.set(Mth.lerp(partial, entity.xOld, entity.getX()), Mth.lerp(partial, entity.yOld, entity.getY()), Mth.lerp(partial, entity.zOld, entity.getZ()));
            if (ground == null || groundLevel != game.level) {
                ground = LevelGround.of(game.level);
                groundLevel = game.level;
            }
            // a client is told of it only when the creature moves or after three seconds, so one that stands still counts too
            final boolean grounded = entity.onGround() || entity.getY() == entity.yOld;
            final double far = Math.sqrt(game.getEntityRenderDispatcher().camera.getPosition().distanceToSqr(entity.position())) / Math.max(0.5, entity.getBbHeight());
            s.walker.measured = recorder.on();
            s.walker.step(s.pose, new Walker.Moment(time, s.position, s.place, far <= SEEN && walks(entity, grounded, s, bones), grounded, entity.isVehicle(), far <= FINE), ground);
            Cost.worked();
            recorder.add(entity.getUUID(), BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString(), s);
        }
        if (s.walker.working()) bones.write(s.bones, s.pose);
        Cost.spent(System.nanoTime() - start);
    }

    private Shown of(final Entity entity, final Bones bones) {
        final ResourceLocation id = byType.get(entity.getType());
        if (id == null) return null;
        final Object model = bones.model();
        final Optional<Rig> rig = rigs.computeIfAbsent(id, k -> new MapMaker().weakKeys().makeMap()).computeIfAbsent(model, m -> {
            final List<String> problems = new ArrayList<>();
            final Rig r = Rig.fit(files.get(id), bones.skeleton(), problems);
            for (final String p : problems) LOG.warn("Tendon: {} does not fit its model, so the creature is drawn without it: {}", path(id), p);
            return Optional.ofNullable(r);
        });
        if (rig.isEmpty()) return null;
        final Shown had = shown.get(entity);
        if (had != null && had.rig == rig.get()) return had;
        final Shown made = new Shown(rig.get(), bones.find(rig.get().bones));
        shown.put(entity, made);
        return made;
    }

    /** Whether the creature is on its feet, so its legs can be fitted to the ground. */
    private static boolean walks(final Entity entity, final boolean grounded, final Shown s, final Bones bones) {
        if (!entity.isAlive() || entity.isPassenger() || !Frames.upright(s.place)) return false;
        if (entity instanceof final LivingEntity living && (living.deathTime > 0 || living.isSleeping() || living.onClimbable() && !grounded)) return false;
        // wading is walking; once the water is past a third of it, it swims
        if (Math.max(entity.getFluidHeight(FluidTags.WATER), entity.getFluidHeight(FluidTags.LAVA)) > entity.getBbHeight() / 3) return false;
        if (s.rig.file.offDuring().isEmpty()) return true;
        return Collections.disjoint(s.rig.file.offDuring(), bones.playing());
    }
}
