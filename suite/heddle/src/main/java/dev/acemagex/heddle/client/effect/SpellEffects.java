package dev.acemagex.heddle.client.effect;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.effect.EffectMoment;
import dev.acemagex.heddle.effect.SpellColour;
import dev.acemagex.heddle.effect.SpellFile;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.LongSupplier;
import java.util.function.Supplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;

/**
 * The spell files on this client (0.28.0), and each of their moments made ready for the colours it was played in. A file that
 * can't be played is kept with the reason, so that a spell never shows nothing without a word. Whatever Photon throws ends here.
 * Client thread only. Internal.
 */
public final class SpellEffects {

    private static final Logger LOG = LogUtils.getLogger();
    /** How many moments are kept ready: a spell has six at most, for each pair of gem and wood. */
    private static final int READY = 256;

    private record Key(SpellFile file, EffectMoment moment, boolean line, int gem, int wood) { }

    private final Supplier<Optional<SpellHook>> hook;
    private final BiConsumer<ResourceLocation, String> words;
    private Map<ResourceLocation, SpellFile> files = Map.of();
    private final Map<ResourceLocation, String> unplayable = new HashMap<>();
    private final Set<ResourceLocation> told = new HashSet<>();
    /** What Photon threw last: an editor asks again with every change, and one trace is enough. */
    private String logged = "";
    private final Map<Key, Object> ready = new LinkedHashMap<>(16, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(final Map.Entry<Key, Object> eldest) {
            return size() > READY;
        }
    };

    /**
     * @param hook  empty without Photon
     * @param words told which effect can't be played and why, once until the files are read again
     */
    public SpellEffects(final Supplier<Optional<SpellHook>> hook, final BiConsumer<ResourceLocation, String> words) {
        this.hook = hook;
        this.words = words;
    }

    /** A project as this client's Photon has it, or why it can't be played. */
    public DataResult<SpellFile> read(final CompoundTag project) {
        return asked(photon -> SpellFile.read(photon.effect(project)));
    }

    /** Why a cast of this project would be refused: what its file says, and what Photon says to each of its moments. */
    public Optional<String> refusal(final CompoundTag project) {
        return why(read(project).flatMap(f -> asked(photon -> {
            for (final SpellFile.Part p : f.parts().values()) photon.ready(p.fx(), 0, 0);
            return DataResult.success(f);
        })));
    }

    /** What of a project this client's Photon would leave out. */
    public Optional<String> unread(final CompoundTag project) {
        return why(asked(photon -> {
            photon.known(photon.effect(project));
            return DataResult.success(project);
        }));
    }

    /** Puts a cast's colours in, as {@link SpellHook#ready} does; gives how many there were. */
    public int colour(final Tag tag, final int gem, final int wood) {
        return hook.get().map(photon -> SpellColour.bind(tag, gem, wood, photon::gradient)).orElse(0);
    }

    private static Optional<String> why(final DataResult<?> r) {
        return r.error().map(DataResult.Error::message);
    }

    /** What Photon says of a file, whose throws all end here as words. */
    private <T> DataResult<T> asked(final Function<SpellHook, DataResult<T>> what) {
        final Optional<SpellHook> photon = hook.get();
        if (photon.isEmpty()) return DataResult.error(() -> "Photon, which plays it, isn't there");
        try {
            return what.apply(photon.get());
        } catch (final IllegalStateException e) {   // refused in words, which are told where the file is named
            return DataResult.error(() -> String.valueOf(e.getMessage()));
        } catch (final RuntimeException | LinkageError e) {
            if (!e.toString().equals(logged)) LOG.error("Heddle: Photon could not read a spell file", e);
            logged = e.toString();
            return DataResult.error(() -> "Photon could not read it: " + e.getMessage());
        }
    }

    /**
     * Takes every file as it is now; gives those refused, with why.
     *
     * @param keep whether a refused file that was read before keeps its last good form, as while somebody makes it
     */
    public Map<ResourceLocation, String> files(final Map<ResourceLocation, DataResult<SpellFile>> read, final boolean keep) {
        final Map<ResourceLocation, SpellFile> out = new TreeMap<>();
        final Map<ResourceLocation, String> refused = new TreeMap<>();
        unplayable.clear();
        read.forEach((id, r) -> {
            r.result().ifPresent(f -> out.put(id, f));
            r.error().ifPresent(e -> {
                LOG.error("Heddle: spell file {} not read: {}", id, e.message());
                refused.put(id, e.message());
                if (keep && files.containsKey(id)) out.put(id, files.get(id));
                else unplayable.put(id, e.message());
            });
        });
        files = Map.copyOf(out);
        told.clear();
        // at a resource reload everything: what is ready may hold a shader or a picture as it was before
        ready.keySet().removeIf(k -> !keep || !files.containsValue(k.file()));
        return refused;
    }

