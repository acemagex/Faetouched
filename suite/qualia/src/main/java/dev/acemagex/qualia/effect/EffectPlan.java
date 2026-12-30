package dev.acemagex.qualia.effect;

import dev.acemagex.heddle.api.Quantity;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.function.DoubleSupplier;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

/**
 * The reconciler's decisions as pure functions, with no game: which modifier ids an entry gets, whether it applies,
 * its amount, wanted modifiers against present ones, the health share, and what to do with each mob effect. The plain
 * Java tests ({@code EffectPlanTest}) run every rule here; {@link Effects} only carries the results out.
 */
public final class EffectPlan {

    /** The namespace and the path prefix of every modifier id Qualia makes: {@code qualia:effect/...}. */
    public static final String NAMESPACE = "qualia";
    public static final String PREFIX = "effect/";
    /** The carrier part of an entity modifier's id. */
    public static final String ENTITY = "entity";
    /** {@code MobEffectInstance.INFINITE_DURATION}, here so the plain tests need no game class. */
    public static final int INFINITE = -1;

    private EffectPlan() {
    }

    // ---- ids

    /** {@code qualia:effect/<file namespace>/<file path>/<entry index>/<carrier>}, the carrier {@code entity} or a slot's name. */
    public static ResourceLocation modifierId(final ResourceLocation file, final int index, final String carrier) {
        return ResourceLocation.fromNamespaceAndPath(NAMESPACE, PREFIX + file.getNamespace() + "/" + file.getPath() + "/" + index + "/" + carrier);
    }

    /** Whether a modifier id is one Qualia made, from any file, loaded or not. */
    public static boolean isOurs(final ResourceLocation id) {
        return id.getNamespace().equals(NAMESPACE) && id.getPath().startsWith(PREFIX);
    }

    /** Whether a modifier id is one of Qualia's entity modifiers (not an item's, which end in a slot's name). */
    public static boolean isEntityModifier(final ResourceLocation id) {
        return isOurs(id) && id.getPath().endsWith("/" + ENTITY);
    }

    // ---- entries

    /**
     * Whether an entry applies: its {@code when} on the stored value, or with none, {@code byDefault} (true for an
     * attribute entry; for an effect or particle entry, whether the carrier stores a value).
     */
    public static boolean applies(final Optional<EffectFile.When> when, final boolean byDefault, final int stored) {
        return when.map(w -> w.test(stored)).orElse(byDefault);
    }

    /** An attribute entry's amount: its formula's answer, the reading through its curve, or the reading itself. */
    public static double amount(final EffectFile.AttributeEntry entry, final double reading, final DoubleSupplier number) {
        if (entry.number().isPresent()) return number.getAsDouble();
        return entry.through().map(t -> t.map(reading)).orElse(reading);
    }

    /** An effect's amplifier, rounded down and held at 0 to 255. */
    public static int amplifier(final EffectFile.Amplifier amplifier, final double reading, final DoubleSupplier number) {
        final double d;
        if (amplifier.number().isPresent()) d = number.getAsDouble();
        else if (amplifier.through().isPresent()) d = amplifier.through().get().map(reading);
        else return amplifier.fixed();
        if (!Double.isFinite(d)) return 0;
        return (int) Math.max(0, Math.min(EffectReader.MAX_AMPLIFIER, Math.floor(d)));
    }

    /**
     * Whether an item names a modifier for an entry that applies: a formula's entry always, even at 0, so the stack and
     * not the time decides which modifiers it names (the game takes an old stack's modifiers off by asking it again); a
     * curve's or a reading's only when the amount is not 0, since it reads only the stack.
     */
    public static boolean itemNames(final EffectFile.AttributeEntry entry, final double amount) {
        return entry.number().isPresent() || amount != 0.0;
    }

    /**
     * Whether an entry's formula is computed on this side: on a client only once the synced files were read with a level
     * (0.6.0; before, a client read every formula as {@link EffectReader#NOT_ON_CLIENT}).
     */
    public static boolean computed(final Optional<Quantity> number) {
        return number.isEmpty() || number.get() != EffectReader.NOT_ON_CLIENT;
    }

