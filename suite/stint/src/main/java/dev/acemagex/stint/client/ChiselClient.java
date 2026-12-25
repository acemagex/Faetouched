package dev.acemagex.stint.client;

import dev.acemagex.heddle.api.Drawing;
import dev.acemagex.heddle.api.PickButton;
import dev.acemagex.heddle.api.PickInput;
import dev.acemagex.heddle.api.PickVolume;
import dev.acemagex.heddle.api.Scene;
import dev.acemagex.heddle.api.client.HeddleClientApi;
import dev.acemagex.heddle.api.client.SceneListener;
import dev.acemagex.stint.api.StepState;
import dev.acemagex.stint.api.client.ClientRecord;
import dev.acemagex.stint.api.client.ClientStep;
import dev.acemagex.stint.api.client.ClientStepQuery;
import dev.acemagex.stint.api.client.StepClient;
import dev.acemagex.stint.step.ChiselPicks;
import dev.acemagex.stint.step.ChiselStep;
import dev.acemagex.stint.step.Spread;
import dev.acemagex.stint.step.TraceStep;
import dev.acemagex.stint.step.Tracing;
import dev.acemagex.stint.step.WebDrawing;
import dev.acemagex.stint.work.HalfWorked;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * {@code stint:chisel}'s client half (0.11.0, docs/api-sketch-0.11.md, section 1): every client watching the record draws
 * the line, its uncut stretches in the guide's colour and its cut ones as a groove, each bit of it once
 * ({@link WebDrawing}); the holder alone, while the step is open, has a volume over the faces the line lies on, clicked
 * with the use button. The line stays drawn once the step has passed, for as long as the record is in play, until a
 * finish's light runs along it or another step's line: {@link LightClient} then draws alone.
 *
 * <p>A click's cut goes dark a chunk at a time (0.13.0, {@link Spread}), worked out each tick from the game's time; as a
 * chunk falls due it gives a sound and chips of its rock, each client's own. Client only.
 */
public final class ChiselClient implements StepClient<ChiselStep.Cut>, SceneListener {

    public static final ChiselClient INSTANCE = new ChiselClient();
    private static final PickInput CLICK_USE = PickInput.click(PickButton.USE);

    private static final class Open {
        ClientRecord record;
        List<List<Vec3>> paths = List.of();
        List<byte[]> faces = List.of();
        double spacing;
        long[] cut = new long[0];
        int guide;
        int cutColour;
        float width;
        float grain;
        Tracing.Layout layout;
        Spread.Pace pace;
        List<Spread> spreads = List.of();
        /** By spread number, the last of its chunks heard here. */
        final Map<Integer, Integer> heard = new HashMap<>();
        /** The stations drawn dark now. */
        BitSet dark = new BitSet();
        /** Each path's stretches that lie over no other. */
        List<List<double[]>> once = List.of();
        /** The holder's, and the step still open: it may be clicked. */
        boolean mine;
        Vec3 builtAt;
        /** 0.14.0: whether the player's click would have lifted a piece when this was put, so its picks were left out. */
        boolean lifting;
    }

    private final Map<String, Open> open = new HashMap<>();

    private ChiselClient() {
    }

    /**
     * The step whose line is drawn, a record's scene holding one: the open chisel step with a line, or else the last that
     * has one. Worked out from the record alone, so a client that has watched all along and one that has just come see
     * the same. None while a finish's light runs along any step's line: {@link LightClient} then draws alone.
     */
    static Optional<ClientStep> drawn(final List<ClientStep> steps) {
        if (LightClient.lit(steps).isPresent()) return Optional.empty();
        ClientStep last = null;
        for (final ClientStep s : steps) {
            if (!s.type().equals(ChiselStep.ID) || s.shown().isEmpty() || !s.shown().get().contains("paths", Tag.TAG_LIST)) continue;
            last = s;
            if (s.state() == StepState.PENDING) break;
        }
        return Optional.ofNullable(last);
    }

