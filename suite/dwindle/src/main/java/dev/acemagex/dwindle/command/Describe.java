package dev.acemagex.dwindle.command;

import dev.acemagex.dwindle.body.Body;
import dev.acemagex.dwindle.body.Small;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.DoubleStream;
import net.minecraft.server.level.ServerPlayer;

/** What the server holds of a player's body, in one line. Tests read it too. */
public final class Describe {

    private Describe() {
    }

    /** Four places, and none that say nothing. */
    static String number(final double value) {
        final BigDecimal rounded = BigDecimal.valueOf(value).setScale(4, RoundingMode.HALF_UP).stripTrailingZeros();
        return rounded.toPlainString();
    }

    public static String body(final ServerPlayer player) {
        final Small is = Small.OF.get(player);
        final StringBuilder out = new StringBuilder("server: ").append(player.getScoreboardName())
                .append(" size ").append(number(player.getScale())).append(", ours ").append(number(is.size()))
                .append(", box ").append(number(player.getBbWidth())).append(" by ").append(number(player.getBbHeight()));
        Body.attributes().forEach(a -> out.append(", ").append(a.unwrapKey().map(k -> k.location().getPath()).orElse("?")).append(' ')
                .append(number(player.getAttributeValue(a))).append(" (x").append(number(Body.held(player, a))).append(')'));
        out.append("; newest place ").append(place(is.newest())).append(", shrank at ").append(place(is.shrank()));
        if (!Body.others(player).isEmpty()) out.append("; others change the size: ").append(String.join(", ", Body.others(player)));
        return out.toString();
    }

    private static String place(final Optional<Small.Place> place) {
        return place.map(p -> p.dimension().location() + " " + DoubleStream.of(p.at().x, p.at().y, p.at().z).mapToObj(Describe::number).collect(Collectors.joining(" "))).orElse("none");
    }
}
