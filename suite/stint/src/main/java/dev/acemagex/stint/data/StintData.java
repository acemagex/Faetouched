package dev.acemagex.stint.data;

import com.google.gson.JsonElement;
import com.mojang.serialization.DataResult;
import dev.acemagex.stint.api.OnFail;
import dev.acemagex.stint.data.Defs.SequenceFile;
import dev.acemagex.stint.data.Defs.StepDef;
import dev.acemagex.stint.data.Defs.TargetFile;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Consumer;
import net.minecraft.resources.ResourceLocation;

/**
 * One data load's target and sequence files, after every check (docs/data-formats-targets-and-sequences.md): each file alone
 * ({@link Readers}), then across files: a target's sequence loaded; the builder's floor on every sequence an ore target
 * file names; a hand-off's target file loaded. A file refused is left out with one message naming it; the rest load.
 */
public final class StintData {

    /** The step type a live session is: never allowed on ore, since a live session can fail. */
    public static final ResourceLocation LIVE_SESSION = ResourceLocation.fromNamespaceAndPath("stint", "live_session");

    public static final StintData EMPTY = new StintData(Map.of(), Map.of(), List.of());

    private final Map<ResourceLocation, TargetFile> targets;
    private final Map<ResourceLocation, SequenceFile> sequences;
    private final List<String> refused;
    private final List<TargetFile> asked;

    private StintData(final Map<ResourceLocation, TargetFile> targets, final Map<ResourceLocation, SequenceFile> sequences, final List<String> refused) {
        this.targets = Collections.unmodifiableMap(new TreeMap<>(targets));
        this.sequences = Collections.unmodifiableMap(new TreeMap<>(sequences));
        this.refused = List.copyOf(refused);
        this.asked = this.targets.values().stream().sorted(Comparator.comparingInt((TargetFile t) -> t.pieces().asks()).reversed()).toList();
    }

    /** Target files in ID order. */
    public Map<ResourceLocation, TargetFile> targets() {
        return targets;
    }

    /**
     * Target files in the order a touch asks them (0.21.0): those that say more of their workpiece first ({@link Defs.PieceRule}),
     * since one that takes every workpiece would leave them none, and of equal ones by ID, as all were before.
     */
    public List<TargetFile> asked() {
        return asked;
    }

    public Map<ResourceLocation, SequenceFile> sequences() {
        return sequences;
    }

    public Optional<TargetFile> target(final ResourceLocation id) {
        return Optional.ofNullable(targets.get(id));
    }

    /** This data with one sequence in the place of the one of its ID (the test rows' stand-in for a reload). */
    public StintData with(final SequenceFile sequence) {
        final Map<ResourceLocation, SequenceFile> next = new TreeMap<>(sequences);
        next.put(sequence.id(), sequence);
        return new StintData(targets, next, refused);
    }

    public Optional<SequenceFile> sequence(final ResourceLocation id) {
        return Optional.ofNullable(sequences.get(id));
    }

    /**
     * 0.14.0: a message for each target file whose sequence has a step on its way out ({@code stint:recall}). A sequence no
     * target names is left alone: a pack keeps one for the stints already begun on it.
     */
    public List<String> deprecated() {
        final List<String> out = new ArrayList<>();
        for (final TargetFile t : targets.values()) {
            final SequenceFile s = sequences.get(t.sequence());
            if (s != null && s.steps().stream().anyMatch(d -> d.typeId().equals(dev.acemagex.stint.step.RecallStep.ID))) {
                out.add("target " + t.id() + ": its sequence " + s.id() + " has a stint:recall step, which is deprecated since 0.14.0 and goes in a later version");
            }
        }
        return out;
    }

    /** The messages of every file refused in this load. */
    public List<String> refused() {
        return refused;
    }

    public static StintData readAll(final Map<ResourceLocation, JsonElement> targetFiles, final Map<ResourceLocation, JsonElement> sequenceFiles,
                                    final Readers.Env env, final Consumer<String> log) {
        return readAll(targetFiles, sequenceFiles, List.of(), env, log);
    }

