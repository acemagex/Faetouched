package dev.acemagex.instinct.world;

import com.mojang.logging.LogUtils;
import dev.acemagex.instinct.api.InstinctApi;
import dev.acemagex.instinct.way.Area;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.IOUtilities;
import org.slf4j.Logger;

/** The rows of the guardians' land (test switch only). The guardian is a pig whose area is 8 blocks round x 9 of the strip, and 5 deep. */
final class GuardRows {
    private static final Logger LOG = LogUtils.getLogger();
    private static final int HOME = 9;
    private static final int IN = 12;
    private static final int OUT = 25;

    private final Rows rows;
    private final Minds minds;

    GuardRows(final Rows rows, final Minds minds) {
        this.rows = rows;
        this.minds = minds;
    }

    void into(final Map<String, Consumer<Rows.Script>> all) {
        all.put("guard-hands", this::hands);
        all.put("guard-blast", this::blast);
        all.put("guard-hit", this::hit);
        all.put("guard-free", this::free);
        all.put("guard-saved", this::saved);
        all.put("guard-back", this::back);
        all.put("guard-copy", this::copies);
        all.put("guard-spoiled", this::spoiled);
        all.put("guard-edge", this::edge);
        all.put("guard-judge", this::judge);
        all.put("guard-places", this::places);
        all.put("guard-ward", this::ward);
    }

    private Mob guardian(final Rows.Plot plot, final double x) {
        final Mob pig = plot.put(EntityType.PIG, x);
        final String why = minds.lock.guards(rows.life(pig));
        Rows.check(why == null, () -> "it can't be a guardian: " + why);
        return pig;
    }

    private static Guarded land(final Rows.Plot plot, final Mob of) {
        return Guardians.of(plot.level).by(of.getUUID());
    }

    /** What a crash at this moment would leave of the records. */
    private static Guardians written(final Rows.Plot plot) {
        IOUtilities.waitUntilIOWorkerComplete();
        try {
            final CompoundTag file = plot.level.getDataStorage().readTagFromDisk(Guardians.FILE, null, SharedConstants.getCurrentVersion().getDataVersion().getVersion());
            return Guardians.read(file.getCompound("data"), plot.level.registryAccess());
        } catch (final IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static BlockPos at(final Rows.Plot plot, final int x, final int up) {
        return plot.origin.offset(x, up, 4);
    }

    private static BlockState is(final Rows.Plot plot, final int x, final int up) {
        return plot.level.getBlockState(at(plot, x, up));
    }

    private static void lay(final Rows.Plot plot, final int x, final int up, final BlockState what) {
        plot.level.setBlock(at(plot, x, up), what, 2 | 16);
    }

    /** A click with something in the hand on top of a block. */
    private static ItemStack use(final Rows.Plot plot, final ServerPlayer p, final ItemStack with, final int x, final int up) {
        final BlockPos on = at(plot, x, up);
        p.setItemInHand(InteractionHand.MAIN_HAND, with);
        p.gameMode.useItemOn(p, plot.level, with, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(on).add(0, 0.5, 0), Direction.UP, on, false));
        return p.getMainHandItem();
    }

    private static void stand(final Rows.Plot plot, final ServerPlayer p, final double x) {
        final Vec3 to = plot.at(x);
        p.teleportTo(plot.level, to.x, to.y, to.z, 0, 90); // looks at its feet
    }

    /** What a player does by hand: refused inside, done outside; doors and chests open, and a grave gives. */
    private void hands(final Rows.Script s) {
        final Rows.Plot plot = s.plot;
        final ServerPlayer[] p = new ServerPlayer[1];
        s.run(() -> {
            guardian(plot, HOME);
            p[0] = plot.join("busy", IN).player;
            for (final int x : new int[] {13, OUT + 1}) {
                lay(plot, x, 1, Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.FLOOR));
                lay(plot, x + 1, 0, Blocks.DIRT.defaultBlockState());
            }
            lay(plot, 11, 1, Blocks.OAK_TRAPDOOR.defaultBlockState());
            lay(plot, 10, 1, Blocks.BARREL.defaultBlockState());
            lay(plot, 8, 1, Blocks.JACK_O_LANTERN.defaultBlockState()); // the test pack's grave
        }).after(5, () -> {
            stand(plot, p[0], IN);
            work(plot, p[0], IN, false);
            use(plot, p[0], ItemStack.EMPTY, 11, 1);
            Rows.check(is(plot, 11, 1).getValue(TrapDoorBlock.OPEN), () -> "a trapdoor in the area stays shut");
            use(plot, p[0], ItemStack.EMPTY, 10, 1);
            Rows.check(p[0].containerMenu != p[0].inventoryMenu, () -> "a barrel in the area stays shut");
            p[0].closeContainer();
            Rows.check(!p[0].gameMode.destroyBlock(at(plot, 10, 1)), () -> "a barrel in the area can be broken");
            Rows.check(p[0].gameMode.destroyBlock(at(plot, 8, 1)), () -> "a grave in the area can't be broken");
            // one who goes on digging is told so before the block would break
            p[0].gameMode.handleBlockBreakAction(at(plot, 7, 0), ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK, Direction.UP, plot.level.getMaxBuildHeight(), 0);
        }).after(12, () -> {
            stand(plot, p[0], OUT);
            work(plot, p[0], OUT, true);
        });
    }

