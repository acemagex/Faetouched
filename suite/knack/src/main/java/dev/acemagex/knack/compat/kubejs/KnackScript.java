package dev.acemagex.knack.compat.kubejs;

import dev.acemagex.knack.api.KnackContext;
import dev.acemagex.knack.api.KnackDefinition;
import dev.acemagex.knack.api.KnackOnStack;
import dev.acemagex.knack.api.KnackRun;
import dev.acemagex.knack.api.SlotSpec;
import dev.acemagex.knack.api.StoredKnack;
import dev.acemagex.knack.api.ToolType;
import dev.acemagex.knack.data.Definitions;
import dev.acemagex.knack.resolve.KnacksImpl;
import dev.acemagex.knack.rule.KnackRules;
import dev.acemagex.knack.run.RunningImpl;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.LogicalSide;

/**
 * The read-only {@code Knack} object in server scripts (api-sketch-0.1.md, section 7). Plain values only: IDs as text,
 * slots as plain objects. Scripts change knacks through Heddle's binding running knack:grant, knack:remove, knack:swap.
 */
public final class KnackScript {

    private final Definitions definitions;
    private final KnacksImpl knacks;
    private final RunningImpl running;

    KnackScript(final Definitions definitions, final KnacksImpl knacks, final RunningImpl running) {
        this.definitions = definitions;
        this.knacks = knacks;
        this.running = running;
    }

    /** The loaded knack IDs, as text. */
    public List<String> knacks() {
        final List<String> out = new ArrayList<>();
        for (final ResourceLocation id : definitions.get(LogicalSide.SERVER).knacks().keySet()) out.add(id.toString());
        return out;
    }

    /** The knack's name, a text component; null for a knack that is not loaded. */
    public Component name(final String id) {
        final ResourceLocation rl = ResourceLocation.tryParse(id);
        return rl == null ? null : definitions.get(LogicalSide.SERVER).knack(rl).map(KnackDefinition::name).orElse(null);
    }

    /** The stack's tool type ID as text, or null. */
    public String toolType(final ItemStack stack) {
        return server(stack).flatMap(l -> knacks.toolTypeOf(stack, l)).map(t -> t.id().toString()).orElse(null);
    }

    /** One plain object per slot of its tool type, then stored knacks whose slot is gone. */
    public List<Map<String, Object>> slots(final ItemStack stack) {
        final List<Map<String, Object>> out = new ArrayList<>();
        final Optional<net.minecraft.world.level.Level> level = server(stack);
        if (level.isEmpty()) return out;
        final Optional<ToolType> type = knacks.toolTypeOf(stack, level.get());
        final List<KnackOnStack> on = knacks.on(stack, level.get());
        final List<StoredKnack> stored = new ArrayList<>(knacks.stored(stack, level.get()));
        if (type.isPresent()) {
            for (final SlotSpec slot : type.get().slots()) {
                final Map<String, Object> m = new LinkedHashMap<>();
                m.put("slot", slot.id());
                m.put("kind", slot.kind().name().toLowerCase(Locale.ROOT));
                m.put("source", slot.source().name().toLowerCase(Locale.ROOT));
                final Optional<KnackOnStack> k = on.stream().filter(x -> x.slot().id().equals(slot.id())).findFirst();
                final Optional<StoredKnack> s = stored.stream().filter(x -> x.slot().equals(slot.id())).findFirst();
                m.put("knack", k.map(x -> x.knack().id().toString()).orElse(s.map(x -> x.knack().toString()).orElse(null)));
                m.put("active", k.isPresent());
                m.put("fixed", k.map(KnackOnStack::fixed).orElse(s.map(StoredKnack::fixed).orElse(false)));
                s.ifPresent(stored::remove);
                out.add(m);
            }
        }
        for (final StoredKnack s : stored) {
            final Map<String, Object> m = new LinkedHashMap<>();
            m.put("slot", s.slot());
            m.put("knack", s.knack().toString());
            m.put("active", false);
            m.put("fixed", s.fixed());
            out.add(m);
        }
        return out;
    }

    /** The knack IDs a conferred slot may hold, in cycling order. */
    public List<String> allowed(final ItemStack stack, final String slot) {
        final List<String> out = new ArrayList<>();
        server(stack).flatMap(l -> knacks.toolTypeOf(stack, l)).flatMap(t -> t.slot(slot)).ifPresent(s -> s.knacks().forEach(k -> out.add(k.toString())));
        return out;
    }

    public boolean carries(final ItemStack stack, final String id) {
        final ResourceLocation rl = ResourceLocation.tryParse(id);
        return rl != null && server(stack).map(l -> knacks.carries(stack, l, rl)).orElse(false);
    }

    /** The player's runs: [{knack, paused, ticksLeft}], ticksLeft -1 for a run with no end. */
    public List<Map<String, Object>> running(final ServerPlayer player) {
        final List<Map<String, Object>> out = new ArrayList<>();
        for (final KnackRun r : running.runs(player)) {
            final Map<String, Object> m = new LinkedHashMap<>();
            m.put("knack", r.knack().toString());
            m.put("paused", r.paused());
            m.put("ticksLeft", running.view(player, r.knack()).timeLeft().orElse(-1));
            out.add(m);
        }
        return out;
    }

    /** Ticks left of the player's cooldown of the knack, 0 when none. */
    public long cooldown(final ServerPlayer player, final String id) {
        final ResourceLocation rl = ResourceLocation.tryParse(id);
        return rl == null ? 0 : running.view(player, rl).cooldownLeft();
    }

    /** The knack's behaviour's charge for the player (knack:charge). */
    public double charge(final ServerPlayer player, final String id) {
        final ResourceLocation rl = ResourceLocation.tryParse(id);
        if (rl == null) return 0;
        final Optional<KnackDefinition<?>> d = definitions.get(LogicalSide.SERVER).knack(rl);
        final Optional<KnackContext<?>> held = knacks.held(player, rl);
        return d.map(x -> KnackRules.chargeOf(x, player, held)).orElse(0.0);
    }

    /** The server's level for reading a stack (scripts run on the server); empty before a server runs. */
    private static Optional<net.minecraft.world.level.Level> server(final ItemStack stack) {
        final net.minecraft.server.MinecraftServer s = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        return s == null ? Optional.empty() : Optional.of(s.overworld());
    }

}
