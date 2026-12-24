package dev.acemagex.pollard.tree;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import dev.acemagex.heddle.api.Outcome;
import dev.acemagex.heddle.api.Outputs;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.heddle.api.RuleReader;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.pollard.rules.Toward;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * {@code pollard:fell}: fells the tree the question is about (its target, else the trunk at its position) one way:
 * {@code "toward"} is {@code north}, {@code east}, {@code south}, {@code west}, {@code lean} (where it leans; the default)
 * or {@code away} (the way the player faces). Where no tree stands nothing happens.
 */
public record FellOutcome(Toward toward, JsonElement source) implements Outcome {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("pollard", "fell");

    public static DataResult<Outcome> parse(final JsonObject settings, final RuleReader reader) {
        for (final String key : settings.keySet()) {
            if (!key.equals("type") && !key.equals("toward")) return DataResult.error(() -> "unknown key \"" + key + "\" (this outcome reads toward)");
        }
        final JsonElement toward = settings.get("toward");
        return (toward == null ? DataResult.success(Toward.LEAN) : Toward.CODEC.parse(JsonOps.INSTANCE, toward)).map(t -> new FellOutcome(t, settings));
    }

    @Override
    public void apply(final RuleContext ctx, final Outputs outputs) {
        if (!(ctx.level() instanceof ServerLevel level)) return;
        final Optional<BlockPos> at = ctx.target().<BlockPos>flatMap(t -> t.identity().id() instanceof TargetId.AtBlock b ? Optional.of(b.pos()) : Optional.empty()).or(ctx::position);
        final ServerPlayer actor = ctx.actor().orElse(null) instanceof ServerPlayer p ? p : null;
        at.flatMap(pos -> Trunk.touched(level, pos)).ifPresent(tree -> {
            final Direction way = toward.from(tree.lean(), actor == null ? null : actor.getDirection());
            Felling.fell(tree, way, actor, ID).ifPresent(why -> {
                if (actor != null) actor.displayClientMessage(why, true);
            });
        });
    }
}
