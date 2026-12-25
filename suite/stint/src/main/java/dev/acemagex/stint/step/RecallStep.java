package dev.acemagex.stint.step;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.PropLine;
import dev.acemagex.heddle.api.Quantity;
import dev.acemagex.stint.api.OnFail;
import dev.acemagex.stint.api.StepAct;
import dev.acemagex.stint.api.StepContext;
import dev.acemagex.stint.api.StepFormat;
import dev.acemagex.stint.api.StepSettings;
import dev.acemagex.stint.api.StepType;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;

/**
 * {@code stint:recall}, the memory step (docs/api-sketch-0.3.md, section 4): a sequence of flashes on anchors of the
 * target (its exposed faces, the notches of a web joining an earlier set_props step's props, or those props), shown on
 * the world's game time so every client sees the same; then the player repeats it, one left-click a flash through
 * Stint's pick handler ({@link RecallPicks}), a notch or prop counting only within a radius of it. It passes with the
 * share repeated: at the first wrong answer ("in one shot") or at the last; leaving keeps the attempt open (the author's R7). A vein never fails
 * (the floor): a miss lowers Cut, never the count.
 *
 * <p><b>Deprecated since 0.14.0</b> (the author, 2026-12-23) and gone in a later version: docs/data-formats-veins-core.md.
 */
public final class RecallStep implements StepType<RecallStep.Settings, CompoundTag, RecallStep.RecallAct> {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("stint", "recall");
    public static final int MAX_LENGTH = 16;
    /** 0.4.0: the pause between a looping showing's passes, by default (two seconds), and its most. */
    public static final int DEFAULT_LOOP_GAP = 40;
    /** The least pause: as gap_ticks, so the last flash of a pass and the first of the next (which may be the same block) never read as one. */
    public static final int MIN_LOOP_GAP = 2;
    public static final int MAX_LOOP_GAP = 200;
    /** The longest showing at the settings' bounds, in ticks: half the session's idle limit (docs/api-sketch-0.3.md, section 4). */
    public static final int MAX_SHOWING = 600;
    /** The longest texture or sound ID, so the shown data stays within its 4 KiB at the bounds. */
    public static final int MAX_ID = 64;
    /** The least blocks with an exposed face a target shows before the step begins: one block is no memory game. */
    public static final int MIN_POOL = 2;
    /** A flash's default look: a white square, tinted by the colours (a placeholder: the author's choice F). */
    public static final ResourceLocation DEFAULT_TEXTURE = ResourceLocation.withDefaultNamespace("textures/block/white_concrete.png");

    private static final Logger LOG = LogUtils.getLogger();
    private static final Set<String> KEYS = Set.of("from", "along", "notches_per_gap", "length", "repeats", "flash_ticks", "gap_ticks", "lead_ticks",
            "replays", "on_miss", "radius", "texture", "colour", "hit_colour", "miss_colour", "sound", "loop", "loop_gap_ticks", "outline",
            "sound_pitch", "answer_sound", "fade_in", "spectrum", "highlight", "dots");

    /** Where the pool of flashes comes from. */
    public enum From { FACES, NOTCHES, PROPS }

    public record Settings(From from, Optional<String> along, int notchesPerGap, Quantity length, Recall.Repeats repeats, int flash, int gap, int lead,
                           int replays, Recall.OnMiss onMiss, double radius, ResourceLocation texture, int colour, int hitColour, int missColour,
                           Optional<ResourceLocation> sound, boolean loop, int loopGap, Optional<Outline> outline, Looks looks) {
        /** The 0.5.0 settings, with none of 0.6.0's looks. */
        public Settings(final From from, final Optional<String> along, final int notchesPerGap, final Quantity length, final Recall.Repeats repeats,
                        final int flash, final int gap, final int lead, final int replays, final Recall.OnMiss onMiss, final double radius,
                        final ResourceLocation texture, final int colour, final int hitColour, final int missColour, final Optional<ResourceLocation> sound,
                        final boolean loop, final int loopGap, final Optional<Outline> outline) {
            this(from, along, notchesPerGap, length, repeats, flash, gap, lead, replays, onMiss, radius, texture, colour, hitColour, missColour, sound,
                    loop, loopGap, outline, Looks.NONE);
        }
    }

    /** 0.5.0 (B-171): each flash also drawn as its block's outline, seen through everything when {@code through}. */
    public record Outline(int colour, Recall.Width width, boolean through) { }

    /** An outline's keys. */
    static final Set<String> OUTLINE_KEYS = Set.of("colour", "width", "through");