    /**
     * What an item attribute entry produces for one side (B-114, H8): whether a modifier is added, its amount (when
     * added), and whether the file should be logged now as server-only (true only on a client, when the entry's formula
     * cannot answer there and the file was not yet in the logged set).
     */
    public record ItemModifier(boolean add, double amount, boolean logServerOnly) {
        public static final ItemModifier SKIP = new ItemModifier(false, 0.0, false);
    }

    /**
     * Decides one item attribute entry's modifier for {@link Effects#onItemModifiers} without needing a stack or event
     * (B-114, H8):
     * <ul>
     * <li>skips without logging when {@code when} does not hold or the formula is {@link EffectReader#NOT_ON_CLIENT};</li>
     * <li>on a client, when the entry's {@code number} answers {@code false} for {@link Quantity#answersOnClient()},
     * adds no modifier, does not call {@code evaluate}, and records {@code file} in {@code serverOnlyLogged} (returning
     * {@code logServerOnly = true} once per file);</li>
     * <li>otherwise evaluates the amount (skipping when {@code evaluate} returns empty) and adds the modifier when
     * {@link #itemNames} holds.</li>
     * </ul>
     */
    public static ItemModifier itemModifier(final ResourceLocation file, final EffectFile.AttributeEntry entry, final int stored, final double reading,
            final boolean clientSide, final Set<ResourceLocation> serverOnlyLogged, final Function<Quantity, OptionalDouble> evaluate) {
        if (!applies(entry.when(), true, stored)) return ItemModifier.SKIP;
        if (!computed(entry.number())) return ItemModifier.SKIP;
        final double amount;
        if (entry.number().isPresent()) {
            final Quantity q = entry.number().get();
            if (clientSide && !q.answersOnClient()) {
                return new ItemModifier(false, 0.0, serverOnlyLogged.add(file));
            }
            final OptionalDouble value = evaluate.apply(q);
            if (value.isEmpty()) return ItemModifier.SKIP;
            amount = value.getAsDouble();
        } else {
            amount = amount(entry, reading, () -> 0.0);
        }
        if (!itemNames(entry, amount)) return ItemModifier.SKIP;
        return new ItemModifier(true, amount, false);
    }

    /**
     * Plain-text summary of whether an item effect file's {@code number} formula(s) answer on a client, for
     * {@code /qualia effect list} and {@code /qualia effect check} (B-114, H8). Empty for entity files and for item
     * files with no {@code number} entry.
     */
    public static String clientFormulaSummary(final EffectFile file) {
        if (!file.onItems()) return "";
        int total = 0;
        int client = 0;
        final List<Integer> serverOnly = new ArrayList<>();
        for (final EffectFile.AttributeEntry a : file.attributes()) {
            if (a.number().isEmpty()) continue;
            total++;
            if (a.number().get().answersOnClient()) client++;
            else serverOnly.add(a.index());
        }
        if (total == 0) return "";
        if (total == 1) {
            return client == 1 ? "formula answers on client" : "formula is server-only (no tooltip bonus)";
        }
        if (client == total) return "all " + total + " formulas answer on client";
        if (client == 0) return "all " + total + " formulas are server-only (no tooltip bonus)";
        return client + " of " + total + " formulas answer on client (server-only entries: " + serverOnly + ")";
    }

    /**
     * The modifiers a client leaves out of a stack's tooltip (0.6.0, suite/qualia/docs/effects-attributes.md): each of Qualia's own
     * whose amount is exactly 0, so NeoForge's merged base line does not turn gold for a bonus of nothing. Today only a
     * {@code number} entry names one (see {@link #itemNames}); the rule covers every Qualia modifier so a later change to
     * that cannot bring the gold line back. Another mod's modifier at 0 is kept.
     */
    public static List<ResourceLocation> tooltipSkips(final Iterable<AttributeModifier> modifiers) {
        final List<ResourceLocation> out = new ArrayList<>();
        for (final AttributeModifier m : modifiers) if (isOurs(m.id()) && m.amount() == 0.0 && !out.contains(m.id())) out.add(m.id());
        return out;
    }

