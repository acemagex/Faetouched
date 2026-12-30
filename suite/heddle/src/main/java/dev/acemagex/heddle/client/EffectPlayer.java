package dev.acemagex.heddle.client;

import com.google.gson.JsonElement;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.AnchorFrame;
import dev.acemagex.heddle.api.AnchorFrames;
import dev.acemagex.heddle.api.EffectCall;
import dev.acemagex.heddle.api.client.ClientEffects;
import dev.acemagex.heddle.client.effect.LayeredEffects;
import dev.acemagex.heddle.client.effect.LiveEffects;
import dev.acemagex.heddle.client.effect.MomentRun;
import dev.acemagex.heddle.client.effect.Preview;
import dev.acemagex.heddle.client.effect.SpellEffects;
import dev.acemagex.heddle.effect.LayeredEffect;
import dev.acemagex.heddle.effect.LiveFolder;
import dev.acemagex.heddle.effect.SpellFile;
import dev.acemagex.heddle.scene.EffectFile;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.RandomSource;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.slf4j.Logger;

/**
 * The effect slot on the client (H7; suite/heddle/docs/scenes-picking-and-effects.md): effect files from {@code heddle_effects/}, read at
 * each resource reload; a call played through Photon when Photon is present, its hook on and the file names a Photon
 * effect Photon has, else as vanilla particles. An unknown effect, or a file or particle that fails to read, is logged
 * once and plays nothing; a moment of a spell shows the plain mark and says why (0.28.0). Client thread only. Internal.
 */
final class EffectPlayer extends SimpleJsonResourceReloadListener implements ClientEffects {

    private static final Logger LOG = LogUtils.getLogger();
    static final String FOLDER = "heddle_effects";

    private final ClientEntities entities;
    private final Hooks hooks;
    private volatile Map<ResourceLocation, EffectFile> files = Map.of();
    /** Empty for one that cannot be read, so that it is not read again for every burst. */
    private final Map<JsonElement, Optional<ParticleOptions>> particles = new HashMap<>();
    private final Set<String> logged = new HashSet<>();
    private final RandomSource random = RandomSource.create();
    // 0.26.0: the layered files (format 2), read beside the plain ones, and live from disk while somebody makes them
    // 0.28.0: the spell files (.spellfx), which Photon plays whatever photon_colour says: that switch is about calls nobody had seen
    private final SpellEffects spells = new SpellEffects(() -> hooks().effects().map(EffectHook::spells), EffectPlayer::unplayable);
    private final LayeredEffects layered = new LayeredEffects(ClientConfig::effectSprites, new Handles(), spells);
    private final LiveEffects fromDisk = new LiveEffects(spells::read, this::changed);
    private final Preview preview = new Preview(layered, (at, scale) -> (fx, argb) -> photonAt(at, scale, fx, argb));
    private final SpellFileService spellFiles = new SpellFileService(spells, this::liveFolders, () -> readLive(true));
    private boolean liveBegun;
    /** Why files were refused at the last live change: told again only for a file saved again, or for another reason. */
    private Map<ResourceLocation, String> whyBefore = Map.of();
    private Map<ResourceLocation, JsonElement> packFiles = Map.of();
    private Map<ResourceLocation, JsonElement> packLayers = Map.of();
    private volatile Map<ResourceLocation, JsonElement> layersRead = Map.of();
    private Map<ResourceLocation, DataResult<SpellFile>> packSpells = Map.of();
    private volatile Map<ResourceLocation, DataResult<CompoundTag>> projectsRead = Map.of();

    EffectPlayer(final ClientEntities entities, final Hooks hooks) {
        super(new com.google.gson.Gson(), FOLDER);
        this.entities = entities;
        this.hooks = hooks;
    }

    @Override
    protected Map<ResourceLocation, JsonElement> prepare(final ResourceManager manager, final ProfilerFiller profiler) {
        final Map<ResourceLocation, JsonElement> layers = new HashMap<>();
        scanDirectory(manager, LiveFolder.LAYERS, new com.google.gson.Gson(), layers);
        layersRead = layers;
        final Map<ResourceLocation, DataResult<CompoundTag>> projects = new HashMap<>();
        SPELLS.listMatchingResources(manager).forEach((path, resource) -> projects.put(SPELLS.fileToId(path), project(resource)));
        projectsRead = projects;
        return super.prepare(manager, profiler);
    }

