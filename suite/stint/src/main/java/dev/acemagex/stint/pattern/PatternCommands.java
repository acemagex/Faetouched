package dev.acemagex.stint.pattern;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.acemagex.heddle.api.CellGrid;
import dev.acemagex.heddle.api.CellMask;
import dev.acemagex.heddle.api.Touched;
import dev.acemagex.stint.Stint;
import dev.acemagex.stint.api.StintApi;
import dev.acemagex.stint.api.StintEndReason;
import dev.acemagex.stint.api.StintStart;
import dev.acemagex.stint.work.Workpiece;
import dev.acemagex.stint.work.WorkpiecesImpl;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * {@code /stint pattern} (docs/api-sketch-patterns.md, 7.3), at permission level {@link PatternServer#LEVEL}:
 * {@code place [log]}, {@code save [<id>] [overwrite]}, {@code load <id>}, {@code list}, {@code remove [discard]}. Save,
 * load and remove work on the editor nearest the sender. Each returns 1 done, 0 not (list: how many).
 */
public final class PatternCommands {

    private PatternCommands() {
    }

    static void register(final CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("stint").requires(s -> s.hasPermission(2)).then(Commands.literal("pattern").requires(s -> s.hasPermission(PatternServer.LEVEL))
                .then(Commands.literal("place").executes(c -> place(c, false)).then(Commands.literal("log").executes(c -> place(c, true))))
                .then(Commands.literal("save").executes(c -> save(c, Optional.empty(), false))
                        // with no name the word is still the word, never a pattern called "overwrite"
                        .then(Commands.literal("overwrite").executes(c -> save(c, Optional.empty(), true)))
                        .then(id().executes(c -> save(c, Optional.of(named(c)), false))
                                .then(Commands.literal("overwrite").executes(c -> save(c, Optional.of(named(c)), true)))))
                .then(Commands.literal("load").then(id().executes(PatternCommands::load)))
                .then(Commands.literal("list").executes(PatternCommands::list))
                .then(Commands.literal("remove").executes(c -> remove(c, false)).then(Commands.literal("discard").executes(c -> remove(c, true))))));
        if (Stint.TEST) {
            d.register(Commands.literal("stint").requires(s -> s.hasPermission(2)).then(Commands.literal("test").then(Commands.literal("pattern").then(id().executes(PatternCommands::carve)))));
        }
    }

    /** {@code /stint test pattern <id>}, under the test switch: a whole log two blocks tall ahead, its carve begun. */
    private static int carve(final CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        final ServerPlayer player = c.getSource().getPlayerOrException();
        final ServerLevel level = player.serverLevel();
        final ResourceLocation id = named(c);
        if (Patterns.get(id).isEmpty()) return no(c, Component.translatable("stint.pattern.unknown", id.toString()));
        // before anything is placed: the log of a start refused for this would only stand there (B-216)
        if (player.gameMode.getGameModeForPlayer() != GameType.SURVIVAL) return no(c, Component.translatable("stint.pattern.test.survival"));
        final BlockPos pos = player.blockPosition().relative(player.getDirection(), 2);
        for (final BlockPos p : new BlockPos[] {pos, pos.above()}) {
            if (!level.isLoaded(p) || !level.getBlockState(p).canBeReplaced() && !Workpiece.is(level.getBlockState(p))) return no(c, Component.translatable("stint.pattern.place.no_room"));
        }
        // one left from an earlier try goes with its stint; by the engine, since the game puts a command given inside a
        // command off until that one is done, and the reset would end the stint begun below
        Stint.engine().file().at(level.dimension(), pos).ifPresent(r -> Stint.engine().end(r, StintEndReason.RESET_BY_COMMAND, Optional.empty(), Optional.of(player)));
        if (!WorkpiecesImpl.INSTANCE.placeTall(level, pos, Optional.of(id))) return no(c, Component.translatable("stint.pattern.place.no_room"));
        final StintStart s = StintApi.stints().begin(player, TEST_TARGET, new Touched.Block(pos, player.getDirection().getOpposite(), Vec3.atCenterOf(pos)));
        if (!(s instanceof StintStart.Begun)) {
            // either block of it takes the other
            level.removeBlock(pos, false);
            return no(c, s instanceof StintStart.Refused r ? r.reason() : Component.translatable("stint.pattern.test.not_begun"));
        }
        c.getSource().sendSuccess(() -> Component.literal("stint test: carve " + id), false);
        return 1;
    }

    /** The test target file of a tall workpiece, its guide the pattern the workpiece names. */
    public static final ResourceLocation TEST_TARGET = ResourceLocation.fromNamespaceAndPath("stint", "test/pattern");

    public static RequiredArgumentBuilder<CommandSourceStack, ResourceLocation> id() {
        return Commands.argument("id", ResourceLocationArgument.id()).suggests((c, b) -> SharedSuggestionProvider.suggestResource(Patterns.all().keySet(), b));
    }

    /**
     * The ID typed, a bare name given the config's namespace. The game reads a bare name as {@code minecraft:}, where no
     * pattern belongs, so that namespace stands for none.
     */
    public static ResourceLocation named(final CommandContext<CommandSourceStack> c) {
        final ResourceLocation id = ResourceLocationArgument.getId(c, "id");
        final String own = PatternConfig.namespace();
        if (!id.getNamespace().equals(ResourceLocation.DEFAULT_NAMESPACE) || !ResourceLocation.isValidNamespace(own) || own.isEmpty()) return id;
        return ResourceLocation.fromNamespaceAndPath(own, id.getPath());
    }

    private static int no(final CommandContext<CommandSourceStack> c, final Component why) {
        c.getSource().sendFailure(why);
        return 0;
    }

    private static int place(final CommandContext<CommandSourceStack> c, final boolean log) throws CommandSyntaxException {
        final ServerPlayer player = c.getSource().getPlayerOrException();
        final ServerLevel level = player.serverLevel();
        final Direction ahead = player.getDirection();
        final BlockPos pos = player.blockPosition().relative(ahead, 2);
        if (!level.isLoaded(pos) || !level.getBlockState(pos).canBeReplaced() || !level.getBlockState(pos.above()).canBeReplaced()) {
            return no(c, Component.translatable("stint.pattern.place.no_room"));
        }
        if (!level.setBlock(pos, PatternEditor.state(), Block.UPDATE_ALL)) return no(c, Component.translatable("stint.pattern.place.no_room"));
        final CellMask first = log ? CellGrid.full(Size.RESOLUTION, Size.LOG.nx(), Size.LOG.ny(), Size.LOG.nz()).mask() : Size.LOG.mask(IntList.of());
        PatternEditor.at(level, pos).ifPresent(e -> e.begin(first));
        PacketDistributor.sendToPlayer(player, new PatternPayloads.Open(pos));
        c.getSource().sendSuccess(() -> Component.translatable("stint.pattern.place.done"), false);
        return 1;
    }

    private static int withNearest(final CommandContext<CommandSourceStack> c, final Function<PatternEditor.Entity, Integer> then) {
        final Optional<PatternEditor.Entity> e = PatternServer.nearest(c.getSource().getLevel(), c.getSource().getPosition());
        return e.isEmpty() ? no(c, Component.translatable("stint.pattern.none_near")) : then.apply(e.get());
    }

    private static int save(final CommandContext<CommandSourceStack> c, final Optional<ResourceLocation> as, final boolean overwrite) {
        return withNearest(c, e -> {
            final Optional<ResourceLocation> id = as.or(e::name);
            if (id.isEmpty()) return no(c, Component.translatable("stint.pattern.save.no_name"));
            if (id.get().getNamespace().equals(ResourceLocation.DEFAULT_NAMESPACE)) return no(c, Component.translatable("stint.pattern.save.no_namespace", id.get().getPath()));
            final Patterns.Saved saved;
            try {
                saved = Patterns.save(PatternConfig.path(), id.get(), e.cells(), e.others(), overwrite || e.name().equals(id));
            } catch (final Patterns.Refused ex) {
                return no(c, ex.exists ? Component.translatable("stint.pattern.save.exists", id.get().toString()) : Component.translatable("stint.pattern.save.refused", ex.getMessage()));
            }
            e.named(id.get(), Patterns.get(id.get()).map(PatternFile::others).orElse(Map.of()));
            c.getSource().sendSuccess(() -> Component.translatable("stint.pattern.save.done", id.get().toString(), saved.file().toString()), true);
            if (saved.pieces() > 1) c.getSource().sendSuccess(() -> Component.translatable("stint.pattern.save.pieces", saved.pieces()), false);
            if (PatternConfig.folder().equals(PatternConfig.DEFAULT_FOLDER) && !ModList.get().isLoaded("kubejs")) {
                c.getSource().sendSuccess(() -> Component.translatable("stint.pattern.save.unloaded", PatternConfig.DEFAULT_FOLDER), false);
            }
            return 1;
        });
    }

    private static int load(final CommandContext<CommandSourceStack> c) {
        final ResourceLocation id = named(c);
        final Optional<PatternFile> p = Patterns.get(id);
        if (p.isEmpty()) return no(c, Component.translatable("stint.pattern.unknown", id.toString()));
        return withNearest(c, e -> {
            e.open(id, p.get());
            c.getSource().sendSuccess(() -> Component.translatable("stint.pattern.load.done", id.toString()), false);
            return 1;
        });
    }

    private static int list(final CommandContext<CommandSourceStack> c) {
        final Map<ResourceLocation, PatternFile> all = Patterns.all();
        c.getSource().sendSuccess(() -> Component.translatable("stint.pattern.list", all.size()), false);
        all.forEach((id, p) -> c.getSource().sendSuccess(() -> Component.translatable("stint.pattern.list.one", id.toString(), p.cells().count()), false));
        return all.size();
    }

    private static int remove(final CommandContext<CommandSourceStack> c, final boolean discard) {
        return withNearest(c, e -> {
            if (e.unsaved() && !discard) return no(c, Component.translatable("stint.pattern.remove.unsaved"));
            c.getSource().getLevel().removeBlock(e.getBlockPos(), false);
            c.getSource().sendSuccess(() -> Component.translatable("stint.pattern.remove.done"), false);
            return 1;
        });
    }
}
