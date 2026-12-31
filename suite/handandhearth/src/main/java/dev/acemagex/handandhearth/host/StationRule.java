package dev.acemagex.handandhearth.host;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.handandhearth.rules.Amount;
import dev.acemagex.heddle.api.Condition;
import dev.acemagex.heddle.api.RegisterHeddleEvent;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.heddle.api.RuleReader;
import dev.acemagex.heddle.api.Verdict;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * {@code handandhearth:station}: whether a station of this ID stands there, holds so much, and has a place free. For whoever looks
 * for one, such as a creature that lays its eggs in a frame (docs/surface.md, "A Station in a Rule").
 */
public record StationRule(JsonElement source, Settings asks) implements Condition {

    /**
     * What a rule asks.
     *
     * @param below how many blocks under the place that is asked about it stands: who looks along the ground is told of the block over it
     * @param pool  a pool that must hold at least {@code least}
     * @param free  whether one of its places must be free
     */
    record Settings(ResourceLocation station, int below, Optional<String> pool, double least, boolean free) {

        private static final Set<String> KEYS = Set.of("station", "below", "pool", "least", "free");

        private static final Codec<Settings> CODEC = RecordCodecBuilder.<Settings>create(i -> i.group(
                ResourceLocation.CODEC.fieldOf("station").forGetter(Settings::station),
                Codec.intRange(0, 16).optionalFieldOf("below", 0).forGetter(Settings::below),
                Codec.STRING.optionalFieldOf("pool").forGetter(Settings::pool),
                Codec.doubleRange(0, 1e9).optionalFieldOf("least", 0.0).forGetter(Settings::least),
                Codec.BOOL.optionalFieldOf("free", false).forGetter(Settings::free)
        ).apply(i, Settings::new)).validate(s -> s.least() > 0 == s.pool().isPresent() ? DataResult.success(s) : DataResult.error(() -> "\"pool\" and \"least\" go together, and \"least\" is more than 0"));

        static DataResult<Settings> read(final JsonObject json) {
            return json.keySet().stream().filter(k -> !RuleReader.reserved(k) && !KEYS.contains(k)).findFirst()
                    .<DataResult<Settings>>map(k -> DataResult.error(() -> "unknown key \"" + k + "\"")).orElseGet(() -> CODEC.parse(JsonOps.INSTANCE, json));
        }
    }

    public static void register(final RegisterHeddleEvent e) {
        e.condition(ResourceLocation.fromNamespaceAndPath("handandhearth", "station"), (settings, reader) -> Settings.read(settings).map(s -> new StationRule(settings, s)));
    }

    /** The block's ID first: whoever looks for a place asks about hundreds that are none. No chunk is loaded for it. */
    @Override
    public Verdict test(final RuleContext ctx) {
        final BlockPos at = ctx.position().map(p -> p.below(asks.below())).orElse(null);
        if (at == null || !(ctx.level() instanceof final ServerLevel level)) return no("there is no place to look at");
        final LevelChunk chunk = level.getChunkSource().getChunkNow(at.getX() >> 4, at.getZ() >> 4);
        if (chunk == null || !chunk.getBlockState(at).getBlockHolder().is(asks.station()) || !(chunk.getBlockEntity(at) instanceof final HostEntity here)) return no("no " + asks.station() + " stands there");
        here.glance();
        if (asks.pool().isPresent() && here.in(asks.pool().get()) < asks.least() * Amount.ONE) return no("it holds too little of " + asks.pool().get());
        return !asks.free() || here.anyFree() ? Verdict.yes() : no("no place in it is free");
    }

    private static Verdict no(final String why) {
        return Verdict.no(Component.literal(why));
    }
}
