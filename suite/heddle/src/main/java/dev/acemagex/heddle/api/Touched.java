package dev.acemagex.heddle.api;

import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;

/**
 * What was touched, for {@link TargetSpec#find}. <b>Not frozen:</b> a switch over it needs a default branch.
 *
 * <p>Since 0.9.0 (api-sketch-0.9.md, section 3).
 */
public sealed interface Touched {
    /** A block face, with the point hit. */
    record Block(BlockPos pos, Direction face, Vec3 hit) implements Touched {
        public Block {
            pos = Objects.requireNonNull(pos, "pos").immutable();
            Objects.requireNonNull(face, "face");
            Objects.requireNonNull(hit, "hit");
        }
    }

    /** An entity. */
    record OfEntity(Entity entity) implements Touched {
        public OfEntity {
            Objects.requireNonNull(entity, "entity");
        }
    }

    /** A box the caller staked (a zone), in whole blocks, both corners included. */
    record Box(BoundingBox box) implements Touched {
        public Box {
            Objects.requireNonNull(box, "box");
        }
    }
}
