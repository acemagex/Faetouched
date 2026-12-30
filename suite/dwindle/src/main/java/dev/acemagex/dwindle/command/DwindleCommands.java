package dev.acemagex.dwindle.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.acemagex.dwindle.api.DwindleApi;
import dev.acemagex.dwindle.api.SizeChange;
import dev.acemagex.dwindle.body.Settings;
import dev.acemagex.dwindle.cells.Trial;
import dev.acemagex.dwindle.rules.Num;
import dev.acemagex.dwindle.rules.Numbers;
import dev.acemagex.dwindle.rules.Pace;
import dev.acemagex.dwindle.test.Rows;
import dev.acemagex.heddle.api.TestSwitch;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.selector.EntitySelector;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;

/** {@code /dwindle}: makes players small and big, and changes the numbers of taste while playing. Operators only, but for growing back oneself. */
public final class DwindleCommands {

    private static final String PLAYERS = "players";

    private DwindleCommands() {
    }

    public static void register(final CommandDispatcher<CommandSourceStack> dispatcher) {
        final LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("dwindle");
        if (TestSwitch.on()) {
            root.then(Commands.literal("test").requires(DwindleCommands::operator).then(Commands.literal("row").then(Commands.argument("row", StringArgumentType.word())
                    .suggests((c, b) -> SharedSuggestionProvider.suggest(Rows.names(), b))
                    .executes(c -> {
                        final String row = StringArgumentType.getString(c, "row");
                        if (Rows.run(c.getSource().getServer(), row)) return 1;
                        c.getSource().sendFailure(Component.literal("Dwindle has no row " + row));
                        return 0;
                    }))));
        }
        dispatcher.register(root
                .executes(c -> {
                    if (operator(c.getSource())) return change(c, own(c), DwindleApi::shrink);
                    c.getSource().sendFailure(Component.translatable("dwindle.command.operators"));
                    return 0;
                })
                .then(players().executes(c -> change(c, EntityArgument.getPlayers(c, PLAYERS), DwindleApi::shrink)))
                .then(Commands.literal("grow")
                        .executes(c -> change(c, own(c), DwindleApi::grow))
                        .then(players().executes(c -> change(c, EntityArgument.getPlayers(c, PLAYERS), DwindleApi::grow))))
                .then(Commands.literal("size").requires(DwindleCommands::operator).then(players().then(Commands.argument("size", DoubleArgumentType.doubleArg(Num.SIZE.least(), Num.SIZE.most())).executes(c -> {
                    final double size = DoubleArgumentType.getDouble(c, "size");
                    return change(c, EntityArgument.getPlayers(c, PLAYERS), p -> DwindleApi.size(p, size));
                }))))
                .then(Commands.literal("look").requires(DwindleCommands::operator)
                        .executes(c -> look(c, c.getSource().getPlayerOrException()))
                        .then(Commands.argument("player", EntityArgument.player()).executes(c -> look(c, EntityArgument.getPlayer(c, "player")))))
                .then(Commands.literal("pace").requires(DwindleCommands::operator).then(Commands.argument("pace", StringArgumentType.word())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(Arrays.stream(Pace.values()).map(Pace::key), b))
                        .executes(DwindleCommands::pace)))
                .then(trial())
                .then(tries()));
    }

    private static RequiredArgumentBuilder<CommandSourceStack, EntitySelector> players() {
        return Commands.argument(PLAYERS, EntityArgument.players()).requires(DwindleCommands::operator);
    }

    private static boolean operator(final CommandSourceStack source) {
        return source.hasPermission(2);
    }

    private static List<ServerPlayer> own(final CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        return List.of(c.getSource().getPlayerOrException());
    }

    // ---- small and big ------------------------------------------------------------------------------------------------

    private static int change(final CommandContext<CommandSourceStack> c, final Collection<ServerPlayer> players, final Function<ServerPlayer, SizeChange> how) {
        int changed = 0;
        for (final ServerPlayer player : players) {
            final SizeChange came = how.apply(player);
            final Component says = says(player, came);
            if (came == SizeChange.DONE || came == SizeChange.MOVED || came == SizeChange.BACK || came == SizeChange.HOME) {
                changed++;
                c.getSource().sendSuccess(() -> says, true);
            } else {
                c.getSource().sendFailure(says);
            }
        }
        return changed;
    }

    private static Component says(final ServerPlayer player, final SizeChange came) {
        final Component name = player.getDisplayName();
        final Component size = player.getScale() == 1 ? Component.translatable("dwindle.size.normal") : Component.translatable("dwindle.size.other", Describe.number(player.getScale()));
        return switch (came) {
            case DONE -> Component.translatable("dwindle.change.done", name, size);
            case MOVED -> Component.translatable("dwindle.change.moved", name, size);
            case BACK -> Component.translatable("dwindle.change.back", name, size);
            case HOME -> Component.translatable("dwindle.change.home", name, size);
            case ALREADY -> Component.translatable("dwindle.change.already", name, size);
            case STILL_SMALL -> Component.translatable("dwindle.change.still_small", name, size);
            case RIDING -> Component.translatable("dwindle.change.riding", name);
            case SLEEPING -> Component.translatable("dwindle.change.sleeping", name);
            case DEAD -> Component.translatable("dwindle.change.dead", name);
            case SPECTATOR -> Component.translatable("dwindle.change.spectator", name);
        };
    }

    private static int look(final CommandContext<CommandSourceStack> c, final ServerPlayer player) {
        final Component says = Component.literal(Describe.body(player));
        c.getSource().sendSuccess(() -> says, false);
        return 1;
    }

    // ---- two sizes of tiny blocks -------------------------------------------------------------------------------------

    private static LiteralArgumentBuilder<CommandSourceStack> trial() {
        return Commands.literal("trial").requires(DwindleCommands::operator)
                .executes(c -> {
                    final ServerPlayer player = c.getSource().getPlayerOrException();
                    final SizeChange came = DwindleApi.shrink(player);
                    if (came != SizeChange.DONE && came != SizeChange.ALREADY) {
                        c.getSource().sendFailure(says(player, came));
                        return 0;
                    }
                    if (Trial.down(player).isEmpty()) {
                        if (came == SizeChange.DONE) DwindleApi.grow(player);
                        c.getSource().sendFailure(Component.translatable("dwindle.trial.no_room"));
                        return 0;
                    }
                    c.getSource().sendSuccess(() -> Component.translatable("dwindle.trial.down"), false);
                    return 1;
                })
                .then(Commands.literal("away").executes(c -> {
                    final ServerPlayer player = c.getSource().getPlayerOrException();
                    final int gone = Trial.away(player);
                    if (gone == 0) {
                        c.getSource().sendFailure(Component.translatable("dwindle.trial.none"));
                        return 0;
                    }
                    if (DwindleApi.sizeOf(player) < 1) DwindleApi.grow(player);
                    c.getSource().sendSuccess(() -> Component.translatable("dwindle.trial.away"), false);
                    return gone;
                }));
    }

    // ---- the numbers --------------------------------------------------------------------------------------------------

    private static LiteralArgumentBuilder<CommandSourceStack> tries() {
        final String stays = Settings.STAYS_KEY;
        return Commands.literal("try").requires(DwindleCommands::operator)
                .executes(c -> {
                    final Numbers now = Settings.server();
                    final MutableComponent all = Component.translatable("dwindle.try.head");
                    for (final Num n : Num.values()) all.append("\n").append(line(n, now));
                    all.append("\n").append(line(now));
                    c.getSource().sendSuccess(() -> all, false);
                    return 1;
                })
                .then(Commands.literal("all").then(Commands.literal("back").executes(c -> {
                    Settings.change(c.getSource().getServer(), Numbers.SHIPPED);
                    c.getSource().sendSuccess(() -> Component.translatable("dwindle.try.all_back"), true);
                    return 1;
                })))
                .then(Commands.literal(stays)
                        .executes(c -> stays(c, Settings.server()))
                        .then(Commands.literal("back").executes(c -> stays(c, Settings.server().with(Numbers.SHIPPED.staysAfterDeath()))))
                        .then(Commands.argument("value", BoolArgumentType.bool()).executes(c -> stays(c, Settings.server().with(BoolArgumentType.getBool(c, "value"))))))
                .then(Commands.argument("number", StringArgumentType.word())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(Arrays.stream(Num.values()).map(Num::key), b))
                        .executes(c -> number(c, n -> Settings.server().get(n)))
                        .then(Commands.literal("back").executes(c -> number(c, Num::shipped)))
                        .then(Commands.argument("value", DoubleArgumentType.doubleArg()).executes(c -> number(c, n -> DoubleArgumentType.getDouble(c, "value")))));
    }

    private static int number(final CommandContext<CommandSourceStack> c, final Function<Num, Double> to) {
        final String key = StringArgumentType.getString(c, "number");
        final Optional<Num> number = Num.of(key);
        if (number.isEmpty()) {
            c.getSource().sendFailure(Component.translatable("dwindle.try.unknown", key));
            return 0;
        }
        final Num n = number.get();
        final double value = to.apply(n);
        if (!n.allows(value)) {
            c.getSource().sendFailure(Component.translatable("dwindle.try.refused", key, Describe.number(n.least()), Describe.number(n.most())));
            return 0;
        }
        return change(c, Settings.server().with(n, value), line(n, Settings.server().with(n, value)));
    }

    private static int stays(final CommandContext<CommandSourceStack> c, final Numbers to) {
        return change(c, to, line(to));
    }

    private static int pace(final CommandContext<CommandSourceStack> c) {
        final String key = StringArgumentType.getString(c, "pace");
        final Optional<Pace> pace = Pace.of(key);
        if (pace.isEmpty()) {
            c.getSource().sendFailure(Component.translatable("dwindle.pace.unknown", key));
            return 0;
        }
        return change(c, pace.get().in(Settings.server()), Component.translatable("dwindle.pace.now", key));
    }

    /** A look alone changes nothing, and other operators aren't told of it. */
    private static int change(final CommandContext<CommandSourceStack> c, final Numbers to, final Component says) {
        final boolean other = !to.equals(Settings.server());
        if (other) Settings.change(c.getSource().getServer(), to);
        c.getSource().sendSuccess(() -> says, other);
        return 1;
    }

    private static Component line(final Num n, final Numbers now) {
        return Component.translatable("dwindle.try.line", n.key(), Describe.number(now.get(n)), Describe.number(n.shipped()), Describe.number(n.least()), Describe.number(n.most()));
    }

    private static Component line(final Numbers now) {
        return Component.translatable("dwindle.try.stays", Settings.STAYS_KEY, String.valueOf(now.staysAfterDeath()), String.valueOf(Numbers.SHIPPED.staysAfterDeath()));
    }
}