    /** All of it at one place, and whether it is to be done there: outside it shows that the row would see it done. */
    private static void work(final Rows.Plot plot, final ServerPlayer p, final int x, final boolean done) {
        final String where = done ? " outside the area" : " in the area";
        final int left = use(plot, p, new ItemStack(Items.DIRT, 5), x + 3, 0).getCount();
        Rows.check(is(plot, x + 3, 1).is(Blocks.DIRT) == done && left == (done ? 4 : 5), () -> "a block is laid" + where + ": " + is(plot, x + 3, 1) + ", and they have " + left + " of 5 left");
        Rows.check(p.gameMode.destroyBlock(at(plot, x + 3, 0)) == done && is(plot, x + 3, 0).isAir() == done, () -> "a block is broken" + where + ": " + is(plot, x + 3, 0));
        use(plot, p, ItemStack.EMPTY, x + 1, 1);
        Rows.check(is(plot, x + 1, 1).getValue(LeverBlock.POWERED) == done, () -> "a lever is used" + where + ": " + is(plot, x + 1, 1));
        final ItemStack hoe = use(plot, p, new ItemStack(Items.IRON_HOE), x + 2, 0);
        Rows.check(is(plot, x + 2, 0).is(Blocks.FARMLAND) == done && hoe.isDamaged() == done, () -> "land is tilled" + where + ": " + is(plot, x + 2, 0));
        final ItemStack flint = use(plot, p, new ItemStack(Items.FLINT_AND_STEEL), x - 3, 0);
        Rows.check(is(plot, x - 3, 1).is(Blocks.FIRE) == done && flint.isDamaged() == done, () -> "a fire is lit" + where + ": " + is(plot, x - 3, 1));
        lay(plot, x - 3, 1, Blocks.AIR.defaultBlockState());
        final ItemStack bucket = new ItemStack(Items.WATER_BUCKET);
        p.setItemInHand(InteractionHand.MAIN_HAND, bucket);
        p.gameMode.useItem(p, plot.level, bucket, InteractionHand.MAIN_HAND);
        Rows.check(is(plot, x, 1).is(Blocks.WATER) == done && p.getMainHandItem().is(done ? Items.BUCKET : Items.WATER_BUCKET), () -> "water is poured" + where + ": " + is(plot, x, 1) + ", and they hold " + p.getMainHandItem());
        lay(plot, x, 1, Blocks.AIR.defaultBlockState());
    }

