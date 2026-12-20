package dev.acemagex.trellis.wiring;

import java.util.List;

/** What a garden begins with: the four species the beginner brought, and the board's seed. Stint's begin arguments. */
public record GardenBegin(List<String> four, long seed) {

    public GardenBegin {
        four = List.copyOf(four);
    }
}
