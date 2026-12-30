package net.faetouched.fixes.fix.flight;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Arrays;
import java.util.stream.Collectors;

/** All numbers of {@code flight_speed_limit} at one moment. Never changed in place. */
public final class FlightNumbers {

    /** How fast Icarus' wings hold their height at the game's own pace, with the push this pack gives them (speeds.js, and seen in the game). */
    static final double FREE = 25.2;
    /** The same for looking straight ahead. */
    private static final double FREE_AHEAD = 40;
    private static final double TICKS = 20;

    public static final FlightNumbers SHIPPED = new FlightNumbers(Arrays.stream(FlightNumber.values()).mapToDouble(FlightNumber::shipped).toArray());

    private final double[] of;
    private final AirBrake brake;

    private FlightNumbers(double[] of) {
        this.of = of;
        this.brake = new AirBrake(get(FlightNumber.LEVEL) / TICKS, get(FlightNumber.DIVE) / TICKS, get(FlightNumber.CLIMB) / TICKS,
                get(FlightNumber.BEGINS), get(FlightNumber.LOSES));
    }

    /** From values in the order of {@link FlightNumber}; one that is missing or not allowed is the shipped one. */
    public static FlightNumbers of(double... values) {
        final double[] kept = new double[FlightNumber.values().length];
        for (FlightNumber n : FlightNumber.values()) {
            final int i = n.ordinal();
            kept[i] = i < values.length && n.allows(values[i]) ? values[i] : n.shipped();
        }
        return new FlightNumbers(kept);
    }

    public double get(FlightNumber n) {
        return of[n.ordinal()];
    }

    /** With another value, which must be allowed. */
    public FlightNumbers with(FlightNumber n, double value) {
        if (!n.allows(value)) throw new IllegalArgumentException(n.key() + " can't be " + value);
        final double[] next = of.clone();
        next[n.ordinal()] = value;
        return new FlightNumbers(next);
    }

    /** With everything that the command changes as it ships; what only the file holds stays. */
    public FlightNumbers back() {
        final double[] next = of.clone();
        for (FlightNumber n : FlightNumber.values()) if (n.inCommand()) next[n.ordinal()] = n.shipped();
        return new FlightNumbers(next);
    }

    double[] values() {
        return of.clone();
    }

    /** The share of the game's own speeds that a whole flight has. */
    double pace() {
        return get(FlightNumber.SPEED) / FREE;
    }

    AirBrake brake() {
        return brake;
    }

    /** In ticks. */
    double patience() {
        return get(FlightNumber.PATIENCE) * TICKS;
    }

    /** How fast wings glide looking straight ahead, blocks a second, to a tenth. */
    double ahead() {
        return Math.round(10 * Math.min(get(FlightNumber.LEVEL), FREE_AHEAD * pace())) / 10.0;
    }

    /** Three places at the most, and none that say nothing. */
    static String shown(double value) {
        return BigDecimal.valueOf(value).setScale(3, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof FlightNumbers numbers && Arrays.equals(of, numbers.of);
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(of);
    }

    @Override
    public String toString() {
        return Arrays.stream(FlightNumber.values()).map(n -> n.key() + " " + shown(get(n))).collect(Collectors.joining(", "));
    }
}