    /**
     * The concrete slots an item file's group gives a stack, one modifier each: every slot the group holds, except that
     * under {@code armor} and {@code any} an item worn in one slot only gets that slot.
     *
     * @param equipable the slot an equipable item is worn in, or null
     */
    public static List<EquipmentSlot> slots(final EquipmentSlotGroup group, @Nullable final EquipmentSlot equipable) {
        final List<EquipmentSlot> out = new ArrayList<>();
        final boolean narrow = equipable != null && (group == EquipmentSlotGroup.ARMOR || group == EquipmentSlotGroup.ANY);
        for (final EquipmentSlot s : EquipmentSlot.values()) {
            if (!group.test(s)) continue;
            if (narrow && s != equipable) continue;
            out.add(s);
        }
        return out;
    }

    /** Whether a change of {@code changed} reconciles an entity these files apply to: one drives that quale, or reads any by formula. */
    public static boolean changeReconciles(final List<EffectFile> applying, final ResourceLocation changed) {
        for (final EffectFile f : applying) if (f.quale().equals(changed) || f.hasNumber()) return true;
        return false;
    }

    // ---- attribute modifiers

    /** A modifier's amount and operation. */
    public record Want(double amount, AttributeModifier.Operation operation) {
    }

    /** A modifier to add or update. */
    public record Put<A>(A attribute, ResourceLocation id, Want want) {
    }

    /** A modifier to take off. */
    public record Remove<A>(A attribute, ResourceLocation id) {
    }

    /** What a reconcile does to the attributes. */
    public record ModifierPlan<A>(List<Remove<A>> removes, List<Put<A>> puts) {
        public boolean touches(final A attribute) {
            for (final Remove<A> r : removes) if (r.attribute().equals(attribute)) return true;
            for (final Put<A> p : puts) if (p.attribute().equals(attribute)) return true;
            return false;
        }

        public int size() {
            return removes.size() + puts.size();
        }
    }

    /**
     * Wanted modifiers against present ones, both keyed by attribute and then by id: each present one no longer wanted
     * is removed, each wanted one missing or different is put. {@code present} holds only Qualia's own ids, so another
     * mod's modifier is never touched.
     */
    public static <A> ModifierPlan<A> modifiers(final Map<A, Map<ResourceLocation, Want>> wanted, final Map<A, Map<ResourceLocation, Want>> present) {
        final List<Remove<A>> removes = new ArrayList<>();
        final List<Put<A>> puts = new ArrayList<>();
        present.forEach((attr, mods) -> mods.forEach((id, want) -> {
            final Map<ResourceLocation, Want> w = wanted.get(attr);
            if (w == null || !w.containsKey(id)) removes.add(new Remove<>(attr, id));
        }));
        wanted.forEach((attr, mods) -> mods.forEach((id, want) -> {
            final Map<ResourceLocation, Want> p = present.get(attr);
            final Want now = p == null ? null : p.get(id);
            if (!want.equals(now)) puts.add(new Put<>(attr, id, want));
        }));
        return new ModifierPlan<>(removes, puts);
    }

    // ---- health

    /**
     * The health after a change of Qualia's maximum-health modifiers, or NaN to leave it: a pending value kept across a
     * load is put back (up to the new maximum); otherwise the share of health before the change is kept.
     */
    public static float health(final float health, final float oldMax, final float newMax, @Nullable final Float pending) {
        if (pending != null) return Math.min(pending, newMax);
        if (oldMax <= 0f || newMax == oldMax) return Float.NaN;
        return health / oldMax * newMax;
    }

    // ---- mob effects

    /** One instance of an effect as the entity holds it: the one on top first, then each hidden under it. */
    public record Present(int amplifier, int duration) {
        public boolean isQualias(final int recorded) {
            return duration == INFINITE && amplifier == recorded;
        }
    }

    /**
     * The chain of an effect instance as its saved form gives it ({@code MobEffectInstance.save()}): the top, then each
     * {@code hidden_effect} under it. A missing amplifier is 0 (the codec leaves its default out); the duration is written.
     * The amplifier is saved as an unsigned byte ({@code ExtraCodecs.UNSIGNED_BYTE}) in a signed {@code ByteTag}, so it is
     * read back unsigned: 200 is stored as -56.
     */
    public static List<Present> chain(@Nullable final Tag saved) {
        final List<Present> out = new ArrayList<>();
        Tag at = saved;
        while (at instanceof CompoundTag c) {
            out.add(new Present(c.getInt("amplifier") & 0xFF, c.getInt("duration")));
            at = c.contains("hidden_effect", Tag.TAG_COMPOUND) ? c.get("hidden_effect") : null;
        }
        return out;
    }