    @Override
    public void shown(final ClientStepQuery q) {
        final String key = q.record().identity().asKey();
        final ClientStep step = q.step();
        final Optional<ClientStep> drawn = q.record().released() ? Optional.empty() : drawn(q.record().steps());
        if (drawn.isEmpty()) {
            close(key);
            return;
        }
        // told for every chisel step of the record in turn: only the one to draw does anything
        if (!drawn.get().id().equals(step.id())) return;
        final Minecraft mc = Minecraft.getInstance();
        final CompoundTag t = step.shown().get();
        final Open o = open.computeIfAbsent(key, k -> new Open());
        o.record = q.record();
        o.mine = step.state() == StepState.PENDING && mc.player != null && q.record().holders().contains(mc.player.getUUID());
        final Vec3 origin = new Vec3(t.getDouble("ox"), t.getDouble("oy"), t.getDouble("oz"));
        final List<List<Vec3>> paths = new ArrayList<>();
        final List<byte[]> faces = new ArrayList<>();
        for (final Tag pt : t.getList("paths", Tag.TAG_COMPOUND)) {
            final CompoundTag c = (CompoundTag) pt;
            paths.add(TraceStep.unpack(c.getByteArray("q"), origin));
            faces.add(c.getByteArray("f"));
        }
        o.once = WebDrawing.once(paths, faces, t.getFloat("width") * WebDrawing.GROOVE);
        o.paths = paths;
        o.faces = faces;
        o.spacing = t.getDouble("spacing");
        o.cut = t.getLongArray("cut");
        o.guide = t.getInt("guide");
        o.cutColour = t.getInt("cut_colour");
        o.width = t.getFloat("width");
        o.grain = t.getFloat("grain");
        o.layout = Tracing.layout(o.paths, o.spacing);
        spreads(o, t);
        put(o);
        advance(o);
    }

    @Override
    public void forgotten(final ClientStepQuery q) {
        close(q.record().identity().asKey());
    }

    private void close(final String key) {
        final Open o = open.remove(key);
        if (o != null) HeddleClientApi.scenes().remove(ChiselPicks.SCENE, o.record.identity());
    }

    public void clear() {
        for (final String k : List.copyOf(open.keySet())) close(k);
    }

    /**
     * What is spreading, as shown: one not seen before is heard from the chunk it has come to, or from its first when it has
     * only just begun. One the server no longer tells of, its clock a little ahead of this one, still runs to its end here.
     */
    private static void spreads(final Open o, final CompoundTag t) {
        if (t.contains("pace", Tag.TAG_COMPOUND)) o.pace = Spread.pace(t.getCompound("pace"));
        if (o.pace == null) return;
        final List<Spread> told = new ArrayList<>();
        for (final Tag s : t.getList("spreads", Tag.TAG_COMPOUND)) told.add(Spread.read((CompoundTag) s));
        final List<Spread> now = Spread.going(o.spreads, told, o.layout, o.pace, time());
        o.spreads = now;
        o.heard.keySet().retainAll(now.stream().map(Spread::number).toList());
        for (final Spread s : now) o.heard.putIfAbsent(s.number(), s.heardBefore(o.pace, time()));
    }

    private static long time() {
        final Minecraft mc = Minecraft.getInstance();
        return mc.level == null ? 0 : mc.level.getGameTime();
    }

    /** The stations dark at this moment. */
    private static BitSet dark(final Open o) {
        final BitSet cut = BitSet.valueOf(o.cut);
        return o.pace == null ? cut : Spread.dark(o.layout, cut, o.spreads, o.pace, time(), s -> o.heard.getOrDefault(s.number(), -1));
    }

    /** The chunks that have fallen due since the last look: drawn, heard and chipped off. */
    private static void advance(final Open o) {
        if (o.spreads.isEmpty()) return;
        final long now = time();
        for (final Spread s : o.spreads) {
            final int last = s.last(o.layout, o.pace);
            final int to = Math.min(last, s.reached(o.pace, now));
            for (int k = o.heard.getOrDefault(s.number(), to) + 1; k <= to; k++) chunk(o, s, k);
            o.heard.put(s.number(), Math.max(to, o.heard.getOrDefault(s.number(), to)));
        }
        final BitSet dark = dark(o);
        if (!dark.equals(o.dark)) {
            o.dark = dark;
            HeddleClientApi.scenes().get(ChiselPicks.SCENE, o.record.identity()).ifPresent(scene -> {
                for (int p = 0; p < o.paths.size(); p++) {
                    final WebDrawing.Pieces x = pieces(o, p);
                    scene.ribbon(WebDrawing.lineKey(p)).ifPresent(h -> h.marks(x.lineMarks()));
                    scene.ribbon(WebDrawing.grooveKey(p)).ifPresent(h -> h.marks(x.grooveMarks(o.grain)));
                }
            });
        }
        o.spreads = o.spreads.stream().filter(s -> s.end(o.layout, o.pace) > now).toList();
    }

