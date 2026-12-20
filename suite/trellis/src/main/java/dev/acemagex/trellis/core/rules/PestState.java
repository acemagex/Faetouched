package dev.acemagex.trellis.core.rules;

import java.util.UUID;

/**
 * A pest as the rules know it: its type, where it last reported being (board coordinates, tile centres at integers),
 * its health, whether it is under ground, and the plant it is eating with the share of the meal eaten so far
 * ({@code eating} null: not eating; a pest that leaves its plant starts the next meal from nothing).
 */
public record PestState(UUID id, String type, double x, double z, int health, boolean under, Tile eating, double meal) {

    public PestState at(final double nx, final double nz) {
        return new PestState(id, type, nx, nz, health, under, eating, meal);
    }

    public PestState health(final int h) {
        return new PestState(id, type, x, z, h, under, eating, meal);
    }

    public PestState under(final boolean u) {
        return new PestState(id, type, x, z, health, u, eating, meal);
    }

    public PestState eating(final Tile t, final double share) {
        return new PestState(id, type, x, z, health, under, t, share);
    }

    /** A report from a pest's entity (or a test's walker) to the rules. */
    public sealed interface Report {

        record At(double x, double z) implements Report {
        }

        /** Beside a plant and starting to eat it (a burrowing pest surfaces to eat). */
        record Eating(Tile plant) implements Report {
        }

        /** Left its plant: the meal starts again from nothing (it "must stay beside the plant the whole time"). */
        record StoppedEating() implements Report {
        }

        record Surfaced() implements Report {
        }

        record Burrowed() implements Report {
        }

        /** Removed outside the rules (/kill, the void): the rules forget it, so it neither counts against the cap nor comes back. */
        record Gone() implements Report {
        }
    }
}