    /**
     * 0.6.0 (B-172, the author's second sitting): the flash sound's pitch; a note on each right answer, rising (played by
     * the server); the flash fading in; the flashes run through a spectrum; a right answer highlighted; dots on the web;
     * the outline in the flash's colour.
     */
    public record Looks(float soundPitch, Optional<AnswerSound> answerSound, Optional<Fade> fade, boolean spectrum, Optional<Highlight> highlight,
                        Optional<Dots> dots, boolean outlineFlash) {
        public static final Looks NONE = new Looks(1F, Optional.empty(), Optional.empty(), false, Optional.empty(), Optional.empty(), false);
    }

    /** The note on a right answer: {@code pitch} for the first, {@code step} semitones higher for each next. */
    public record AnswerSound(ResourceLocation id, float pitch, int step) { }

    /** A flash fading in over the first {@code share} of its ticks, on {@code exponent}'s curve. */
    public record Fade(float share, float exponent) { }

    /** A right answer's highlight: its colour, for {@code ticks}. */
    public record Highlight(int colour, int ticks) { }

    /** The dots on the web, one at each notch: {@code length} blocks of the web in {@code colour}. */
    public record Dots(int colour, float length) { }

    static final Set<String> ANSWER_SOUND_KEYS = Set.of("id", "pitch", "step");
    static final Set<String> FADE_KEYS = Set.of("share", "exponent");
    static final Set<String> HIGHLIGHT_KEYS = Set.of("colour", "ticks");
    static final Set<String> DOTS_KEYS = Set.of("colour", "length");

    /** The object at {@code key}, read with its own keys, or empty when absent; refused when not an object. */
    private static Optional<Json> object(final StepSettings in, final String key, final Set<String> keys) {
        if (!in.json().has(key)) return Optional.empty();
        if (!in.json().get(key).isJsonObject()) throw new IllegalArgumentException("stint:recall: \"" + key + "\" is an object of " + new java.util.TreeSet<>(keys));
        final Json o = new Json("stint:recall " + key, in.json().getAsJsonObject(key), in.rules());
        o.only(keys);
        return Optional.of(o);
    }

    /** 0.6.0: the step's looks, from its settings. */
    static Looks looks(final StepSettings in, final Json j, final int hitColour) {
        final Optional<AnswerSound> answer = object(in, "answer_sound", ANSWER_SOUND_KEYS).map(o -> {
            final ResourceLocation id = o.id("id").orElseThrow(() -> new IllegalArgumentException("stint:recall: an \"answer_sound\" names its \"id\" (a sound event)"));
            if (id.toString().length() > MAX_ID) throw new IllegalArgumentException("stint:recall: an answer sound ID is longer than " + MAX_ID + " characters");
            return new AnswerSound(id, (float) o.number("pitch", 1, Recall.MIN_PITCH, Recall.MAX_PITCH), o.integer("step", 2, 0, 12));
        });
        final Optional<Fade> fade = object(in, "fade_in", FADE_KEYS).map(o -> new Fade((float) o.number("share", 0.6, 0.05, 1), (float) o.number("exponent", 3, 1, 8)));
        final Optional<Highlight> highlight = object(in, "highlight", HIGHLIGHT_KEYS).map(o -> new Highlight(o.argb("colour", hitColour), o.integer("ticks", 16, 4, 60)));
        final Optional<Dots> dots = object(in, "dots", DOTS_KEYS).map(o -> {
            if (!o.has("colour")) throw new IllegalArgumentException("stint:recall: \"dots\" names its \"colour\" (an ARGB colour)");
            return new Dots(o.argb("colour", 0), (float) o.number("length", 0.12, 0.04, 0.5));
        });
        return new Looks((float) j.number("sound_pitch", 1, Recall.MIN_PITCH, Recall.MAX_PITCH), answer, fade, j.bool("spectrum", false), highlight, dots,
                outlineFlash(in));
    }

    /** 0.6.0: whether the outline's colour is {@code "flash"}: drawn in each flash's own colour. */
    static boolean outlineFlash(final StepSettings in) {
        if (!in.json().has("outline") || !in.json().get("outline").isJsonObject()) return false;
        // an outline that gives both spellings is refused where it is read (outline)
        final com.google.gson.JsonElement c = dev.acemagex.heddle.api.Spelling.settle(in.json().getAsJsonObject("outline"), OUTLINE_KEYS).result()
                .map(o -> o.get("colour")).orElse(null);
        return c != null && c.isJsonPrimitive() && c.getAsJsonPrimitive().isString() && "flash".equals(c.getAsString());
    }

