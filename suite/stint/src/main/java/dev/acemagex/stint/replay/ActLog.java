package dev.acemagex.stint.replay;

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
    private final List<Recording.Act> acts = new ArrayList<>();
    private String lacks;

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
        final Optional<CompoundTag> kept = ActForms.of(type).flatMap(f -> f.save(settings, act, here, strokes));
        if (kept.isEmpty()) lack("the acts of its step " + step + " (" + type + ") have no form to keep");
        else acts.add(new Recording.Act((int) (now - begun), step, kept.get()));
    }

    /** What it cannot hold; the first thing said stays. */
    public void lack(final String what) {
        if (lacks == null) lacks = what;
    }

    public UUID player() {
        return player;
    }

    public Recording recording() {
        return new Recording(file, sequence, steps, start, acts, Optional.ofNullable(lacks));
    }
}