    /** An explosion over the edge takes only what lies outside, and no piston pushes in, not one that stands outside either. */
    private void blast(final Rows.Script s) {
        final Rows.Plot plot = s.plot;
        s.run(() -> {
            plot.fill(0, 39, 0, 0, Blocks.DIRT);
            guardian(plot, HOME);
            for (final int x : new int[] {19, 33}) {
                lay(plot, x, 1, Blocks.PISTON.defaultBlockState().setValue(PistonBaseBlock.FACING, Direction.WEST));
                lay(plot, x - 1, 1, Blocks.STONE.defaultBlockState());
                lay(plot, x - 2, 1, Blocks.STONE.defaultBlockState());
                plot.level.setBlock(at(plot, x + 1, 1), Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
            }
        }).after(10, () -> {
            Rows.check(is(plot, 30, 1).is(Blocks.STONE), () -> "no piston pushes outside, so this shows nothing: " + is(plot, 33, 1));
            Rows.check(is(plot, 16, 1).isAir(), () -> "a piston outside pushes into the area: " + is(plot, 16, 1));
            Rows.check(is(plot, 17, 1).is(Blocks.STONE), () -> "what it was to push is gone: " + is(plot, 17, 1));
            plot.fill(15, 21, 1, 1, Blocks.AIR);
            final Vec3 edge = plot.at(17);
            plot.level.explode(null, edge.x, edge.y, edge.z, 4, Level.ExplosionInteraction.TNT);
            Rows.check(is(plot, 18, 0).isAir(), () -> "it leaves no hole outside, so this shows nothing: " + is(plot, 18, 0));
            for (int x = 13; x <= 16; x++) {
                final int at = x;
                Rows.check(is(plot, at, 0).is(Blocks.DIRT), () -> "it takes a block of the area, at " + at);
            }
        });
    }

    /** Nobody hurts it from outside; from inside they do, and a command does from anywhere. */
    private void hit(final Rows.Script s) {
        final Rows.Plot plot = s.plot;
        final Mob[] pig = new Mob[1];
        final ServerPlayer[] p = new ServerPlayer[1];
        s.run(() -> {
            pig[0] = guardian(plot, HOME);
            p[0] = plot.join("archer", 19).player;
        }).after(5, () -> {
            final float whole = pig[0].getHealth();
            pig[0].hurt(plot.level.damageSources().playerAttack(p[0]), 2);
            Rows.check(pig[0].getHealth() == whole, () -> "one who stands outside hurts it: " + pig[0].getHealth());
            stand(plot, p[0], IN);
            pig[0].hurt(plot.level.damageSources().playerAttack(p[0]), 2);
            Rows.check(pig[0].getHealth() < whole, () -> "one who stands inside can't hurt it");
            stand(plot, p[0], 19);
            pig[0].kill();
            Rows.check(pig[0].isDeadOrDying(), () -> "a command can't kill it");
        });
    }

    /** Who is in its land is known until they are clear of it, no other land may touch it, and once it is beaten the land is open. */
    private void free(final Rows.Script s) {
        final Rows.Plot plot = s.plot;
        final Mob[] pig = new Mob[2];
        final ServerPlayer[] p = new ServerPlayer[1];
        s.run(() -> {
            pig[0] = guardian(plot, HOME);
            pig[1] = plot.put(EntityType.PIG, 24);
            Rows.check(minds.lock.guards(rows.life(pig[1])) != null, () -> "the areas of two guardians overlap");
            pig[1].moveTo(plot.at(30)); // its home stays
            p[0] = plot.join("walker", 20).player;
        }).after(6, () -> {
            Rows.check(minds.lock.where(p[0]) == null, () -> "they are in it 3 blocks outside");
            stand(plot, p[0], 16);
        }).after(6, () -> {
            Rows.check(minds.lock.where(p[0]) == land(plot, pig[0]) && minds.lock.where(p[0]) != null, () -> "they came in, and nobody tells them");
            stand(plot, p[0], 18.5);
        }).after(6, () -> {
            Rows.check(minds.lock.where(p[0]) != null, () -> "they have left it at the first step over its edge");
            stand(plot, p[0], 20);
        }).after(6, () -> {
            Rows.check(minds.lock.where(p[0]) == null, () -> "they never leave it");
            stand(plot, p[0], IN);
        }).after(6, () -> {
            Rows.check(minds.lock.where(p[0]) != null && !p[0].gameMode.destroyBlock(at(plot, 14, 0)), () -> "the land isn't locked, so this shows nothing");
            pig[0].hurt(plot.level.damageSources().playerAttack(p[0]), 1000);
            Rows.check(land(plot, pig[0]) == null && minds.lock.where(p[0]) == null, () -> "it is beaten, and its land is still guarded");
            Rows.check(written(plot).by(pig[0].getUUID()) == null, () -> "it is beaten, and a crash now would bring it back");
            Rows.check(p[0].gameMode.destroyBlock(at(plot, 14, 0)), () -> "it is beaten, and nobody can dig there");
            Rows.check(minds.lock.guards(rows.life(pig[1])) == null, () -> "no other can guard the land beside it");
            pig[1].kill();
            Rows.check(land(plot, pig[1]) == null, () -> "a lock outlives its guardian");
        });
    }

    /** The game of a player near it is told its shape, and has the same one as the server; it forgets it far off, and when the land is free. */
    private void edge(final Rows.Script s) {
        final Rows.Plot plot = s.plot;
        final Mob[] pig = new Mob[1];
        final ServerPlayer[] p = new ServerPlayer[1];
        s.run(() -> {
            plot.yard(38);
            pig[0] = guardian(plot, 14);
            p[0] = plot.join("looker", OUT).player;
        }).when("its land to be read", 60, () -> land(plot, pig[0]).land.unread() == 0, () -> { }).after(6, () -> {
            final Guarded is = land(plot, pig[0]);
            Rows.check(Integer.valueOf(0).equals(minds.lock.news.told(p[0].getUUID()).get(is)), () -> "their game isn't told all of the land they stand beside");
            final ByteBuf sent = Unpooled.buffer();
            GuardNet.Near.CODEC.encode(sent, is.near());
            final int size = sent.readableBytes();
            final Area has = GuardNet.Near.CODEC.decode(sent).area();
            Rows.check(!sent.isReadable() && size < 4096, () -> "it is sent in " + size + " bytes, and not all of them are read");
            int in = 0;
            for (int x = -10; x <= 10; x++) {
                for (int y = -10; y <= 10; y++) {
                    for (int z = -10; z <= 10; z++) {
                        final Vec3 at = is.home.add(x, y, z);
                        Rows.check(is.holds(at) == has.holds(at.x, at.y, at.z), () -> "the server and their game don't agree about " + at);
                        if (is.holds(at)) in++;
                    }
                }
            }
            final int inside = in;
            Rows.check(inside > 100 && inside < 21 * 21 * 21 / 2, () -> inside + " places inside: this shows nothing");
            final Vec3 far = plot.at(OUT).add(0, 150, 0);
            p[0].teleportTo(far.x, far.y, far.z);
            minds.lock.news.look(p[0], Guardians.of(plot.level));
            Rows.check(minds.lock.news.told(p[0].getUUID()).isEmpty(), () -> "150 blocks off their game still has it");
            stand(plot, p[0], OUT);
            minds.lock.news.look(p[0], Guardians.of(plot.level));
            Rows.check(minds.lock.news.told(p[0].getUUID()).containsKey(is), () -> "they came back, and their game isn't told again");
            pig[0].kill();
            minds.lock.news.look(p[0], Guardians.of(plot.level));
            Rows.check(minds.lock.news.told(p[0].getUUID()).isEmpty(), () -> "the land is free, and their game still shows its edge");
        });
    }

    /** What is written down of its land, read again, is the same land with the same floor; and it guards that when it comes back with its chunk. */
    private void saved(final Rows.Script s) {
        final Rows.Plot plot = s.plot;
        final Mob[] pig = new Mob[1];
        s.run(() -> {
            plot.yard(38);
            Guardians.of(plot.level).setDirty(false);
            pig[0] = guardian(plot, 14);
            Rows.check(written(plot).by(pig[0].getUUID()) != null, () -> "a crash now would leave it without its land");
        }).when("its land to be read", 60, () -> land(plot, pig[0]).land.unread() == 0 && land(plot, pig[0]).stood != null, () -> {
            final Guardians all = Guardians.of(plot.level);
            final Guarded is = land(plot, pig[0]);
            final Guarded was = Guardians.read(all.save(new CompoundTag(), plot.level.registryAccess()), plot.level.registryAccess()).by(pig[0].getUUID());
            final BlockPos deep = at(plot, 14, -6);
            Rows.check(is.holds(at(plot, 14, -3)) && !is.holds(deep), () -> "its floor is not 5 blocks down");
            Rows.check(was != null, () -> "it is not in the file");
            Rows.check(was.home.equals(is.home) && was.type.equals(is.type) && was.whole.equals(is.whole), () -> "it was read as " + was.say() + ", and is " + is.say());
            Rows.check(was.holds(at(plot, 14, -3)) && !was.holds(deep), () -> "its floor is lost once it is read from the file");
            Rows.check(is.stood != null && is.stood.equals(was.stood), () -> "it last stood at " + is.stood + ", and was read as standing at " + was.stood);
            Rows.check(is.body != null && is.body.equals(was.body), () -> "what it is was read as " + was.body + ", and is " + is.body);
            plot.force(false);
        }).when("the plot to unload", 2400, () -> !plot.anyLoaded(), () -> {
            Rows.check(land(plot, pig[0]) != null, () -> "its land is free as soon as nobody is near");
            plot.force(true);
        }).when("it to come back", 400, () -> plot.ticking() && plot.level.getEntity(pig[0].getUUID()) != null, () -> { }).after(15, () -> {
            final Mob back = (Mob) plot.level.getEntity(pig[0].getUUID());
            Rows.check(back != pig[0], () -> "it was only out of sight");
            Rows.check(rows.life(back).keepsTo() == land(plot, back).shape(), () -> "it came back, and keeps to another land than it guards");
            Rows.check(minds.lock.guards(rows.life(back)) != null, () -> "it came back as no guardian");
        });
    }

    // ---- choosing a place ----

    private static final ResourceLocation FILE = ResourceLocation.fromNamespaceAndPath("instinct_test", "instinct/pig.guardian.json");
    /** Blocks to a side of the squares that the test pig's file draws. */
    private static final int SQUARE = 64;

    /** The game may have put a village about, which the test pig's file refuses: which plot a row gets changes with every row before it. */
    private static void noVillage(final Rows.Plot plot) {
        plot.chunks.forEach(c -> plot.level.getChunk(c.x, c.z).setAllReferences(Map.of()));
    }

    /** Judges the land round the middle of the plot, with all that is against it. */
    private void asks(final Rows.Plot plot, final List<Judging> done) {
        done.clear();
        final Trees.Haunted by = minds.trees.haunt(FILE);
        final BlockPos at = at(plot, 20, 1);
        Places.of(plot.level).ask(new Judging(plot.level, by, minds.trees.of(by), minds.finder, at.getX(), at.getZ(), true), done::add);
    }

    /** Flat land is good; with a pit that nobody climbs out of, or a village about, it is not; and where it is good a command puts one there, which locks it. */
    private void judge(final Rows.Script s) {
        final Rows.Plot plot = s.plot;
        final List<Judging> done = new ArrayList<>();
        final LevelChunk[] chunk = new LevelChunk[1];
        s.run(() -> {
            noVillage(plot);
            for (final BlockPos b : BlockPos.betweenClosed(plot.origin.offset(0, 0, -15), plot.origin.offset(39, 0, 24))) plot.level.setBlock(b, Blocks.STONE.defaultBlockState(), 2);
        }).after(21, () -> asks(plot, done)).when("its verdict", 400, () -> !done.isEmpty(), () -> {
            Rows.check(done.get(0).against.isEmpty(), () -> "flat land is refused: " + done.get(0).against + ", " + done.get(0).says);
            LOG.info("[instinct-test] guard-judge: {}", String.join("; ", done.get(0).says));
            Rows.check(Guardians.of(plot.level).at(at(plot, 20, 1)) == null, () -> "only asking put one there");
            // walls 3 high round 2 x 2 blocks, and steps up to them
            for (final BlockPos b : BlockPos.betweenClosed(plot.origin.offset(22, 1, 3), plot.origin.offset(25, 3, 6))) plot.level.setBlock(b, Blocks.STONE.defaultBlockState(), 2);
            for (final BlockPos b : BlockPos.betweenClosed(plot.origin.offset(23, 1, 4), plot.origin.offset(24, 3, 5))) plot.level.setBlock(b, Blocks.AIR.defaultBlockState(), 2);
            for (final int[] b : new int[][] {{21, 1}, {22, 1}, {22, 2}}) plot.level.setBlock(plot.origin.offset(b[0], b[1], 2), Blocks.STONE.defaultBlockState(), 2);
        }).after(21, () -> asks(plot, done)).when("its verdict on a pit", 400, () -> !done.isEmpty(), () -> {
            Rows.check(done.get(0).against.stream().anyMatch(a -> a.startsWith("4 blocks") && a.contains("in pits")), () -> "a pit of 4 blocks is no reason against it: " + done.get(0).against + ", " + done.get(0).says);
            for (final BlockPos b : BlockPos.betweenClosed(plot.origin.offset(21, 1, 2), plot.origin.offset(25, 3, 6))) plot.level.setBlock(b, Blocks.AIR.defaultBlockState(), 2);
            chunk[0] = plot.level.getChunkAt(at(plot, 20, 1));
            final Structure village = plot.level.registryAccess().registryOrThrow(Registries.STRUCTURE).getOrThrow(BuiltinStructures.VILLAGE_PLAINS);
            chunk[0].addReferenceForStructure(village, chunk[0].getPos().toLong());
        }).after(21, () -> asks(plot, done)).when("its verdict on a village", 400, () -> !done.isEmpty(), () -> {
            chunk[0].setAllReferences(Map.of());
            Rows.check(done.get(0).against.equals(List.of("there is a minecraft:village_plains")), () -> "a village about, and against it is only " + done.get(0).against);
            final MinecraftServer server = plot.level.getServer();
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withLevel(plot.level).withPosition(plot.at(20)), "instinct guard place instinct_test:pig");
        }).when("the command to put one there", 600, () -> pigs(plot).size() == 1, () -> { }).after(20, () -> {
            final Pig pig = pigs(plot).get(0);
            plot.mobs.add(pig); // the row's end takes it away
            Rows.check(land(plot, pig) != null && land(plot, pig).holds(at(plot, 26, 1)), () -> "it is there, and guards nothing");
            Rows.check(rows.life(pig).keepsTo() == land(plot, pig).shape(), () -> "it keeps to another land than it guards");
        });
    }

