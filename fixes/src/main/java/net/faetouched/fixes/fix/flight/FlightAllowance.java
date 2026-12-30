package net.faetouched.fixes.fix.flight;

/**
 * How far a server lets one glide. Time fills it at the pace of the limit and every movement takes from it, so it judges the
 * average and not the moment: a connection that stood still may hand in its steps at once, and the speed of a dive may carry on.
 */
public final class FlightAllowance {

    /** In ticks of flight at the limit. */
    private double left = Double.MAX_VALUE;
    private long since;

    /**
     * @param share    how much of the limit this movement takes, if it took one tick
     * @param now      milliseconds
     * @param tick     how long a tick of the game takes, in milliseconds
     * @param patience how much there is at most, in ticks
     * @param spare    how much faster than the limit they may be for good, as a factor
     * @return whether they may make it; if not, nothing is taken
     */
    public boolean takes(double share, long now, double tick, double patience, double spare) {
        left = left == Double.MAX_VALUE ? patience : Math.min(patience, left + (now - since) / tick * spare);
        since = now;
        if (share > left) return false;
        left -= share;
        return true;
    }
}