    /**
     * What to do with one effect.
     *
     * @param removeTop take the instance on top off (it is Qualia's)
     * @param apply apply the wanted effect
     * @param record the amplifier Qualia's record holds afterwards, or null for none (when {@code apply}, the caller
     *        keeps it only if the effect took)
     */
    public record EffectStep(boolean removeTop, boolean apply, @Nullable Integer record) {
        public boolean changes() {
            return removeTop || apply;
        }
    }

    /**
     * One effect's step, from the amplifier the files want (null for none), the one Qualia's record holds (null for
     * none) and the chain the entity holds. Qualia's instance is infinite at the recorded amplifier. On top, it is
     * taken off when no longer wanted as it is; hidden under a potion, the record is kept and nothing is done until it
     * resurfaces; found nowhere (a command, milk or another mod removed it), the record is dropped and the effect is
     * applied again if wanted.
     */
    public static EffectStep effectStep(@Nullable final Integer wanted, @Nullable final Integer recorded, final List<Present> chain) {
        if (recorded != null) {
            final boolean onTop = !chain.isEmpty() && chain.get(0).isQualias(recorded);
            if (onTop) {
                if (Objects.equals(wanted, recorded)) return new EffectStep(false, false, recorded);
                return new EffectStep(true, wanted != null, wanted);
            }
            for (int i = 1; i < chain.size(); i++) {
                if (chain.get(i).isQualias(recorded)) return new EffectStep(false, false, recorded);
            }
        }
        return new EffectStep(false, wanted != null, wanted);
    }

    /**
     * In how many ticks Qualia's instance, hidden under a timed instance and no longer wanted as it is, comes back on
     * top and needs the reconcile again; -1 when none is needed (B-114). The game posts no event when a timed instance
     * runs out and the one it hid takes its place ({@code MobEffectInstance.tick}), so the caller looks again then.
     * The top's duration is when it ends; another hidden timed layer, if any, is handled by looking again then.
     */
    public static int resurfacesIn(@Nullable final Integer wanted, @Nullable final Integer recorded, final List<Present> chain) {
        if (recorded == null || Objects.equals(wanted, recorded) || chain.isEmpty() || chain.get(0).isQualias(recorded)) return -1;
        for (int i = 1; i < chain.size(); i++) {
            if (chain.get(i).isQualias(recorded)) {
                final int top = chain.get(0).duration();
                return top == INFINITE ? -1 : Math.max(0, top);
            }
        }
        return -1;
    }

    /**
     * Whether a joining entity needs the reconcile (B-114): an effect file covers its type, an attribute some file named
     * since start may hold a stale modifier, or it holds Qualia's effect record or kept health. Otherwise every chunk
     * load and spawn would pay a full reconcile in a pack with no effect files.
     */
    public static boolean joinReconciles(final boolean filesForType, final boolean attributesSeen, final boolean holdsRecord, final boolean holdsHealth) {
        return filesForType || attributesSeen || holdsRecord || holdsHealth;
    }

    /** The wanted effects of several entries: by effect, the highest amplifier wins, with its entry's flags. */
    public static final class EffectWants {
        private final Map<ResourceLocation, EffectFile.EffectEntry> entries = new LinkedHashMap<>();
        private final Map<ResourceLocation, Integer> amplifiers = new LinkedHashMap<>();

        public void want(final EffectFile.EffectEntry entry, final int amplifier) {
            final Integer had = amplifiers.get(entry.effect());
            if (had != null && had >= amplifier) return;
            amplifiers.put(entry.effect(), amplifier);
            entries.put(entry.effect(), entry);
        }

        public Map<ResourceLocation, Integer> amplifiers() {
            return amplifiers;
        }

        public EffectFile.EffectEntry entry(final ResourceLocation effect) {
            return entries.get(effect);
        }
    }
}
