package dev.acemagex.heddle.api.client;

import dev.acemagex.heddle.api.BeatResult;
import java.util.Objects;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A press the client judged ({@link TimedInputClientHandler#judged}): HIT or MISTIMED with its offset, and the block
 * struck. The client's own judgement, for feedback (the miss colour, a sound); the score is the server's. Since 0.7.0.
 */
public record ClientJudged(LocalPlayer player, ClientTimedInput input, BeatResult result, BlockHitResult target) {

    public ClientJudged {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(input, "input");
        Objects.requireNonNull(result, "result");
        Objects.requireNonNull(target, "target");
    }
}
