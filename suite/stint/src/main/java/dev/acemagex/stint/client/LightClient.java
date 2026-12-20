package dev.acemagex.stint.client;

import dev.acemagex.heddle.api.Drawing;
import dev.acemagex.heddle.api.Scene;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.heddle.api.client.HeddleClientApi;
import dev.acemagex.heddle.api.client.SceneHandle;
import dev.acemagex.stint.Stint;
import dev.acemagex.stint.api.client.ClientRecord;
import dev.acemagex.stint.api.client.ClientStep;
import dev.acemagex.stint.run.Engine;
import dev.acemagex.stint.step.TraceStep;
import dev.acemagex.stint.step.Tracing;
import dev.acemagex.stint.step.WebDrawing;
import dev.acemagex.stint.step.WebLight;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/**
 * A finish's light (0.11.0, docs/api-sketch-0.11.md, section 4): the line of the step it runs along, lit from its start to
 * a front that moves on each frame, and lit whole once it is through; past the front the line as the chisel left it, the
 * chisel's own drawing gone meanwhile, so every bit of it is drawn once ({@link WebDrawing}, 0.12.1). A stretch whose
 * block has gone goes with it. Since when it runs comes with the step's shown data, so whoever starts watching midway sees what the others see.
 * Client only.
 */
public final class LightClient {

    public static final LightClient INSTANCE = new LightClient();
    public static final ResourceLocation SCENE = Stint.id("light");

    private static final class Lit {
        TargetIdentity identity;
        long start;
        int ticks;
        int colour;
        /** What the chisel cut, and its two colours; for a trace, whose line ends with its step, only the light is drawn. */
        boolean chisel;
        Tracing.Layout layout;
        BitSet cut = new BitSet();
        int cutColour;
        float grain;
        int guide;
        /** Each path's stretches to draw on standing blocks, how far along the whole line it starts, and the whole line's length. */
        final List<List<double[]>> drawnOf = new ArrayList<>();
        final List<Double> before = new ArrayList<>();
        double total;
        /** The front last drawn; under 0 for not yet. */
        double drawn = -1;
    }

    private final Map<String, Lit> lit = new HashMap<>();

    private LightClient() {
    }

    /** The step whose line a finish's light runs along, if one does. */
    static Optional<ClientStep> lit(final List<ClientStep> steps) {
        return steps.stream().filter(s -> light(s.shown()).isPresent() && s.shown().get().contains("paths", Tag.TAG_LIST)).findFirst();
    }

    /** The light a step's shown data carries, if a finish runs along it. */
    private static Optional<CompoundTag> light(final Optional<CompoundTag> shown) {
        return shown.filter(t -> t.contains(Engine.FINISH, Tag.TAG_COMPOUND)).map(t -> t.getCompound(Engine.FINISH));
    }

    /** A path's stretches to draw: those on standing blocks, or the whole of one whose line is not on the target at all. */
    static List<double[]> standing(final CompoundTag light, final List<Vec3> path, final List<BlockPos> members) {
        return light.getBoolean("off") ? List.of(new double[] {0, Double.MAX_VALUE}) : WebLight.standing(path, members);
    }

    /** A record arrived or changed: its light, when a finish runs on it. */
    void update(final ClientRecord r) {
        final String key = r.identity().asKey();
        final Optional<ClientStep> step = r.released() ? Optional.empty() : lit(r.steps());
        if (step.isEmpty()) {
            remove(r.identity());
            return;
        }
        put(key, r, step.get().shown().get(), light(step.get().shown()).get());
    }

    private void put(final String key, final ClientRecord r, final CompoundTag t, final CompoundTag light) {
        final Lit l = new Lit();
        l.identity = r.identity();
        l.start = light.getLong("start");
        l.ticks = light.getInt("ticks");
        l.colour = light.getInt("colour");
        final Vec3 origin = new Vec3(t.getDouble("ox"), t.getDouble("oy"), t.getDouble("oz"));
        // the chisel's width stands beside its line, the trace's in its look
        final float width = t.contains("width") ? t.getFloat("width") : t.getCompound("look").getFloat("width");
        final Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        l.chisel = t.contains("cut");
        l.cut = BitSet.valueOf(t.getLongArray("cut"));
        l.cutColour = t.getInt("cut_colour");
        l.grain = t.getFloat("grain");
        l.guide = t.getInt("guide");
        final List<List<Vec3>> paths = new ArrayList<>();
        final List<byte[]> faces = new ArrayList<>();
        for (final Tag pt : t.getList("paths", Tag.TAG_COMPOUND)) {
            final CompoundTag c = (CompoundTag) pt;
            paths.add(TraceStep.unpack(c.getByteArray("q"), origin));
            faces.add(c.getByteArray("f"));
        }
        l.layout = Tracing.layout(paths, l.chisel ? t.getDouble("spacing") : 1);
        // a trace's light is as wide as its line, the chisel's fills the groove
        final float wide = (width > 0 ? width : 0.04F) / (l.chisel ? 1 : WebDrawing.GROOVE);
        final List<List<double[]>> once = WebDrawing.once(paths, faces, wide * WebDrawing.GROOVE);
        final List<Drawing> ribbons = new ArrayList<>();
        for (int p = 0; p < paths.size(); p++) {
            l.drawnOf.add(WebDrawing.both(once.get(p), standing(light, paths.get(p), r.members())));
            l.before.add(l.total);
            l.total += l.layout.lengths()[p];
            ribbons.addAll(WebDrawing.ribbons(p, WebDrawing.points(mc.level.dimension(), paths.get(p), faces.get(p)), wide, WebDrawing.Pieces.NONE, 0));
        }
        lit.put(key, l);
        HeddleClientApi.scenes().put(SCENE, Scene.of(r.identity()).withDrawings(ribbons));
        draw(l, 0);
    }

    void remove(final TargetIdentity identity) {
        if (lit.remove(identity.asKey()) != null) HeddleClientApi.scenes().remove(SCENE, identity);
    }

    /** Each frame, while a light runs: its front moves on. */
    public void frame(final float partial) {
        for (final Lit l : lit.values()) if (l.drawn < l.total) draw(l, partial);
    }

    private static void draw(final Lit l, final float partial) {
        final Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        final double front = WebLight.front(l.total, l.start, l.ticks, mc.level.getGameTime() + (double) partial);
        if (front == l.drawn) return;
        final Optional<SceneHandle> scene = HeddleClientApi.scenes().get(SCENE, l.identity);
        if (scene.isEmpty()) return;
        for (int p = 0; p < l.drawnOf.size(); p++) {
            final WebDrawing.Pieces x = WebDrawing.lit(l.drawnOf.get(p), l.layout, l.cut, p, l.cutColour, l.guide, l.before.get(p), front, front >= l.total, l.colour);
            if (l.chisel) scene.get().ribbon(WebDrawing.lineKey(p)).ifPresent(h -> h.marks(x.lineMarks()));
            scene.get().ribbon(WebDrawing.grooveKey(p)).ifPresent(h -> h.marks(x.grooveMarks(l.grain)));
        }
        l.drawn = front;
    }

    /** Test and diagnosis: how far a record's light has come ("none" when it has none). */
    public String describe(final String key) {
        final Lit l = lit.get(key);
        return l == null ? "none" : "front=" + l.drawn + "/" + l.total;
    }
}
