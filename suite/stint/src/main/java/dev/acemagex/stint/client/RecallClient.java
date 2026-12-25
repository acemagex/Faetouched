package dev.acemagex.stint.client;

import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.Drawing;
import dev.acemagex.heddle.api.Layer;
import dev.acemagex.heddle.api.PickButton;
import dev.acemagex.heddle.api.PickInput;
import dev.acemagex.heddle.api.PickShape;
import dev.acemagex.heddle.api.PickVolume;
import dev.acemagex.heddle.api.PropPose;
import dev.acemagex.heddle.api.RibbonPoint;
import dev.acemagex.heddle.api.Scene;
import dev.acemagex.heddle.api.client.HeddleClientApi;
import dev.acemagex.heddle.api.client.SceneHandle;
import dev.acemagex.heddle.api.client.SceneListener;
import dev.acemagex.stint.api.StepState;
import dev.acemagex.stint.api.client.ClientRecord;
import dev.acemagex.stint.api.client.ClientStepQuery;
import dev.acemagex.stint.api.client.StepClient;
import dev.acemagex.stint.step.Recall;
import dev.acemagex.stint.step.RecallPicks;
import dev.acemagex.stint.step.RecallState;
import dev.acemagex.stint.step.RecallStep;
import dev.acemagex.stint.step.SetPropsPicks;
import dev.acemagex.stint.step.VeinFaces;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The memory step's client half (docs/api-sketch-0.3.md, sections 4 and 6). For every client holding the record (the
 * author's I: every player sees everything): a scene under {@code stint:recall} with the web (when the notches flash),
 * a mark at each answer (gold where right, red where it landed wrong), and, each frame, the flash lit at the world's
 * game time, from the step's shown data, so every client lights the same flash at the same moment. For the holder alone,
 * a click volume on each exposed face (the 64 nearest), left-click to answer and right-click to see it again. Client only.
 */
public final class RecallClient implements StepClient<RecallStep.RecallAct>, SceneListener {

    public static final RecallClient INSTANCE = new RecallClient();
    static final float FLASH_FACE = 0.9F;
    static final float FLASH_POINT = 0.35F;
    static final float ANSWER = 0.22F;
    /** 0.6.0: a right answer's highlight on a point pool's spot. */
    static final float HIGHLIGHT = 0.6F;

    private static final class Drawn {
        ClientRecord record;
        /** The step's ID: a record's client half is told of every recall step it has. */
        String step;
        CompoundTag shown;
        RecallState state;
        boolean mine;
        Vec3 builtAt;
        int litLast = -2;
        long soundLast = Long.MIN_VALUE;
        /** 0.5.0: the lit flash's outline, while one is drawn. */
        dev.acemagex.heddle.api.client.OutlineHandle outline;
        /** 0.6.0: the lit flash's open faces, worked out once as it lights (not each frame). */
        List<Direction> litFaces = List.of();
        /** 0.6.0: the lit flash's alpha last stamped (the fade re-stamps only when it changes); -1 to stamp again. */
        int alphaLast = -1;
        /** 0.6.0: how many answers this client knew; -1 before its first sight of the step (nothing old fires). */
        int answersSeen = -1;
        /** 0.6.0: the right answer highlighted now; null for none. */
        Highlight highlight;
        /** 0.6.0: a step that ended on a right answer, kept drawn (no picks) until its highlight is over, then removed. */
        boolean closing;
    }

    /** 0.6.0: a right answer's highlight, with what its own step showed it in: it may run on over the step after it. */
    private static final class Highlight {
        final Anchor.Face at;
        /** Game times. */
        final double from;
        final double until;
        final int colour;
        final ResourceLocation texture;
        /** Whether it is its whole block, outlined (a block pool), and not a spot. */
        final boolean block;
        dev.acemagex.heddle.api.client.OutlineHandle outline;
        /** The spot's alpha last stamped; -1 to stamp again. */
        int alphaLast = -1;

        Highlight(final Drawn d, final Anchor.Face at, final double now) {
            this.at = at;
            from = now;
            until = now + Math.max(1, d.shown.getByte("hl_ticks"));
            colour = d.shown.getInt("hl");
            texture = texture(d);
            block = d.state.judge() == Recall.Judge.FACE;
        }

        void dropOutline() {
            if (outline != null) outline.remove();
            outline = null;
        }
    }

    /** 0.6.0: the records whose drawing failed and was dropped, so each is logged once a session. */
    private final Set<String> failedKeys = new HashSet<>();