    /** Who says nothing of wards in its file is not even asked about; who heeds them is asked about once, right where its home would be. */
    private void ward(final Rows.Script s) {
        final Rows.Plot plot = s.plot;
        final List<Judging> done = new ArrayList<>();
        final List<String> asked = new ArrayList<>();
        final Map<ResourceLocation, String> were = new LinkedHashMap<>(minds.trees.files);
        final InstinctApi.KeepsAway before = Judging.keeps;
        s.run(() -> {
            noVillage(plot);
            for (final BlockPos b : BlockPos.betweenClosed(plot.origin.offset(0, 0, -15), plot.origin.offset(39, 0, 24))) plot.level.setBlock(b, Blocks.STONE.defaultBlockState(), 2);
            InstinctApi.keepsAway((level, type, at) -> asked.add(type + " at " + at.toShortString()));
        }).after(21, () -> asks(plot, done)).when("its verdict", 400, () -> !done.isEmpty(), () -> {
            Rows.check(done.get(0).against.isEmpty() && asked.isEmpty(), () -> "its file says nothing of wards, and against it is " + done.get(0).against + "; asked about: " + asked);
            final List<String> told = minds.trees.take(changed(were, "\"appears\": false", "\"appears\": false, \"wards\": true"));
            Rows.check(told.isEmpty(), () -> "refused, though nothing is wrong: " + told);
            asks(plot, done);
        }).when("its verdict on a ward", 400, () -> !done.isEmpty(), () -> {
            minds.trees.take(were);
            InstinctApi.keepsAway(before);
            Rows.check(done.get(0).against.equals(List.of("a ward keeps it away from there")), () -> "it heeds wards, and against it is only " + done.get(0).against);
            Rows.check(asked.size() == 1 && done.get(0).says.contains(asked.get(0).replace("minecraft:pig at ", "its home would be at ")), () -> "asked about: " + asked + ", and " + done.get(0).says);
        });
    }

