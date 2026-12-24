package dev.acemagex.stint.client;

import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.BeatResult;
import dev.acemagex.heddle.api.Drawing;
import dev.acemagex.heddle.api.Layer;
import dev.acemagex.heddle.api.RibbonPoint;
import dev.acemagex.heddle.api.Scene;
import dev.acemagex.heddle.api.client.BeatCue;
import dev.acemagex.heddle.api.client.BeatCueColours;
import dev.acemagex.heddle.api.client.BlockCue;
import dev.acemagex.heddle.api.client.ClientBeat;
import dev.acemagex.heddle.api.client.ClientJudged;
import dev.acemagex.heddle.api.client.ClientTimedInput;
import dev.acemagex.heddle.api.client.ClientTimedState;
import dev.acemagex.heddle.api.client.ClientTimedTarget;
import dev.acemagex.heddle.api.client.CueFaces;
import dev.acemagex.heddle.api.client.CueHandle;
import dev.acemagex.heddle.api.client.HeddleClientApi;
import dev.acemagex.heddle.api.client.SceneHandle;
import dev.acemagex.heddle.api.client.SceneListener;
import dev.acemagex.heddle.api.client.TimedInputClientHandler;
import dev.acemagex.stint.Stint;
import dev.acemagex.stint.api.StepState;
import dev.acemagex.stint.api.client.ClientRecord;
import dev.acemagex.stint.api.client.ClientStep;
import dev.acemagex.stint.api.client.ClientStep;
import dev.acemagex.stint.api.client.ClientStepQuery;
import dev.acemagex.stint.api.client.StepClient;
import dev.acemagex.stint.step.BeatStep;
import dev.acemagex.stint.step.BeatTally;
import dev.acemagex.stint.step.Web;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * {@code stint:beat}'s client half (docs/api-sketch-0.2.md, section 5.2), Heddle's timed input client handler and
 * Stint's step client in one. On the vein (tier 1) it shows Heddle's cue on the member looked at, as Knack's strike
 * does. Along a web (tier 2) it puts a scene under {@code stint:beat}: the web as one ribbon, a mark at each notch, and
 * a crack decal at each notch hit, from the step's shown data, so every watcher sees the same; and each frame it lights
 * the notch of the beat to come from {@link ClientTimedInput#phase}, the cue's own clock ({@code cue_lead_ms} early),
 * never from {@code beat}, which keeps the sound's. Client only.
 */
public final class BeatClient implements TimedInputClientHandler, StepClient<BeatStep.BeatAct>, SceneListener {

    public static final ResourceLocation SCENE = Stint.id("beat");
    static final int WEB = 0xB0E6D7B0;
    static final int NOTCH = 0xC0707070;
    static final int NOTCH_HIT = 0xFFE0A040;
    static final int NOTCH_MISSED = 0xC0503030;
    static final BeatCueColours COLOURS = new BeatCueColours(0x60FFFFFF, 0xFFFFF0A0, 0xFFFF4040, 4);
    static final float MARK = 0.14F;

    private final Function<String, Optional<ClientRecord>> byKey;
    /** The tier-2 records this client draws, by identity key: the web as read and the step's shown state. */
    private final Map<String, Drawn> drawn = new HashMap<>();
    private final Map<ClientTimedInput, Cue> cues = new IdentityHashMap<>();

    private static final class Drawn {
        ClientRecord record;
        /** The step's ID: a record's client half is told of every beat step it has. */
        String step;
        Web web;
        CompoundTag state;
    }

    private static final class Cue {
        final BeatCue colour;
        CueHandle handle;
        BlockPos at;

        Cue(final BeatCue colour) {
            this.colour = colour;
        }

        void hide() {
            if (handle != null) handle.remove();
            handle = null;
            at = null;
        }
    }

    public BeatClient(final Function<String, Optional<ClientRecord>> byKey) {
        this.byKey = byKey;
    }

    // ---- the web, drawn for every watcher from the summary ----------------------------------------------------------

    @Override
    public void shown(final ClientStepQuery q) {
        final String key = q.record().identity().asKey();
        // a client is told of every beat step the record has: the web drawn is the last begun one's, and none if that beat has none
        final Optional<ClientStep> last = q.record().steps().stream()
                .filter(s -> s.type().equals(BeatStep.ID) && s.shown().isPresent() && s.state() != StepState.SKIPPED).reduce((a, b) -> b);
        if (last.isPresent() && !last.get().id().equals(q.step().id())) return;
        final Optional<Web> web = last.flatMap(ClientStep::shown).flatMap(Web::read);
        if (web.isEmpty()) {
            if (drawn.remove(key) != null) HeddleClientApi.scenes().remove(SCENE, q.record().identity());
            return;
        }
        final Drawn d = drawn.computeIfAbsent(key, k -> new Drawn());
        d.record = q.record();
        d.step = q.step().id();
        d.web = web.get();
        d.state = last.get().shown().orElseThrow();
        put(d);
    }

    @Override
    public void forgotten(final ClientStepQuery q) {
        if (drawn.remove(q.record().identity().asKey()) != null) HeddleClientApi.scenes().remove(SCENE, q.record().identity());
    }

    public void clear() {
        for (final Drawn d : drawn.values()) HeddleClientApi.scenes().remove(SCENE, d.record.identity());
        drawn.clear();
        for (final Cue c : cues.values()) c.hide();
        cues.clear();
    }

    private static void put(final Drawn d) {
        final List<RibbonPoint> pts = new ArrayList<>();
        for (final Anchor.Face f : d.web.points()) pts.add(new RibbonPoint(f));
        final List<Drawing> drawings = new ArrayList<>();
        drawings.add(new Drawing.Ribbon("web", pts, 0.08F, WEB, marks(d, -1, 0), Layer.RIBBON));
        final byte[] hits = d.state.getByteArray("hits");
        final ResourceLocation crack = Optional.ofNullable(ResourceLocation.tryParse(d.state.getString("crack"))).orElse(BeatStep.DEFAULT_CRACK);
        for (int i = 0; i < d.web.notches().size() && i < hits.length && drawings.size() < Scene.MAX_DRAWINGS; i++) {
            if (hits[i] == BeatTally.HIT) drawings.add(crack(i, d.web, crack));
        }
        HeddleClientApi.scenes().put(SCENE, Scene.of(d.record.identity()).withDrawings(drawings));
    }

    static Drawing.Decal crack(final int notch, final Web web, final ResourceLocation texture) {
        return new Drawing.Decal("crack." + notch, web.at(web.notches().get(notch)), texture, 0.4F, (notch * 137) % 360, 0xFFFFFFFF, Layer.DECAL);
    }

    /** Every notch's mark: hit, missed or waiting, and the one of beat {@code lit} (if any) in the cue's colour. */
    static List<Drawing.Mark> marks(final Drawn d, final long lit, final int litColour) {
        final byte[] hits = d.state.getByteArray("hits");
        final List<Drawing.Mark> out = new ArrayList<>();
        for (int i = 0; i < d.web.notches().size() && out.size() < Drawing.Ribbon.MAX_MARKS; i++) {
            final byte h = i < hits.length ? hits[i] : BeatTally.UNPLAYED;
            final int argb = i == lit && h == BeatTally.UNPLAYED ? litColour : h == BeatTally.HIT ? NOTCH_HIT : h == BeatTally.MISSED ? NOTCH_MISSED : NOTCH;
            out.add(new Drawing.Mark(Math.max(0, d.web.notches().get(i) - MARK / 2), MARK, argb));
        }
        return out;
    }

    /** Each frame: the notch of the beat to come lit on the cue's own clock, for the run this client plays. */
    public void frame() {
        final Optional<ClientTimedInput> in = HeddleClientApi.timedInput();
        if (in.isEmpty() || !in.get().kind().equals(BeatStep.KIND) || in.get().paused()) return;
        final Drawn d = drawn.get(in.get().ownerKey());
        if (d == null) return;
        final Optional<SceneHandle> h = HeddleClientApi.scenes().get(SCENE, d.record.identity());
        if (h.isEmpty()) return;
        final double phase = in.get().phase(0);
        final long b = in.get().beat().nearest(phase);
        h.get().ribbon("web").ifPresent(r -> r.marks(marks(d, b, cueOf(in.get()).colourAt(phase))));
    }

    private BeatCue cueOf(final ClientTimedInput in) {
        return cues.computeIfAbsent(in, i -> new Cue(new BeatCue(i, COLOURS))).colour;
    }

    // ---- the timed input -------------------------------------------------------------------------------------------

    @Override
    public boolean applies(final ClientTimedTarget target) {
        final Optional<ClientRecord> r = byKey.apply(target.input().ownerKey());
        if (r.isEmpty() || !r.get().members().contains(target.pos())) return false;
        final Drawn d = drawn.get(target.input().ownerKey());
        if (d == null || !"notch".equals(d.state.getString("aim"))) return true;
        // the server judges the exact beat; here a press counts at the notch of the beat aimed at or a neighbour
        final long b = target.input().beat().nearest(target.input().phase(0));
        for (long k = b - 1; k <= b + 1; k++) {
            if (k >= 0 && k < d.web.notches().size() && d.web.notchBlock((int) k).equals(target.pos())) return true;
        }
        return false;
    }

    @Override
    public void started(final ClientTimedState state) {
        cues.entrySet().removeIf(e -> {
            final boolean old = e.getKey() != state.input() && e.getKey().ownerKey().equals(state.input().ownerKey());
            if (old) e.getValue().hide();
            return old;
        });
        cueOf(state.input());
    }

    @Override
    public void stopped(final ClientTimedState state) {
        final Cue c = cues.remove(state.input());
        if (c != null) c.hide();
    }

    @Override
    public void paused(final ClientTimedState state) {
        stopped(state);
    }

    /** Tier 1: the cue on the member the crosshair hits; along a web the lit notch is the cue, and no block cue shows. */
    @Override
    public void tick(final ClientTimedState state) {
        final Cue c = cues.computeIfAbsent(state.input(), i -> new Cue(new BeatCue(i, COLOURS)));
        if (drawn.containsKey(state.input().ownerKey())) {
            c.hide();
            return;
        }
        final HitResult hit = Minecraft.getInstance().hitResult;
        BlockPos pos = null;
        final Optional<ClientRecord> r = byKey.apply(state.input().ownerKey());
        if (hit instanceof BlockHitResult b && hit.getType() == HitResult.Type.BLOCK && r.isPresent() && r.get().members().contains(b.getBlockPos())) {
            pos = b.getBlockPos().immutable();
        }
        if (pos == null) {
            c.hide();
        } else if (c.handle == null || !c.handle.shown()) {
            c.handle = HeddleClientApi.cues().show(new BlockCue(pos, new CueFaces.LookedAt(), c.colour));
            c.at = pos;
        } else if (!pos.equals(c.at)) {
            c.handle.move(pos, new CueFaces.LookedAt());
            c.at = pos;
        }
    }

    /** Each beat's sound, on Heddle's sound clock, when the step names one. */
    @Override
    public void beat(final ClientBeat beat) {
        final Optional<ClientRecord> r = byKey.apply(beat.input().ownerKey());
        if (r.isEmpty()) return;
        final String step = beat.input().data().getString("step");
        for (final ClientStep s : r.get().steps()) {
            if (!s.id().equals(step) || s.shown().isEmpty() || !s.shown().get().contains("sound")) continue;
            final ResourceLocation id = ResourceLocation.tryParse(s.shown().get().getString("sound"));
            if (id != null) BuiltInRegistries.SOUND_EVENT.getOptional(id).ifPresent(snd -> beat.player().playSound(snd, 1F, 1F));
        }
    }

    /** A miss flashes the cue; a hit at the notch stamps its crack at once, before the server's word (the next put replaces it). */
    @Override
    public void judged(final ClientJudged judged) {
        final Cue c = cues.get(judged.input());
        if (judged.result().kind() == BeatResult.Kind.MISTIMED && c != null) c.colour.miss();
        if (judged.result().kind() != BeatResult.Kind.HIT) return;
        final Drawn d = drawn.get(judged.input().ownerKey());
        final long b = judged.result().beat();
        if (d == null || b < 0 || b >= d.web.notches().size() || !d.web.notchBlock((int) b).equals(judged.target().getBlockPos())) return;
        final ResourceLocation crack = Optional.ofNullable(ResourceLocation.tryParse(d.state.getString("crack"))).orElse(BeatStep.DEFAULT_CRACK);
        HeddleClientApi.scenes().get(SCENE, d.record.identity()).ifPresent(h -> h.putDrawing(crack((int) b, d.web, crack)));
    }
}
