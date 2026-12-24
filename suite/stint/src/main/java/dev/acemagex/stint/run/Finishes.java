package dev.acemagex.stint.run;

import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.EffectCall;
import dev.acemagex.heddle.api.Harvest;
import dev.acemagex.heddle.api.HarvestContext;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.Outputs;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.heddle.api.StillThere;
import dev.acemagex.heddle.api.Target;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.heddle.api.TargetQuery;
import dev.acemagex.heddle.api.TargetSpec;
import dev.acemagex.stint.api.StintEndReason;
import dev.acemagex.stint.api.StintProp;
import dev.acemagex.stint.data.Defs.FinishDef;
import dev.acemagex.stint.data.Defs.SequenceFile;
import dev.acemagex.stint.data.Defs.YieldDef;
import dev.acemagex.stint.record.PropStore;
import dev.acemagex.stint.record.Rec;
import dev.acemagex.stint.seq.Progress;
import dev.acemagex.stint.step.Drive;
import dev.acemagex.stint.step.HammerStep;
import dev.acemagex.stint.step.HasPaths;
import dev.acemagex.stint.step.PopOrder;
import dev.acemagex.stint.step.WebLight;
import dev.acemagex.stint.work.Placed;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * A sequence's {@code finish} played (0.11.0, docs/api-sketch-0.11.md, section 4): once every step has resolved a light
 * runs along the line, then the target's blocks go one by one in the order it reached them. Each block breaks, pays and
 * leaves the record within one tick, so at every moment it is either standing and in the record, or gone and paid for:
 * whatever stops a finish halfway loses nothing and pays nothing twice. Server thread only. Internal.
 */
final class Finishes {

    private final Engine engine;
    /** Records with a finish begun or waiting, by key: looked at each tick. */
    private final Map<String, TargetIdentity> running = new HashMap<>();
    /** Finishes that threw, each logged once. */
    private final Set<String> threw = new HashSet<>();

    Finishes(final Engine engine) {
        this.engine = engine;
    }

    /** A record read from the file. */
    void read(final Rec r) {
        if (!r.released && r.finish != null) running.put(r.identity().asKey(), r.identity());
    }

    /**
     * Whether the record completes by a finish: one is under way, or every step has resolved and its sequence has one
     * (which is then set up, waiting). False for a record that completes as before 0.11.0.
     */
    private boolean finishing(final Rec r, final SequenceFile seq) {
        if (r.released) return false;
        if (r.finish != null) return true;
        if (seq == null || seq.finish().isEmpty() || !(r.identity().id() instanceof TargetId.AtBlock) || !Progress.complete(seq.optionals(), engine.states(r))) return false;
        final List<BlockPos> members = r.liveMembers();
        final Rec.Finish f = new Rec.Finish();
        for (final int i : PopOrder.order(paths(r, seq), members, first(r))) f.left.add(members.get(i));
        f.count = members.size();
        r.finish = f;
        running.put(r.identity().asKey(), r.identity());
        engine.file().setDirty();
        return true;
    }

    /** The line the light follows: the named step's, as its state kept it; none when it has none, or cannot be read. */
    private List<List<Vec3>> paths(final Rec r, final SequenceFile seq) {
        final int i = seq.finish().map(d -> seq.index(d.along())).orElse(-1);
        if (i < 0) return List.of();
        try {
            return engine.state(r, i, seq.steps().get(i)) instanceof HasPaths p ? p.paths() : List.of();
        } catch (final RuntimeException ex) {
            Engine.LOG.warn("Stint: the line of {} could not be read for its finish ({}): its blocks go from the first prop", r.identity().asKey(), ex.toString());
            return List.of();
        }
    }

    private Vec3 first(final Rec r) {
        for (final StintProp p : PropStore.all(r, engine.ops())) if (p.line().at() instanceof Anchor.Face f) return f.world();
        return null;
    }

    private static Target one(final Rec r, final BlockPos m) {
        return new Target(TargetIdentity.of(r.identity().kind(), r.identity().dimension().orElseThrow(), new TargetId.AtBlock(m)), List.of(m), r.target.data());
    }