    /** Land that is made while the file is switched off never gets one. Switched on, a square of new land gets one, and no second at the next place. */
    private void places(final Rows.Script s) {
        final Rows.Plot plot = s.plot;
        final ServerLevel level = plot.level;
        final Places here = Places.of(level);
        final Map<ResourceLocation, String> were = new LinkedHashMap<>(minds.trees.files);
        final BlockPos off = new BlockPos((Math.floorDiv(level.getSharedSpawnPos().getX(), SQUARE) + 30) * SQUARE, 0, (Math.floorDiv(level.getSharedSpawnPos().getZ(), SQUARE) + 30) * SQUARE);
        final BlockPos on = off.offset(6 * SQUARE, 0, 0);
        final Guarded[] one = new Guarded[1];
        final int[] thought = new int[1];
        s.run(() -> {
            minds.trees.take(changed(were, "\"#minecraft:village\"", "")); // the game may put one of those there
            thought[0] = here.thought;
            force(level, off, true);
        }).when("new land to be made", 1200, () -> Judging.ready(level, off.getX() + SQUARE / 2, off.getZ() + SQUARE / 2, SQUARE / 2.0), () -> { }).after(60, () -> {
            Rows.check(here.thought == thought[0] && here.waits(off.getX(), off.getZ(), SQUARE) == 0 && in(level, off).isEmpty(), () -> "it is switched off, and places are thought of");
            final List<String> told = minds.trees.take(changed(changed(were, "\"#minecraft:village\"", ""), "\"appears\": false", "\"appears\": true"));
            Rows.check(told.isEmpty(), () -> "refused, though nothing is wrong: " + told);
            force(level, on, true);
        }).when("a guardian in new land", 2400, () -> !in(level, on).isEmpty(), () -> one[0] = in(level, on).get(0)).when("it to be there", 200, () -> one[0].mob != null, () -> {
            Rows.check(one[0].holds(one[0].mob.position()), () -> "it is not in its land");
        }).when("the other places to be forgotten", 200, () -> here.waits(on.getX(), on.getZ(), SQUARE) == 0, () -> { }).after(100, () -> {
            Rows.check(in(level, on).size() == 1 && here.thought > thought[0], () -> in(level, on).size() + " in one square");
            Rows.check(in(level, off).isEmpty() && here.waits(off.getX(), off.getZ(), SQUARE) == 0, () -> "land that was made before has one now");
            minds.trees.take(were);
            minds.lock.free(level, one[0], "its row is over");
            one[0].mob.discard();
            force(level, off, false);
            force(level, on, false);
        });
    }

