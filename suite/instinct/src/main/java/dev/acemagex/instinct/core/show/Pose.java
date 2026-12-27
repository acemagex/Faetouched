package dev.acemagex.instinct.core.show;

/** Where a creature stands: its feet, which way its body is turned in degrees, how wide and high it is, and how far its eyes are over its feet. */
public record Pose(double x, double y, double z, float yaw, float wide, float high, float eye) {
}
