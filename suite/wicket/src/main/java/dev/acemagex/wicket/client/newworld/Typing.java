package dev.acemagex.wicket.client.newworld;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import org.jetbrains.annotations.Nullable;

/**
 * Letters go to a line of text in the room, with no screen open, so the player can still look about. It is the game's own line,
 * which knows the marks, the clipboard and the jumps from word to word. While it takes the keys none of them walks, drops or
 * opens anything; only the function keys stay what they are.
 */
public final class Typing {

    private static final int ESCAPE = 256, ENTER = 257, KEYPAD_ENTER = 335, F1 = 290, F25 = 314, RELEASED = 0, PRESSED = 1, NONE = -1;

    private static @Nullable EditBox line;
    /** The key that ended it, for as long as it is held: its repeats would open the game's menu. */
    private static int ended = NONE;

    private Typing() {
    }

    /** The line that takes the letters, if one does. */
    public static @Nullable EditBox line() {
        return line;
    }

    /** All of it is marked, so the first letter takes the place of what stands there. */
    public static void into(final EditBox next) {
        if (line == next) return;
        end();
        // a key that is down now would stay down, since its end goes to the line
        KeyMapping.releaseAll();
        line = next;
        next.setFocused(true);
        next.moveCursorToEnd(false);
        next.setHighlightPos(0);
    }

    public static void end() {
        if (line != null) line.setFocused(false);
        line = null;
    }

    /** From the game's keyboard. True: the key was for the line, and the game doesn't hear of it. */
    public static boolean key(final int key, final int scan, final int action, final int modifiers) {
        if (key == ended && action != PRESSED) {
            if (action == RELEASED) ended = NONE;
            return true;
        }
        if (line == null) return false;
        if (Minecraft.getInstance().screen != null) {
            end();
            return false;
        }
        if (key >= F1 && key <= F25) return false;
        if (action == RELEASED) return true;
        if (key == ENTER || key == KEYPAD_ENTER || key == ESCAPE) {
            end();
            ended = key;
        } else line.keyPressed(key, scan, modifiers);
        return true;
    }

    public static boolean letter(final int point, final int modifiers) {
        if (line == null || Minecraft.getInstance().screen != null) return false;
        for (final char c : Character.toChars(point)) line.charTyped(c, modifiers);
        return true;
    }
}