    private static Map<ResourceLocation, String> changed(final Map<ResourceLocation, String> files, final String from, final String to) {
        Rows.check(files.get(FILE).contains(from), () -> "nothing in " + FILE + " is as this row wants to change it");
        final Map<ResourceLocation, String> out = new LinkedHashMap<>(files);
        out.put(FILE, files.get(FILE).replace(from, to));
        return out;
    }

    private static List<Guarded> in(final ServerLevel level, final BlockPos square) {
        return Guardians.of(level).all().stream().filter(g -> Math.floorDiv((int) Math.floor(g.home.x), SQUARE) * SQUARE == square.getX() && Math.floorDiv((int) Math.floor(g.home.z), SQUARE) * SQUARE == square.getZ()).toList();
    }

    private static void force(final ServerLevel level, final BlockPos square, final boolean on) {
        for (int x = 0; x < SQUARE; x += 16) for (int z = 0; z < SQUARE; z += 16) level.setChunkForced(square.getX() + x >> 4, square.getZ() + z >> 4, on);
    }

    private static List<Pig> pigs(final Rows.Plot plot) {
        return plot.level.getEntitiesOfClass(Pig.class, new AABB(Vec3.atLowerCornerOf(plot.origin).add(-16, -20, -30), Vec3.atLowerCornerOf(plot.origin).add(64, 40, 40)));
    }

