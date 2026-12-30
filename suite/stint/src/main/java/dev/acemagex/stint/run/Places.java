package dev.acemagex.stint.run;

import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.ClaimPlace;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.InputClaim;
import dev.acemagex.heddle.api.InputClaimRequest;
import dev.acemagex.heddle.api.InputClaims;
import dev.acemagex.heddle.api.KindClaim;
import dev.acemagex.heddle.api.PickButton;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.stint.record.Rec;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import org.slf4j.Logger;

/**
 * Stint's input claims on Heddle 0.11.0 (0.3.1, B-168; suite/heddle/docs/claims.md, and
 * knowledge/archive/suite-api-sketches/heddle/api-sketch-0.11.md, section 2.4, as written): the blocks
 * every target file starts from, claimed by kind in the stint band for use; and the place of each
 * record in play (in the record file and not released), claimed in the stint band for attack and use. At every write of
 * the record file the engine calls one of two: {@code sync} after a record is put (begun, started again, reset or released:
 * it claims, keeps, or, for a released record, stops), and {@code stop} after a record is removed (ended for any reason
 * but a reset, pruned). {@code sync} also runs for every record when the engine starts, and for an entity record when its
 * entity joins a level. No path moves a claim in 0.3.1 (a record's members never shrink); stopAll ends them with the
 * engine. Claims are not saved: the engine claims again when it starts. Server thread only.
 */
public final class Places {

    private static final Logger LOG = LogUtils.getLogger();

    /** The owner of every record's place claim. */
    public static final ResourceLocation OWNER = ResourceLocation.fromNamespaceAndPath("stint", "stint");
    /** The owner of the kind claim. */
    public static final ResourceLocation KINDS = ResourceLocation.fromNamespaceAndPath("stint", "targets");
    /** What a record's place takes. */
    public static final Set<PickButton> PLACE_BUTTONS = Set.of(PickButton.ATTACK, PickButton.USE);
    /** What the kind claim takes: the use button only (a vein is marked with it). */
    public static final Set<PickButton> KIND_BUTTONS = Set.of(PickButton.USE);

    private final Engine engine;
    private final Map<String, InputClaim> claims = new HashMap<>();

    Places(final Engine engine) {
        this.engine = engine;
    }

    /**
     * The place a record claims: its members, its zone and the air its watch covers above, or its entity; empty for a
     * record that claims nothing (released, or a kind of id Stint does not claim).
     */
    static Optional<ClaimPlace> place(final Rec r, final int above) {
        if (r.released) return Optional.empty();
        return switch (r.identity().id()) {
            // 0.7.0: never a carved-away identity place (liveMembers)
            case TargetId.AtBlock b -> r.liveMembers().isEmpty() || r.liveMembers().size() > ClaimPlace.MAX_BLOCKS
                    ? Optional.empty() : Optional.of(new ClaimPlace.Blocks(new HashSet<>(r.liveMembers())));
            // the box its watch holds once watched (kept in the record, so an engine start claims what was watched),
            // else the zone and its target file's layers above, as the watch will take them
            case TargetId.Zone z -> Optional.of(new ClaimPlace.Box(r.expected != null ? r.expected.box() : Zones.watched(z, above)));
            case TargetId.OfEntity e -> Optional.of(new ClaimPlace.OfEntity(e.uuid()));
            default -> Optional.empty();
        };
    }

    /** The blocks of the kind claim: the union of every target file's {@code claimBlocks()}. */
    static <B> Set<B> kindBlocks(final List<Set<B>> perFile) {
        final Set<B> all = new HashSet<>();
        for (final Set<B> s : perFile) all.addAll(s);
        return all;
    }

