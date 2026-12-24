package dev.acemagex.cantrip.staff;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.mojang.serialization.DataResult;
import dev.acemagex.cantrip.engine.Loadout;
import dev.acemagex.heddle.api.Quantity;
import dev.acemagex.heddle.api.RuleReader;
import dev.acemagex.heddle.api.Subject;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import net.minecraft.resources.ResourceLocation;

/**
 * What the five outcomes of {@link Making} are written with, read and checked: no stack is touched here, so plain tests hold it.
 *
 * @param part  what is put on or learned: a frame, a glyph, an enchantment, or a spell
 * @param wood  a staff's wood by name, or none
 * @param log   the subject whose log says the wood, in place of {@code wood}
 * @param face  the face a glyph goes on, 1 to 4 for its reader; with none, the first that has no glyph
 * @param from  the subject the worked stack is taken from; with none, the stacks about to be given are worked on as they are
 * @param known whether the acting player must know the cut
 */
record MakeSettings(ResourceLocation part, Optional<ResourceLocation> wood, Optional<String> log, Optional<Quantity> face, Optional<String> from, boolean known) {

    /** Each outcome: its name, the key that names its part, and what else it reads. */
    enum Op {
        MAKE_STAFF("make_staff", "frame", List.of("wood", "log")),
        CARVE_GLYPH("carve_glyph", "glyph", List.of("face", "from")),
        ENCHANT_STAFF("enchant_staff", "enchantment", List.of("from")),
        CUT_GEM("cut_gem", "spell", List.of("from", "known")),
        LEARN_SPELL("learn_spell", "spell", List.of());

        final String path;
        final String part;
        final List<String> more;

        Op(final String path, final String part, final List<String> more) {
            this.path = path;
            this.part = part;
            this.more = more;
        }
    }

    static DataResult<MakeSettings> read(final Op op, final JsonObject s, final RuleReader rules) {
        for (final String key : s.keySet()) {
            if (!key.equals("type") && !key.equals(op.part) && !op.more.contains(key)) return error(op, "reads " + op.part + (op.more.isEmpty() ? "" : " and " + String.join(", ", op.more)) + ", not \"" + key + "\"");
        }
        final Optional<ResourceLocation> part = id(s.get(op.part));
        if (part.isEmpty()) return error(op, "\"" + op.part + "\" is required, an ID");
        final Optional<ResourceLocation> wood = id(s.get("wood"));
        if (s.has("wood") && wood.isEmpty()) return error(op, "\"wood\" is a wood's ID");
        if (s.has("wood") && s.has("log")) return error(op, "\"wood\" names the wood and \"log\" says where to read it from: one of them");
        for (final String key : List.of("log", "from")) {
            if (s.has(key) && text(s.get(key)).filter(Subject::isValidName).isEmpty()) return error(op, "\"" + key + "\" is a subject's name (a to z, 0 to 9 and _)");
        }
        Optional<Quantity> face = Optional.empty();
        if (s.has("face")) {
            final JsonElement f = s.get("face");
            if (f instanceof JsonPrimitive p && (!p.isNumber() || slot(p.getAsDouble()).isEmpty())) return error(op, "\"face\" is 1 to " + Loadout.FACES + ", or a quantity that comes to one");
            final DataResult<Quantity> q = rules.quantity(f);
            if (q.error().isPresent()) return error(op, "\"face\": " + q.error().get().message());
            face = Optional.of(q.getOrThrow());
        }
        final JsonElement known = s.get("known");
        if (known != null && !(known instanceof JsonPrimitive p && p.isBoolean())) return error(op, "\"known\" is true or false");
        return DataResult.success(new MakeSettings(part.get(), wood, text(s.get("log")), face, text(s.get("from")), known == null || known.getAsBoolean()));
    }

    /** The place of a face its reader counts from 1; nothing for a number that is no face. */
    static OptionalInt slot(final double face) {
        final long n = Double.isFinite(face) ? Math.round(face) : 0;
        return n >= 1 && n <= Loadout.FACES && Math.abs(face - n) < 1e-6 ? OptionalInt.of((int) n - 1) : OptionalInt.empty();
    }

    /** The first face with no glyph. */
    static OptionalInt free(final List<Optional<ResourceLocation>> glyphs) {
        for (int i = 0; i < glyphs.size(); i++) if (glyphs.get(i).isEmpty()) return OptionalInt.of(i);
        return OptionalInt.empty();
    }

    private static Optional<String> text(final JsonElement e) {
        return e instanceof JsonPrimitive p && p.isString() ? Optional.of(p.getAsString()) : Optional.empty();
    }

    private static Optional<ResourceLocation> id(final JsonElement e) {
        return text(e).filter(x -> x.indexOf(':') > 0).map(ResourceLocation::tryParse);
    }

    private static <T> DataResult<T> error(final Op op, final String why) {
        return DataResult.error(() -> "cantrip:" + op.path + ": " + why);
    }
}