    /** 0.6.0: writes the looks a client draws into the shown data, under short keys (the answer note is the server's). */
    static void putLooks(final CompoundTag t, final Looks l) {
        if (l.soundPitch() != 1F) t.putFloat("pitch", l.soundPitch());
        l.fade().ifPresent(f -> {
            t.putFloat("fade", f.share());
            t.putFloat("fade_exp", f.exponent());
        });
        if (l.spectrum()) t.putBoolean("spectrum", true);
        l.highlight().ifPresent(h -> {
            t.putInt("hl", h.colour());
            t.putByte("hl_ticks", (byte) h.ticks());
        });
        l.dots().ifPresent(d -> {
            t.putInt("dots", d.colour());
            t.putFloat("dots_len", d.length());
        });
        if (l.outlineFlash()) t.putBoolean("outline_flash", true);
    }

    private static final java.util.Map<String, List<String>> NOTES_FOR_TEST = new java.util.concurrent.ConcurrentHashMap<>();

    /**
     * Test only: the answer notes the server played for a record ("id@pitch"), in order, keyed by its identity's key
     * (empty without the test switch). Logged with the play itself, after the sound event resolved.
     */
    public static List<String> notesForTest(final String recordKey) {
        final List<String> l = NOTES_FOR_TEST.get(recordKey);
        return l == null ? List.of() : List.copyOf(l);
    }

    public static void clearNotesForTest(final String recordKey) {
        NOTES_FOR_TEST.remove(recordKey);
    }

    /** What the pick handler hands the step: a left-click's answer, or a right-click asking for the showing again. */
    public sealed interface RecallAct {
        record Answer(BlockPos pos, Direction face, float u, float v) implements RecallAct { }

        record Replay() implements RecallAct { }
    }

    private static final StepFormat<CompoundTag> STATE = StepFormat.of(CompoundTag.CODEC, CompoundTag::new);

    @Override
    public DataResult<Settings> settings(final StepSettings in) {
        try {
            final Json j = new Json("stint:recall", in.json(), in.rules());
            j.only(KEYS);
            final From from = From.valueOf(j.oneOf("from", "faces", Set.of("faces", "notches", "props")).toUpperCase(java.util.Locale.ROOT));
            final Optional<String> along = j.has("along") ? Optional.of(j.stepId("along")) : Optional.empty();
            if (from != From.FACES && along.isEmpty()) throw new IllegalArgumentException("stint:recall from " + from.name().toLowerCase(java.util.Locale.ROOT) + " names \"along\" (a set_props step)");
            final Quantity length = j.quantity("length").orElseThrow(() -> new IllegalArgumentException("stint:recall names its \"length\" (a quantity)"));
            final int flash = j.integer("flash_ticks", 10, 2, 40);
            final int gap = j.integer("gap_ticks", 6, 2, 40);
            final int lead = j.integer("lead_ticks", 20, 0, 100);
            // the longest showing stays within half the session's idle limit, so a holder watching it is never timed out
            if (lead + (long) MAX_LENGTH * (flash + gap) > MAX_SHOWING) {
                throw new IllegalArgumentException("stint:recall: lead_ticks + " + MAX_LENGTH + " x (flash_ticks + gap_ticks) is past " + MAX_SHOWING + " ticks");
            }
            final ResourceLocation texture = j.id("texture").orElse(DEFAULT_TEXTURE);
            final Optional<ResourceLocation> sound = j.id("sound");
            if (texture.toString().length() > MAX_ID || sound.map(id -> id.toString().length() > MAX_ID).orElse(false)) {
                throw new IllegalArgumentException("stint:recall: a texture or sound ID is longer than " + MAX_ID + " characters");
            }
            final int hitColour = j.argb("hit_colour", 0xFFE0B040);
            return DataResult.success(new Settings(from, along, j.integer("notches_per_gap", 2, 1, 8), length,
                    Recall.Repeats.valueOf(j.oneOf("repeats", "apart", Set.of("never", "apart", "any")).toUpperCase(java.util.Locale.ROOT)),
                    flash, gap, lead, j.integer("replays", 0, 0, 3),
                    Recall.OnMiss.valueOf(j.oneOf("on_miss", "end", Set.of("end", "continue")).toUpperCase(java.util.Locale.ROOT)),
                    j.number("radius", 0.3, 0.05, 1), texture,
                    j.argb("colour", 0xFFFFFFFF), hitColour,
                    j.argb("miss_colour", 0xFFE04040), sound,
                    j.bool("loop", false), j.integer("loop_gap_ticks", DEFAULT_LOOP_GAP, MIN_LOOP_GAP, MAX_LOOP_GAP), outline(in), looks(in, j, hitColour)));
        } catch (final IllegalArgumentException ex) {
            return DataResult.error(ex::getMessage);
        }
    }