    private StillThere there(final Rec r, final TargetSpec spec, final BlockPos m) {
        try {
            return spec.stillThere(new TargetQuery(engine.server(), one(r, m)));
        } catch (final RuntimeException ex) {
            Engine.LOG.error("Stint: the still-there check of {} in {} threw: {}", m, r.identity().asKey(), ex.toString());
            return StillThere.UNKNOWN;
        }
    }

    /**
     * Asks the world about each live member of a finishing record: one broken, replaced or moved since leaves it, unpaid,
     * and the rest go on. With none left the stint ends. False when it ended here; true for every other record.
     */
    boolean settle(final Rec r) {
        final SequenceFile seq = engine.sequenceOf(r);
        if (!finishing(r, seq)) return true;
        final Optional<TargetSpec> spec = engine.spec(r);
        if (spec.isEmpty()) return true;
        final List<BlockPos> gone = new ArrayList<>();
        for (final BlockPos m : r.liveMembers()) if (there(r, spec.get(), m) == StillThere.GONE) gone.add(m);
        if (!gone.isEmpty()) {
            for (final BlockPos m : gone) drop(r, r.finish, m);
            changed(r);
        }
        if (!r.liveMembers().isEmpty()) return true;
        end(r, engine.level(r).flatMap(l -> engine.finisher(r, l)));
        return false;
    }

    private void drop(final Rec r, final Rec.Finish f, final BlockPos m) {
        f.left.remove(m);
        f.refused.remove(m);
        for (final StintProp p : PropStore.all(r, engine.ops())) {
            if (p.line().at() instanceof Anchor.Face a && a.pos().equals(m)) PropStore.remove(r, p.step(), p.line().key());
        }
    }

    /** The members changed: the index, the guard and the input claim leave the places out, and watchers are told. */
    private void changed(final Rec r) {
        engine.file().reindex(r);
        engine.places().sync(r);
        engine.propsChanged(r);
    }

    /** Nothing is left to take: with a player there the stint completes and what it holds is theirs; with none, the target is gone. */
    private void end(final Rec r, final Optional<ServerPlayer> player) {
        player.ifPresent(p -> engine.giveInputs(r, p));
        engine.end(r, player.isPresent() ? StintEndReason.COMPLETED : StintEndReason.TARGET_GONE, Optional.empty(), player);
    }

    /**
     * The last step resolved, or the stint was touched again. True when a finish answers for the record: it begins, goes
     * on, or waits for a survival player and the whole of what stands to be loaded.
     */
    boolean complete(final Rec r, final Optional<ServerPlayer> player) {
        final SequenceFile seq = engine.sequenceOf(r);
        if (!finishing(r, seq)) return false;
        if (!settle(r)) return true;
        // a reload took the sequence's finish away: what is left is harvested at once, as any stint
        if (seq != null && seq.finish().isEmpty()) return false;
        final Optional<ServerLevel> level = engine.level(r);
        if (seq != null && level.isPresent() && !r.finish.begun && player.filter(p -> Engine.mayHarvest(p, level.get())).isPresent() && loaded(r, level.get())) {
            begin(r, seq.finish().get(), !paths(r, seq).isEmpty());
        } else {
            engine.file().setDirty();
            engine.propsChanged(r);
        }
        return true;
    }

    private static boolean loaded(final Rec r, final ServerLevel level) {
        return r.liveMembers().stream().allMatch(level::isLoaded);
    }

    /** The light starts: told to watchers by the step it runs along, whose shown data says since when ({@link Engine#FINISH}). */
    private void begin(final Rec r, final FinishDef d, final boolean line) {
        final long now = engine.now();
        r.finish.begun = true;
        r.finish.light = now;
        r.finish.from = now + (line ? d.lightTicks() : 0);
        r.finish.paused = false;
        engine.propsChanged(r);
    }