    private static final org.slf4j.Logger LOG = com.mojang.logging.LogUtils.getLogger();

    /** 0.6.0: the colour flash {@code i} is drawn in: the step's colour, or its place in the spectrum. */
    private static int flashColour(final Drawn d, final int i) {
        final int base = d.shown.getInt("colour");
        return d.shown.getBoolean("spectrum") ? Recall.spectrum(base, i, d.state.seq().size()) : base;
    }

    /** 0.6.0: takes a highlight away (its drawing, its outline). */
    private static void dropHighlight(final Drawn d) {
        if (d.highlight != null) d.highlight.dropOutline();
        d.highlight = null;
        HeddleClientApi.scenes().get(RecallPicks.SCENE, d.record.identity()).ifPresent(h -> h.removeDrawing("hl"));
    }

    /**
     * 0.6.0: a new right answer highlighted (the author's point 3), on every client holding the record: a block pool's
     * answered block outlined in the highlight's colour; a point pool's spot drawn as a larger decal, fading. Only a rise in
     * the answer count past what this client knew fires ({@link Recall#newRights}), so nothing old fires on a first sight.
     */
    private static void highlight(final Drawn d, final List<Anchor.Face> answers, final List<Boolean> rights, final double now) {
        final List<Integer> fresh = Recall.newRights(d.answersSeen, rights);
        d.answersSeen = answers.size();
        if (fresh.isEmpty() || !d.shown.contains("hl")) return;
        dropHighlight(d);
        final Highlight h = new Highlight(d, answers.get(fresh.get(fresh.size() - 1)), now);
        d.highlight = h;
        if (h.block) {
            h.outline = HeddleClientApi.outlines().show(new dev.acemagex.heddle.api.client.BlockOutline(h.at.pos(), h.colour,
                    dev.acemagex.heddle.api.client.OutlineWidth.MEDIUM, !d.shown.contains("outline_through") || d.shown.getBoolean("outline_through")));
        }
    }

    /** 0.5.0: takes a drawing's outline away. */
    private static void dropOutline(final Drawn d) {
        if (d.outline != null) d.outline.remove();
        d.outline = null;
    }

    /** 0.5.0: the outline on the lit flash's block, or none ({@link Recall#outlined}). */
    private static void outline(final Drawn d, final int lit, final boolean drawnNow) {
        final int at = Recall.outlined(lit, drawnNow, d.shown.contains("outline_colour"));
        if (at < 0) {
            dropOutline(d);
            return;
        }
        final net.minecraft.core.BlockPos pos = d.state.seq().get(at).pos();
        // 0.6.0: an outline in the flash's own colour is shown afresh for each flash (a handle keeps its colour)
        final boolean byFlash = d.shown.getBoolean("outline_flash");
        if (byFlash) dropOutline(d);
        if (d.outline != null && d.outline.shown()) {
            d.outline.move(pos);
            return;
        }
        final int colour = byFlash ? flashColour(d, at) : d.shown.getInt("outline_colour");
        final dev.acemagex.heddle.api.client.OutlineWidth width = switch (d.shown.getString("outline_width")) {
            case "thin" -> dev.acemagex.heddle.api.client.OutlineWidth.THIN;
            case "thick" -> dev.acemagex.heddle.api.client.OutlineWidth.THICK;
            default -> dev.acemagex.heddle.api.client.OutlineWidth.MEDIUM;
        };
        d.outline = HeddleClientApi.outlines().show(new dev.acemagex.heddle.api.client.BlockOutline(pos, colour, width,
                d.shown.getBoolean("outline_through")));
    }

    private final Map<String, Drawn> drawn = new HashMap<>();

    private RecallClient() {
    }

