package dev.acemagex.heddle.api;

import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Who acts on a block: a player, or a block that has none (a hopper, a funnel, a machine), or nobody known. The cases
 * are frozen: a new one comes only with a new major version.
 *
 * <p>Since 0.7.0 (suite/heddle/docs/actions-and-guards.md).
 */
public sealed interface TouchActor {

    record Player(ServerPlayer player) implements TouchActor {
        public Player {
            Objects.requireNonNull(player, "player");
        }
    }

    record Block(ServerLevel level, BlockPos pos) implements TouchActor {
        public Block {
            Objects.requireNonNull(level, "level");
            pos = Objects.requireNonNull(pos, "pos").immutable();
        }
    }

    record None() implements TouchActor { }
}
