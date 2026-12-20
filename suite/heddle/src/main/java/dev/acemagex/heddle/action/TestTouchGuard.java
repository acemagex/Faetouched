package dev.acemagex.heddle.action;

import dev.acemagex.heddle.api.TouchGuard;
import dev.acemagex.heddle.api.TouchQuery;
import dev.acemagex.heddle.api.Verdict;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * The touch guard {@code heddle:test_guard}, registered only under the test switch ({@code -Dheddle.test=true} or {@code /heddle test on}) for the test world's H14
 * (suite/heddle/docs/testing.md): it refuses one position for one asker, both set by the row, and passes everything
 * else; with nothing set it passes all. Since 0.9.0 (H2, the test world's H19) it also guards the positions in
 * {@link #guarded}, as a stint guards a vein: every GAME question there is refused, and a SUITE one is refused unless its
 * asker is {@link #HARVEST}; and it notes every question asked at a guarded position in {@link #asked}. Internal.
 */
public final class TestTouchGuard implements TouchGuard {

    /** The position refused, or null. */
    public static volatile BlockPos refusePos;
    /** The asker refused there, or null. */
    public static volatile ResourceLocation refuseAsker;
    /** Positions guarded as a vein is (0.9.0). */
    public static final java.util.Set<BlockPos> guarded = java.util.concurrent.ConcurrentHashMap.newKeySet();
    /** The one asker a guarded position lets through, as a stint's own harvest. */
    public static final ResourceLocation HARVEST = ResourceLocation.fromNamespaceAndPath("heddle", "test_harvest");
    /** Every question asked at a guarded position: "origin kind asker placing-block-or-none". */
    public static final java.util.List<String> asked = java.util.Collections.synchronizedList(new java.util.ArrayList<>());

    @Override
    public Verdict mayTouch(final TouchQuery query) {
        final BlockPos pos = refusePos;
        final ResourceLocation asker = refuseAsker;
        if (pos != null && asker != null && pos.equals(query.pos()) && asker.equals(query.asker())) {
            return Verdict.no(Component.literal("refused by the test guard"));
        }
        if (guarded.contains(query.pos())) {
            asked.add(query.origin() + " " + query.kind() + " " + query.asker() + " "
                    + query.placing().map(s -> net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString()).orElse("none"));
            if (query.origin() == dev.acemagex.heddle.api.TouchOrigin.SUITE && HARVEST.equals(query.asker())) return Verdict.yes();
            return Verdict.no(Component.literal("guarded by the test guard"));
        }
        return Verdict.yes();
    }
}
