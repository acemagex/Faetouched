package net.faetouched.fixes.fix.juxtui;

import net.faetouched.fixes.core.FixSwitches;
import net.faetouched.fixes.core.VerifyCounter;

/**
 * Fix {@code juxtui_full_ui_check}: a yes or no that can't change while the game runs, remembered after the first time.
 *
 * <p>Whether a mod is installed is settled before anything is drawn. juxtui asks it again for every picture of the
 * interface, by reflection through the whole list of mods: 170 to 290 MB a second on the drawing thread (recording of
 * 2026-12-25), a quarter of all the memory the game asked for while standing still. If juxtui's own question throws
 * (it does when the list isn't made yet), nothing is remembered and it is asked again.
 *
 * <p>In verify mode the question is asked every time and each answer compared with the first.
 */
public final class AskedOnce {

    public static final String FIX_ID = "juxtui_full_ui_check";

    public static final VerifyCounter VERIFIED = new VerifyCounter(FIX_ID);

    /** Whether juxtui's full version is installed. */
    public static final AskedOnce FULL_UI = new AskedOnce(FixSwitches.verify(FIX_ID));

    private final boolean verify;
    private volatile Boolean first;

    AskedOnce(boolean verify) {
        this.verify = verify;
    }

    /** The remembered answer, or null when the question has to be asked. */
    public Boolean answer() {
        return verify ? null : first;
    }

    /** Takes the answer to a question just asked, and gives it back. */
    public boolean remember(boolean answer) {
        final Boolean before = first;
        if (before == null) {
            first = answer;
        } else if (verify) {
            VERIFIED.check(before == answer, () -> "the first answer was " + before + ", now it is " + answer);
        }
        return answer;
    }
}
