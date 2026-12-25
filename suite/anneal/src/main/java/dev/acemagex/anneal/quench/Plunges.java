package dev.acemagex.anneal.quench;

import dev.acemagex.anneal.piece.Reading;
import dev.acemagex.anneal.rules.Bath;
import dev.acemagex.anneal.rules.Piece;
import dev.acemagex.anneal.station.AnnealSounds;
import dev.acemagex.anneal.station.QuenchTroughBlock;
import dev.acemagex.anneal.station.StationBlock;
import dev.acemagex.anneal.station.TroughEntity;
import dev.acemagex.anneal.station.Visit;
import dev.acemagex.stint.api.StepReason;
import dev.acemagex.stint.api.StepResolvedEvent;
import dev.acemagex.stint.api.StepState;
import dev.acemagex.stint.api.StepView;
import dev.acemagex.stint.api.StrokeEnd;
import dev.acemagex.stint.api.StrokeView;
import java.util.Arrays;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.stream.Stream;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;

/**
 * A smith's visit to the trough: it begins as a forged piece is laid over the bath, and draws them a line down its side. The
 * colour as they begin to draw sets how hard the piece gets, the line how straight. It is one stroke (Stint's {@code "stroke"}): let
 * go, looked away or too slow, the piece is in, as crooked as it went. Only a smith who is gone with it half drawn has changed nothing.
 */
public final class Plunges {

    /** The step a visit's sequence must have, of type {@link QuenchStep}; the line is an optional {@code stint:trace} before it. */
    public static final String STEP = "quench";
    private static final ResourceLocation TRACE = ResourceLocation.fromNamespaceAndPath("stint", "trace");

    private Plunges() {
    }

    /** The piece lies over the trough: the line is drawn for this smith, or they are told what is missing (server). */
    public static void begin(final ServerPlayer player, final TroughEntity trough) {
        final Optional<Component> no = missing(player.serverLevel(), trough);
        if (no.isPresent()) {
            StationBlock.say(player, no.get());
            return;
        }
        final BlockPos pos = trough.getBlockPos();
        // a line not begun may be on a side that is blocked now, or on the side of whoever stood there as the server stopped: this smith gets a new one
        if (!Visit.drawing(player, pos)) end(player, pos);
        if (Visit.holds(player, pos) || Visit.begin(player, pos)) StationBlock.say(player, waiting(trough.reading().orElseThrow(), trough.bath().orElseThrow().rules()));
    }

    /** Why no line can be drawn here now: the piece or the bath, or no side of the trough is free for it. */
    static Optional<Component> missing(final ServerLevel level, final TroughEntity trough) {
        return QuenchTroughBlock.refusal(trough).or(() -> PlungeLine.open(level, trough.getBlockPos()).findAny().isPresent() ? Optional.empty()
                : Optional.of(Component.translatable("anneal.trough.walled").withStyle(ChatFormatting.GOLD)));
    }

    /** What its colour says of a plunge now, and what danger the piece is in: a crack more may be the last. */
    private static Component waiting(final Reading r, final Bath bath) {
        final MutableComponent line = switch (bath.fit(r.metal(), r.now().degrees())) {
            case TOO_BRIGHT -> Component.translatable("anneal.quench.wait", r.hardening());
            case RIGHT -> Component.translatable("anneal.quench.now");
            case TOO_DULL -> Component.translatable("anneal.quench.dull").withStyle(ChatFormatting.GOLD);
        };
        return r.withDanger(line);
    }

    /** This smith is done here (server); nothing when the visit is not theirs. */
    public static void end(final ServerPlayer player, final BlockPos pos) {
        Visit.end(player, pos, STEP, QuenchStep.Act.DONE);
    }

