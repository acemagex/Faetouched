package dev.acemagex.knack.command;

import com.google.gson.JsonObject;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.Outcome;
import dev.acemagex.heddle.api.Outputs;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.knack.api.KnackOnStack;
import dev.acemagex.knack.api.KnackRun;
import dev.acemagex.knack.api.KnackView;
import dev.acemagex.knack.api.StoredKnack;
import dev.acemagex.knack.data.Definitions;
import dev.acemagex.knack.data.DefinitionsValue;
import dev.acemagex.knack.data.KnackSet;
import dev.acemagex.knack.resolve.KnacksImpl;
import dev.acemagex.knack.run.RunningImpl;
import java.util.List;
import java.util.Optional;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.LogicalSide;

/**
 * {@code /knack}: debug and test commands, each returning a number a script can read (api-sketch-0.1.md, section 15
 * step 8). Reading at permission 0 (another player's needs 2); every command that writes at 2, but
 * {@code /knack end}, which ends only the caller's own run (0.3.1, B-138). Writes on a stack go
 * through Knack's own outcomes, so a command takes a knack off exactly as {@code knack:remove} does (R2 included).
 */
public final class KnackCommands {

    private KnackCommands() {
    }

    public static void register(final CommandDispatcher<CommandSourceStack> d, final Definitions definitions, final KnacksImpl knacks, final RunningImpl running) {
        final LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("knack");
        root.then(Commands.literal("list").executes(c -> list(c, definitions)));
        root.then(Commands.literal("held").executes(c -> held(c, c.getSource().getPlayerOrException(), knacks))
                .then(Commands.argument("player", EntityArgument.player()).requires(s -> s.hasPermission(2))
                        .executes(c -> held(c, EntityArgument.getPlayer(c, "player"), knacks))));
        root.then(Commands.literal("state").executes(c -> state(c, c.getSource().getPlayerOrException(), definitions, running))
                .then(Commands.argument("player", EntityArgument.player()).requires(s -> s.hasPermission(2))
                        .executes(c -> state(c, EntityArgument.getPlayer(c, "player"), definitions, running))));
        root.then(Commands.literal("grant").requires(s -> s.hasPermission(2))
                .then(Commands.argument("player", EntityArgument.player()).then(Commands.argument("knack", ResourceLocationArgument.id())
                        .executes(c -> grant(c, null))
                        .then(Commands.argument("slot", StringArgumentType.word()).executes(c -> grant(c, StringArgumentType.getString(c, "slot")))))));
        root.then(Commands.literal("remove").requires(s -> s.hasPermission(2))
                .then(Commands.argument("player", EntityArgument.player()).then(Commands.argument("slot", StringArgumentType.word())
                        .executes(KnackCommands::remove))));
        // B-138: a player may always end a run of their own, so a mode whose tool is gone can be turned off in survival
        root.then(Commands.literal("end").then(Commands.argument("knack", ResourceLocationArgument.id()).executes(c -> end(c, running))));
        root.then(Commands.literal("stop").requires(s -> s.hasPermission(2))
                .then(Commands.argument("player", EntityArgument.player()).then(Commands.argument("knack", ResourceLocationArgument.id())
                        .executes(c -> stop(c, running)))));
        root.then(Commands.literal("cooldown").requires(s -> s.hasPermission(2))
                .then(Commands.argument("player", EntityArgument.player()).then(Commands.argument("knack", ResourceLocationArgument.id())
                        .then(Commands.literal("clear").executes(c -> {
                            final ServerPlayer p = EntityArgument.getPlayer(c, "player");
                            final ResourceLocation id = ResourceLocationArgument.getId(c, "knack");
                            if (definitions.get(LogicalSide.SERVER).knack(id).isEmpty()) {
                                c.getSource().sendFailure(Component.literal("Knack: no knack " + id + " is loaded"));
                                return 0;
                            }
                            if (running.view(p, id).cooldownLeft() <= 0) {
                                c.getSource().sendFailure(Component.literal("Knack: no cooldown of " + id + " to clear"));
                                return 0;
                            }
                            running.clearCooldown(p, id);
                            c.getSource().sendSuccess(() -> Component.literal("Knack: cooldown cleared"), true);
                            return 1;
                        })))));
        d.register(root);
    }