    private static DataResult<CompoundTag> project(final Resource from) {
        try (java.io.BufferedReader r = from.openAsReader()) {
            return SpellFile.parse(r.lines().collect(java.util.stream.Collectors.joining("\n")));
        } catch (final java.io.IOException | RuntimeException e) {   // one file must not end the whole reload
            return DataResult.error(() -> "it could not be opened: " + e.getMessage());
        }
    }

    private Hooks hooks() {
        return hooks;
    }

    /** Told once of each effect until the files are read again; what is seen meanwhile is the plain mark. */
    private static void unplayable(final ResourceLocation effect, final String why) {
        LOG.error("Heddle: effect {} can't be played, so a plain mark shows: {} (it belongs in assets/{}/{}/{}, as {} or .json)", effect, why, effect.getNamespace(), FOLDER, effect.getPath(), SpellFile.ENDING);
        chat(effect + " can't be played, so a plain mark shows: " + why);
    }

    private static void chat(final String text) {
        final Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) mc.player.displayClientMessage(net.minecraft.network.chat.Component.literal("[heddle] " + text), false);
    }

    @Override
    protected void apply(final Map<ResourceLocation, JsonElement> read, final ResourceManager manager, final ProfilerFiller profiler) {
        packFiles = read;
        packLayers = layersRead;
        final Map<ResourceLocation, DataResult<SpellFile>> projects = new HashMap<>();
        projectsRead.forEach((id, p) -> projects.put(id, p.flatMap(spells::read)));
        projectsRead = Map.of();   // not held in memory beside what was made of them
        packSpells = projects;
        fromDisk.reloaded();
        settle(false);
        anew();
        LOG.info("Heddle: {} effect files, {} of them layered; {} spell files", files.size() + layered.files().size(), layered.files().size(), spells.files().size());
    }

    /** Reads every file as it is now, the packs' with what is live over them; the layered ones and the spell files refused, with why. */
    private Map<ResourceLocation, String> settle(final boolean keep) {
        final Map<ResourceLocation, JsonElement> two = new HashMap<>();
        final Map<ResourceLocation, EffectFile> out = new HashMap<>();
        final Map<ResourceLocation, String> refused = new java.util.TreeMap<>();
        fromDisk.effectsOver(packFiles).forEach((id, json) -> {
            if (LayeredEffect.meant(json)) {
                two.put(id, json);
                return;
            }
            try {   // one bad file is left out, never the whole resource reload
                final DataResult<EffectFile> f = EffectFile.read(json);
                f.resultOrPartial(msg -> {
                    LOG.error("Heddle: effect file {} not read: {}", id, msg);
                    refused.put(id, msg);
                    if (keep && files.containsKey(id)) out.put(id, files.get(id));
                }).ifPresent(e -> out.put(id, e));
            } catch (final RuntimeException e) {
                LOG.error("Heddle: effect file {} not read", id, e);
            }
        });
        files = Map.copyOf(out);
        particles.clear();
        refused.putAll(layered.read(two, fromDisk.layersOver(packLayers), keep).refused());
        refused.putAll(spells.files(fromDisk.spellsOver(packSpells), keep));
        return refused;
    }

    /** What is held, or shown in the preview, begun again from the files as they are now. */
    private void anew() {
        for (final Live l : live.values()) if (l.layered != null) l.layered = layered.again(l.layered).orElse(l.layered);
        preview.again();
    }

    /** Whether a call is for a layered effect or a spell's moment. A plain file under the very ID goes before a moment of another. */
    private boolean isLayered(final EffectCall call) {
        return !files.containsKey(call.effect()) && (layered.has(call.effect()) || dev.acemagex.heddle.effect.EffectMoment.split(call.effect()).isPresent());
    }

    /** Files saved while the game runs: read, and what is held or shown in the preview begun anew with them. */
    private void changed(final LiveFolder.Change c) {
        final Map<ResourceLocation, String> refused = settle(true);
        LOG.info("Heddle: read live: effects {}, layers {}, spells {}, not read: {}", c.effects().keySet(), c.layers().keySet(), c.spells().keySet(), c.broken().size() + refused.size());
        anew();
        refused.forEach(preview::refused);
        final String whys = java.util.stream.Stream.concat(c.broken().entrySet().stream().map(e -> e.getKey() + ": " + e.getValue()),
                refused.entrySet().stream().filter(e -> c.effects().containsKey(e.getKey()) || c.spells().containsKey(e.getKey()) || !e.getValue().equals(whyBefore.get(e.getKey()))).map(e -> e.getKey() + ": " + e.getValue()))
                .collect(java.util.stream.Collectors.joining("; "));
        whyBefore = refused;
        if (!whys.isEmpty()) chat("Not read, and what was read of it before plays on: " + whys);
    }

    LayeredEffects layered() {
        return layered;
    }

    Preview preview() {
        return preview;
    }

    void readLive(final boolean on) {
        if (!on) {
            fromDisk.stop();
            return;
        }
        fromDisk.start(liveFolders());
    }

    private java.util.List<java.nio.file.Path> liveFolders() {
        final java.nio.file.Path game = Minecraft.getInstance().gameDirectory.toPath();
        return ClientConfig.liveEffectFolders().stream().map(game::resolve).toList();
    }

    /** For an editor of spell files (0.29.0). */
    SpellFileService spellFiles() {
        return spellFiles;
    }

    /** What Photon does for the layered effects, whose layers may be Photon's. */
    private final class Handles implements LayeredEffects.PhotonHandles {
        @Override
        public void move(final Object handle, final Vec3 to) {
            guardedPhoton(() -> {
                hooks.effects().ifPresent(h -> h.move(handle, to));
                return null;
            });
        }

        @Override
        public void finish(final Object handle) {
            guardedPhoton(() -> {
                hooks.effects().ifPresent(h -> h.finish(handle));
                return null;
            });
        }
    }

    /** A Photon layer is moved, coloured and let go through Photon's handle calls, so it goes by their switch. */
    private boolean photonLayers() {
        return hooks.effects().isPresent() && ClientConfig.photonTint();
    }

    /** A layered effect begun where a run is; empty when it has nothing to show. */
    private Optional<MomentRun> layered(final dev.acemagex.heddle.api.EffectRun run, final int ticks) {
        final EffectCall c = run.call();
        return layered.begin(c.effect(), ticks, c.scale(), c.argb(), c.second(), () -> place(run),
                (fx, argb) -> {
                    final ClientLevel level = Minecraft.getInstance().level;
                    return level == null || !photonLayers() ? null : startPhoton(level, run, fx, argb);
                });
    }

    private Optional<MomentRun.Place> place(final dev.acemagex.heddle.api.EffectRun run) {
        final ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return Optional.empty();
        final ClientFrames frames = new ClientFrames(level, entities, 1F);
        final Optional<Vec3> to = run.to().flatMap(t -> frames.frame(run.call().target(), t)).map(AnchorFrame.Frame::origin);
        return frames.frame(run.call().target(), run.call().at())
                .map(f -> new MomentRun.Place(f.origin(), AnchorFrames.directionToWorld(f, new Vec3(0, 1, 0)).toVector3f().normalize(), to));
    }

    private Object photonAt(final Vec3 at, final float scale, final ResourceLocation fx, final int argb) {
        final ClientLevel level = Minecraft.getInstance().level;
        if (level == null || !photonLayers()) return null;
        final BlockPos block = BlockPos.containing(at);
        return guardedPhoton(() -> hooks.effects().get().startAt(level, block, at.subtract(Vec3.atCenterOf(block)), new org.joml.Quaternionf(), scale, fx, argb));
    }

    /** The effect files read (for the test command). */
    Set<ResourceLocation> ids() {
        return files.keySet();
    }

    @Override
    public void play(final EffectCall call) {
        final Minecraft mc = Minecraft.getInstance();
        final ClientLevel level = mc.level;
        if (level == null) return;
        if (isLayered(call)) {
            layered(dev.acemagex.heddle.api.EffectRun.once(call), 0);
            return;
        }
        final EffectFile file = files.get(call.effect());
        if (file == null) {
            once("unknown " + call.effect(), "Heddle: no effect file {} ({}/{}.json); nothing played", call.effect(), FOLDER, call.effect().getPath());
            return;
        }
        final ClientFrames frames = new ClientFrames(level, entities, 1F);
        final Optional<AnchorFrame.Frame> f = frames.frame(call.target(), call.at());
        if (f.isEmpty()) return;
        final Vec3 at = f.get().origin();
        final Vec3 normal = AnchorFrames.directionToWorld(f.get(), new Vec3(0, 1, 0));
        if (file.photon().isPresent() && hooks.effects().isPresent()) {
            final EffectHook hook = hooks.effects().get();
            try {
                if (hook.has(file.photon().get()) && photon(level, frames, hook, call, file.photon().get(), f.get(), at, normal)) return;
                once("photon " + file.photon().get(), "Heddle: Photon has no effect {}; {} plays its particles", file.photon().get(), call.effect());
            } catch (final RuntimeException | LinkageError e) {
                once("photon failed " + call.effect(), "Heddle: Photon failed for {}; its particles play", call.effect(), e);
            }
        }
        particles(level, call, file, at, normal);
    }

    private boolean photon(final ClientLevel level, final ClientFrames frames, final EffectHook hook, final EffectCall call, final ResourceLocation fx,
                           final AnchorFrame.Frame f, final Vec3 at, final Vec3 normal) {
        if (call.at() instanceof Anchor.EntityPoint p) {
            final Entity e = frames.entity(p.uuid());
            if (e == null) return false;
            return hook.playOn(level, e, at.subtract(e.getEyePosition()), f.rotation(), call.scale(), fx);
        }
        // from the open block in front of the face, so breaking the face's own block does not end it (the analyst's 8)
        final BlockPos block = BlockPos.containing(at.add(normal.scale(0.5)));
        return hook.playAt(level, block, at.subtract(Vec3.atCenterOf(block)), f.rotation(), call.scale(), fx);
    }

    private void particles(final ClientLevel level, final EffectCall call, final EffectFile file, final Vec3 at, final Vec3 normal) {
        particles(level, call, file, at, normal, -1);
    }

    /** Each burst of the file at a point; {@code count} in place of each burst's own when 0 or more (a line's points, 0.11.0). */
    private void particles(final ClientLevel level, final EffectCall call, final EffectFile file, final Vec3 at, final Vec3 normal, final int count) {
        for (final EffectFile.Burst b : file.particles()) {
            ParticleOptions options = particles.computeIfAbsent(b.particle(), j -> {
                final DataResult<ParticleOptions> r = ParticleTypes.CODEC.parse(RegistryOps.create(JsonOps.INSTANCE, level.registryAccess()), j);
                return r.resultOrPartial(msg -> once("particle " + call.effect() + j, "Heddle: a particle of {} not read: {}", call.effect(), msg));
            }).orElse(null);
            if (options == null) continue;
            if (b.tint() && call.argb() != 0 && options instanceof DustParticleOptions dust) {
                final int c = call.argb();
                options = new DustParticleOptions(new Vector3f(((c >> 16) & 255) / 255F, ((c >> 8) & 255) / 255F, (c & 255) / 255F),
                        Math.min(4F, dust.getScale() * call.scale()));
            }
            final double spread = b.spread() * call.scale();
            // off the face it is played on; for a small effect less, or it would begin above a small body's head
            final Vec3 from = at.add(normal.scale(0.05 * Math.min(1, call.scale())));
            final int n = count >= 0 ? count : b.count();
            for (int i = 0; i < n; i++) {
                final double x = from.x + random.nextGaussian() * spread;
                final double y = from.y + random.nextGaussian() * spread;
                final double z = from.z + random.nextGaussian() * spread;
                final Vec3 v = normal.scale(b.speed()).add(random.nextGaussian() * b.speed() * 0.5, random.nextGaussian() * b.speed() * 0.5,
                        random.nextGaussian() * b.speed() * 0.5);
                level.addParticle(options, x, y, z, v.x, v.y, v.z);
            }
        }
    }

    // ---------- 0.11.0: effect runs (suite/heddle/docs/scenes-picking-and-effects.md) ----------

    /** A run playing on this client: its ticks left, the ticks to its next replay, and a Photon handle if one plays it. */
    static final class Live {
        final dev.acemagex.heddle.api.EffectRun run;
        int left;
        int untilRepeat;
        Object photon;
        MomentRun layered;
        boolean ofLayers;
        boolean beam;
        dev.acemagex.heddle.scene.RunCountdown count;

        Live(final dev.acemagex.heddle.api.EffectRun run, final int left) {
            this.run = run;
            this.left = left;
        }
    }

    private final Map<Long, Live> live = new HashMap<>();
    private long localIds;
    /** The level the live runs play in: a new level (a change of dimension, a new world) ends them all. */
    private ClientLevel runsLevel;

    @Override
    public void play(final dev.acemagex.heddle.api.EffectRun run) {
        if (run.ticks() != 0) throw new IllegalArgumentException("play takes a run played once (ticks 0); start a timed one");
        playOnce(run);
    }

    @Override
    public dev.acemagex.heddle.api.client.ClientEffectHandle start(final dev.acemagex.heddle.api.EffectRun run) {
        if (run.ticks() < 1) throw new IllegalArgumentException("start takes a timed run (ticks 1 or more); play one played once");
        final long id = --localIds;   // this client's own runs count down from -1; the server's up from 1
        begin(id, run, run.ticks());
        return new dev.acemagex.heddle.api.client.ClientEffectHandle() {
            @Override
            public boolean live() {
                return live.containsKey(id);
            }

            @Override
            public void stop() {
                end(id);
            }
        };
    }

    /** {@code heddle:effect_run}: once (id 0 or no ticks), or a run under its id, replacing one already there. */
    void receive(final dev.acemagex.heddle.scene.ScenePayloads.EffectRunMsg m) {
        if (m.id() == 0 || m.ticksLeft() == 0) {
            if (m.run().ticks() == 0) playOnce(m.run());
            return;
        }
        begin(m.id(), m.run(), m.ticksLeft());
    }

    /** {@code heddle:effect_stop}. */
    void receive(final dev.acemagex.heddle.scene.ScenePayloads.EffectStop m) {
        end(m.id());
    }

    private void playOnce(final dev.acemagex.heddle.api.EffectRun run) {
        final EffectCall call = run.call();
        if (isLayered(call)) {
            layered(run, 0);
            return;
        }
        if (run.to().isEmpty() && call.argb() == 0) {   // as 0.10.0 draws it
            play(call);
            return;
        }
        final Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        final EffectFile file = file(call);
        if (file == null) return;
        if (run.to().isPresent() && beamOn(file)) {
            // a beam played once shows for the file's repeat, as a short run
            begin(--localIds, run.withTicks(file.repeat()), file.repeat());
            return;
        }
        // a colour: Photon tinted when its switch is on (unseen), else, or when it could not start, vanilla in the colour
        if (run.to().isEmpty() && tintOn(file) && startPhoton(mc.level, run, file.photon().get(), call.argb()) != null) return;
        drawVanilla(mc.level, run, file);
    }

    private void begin(final long id, final dev.acemagex.heddle.api.EffectRun run, final int ticks) {
        final Live was = live.get(id);
        if (was != null && was.layered != null) was.layered.replace();   // the server sends a run again when its chunk comes again: no fade between
        end(id);
        final Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        if (mc.level != runsLevel) endAll();
        runsLevel = mc.level;
        if (isLayered(run.call())) {
            final Live l = keep(id, run, ticks, 100);
            l.ofLayers = true;
            l.layered = layered(run, ticks).orElse(null);
            return;
        }
        final EffectFile file = file(run.call());
        if (file == null) return;
        draw(id, keep(id, run, ticks, file.repeat()));
    }

    /** A run is live from here on, its count at the start. */
    Live keep(final long id, final dev.acemagex.heddle.api.EffectRun run, final int ticks, final int repeat) {
        final Live l = new Live(run, ticks);
        l.count = new dev.acemagex.heddle.scene.RunCountdown(ticks, repeat);
        live.put(id, l);
        return l;
    }

    boolean isLive(final long id) {
        return live.containsKey(id);
    }

    /** Another level: the runs end, and the particles are read again, since another world's registries may hold what these lacked. */
    private void endAll() {
        for (final Long id : java.util.List.copyOf(live.keySet())) end(id);
        particles.clear();
    }

    private void end(final long id) {
        final Live l = live.remove(id);
        if (l != null && l.layered != null) l.layered.stop();
        if (l != null && l.photon != null && hooks.effects().isPresent()) {
            try {
                hooks.effects().get().stop(l.photon);
            } catch (final RuntimeException | LinkageError e) {
                once("photon stop", "Heddle: Photon failed to stop an effect", e);
            }
        }
    }

    /** Each client tick: runs count down, end when over or when an anchor's entity is gone, replay their vanilla bursts. */
    void tick() {
        if (!liveBegun && Minecraft.getInstance().level != null) {   // once: /heddle effects live off holds until the game is closed
            liveBegun = true;
            if (ClientConfig.liveEffects()) readLive(true);
        }
        runs();
        layered.tick();
        preview.tick();
    }

    private void runs() {
        final Minecraft mc = Minecraft.getInstance();
        // a new level (a change of dimension swaps levels without passing through none): the old level's runs end
        if (mc.level == null || mc.level != runsLevel) {
            endAll();
            runsLevel = mc.level;
            return;
        }
        // the client ticks on in a paused game, where particles wait to burst all at once, and layers and the server's count stand still
        runs(mc.level, mc.isPaused() || !mc.level.tickRateManager().runsNormally());
    }

    /** One tick of the runs of the level shown; {@code still} while the game is paused or frozen, when none of them counts. */
    void runs(final ClientLevel level, final boolean still) {
        for (final Map.Entry<Long, Live> e : java.util.List.copyOf(live.entrySet())) {
            final Live l = e.getValue();
            if (l.ofLayers && still) continue;
            final EffectFile file = files.get(l.run.call().effect());
            final dev.acemagex.heddle.scene.RunCountdown.Step step = l.count.tick(file == null ? 5 : file.repeat(), still);
            if (step == dev.acemagex.heddle.scene.RunCountdown.Step.END || !anchored(level, l.run)) {
                end(e.getKey());
                continue;
            }
            if (l.ofLayers) continue;
            if (l.photon != null && !photonAlive(l.photon)) l.photon = null;   // restarted at the next draw
            if (step == dev.acemagex.heddle.scene.RunCountdown.Step.DRAW) draw(e.getKey(), l);
        }
    }

    /** Whether a Photon handle still plays; a failing hook is taken as ended (logged once), never thrown into the tick. */
    private boolean photonAlive(final Object handle) {
        if (hooks.effects().isEmpty()) return false;
        try {
            return hooks.effects().get().alive(handle);
        } catch (final RuntimeException | LinkageError e) {
            once("photon alive", "Heddle: Photon failed to say whether an effect plays; taken as ended", e);
            return false;
        }
    }

    /** Each frame: beams aimed between their anchors as they move. */
    void frame() {
        preview.frame();
        final Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || hooks.effects().isEmpty()) return;
        for (final Live l : live.values()) {
            if (!l.beam || l.photon == null) continue;
            final Optional<Vec3[]> ends = ends(mc.level, l.run, mc.getTimer().getGameTimeDeltaPartialTick(false));
            if (ends.isEmpty()) continue;
            try {
                hooks.effects().get().aim(l.photon, ends.get()[0], ends.get()[1]);
            } catch (final RuntimeException | LinkageError e) {
                once("photon aim", "Heddle: Photon failed to aim a beam; it is left where it was", e);
            }
        }
    }

    private void draw(final long id, final Live l) {
        final Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        final EffectFile file = file(l.run.call());
        if (file == null) {
            end(id);   // its file went in a resource reload: its Photon effect, if any, stops too
            return;
        }
        if (l.photon == null) {
            if (l.run.to().isPresent() && beamOn(file)) {
                final Optional<Vec3[]> ends = ends(mc.level, l.run, 1F);
                if (ends.isPresent()) {
                    l.photon = guardedPhoton(() -> hooks.effects().get().beam(mc.level, ends.get()[0], ends.get()[1], file.beamWidth(), l.run.call().argb()));
                    l.beam = l.photon != null;
                }
            } else if (l.run.to().isEmpty() && tintOn(file)) {
                // a run kept for a while needs Photon's handle calls (alive, stop), like its colour: behind photon_colour
                l.photon = startPhoton(mc.level, l.run, file.photon().get(), l.run.call().argb());
            }
        }
        if (l.photon == null) drawVanilla(mc.level, l.run, file);
    }

    private boolean tintOn(final EffectFile file) {
        return ClientConfig.photonTint() && file.photon().isPresent() && hooks.effects().isPresent();
    }

    private boolean beamOn(final EffectFile file) {
        return ClientConfig.photonBeam() && hooks.effects().isPresent();
    }

    private Object guardedPhoton(final java.util.function.Supplier<Object> start) {
        try {
            return start.get();
        } catch (final RuntimeException | LinkageError e) {
            once("photon run failed", "Heddle: Photon failed for an effect run; its particles play", e);
            return null;
        }
    }

    /** A Photon effect at the run's one anchor, coloured when the run asks; a handle, or null. Unseen with a colour. */
    private Object startPhoton(final ClientLevel level, final dev.acemagex.heddle.api.EffectRun run, final ResourceLocation fx, final int argb) {
        final EffectCall call = run.call();
        final ClientFrames frames = new ClientFrames(level, entities, 1F);
        final Optional<AnchorFrame.Frame> f = frames.frame(call.target(), call.at());
        if (f.isEmpty()) return null;
        final EffectHook hook = hooks.effects().get();
        final Vec3 at = f.get().origin();
        final Vec3 normal = AnchorFrames.directionToWorld(f.get(), new Vec3(0, 1, 0));
        return guardedPhoton(() -> {
            if (!hook.has(fx)) {
                once("photon " + fx, "Heddle: Photon has no effect {}, which {} names", fx, call.effect());
                return null;
            }
            if (call.at() instanceof Anchor.EntityPoint p) {
                final Entity e = frames.entity(p.uuid());
                return e == null ? null : hook.startOn(level, e, at.subtract(e.getEyePosition()), f.get().rotation(), call.scale(), fx, argb);
            }
            final BlockPos block = BlockPos.containing(at.add(normal.scale(0.5)));
            return hook.startAt(level, block, at.subtract(Vec3.atCenterOf(block)), f.get().rotation(), call.scale(), fx, argb);
        });
    }

    /** Vanilla particles: at the one anchor, or one point every line step between the two. */
    private void drawVanilla(final ClientLevel level, final dev.acemagex.heddle.api.EffectRun run, final EffectFile file) {
        final EffectCall call = run.call();
        final ClientFrames frames = new ClientFrames(level, entities, 1F);
        final Optional<AnchorFrame.Frame> f = frames.frame(call.target(), call.at());
        if (f.isEmpty()) return;
        final Vec3 normal = AnchorFrames.directionToWorld(f.get(), new Vec3(0, 1, 0));
        if (run.to().isEmpty()) {
            particles(level, call, file, f.get().origin(), normal);
            return;
        }
        final Optional<AnchorFrame.Frame> g = frames.frame(call.target(), run.to().get());
        if (g.isEmpty()) return;
        for (final Vec3 p : EffectFile.linePoints(f.get().origin(), g.get().origin(), file.line().step())) {
            particles(level, call, file, p, normal, file.line().count());
        }
    }

    private Optional<Vec3[]> ends(final ClientLevel level, final dev.acemagex.heddle.api.EffectRun run, final float partial) {
        if (run.to().isEmpty()) return Optional.empty();
        final ClientFrames frames = new ClientFrames(level, entities, partial);
        final Optional<AnchorFrame.Frame> f = frames.frame(run.call().target(), run.call().at());
        final Optional<AnchorFrame.Frame> g = frames.frame(run.call().target(), run.to().get());
        return f.isPresent() && g.isPresent() ? Optional.of(new Vec3[] {f.get().origin(), g.get().origin()}) : Optional.empty();
    }

    /** Whether every entity anchor of a run is still here (a run ends when its entity is gone). */
    private boolean anchored(final ClientLevel level, final dev.acemagex.heddle.api.EffectRun run) {
        final ClientFrames frames = new ClientFrames(level, entities, 1F);
        if (run.call().at() instanceof Anchor.EntityPoint p && frames.entity(p.uuid()) == null) return false;
        return !(run.to().isPresent() && run.to().get() instanceof Anchor.EntityPoint q && frames.entity(q.uuid()) == null);
    }

    private EffectFile file(final EffectCall call) {
        final EffectFile file = files.get(call.effect());
        if (file == null) once("unknown " + call.effect(), "Heddle: no effect file {} ({}/{}.json); nothing played", call.effect(), FOLDER, call.effect().getPath());
        return file;
    }

    private void once(final String key, final String message, final Object... args) {
        if (logged.add(key)) LOG.warn(message, args);
    }

    /** Spell files' paths: {@code assets/<ns>/heddle_effects/<path>.spellfx}. */
    private static final FileToIdConverter SPELLS = new FileToIdConverter(FOLDER, SpellFile.ENDING);

    /** Effect files' paths: {@code assets/<ns>/heddle_effects/<path>.json}. */
    static final FileToIdConverter FILES = FileToIdConverter.json(FOLDER);
}