    /** As above; {@code unread} holds a message for each file that could not be read at all, refused before the others. */
    public static StintData readAll(final Map<ResourceLocation, JsonElement> targetFiles, final Map<ResourceLocation, JsonElement> sequenceFiles,
                                    final List<String> unread, final Readers.Env env, final Consumer<String> log) {
        final List<String> refused = new ArrayList<>(unread);
        final Map<ResourceLocation, SequenceFile> sequences = new TreeMap<>();
        for (final Map.Entry<ResourceLocation, JsonElement> e : new TreeMap<>(sequenceFiles).entrySet()) {
            final DataResult<SequenceFile> r = Readers.sequence(e.getKey(), e.getValue(), env);
            if (r.error().isPresent()) refused.add("sequence " + r.error().get().message());
            else sequences.put(e.getKey(), r.result().orElseThrow());
        }
        final Map<ResourceLocation, TargetFile> read = new TreeMap<>();
        for (final Map.Entry<ResourceLocation, JsonElement> e : new TreeMap<>(targetFiles).entrySet()) {
            final DataResult<TargetFile> r = Readers.target(e.getKey(), e.getValue(), env);
            if (r.error().isPresent()) refused.add("target " + r.error().get().message());
            else read.put(e.getKey(), r.result().orElseThrow());
        }
        final Map<ResourceLocation, TargetFile> targets = new TreeMap<>();
        for (final TargetFile t : read.values()) {
            final SequenceFile s = sequences.get(t.sequence());
            if (s == null) {
                refused.add("target " + t.id() + ": its sequence " + t.sequence() + " did not load");
                continue;
            }
            // 0.7.0: a zone's blocks are a player's plot, never consumed by a failed stint
            if (s.remains().map(Defs.RemainsDef::consume).orElse(false) && t.spec().kind().equals(ResourceLocation.fromNamespaceAndPath("heddle", "zone"))) {
                refused.add("target " + t.id() + ": its sequence " + s.id() + " consumes its target in \"remains\", and a zone's blocks are never consumed");
                continue;
            }
            // 0.9.0: a live session is played on a zone, whose watch says when the whole of it is loaded
            if (s.steps().stream().anyMatch(d -> d.typeId().equals(LIVE_SESSION)) && !t.spec().kind().equals(ResourceLocation.fromNamespaceAndPath("heddle", "zone")) && !t.ore()) {
                refused.add("target " + t.id() + ": its sequence " + s.id() + " has a live session, which is played on a heddle:zone, not on " + t.spec().kind());
                continue;
            }
            // 0.14.0: doing nothing never ends a live session
            if (t.session().idleTicks().isPresent() && s.steps().stream().anyMatch(d -> d.typeId().equals(LIVE_SESSION))) {
                refused.add("target " + t.id() + ": its sequence " + s.id() + " has a live session, which has no idle time (\"session\".\"idle_ticks\")");
                continue;
            }
            // 0.11.0: a finish takes the target's blocks one by one: a zone's are never taken, and an entity has none
            if (s.finish().isPresent() && (t.spec().kind().equals(ResourceLocation.fromNamespaceAndPath("heddle", "zone"))
                    || t.spec().kind().equals(ResourceLocation.fromNamespaceAndPath("heddle", "entity")))) {
                refused.add("target " + t.id() + ": its sequence " + s.id() + " has a \"finish\", which is for a target made of blocks, not " + t.spec().kind());
                continue;
            }
            // 0.18.0: a flaw is hidden in blocks: a zone or an entity has no face to sound, and the step would never end
            if (s.steps().stream().anyMatch(d -> d.typeId().equals(dev.acemagex.stint.step.SoundStep.ID)) && (t.spec().kind().equals(ResourceLocation.fromNamespaceAndPath("heddle", "zone"))
                    || t.spec().kind().equals(ResourceLocation.fromNamespaceAndPath("heddle", "entity")))) {
                refused.add("target " + t.id() + ": its sequence " + s.id() + " has a stint:sound step, which is for a target made of blocks, not " + t.spec().kind());
                continue;
            }
            if (t.ore()) {
                final String why = floorProblem(s);
                if (why != null) {
                    refused.add("target " + t.id() + ": the builder's floor (\"floor\": \"ore\") refuses its sequence " + s.id() + ": " + why);
                    continue;
                }
            }
            targets.put(t.id(), t);
        }
        // a sequence's hand_off must name a target file that loaded; a target file whose sequence hands off to one that did
        // not is refused with it, until nothing changes (a refusal can leave another hand-off pointing nowhere)
        boolean changed = true;
        while (changed) {
            changed = false;
            for (final TargetFile t : List.copyOf(targets.values())) {
                final SequenceFile s = sequences.get(t.sequence());
                if (s.handOff().isPresent() && !targets.containsKey(s.handOff().get())) {
                    refused.add("target " + t.id() + ": its sequence " + s.id() + " hands off to " + s.handOff().get() + ", which did not load");
                    targets.remove(t.id());
                    changed = true;
                }
            }
        }
        refused.forEach(m -> log.accept("refused " + m));
        return new StintData(targets, sequences, refused);
    }

    /**
     * Why a sequence cannot be played on ore (the builder's floor: a vein can always be finished with no skill for the
     * full count, so nothing on ore can end a stint but completion), or null when it can.
     */
    public static String floorProblem(final SequenceFile s) {
        if (!s.harvest()) return "on ore a sequence harvests (\"harvest\" true)";
        // 0.7.0: remains are what a failed stint leaves, and a stint on ore never fails
        if (s.remains().isPresent()) return "it names \"remains\", which a stint on ore never leaves (it never fails)";
        for (final StepDef d : s.steps()) {
            if (d.onFail() == OnFail.FAIL_STINT) return "step " + d.id() + " names on_fail fail_stint, and a stint on ore never fails";
            if (d.typeId().equals(LIVE_SESSION)) return "step " + d.id() + " is a live session, which can fail";
            if (!d.optional() && d.needs().isPresent() && !toolOnly(d.needs().get().source())) {
                return "required step " + d.id() + " needs a condition other than heddle:tool_can (on ore a required step asks only for the tool that may mine it)";
            }
        }
        return null;
    }

    private static boolean toolOnly(final JsonElement source) {
        if (!source.isJsonObject()) return false;
        final String type = Readers.string(source.getAsJsonObject().get("type"));
        return "heddle:tool_can".equals(type) || "tool_can".equals(type);
    }
}