    /** The loaded knacks and tool types, what was refused and warned, and the definitions' size. Returns knacks + tool types. */
    private static int list(final CommandContext<CommandSourceStack> c, final Definitions definitions) {
        final KnackSet set = definitions.get(LogicalSide.SERVER);
        final CommandSourceStack src = c.getSource();
        src.sendSuccess(() -> Component.literal("Knack: " + set.knacks().size() + " knack(s): " + String.join(", ", set.knacks().keySet().stream().map(ResourceLocation::toString).toList())), false);
        src.sendSuccess(() -> Component.literal("Knack: " + set.toolTypes().size() + " tool type(s), in match order: "
                + String.join(", ", set.toolTypes().stream().map(t -> t.id() + " (" + t.order() + ")").toList())), false);
        for (final var e : set.refused().entrySet()) src.sendSuccess(() -> Component.literal("refused: " + e.getValue()), false);
        for (final String w : set.warnings()) src.sendSuccess(() -> Component.literal("warning: " + w), false);
        for (final String w : set.sameOrder()) src.sendSuccess(() -> Component.literal("warning: " + w), false);
        // a misspelt type in a knack's rules: Heddle reads it as a stand-in, logs it once per type, and it costs 0
        for (final String w : set.standIns(t -> HeddleApi.types().condition(t).isPresent() || HeddleApi.types().quantity(t).isPresent()
                || HeddleApi.types().outcome(t).isPresent())) src.sendSuccess(() -> Component.literal("stand-in: " + w), false);
        final int bytes = DefinitionsValue.of(set).bytes();
        final String warning = DefinitionsValue.sizeWarning(bytes);
        src.sendSuccess(() -> Component.literal(warning != null ? "warning: " + warning : "definitions to sync: " + bytes + " bytes"), false);
        return set.knacks().size() + set.toolTypes().size();
    }

    /** The knacks the player's main-hand stack carries, in effect and stored. Returns the number in effect. */
    private static int held(final CommandContext<CommandSourceStack> c, final ServerPlayer p, final KnacksImpl knacks) {
        final ItemStack stack = p.getItemInHand(InteractionHand.MAIN_HAND);
        final String type = knacks.toolTypeOf(stack, p.level()).map(t -> t.id().toString()).orElse("none");
        final List<KnackOnStack> on = knacks.on(stack, p.level());
        final List<StoredKnack> stored = knacks.stored(stack, p.level());
        c.getSource().sendSuccess(() -> Component.literal("Knack: " + p.getGameProfile().getName() + "'s main hand: tool type " + type), false);
        for (final KnackOnStack k : on) {
            c.getSource().sendSuccess(() -> Component.literal("  " + k.slot().id() + " (" + k.slot().kind().name().toLowerCase(java.util.Locale.ROOT) + ", "
                    + k.source().name().toLowerCase(java.util.Locale.ROOT) + "): " + k.knack().id() + (k.fixed() ? " (fixed)" : "")), false);
        }
        for (final StoredKnack s : stored) c.getSource().sendSuccess(() -> Component.literal("  " + s.slot() + ": " + s.knack() + " inactive: ").append(s.why()), false);
        return on.size();
    }

    /** Each loaded knack's run, cooldown and data for the player. Returns the number of runs. */
    private static int state(final CommandContext<CommandSourceStack> c, final ServerPlayer p, final Definitions definitions, final RunningImpl running) {
        final List<KnackRun> runs = running.runs(p);
        c.getSource().sendSuccess(() -> Component.literal("Knack: " + p.getGameProfile().getName() + ": " + runs.size() + " run(s)"), false);
        for (final KnackRun r : runs) {
            c.getSource().sendSuccess(() -> Component.literal("  run " + r.knack() + (r.paused() ? " (paused)" : "")
                    + (r.endsAt().isPresent() ? ", ends at " + r.endsAt().getAsLong() + " (held to " + r.holdsUntil().getAsLong() + ")" : ", no end")), false);
        }
        for (final ResourceLocation id : definitions.get(LogicalSide.SERVER).knacks().keySet()) {
            final KnackView v = running.view(p, id);
            if (v.cooldownLeft() > 0 || !v.data().isEmpty()) {
                c.getSource().sendSuccess(() -> Component.literal("  " + id + ": cooldown " + v.cooldownLeft() + " tick(s), data " + v.data()), false);
            }
        }
        return runs.size();
    }

