package dev.acemagex.handandhearth.vessel;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.DataResult;
import dev.acemagex.heddle.api.Quantity;
import dev.acemagex.heddle.api.QuantityType;
import dev.acemagex.heddle.api.RegisterHeddleEvent;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.heddle.api.RuleReader;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;

/** {@code handandhearth:lid}: 1 at a vessel whose lid is on it, 0 anywhere else. A vessel's station takes its readings at the vessel itself. */
public record Lid(JsonElement source) implements Quantity {

    public static void register(final RegisterHeddleEvent e) {
        e.quantity(ResourceLocation.fromNamespaceAndPath("handandhearth", "lid"), new QuantityType() {
            @Override
            public DataResult<Quantity> parse(final JsonObject settings, final RuleReader reader) {
                return settings.keySet().stream().filter(k -> !RuleReader.reserved(k)).findFirst()
                        .<DataResult<Quantity>>map(k -> DataResult.error(() -> "unknown key \"" + k + "\"; it takes no settings")).orElseGet(() -> DataResult.success(new Lid(settings)));
            }

            @Override
            public boolean answersOnClient(final JsonObject settings) {
                return true;
            }
        });
    }

    @Override
    public double value(final RuleContext at) {
        final Optional<BlockState> is = at.block().or(() -> at.position().map(at.level()::getBlockState));
        return is.filter(s -> s.getBlock() instanceof VesselBlock && s.getValue(VesselBlock.LID)).isPresent() ? 1 : 0;
    }

    @Override
    public boolean answersOnClient() {
        return true;
    }
}