    @Override
    public void shown(final ClientStepQuery q) {
        final String key = q.record().identity().asKey();
        final Minecraft mc = Minecraft.getInstance();
        final double now = mc.level == null ? 0 : mc.level.getGameTime();
        if (q.step().state() != StepState.PENDING || q.step().shown().isEmpty()) {
            final Drawn gone = drawn.get(key);
            if (gone == null || !gone.step.equals(q.step().id())) return;
            // already closing on its last right answer: kept until its highlight is over (tick) or the record is forgotten
            // (a later summary, such as the drive's in the same tick, changes nothing; a forget still cuts it short)
            if (gone.closing) return;
            // 0.6.0: a step that passed on a right answer this client had not seen keeps that answer's highlight for its
            // ticks (drawn, with no picks), then goes; anything else goes at once, as before
            if (q.step().shown().isPresent() && gone.answersSeen >= 0 && gone.shown.contains("hl")) {
                final RecallState last = RecallState.of(q.step().shown().get());
                if (!Recall.newRights(gone.answersSeen, last.rights()).isEmpty()) {
                    gone.shown = q.step().shown().get();
                    gone.state = last;
                    gone.closing = true;
                    gone.mine = false;
                    dropOutline(gone);
                    highlight(gone, last.answers(), last.rights(), now);
                    put(gone);
                    return;
                }
            }
            remove(key);
            return;
        }
        final Drawn before = drawn.get(key);
        Highlight runsOn = null;
        if (before != null && !before.step.equals(q.step().id())) {
            // the last right answer of the step before may come in the summary that opens this one: its highlight runs on
            runsOn = before.highlight;
            before.highlight = null;
            remove(key);
        }
        final Drawn d = drawn.computeIfAbsent(key, k -> new Drawn());
        if (runsOn != null) d.highlight = runsOn;
        d.record = q.record();
        d.step = q.step().id();
        d.shown = q.step().shown().get();
        d.state = RecallState.of(d.shown);
        d.closing = false;
        d.mine = mc.player != null && q.record().holders().contains(mc.player.getUUID());
        d.builtAt = null;
        d.litLast = -2;
        // 0.6.0: a first sight only learns how many answers there are; a rise highlights the new right answer
        if (d.answersSeen < 0) d.answersSeen = d.state.answers().size();
        else highlight(d, d.state.answers(), d.state.rights(), now);
        put(d);
    }

    @Override
    public void forgotten(final ClientStepQuery q) {
        remove(q.record().identity().asKey());
    }

    /** Takes a record's drawing away: its outlines, its highlight and its scene. */
    private void remove(final String key) {
        final Drawn gone = drawn.remove(key);
        if (gone == null) return;
        dropOutline(gone);
        if (gone.highlight != null) gone.highlight.dropOutline();
        HeddleClientApi.scenes().remove(RecallPicks.SCENE, gone.record.identity());
    }

    public void clear() {
        for (final String key : List.copyOf(drawn.keySet())) remove(key);
        failedKeys.clear();
    }

    private static ResourceLocation texture(final Drawn d) {
        return Optional.ofNullable(ResourceLocation.tryParse(d.shown.getString("texture"))).orElse(RecallStep.DEFAULT_TEXTURE);
    }

    private void put(final Drawn d) {
        final Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        final List<Drawing> drawings = new ArrayList<>();
        d.state.web().ifPresent(w -> {
            final List<RibbonPoint> pts = new ArrayList<>();
            for (final Anchor.Face f : w.points()) pts.add(new RibbonPoint(f));
            // 0.6.0: a dot at each notch, every point a flash may use (the author's point 6)
            final List<Drawing.Mark> dots = d.shown.contains("dots")
                    ? Recall.dotMarks(w.notches(), d.shown.getFloat("dots_len"), d.shown.getInt("dots"), Drawing.Ribbon.MAX_MARKS) : List.of();
            drawings.add(new Drawing.Ribbon("web", pts, 0.06F, 0x90E6D7B0, dots, Layer.RIBBON));
        });
        final ResourceLocation tex = texture(d);
        for (int i = 0; i < d.state.answers().size() && drawings.size() < Scene.MAX_DRAWINGS - 1; i++) {
            final boolean right = i < d.state.rights().size() && d.state.rights().get(i);
            drawings.add(new Drawing.Decal("ans." + i, d.state.answers().get(i), tex, ANSWER, 0, right ? d.shown.getInt("hit_colour") : d.shown.getInt("miss_colour"), Layer.MARK));
        }
        Scene scene = Scene.of(d.record.identity()).withDrawings(drawings);
        if (d.mine && mc.player != null && !d.state.over()) {
            final Vec3 eye = mc.player.getEyePosition();
            final List<VeinFaces.FaceRef> faces = new ArrayList<>(VeinFaces.exposed(d.record.members(), VeinFaces.full(mc.level)));
            faces.sort(Comparator.comparingDouble(f -> new Anchor.Face(f.pos(), f.face(), 0.5F, 0.5F).world().distanceToSqr(eye)));
            // at most 64 volumes: first the faces an answer needs (a block pool: each block's nearest face, so every block
            // has one; a point pool: the faces under the sequence's points), then the nearest of the rest
            final List<VeinFaces.FaceRef> first = new ArrayList<>();
            final Set<BlockPos> covered = new HashSet<>();
            final Set<String> under = new HashSet<>();
            for (final Anchor.Face a : d.state.seq()) under.add(a.pos().asLong() + "/" + a.face().get3DDataValue());
            for (final VeinFaces.FaceRef f : faces) {
                final boolean needed = d.state.judge() == Recall.Judge.FACE ? covered.add(f.pos()) : under.contains(f.pos().asLong() + "/" + f.face().get3DDataValue());
                if (needed) first.add(f);
            }
            faces.removeAll(first);
            first.addAll(faces);
            final List<PickVolume> volumes = new ArrayList<>();
            for (final VeinFaces.FaceRef f : first) {
                if (volumes.size() >= Scene.MAX_PICKS) break;
                volumes.add(new PickVolume(SetPropsPicks.key(f.member(), f.face()), new Anchor.Face(f.pos(), f.face(), 0.5F, 0.5F), PropPose.DEFAULT,
                        new PickShape.Box(new AABB(0, 0, 0, 1, 1 / 64.0, 1)), PickInput.click(PickButton.ATTACK, PickButton.USE)));
            }
            scene = scene.withPicks(volumes);
            d.builtAt = eye;
        }
        HeddleClientApi.scenes().put(RecallPicks.SCENE, scene);
        // a new scene drops the drawings added with putDrawing: the next frame draws the flash of the moment again
        d.litLast = -2;
        d.alphaLast = -1;
        if (d.highlight != null) d.highlight.alphaLast = -1;
    }

