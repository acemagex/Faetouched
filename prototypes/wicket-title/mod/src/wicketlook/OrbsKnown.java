package wicketlook;

/** The one thing a mixin of this trial may call: the rest is not public. It touches no class of the game, so it may load this early. */
public final class OrbsKnown {
    static Object orbs;

    private OrbsKnown() { }

    public static void are(Object it) { orbs = it; }
}
