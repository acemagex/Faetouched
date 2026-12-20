package dev.acemagex.stint.step;

import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.CellReplay;
import dev.acemagex.heddle.api.PickEvent;
import dev.acemagex.heddle.api.PickHandler;
import dev.acemagex.heddle.api.PickPhase;
import dev.acemagex.heddle.api.PickReport;
import dev.acemagex.heddle.api.PickSample;
import dev.acemagex.stint.Stint;
import dev.acemagex.stint.api.ActResult;
import dev.acemagex.stint.api.RecordView;
import dev.acemagex.stint.api.StepState;
import dev.acemagex.stint.api.StepView;
import dev.acemagex.stint.api.StintApi;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;

/**
 * The server half of {@code stint:carve}'s scene (docs/api-sketch-0.7.md, 3.5): a held stroke on the client's
 * {@code "workpiece"} volume (a body at resolution 16, a cells volume at 1). Each {@code SAMPLES} report's samples that
 * carry chips become {@link CarveStep.Chips} acts on the record's open carve step, through {@code Stints.act}, so only the
 * record's holder carves; the step replays them. One {@link Stroke} per open stroke (player and stroke number): the
 * replay's tally, and the chips refused so far, dropped at its release or cancel. Heddle has checked the report's rate,
 * order, timing and the chips' count and bounds; everything else is the replay's.
 *
 * <p>Since 0.7.2 (B-190) a refused chip is never silent: each is logged (at info under the test switch, else debug), and
 * under the test switch the player is told at a stroke's first refusal, with its reason, and at its end how many were
 * refused and why (the author's rule that a miss must not be silent).
 */
public final class CarvePicks implements PickHandler {

    private static final Logger LOG = LogUtils.getLogger();
    public static final ResourceLocation SCENE = CarveStep.ID;

    /** One held stroke: the replay's tally, and its refusals by reason. */
    private static final class Stroke {
        final CellReplay.StrokeTally tally = new CellReplay.StrokeTally();
        final Map<CellReplay.Reason, Integer> refused = new EnumMap<>(CellReplay.Reason.class);
    }

    private final Map<String, Stroke> strokes = new HashMap<>();

    @Override
    public void picked(final PickEvent event) {
        final PickReport r = event.report();
        if (!r.volume().equals(CarveStep.VOLUME)) return;
        final ServerPlayer player = event.player();
        final String key = player.getUUID() + "#" + r.stroke();
        if (r.phase() == PickPhase.RELEASE || r.phase() == PickPhase.CANCEL) {
            final Stroke done = strokes.remove(key);
            if (done != null) ended(player, done);
            return;
        }
        if (r.phase() != PickPhase.SAMPLES) return;
        final Optional<RecordView> rec = StintApi.records(player.server).get(r.target());
        if (rec.isEmpty()) return;
        final Optional<String> step = openStep(rec.get());
        if (step.isEmpty()) return;
        final Stroke stroke = strokes.computeIfAbsent(key, k -> new Stroke());
        if (strokes.size() > 256) strokes.keySet().removeIf(k -> !k.equals(key));
        for (final PickSample s : r.samples()) {
            if (s.chips().isEmpty()) continue;
            final List<CellReplay.Refusal> refused = new ArrayList<>();
            final ActResult res = StintApi.stints().act(player, rec.get().identity(), step.get(),
                    new CarveStep.Chips(s, stroke.tally, player.getEyePosition(), player.blockInteractionRange(), refused));
            told(player, rec.get(), stroke, refused);
            if (res instanceof ActResult.Refused no) {
                if (Stint.TEST) LOG.info("Stint: {}'s chips on {} not taken: {}", player.getScoreboardName(), rec.get().identity().asKey(), no.reason().getString());
                return;
            }
        }
    }

    /** Hands a sample to the record's open carve step as the pick path would (the rows' entry, under the test switch). */
    public ActResult replayForTest(final ServerPlayer player, final RecordView rec, final PickSample s, final int stroke) {
        final Optional<String> step = openStep(rec);
        if (step.isEmpty()) return new ActResult.Refused(Component.literal("no open carve step"));
        final Stroke st = strokes.computeIfAbsent(player.getUUID() + "#" + stroke, k -> new Stroke());
        final List<CellReplay.Refusal> refused = new ArrayList<>();
        final ActResult res = StintApi.stints().act(player, rec.identity(), step.get(), new CarveStep.Chips(s, st.tally, player.getEyePosition(), player.blockInteractionRange(), refused));
        told(player, rec, st, refused);
        return res;
    }

    /** One sample's refusals: logged, and at the stroke's first refusal told to the player under the test switch. */
    private static void told(final ServerPlayer player, final RecordView rec, final Stroke stroke, final List<CellReplay.Refusal> refused) {
        if (refused.isEmpty()) return;
        final boolean first = stroke.refused.isEmpty();
        for (final CellReplay.Refusal f : refused) stroke.refused.merge(f.reason(), 1, Integer::sum);
        final String why = reasons(refused);
        if (Stint.TEST) {
            LOG.info("Stint: {} chip(s) of {} refused on {}: {}", refused.size(), player.getScoreboardName(), rec.identity().asKey(), why);
            if (first) player.sendSystemMessage(Component.translatable("stint.carve.refused", why));
        } else {
            LOG.debug("Stint: {} chip(s) of {} refused on {}: {}", refused.size(), player.getScoreboardName(), rec.identity().asKey(), why);
        }
    }

    /** A stroke ended: under the test switch, how many of its chips were refused and why. */
    private static void ended(final ServerPlayer player, final Stroke s) {
        if (s.refused.isEmpty() || !Stint.TEST) return;
        final int n = s.refused.values().stream().mapToInt(Integer::intValue).sum();
        final String why = s.refused.entrySet().stream().map(e -> e.getKey().name().toLowerCase(Locale.ROOT) + " " + e.getValue()).collect(Collectors.joining(", "));
        player.sendSystemMessage(Component.translatable("stint.carve.refused_stroke", n, why));
    }

    /** The reasons of a sample's refusals, as "far_from_hit at cell 1234, face_covered at cell 1250". */
    static String reasons(final List<CellReplay.Refusal> refused) {
        return refused.stream().map(f -> f.reason().name().toLowerCase(Locale.ROOT) + " at cell " + f.chip().cell()).collect(Collectors.joining(", "));
    }

    /** Test: how many chips of this stroke have been refused so far. */
    public int refusedForTest(final ServerPlayer player, final int stroke) {
        final Stroke s = strokes.get(player.getUUID() + "#" + stroke);
        return s == null ? 0 : s.refused.values().stream().mapToInt(Integer::intValue).sum();
    }

    static Optional<String> openStep(final RecordView r) {
        for (final StepView s : r.steps()) {
            if (s.type().equals(CarveStep.ID) && s.state() == StepState.PENDING) return Optional.of(s.id());
        }
        return Optional.empty();
    }
}
