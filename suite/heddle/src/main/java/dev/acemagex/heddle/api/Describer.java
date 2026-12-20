package dev.acemagex.heddle.api;

import java.util.List;
import net.minecraft.network.chat.Component;

/**
 * Describes one data component type's value in lines a player reads (H4), so another mod can show it, in a tooltip or a
 * Jade line, in its owner's own words and colours, with neither mod naming the other. Implemented by mods: may only gain
 * default methods. Registered in {@link RegisterHeddleEvent#describer}; asked through {@link Describers}. Either side;
 * keep it cheap. A describer that throws gives no lines, logged once per type.
 *
 * <p>Since 0.9.0 (api-sketch-0.9.md, section 8). Documentation: suite/heddle/docs/describers.md.
 *
 * @param <T> the component's value type
 */
@FunctionalInterface
public interface Describer<T> {
    List<Component> describe(Describing<T> d);
}
