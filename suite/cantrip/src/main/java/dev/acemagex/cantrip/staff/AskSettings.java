package dev.acemagex.cantrip.staff;

import com.google.gson.JsonObject;
import com.mojang.serialization.DataResult;
import dev.acemagex.cantrip.staff.MakeSettings.Op;
import dev.acemagex.heddle.api.Quantity;
import dev.acemagex.heddle.api.RuleReader;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;

/**
 * What the two conditions of {@link Asking} are written with, read and checked: no stack is touched here, so plain tests hold it.
 *
 * @param work the work a staff is asked about; with none, the acting player is asked whether they know a cut
 * @param part the frame, glyph, enchantment or spell
 * @param face the face a glyph would go on, 1 to 4 for its reader; with none, the first that has no glyph
 */
record AskSettings(Optional<Op> work, ResourceLocation part, Optional<Quantity> face) {

    static final String TAKES = "staff_takes";
    static final String KNOWS = "knows_spell";
    private static final List<Op> WORKS = List.of(Op.MAKE_STAFF, Op.CARVE_GLYPH, Op.ENCHANT_STAFF);

    /** The one part it names says which work is meant. */
    static DataResult<AskSettings> takes(final JsonObject s, final RuleReader rules) {
        final List<Op> named = WORKS.stream().filter(op -> s.has(op.part)).toList();
        if (named.size() != 1) return DataResult.error(() -> "cantrip:" + TAKES + ": names one of \"frame\", \"glyph\" and \"enchantment\"");
        final Op op = named.getFirst();
        return read(TAKES, op, op == Op.CARVE_GLYPH ? Set.of("type", op.part, "face") : Set.of("type", op.part), s, rules)
                .map(m -> new AskSettings(Optional.of(op), m.part(), m.face()));
    }

    static DataResult<AskSettings> knows(final JsonObject s, final RuleReader rules) {
        return read(KNOWS, Op.LEARN_SPELL, Set.of("type", Op.LEARN_SPELL.part), s, rules).map(m -> new AskSettings(Optional.empty(), m.part(), Optional.empty()));
    }

    /** Read as the work itself would be, less the keys that only doing it has. */
    private static DataResult<MakeSettings> read(final String type, final Op op, final Set<String> keys, final JsonObject s, final RuleReader rules) {
        for (final String key : s.keySet()) {
            if (!keys.contains(key)) return DataResult.error(() -> "cantrip:" + type + ": \"" + key + "\" is none of its settings with \"" + op.part + "\"");
        }
        return MakeSettings.read(op, s, rules).mapError(why -> why.replace("cantrip:" + op.path + ":", "cantrip:" + type + ":"));
    }
}
