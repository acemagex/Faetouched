package dev.acemagex.heddle.api.client;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Which stations this player is using, for a mod that shows words at them: a station speaks once it is accessed, and not to somebody who
 * only looks past it. It is accessed by a click on it or by a closer look at it, and stays so until the player has looked elsewhere for
 * {@link #LINGER} ticks. One rule for every mod, so that no station goes by a time of its own (suite/heddle/docs/station-words.md).
 *
 * <p>Each mod keeps one of these for its own stations, calls {@link #touch} at a click and {@link #tick} once each client tick. It decides
 * only about words: outlines, ghosts and marks are no text. Client thread only.
 *
 * <p>Since 0.37.0.
 *
 * @param <K> what names a station, such as a {@code GlobalPos}
 */
public final class Accessed<K> {

    /** Ticks of looking elsewhere before a station is silent again: 3 seconds. */
    public static final int LINGER = 60;

    /** Each station in use, and for how many ticks nobody has looked at it. */
    private final Map<K, Integer> away = new HashMap<>();

    /** The player clicked this station, looks closer at it, or is at work there. */
    public void touch(final K station) {
        away.put(Objects.requireNonNull(station, "station"), 0);
    }

    /** One client tick. {@code looked}: the station under the crosshair now, in use or not. */
    public void tick(final Optional<K> looked) {
        away.replaceAll((station, ticks) -> looked.filter(station::equals).isPresent() ? 0 : ticks + 1);
        away.values().removeIf(ticks -> ticks >= LINGER);
    }

    /** Whether its words may show. */
    public boolean at(final K station) {
        return away.containsKey(station);
    }

    /** The player left the world. */
    public void clear() {
        away.clear();
    }
}