    public Map<ResourceLocation, SpellFile> files() {
        return files;
    }

    public boolean has(final ResourceLocation file) {
        return files.containsKey(file) || unplayable.containsKey(file);
    }

    /** The files that can't be played, with why. */
    public Map<ResourceLocation, String> unplayable() {
        return Map.copyOf(unplayable);
    }

    /** Why a file can't be played, if it can't. */
    public Optional<String> why(final ResourceLocation file) {
        return Optional.ofNullable(unplayable.get(file));
    }

    void tell(final ResourceLocation file, final String why) {
        if (told.add(file)) words.accept(file, why);
    }

    /** Begins the moment a run is of, which its file has; false where Photon failed, and why is then kept. */
    boolean play(final MomentRun run, final LongSupplier clock) {
        final EffectMoment moment = run.ask.moment().orElseThrow();
        final SpellFile file = files.get(run.ask.file());
        final SpellFile.Part part = file.parts().get(moment);
        try {
            final SpellHook photon = hook.get().orElseThrow(() -> new IllegalStateException("Photon isn't there"));
            final int gem = run.ask.gem();
            final int wood = run.ask.wood();
            final boolean line = run.now().to().isPresent();
            final Object made = ready.computeIfAbsent(new Key(file, moment, line, gem, wood), k -> photon.ready(line ? part.line() : part.fx(), gem, wood));
            run.spell = photon.start(made, run.level, where(run, clock));
            run.lasts = part.length() > 0 ? part.length() : run.spell.length();
            // a wind-up made for so many ticks is full as the spell is cast, however long that takes
            if (moment == EffectMoment.CHARGE && part.length() > 0 && run.ask.ticks() > 0) run.spell.rate(part.length() / (float) run.toCome());
            return true;
        } catch (final RuntimeException | LinkageError e) {
            fails(run, e);
            return false;
        }
    }

    private static SpellHook.Where where(final MomentRun run, final LongSupplier clock) {
        return new SpellHook.Where() {
            @Override
            public void tick() {
                run.refresh(clock.getAsLong());
            }

            @Override
            public MomentRun.Place at(final float partial) {
                return run.at(partial);
            }

            @Override
            public float scale() {
                return run.ask.scale();
            }
        };
    }

    /** Photon failed at a file that was read: it isn't tried again until the files are read again. */
    private void fails(final MomentRun run, final Throwable e) {
        final ResourceLocation file = run.ask.file();
        final String moment = run.ask.moment().map(EffectMoment::word).orElse("");
        LOG.error("Heddle: Photon failed at the {} of {}", moment, file, e);
        unplayable.put(file, "Photon failed at its " + moment + ": " + (e.getMessage() == null ? e.toString() : e.getMessage()));
        run.spell = null;
        run.lasts = 0;
    }

    /** What Photon says of a run; {@code none} for a run without it, or where it throws. */
    private <T> T asked(final MomentRun run, final Function<SpellHook.Played, T> what, final T none) {
        if (run.spell == null) return none;
        try {
            return what.apply(run.spell);
        } catch (final RuntimeException | LinkageError e) {
            fails(run, e);
            tell(run.ask.file(), unplayable.get(run.ask.file()));
            return none;
        }
    }

    /** Once a client tick: a moment that is held begins again when the game has thrown its particles away. Gives why, where it can't. */
    Optional<String> tick(final MomentRun run, final LongSupplier clock) {
        if (run.spell == null || run.ask.ticks() == 0 || run.over()) return Optional.empty();
        if (!asked(run, SpellHook.Played::lost, false)) return run.spell == null ? why(run.ask.file()) : Optional.empty();
        final SpellFile now = files.get(run.ask.file());
        return now == null || !now.parts().containsKey(run.ask.moment().orElseThrow()) || play(run, clock) ? Optional.empty() : why(run.ask.file());
    }

    boolean alive(final MomentRun run) {
        return asked(run, SpellHook.Played::alive, false);
    }

    int sprites(final MomentRun run) {
        return asked(run, SpellHook.Played::sprites, 0);
    }

    /** Takes away what is still in the air: Photon keeps what a file has frozen, or slowed to nearly nothing, for as long as the world. */
    void end(final MomentRun run) {
        asked(run, p -> {
            p.end();
            return true;
        }, false);
        run.spell = null;
    }

    void finish(final MomentRun run) {
        asked(run, p -> {
            p.finish();
            return true;
        }, false);
    }
}
