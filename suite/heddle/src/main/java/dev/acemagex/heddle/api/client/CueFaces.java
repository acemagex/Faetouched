package dev.acemagex.heddle.api.client;

import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;
import net.minecraft.core.Direction;

/**
 * Which faces of a block a cue covers: any the caller names, or the one the player looks at. The cases are frozen: a
 * new one comes only with a new major version (knowledge/archive/suite-api-sketches/heddle/api-sketch-0.7.md, the head of the page).
 *
 * <p>Since 0.7.0.
 */
public sealed interface CueFaces {

    /** These faces, whether or not the player looks at the block. */
    record Fixed(Set<Direction> faces) implements CueFaces {
        public Fixed {
            faces = Set.copyOf(Objects.requireNonNull(faces, "faces"));
        }

        /** Every face. */
        public static Fixed all() {
            return new Fixed(EnumSet.allOf(Direction.class));
        }
    }

    /** The face the player looks at, while they look at this block; nothing otherwise. */
    record LookedAt() implements CueFaces { }
}
