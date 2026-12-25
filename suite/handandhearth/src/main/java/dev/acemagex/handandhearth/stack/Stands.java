package dev.acemagex.handandhearth.stack;

import dev.acemagex.handandhearth.rules.Fit;
import java.util.Locale;
import net.minecraft.util.StringRepresentable;

/** How the top layer stands, as its block shows it. */
public enum Stands implements StringRepresentable {
    TOO_LITTLE,
    RIGHT,
    TOO_MUCH;

    static Stands of(final Fit fit) {
        return switch (fit) {
            case TOO_LITTLE -> TOO_LITTLE;
            case RIGHT -> RIGHT;
            case TOO_MUCH -> TOO_MUCH;
        };
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
