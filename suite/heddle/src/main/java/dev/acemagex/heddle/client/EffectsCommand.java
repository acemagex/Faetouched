package dev.acemagex.heddle.client;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import dev.acemagex.heddle.client.effect.SpellEffects;
import dev.acemagex.heddle.effect.EffectLayer;
import dev.acemagex.heddle.effect.EffectMoment;
import dev.acemagex.heddle.effect.LayeredEffect;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * {@code /heddle effects}, a client command (0.26.0): an effect shown over and over while its file is worked on, what each
 * costs, and whether saved files are read at once. For whoever makes effects; it changes nothing in the world. Internal.
 */
final class EffectsCommand {

    /** What a preview is played in when no colours are given: two that are easily told apart. */
    private static final int GEM = 0x9B4DFF;
    private static final int WOOD = 0xC98A4B;

    private final EffectPlayer effects;

    EffectsCommand(final EffectPlayer effects) {
        this.effects = effects;
    }

    void register(final CommandDispatcher<CommandSourceStack> dispatcher) {
        dev.acemagex.heddle.command.CommandPaths.under(dispatcher, 0, Commands.literal("effects")
                .then(Commands.literal("list").executes(this::list))
                .then(Commands.literal("cost").then(effect().executes(this::cost)))
                .then(Commands.literal("preview").then(effect().executes(c -> preview(c, GEM, WOOD))
                        .then(Commands.argument("gem", StringArgumentType.word()).executes(c -> preview(c, colour(c, "gem"), WOOD))
                                .then(Commands.argument("wood", StringArgumentType.word()).executes(c -> preview(c, colour(c, "gem"), colour(c, "wood")))))))
                .then(Commands.literal("stop").executes(c -> {
                    effects.preview().stop();
                    return say(c, "the preview is over");
                }))
                .then(Commands.literal("live")
                        .then(Commands.literal("on").executes(c -> live(c, true)))
                        .then(Commands.literal("off").executes(c -> live(c, false)))));
    }

    private RequiredArgumentBuilder<CommandSourceStack, ResourceLocation> effect() {
        return Commands.argument("effect", ResourceLocationArgument.id()).suggests((c, b) -> SharedSuggestionProvider.suggestResource(
                all().entrySet().stream().flatMap(e -> Stream.concat(Stream.of(e.getKey()), e.getValue().stream().map(m -> m.in(e.getKey())))), b));
    }

    /** The layered effects and the spell files, with their moments. */
    private Map<ResourceLocation, Set<EffectMoment>> all() {
        final Map<ResourceLocation, Set<EffectMoment>> out = new TreeMap<>();
        effects.layered().files().keySet().forEach(id -> out.put(id, effects.layered().moments(id)));
        effects.layered().spells().files().keySet().forEach(id -> out.put(id, effects.layered().moments(id)));
        return out;
    }

    private int preview(final CommandContext<CommandSourceStack> c, final int gem, final int wood) {
        final ResourceLocation id = c.getArgument("effect", ResourceLocation.class);
        if (gem < 0 || wood < 0) return fail(c, "a colour is six hex digits, such as 9b4dff");
        effects.readLive(true);
        effects.preview().show(id, 0xFF000000 | gem, 0xFF000000 | wood);
        if (!effects.layered().has(id)) return say(c, "there is no effect " + id + " yet: it is shown once its file is saved");
        return say(c, "showing " + id + " until /heddle effects stop; a saved file is shown at once");
    }

    private static int colour(final CommandContext<CommandSourceStack> c, final String name) {
        final String s = StringArgumentType.getString(c, name);
        return s.matches("[0-9a-fA-F]{6}") ? Integer.parseInt(s, 16) : -1;
    }

    private int live(final CommandContext<CommandSourceStack> c, final boolean on) {
        effects.readLive(on);
        return say(c, on ? "saved effect files are read at once, from " + String.join(", ", ClientConfig.liveEffectFolders()) : "effect files are read at a resource reload (F3+T) only");
    }

    private int list(final CommandContext<CommandSourceStack> c) {
        final Map<ResourceLocation, Set<EffectMoment>> all = all();
        final SpellEffects spells = effects.layered().spells();
        all.keySet().removeAll(spells.unplayable().keySet());   // named below, with why
        all.forEach((id, has) -> say(c, id + (has.isEmpty() ? "" : ": " + String.join(", ", has.stream().map(EffectMoment::word).toList())) + (spells.files().containsKey(id) ? " (a spell file)" : "")));
        spells.unplayable().forEach((id, why) -> say(c, id + " can't be played: " + why));
        return all.isEmpty() && spells.unplayable().isEmpty() ? say(c, "no layered effects and no spell files") : Math.max(1, all.size());
    }

    private int cost(final CommandContext<CommandSourceStack> c) {
        final ResourceLocation id = c.getArgument("effect", ResourceLocation.class);
        final SpellEffects spells = effects.layered().spells();
        final ResourceLocation file = spells.has(id) ? id : EffectMoment.split(id).map(EffectMoment.Part::file).orElse(id);
        if (spells.why(file).isPresent()) return fail(c, file + " can't be played: " + spells.why(file).get());
        if (spells.files().containsKey(file)) {
            spells.files().get(file).parts().forEach((m, p) -> {
                if (file.equals(id) || m.in(file).equals(id)) say(c, m.in(file) + ": up to " + p.most() + " particles" + (p.length() > 0 ? ", made for " + p.length() + " ticks" : ""));
            });
            return 1;
        }
        final LayeredEffect whole = effects.layered().files().get(id);
        if (whole != null && !whole.plain().isEmpty()) return cost(c, id.toString(), whole.plain(), 0);
        if (whole != null) {
            whole.moments().forEach((m, layers) -> cost(c, m.in(id).toString(), layers, m.held() ? 200 : 0));
            return 1;
        }
        return EffectMoment.split(id).filter(p -> effects.layered().files().containsKey(p.file())).map(p -> cost(c, id.toString(),
                effects.layered().files().get(p.file()).moments().getOrDefault(p.moment(), List.of()), p.moment().held() ? 200 : 0)).orElseGet(() -> fail(c, "there is no effect " + id));
    }

    private static int cost(final CommandContext<CommandSourceStack> c, final String name, final List<EffectLayer> layers, final int ticks) {
        return say(c, name + ": " + LayeredEffect.Cost.of(layers, ticks).line());
    }

    private static int say(final CommandContext<CommandSourceStack> c, final String text) {
        c.getSource().sendSystemMessage(Component.literal("[heddle effects] " + text));
        return 1;
    }

    private static int fail(final CommandContext<CommandSourceStack> c, final String text) {
        c.getSource().sendFailure(Component.literal("[heddle effects] " + text));
        return 0;
    }
}
