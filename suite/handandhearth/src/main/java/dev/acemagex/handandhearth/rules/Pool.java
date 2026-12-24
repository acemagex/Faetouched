package dev.acemagex.handandhearth.rules;

/**
 * A stock the slots of a station share.
 *
 * @param holds  how much fits
 * @param drains what it loses by itself each tick, while there is any
 */
public record Pool(long holds, long drains) {
}
