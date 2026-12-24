package dev.acemagex.trellis.wiring;

import dev.acemagex.helve.api.FanHandle;
import dev.acemagex.helve.api.HelveApi;
import dev.acemagex.trellis.Trellis;
import dev.acemagex.trellis.core.rules.GardenSession;
import dev.acemagex.trellis.core.rules.Kinds.Mode;
import dev.acemagex.trellis.core.rules.Rings;
import dev.acemagex.trellis.core.rules.Tile;
import dev.acemagex.trellis.core.rules.TileState.Top;
import dev.acemagex.trellis.core.world.LastPlanted;
import dev.acemagex.trellis.core.world.SeedItem;
import dev.acemagex.trellis.core.world.TrellisRegistry;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;

/** The server's half of the client's row about the ring: its ground, its garden, and what became of it. Test switch only; server thread. */
public final class RingStage {

    /** The plot's width and depth. */
    public static final int SIZE = 14;
    private static final List<String> KINDS = List.of("trellis_test_quick:ash", "trellis_test_quick:bell", "trellis_test_quick:clover", "trellis_test_quick:dill");

    /** One ring's choices: the species in their order, and which lies in the middle, or -1. */
    public record Choices(List<String> species, int middle) {
    }

    private RingStage() {
    }

    /** A meadow about the plot at {@code corner}, with nothing wandering about, and its player before the plot with the four seeds. */
    public static void lay(final ServerPlayer p, final BlockPos corner) {
        if (!Trellis.TEST) throw new IllegalStateException("for the test switch only");
        final ServerLevel level = p.serverLevel();
        final GameRules rules = level.getServer().getGameRules();
        rules.getRule(GameRules.RULE_DAYLIGHT).set(false, level.getServer());
        rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, level.getServer());
        rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, level.getServer());
        time(p, 6000);
        for (final BlockPos b : BlockPos.betweenClosed(corner.offset(-8, -1, -10), corner.offset(SIZE + 7, 6, SIZE + 1))) {
            final int up = b.getY() - corner.getY();
            level.setBlock(b, (up < 0 ? Blocks.STONE : up == 0 ? Blocks.GRASS_BLOCK : Blocks.AIR).defaultBlockState(), 2);
        }
        LastPlanted.forget(p.getUUID());
        p.setGameMode(GameType.SURVIVAL);
        p.getInventory().clearContent();
        for (final String s : KINDS) p.getInventory().add(SeedItem.of(s, 1));
        p.teleportTo(level, corner.getX() + SIZE / 2.0, corner.getY() + 1, corner.getZ() - 1.5, 0F, 0F);
    }

    /** Begins the garden; why not, or empty. */
    public static String begin(final ServerPlayer p, final BlockPos corner) {
        return GardenBegins.begin(p, corner, corner.offset(SIZE - 1, 0, SIZE - 1), KINDS).map(Component::getString).orElse("");
    }

    public static void time(final ServerPlayer p, final long time) {
        p.serverLevel().setDayTime(time);
    }

    /** A wall three wide between a player before the plot and the plot, or air again. */
    public static void wall(final ServerPlayer p, final BlockPos corner, final int x, final boolean stands) {
        for (final BlockPos b : BlockPos.betweenClosed(corner.offset(x - 1, 1, -1), corner.offset(x + 1, 3, -1))) {
            p.serverLevel().setBlock(b, (stands ? Blocks.STONE_BRICKS : Blocks.AIR).defaultBlockState(), 3);
        }
    }

    /** The gardening tool in one hand, nothing in the other. */
    public static void tool(final ServerPlayer p, final InteractionHand hand, final Mode mode) {
        final ItemStack tool = new ItemStack(TrellisRegistry.GARDENING_TOOL.get());
        tool.set(TrellisRegistry.MODE.get(), mode);
        for (final InteractionHand h : InteractionHand.values()) p.setItemInHand(h, h == hand ? tool : ItemStack.EMPTY);
    }

    /** In the garden's next tick: these tiles tilled and empty, seeds in plenty, and so much mana. A ring still open goes at once. */
    public static void ready(final ServerPlayer p, final BlockPos corner, final List<Tile> empty, final double mana) {
        HelveApi.fans().of(p).ifPresent(FanHandle::close);
        run(p, corner).testNext = s -> {
            for (final Tile t : empty) s.testEmpty(t);
            for (final String k : KINDS) s.testSeeds(k, 5);
            s.testMana(mana);
        };
    }

    /** What the next ring of seeds would offer. */
    public static Choices choices(final ServerPlayer p, final BlockPos corner) {
        final List<Rings.SeedChoice> c = Rings.seeds(session(p, corner).seeds(), LastPlanted.of(p));
        int middle = -1;
        final List<String> species = new ArrayList<>();
        for (final Rings.SeedChoice s : c) {
            if (s.middle()) middle = species.size();
            species.add(s.species());
        }
        return new Choices(species, middle);
    }

    /** What has grown on these tiles, one word for each: a species, or "-". */
    public static List<String> grown(final ServerPlayer p, final BlockPos corner, final List<Tile> on) {
        final GardenSession s = session(p, corner);
        return on.stream().map(t -> s.tile(t).top() instanceof Top.Plant plant ? plant.species() : "-").toList();
    }

    /** How many tiles are tilled: one more once a press went through a ring to the ground behind it. */
    public static int tilled(final ServerPlayer p, final BlockPos corner) {
        final GardenSession s = session(p, corner);
        int n = 0;
        for (int z = 0; z < SIZE; z++) for (int x = 0; x < SIZE; x++) if (s.tile(new Tile(x, z)).tilled()) n++;
        return n;
    }

    /** The ring this player has open: "seeds", "purchases", or "". */
    public static String ring(final ServerPlayer p) {
        return HelveApi.fans().of(p).map(FanHandle::kind).map(ResourceLocation::getPath).orElse("");
    }

    /** The kind this player planted last, or "". */
    public static String last(final ServerPlayer p) {
        return Optional.ofNullable(LastPlanted.of(p)).orElse("");
    }

    private static GardenRun run(final ServerPlayer p, final BlockPos corner) {
        return StintBoard.at(p.serverLevel(), corner).flatMap(b -> ((StintBoard) b).run()).orElseThrow(() -> new IllegalStateException("there is no garden"));
    }

    private static GardenSession session(final ServerPlayer p, final BlockPos corner) {
        return run(p, corner).session().orElseThrow(() -> new IllegalStateException("the garden cannot be read"));
    }
}
