package net.faetouched.fixes.fix.c2me;

/**
 * Small helpers for writing OpenCL C text (B-231). Written for this fix; nothing here is taken from the
 * OpenCL add-on.
 */
public final class ClSource {

    private ClSource() {
    }

    /**
     * A double constant as OpenCL C that keeps every bit, NaN payloads and signed zeros included:
     * {@code as_double((ulong) 0x...UL)}.
     */
    public static String literal(double value) {
        return "as_double((ulong) 0x" + String.format("%016x", Double.doubleToRawLongBits(value)) + "UL)";
    }

    /** A float constant as OpenCL C that keeps every bit: {@code as_float((uint) 0x...U)}. */
    public static String literal(float value) {
        return "as_float((uint) 0x" + String.format("%08x", Float.floatToRawIntBits(value)) + "U)";
    }

    /**
     * Java's {@code (int) d} in OpenCL C: rounds toward zero, saturates at the int range and turns NaN
     * into 0 (OpenCL's saturating conversions are defined to do all three; a plain C cast is not).
     */
    public static String javaDoubleToInt(String expr) {
        return "convert_int_sat_rtz(" + expr + ")";
    }
}
