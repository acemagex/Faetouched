package dev.acemagex.stint.data;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.api.Condition;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.heddle.api.RuleReader;
import dev.acemagex.heddle.api.Verdict;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;

/**
 * What a step's {@code "needs"} asks of the stack in the hand (0.24.0): of the condition, or of each one an {@code all} joins,
 * those that read that stack and nothing else. Only they can be asked again at every act, since a chance would be drawn anew
 * and an input is spent by then, and asked on a client, which is sent them as the text of their rules and answers as the
 * server does.
 */
public record HandRule(List<Condition> parts) {

    public static final HandRule NONE = new HandRule(List.of());
    /** Where a carving's shown data, and a workpiece's own, hold the rules: a list of texts. */
    public static final String KEY = "stint_tool";
    /** In what a client is sent of an open step that has not begun, whose shown data this alone is. */
    public static final String WAITS = "stint_waits";

    public HandRule {
        parts = List.copyOf(parts);
    }

    /** From a {@code "needs"} that has been read already, so its parts read too; one that does not is left out. */
    static HandRule of(final JsonElement needs, final RuleReader rules) {
        final List<Condition> parts = new ArrayList<>();
        split(needs, e -> rules.condition(e).result().ifPresent(parts::add));
        return new HandRule(parts);
    }

    private static void split(final JsonElement needs, final Consumer<JsonElement> out) {
        if (!(needs instanceof JsonObject o) || o.has("subject") || !joins(Readers.string(o.get("type"))) || !(o.get("conditions") instanceof JsonArray all)) {
            out.accept(needs);
            return;
        }
        for (final JsonElement e : all) {
            // the reason given for them together is the one a player reads of each
            if (o.has("reason") && e instanceof JsonObject one) {
                final JsonObject told = one.deepCopy();
                told.add("reason", o.get("reason"));
                split(told, out);
            } else {
                split(e, out);
            }
        }
    }

    private static boolean joins(final String type) {
        return "heddle:all".equals(type) || "all".equals(type);
    }

    /** Why the context's stack will not do, in the rule's own words; empty when it does, or when nothing is asked of it. */
    public Optional<Component> lacks(final RuleContext ctx) {
        for (final Condition c : parts) {
            if (!c.readsStackAlone()) continue;
            final Verdict v = c.test(ctx);
            if (!v.passed()) return Optional.of(v.reason().orElse(Component.translatable("stint.step.needs")));
        }
        return Optional.empty();
    }

    /** What a client is sent: each rule as text. */
    public List<String> sent() {
        return parts.stream().filter(Condition::readsStackAlone).map(c -> c.source().toString()).toList();
    }

    /** On a client: the rules it was sent. One it cannot read asks nothing of the hand there, and the server still does. */
    public static HandRule read(final List<String> sent, final RuleReader rules) {
        final List<Condition> parts = new ArrayList<>();
        for (final String s : sent) {
            DataResult<Condition> c;
            try {
                c = rules.condition(JsonParser.parseString(s));
            } catch (final JsonParseException ex) {
                c = DataResult.error(ex::getMessage);
            }
            c.result().ifPresent(parts::add);
        }
        return new HandRule(parts);
    }

    /** What several files ask alike; nothing when they differ, since which of them it will be is not known. */
    public static List<String> agreed(final List<List<String>> sent) {
        final List<List<String>> each = sent.stream().distinct().toList();
        return each.size() == 1 ? each.getFirst() : List.of();
    }

    /** Whether a client that was sent this of an open step knows it as begun. */
    public static boolean begun(final Optional<CompoundTag> shown) {
        return shown.isPresent() && !shown.get().getBoolean(WAITS);
    }

    public static void put(final CompoundTag t, final List<String> sent) {
        if (sent.isEmpty()) return;
        final ListTag l = new ListTag();
        for (final String s : sent) l.add(StringTag.valueOf(s));
        t.put(KEY, l);
    }

    public static List<String> get(final CompoundTag t) {
        return t.getList(KEY, Tag.TAG_STRING).stream().map(Tag::getAsString).toList();
    }
}
