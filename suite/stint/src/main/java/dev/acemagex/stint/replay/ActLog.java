package dev.acemagex.stint.replay;

import dev.acemagex.heddle.api.CellMask;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;

/** A stint being recorded: each act of its player as it is taken. Once something is missing it says what, and keeps no more. Internal. */
public final class ActLog {

    private final ResourceLocation file;
    private final ResourceLocation sequence;
    private final List<Recording.Step> steps;
    private final Recording.Start start;
    private final Frame here;
    private final long begun;
    private final UUID player;
    private final Strokes strokes = new Strokes();
    private final List<Heard> acts = new ArrayList<>();
    private Optional<CellMask> left = Optional.empty();
    private String lacks;

    /** An act and its form: what the step refused of it stands in it only once the step has heard it. */
    private record Heard(int at, String step, CompoundTag kept, ActForm<?> form, Object act) { }

    public ActLog(final ResourceLocation file, final ResourceLocation sequence, final List<Recording.Step> steps, final Recording.Start start, final Frame here, final long begun, final UUID player) {
        this.file = Objects.requireNonNull(file, "file");
        this.sequence = Objects.requireNonNull(sequence, "sequence");
        this.steps = List.copyOf(steps);
        this.start = Objects.requireNonNull(start, "start");
        this.here = Objects.requireNonNull(here, "here");
        this.begun = begun;
        this.player = Objects.requireNonNull(player, "player");
    }

    /** An act taken by a step of this type and with these settings; no player: a live mechanic's own. */
    public void taken(final Optional<UUID> by, final String step, final ResourceLocation type, final Object settings, final Object act, final long now) {
        if (lacks != null) return;
        if (!by.equals(Optional.of(player))) {
            lack("not only its player worked on it");
            return;
        }
        final Optional<ActForm<?>> form = ActForms.of(type);
        final Optional<CompoundTag> kept = form.flatMap(f -> f.save(settings, act, here, strokes));
        if (kept.isEmpty()) lack("the acts of its step " + step + " (" + type + ") have no form to keep");
        else acts.add(new Heard((int) (now - begun), step, kept.get(), form.get(), act));
    }

    /** The stint ended, its piece left like this (as it stands, turned); {@code worked}: it completed or failed. */
    public void ended(final boolean worked, final Optional<CellMask> cells, final long now) {
        left = cells.map(c -> Turn.cells(c, Turn.back(here.turn())));
        // an end no act brought about would not come by playing the acts
        if (!worked) lack("its stint was cut short");
        else if (acts.isEmpty() || acts.get(acts.size() - 1).at() != now - begun) lack("its stint ended by itself, not by an act");
    }

    /** What it cannot hold; the first thing said stays. */
    public void lack(final String what) {
        if (lacks == null) lacks = what;
    }

    public UUID player() {
        return player;
    }

    public Recording recording() {
        return new Recording(file, sequence, steps, start, acts.stream().map(h -> new Recording.Act(h.at(), h.step(), h.kept(), h.form().refused(h.act()))).toList(), left, Optional.ofNullable(lacks));
    }
}
