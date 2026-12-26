package dev.acemagex.nock.command;

import dev.acemagex.nock.item.LongbowItem;
import dev.acemagex.nock.item.NockItems;
import dev.acemagex.nock.rules.Bow;
import dev.acemagex.nock.rules.Figures;
import dev.acemagex.nock.rules.Pull;
import dev.acemagex.nock.rules.Shot;
import dev.acemagex.nock.stick.StickEntity;
import dev.acemagex.stint.api.RecordView;
import java.util.Comparator;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** A bow in one line of figures, worked out on the side that asks: the server's and a client's lines should be the same. */
public final class Describe {

    private static final int NEAR = 5;

    private Describe() {
    }

    /** The bow on the nearest stick, else the one in the main hand. */
    public static MutableComponent looked(final Player player, final String side) {
        if (player == null) return Component.translatable("nock.command.nothing");
        final Optional<StickEntity> stick = BlockPos.betweenClosedStream(player.blockPosition().offset(-NEAR, -2, -NEAR), player.blockPosition().offset(NEAR, 2, NEAR))
                .flatMap(pos -> player.level().getBlockEntity(pos) instanceof StickEntity s ? java.util.stream.Stream.of(s) : java.util.stream.Stream.empty())
                .min(Comparator.comparingDouble(s -> s.getBlockPos().distToCenterSqr(player.position())));
        if (stick.isPresent()) return Component.literal(side + ": " + stick(stick.get()));
        final ItemStack hand = player.getMainHandItem();
        return Optional.ofNullable(hand.get(NockItems.BOW.get())).map(Describe::bow).or(() -> longbow(hand))
                .map(b -> Component.literal(side + ": " + b)).orElseGet(() -> Component.translatable("nock.command.nothing"));
    }

    /** An arrow being made, as the server's record of it has it. */
    public static String arrow(final RecordView record) {
        return record.identity().asKey() + ", held by " + record.holders().size() + ", parts " + record.inputs();
    }

    public static String stick(final StickEntity stick) {
        final String pull = stick.pull().map(p -> pull(p, stick.getLevel().getGameTime())).orElse("")
                + stick.stringing().map(s -> String.format(Locale.ROOT, ", bent %.2f of the way to its string", s.way(stick.getLevel().getGameTime(), Figures.PLACEHOLDER))).orElse("");
        return (stick.finished() ? longbow(stick.held()) : stick.bow().map(Describe::bow)).orElseGet(() -> stick.held().isEmpty() ? "an empty stick" : stick.held().toString()) + pull;
    }

    private static String pull(final Pull p, final long now) {
        final Figures f = Figures.PLACEHOLDER;
        return String.format(Locale.ROOT, ", drawn to %.2f (%s; creaks in %d ticks, cracks in %d, full in %d)", p.draw(now, f), p.wood(now, f), p.creaks(f) - now, p.cracks(f) - now, p.full(f) - now);
    }

    private static Optional<String> longbow(final ItemStack bow) {
        return Optional.ofNullable(bow.get(NockItems.SHOT.get())).map(s -> shot(s) + (LongbowItem.unstrung(bow) ? ", without a string" : ""));
    }

    private static String shot(final Shot s) {
        return String.format(Locale.ROOT, "a longbow of weight %.2f and trueness %.2f: arrows at %.2f of the game's speed, %d ticks to a full draw, strays %.2f of the game's", s.weight(), s.trueness(), s.speed(), s.drawTicks(), s.spread());
    }

    public static String bow(final Bow b) {
        final Figures f = Figures.PLACEHOLDER;
        final StringBuilder limbs = new StringBuilder();
        for (final double s : b.limbs().stiffness()) limbs.append(String.format(Locale.ROOT, "%.2f ", s));
        return String.format(Locale.ROOT, "limbs %sin notch %d of %d, bears a draw of %.2f, weight %.2f, trueness %.2f, %d strokes", limbs, b.notch(), f.notches(), b.limbs().limit(f), b.limbs().weight(), b.trueness(f), b.strokes());
    }
}