    /** One chunk: its sound at the place clicked, and chips of the rock at each place it darkens. */
    private static void chunk(final Open o, final Spread s, final int k) {
        final ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        o.pace.sound().flatMap(BuiltInRegistries.SOUND_EVENT::getOptional).ifPresent(snd ->
                level.playLocalSound(s.at().x, s.at().y, s.at().z, snd, SoundSource.BLOCKS, Spread.volume(k), s.pitch(k), false));
        if (o.pace.particles() <= 0) return;
        for (final int station : s.places(o.layout, o.pace, k)) {
            final Vec3 at = Spread.middle(o.layout, station);
            final int face = Spread.face(o.layout, o.faces, station);
            final Vec3 n = Vec3.atLowerCornerOf((face >= 0 && face < 6 ? Direction.from3DDataValue(face) : Direction.UP).getNormal());
            final BlockState rock = level.getBlockState(BlockPos.containing(at.subtract(n.scale(0.1))));
            if (rock.isAir()) continue;
            final BlockParticleOption chip = new BlockParticleOption(ParticleTypes.BLOCK, rock);
            for (int i = 0; i < o.pace.particles(); i++) {
                level.addParticle(chip, at.x + n.x * 0.05 + off(level), at.y + n.y * 0.05 + off(level), at.z + n.z * 0.05 + off(level), n.x * 0.1, n.y * 0.1, n.z * 0.1);
            }
        }
    }

    private static double off(final ClientLevel level) {
        return (level.random.nextDouble() - 0.5) * 0.08;
    }

    private static WebDrawing.Pieces pieces(final Open o, final int path) {
        return WebDrawing.pieces(o.once.get(path), o.layout, o.dark, path, o.cutColour, o.guide);
    }

    /** Each client tick: what is spreading goes on; and the holder's faces chosen again once the player has moved a block (a line may lie on more than one volume holds). */
    public void tick() {
        final Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        for (final Open o : open.values()) advance(o);
        for (final Open o : open.values()) if (o.mine && (o.builtAt == null || o.lifting != HalfWorked.lifting(mc.player) || o.builtAt.distanceToSqr(mc.player.getEyePosition()) >= 1)) put(o);
    }

    private static void put(final Open o) {
        final Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        o.dark = dark(o);
        final List<Drawing> drawings = new ArrayList<>();
        for (int p = 0; p < o.paths.size(); p++) {
            drawings.addAll(WebDrawing.ribbons(p, WebDrawing.points(mc.level.dimension(), o.paths.get(p), o.faces.get(p)), o.width,
                    pieces(o, p), o.grain));
        }
        Scene scene = Scene.of(o.record.identity()).withDrawings(drawings);
        final List<PickVolume> volumes = o.mine ? TraceClient.volumes(o.record, o.paths, CLICK_USE) : List.of();
        if (!volumes.isEmpty()) scene = scene.withPicks(volumes);
        HeddleClientApi.scenes().put(ChiselPicks.SCENE, scene);
        o.builtAt = mc.player.getEyePosition();
        o.lifting = HalfWorked.lifting(mc.player);
    }

    /** Test and diagnosis: what this client holds of a record's chisel step ("none" when nothing). */
    public String describe(final String key) {
        final Open o = open.get(key);
        if (o == null) return "none";
        return "paths=" + o.paths.size() + " cut=" + BitSet.valueOf(o.cut).cardinality() + "/" + o.layout.total() + " dark=" + o.dark.cardinality() + " mine=" + o.mine;
    }
}
