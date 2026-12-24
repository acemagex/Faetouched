package dev.acemagex.handandhearth.rules;

/** One condition: a reading, a level or a pool of the station, by its name, and where it must stand. */
public record When(String of, Span in) {
}
