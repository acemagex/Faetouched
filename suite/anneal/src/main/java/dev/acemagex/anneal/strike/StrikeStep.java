package dev.acemagex.anneal.strike;

import com.google.gson.JsonObject;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.acemagex.anneal.data.Strict;
import dev.acemagex.anneal.piece.Reading;
import dev.acemagex.anneal.rules.Piece.Blow;
import dev.acemagex.anneal.station.AnnealSounds;
import dev.acemagex.anneal.station.AnvilEntity;
import dev.acemagex.anneal.station.AnvilEntity.Landed;
import dev.acemagex.anneal.station.StationBlock;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.stint.api.OnFail;
import dev.acemagex.stint.api.StepAct;
import dev.acemagex.stint.api.StepContext;
import dev.acemagex.stint.api.StepFormat;
import dev.acemagex.stint.api.StepSettings;
import dev.acemagex.stint.api.StepType;
import dev.acemagex.stint.api.marks.MarkPlan;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * {@code anneal:strike}: the smith strikes the piece on the anvil, one blow a press, for as long as they stay. It passes when
 * the piece is finished, lifted off or left lying, with the share of this visit's blows that were good, and fails the stint
 * only when the piece is lost. The piece, not the step, holds what was done to it.
 */
public final class StrikeStep implements StepType<StrikeStep.Settings, StrikeStep.State, StrikeStep.Act> {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("anneal", "strike");

    /** @param interval the fewest ticks between two blows; one sooner does nothing */
    public record Settings(int interval) {
        static final Codec<Settings> CODEC = RecordCodecBuilder.create(i -> i.group(
                Strict.whole(1, 100).optionalFieldOf("interval", 5).forGetter(Settings::interval)).apply(i, Settings::new));
    }