    /**
     * Each file's blocks as {@code blocksOf} reads them; a file whose reading throws names no blocks, is passed to
     * {@code failed}, and is skipped, so one target spec can never stop the engine's start, a /reload or the test reload.
     */
    static <F, B> List<Set<B>> blocksPerFile(final java.util.Collection<F> files, final java.util.function.Function<F, Set<B>> blocksOf,
            final java.util.function.BiConsumer<F, RuntimeException> failed) {
        final List<Set<B>> out = new java.util.ArrayList<>();
        for (final F f : files) {
            try {
                out.add(blocksOf.apply(f));
            } catch (final RuntimeException ex) {
                failed.accept(f, ex);
            }
        }
        return out;
    }

    /** Claims the kinds again from the target files now loaded (server start, a /reload); empty sets clear it. */
    public void claimKinds() {
        final List<Set<Block>> perFile = blocksPerFile(engine.data().targets().values(), tf -> tf.spec().claimBlocks(),
                (tf, ex) -> LOG.error("Stint: target file {} failed naming the blocks it starts from; its blocks are not claimed: {}", tf.id(), ex.toString()));
        try {
            HeddleApi.inputClaims().claimKinds(new KindClaim(KINDS, InputClaims.STINT_BAND, KIND_BUTTONS, kindBlocks(perFile), Set.of()));
        } catch (final RuntimeException ex) {
            // Heddle throws here only off the server thread or with no server running (it sets no limits on a kind claim);
            // it throws before it changes anything, so the kinds claimed before (after a /reload, the old blocks) stay: logged,
            // never thrown into a server start
            LOG.error("Stint: the kind claim was refused: {}", ex.toString());
        }
    }

    /** Makes the record's claim match it: claimed at its place now, moved if the place changed, stopped if it has none. */
    void sync(final Rec r) {
        final String key = r.identity().asKey();
        final int above = engine.data().target(r.file).map(tf -> tf.watchAbove()).orElse(0);
        final Optional<ClaimPlace> place = place(r, above);
        final Optional<ServerLevel> level = place.isEmpty() ? Optional.empty() : levelOf(r);
        final InputClaim old = claims.get(key);
        if (place.isEmpty() || level.isEmpty()) {
            if (old != null) {
                old.stop();
                claims.remove(key);
            }
            return;
        }
        try {
            if (old != null && old.live() && old.request().level() == level.get()) {
                if (!old.request().place().equals(place.get())) old.move(place.get());
                return;
            }
            if (old != null) old.stop();
            claims.put(key, HeddleApi.inputClaims().claim(new InputClaimRequest(OWNER, level.get(), place.get(), InputClaims.STINT_BAND, PLACE_BUTTONS)));
        } catch (final RuntimeException ex) {
            // a place Heddle refuses (past its limits) leaves the record unclaimed; logged, never thrown into the engine
            claims.remove(key);
            LOG.warn("Stint: could not claim the input at {}: {}", key, ex.toString());
        }
    }

    /** The record ended: its claim stops. */
    void stop(final Rec r) {
        final InputClaim old = claims.remove(r.identity().asKey());
        if (old != null) old.stop();
    }

    /** Every claim stops (the server stops, or a test restart replaces the engine); the kind claim is cleared. */
    public void stopAll() {
        for (final InputClaim c : claims.values()) c.stop();
        claims.clear();
        try {
            HeddleApi.inputClaims().claimKinds(new KindClaim(KINDS, InputClaims.STINT_BAND, KIND_BUTTONS, Set.of(), Set.of()));
        } catch (final RuntimeException ex) {
            LOG.debug("Stint: the kind claim was not cleared: {}", ex.toString());
        }
    }

    /** Whether the record holds a live claim now (the test switch's rows read it). */
    public boolean claimed(final Rec r) {
        final InputClaim c = claims.get(r.identity().asKey());
        return c != null && c.live();
    }

    private Optional<ServerLevel> levelOf(final Rec r) {
        if (r.identity().id() instanceof TargetId.OfEntity e) {
            return HeddleApi.targets().entity(engine.server(), e.uuid()).map(Entity::level)
                    .filter(l -> l instanceof ServerLevel).map(l -> (ServerLevel) l);
        }
        return r.identity().dimension().map(d -> engine.server().getLevel(d));
    }

}