    /** 0.5.0: writes a step's outline into its shown data (nothing without one), as every client reads it. */
    static void putOutline(final CompoundTag t, final Optional<Outline> outline) {
        outline.ifPresent(o -> {
            t.putInt("outline_colour", o.colour());
            t.putString("outline_width", o.width().name().toLowerCase(java.util.Locale.ROOT));
            t.putBoolean("outline_through", o.through());
        });
    }

    /** 0.5.0: the step's {@code outline}, if it has one: { "colour" (required), "width" (thin, medium or thick; medium), "through" (true) }. */
    private static Optional<Outline> outline(final StepSettings in) {
        if (!in.json().has("outline")) return Optional.empty();
        if (!in.json().get("outline").isJsonObject()) throw new IllegalArgumentException("stint:recall: \"outline\" is an object: { \"colour\", \"width\", \"through\" }");
        final Json o = new Json("stint:recall outline", in.json().getAsJsonObject("outline"), in.rules());
        o.only(OUTLINE_KEYS);
        if (!o.has("colour")) throw new IllegalArgumentException("stint:recall: an \"outline\" names its \"colour\" (an ARGB colour, or \"flash\")");
        // 0.6.0: "flash" draws it in each flash's own colour (Looks.outlineFlash); the colour kept here is then unused
        return Optional.of(new Outline(outlineFlash(in) ? 0xFFFFFFFF : o.argb("colour", 0),
                Recall.Width.valueOf(o.oneOf("width", "medium", Set.of("thin", "medium", "thick")).toUpperCase(java.util.Locale.ROOT)),
                o.bool("through", true)));
    }

    @Override
    public StepFormat<CompoundTag> state() {
        return STATE;
    }

    @Override
    public StreamCodec<RegistryFriendlyByteBuf, RecallAct> acts() {
        // never decoded: a client's act is refused before it is read (clientActs is false); answers come from the pick handler
        return StreamCodec.of((b, a) -> {
            throw new UnsupportedOperationException("stint:recall takes no act from a client");
        }, b -> {
            throw new UnsupportedOperationException("stint:recall takes no act from a client");
        });
    }

    @Override
    public Class<RecallAct> actType() {
        return RecallAct.class;
    }

    @Override
    public Set<OnFail> offers() {
        return EnumSet.of(OnFail.COUNT_AS_MISSED, OnFail.END_WITH_SCORE);
    }

    /** One anchor per member: its exposed face on the outer shell (up first, then the sides, then down), at the face's centre. */
    static List<Anchor.Face> faces(final List<BlockPos> members, final java.util.function.Predicate<BlockPos> full) {
        final Direction[] order = {Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST, Direction.DOWN};
        final Shell shell = Shell.of(members);
        final List<Anchor.Face> out = new ArrayList<>();
        for (final BlockPos m : members) {
            for (final Direction d : order) {
                // 0.8.0: never a face into a pocket, so never a block the player cannot reach (the author's answer 110)
                if (shell.on(m, d) && !full.test(m.relative(d))) {
                    out.add(new Anchor.Face(m, d, 0.5F, 0.5F));
                    break;
                }
            }
        }
        return out;
    }

