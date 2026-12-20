package dev.acemagex.qualia.effect;

import com.mojang.serialization.Codec;
import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.resources.ResourceLocation;

/**
 * {@code qualia:effects}, on an entity: for each mob effect Qualia applied, the amplifier it applied, so the reconciler
 * can tell its own infinite instance from a potion's or a command's. Internal: written only by the reconciler, never a
 * quale value. Saved with the entity (never when empty), not synced, not copied on death.
 *
 * <p>Saved as {@code {format: 1, applied: {"minecraft:regeneration": 0}}} since 0.8.2 (B-114); the bare map 0.5.0 to
 * 0.8.1 saved is still read, and rewritten in the new form at the next save. A newer format is refused, and the game
 * then skips the attachment with a log line; the next reconcile rebuilds it.
 */
public record AppliedEffects(Map<ResourceLocation, Integer> applied) {

    /** The saved form's format: read and written. */
    public static final int FORMAT = 1;
    public static final AppliedEffects EMPTY = new AppliedEffects(Map.of());
    private static final Codec<Map<ResourceLocation, Integer>> MAP = Codec.unboundedMap(ResourceLocation.CODEC, Codec.INT);
    private static final Codec<AppliedEffects> CURRENT = RecordCodecBuilder.<Saved>create(i -> i.group(
                    Codec.INT.fieldOf("format").forGetter(Saved::format),
                    MAP.fieldOf("applied").forGetter(Saved::applied))
            .apply(i, Saved::new))
            .comapFlatMap(s -> s.format() == FORMAT ? DataResult.success(new AppliedEffects(s.applied()))
                    : DataResult.error(() -> "qualia:effects format " + s.format() + " is not one this Qualia reads (format " + FORMAT + ")"),
                    a -> new Saved(FORMAT, a.applied()));
    private static final Codec<AppliedEffects> BARE = MAP.xmap(AppliedEffects::new, AppliedEffects::applied);
    /** Written in the current form; read in the current form when it has {@code format}, else as the bare map. */
    public static final Codec<AppliedEffects> CODEC = new Codec<>() {
        @Override
        public <T> DataResult<Pair<AppliedEffects, T>> decode(final DynamicOps<T> ops, final T input) {
            final boolean current = ops.getMap(input).result().map(m -> m.get("format") != null).orElse(false);
            return current ? CURRENT.decode(ops, input) : BARE.decode(ops, input);
        }

        @Override
        public <T> DataResult<T> encode(final AppliedEffects input, final DynamicOps<T> ops, final T prefix) {
            return CURRENT.encode(input, ops, prefix);
        }
    };

    public AppliedEffects {
        applied = Map.copyOf(new TreeMap<>(applied));
    }

    public boolean isEmpty() {
        return applied.isEmpty();
    }

    private record Saved(int format, Map<ResourceLocation, Integer> applied) {
    }
}