    /** What clients draw the light from: since when, for how long, its colour, and whether its line lies off the target altogether. */
    CompoundTag light(final Rec r, final SequenceFile seq) {
        final FinishDef d = seq.finish().orElseThrow();
        final CompoundTag t = new CompoundTag();
        t.putLong("start", r.finish.light);
        t.putInt("ticks", d.lightTicks());
        t.putInt("colour", d.lightColour());
        // a line drawn beside the target is not taken away with its blocks
        if (paths(r, seq).stream().allMatch(p -> WebLight.standing(p, r.target.members()).isEmpty())) t.putBoolean("off", true);
        return t;
    }

    /** The session ended: a finish under way waits, and the player who leaves is told how it goes on. */
    void left(final Rec r, final ServerPlayer player) {
        if (r.finish != null && r.finish.begun) player.displayClientMessage(Component.translatable("stint.finish.waits"), true);
    }

    /** Each tick, after everything else of Stint's: one finish that throws stops no other. */
    void tick() {
        if (running.isEmpty()) return;
        for (final TargetIdentity id : List.copyOf(running.values())) {
            final Optional<Rec> r = engine.file().get(id).filter(x -> !x.released && x.finish != null);
            if (r.isEmpty()) {
                running.remove(id.asKey());
                threw.remove(id.asKey());
                continue;
            }
            try {
                tick(r.get());
            } catch (final RuntimeException ex) {
                if (threw.add(id.asKey())) Engine.LOG.error("Stint: the finish of {} threw: {}", id.asKey(), ex.toString(), ex);
            }
        }
    }

    private void tick(final Rec r) {
        final Rec.Finish f = r.finish;
        final SequenceFile seq = engine.sequenceOf(r);
        final Optional<ServerLevel> level = engine.level(r);
        final Optional<ServerPlayer> p = level.flatMap(l -> engine.finisher(r, l));
        if (seq == null || p.isEmpty() || engine.spec(r).isEmpty() || !loaded(r, level.get())) {
            f.paused = true;
            return;
        }
        if (!f.begun || seq.finish().isEmpty()) {
            engine.complete(r, p);
            return;
        }
        final FinishDef d = seq.finish().get();
        final long now = engine.now();
        if (f.paused) {
            // it goes on from where it stopped: the start moves with the wait, so nothing is caught up with in one tick
            f.paused = false;
            f.from = Math.max(f.from, now - due(d, f));
            engine.file().setDirty();
        }
        if (now < f.from || !f.left.isEmpty() && now < f.from + due(d, f)) return;
        if (!settle(r)) return;
        while (!f.left.isEmpty() && now >= f.from + due(d, f) && engine.finisher(r, level.get()).equals(p)) {
            f.turns++;
            if (!pop(r, seq, d, f, f.left.get(0), p.get(), level.get())) return;
        }
        if (!f.left.isEmpty()) return;
        // what would not break is tried once more, then keeps a released record, as a harvest's leftover does
        for (final BlockPos m : List.copyOf(f.refused)) {
            if (!engine.finisher(r, level.get()).equals(p)) break;
            if (!pop(r, seq, d, f, m, p.get(), level.get())) return;
        }
        // asked again: a break's listener may have sent the player away. With nothing left the stint ends whoever is there,
        // since nobody could ever touch it again; with something left it waits for the next touch
        final List<BlockPos> standing = r.liveMembers();
        final Optional<ServerPlayer> still = engine.finisher(r, level.get());
        if (standing.isEmpty()) {
            end(r, still);
        } else if (still.isPresent()) {
            end(r, still);
            engine.keepReleased(r, level.get(), standing, true);
        }
    }

    /** Ticks after the pop's start at which the next block goes: the k-th of n at k times the pop's length over n. */
    private static long due(final FinishDef d, final Rec.Finish f) {
        return f.count <= 0 ? 0 : (long) f.turns * d.popTicks() / f.count;
    }