    @Override
    public void begin(final StepContext<Settings, CompoundTag> ctx) {
        final Settings s = ctx.settings();
        final List<BlockPos> members = VeinFaces.members(ctx);
        final java.util.function.Predicate<BlockPos> full = VeinFaces.full(ctx.level());
        List<Anchor.Face> pool = List.of();
        Recall.Judge judge = Recall.Judge.POINT;
        Optional<Web> web = Optional.empty();
        if (s.from() != From.FACES && s.along().isPresent()) {
            final List<Anchor.Face> props = new ArrayList<>();
            for (final PropLine l : ctx.props(s.along().get())) if (l.at() instanceof Anchor.Face f) props.add(f);
            if (props.size() >= 2) pool = props; // the props: asked for, or what notches fall back to when no web can be made
            if (s.from() == From.NOTCHES && props.size() >= 3) {
                web = Web.of(VeinFaces.surface(new HashSet<>(members), full), props, s.notchesPerGap(), BeatStep.WEB_GAP);
                if (web.isPresent()) {
                    // stored in its sent form and worked from as read back, as the beat does, so every side holds the same points
                    final CompoundTag w = new CompoundTag();
                    web.get().write(w);
                    web = Web.read(w);
                }
                if (web.isPresent()) {
                    final List<Anchor.Face> notches = new ArrayList<>();
                    for (final float d : web.get().notches()) notches.add(web.get().at(d));
                    pool = notches;
                } else {
                    LOG.warn("Stint: step {} of {}: no web joins the props (a prop placed off the path, or past {} notches): the props flash instead", ctx.step(), ctx.record().identity().asKey(), Web.MAX_NOTCHES);
                }
            }
        }
        if (pool.size() < 2) {
            if (s.from() != From.FACES) LOG.warn("Stint: step {} of {} has no {} to flash: the target's faces flash instead", ctx.step(), ctx.record().identity().asKey(), s.from());
            pool = faces(members, full);
            judge = Recall.Judge.FACE;
            web = Optional.empty();
        }
        if (pool.isEmpty()) {
            // the faces were covered between ready and begin: nothing can flash; the floor wants no stuck vein, and no best score for nothing
            LOG.warn("Stint: step {} of {} has nothing to flash: passed with 0", ctx.step(), ctx.record().identity().asKey());
            ctx.pass(0);
            return;
        }
        final double v = s.length().value(ctx.rules().build());
        final int length = Double.isFinite(v) ? Math.max(1, Math.min(MAX_LENGTH, (int) Math.round(v))) : 1;
        final int[] idx = Recall.draw(pool.size(), length, s.repeats(), new Random(ctx.level().getRandom().nextLong()));
        final List<Anchor.Face> seq = new ArrayList<>();
        for (final int i : idx) seq.add(pool.get(i));
        final CompoundTag t = new CompoundTag();
        RecallState.writeFaces(t, "seq", seq);
        t.putString("judge", judge.name().toLowerCase(java.util.Locale.ROOT));
        t.putLong("show", ctx.now() + s.lead());
        // whether a holder was there to see the showing begin: a showing nobody saw is shown on the next take-up (resumed)
        t.putBoolean("seen", !ctx.holders().isEmpty());
        // 0.4.0: a looping showing keeps its gap in the state, so every client times the passes alike; none, once
        final int loopGap = Recall.loopGapAtBegin(s.loop(), s.loopGap());
        if (loopGap >= 0) t.putInt("loop_gap", loopGap);
        t.putInt("flash", s.flash());
        t.putInt("gap", s.gap());
        t.putInt("lead", s.lead());
        t.putInt("replays_left", s.replays());
        t.putDouble("radius", s.radius());
        t.putString("on_miss", s.onMiss().name().toLowerCase(java.util.Locale.ROOT));
        t.putByteArray("right", new byte[0]);
        RecallState.writeFaces(t, "ans", List.of());
        web.ifPresent(w -> {
            final CompoundTag wt = new CompoundTag();
            w.write(wt);
            t.put("web", wt);
        });
        ctx.state(t);
        ctx.touch();
    }

