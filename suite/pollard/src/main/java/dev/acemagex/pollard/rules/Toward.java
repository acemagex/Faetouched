package dev.acemagex.pollard.rules;

import com.mojang.serialization.Codec;
import java.util.Locale;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import org.jetbrains.annotations.Nullable;

/** Which way a tree is felled, as a data file or a command says it. */
public enum Toward implements StringRepresentable {
    NORTH, EAST, SOUTH, WEST,
    /** The way it leans to. */
    LEAN,
    /** Away from the player: the way they face. */
    AWAY,
    /** Where the notch of its stint and its lean send it; where no stint works on it, the way it leans to. */
    AIMED;

    public static final Codec<Toward> CODEC = StringRepresentable.fromEnum(Toward::values);

    /** @param facing the way the player faces, null when no player acts: the tree then falls the way it leans */
    public Direction from(final Lean lean, @Nullable final Direction facing) {
        return switch (this) {
            case NORTH -> Direction.NORTH;
            case EAST -> Direction.EAST;
            case SOUTH -> Direction.SOUTH;
            case WEST -> Direction.WEST;
            case LEAN, AIMED -> lean.toward();
            case AWAY -> facing == null ? lean.toward() : facing;
        };
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