    /** The stroke is over: the piece goes in, however far down the line it came, unless its smith is gone: a logout never costs a piece. */
    public static void drawn(final StepResolvedEvent e) {
        if (!e.step().type().equals(TRACE) || e.step().state() != StepState.PASSED || e.player().isEmpty()) return;
        final Optional<StrokeEnd> how = e.step().stroke().flatMap(StrokeView::end);
        final ServerPlayer smith = e.player().get();
        final boolean left = how.equals(Optional.of(StrokeEnd.LEFT));
        if (left && !turnedAway(e.reason(), smith)) return;
        final Optional<TroughEntity> trough = QuenchStep.trough(smith.serverLevel(), e.record());
        if (trough.isEmpty()) return;
        final BlockPos pos = trough.get().getBlockPos();
        final Optional<Component> no = QuenchTroughBlock.refusal(trough.get());
        if (no.isPresent()) StationBlock.say(smith, no.get());
        else trough.get().plunge(e.step().score().orElse(0), begun(e.step(), smith.serverLevel())).ifPresent(q -> show(smith, pos, q, how.flatMap(StrokeEnd::word)));
        // Stint is still resolving the line: the visit ends once it is done; one that was left ends by itself
        if (!left) smith.server.tell(new TickTask(smith.server.getTickCount(), () -> end(smith, pos)));
    }

    /**
     * Whether a smith whose stroke ended as left is still there: they turned to another station, which is looking away and no way out
     * of a bad stroke. Stint gives a stroke that a restart cut off another reason than a visit that was left.
     */
    private static boolean turnedAway(final StepReason why, final ServerPlayer smith) {
        return why == StepReason.LEFT && !smith.hasDisconnected() && !smith.isDeadOrDying();
    }

    /** When the smith began to draw; a line that takes any number of strokes does not tell, and counts as it ends. */
    private static long begun(final StepView line, final ServerLevel level) {
        return line.stroke().map(StrokeView::began).orElse(OptionalLong.empty()).orElseGet(level::getGameTime);
    }

    /** A sound by its ID; one only a resource pack has is no less a sound, and a client without it says so in its log. */
    private static SoundEvent sound(final ResourceLocation id) {
        return BuiltInRegistries.SOUND_EVENT.getOptional(id).orElseGet(() -> SoundEvent.createVariableRangeEvent(id));
    }

    /** What a plunge sounds and looks like, and its word to the smith. */
    private static void show(final ServerPlayer smith, final BlockPos pos, final TroughEntity.Quench q, final Optional<Component> cut) {
        final ServerLevel level = smith.serverLevel();
        final double heat = q.plunged().metal().glow(q.plunged().now().degrees());
        AnnealSounds.play(level, pos, () -> sound(q.bath().sound()), 1, (float) (0.8 + 0.4 * heat));
        level.sendParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5, 6 + (int) (14 * heat), 0.25, 0.05, 0.25, 0.03);
        final Reading r = q.plunged();
        if (q.plunge() == Piece.Plunge.CRACKED) AnnealSounds.play(level, pos, AnnealSounds.STRIKE_COLD, 1, 1);
        if (q.plunge() == Piece.Plunge.BROKEN) AnnealSounds.play(level, pos, AnnealSounds.RUINED, 1, 1);
        StationBlock.say(smith, word(q.plunge(), new Reading(r.state(), r.work(), r.metal(), q.after()), cut));
    }

    /**
     * The one line a smith reads after a plunge. {@code cut} is Stint's own word on a stroke cut short, which this line takes the
     * place of: it goes first, whatever the colour made of the piece. Only one that broke says nothing of it: its colour broke it.
     */
    static Component word(final Piece.Plunge how, final Reading after, final Optional<Component> cut) {
        final int cracks = after.now().cracks();
        final int most = after.work().shaping().crack().most();
        return switch (how) {
            case HARDENED -> after.withDanger(line("anneal.quench.hardened", cut, (int) Math.round(after.now().quenched().warp() * 100)), cut.isPresent());
            case SOFT -> after.withDanger(line("anneal.quench.soft", cut, after.hardening()).withStyle(ChatFormatting.GOLD), cut.isPresent());
            case CRACKED -> after.crackingApart() ? line("anneal.quench.cracked.near", cut, cracks, most).withStyle(ChatFormatting.RED)
                    : line("anneal.quench.cracked", cut, cracks, most).withStyle(ChatFormatting.GOLD);
            case BROKEN -> Component.translatable("anneal.lost.broken").withStyle(ChatFormatting.RED);
        };
    }

    /** The text of this key; for a stroke cut short its shorter form, {@code .cut}, which begins with the reason. */
    private static MutableComponent line(final String key, final Optional<Component> cut, final Object... with) {
        return cut.map(why -> Component.translatable(key + ".cut", Stream.concat(Stream.of(why), Arrays.stream(with)).toArray())).orElseGet(() -> Component.translatable(key, with));
    }
}
