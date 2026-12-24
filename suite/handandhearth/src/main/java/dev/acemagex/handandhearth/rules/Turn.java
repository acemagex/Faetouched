package dev.acemagex.handandhearth.rules;

/** A slot went on to another stage by itself, so many ticks after the start of the run. */
public record Turn(long after, int slot, String process, String from, Fit fit, String to) {
}
