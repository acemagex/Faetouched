package dev.acemagex.heddle.target;

import com.google.gson.JsonParser;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.Condition;
import dev.acemagex.heddle.api.FindContext;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.heddle.api.StillThere;
import dev.acemagex.heddle.api.TargetFound;
import dev.acemagex.heddle.api.TargetQuery;
import dev.acemagex.heddle.api.TargetSpec;
import dev.acemagex.heddle.api.Touched;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;

/**
 * Server rows of what needs real blocks and items (0.21.0), under the test switch: {@code /heddle test row single-block}
 * and {@code item-is}, for a bare server ({@code suite/heddle/testing/world.json}). Each answers at once with
 * {@code [heddle-test] <name> ok} or {@code [heddle-test] <name> FAIL <why>}. Internal: test only.
 */
public final class TargetRows {

    private static final Logger LOG = LogUtils.getLogger();

    private TargetRows() {
    }

    public static void register(final CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("heddle").then(Commands.literal("test")
                .then(Commands.literal("row").requires(s -> s.hasPermission(2))
                        .then(Commands.literal("single-block").executes(c -> say("single-block", c.getSource(), TargetRows::singleBlock)))
                        .then(Commands.literal("item-is").executes(c -> say("item-is", c.getSource(), TargetRows::itemIs))))));
    }

    /** Runs a row: an empty answer is a pass, else why it failed. */
    private static int say(final String row, final CommandSourceStack source, final Function<ServerLevel, Optional<String>> what) {
        Optional<String> why;
        try {
            why = what.apply(source.getServer().overworld());
        } catch (final RuntimeException ex) {
            LOG.error("Heddle: row {} threw", row, ex);
            why = Optional.of("threw " + ex);
        }
        if (why.isEmpty()) LOG.info("[heddle-test] {} ok", row);
        else LOG.info("[heddle-test] {} FAIL {}", row, why.get());
        return why.isEmpty() ? 1 : 0;
    }

    /** Two blocks side by side are two targets of {@code heddle:block}, and taking one away leaves the other. */
    private static Optional<String> singleBlock(final ServerLevel level) {
        final BlockPos left = level.getSharedSpawnPos().atY(level.getMaxBuildHeight() - 4);
        final BlockPos right = left.east();
        try {
            for (final BlockPos p : List.of(left, right)) level.setBlock(p, Blocks.IRON_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
            final TargetSpec spec = HeddleApi.targets().read(JsonParser.parseString("{\"kind\":\"heddle:block\",\"blocks\":\"minecraft:iron_block\"}").getAsJsonObject(),
                    Set.of(), HeddleApi.rules(level.registryAccess())).getOrThrow();
            final TargetFound a = find(spec, level, left);
            final TargetFound b = find(spec, level, right);
            if (!(a instanceof TargetFound.Found l) || !(b instanceof TargetFound.Found r)) return Optional.of("found " + a + " and " + b);
            if (l.target().identity().equals(r.target().identity())) return Optional.of("both are one target, " + l.target().identity().asKey());
            if (!l.target().members().equals(List.of(left)) || !r.target().members().equals(List.of(right))) {
                return Optional.of("members " + l.target().members() + " and " + r.target().members());
            }
            final TargetFound above = find(spec, level, left.above());
            if (!(above instanceof TargetFound.NotThis)) return Optional.of("the air above is " + above);
            level.setBlock(left, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            final StillThere gone = spec.stillThere(new TargetQuery(level.getServer(), l.target()));
            final StillThere kept = spec.stillThere(new TargetQuery(level.getServer(), r.target()));
            return gone == StillThere.GONE && kept == StillThere.THERE ? Optional.empty() : Optional.of("with the left one gone: " + gone + " and " + kept);
        } finally {
            for (final BlockPos p : List.of(left, right)) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    private static TargetFound find(final TargetSpec spec, final ServerLevel level, final BlockPos at) {
        return spec.find(new FindContext(level, Optional.empty(), new Touched.Block(at, Direction.UP, Vec3.atCenterOf(at))));
    }

    /** {@code item_is} by ID and by tag, on real items; an ID no item has is refused when read. */
    private static Optional<String> itemIs(final ServerLevel level) {
        final RuleContext pick = RuleContext.of(level).item(new ItemStack(Items.IRON_PICKAXE)).build();
        final RuleContext stick = RuleContext.of(level).item(new ItemStack(Items.STICK)).build();
        for (final String named : List.of("minecraft:iron_pickaxe", "#minecraft:pickaxes")) {
            final Condition rule = HeddleApi.rules(level.registryAccess()).condition(JsonParser.parseString("{\"type\":\"item_is\",\"item\":\"" + named + "\"}")).getOrThrow();
            if (!rule.test(pick).passed()) return Optional.of("an iron pickaxe is not " + named);
            if (rule.test(stick).passed()) return Optional.of("a stick is " + named);
        }
        return HeddleApi.rules(level.registryAccess()).condition(JsonParser.parseString("{\"type\":\"item_is\",\"item\":\"heddle:no_such_item\"}")).error().isPresent()
                ? Optional.empty() : Optional.of("an item nobody registered was read");
    }
}
