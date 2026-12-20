package net.faetouched.fixes.core;

/**
 * A fix's Java system properties, for runs that need one jar to behave two ways (an A/B benchmark):
 * {@code -Dfaetouched.fixes.<id>=false} turns the fix off and {@code =true} turns it on, either one
 * overriding {@code config/faetouched_fixes.properties} ({@link FixesConfig#withSystemProperties});
 * {@code -Dfaetouched.fixes.<id>.verify=true} asks a fix that has a verify mode to compute the
 * original answer too and count the differences ({@link VerifyCounter}).
 */
public final class FixSwitches {

    public static final String PREFIX = "faetouched.fixes.";

    private FixSwitches() {
    }

    /** The name of a fix's on/off property. */
    public static String property(String fixId) {
        return PREFIX + fixId;
    }

    /** Whether the fix's verify mode was asked for on the command line. */
    public static boolean verify(String fixId) {
        return Boolean.parseBoolean(System.getProperty(PREFIX + fixId + ".verify"));
    }
}