    /**
     * One block goes: broken, its drops run through the yields and given, its props and its place out of the record, all
     * now. One that does not break moves to the refused; one something else took meanwhile (its neighbour's break) leaves
     * unpaid. False when the stint ended, or another began, inside it.
     */
    private boolean pop(final Rec r, final SequenceFile seq, final FinishDef d, final Rec.Finish f, final BlockPos m, final ServerPlayer p, final ServerLevel level) {
        final Optional<TargetSpec> spec = engine.spec(r);
        if (spec.isEmpty()) return true;
        // everything read from the record first: a listener of the break may end or reset the stint
        final List<Double> scores = new ArrayList<>();
        for (final YieldDef y : seq.yields()) scores.add(Engine.weighted(r, seq, y.score()));
        final RuleContext context = engine.context(r, level, Optional.of(p), Placed.of(level, List.of(m))).build();
        final List<Anchor.Face> props = new ArrayList<>();
        for (final StintProp x : PropStore.all(r, engine.ops())) if (x.line().at() instanceof Anchor.Face a && a.pos().equals(m)) props.add(a);
        Harvest h = Harvest.NOTHING;
        boolean taken = false;
        try {
            h = spec.get().harvest(new HarvestContext(p, one(r, m), Engine.HARVEST));
            taken = h.refused() == 0;
        } catch (final RuntimeException ex) {
            Engine.LOG.error("Stint: the harvest of {} in {} threw: {}", m, r.identity().asKey(), ex.toString());
        }
        // paid for when this break took it, and only then; out of the record when it is gone, however it went. One taken is
        // never asked for again, even if a vein block stands in its place by now: it would be paid twice
        final boolean gone = taken || there(r, spec.get(), m) == StillThere.GONE;
        if (taken) {
            final Outputs outputs = Outputs.ofItems(new ArrayList<>(h.drops()));
            for (int i = 0; i < seq.yields().size(); i++) {
                final RuleContext.Builder b = context.toBuilder();
                if (!Double.isNaN(scores.get(i))) b.score(scores.get(i));
                try {
                    seq.yields().get(i).run().apply(b.build(), outputs);
                } catch (final RuntimeException ex) {
                    Engine.LOG.error("Stint: a yield outcome of {} threw: {}", r.identity().asKey(), ex.toString());
                }
            }
            for (final ItemStack st : outputs.items()) Engine.giveTo(p, st.copy());
        } else {
            // a kind that refused and still handed something over: it is the player's, with no yield run on it
            for (final ItemStack st : h.drops()) Engine.giveTo(p, st.copy());
        }
        if (h.experience() > 0) ExperienceOrb.award(level, p.position(), h.experience());
        if (!engine.alive(r) || r.finish != f) {
            // reset inside the break: what stood got a record of its own while this block was still among it
            if (gone) engine.releasedWithout(level, m);
            return false;
        }
        if (gone) {
            drop(r, f, m);
            if (taken) {
                for (final Anchor.Face a : props) effect(r, d, a, level);
                if (!f.sounded) sound(r, d, m, level);
                f.sounded = true;
            }
            changed(r);
        } else if (f.left.remove(m)) {
            f.refused.add(m);
            engine.file().setDirty();
        }
        return true;
    }

    private static void effect(final Rec r, final FinishDef d, final Anchor.Face at, final ServerLevel level) {
        if (d.effect().isEmpty()) return;
        HeddleApi.effects().play(level, new EffectCall(d.effect().get(), r.identity(), at, 0, 1F));
        if (dev.acemagex.stint.Stint.TEST) Drive.TEST_EFFECTS.add(r.identity().asKey() + " " + d.effect().get());
    }

    private static void sound(final Rec r, final FinishDef d, final BlockPos m, final ServerLevel level) {
        d.popSound().flatMap(BuiltInRegistries.SOUND_EVENT::getOptional).ifPresent(snd -> {
            level.playSound(null, m, snd, SoundSource.BLOCKS, 1F, 1F);
            if (dev.acemagex.stint.Stint.TEST) HammerStep.TEST_SOUNDS.add(r.identity().asKey() + " " + snd.getLocation());
        });
    }
}