    private static boolean slowed(final Mob mob) {
        return mob.getAttribute(Attributes.MOVEMENT_SPEED).hasModifier(ResourceLocation.withDefaultNamespace("effect.slowness"));
    }

    /**
     * The record is the truth, and not the copy that lies saved with the land: the first comes back once, whole, where it last stood well;
     * taken away without having died it is back too; and the second, beaten in a world whose land was not saved after, stays away.
     */
    private void back(final Rows.Script s) {
        final Rows.Plot plot = s.plot;
        final Mob[] pig = new Mob[3];
        final Vec3[] stood = new Vec3[1];
        s.run(() -> {
            pig[0] = guardian(plot, HOME);
            pig[1] = guardian(plot, 28);
        }).after(5, () -> pig[0].moveTo(plot.at(13))).when("it to stand there", 60, () -> land(plot, pig[0]).stood != null && land(plot, pig[0]).stood.distanceTo(plot.at(13)) < 2, () -> {
            pig[0].setHealth(2);
            pig[0].setCustomName(Component.literal("Old Tusk"));
            pig[0].addEffect(new MobEffectInstance(MobEffects.POISON, 6000));
            pig[0].addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 6000, 3));
            Rows.check(slowed(pig[0]), () -> "nothing slows it, so this shows nothing");
            pig[0].setNoGravity(true);
            pig[0].moveTo(plot.at(14).add(0, 5, 0)); // in the middle of a leap, say
            stood[0] = land(plot, pig[0]).stood;
            plot.force(false);
        }).when("the plot to unload", 2400, () -> !plot.anyLoaded(), () -> {
            Rows.check(land(plot, pig[0]) != null && land(plot, pig[1]) != null, () -> "their land is free as soon as nobody is near");
            Guardians.of(plot.level).free(land(plot, pig[1]), "the row beats it, and its land knows nothing of that", true);
            plot.force(true);
        }).when("it to come back", 400, () -> plot.ticking() && plot.level.getEntity(pig[0].getUUID()) != null, () -> { }).after(40, () -> {
            final List<Pig> now = pigs(plot);
            Rows.check(now.size() == 1 && now.get(0).getUUID().equals(pig[0].getUUID()), () -> now.size() + " are there, and one of two was beaten: " + now);
            pig[2] = now.get(0);
            Rows.check(pig[2] != pig[0], () -> "it was only out of sight");
            Rows.check(pig[2].getHealth() == pig[2].getMaxHealth() && pig[2].getActiveEffects().isEmpty(), () -> "it came back with " + pig[2].getHealth() + " health and " + pig[2].getActiveEffects());
            Rows.check(!slowed(pig[2]), () -> "it came back slowed, by an effect that is over");
            Rows.check(pig[2].position().distanceTo(stood[0]) < 3, () -> "it came back at " + pig[2].position().subtract(plot.at(0)) + ", and last stood at " + stood[0].subtract(plot.at(0)));
            Rows.check(pig[2].hasCustomName(), () -> "it lost its name");
            Rows.check(rows.life(pig[2]).keepsTo() == land(plot, pig[2]).shape(), () -> "it came back, and keeps to another land than it guards");
            pig[2].discard();
            Rows.check(land(plot, pig[0]) != null && !land(plot, pig[0]).open, () -> "it was taken away and not beaten, and its land is free");
        }).when("it to come back again", 260, () -> plot.level.getEntity(pig[0].getUUID()) != null, () -> Rows.check(pigs(plot).size() == 1, () -> pigs(plot).size() + " are there"));
    }

    private static Mob copy(final ServerLevel to, final Mob of) {
        final Mob out = (Mob) of.getType().create(to);
        out.restoreFrom(of);
        return out;
    }

    /**
     * Whatever makes a second one of it, there is one: what lets it out of a jar under another name, and what sends it to another world,
     * which the game does with a copy. Once its land is free it lives on, wherever it was then; and so does a copy that nothing is known of.
     */
    private void copies(final Rows.Script s) {
        final Rows.Plot plot = s.plot;
        final Mob[] pig = new Mob[2];
        s.run(() -> pig[0] = guardian(plot, HOME)).after(5, () -> {
            final Mob jar = copy(plot.level, pig[0]);
            jar.setUUID(UUID.randomUUID());
            Rows.check(!plot.level.addFreshEntity(jar), () -> "a copy of it under another name is let in");
            final ServerLevel nether = plot.level.getServer().getLevel(Level.NETHER);
            Rows.check(nether != null && !nether.addFreshEntity(copy(nether, pig[0])), () -> "a copy of it is let into another world");
            Rows.check(land(plot, pig[0]).mob == pig[0], () -> "its record takes a copy for it");
            pig[1] = copy(plot.level, pig[0]);
            pig[1].setUUID(UUID.randomUUID());
            pig[0].discard();
            final Guarded was = land(plot, pig[0]);
            Rows.check(was != null && was.mob == null, () -> "it was taken away, and its record doesn't know");
            Rows.check(minds.lock.free(plot.level, was, "the row frees it while it is away"), () -> "it is gone with its land");
            final List<Pig> now = pigs(plot);
            Rows.check(now.size() == 1 && now.get(0).getUUID().equals(pig[0].getUUID()) && land(plot, pig[0]) == null, () -> "it does not live on: " + now);
            Rows.check(plot.level.addFreshEntity(pig[1]), () -> "nothing is known of its land, and it is not let in");
            Rows.check(minds.lock.guards(rows.life(pig[1])) == null, () -> "nothing is known of its land, and it can't be a guardian again");
            minds.lock.free(plot.level, land(plot, pig[1]), "its row is over");
            pig[1].discard();
        });
    }

    /** On honey it can't stand: once that is all its land has, it is gone and the land is open; and when there is stone again it is back, and the land locked. */
    private void spoiled(final Rows.Script s) {
        final Rows.Plot plot = s.plot;
        final Mob[] pig = new Mob[1];
        final ServerPlayer[] p = new ServerPlayer[1];
        s.run(() -> {
            pig[0] = guardian(plot, HOME);
            p[0] = plot.join("spoiler", IN).player;
        }).after(20, () -> {
            Rows.check(minds.lock.where(p[0]) != null && !p[0].gameMode.destroyBlock(at(plot, 14, 0)), () -> "the land isn't locked, so this shows nothing");
            plot.fill(0, 39, 0, 0, Blocks.HONEY_BLOCK);
            minds.lock.keeper.most = 0;
        }).after(Keeper.LOST - 20, () -> Rows.check(!land(plot, pig[0]).open, () -> "its land opens at once")).when("its land to open", 200, () -> land(plot, pig[0]).open, () -> {
            LOG.info("[instinct-test] guard-spoiled: a tick of looking for a place took {} µs at the most", minds.lock.keeper.most / 1000);
            Rows.check(plot.level.getEntity(pig[0].getUUID()) == null, () -> "its land is open, and it is still there");
            Rows.check(minds.lock.where(p[0]) == null, () -> "its land is open, and nobody tells them");
            Rows.check(p[0].gameMode.destroyBlock(at(plot, 14, 0)), () -> "its land is open, and nobody can dig there");
            plot.level.setBlock(at(plot, 14, 0), Blocks.HONEY_BLOCK.defaultBlockState(), 2); // with its middle over a hole it could stand on the honey about it
        }).after(Keeper.AGAIN + 100, () -> {
            Rows.check(land(plot, pig[0]).open && plot.level.getEntity(pig[0].getUUID()) == null, () -> "it came back, and can stand nowhere");
            plot.fill(0, 39, 0, 0, Blocks.STONE);
            p[0].setPos(plot.at(IN)); // honey is lower than stone, and who is stuck in a block falls through it
        }).when("it to come back", 300, () -> plot.level.getEntity(pig[0].getUUID()) != null, () -> { }).after(6, () -> {
            Rows.check(!land(plot, pig[0]).open, () -> "it is back, and its land is still open");
            Rows.check(minds.lock.where(p[0]) != null, () -> "it is back, and nobody tells them; they are at " + p[0].position().subtract(plot.at(0)));
            Rows.check(!p[0].gameMode.destroyBlock(at(plot, 14, 0)), () -> "it is back, and its land can be dug up");
        });
    }
}
