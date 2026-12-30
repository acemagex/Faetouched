package net.faetouched.fixes.fix.flight;

/** Every number of {@code flight_speed_limit}: its name in the file and in the command, what it ships as and what it may be. */
public enum FlightNumber {

    SPEED("speed", 12.6, 1, FlightNumbers.FREE, "wings holding their height",
            "How fast Icarus' wings fly while they hold their height, forward held. The whole flight follows, since gravity and every push",
            "are cut alike: looking straight ahead one glides 1.6 times as fast, and an elytra 1.2 times.",
            "25.2 leaves flight as it is without this, but for the limits below."),
    LEVEL("level", 20, 1, 1000, "the most ahead",
            "The most ahead, in level flight and on every slant. This is what bounds how fast new land must be made.",
            "1000 is as good as no limit, here and below."),
    DIVE("dive", 30, 1, 1000, "the most straight down", "The most straight down."),
    CLIMB("climb", 8, 1, 1000, "the most straight up", "The most straight up."),
    BEGINS("begins", 0.75, 0, 0.99, null, "From which share of the limit the air begins to hold. Nearer to 1 it is felt later and harder."),
    LOSES("loses", 0.05, 0.001, 1, null,
            "Which share of what is over the limit goes in each tick, after a dive or with wings opened in a fall.",
            "0.05 halves it in 0.7 seconds."),
    PATIENCE("patience", 5, 1, 60, null, "How many seconds of flight at the limit may arrive at once, after a connection has stood still."),
    SPARE("spare", 1.1, 1, 10, null, "How much faster than the limit somebody may be for good, as a factor.");

    private final String key;
    private final double shipped;
    private final double least;
    private final double most;
    private final String shortly;
    private final String[] says;

    FlightNumber(String key, double shipped, double least, double most, String shortly, String... says) {
        this.key = key;
        this.shipped = shipped;
        this.least = least;
        this.most = most;
        this.shortly = shortly;
        this.says = says;
    }

    public String key() {
        return key;
    }

    public double shipped() {
        return shipped;
    }

    public double least() {
        return least;
    }

    public double most() {
        return most;
    }

    /** NaN is allowed nowhere. */
    boolean allows(double value) {
        return value >= least && value <= most;
    }

    /** Whether the command changes it. The rest is for the file alone. */
    public boolean inCommand() {
        return shortly != null;
    }

    /** A few words for the command's answer. */
    public String shortly() {
        return shortly;
    }

    /** The file's comment. */
    String[] says() {
        return says.clone();
    }

    /** Whether it is about what a server does, and not about how one flies. */
    boolean ofServer() {
        return this == PATIENCE || this == SPARE;
    }
}