    /**
     * Each client tick: the holder's volumes chosen again once the player has moved a block; a closing step's drawing
     * taken away once its highlight is over (0.6.0). Guarded per record: a failure drops that record's drawing, logged once.
     */
    public void tick() {
        final Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        final double now = mc.level.getGameTime();
        for (final Map.Entry<String, Drawn> e : List.copyOf(drawn.entrySet())) {
            final Drawn d = e.getValue();
            try {
                if (d.closing && (d.highlight == null || now >= d.highlight.until)) {
                    remove(e.getKey());
                    continue;
                }
                if (d.mine && d.builtAt != null && d.builtAt.distanceToSqr(mc.player.getEyePosition()) >= 1) put(d);
            } catch (final RuntimeException ex) {
                failed(e.getKey(), d, ex);
            }
        }
    }

    /** 0.6.0: a record whose drawing threw: dropped, and said once, so a bad frame never takes the game down. */
    private void failed(final String key, final Drawn d, final RuntimeException ex) {
        // said once a record (kept by key: the drawing itself is dropped, so a flag on it would be lost)
        if (failedKeys.add(key)) LOG.warn("Stint: the memory step's drawing of {} failed and is dropped: {}", key, ex.toString());
        try {
            remove(key);
        } catch (final RuntimeException again) {
            drawn.remove(key);
        }
    }

    /**
     * Each frame: the flash lit at the world's game time, the same on every client; its sound as it lights; 0.6.0: its
     * fade (stamped again only when its alpha changes), its colour in the spectrum, and a right answer's highlight.
     */
    public void frame(final float partialTick) {
        final Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        final double time = Recall.time(mc.level.getGameTime(), partialTick);
        for (final Map.Entry<String, Drawn> e : List.copyOf(drawn.entrySet())) {
            try {
                frame(mc, e.getValue(), time);
            } catch (final RuntimeException ex) {
                failed(e.getKey(), e.getValue(), ex);
            }
        }
    }

