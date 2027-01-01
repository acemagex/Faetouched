package net.faetouched.fixes.fix.copycats;

/**
 * For fix {@code copycats_idle_refresh}: whether Copycats+ has anything to hide or to show again when settings arrive.
 * It has when one of its blocks is switched off now, or was the last time. Client thread only.
 */
public final class RefreshGate {

    /** The one Copycats+'s refresh asks. */
    public static final RefreshGate INSTANCE = new RefreshGate();

    private boolean hidden;

    /**
     * Notes the switches as they are now.
     *
     * @param someOff whether any block is switched off
     * @return true if the lists must be made anew
     */
    public boolean needed(boolean someOff) {
        final boolean before = hidden;
        hidden = someOff;
        return before || someOff;
    }
}
