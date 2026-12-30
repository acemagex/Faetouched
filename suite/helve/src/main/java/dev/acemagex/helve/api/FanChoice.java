package dev.acemagex.helve.api;

import dev.acemagex.heddle.api.PropModel;
import java.util.List;
import java.util.Objects;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * One thing in a fan.
 *
 * @param key    its name in the fan, written like a part's. Never a number that depends on the order: name the seed or the purchase
 * @param icon   what is seen
 * @param words  its name first, then what it costs or why it can't be had: at most {@value Look#MAX_WORDS} lines, shown while it is looked at
 * @param grey   it can't be picked now. It stays where it is, pale and marked
 * @param hold   ticks the button must be down on it before letting go picks it; 0 for none. For what can't be taken back
 * @param middle it lies in the middle, where the fan opens, so that picking it needs no aiming. One at most
 * @param tag    stands under it all the time, such as a price or how many are left; an empty text for none. A few letters: a long one is broken into rows
 */
public record FanChoice(String key, PropModel.Item icon, List<Component> words, boolean grey, int hold, boolean middle, Component tag) {

    /** Ten seconds: longer is no longer a slip of the hand. */
    public static final int MAX_HOLD = 200;

    public FanChoice {
        if (!Part.isKey(key)) throw new IllegalArgumentException("a choice's key is 1 to " + Part.MAX_KEY + " lower-case letters, digits or underscores, not " + key);
        Objects.requireNonNull(icon, "icon");
        Objects.requireNonNull(tag, "tag");
        words = List.copyOf(words);
        if (words.isEmpty() || words.size() > Look.MAX_WORDS) throw new IllegalArgumentException("a choice has 1 to " + Look.MAX_WORDS + " lines, not " + words.size() + ": " + key);
        if (hold < 0 || hold > MAX_HOLD) throw new IllegalArgumentException("a choice is held 0 to " + MAX_HOLD + " ticks, not " + hold + ": " + key);
    }

    public static FanChoice of(final String key, final ItemStack icon, final Component... words) {
        return new FanChoice(key, new PropModel.Item(icon), List.of(words), false, 0, false, Component.empty());
    }

    /** Can't be picked, with these words instead: say why. */
    public FanChoice greyed(final Component... why) {
        return new FanChoice(key, icon, List.of(why), true, hold, middle, tag);
    }

    public FanChoice held(final int ticks) {
        return new FanChoice(key, icon, words, grey, ticks, middle, tag);
    }

    public FanChoice inTheMiddle() {
        return new FanChoice(key, icon, words, grey, hold, true, tag);
    }

    /** With this under it, such as a price: seen without looking at it. Since 0.6.0. */
    public FanChoice tagged(final Component under) {
        return new FanChoice(key, icon, words, grey, hold, middle, under);
    }
}