    private void frame(final Minecraft mc, final Drawn d, final double time) {
        final RecallState s = d.state;
        final Optional<SceneHandle> h = HeddleClientApi.scenes().get(RecallPicks.SCENE, d.record.identity());
        highlightFrame(mc, d, h, time);
        // 0.4.0: a looping showing plays pass after pass until the first answer, then no more
        final boolean drawnNow = !d.closing && Recall.drawn(s.loopGap(), !s.answers().isEmpty());
        final int lit = !drawnNow ? -1 : Recall.litAt(time, s.show(), s.seq().size(), s.flash(), s.gap(), s.loopGap());
        if (d.outline != null && !d.outline.shown()) d.litLast = -2;   // cleared by Heddle (a respawn): shown again now
        if (lit != d.litLast) {
            d.litLast = lit;
            d.alphaLast = -1;
            outline(d, lit, drawnNow);
            // the sound plays once a flash, as it lights: a redraw after a scene rebuild or new shown data (the holder
            // moving, an answer) draws the flash again but is silent; a flash is known by its showing's start and index
            // keyed by its pass's start, so a flash sounds once in each pass
            final long flashKey = Recall.flashKey(Recall.passStart(time, s.show(), s.seq().size(), s.flash(), s.gap(), s.loopGap()), lit);
            final boolean sounds = Recall.sounds(flashKey, d.soundLast);
            d.soundLast = flashKey;
            if (h.isPresent()) {
                for (final Direction dir : Direction.values()) {
                    h.get().removeDrawing("flash." + dir.getSerializedName());
                    h.get().removeDrawing("glow." + dir.getSerializedName());
                }
            }
            d.litFaces = List.of();
            if (lit >= 0) {
                final Anchor.Face at = s.seq().get(lit);
                final List<Direction> open = new ArrayList<>();
                for (final VeinFaces.FaceRef f : VeinFaces.exposed(d.record.members(), VeinFaces.full(mc.level))) if (f.pos().equals(at.pos())) open.add(f.face());
                d.litFaces = List.copyOf(open);
                if (sounds && d.shown.contains("sound")) {
                    final ResourceLocation id = ResourceLocation.tryParse(d.shown.getString("sound"));
                    final Vec3 w = at.world();
                    final float pitch = d.shown.contains("pitch") ? d.shown.getFloat("pitch") : 1F;
                    if (id != null) BuiltInRegistries.SOUND_EVENT.getOptional(id).ifPresent(snd -> mc.level.playLocalSound(w.x, w.y, w.z, snd, SoundSource.BLOCKS, 1F, pitch, false));
                }
            }
        }
        if (lit < 0 || h.isEmpty()) return;
        // 0.6.0: the flash fades in on its curve, in its colour; stamped again only when its alpha changes
        final float fade = d.shown.contains("fade")
                ? Recall.fade(Recall.litFor(time, s.show(), s.seq().size(), s.flash(), s.gap(), s.loopGap()), s.flash(), d.shown.getFloat("fade"), d.shown.getFloat("fade_exp"))
                : 1F;
        final int colour = Recall.withAlpha(flashColour(d, lit), fade);
        final int alpha = colour >>> 24;
        if (alpha == d.alphaLast) return;
        d.alphaLast = alpha;
        final Anchor.Face at = s.seq().get(lit);
        if (s.judge() == Recall.Judge.FACE) {
            // a block flashes on every exposed face, so it is seen from wherever the player stands
            for (final Direction dir : d.litFaces) {
                h.get().putDrawing(new Drawing.Decal("flash." + dir.getSerializedName(), new Anchor.Face(at.pos(), dir, 0.5F, 0.5F), texture(d), FLASH_FACE, 0, colour, Layer.FILL));
            }
        } else {
            // 0.6.0: the point's flash as a free point just off its face, so it is drawn whole past the face's edge
            h.get().putDrawing(new Drawing.Decal("flash." + at.face().getSerializedName(), Recall.flashAnchor(mc.level.dimension(), at), texture(d), FLASH_POINT, 0,
                    colour, Layer.FILL));
            // the author's R4: the point's whole block glows faintly on every exposed face as it flashes; the glow sits on
            // the lowest layer, under the point's own flash (centred and 0.9 across, it is never clipped)
            for (final Direction dir : d.litFaces) {
                h.get().putDrawing(new Drawing.Decal("glow." + dir.getSerializedName(), new Anchor.Face(at.pos(), dir, 0.5F, 0.5F), texture(d), FLASH_FACE, 0,
                        Recall.faint(colour), Layer.DECAL));
            }
        }
    }

    /** 0.6.0: a highlight's frame: a point pool's spot fading out over its ticks; its end takes it away. */
    private void highlightFrame(final Minecraft mc, final Drawn d, final Optional<SceneHandle> h, final double time) {
        final Highlight hl = d.highlight;
        if (hl == null) return;
        if (time >= hl.until) {
            dropHighlight(d);
            return;
        }
        if (hl.block || h.isEmpty()) return;
        final float left = (float) ((hl.until - time) / Math.max(1e-9, hl.until - hl.from));
        final int colour = Recall.withAlpha(hl.colour, left);
        if ((colour >>> 24) == hl.alphaLast) return;
        hl.alphaLast = colour >>> 24;
        h.get().putDrawing(new Drawing.Decal("hl", Recall.flashAnchor(mc.level.dimension(), hl.at), hl.texture, HIGHLIGHT, 0, colour, Layer.MARK));
    }
}
