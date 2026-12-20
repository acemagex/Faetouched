package dev.acemagex.trellis.core.world;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.acemagex.trellis.core.rules.GardenAct;
import dev.acemagex.trellis.core.rules.GardenData;
import dev.acemagex.trellis.core.rules.GardenView;
import dev.acemagex.trellis.core.rules.Kinds;
import dev.acemagex.trellis.core.rules.Kinds.Mode;
import dev.acemagex.trellis.core.rules.Kinds.Purchase;
import dev.acemagex.trellis.core.rules.PestState;
import dev.acemagex.trellis.core.rules.Tile;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * {@code /trellis test ...}, under the test switch only ({@code -Dtrellis.test=true}): the test host's handles, so a
 * session is played on a headless server with no Stint and no client. Run from the console, the console holds the board
 * ({@link WorldHost#CONSOLE}); from a player, that player. Each prints one line a script can read, beginning "trellis:".
 */
public final class TrellisCommands {

    private TrellisCommands() {
    }

    public static void register(final CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("trellis").requires(s -> s.hasPermission(2))
                .then(Commands.literal("test")
                        .then(Commands.literal("begin")
                                .then(Commands.argument("from", BlockPosArgument.blockPos()).then(Commands.argument("to", BlockPosArgument.blockPos())
                                        .then(Commands.argument("species", StringArgumentType.greedyString()).executes(TrellisCommands::begin)))))
                        .then(Commands.literal("stake")
                                .then(Commands.argument("from", BlockPosArgument.blockPos()).then(Commands.argument("to", BlockPosArgument.blockPos())
                                        .executes(TrellisCommands::stake))))
                        .then(Commands.literal("act")
                                .then(Commands.argument("mode", StringArgumentType.word()).then(Commands.argument("pos", BlockPosArgument.blockPos())
                                        .executes(c -> act(c, null)).then(Commands.argument("second", BlockPosArgument.blockPos())
                                                .executes(c -> act(c, BlockPosArgument.getLoadedBlockPos(c, "second")))))))
                        .then(Commands.literal("plant")
                                .then(Commands.argument("pos", BlockPosArgument.blockPos()).then(Commands.argument("species", StringArgumentType.string())
                                        .then(Commands.argument("bred", BoolArgumentType.bool()).executes(TrellisCommands::plant)))))
                        .then(Commands.literal("buy")
                                .then(Commands.argument("what", StringArgumentType.word()).executes(c -> buy(c, null))
                                        .then(Commands.argument("mode", StringArgumentType.word()).executes(c -> buy(c, StringArgumentType.getString(c, "mode"))))))
                        .then(Commands.literal("hit").then(Commands.argument("pos", BlockPosArgument.blockPos()).executes(TrellisCommands::hit)))
                        .then(Commands.literal("tick").then(Commands.argument("n", IntegerArgumentType.integer(1, 72_000)).executes(TrellisCommands::tick)))
                        .then(Commands.literal("view").then(Commands.argument("pos", BlockPosArgument.blockPos()).executes(TrellisCommands::view)))
                        .then(Commands.literal("expire").then(Commands.argument("pos", BlockPosArgument.blockPos()).executes(TrellisCommands::expire)))
                        .then(Commands.literal("restart").then(Commands.argument("pos", BlockPosArgument.blockPos()).executes(TrellisCommands::restart)))
                        .then(Commands.literal("end").then(Commands.argument("pos", BlockPosArgument.blockPos()).executes(TrellisCommands::end)))
                        .then(Commands.literal("seeds").then(Commands.argument("species", StringArgumentType.string())
                                .then(Commands.argument("n", IntegerArgumentType.integer(1, 64)).executes(TrellisCommands::seeds))))
                        // the watch rows' set-up and the watch itself (B-169's rule: a data key acted on in the world, watched over ticks)
                        .then(Commands.literal("pest").then(Commands.argument("pos", BlockPosArgument.blockPos())
                                .then(Commands.argument("type", StringArgumentType.string()).executes(TrellisCommands::pest))))
                        .then(Commands.literal("put").then(Commands.argument("pos", BlockPosArgument.blockPos())
                                .then(Commands.argument("species", StringArgumentType.string()).executes(TrellisCommands::put))))
                        .then(Commands.literal("lure").then(Commands.argument("pos", BlockPosArgument.blockPos()).executes(c -> lure(c, true))
                                .then(Commands.literal("clear").executes(c -> lure(c, false)))))
                        .then(Commands.literal("probe").then(Commands.argument("movement", StringArgumentType.word())
                                .then(Commands.argument("from", BlockPosArgument.blockPos()).then(Commands.argument("to", BlockPosArgument.blockPos())
                                        .then(Commands.argument("modifier", com.mojang.brigadier.arguments.DoubleArgumentType.doubleArg(0.01, 20))
                                                .then(Commands.argument("ticks", IntegerArgumentType.integer(41, 12_000)).executes(TrellisCommands::probe)))))))
                        .then(Commands.literal("watch").then(Commands.argument("key", StringArgumentType.string())
                                .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                        .then(Commands.argument("ticks", IntegerArgumentType.integer(1, 12_000)).executes(TrellisCommands::watch)))))));
    }

    /** The speed probe: an unbound pest sent by vanilla's navigation alone (Probes). */
    private static int probe(final CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        final String r = Probes.start(c.getSource().getLevel(), StringArgumentType.getString(c, "movement"),
                BlockPosArgument.getLoadedBlockPos(c, "from"), BlockPosArgument.getLoadedBlockPos(c, "to"),
                com.mojang.brigadier.arguments.DoubleArgumentType.getDouble(c, "modifier"), IntegerArgumentType.getInteger(c, "ticks"));
        say(c, r);
        return r.startsWith("probing") ? 1 : 0;
    }

    private static int pest(final CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        final BlockPos pos = BlockPosArgument.getLoadedBlockPos(c, "pos");
        final Optional<WorldHost> h = host(c, pos);
        if (h.isEmpty()) return 0;
        final Tile t = h.get().tile(pos);
        h.get().session().testAddPest(StringArgumentType.getString(c, "type"), t.x(), t.z());
        say(c, "pest added");
        return 1;
    }

    private static int put(final CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        final BlockPos pos = BlockPosArgument.getLoadedBlockPos(c, "pos");
        final Optional<WorldHost> h = host(c, pos);
        if (h.isEmpty()) return 0;
        h.get().session().testPutPlant(h.get().tile(pos), StringArgumentType.getString(c, "species"));
        say(c, "plant put");
        return 1;
    }

    private static int lure(final CommandContext<CommandSourceStack> c, final boolean set) throws CommandSyntaxException {
        final BlockPos pos = BlockPosArgument.getLoadedBlockPos(c, "pos");
        final Optional<WorldHost> h = host(c, pos);
        if (h.isEmpty()) return 0;
        h.get().testLure = set ? net.minecraft.world.phys.Vec3.atBottomCenterOf(pos.above()) : null;
        say(c, set ? "lure set" : "lure cleared");
        return 1;
    }

    private static int watch(final CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        final BlockPos pos = BlockPosArgument.getLoadedBlockPos(c, "pos");
        final Optional<WorldHost> h = host(c, pos);
        if (h.isEmpty()) return 0;
        final String key = StringArgumentType.getString(c, "key");
        final boolean ok = Watches.start(h.get(), key, IntegerArgumentType.getInteger(c, "ticks"));
        say(c, ok ? "watching " + key : "no watch for " + key);
        return ok ? 1 : 0;
    }

    private static void say(final CommandContext<CommandSourceStack> c, final String line) {
        c.getSource().sendSuccess(() -> Component.literal("trellis: " + line), false);
    }

    private static UUID actor(final CommandContext<CommandSourceStack> c) {
        final ServerPlayer p = c.getSource().getPlayer();
        return p == null ? WorldHost.CONSOLE : p.getUUID();
    }

    private static Optional<WorldHost> host(final CommandContext<CommandSourceStack> c, final BlockPos pos) {
        final Optional<WorldHost> h = WorldHost.at(c.getSource().getLevel(), pos);
        if (h.isEmpty()) say(c, "no board at " + pos.toShortString());
        return h;
    }

    private static int stake(final CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        final String why = GardeningTool.stakeProblem(c.getSource().getLevel(), BlockPosArgument.getLoadedBlockPos(c, "from"), BlockPosArgument.getLoadedBlockPos(c, "to"));
        say(c, "stake " + (why == null ? "ok" : why));
        return why == null ? 1 : 0;
    }

    private static int begin(final CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        final ServerLevel level = c.getSource().getLevel();
        final BlockPos a = BlockPosArgument.getLoadedBlockPos(c, "from");
        final BlockPos b = BlockPosArgument.getLoadedBlockPos(c, "to");
        final String why = GardeningTool.stakeProblem(level, a, b);
        if (why != null) {
            say(c, "begin refused " + why);
            return 0;
        }
        final List<String> four = List.of(StringArgumentType.getString(c, "species").trim().split("\\s+"));
        final ServerPlayer player = c.getSource().getPlayer();
        final GardenData data = TrellisData.get();
        // the four seeds are taken from the player who begins (C14), once the begin is allowed: never returned, won or failed
        final List<ItemStack> taken = new ArrayList<>();
        if (player != null && !player.getAbilities().instabuild) {
            for (final String sp : four) {
                final Optional<ItemStack> s = player.getInventory().items.stream().filter(i -> sp.equals(SeedItem.species(i)) && !i.isEmpty()).findFirst();
                if (s.isEmpty()) {
                    say(c, "begin refused trellis.refuse.begin.seeds");
                    return 0;
                }
                taken.add(s.get());
            }
        }
        final BlockPos o = new BlockPos(Math.min(a.getX(), b.getX()), a.getY(), Math.min(a.getZ(), b.getZ()));
        final String refused = WorldHost.begin(level, o, Math.abs(a.getX() - b.getX()) + 1, Math.abs(a.getZ() - b.getZ()) + 1, player, four, data);
        if (refused == null) for (final ItemStack s : taken) s.shrink(1);
        say(c, refused == null ? "begun tier " + WorldHost.at(level, o).map(h -> h.session().tier()).orElse(0) : "begin refused " + refused);
        return refused == null ? 1 : 0;
    }

    private static int act(final CommandContext<CommandSourceStack> c, final BlockPos second) throws CommandSyntaxException {
        final BlockPos pos = BlockPosArgument.getLoadedBlockPos(c, "pos");
        final Mode mode = Kinds.parse(Mode.class, StringArgumentType.getString(c, "mode"));
        final Optional<WorldHost> h = host(c, pos);
        if (h.isEmpty() || mode == null) return 0;
        final Tile t = h.get().tile(pos);
        final GardenAct act = switch (mode) {
            case BRUSH -> new GardenAct.Brush(t, h.get().tile(second == null ? pos : second));
            case TROWEL -> new GardenAct.Trowel(t, h.get().tile(second == null ? pos : second));
            default -> new GardenAct.Use(mode, t);
        };
        return outcome(c, h.get().session().act(actor(c), act));
    }

    private static int plant(final CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        final BlockPos pos = BlockPosArgument.getLoadedBlockPos(c, "pos");
        final Optional<WorldHost> h = host(c, pos);
        if (h.isEmpty()) return 0;
        return outcome(c, h.get().session().act(actor(c), new GardenAct.Plant(h.get().tile(pos), StringArgumentType.getString(c, "species"),
                BoolArgumentType.getBool(c, "bred"))));
    }

    private static int buy(final CommandContext<CommandSourceStack> c, final String mode) {
        final Purchase what = Kinds.parse(Purchase.class, StringArgumentType.getString(c, "what"));
        final List<WorldHost> all = new ArrayList<>(WorldHost.all());
        if (what == null || all.isEmpty()) return 0;
        return outcome(c, all.get(0).session().act(actor(c), new GardenAct.Buy(what, mode == null ? null : Kinds.parse(Mode.class, mode))));
    }

    /** The fist's attack on the pest nearest a position, through the entity's own damage filter (a player's attack). */
    private static int hit(final CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        final Player p = c.getSource().getPlayerOrException();
        final BlockPos pos = BlockPosArgument.getLoadedBlockPos(c, "pos");
        final var near = c.getSource().getLevel().getEntitiesOfClass(PestEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(2));
        if (near.isEmpty()) {
            say(c, "no pest near " + pos.toShortString());
            return 0;
        }
        near.get(0).hurt(c.getSource().getLevel().damageSources().playerAttack(p), 1);
        say(c, "hit");
        return 1;
    }

    private static int tick(final CommandContext<CommandSourceStack> c) {
        final int n = IntegerArgumentType.getInteger(c, "n");
        for (final WorldHost h : WorldHost.all()) for (int k = 0; k < n && !h.session().over(); k++) h.session().tick();
        say(c, "ticked " + n);
        return 1;
    }

    private static int view(final CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        final Optional<WorldHost> h = host(c, BlockPosArgument.getLoadedBlockPos(c, "pos"));
        if (h.isEmpty()) return 0;
        final GardenView v = h.get().session().view();
        final List<PestState> pests = new ArrayList<>(h.get().session().pests());
        // the live pest entities of the world, all boards: a restart must make each again exactly once
        final ServerLevel level = c.getSource().getLevel();
        int entities = 0;
        for (final var e : level.getAllEntities()) if (e instanceof PestEntity && e.isAlive()) entities++;
        say(c, "view tier " + v.tier() + " rounds " + v.rounds() + " best " + v.bestRound() + " mana " + v.mana() + " charges "
                + v.charges().stream().map(ch -> ch.available() + "/" + ch.cap()).toList() + " hand " + v.hand().size() + " pests " + pests.size()
                + " entities " + entities + " defence " + v.defence() + " over " + v.over() + " held " + h.get().held());
        for (final PestState p : pests) {
            final var e = level.getEntity(p.id());
            say(c, "view pest " + p.type() + String.format(java.util.Locale.ROOT, " at %.2f/%.2f", p.x(), p.z()) + " under " + p.under() + " eating " + p.eating()
                    + (e == null ? " no entity" : String.format(java.util.Locale.ROOT, " entity %.2f/%.2f/%.2f", e.getX(), e.getY(), e.getZ())
                    + " pathing " + (e instanceof PestEntity pe && pe.getNavigation().isInProgress())));
        }
        return 1;
    }

    private static int expire(final CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        final Optional<WorldHost> h = host(c, BlockPosArgument.getLoadedBlockPos(c, "pos"));
        if (h.isEmpty()) return 0;
        h.get().deadline = c.getSource().getLevel().getGameTime();
        say(c, "timer set to run out");
        return 1;
    }

    private static int restart(final CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        final Optional<WorldHost> h = host(c, BlockPosArgument.getLoadedBlockPos(c, "pos"));
        if (h.isEmpty()) return 0;
        final WorldHost fresh = h.get().restart(TrellisData.get());
        say(c, "restarted with " + fresh.session().pests().size() + " pests kept");
        return 1;
    }

    private static int end(final CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        final Optional<WorldHost> h = host(c, BlockPosArgument.getLoadedBlockPos(c, "pos"));
        if (h.isEmpty()) return 0;
        h.get().endNow(Kinds.EndKind.FAILED);
        say(c, "ended");
        return 1;
    }

    private static int seeds(final CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        final ServerPlayer p = c.getSource().getPlayerOrException();
        p.getInventory().add(SeedItem.of(StringArgumentType.getString(c, "species"), IntegerArgumentType.getInteger(c, "n")));
        say(c, "seeds given");
        return 1;
    }

    private static int outcome(final CommandContext<CommandSourceStack> c, final GardenAct.Outcome o) {
        say(c, o.applied() ? "applied" : "refused " + o.reason());
        return o.applied() ? 1 : 0;
    }
}