    @Override
    public void act(final StepAct<Settings, CompoundTag, RecallAct> a) {
        final StepContext<Settings, CompoundTag> ctx = a.ctx();
        final CompoundTag t = ctx.state().copy();
        final RecallState st = RecallState.of(t);
        ctx.touch();
        switch (a.act()) {
            case RecallAct.Replay r -> {
                // 0.4.0: a looping showing needs no replay: a right-click does nothing, and says nothing (Recall.replay)
                final Recall.ReplayAnswer said = Recall.replay(t.contains("loop_gap"), !st.answers().isEmpty(), t.getInt("replays_left"), ctx.now(), st.showEnd());
                if (said == Recall.ReplayAnswer.SILENT) return;
                if (said == Recall.ReplayAnswer.REFUSED) {
                    ctx.refuse(Component.translatable("stint.recall.no_replay"));
                    return;
                }
                t.putInt("replays_left", t.getInt("replays_left") - 1);
                t.putLong("show", ctx.now() + t.getInt("lead"));
                ctx.state(t);
            }
            case RecallAct.Answer ans -> {
                if (ctx.now() < st.showEnd()) {
                    ctx.refuse(Component.translatable("stint.recall.watch_first"));
                    return;
                }
                final int k = st.answers().size();
                if (k >= st.seq().size()) return;
                final Anchor.Face hit = new Anchor.Face(ans.pos(), ans.face(), clamp01(ans.u()), clamp01(ans.v()));
                final boolean right = Recall.right(st.judge(), st.seq().get(k), hit, st.radius());
                final List<Anchor.Face> answers = new ArrayList<>(st.answers());
                answers.add(hit);
                final byte[] marks = java.util.Arrays.copyOf(t.getByteArray("right"), k + 1);
                marks[k] = (byte) (right ? 1 : 0);
                RecallState.writeFaces(t, "ans", answers);
                t.putByteArray("right", marks);
                ctx.state(t);
                final List<Boolean> rights = RecallState.of(t).rights();
                // 0.6.0: a right answer's note, a step higher than the last right one's, played by the server so every
                // watcher hears it, the last answer's too (the step ends on it, and its summary is never sent)
                if (right) ctx.settings().looks().answerSound().ifPresent(n -> {
                    final float pitch = Recall.answerPitch(n.pitch(), Recall.rightCount(rights) - 1, n.step());
                    BuiltInRegistries.SOUND_EVENT.getOptional(n.id()).ifPresent(snd -> {
                        final net.minecraft.world.phys.Vec3 w = hit.world();
                        ctx.level().playSound(null, w.x, w.y, w.z, snd, net.minecraft.sounds.SoundSource.BLOCKS, 1F, pitch);
                        if (dev.acemagex.stint.Stint.TEST) {
                            NOTES_FOR_TEST.computeIfAbsent(ctx.record().identity().asKey(), rk -> java.util.Collections.synchronizedList(new ArrayList<>()))
                                    .add(n.id() + "@" + String.format(java.util.Locale.ROOT, "%.3f", pitch));
                        }
                    });
                });
                if (Recall.over(rights, st.seq().size(), st.onMiss())) ctx.pass(Recall.score(rights, st.seq().size()));
            }
        }
    }

    private static float clamp01(final float f) {
        return Float.isFinite(f) ? Math.max(0, Math.min(1, f)) : 0.5F;
    }

    /**
     * Not begun while the target shows fewer than {@link #MIN_POOL} blocks with an exposed face and no props stand in
     * for them: a one-block glimpse is no memory game, and the player can dig more of it out. Nothing is drawn.
     */
    @Override
    public Optional<Component> ready(final StepContext<Settings, CompoundTag> ctx) {
        final Settings s = ctx.settings();
        if (s.from() != From.FACES && s.along().isPresent() && ctx.props(s.along().get()).size() >= 2) return Optional.empty();
        final int blocks = faces(VeinFaces.members(ctx), VeinFaces.full(ctx.level())).size();
        return blocks >= MIN_POOL ? Optional.empty() : Optional.of(Component.translatable("stint.recall.uncover", blocks, MIN_POOL));
    }

    /**
     * Taken up again: the attempt goes on where it stood (the author's R7), the showing not repeated, unless nothing has
     * been answered and nobody held the stint as its showing began (it began as its holder left): that showing is shown
     * from now. The holder's own touches during a showing they saw change nothing.
     */
    @Override
    public void resumed(final StepContext<Settings, CompoundTag> ctx) {
        final CompoundTag t = ctx.state().copy();
        if (!Recall.showAgain(!RecallState.of(t).answers().isEmpty(), t.getBoolean("seen"))) return;
        t.putLong("show", ctx.now() + t.getInt("lead"));
        t.putBoolean("seen", true);
        ctx.state(t);
        ctx.touch();
    }

    // Leaving (logout, quitting, the idle limit, too far, death) keeps the attempt open, its answers kept (the author's R7):
    // StepType's default left, which leaves an open step as it is. The stint waits for a take-up.

    @Override
    public Optional<CompoundTag> shown(final StepContext<Settings, CompoundTag> ctx) {
        final CompoundTag t = ctx.state().copy();
        final Settings s = ctx.settings();
        t.putString("texture", s.texture().toString());
        t.putInt("colour", s.colour());
        t.putInt("hit_colour", s.hitColour());
        t.putInt("miss_colour", s.missColour());
        s.sound().filter(id -> BuiltInRegistries.SOUND_EVENT.containsKey(id)).ifPresent(id -> t.putString("sound", id.toString()));
        // 0.5.0: the flash's outline, so every client draws it alike
        putOutline(t, s.outline());
        // 0.6.0: the flash's looks
        putLooks(t, s.looks());
        return Optional.of(t);
    }
}
