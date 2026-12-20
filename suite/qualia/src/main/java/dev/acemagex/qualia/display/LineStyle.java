package dev.acemagex.qualia.display;

import net.minecraft.ChatFormatting;

/**
 * Every colour and mark the formatter draws, in one place, so a judgment by eye is a one-line change here
 * (suite/qualia/docs/display.md). The quale's own colour comes from its file.
 */
public final class LineStyle {

    private LineStyle() {
    }

    /** A quale's name when its file gives no {@code colour}. */
    public static final ChatFormatting NAME = ChatFormatting.GRAY;
    /** The ": " between a quale's name and its value. Grey, as Jade draws unstyled text, so the tooltip and Jade look alike. */
    public static final ChatFormatting SEPARATOR = ChatFormatting.GRAY;
    /** A value with no band (the quale has no bands, or the value sits in no range). */
    public static final ChatFormatting PLAIN = ChatFormatting.GRAY;
    /** A value in a bad band. */
    public static final ChatFormatting BAD = ChatFormatting.RED;
    /** A value in a middle band. */
    public static final ChatFormatting MIDDLE = ChatFormatting.YELLOW;
    /** A value in a good band. */
    public static final ChatFormatting GOOD = ChatFormatting.GREEN;
    /** A value whose quale is not declared (or does not list this kind of carrier): its ID and raw stored number. */
    public static final ChatFormatting UNKNOWN = ChatFormatting.DARK_GRAY;
    /** The tooltip's line on where qualia are kept. */
    public static final ChatFormatting KEPT = ChatFormatting.DARK_GRAY;

    /** Beside a good value: a space and an upward triangle (U+25B2). */
    public static final String GOOD_MARK = " " + (char) 0x25B2;
    /** Beside a bad value: a space and a downward triangle (U+25BC). */
    public static final String BAD_MARK = " " + (char) 0x25BC;

    /** When the tooltip shows its line on where qualia are kept: under F3+H (the author's call, 2026-12-02). */
    public static final KeptLine KEPT_LINE = KeptLine.ADVANCED;

    /** When the "kept only by the pack's own recipes" line is drawn. */
    public enum KeptLine { ALWAYS, ADVANCED, NEVER }
}