    /** This visit's blows, and how many of them were good. */
    public record State(int blows, int good) {
        static final Codec<State> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.intRange(0, Integer.MAX_VALUE).optionalFieldOf("blows", 0).forGetter(State::blows),
                Codec.intRange(0, Integer.MAX_VALUE).optionalFieldOf("good", 0).forGetter(State::good)).apply(i, State::new));

        State struck(final boolean well) {
            return new State(blows + 1, well ? good + 1 : good);
        }
    }

    /**
     * The server's own, from {@link Visits}: never sent by a client.
     *
     * @param done the smith is done here; else it is a blow
     * @param at   where on the plate the blow fell, in its own frame; empty for a piece that takes one anywhere
     */
    public record Act(boolean done, Optional<Vec3> at) {
        public static final Act DONE = new Act(true, Optional.empty());
        public static final Act BLOW = new Act(false, Optional.empty());

        public static Act on(final Vec3 at) {
            return new Act(false, Optional.of(at));
        }
    }

    private static final StepFormat<State> STATE = StepFormat.of(State.CODEC, () -> new State(0, 0));
    private static final StreamCodec<RegistryFriendlyByteBuf, Act> NO_WIRE = StreamCodec.of(
            (buf, a) -> { throw new UnsupportedOperationException("anneal:strike's acts are the server's own, never sent"); },
            buf -> { throw new UnsupportedOperationException("anneal:strike takes no act from a client"); });

    @Override
    public DataResult<Settings> settings(final StepSettings in) {
        final JsonObject json = in.json();
        for (final String key : json.keySet()) {
            if (!key.equals("interval")) return DataResult.error(() -> "anneal:strike: unknown setting \"" + key + "\" (the one setting is interval)");
        }
        return Settings.CODEC.parse(JsonOps.INSTANCE, json).mapError(why -> "anneal:strike: " + why);
    }

    @Override
    public StepFormat<State> state() {
        return STATE;
    }

    @Override
    public StreamCodec<RegistryFriendlyByteBuf, Act> acts() {
        return NO_WIRE;
    }

    @Override
    public Class<Act> actType() {
        return Act.class;
    }

    @Override
    public Set<OnFail> offers() {
        return EnumSet.of(OnFail.COUNT_AS_MISSED, OnFail.FAIL_STINT);
    }

    /** Taken up on an anvil with nothing to strike (Stint's own mark was used on it): over at once, so it holds nobody's anvil. */
    @Override
    public void begin(final StepContext<Settings, State> ctx) {
        if (anvil(ctx).flatMap(AnvilEntity::reading).filter(r -> !r.now().forged(r.work().shaping())).isEmpty()) ctx.passUnscored();
    }

    @Override
    public void act(final StepAct<Settings, State, Act> act) {
        final StepContext<Settings, State> ctx = act.ctx();
        final Optional<AnvilEntity> anvil = anvil(ctx);
        final Optional<ServerPlayer> smith = ctx.player();
        if (act.act().done() || anvil.isEmpty() || smith.isEmpty()) {
            over(ctx);
            return;
        }
        if (!anvil.get().ready(ctx.settings().interval())) return;
        final Optional<Landed> landed = anvil.get().strike(smith.get(), act.act().at());
        if (landed.isEmpty()) {
            over(ctx);
            return;
        }
        ctx.state(ctx.state().struck(landed.get().blow().good()));
        ctx.touch();
        show(ctx.level(), anvil.get().getBlockPos(), smith.get(), landed.get());
        if (landed.get().blow().lost()) ctx.failStint(lost(landed.get().blow()));
        else if (landed.get().blow() == Blow.FINISHED || landed.get().blow() == Blow.FORGED) over(ctx);
    }

    /** The smith walked off, stood idle, died or left the world: the visit is over, and the piece lies there as it is. */
    @Override
    public void left(final StepContext<Settings, State> ctx) {
        over(ctx);
    }

    private static void over(final StepContext<Settings, State> ctx) {
        final State s = ctx.state();
        if (s.blows() == 0) ctx.passUnscored();
        else ctx.pass((double) s.good() / s.blows());
    }

    private static Optional<AnvilEntity> anvil(final StepContext<Settings, State> ctx) {
        return ctx.record().identity().id() instanceof TargetId.AtBlock at && ctx.level().getBlockEntity(at.pos()) instanceof AnvilEntity anvil
                ? Optional.of(anvil) : Optional.empty();
    }

    private static Component lost(final Blow blow) {
        return Component.translatable(blow == Blow.CRUMBLED ? "anneal.lost.crumbled" : "anneal.lost.broken").withStyle(ChatFormatting.RED);
    }

    /** The name of what a piece becomes. */
    private static Component made(final Reading r) {
        return r.work().result().item().getDescription();
    }

    private static Component goesOn(final Reading next) {
        final String key = next.band().works() ? "anneal.strike.goes_on" : "anneal.strike.goes_on.cold";
        final Component name = made(next);
        return next.withDangers(Component.translatable(key, name), Component.translatable(key + ".cut", name));
    }

    /** What a blow sounds and looks like, and its word to the smith. */
    private static void show(final ServerLevel level, final BlockPos pos, final ServerPlayer smith, final Landed l) {
        final Reading r = l.struck();
        final double x = pos.getX() + 0.5;
        final double y = pos.getY() + 1.1 + r.work().plate().map(p -> p.stake().height()).orElse(0.0);
        final double z = pos.getZ() + 0.5;
        switch (l.blow()) {
            case SHAPED, FORGED, FINISHED -> {
                final double heat = r.metal().glow(r.now().degrees());
                AnnealSounds.play(level, pos, l.did().isPresent() ? AnnealSounds.SHEET_HIT : AnnealSounds.STRIKE_HOT, 0.7f, (float) (0.6 + 0.6 * heat));
                if (l.did().filter(MarkPlan.Did.MARK_DONE::equals).isPresent()) AnnealSounds.play(level, pos, AnnealSounds.MARK_DONE, 0.6f, 1);
                level.sendParticles(ParticleTypes.LAVA, x, y, z, 2 + (int) (6 * heat), 0.1, 0.02, 0.1, 0);
                if (l.blow() == Blow.FINISHED) {
                    AnnealSounds.play(level, pos, l.did().isPresent() ? AnnealSounds.PLATE_DONE : AnnealSounds.FINISHED, 1, 1);
                    // the next piece is warned of already: its dangers are in this line
                    StationBlock.say(smith, l.next().map(StrikeStep::goesOn).orElseGet(() -> Component.translatable("anneal.strike.finished", r.work().result().item().getDescription(), l.after().forgingWord())));
                } else if (l.blow() == Blow.FORGED) {
                    AnnealSounds.play(level, pos, AnnealSounds.FINISHED, 1, 1);
                    StationBlock.say(smith, withWord(Component.translatable("anneal.strike.forged"), l.after()));
                } else {
                    // the piece as the blow left it: a colour gone too cold is said before the next blow cracks it
                    final Reading after = l.after();
                    if (!after.band().works()) StationBlock.say(smith, withWord(Component.translatable("anneal.strike.gone_cold").withStyle(ChatFormatting.GOLD), after));
                    else StationBlock.say(smith, after.danger().orElseGet(() -> shaped(after, made(after))));
                }
            }
            case ASTRAY -> {
                AnnealSounds.play(level, pos, AnnealSounds.SHEET_DENT, 0.7f, 1);
                final String key = !l.after().band().works() ? "anneal.strike.gone_cold" : switch (l.did().orElse(MarkPlan.Did.BESIDE)) {
                    case DENT -> "anneal.plate.dent";
                    case NOT_ITS_TURN -> "anneal.plate.not_yet";
                    default -> "anneal.plate.beside";
                };
                StationBlock.say(smith, withWord(Component.translatable(key).withStyle(ChatFormatting.GOLD), l.after()));
            }
            case CRACKED -> {
                AnnealSounds.play(level, pos, AnnealSounds.STRIKE_COLD, 1, 1);
                level.sendParticles(ParticleTypes.CRIT, x, y, z, 5, 0.15, 0.02, 0.15, 0.1);
                final boolean near = l.after().now().cracks() >= r.work().shaping().crack().warn();
                final boolean hot = r.metal().tooHot(r.now().degrees());
                final String why = hot ? (near ? "anneal.strike.cracked_hot.near" : "anneal.strike.cracked_hot") : (near ? "anneal.strike.cracked.near" : "anneal.strike.cracked");
                final MutableComponent line = Component.translatable(why, l.after().now().cracks(), r.work().shaping().crack().most())
                        .withStyle(near ? ChatFormatting.RED : ChatFormatting.GOLD);
                StationBlock.say(smith, withWord(line, l.after()));
            }
            case BROKEN, CRUMBLED -> {
                AnnealSounds.play(level, pos, AnnealSounds.RUINED, 1, l.blow() == Blow.BROKEN ? 1 : 0.7f);
                level.sendParticles(ParticleTypes.LARGE_SMOKE, x, y, z, 10, 0.2, 0.05, 0.2, 0.02);
                StationBlock.say(smith, lost(l.blow()));
            }
        }
    }

    /**
     * What a good blow says that did not finish the piece. For a bar, what it becomes and how far it has come. A plate shows that itself by its
     * rings, so its line is empty, which takes away what the blow before it said; once it is in shape, what is left to do.
     */
    static Component shaped(final Reading r, final Component made) {
        final int blows = r.work().shaping().blows();
        if (r.work().plate().isEmpty()) return Component.translatable("anneal.strike.shaped", made, r.now().blows(), blows);
        return r.now().blows() < blows ? Component.empty() : Component.translatable("anneal.plate.dents_left");
    }

    /** A blow's own line, and after it the danger of burning, where there is one: a metal may burn too hot to be worked, or be spent. */
    private static Component withWord(final MutableComponent line, final Reading after) {
        after.burnWord().ifPresent(danger -> line.append(". ").append(danger));
        return line;
    }
}
