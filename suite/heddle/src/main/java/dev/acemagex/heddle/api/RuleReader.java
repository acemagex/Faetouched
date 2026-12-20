package dev.acemagex.heddle.api;

import com.google.gson.JsonElement;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import java.util.Set;
import net.minecraft.core.HolderLookup;
import org.jetbrains.annotations.Nullable;

/**
 * The one way to read a rule from JSON, for a mod's own data files. Get one from {@link HeddleApi#rules()} or,
 * inside a reload listener, {@link HeddleApi#rules(HolderLookup.Provider)}.
 *
 * <p>A rule is written {@code { "type": "<namespace>:<name>", ...settings }}; a type with no namespace is Heddle's
 * own. Where a quantity is expected a bare number is a constant, and where an outcome is expected a bare array is
 * a sequence. A type nobody registered reads successfully and answers as a stand-in (no, 0, nothing) until it is
 * registered. Every rule returned binds late: it resolves its type again whenever the registered types change.
 *
 * <p>Implemented by Heddle only: a mod calls it and never implements it (it may gain methods in any release).
 */
public interface RuleReader {

    /**
     * Since 0.6.0: the setting names Heddle owns on every rule, now and in every later version: {@code type},
     * {@code reason}, {@code subject}, and every name starting with {@value #RESERVED_PREFIX}. Heddle takes them off (on a
     * copy) before any type's {@code parse} sees its settings, except {@code type}, which a type still reads. No type
     * reads one as its own; no shape test, write mode or recipe requirement may be named one.
     */
    Set<String> RESERVED = Set.of("type", "reason", "subject");

    /** Since 0.6.0: the start of every setting name Heddle adds later ({@code heddle_<name>}); see {@link #RESERVED}. */
    String RESERVED_PREFIX = "heddle_";

    /** Since 0.6.0: whether a setting name is Heddle's ({@link #RESERVED} or starting with {@link #RESERVED_PREFIX}); false for null. */
    static boolean reserved(@Nullable final String key) {
        return key != null && (RESERVED.contains(key) || key.startsWith(RESERVED_PREFIX));
    }

    DataResult<Condition> condition(JsonElement json);

    DataResult<Quantity> quantity(JsonElement json);

    DataResult<Outcome> outcome(JsonElement json);

    /** The registries settings that name items, blocks or fluids are read against. */
    HolderLookup.Provider registries();

    /** Reads (and writes back, as {@link Condition#source()}) a condition inside a mod's own Codec. */
    Codec<Condition> conditionCodec();

    Codec<Quantity> quantityCodec();

    Codec<Outcome> outcomeCodec();
}
