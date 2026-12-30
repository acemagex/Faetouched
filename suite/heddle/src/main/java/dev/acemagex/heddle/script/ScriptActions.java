package dev.acemagex.heddle.script;

import dev.acemagex.heddle.api.BreakRequest;
import dev.acemagex.heddle.api.BreakResult;
import dev.acemagex.heddle.api.Charge;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.TouchActor;
import dev.acemagex.heddle.api.TouchKind;
import dev.acemagex.heddle.api.Verdict;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import org.jetbrains.annotations.Nullable;

/**
 * {@code Heddle.actions} in server scripts (0.7.0; suite/heddle/docs/scripts-services.md): acting on the world as a player, the
 * same way Java does it ({@code HeddleApi.actions()}). KubeJS turns {@code [x, y, z]} into a position, a string into an
 * ID and a name into an enum constant. Server thread.
 */
public final class ScriptActions {

    private static final Set<String> OPTIONS = Set.of("anyTool", "anyDistance", "maxHardness", "collectDrops");

    /** May this player's action of this kind touch this block, for this asker? */
    public Verdict mayTouch(final ServerPlayer player, final BlockPos pos, final TouchKind kind, final ResourceLocation asker) {
        Objects.requireNonNull(player, "player");
        return HeddleApi.actions().mayTouch(new TouchActor.Player(player), player.serverLevel(), pos, kind, asker);
    }

    /** Breaks a block as the player, with the tool in their main hand, refusing what the player could not break. */
    public BreakResult breakBlock(final ServerPlayer player, final BlockPos pos, final ResourceLocation cause) {
        return HeddleApi.actions().breakBlock(player, pos, BreakRequest.of(cause));
    }

    /**
     * As above, with options: {@code anyTool}, {@code anyDistance}, {@code collectDrops} (true to turn on, false or left
     * out for off; any other value throws) and {@code maxHardness} (a number). Another key throws, naming the allowed ones.
     */
    public BreakResult breakBlock(final ServerPlayer player, final BlockPos pos, final ResourceLocation cause, @Nullable final Map<String, Object> options) {
        BreakRequest request = BreakRequest.of(cause);
        if (options != null) {
            for (final Map.Entry<String, Object> e : options.entrySet()) {
                if (!OPTIONS.contains(e.getKey())) throw new IllegalArgumentException("Heddle.actions.breakBlock: unknown option " + e.getKey() + " (allowed: anyTool, anyDistance, maxHardness, collectDrops)");
            }
            if (flag(options, "anyTool")) request = request.anyTool();
            if (flag(options, "anyDistance")) request = request.anyDistance();
            if (flag(options, "collectDrops")) request = request.collectDrops();
            final Object hardness = options.get("maxHardness");
            if (hardness instanceof Number n) request = request.maxHardness(n.floatValue());
            else if (hardness != null) throw new IllegalArgumentException("Heddle.actions.breakBlock: maxHardness must be a number, not " + hardness);
        }
        return HeddleApi.actions().breakBlock(player, pos, request);
    }

    /**
     * Takes a cost from the tool in that hand through its ordinary damage, refusing one that would break it (or that
     * the coming break of {@code breakingNext} would); {@code simulate} only answers.
     */
    public Charge charge(final ServerPlayer player, final InteractionHand hand, final int amount, @Nullable final BlockPos breakingNext, final boolean simulate) {
        return HeddleApi.actions().charge(player, hand, amount, breakingNext, simulate);
    }

    /** A switch: true or false (left out is false); any other value throws, so 'false' never reads as on. */
    private static boolean flag(final Map<String, Object> options, final String key) {
        final Object o = options.get(key);
        if (o == null) return false;
        if (o instanceof Boolean b) return b;
        throw new IllegalArgumentException("Heddle.actions.breakBlock: " + key + " must be true or false, not " + o);
    }
}
