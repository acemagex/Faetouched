package dev.acemagex.pollard.tree;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.heddle.api.Outcome;
import dev.acemagex.heddle.api.Outputs;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.heddle.api.RuleReader;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.pollard.rules.Keys;
import dev.acemagex.pollard.rules.Soundness;
import dev.acemagex.pollard.rules.Toward;
import dev.acemagex.pollard.rules.Worked;
import dev.acemagex.stint.api.StintApi;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * {@code pollard:fell}: fells the tree the question is about (its target, else the trunk at its position) one way:
 * {@code "toward"} is {@code north}, {@code east}, {@code south}, {@code west}, {@code lean} (where it leans; the default),
 * {@code away} (the way the player faces) or {@code aimed} (what the notch and the hinge of its stint make of its lean).
 * With {@code "log": true} its stem is left lying to be worked up; else all its wood drops, as when it is chopped. Where no
 * tree stands nothing happens. Where the tree may not be felled it stands, and so does the stint that pays with it.
 */
public record FellOutcome(Toward toward, boolean lies, JsonElement source) implements Outcome {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("pollard", "fell");

    private static final Set<String> KEYS = Set.of("type", "toward", "log");

    private record Settings(Toward toward, boolean log) {
        private static final Codec<Settings> CODEC = RecordCodecBuilder.create(i -> i.group(
                Toward.CODEC.optionalFieldOf("toward", Toward.LEAN).forGetter(Settings::toward),
                Codec.BOOL.optionalFieldOf("log", false).forGetter(Settings::log)).apply(i, Settings::new));
    }

    public static DataResult<Outcome> parse(final JsonObject settings, final RuleReader reader) {
        return Keys.read(settings, KEYS, Settings.CODEC).map(s -> new FellOutcome(s.toward(), s.log(), settings));
    }

    @Override
    public void apply(final RuleContext ctx, final Outputs outputs) {
        if (!(ctx.level() instanceof ServerLevel level)) return;
        final Optional<BlockPos> at = ctx.target().<BlockPos>flatMap(t -> t.identity().id() instanceof TargetId.AtBlock b ? Optional.of(b.pos()) : Optional.empty()).or(ctx::position);
        final ServerPlayer actor = ctx.actor().orElse(null) instanceof ServerPlayer p ? p : null;
        at.flatMap(pos -> Trunk.touched(level, pos)).ifPresent(tree -> {
            final Optional<Worked> worked = ctx.target().flatMap(t -> StintApi.records(level.getServer()).get(t.identity())).map(Worked::of);
            final Direction way = worked.filter(w -> toward == Toward.AIMED).map(w -> w.falls(tree.lean()))
                    .orElseGet(() -> toward.from(tree.lean(), actor == null ? null : actor.getDirection()));
            final Optional<Component> refused = Felling.fell(tree, way, lies, actor, ID, worked.orElse(Worked.NOTHING));
            if (refused.isPresent()) ctx.target().ifPresent(t -> StintApi.stints().unpaid(t.identity()));
            if (actor != null) refused.or(() -> worked.map(FellOutcome::told)).ifPresent(says -> actor.displayClientMessage(says, true));
        });
    }

    /** What the one who felled it hears of its wood, and why it is no better. */
    private static Component told(final Worked worked) {
        return Component.translatable(switch (Soundness.of(worked)) {
            case PLAIN -> "pollard.fell.plain";
            case SOUND -> "pollard.fell.sound";
            case CLEAR -> "pollard.fell.clear";
        });
    }
}