    /** Runs one of Knack's outcomes on the player's main hand, writing it back when it changed. 1 if it changed. */
    private static int outcome(final CommandContext<CommandSourceStack> c, final ServerPlayer p, final JsonObject json, final String unchanged) throws CommandSyntaxException {
        final DataResult<Outcome> o = HeddleApi.rules(c.getSource().getServer().registryAccess()).outcome(json);
        if (o.error().isPresent()) {
            c.getSource().sendFailure(Component.literal("Knack: " + o.error().get().message()));
            return 0;
        }
        final ItemStack held = p.getItemInHand(InteractionHand.MAIN_HAND);
        final ItemStack copy = held.copy();
        final Outputs outputs = Outputs.ofItems(List.of(copy));
        o.getOrThrow().apply(RuleContext.of(p.level()).actor(p).item(copy).build(), outputs);
        final ItemStack out = outputs.items().get(0);
        if (ItemStack.matches(held, out)) {
            c.getSource().sendFailure(Component.literal("Knack: nothing changed (" + unchanged + ")"));
            return 0;
        }
        p.setItemInHand(InteractionHand.MAIN_HAND, out);
        c.getSource().sendSuccess(() -> Component.literal("Knack: done"), true);
        return 1;
    }

    private static int grant(final CommandContext<CommandSourceStack> c, final String slot) throws CommandSyntaxException {
        final JsonObject json = new JsonObject();
        json.addProperty("type", "knack:grant");
        json.addProperty("knack", ResourceLocationArgument.getId(c, "knack").toString());
        if (slot != null) json.addProperty("slot", slot);
        json.addProperty("replace", true);
        return outcome(c, EntityArgument.getPlayer(c, "player"), json, "no tool type, no slot that allows it, or a fixed knack in the slot");
    }

    private static int remove(final CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        final JsonObject json = new JsonObject();
        json.addProperty("type", "knack:remove");
        json.addProperty("slot", StringArgumentType.getString(c, "slot"));
        json.addProperty("force", true);
        return outcome(c, EntityArgument.getPlayer(c, "player"), json, "no tool type, or the slot is empty or not one of the tool type's");
    }

    /** /knack end <knack>: the caller's own run of that knack ends (STOPPED), as a right-click on a tool carrying it would. */
    private static int end(final CommandContext<CommandSourceStack> c, final RunningImpl running) throws CommandSyntaxException {
        final ServerPlayer p = c.getSource().getPlayerOrException();
        final ResourceLocation id = ResourceLocationArgument.getId(c, "knack");
        final Optional<KnackRun> run = running.run(p, id);
        if (run.isEmpty()) {
            c.getSource().sendFailure(Component.literal("Knack: no run of " + id));
            return 0;
        }
        run.get().stop();
        final Component name = dev.acemagex.knack.api.KnackApi.knacks().knack(net.neoforged.fml.LogicalSide.SERVER, id)
                .map(d -> d.name().copy()).orElse(Component.literal(id.toString()));
        c.getSource().sendSuccess(() -> Component.translatable("knack.ended", name), false);
        return 1;
    }

    private static int stop(final CommandContext<CommandSourceStack> c, final RunningImpl running) throws CommandSyntaxException {
        final ServerPlayer p = EntityArgument.getPlayer(c, "player");
        final Optional<KnackRun> run = running.run(p, ResourceLocationArgument.getId(c, "knack"));
        if (run.isEmpty()) {
            c.getSource().sendFailure(Component.literal("Knack: no run of that knack"));
            return 0;
        }
        run.get().stop();
        c.getSource().sendSuccess(() -> Component.literal("Knack: stopped"), true);
        return 1;
    }
}
