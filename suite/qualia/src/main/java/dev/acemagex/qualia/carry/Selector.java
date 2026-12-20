package dev.acemagex.qualia.carry;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.DataResult;
import dev.acemagex.qualia.api.Carrier;
import java.util.Objects;
import net.minecraft.resources.ResourceLocation;

/**
 * Names inputs or outputs of a carry rule by what they are: an item or a fluid, by ID, by tag, or any. Written
 * {@code {"item": "minecraft:raw_iron"}}, {@code {"item": "#c:raw_materials/iron"}}, {@code {"fluid": "*"}}; a bare
 * string is short for {@code {"item": ...}}.
 *
 * @param kind items or fluids
 * @param match how it matches
 * @param id the ID or the tag's ID; null for {@link Match#ANY}
 */
public record Selector(Carrier kind, Match match, ResourceLocation id, String slot) {

    /** How a selector matches a stack of its kind; {@code SLOT} matches a caller's named output slot, of either kind (0.4.0). */
    public enum Match { ANY, ID, TAG, SLOT }

    public Selector {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(match, "match");
        if (kind != Carrier.ITEM && kind != Carrier.FLUID) throw new IllegalArgumentException("a selector names items or fluids");
        if (match == Match.SLOT) {
            if (id != null || slot == null) throw new IllegalArgumentException("a slot selector has a slot name and no ID");
        } else {
            if (slot != null) throw new IllegalArgumentException("only a slot selector has a slot name");
            if ((match == Match.ANY) != (id == null)) throw new IllegalArgumentException("an ID or tag selector has an ID, an any selector none");
        }
    }

    public Selector(final Carrier kind, final Match match, final ResourceLocation id) {
        this(kind, match, id, null);
    }

    /** A caller's named output slot ({@code {"slot": "product"}}), of whichever kind the slot holds. */
    public static Selector slot(final String name) {
        return new Selector(Carrier.ITEM, Match.SLOT, null, name);
    }

    /** Reads a selector as a carry file writes it. */
    public static DataResult<Selector> read(final JsonElement json) {
        if (json != null && json.isJsonPrimitive() && json.getAsJsonPrimitive().isString()) return parse(Carrier.ITEM, json.getAsString());
        if (json == null || !json.isJsonObject()) return DataResult.error(() -> "a selector is {\"item\": ...}, {\"fluid\": ...}, {\"slot\": ...} or an item's ID, not " + json);
        final JsonObject o = json.getAsJsonObject();
        if (o.size() == 1 && o.has("slot")) {
            final JsonElement s = o.get("slot");
            if (!s.isJsonPrimitive() || !s.getAsJsonPrimitive().isString() || !dev.acemagex.heddle.api.Subject.isValidName(s.getAsString())) {
                return DataResult.error(() -> "a slot selector names a slot: 1 to 64 of a-z, 0-9 and _, not " + s);
            }
            return DataResult.success(slot(s.getAsString()));
        }
        if (o.size() != 1 || !(o.has("item") || o.has("fluid"))) return DataResult.error(() -> "a selector has one key, \"item\", \"fluid\" or \"slot\", not " + o);
        final Carrier kind = o.has("item") ? Carrier.ITEM : Carrier.FLUID;
        final JsonElement v = o.get(kind.id());
        if (!v.isJsonPrimitive() || !v.getAsJsonPrimitive().isString()) return DataResult.error(() -> "a selector's " + kind.id() + " is an ID, a #tag or *, not " + v);
        return parse(kind, v.getAsString());
    }

    private static DataResult<Selector> parse(final Carrier kind, final String text) {
        if (text.equals("*")) return DataResult.success(new Selector(kind, Match.ANY, null));
        final boolean tag = text.startsWith("#");
        final String idText = tag ? text.substring(1) : text;
        final ResourceLocation id = idText.contains(":") ? ResourceLocation.tryParse(idText) : null;
        if (id == null) return DataResult.error(() -> "\"" + text + "\" is not an ID (namespace:path), a #tag or *");
        return DataResult.success(new Selector(kind, tag ? Match.TAG : Match.ID, id));
    }

    @Override
    public String toString() {
        if (match == Match.SLOT) return "slot " + slot;
        return kind.id() + " " + switch (match) {
            case ANY -> "*";
            case ID -> id.toString();
            case TAG -> "#" + id;
            case SLOT -> slot;
        };
    }
}
