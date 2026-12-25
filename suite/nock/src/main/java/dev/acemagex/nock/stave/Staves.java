package dev.acemagex.nock.stave;

import dev.acemagex.heddle.api.RegisterHeddleEvent;
import dev.acemagex.heddle.api.TouchKind;
import dev.acemagex.heddle.api.Touched;
import dev.acemagex.heddle.api.UnusedUseEvent;
import dev.acemagex.nock.Nock;
import dev.acemagex.nock.item.NockItems;
import dev.acemagex.nock.stick.StickBlock;
import dev.acemagex.stint.api.RecordView;
import dev.acemagex.stint.api.StintApi;
import dev.acemagex.stint.api.StintStart;
import dev.acemagex.stint.api.WorkpieceResult;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.IEventBus;

/** Roughing out: a stave set up in the world is carved to a rough bow by Stint's own carving ({@code data/nock/stint/}). What Nock adds to that. */
public final class Staves {

    /** The file a stave is carved by. */
    private static final ResourceLocation CARVING = Nock.id("bow_stave");

    private Staves() {
    }

    public static void register(final IEventBus modBus) {
        modBus.addListener(RegisterHeddleEvent.class, e -> {
            e.targetKind(StaveTarget.ID, StaveTarget::parse);
            e.outcome(RoughOut.ID, RoughOut::parse);
        });
    }

    /**
     * The use key on a stave nobody has begun. Nock answers it before Stint does. Stint would note a stint at any touch and only then ask for the knife,
     * and a stave with a stint is a half worked one when it is taken back. And Stint asks every file for workpieces in turn: a stave is carved by Nock's
     * own and by no other. Once it is begun, every click on it is Stint's; whoever takes it up with a knife is told how that is used, before Stint answers.
     */
    public static void used(final UnusedUseEvent e) {
        if (e.isHandled() || !(e.getHit() instanceof BlockHitResult hit) || hit.getType() == HitResult.Type.MISS) return;
        final ServerPlayer player = e.getPlayer();
        final ServerLevel level = player.serverLevel();
        final BlockPos at = hit.getBlockPos();
        if (StaveTarget.stave(level, at).isEmpty()) return;
        final Optional<RecordView> begun = StintApi.records(level.getServer()).at(level.dimension(), at);
        if (begun.isPresent()) {
            if (player.getMainHandItem().is(NockItems.SCRAPERS) && !begun.get().holders().contains(player.getUUID())) tellHow(player);
            return;
        }
        e.setHandled();
        if (!StickBlock.may(player, at, TouchKind.INTERACT)) return;
        if (!player.getMainHandItem().is(NockItems.SCRAPERS)) {
            player.displayClientMessage(Component.translatable("nock.stave.knife"), true);
            return;
        }
        final StintStart start = StintApi.stints().begin(player, CARVING, new Touched.Block(at, hit.getDirection(), hit.getLocation()));
        if (start instanceof StintStart.Refused no) player.displayClientMessage(no.reason(), true);
        else tellHow(player);
    }

    /** Stint has the wheel change how much the knife takes, and says so only once it was turned. */
    private static void tellHow(final ServerPlayer player) {
        player.displayClientMessage(Component.translatable("nock.stave.carve"), true);
    }

    /** What a player reads whose stave was not set up. */
    static String whyNot(final WorkpieceResult placed) {
        return switch (placed) {
            case NO_ROOM -> "nock.stave.no_place";
            case IN_THE_WAY -> "nock.stave.in_the_way";
            default -> "nock.not_here";
        };
    }
}
