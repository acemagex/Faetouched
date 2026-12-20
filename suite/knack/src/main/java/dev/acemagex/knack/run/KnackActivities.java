package dev.acemagex.knack.run;

import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.ActivityChange;
import dev.acemagex.heddle.api.ActivityListener;
import dev.acemagex.heddle.api.EndReason;
import dev.acemagex.knack.api.ActivationKind;
import dev.acemagex.knack.api.BehaviourSpec;
import dev.acemagex.knack.api.KnackChange;
import dev.acemagex.knack.api.KnackDefinition;
import dev.acemagex.knack.api.KnackEnd;
import dev.acemagex.knack.api.KnackEndReason;
import dev.acemagex.knack.api.KnackEndedEvent;
import dev.acemagex.knack.api.KnackRuns;
import dev.acemagex.knack.data.Definitions;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.LogicalSide;
import org.slf4j.Logger;

/**
 * The listener of Knack's two activity kinds: maps each change to the behaviour of the knack the key names (in the
 * current set, or for an end during a reload the set before it), turns Heddle's end reason into Knack's, posts
 * {@link KnackEndedEvent}, and notes when a run's speed holds on the server past an end or a pause. At login it ends a
 * run whose knack is gone or no longer runs this way ({@code GONE}) instead of telling its behaviour.
 */
public final class KnackActivities implements ActivityListener {

    private static final Logger LOG = LogUtils.getLogger();

    private final Definitions definitions;
    private final RunningImpl running;
    private final Function<ResourceLocation, Optional<BehaviourSpec>> specs;
    private final Consumer<KnackEndedEvent> post;
    private final AtomicBoolean unexpectedLogged = new AtomicBoolean();

    public KnackActivities(final Definitions definitions, final RunningImpl running, final Function<ResourceLocation, Optional<BehaviourSpec>> specs,
            final Consumer<KnackEndedEvent> post) {
        this.definitions = definitions;
        this.running = running;
        this.specs = specs;
        this.post = post;
    }

    private Optional<KnackDefinition<?>> knack(final String key) {
        final ResourceLocation id = ResourceLocation.tryParse(key);
        if (id == null) return Optional.empty();
        final Optional<KnackDefinition<?>> now = definitions.get(LogicalSide.SERVER).knack(id);
        return now.isPresent() ? now : definitions.previousServer().flatMap(p -> p.knack(id));
    }

    @Override
    public void paused(final ActivityChange c) {
        running.hold(c.player(), c.activity().key(), running.clock(c.player()) + KnackRuns.MARGIN_TICKS);
        knack(c.activity().key()).ifPresent(d -> tell(d, c, Hook.PAUSED));
    }

    @Override
    public void resumed(final ActivityChange c) {
        running.release(c.player(), c.activity().key());
        knack(c.activity().key()).ifPresent(d -> tell(d, c, Hook.RESUMED));
    }

    @Override
    public void restored(final ActivityChange c) {
        final ResourceLocation id = ResourceLocation.tryParse(c.activity().key());
        // at login there is no previous set: only the current one counts
        final Optional<KnackDefinition<?>> d = id == null ? Optional.empty() : definitions.get(LogicalSide.SERVER).knack(id);
        final Optional<BehaviourSpec> spec = d.flatMap(x -> specs.apply(x.behaviourId()));
        final boolean fits = spec.isPresent() && spec.get().activation() != ActivationKind.NONE && Kinds.of(spec.get().running()).equals(c.activity().kind());
        if (!fits) {
            // its file is gone, or its behaviour now runs another way or is never activated: Knack ends it itself
            LOG.info("Knack: ended {}'s run of {} at login: {}", c.player().getGameProfile().getName(), c.activity().key(),
                    d.isEmpty() ? "its knack is not loaded" : "its behaviour no longer runs it this way");
            running.end(c.player(), c.activity(), KnackEndReason.GONE);
            return;
        }
        tell(d.get(), c, Hook.RESTORED);
    }

    @Override
    public void ended(final ActivityChange c) {
        final EndReason heddle = c.reason().orElse(EndReason.OWNER);
        final KnackEndReason reason = EndReasons.of(heddle, running.takeRecorded(c.player(), c.activity().key()), () -> {
            if (!unexpectedLogged.getAndSet(true)) LOG.warn("Knack: a run ended for {}, which Knack's kinds never expect; reported as STOPPED", heddle);
        });
        if (EndReasons.holdsMargin(reason)) running.hold(c.player(), c.activity().key(), running.clock(c.player()) + KnackRuns.MARGIN_TICKS);
        else running.release(c.player(), c.activity().key());
        final ResourceLocation id = ResourceLocation.tryParse(c.activity().key());
        if (reason != KnackEndReason.GONE) knack(c.activity().key()).ifPresent(d -> ended(d, c, reason));
        if (id != null) post.accept(new KnackEndedEvent(c.player(), id, reason));
    }

    private enum Hook { PAUSED, RESUMED, RESTORED }

    private <S> void tell(final KnackDefinition<S> d, final ActivityChange c, final Hook hook) {
        final KnackChange<S> change = new KnackChange<>(c.player(), d, new KnackRunImpl(running, c.player(), c.activity()), c.by());
        try {
            switch (hook) {
                case PAUSED -> d.behaviour().paused(change);
                case RESUMED -> d.behaviour().resumed(change);
                case RESTORED -> d.behaviour().restored(change);
            }
        } catch (final RuntimeException e) {
            LOG.error("Knack: {}'s behaviour {} threw in {}", d.id(), d.behaviourId(), hook, e);
        }
    }

    private <S> void ended(final KnackDefinition<S> d, final ActivityChange c, final KnackEndReason reason) {
        try {
            d.behaviour().ended(new KnackEnd<>(c.player(), d, new KnackRunImpl(running, c.player(), c.activity()), reason));
        } catch (final RuntimeException e) {
            LOG.error("Knack: {}'s behaviour {} threw in ended", d.id(), d.behaviourId(), e);
        }
    }

}
