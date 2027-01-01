package wicketlook;

import dev.acemagex.wicket.client.door.Beyond;
import dev.acemagex.wicket.client.door.Leaving;
import dev.acemagex.wicket.client.flight.Passage;
import dev.acemagex.wicket.room.Building;
import dev.acemagex.wicket.room.Frame;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.FileTime;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.client.GuiMessage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.locale.Language;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.DirectoryLock;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * The world in which the castle is built on: its door, harmed in every way that a player, a command or a mod has, and the ways into
 * that world and out of it. A second start of the game looks at the castle that was saved there.
 */
final class WorksPart {
    private static final Minecraft MC = Minecraft.getInstance();
    private static final String OWN = "wickets_castle", OTHER = "look";
    /** A place in the hall where nothing stands, and the one before where somebody arrives: they stand on z 5 and 6. */
    private static final BlockPos MARK = new BlockPos(0, 101, 8), AHEAD = new BlockPos(0, 101, 4);
    /** One of the door's stones, a place in its opening, and their neighbours that anybody may change. */
    private static final BlockPos STONE = new BlockPos(2, 102, -1), OPEN = new BlockPos(0, 101, -1), BESIDE = new BlockPos(3, 102, -1), BEFORE = new BlockPos(0, 101, 0);

    private final Scene s;
    private Frame door;
    /** The land of a world was kept behind the castle's door since the last look. */
    private boolean keptBehind;
    private FileTime first;
    /** In how many ticks the player saw something wrong about the door, while it is counted. */
    private int seenWrong;
    private boolean counts;

    WorksPart(Scene s) {
        this.s = s;
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, e -> {
            keptBehind |= Leaving.isOn();
            if (counts && MC.level != null && wrong(MC.level) > 0) seenWrong++;
        });
    }

    void play() {
        s.first();
        s.lend();
        hall();

        s.section++;
        s.act("a new world, beside the castle", () -> {
            // or the castle ends as the player goes into the world, and the lent one can't be started again
            Scene.keep("ALWAYS");
            s.clear();
            LevelSettings l = new LevelSettings(OTHER, GameType.CREATIVE, false, Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT);
            MC.createWorldOpenFlows().createFreshLevel(OTHER, l, new WorldOptions(7, false, false), WorldPresets::createNormalWorldDimensions, null);
        });
        through();
        edit("from a world that was entered through the door");
        harm();
        save();

        s.section++;
        s.act("out, and into another world without a castle", () -> {
            Scene.fact("saved: the castle that had rested is ended, so the next one is new", s.ended(), s.castle.state());
            leave();
            MC.createWorldOpenFlows().openWorld(OTHER, () -> { });
        });
        s.inTheWorld();
        s.ticks(40);
        edit("from a world that was opened without a castle");
        s.act("look", () -> Scene.fact("the building world is as it was left", MC.level.getBlockState(MARK).is(Blocks.GOLD_BLOCK), MC.level.getBlockState(MARK)));

        s.section++;
        s.act("back to a castle", () -> {
            s.castle.begin(s.lent = new Lent(s.castleDir));
            DoorPart.byTheMenu();
        });
        hall();
        choose(OWN);
        through();
        s.act("look", () -> {
            Scene.fact("the building world behind the door: it is entered like any other, in creative", own() && MC.gameMode.getPlayerMode() == GameType.CREATIVE, MC.player.position());
            keptBehind = false;
        });
        command("there, /fill over the whole door", "fill -2 100 -2 2 105 -1 minecraft:gold_block", 5);
        home();
        s.act("look", () -> Scene.fact("control: leaving a world for the castle keeps its land behind the door, and is seen here", keptBehind, ""));
        choose(OWN);
        s.until("the door is open", 300, () -> { s.repairs(); return FlightPart.door().state().stage() == Beyond.Stage.READY; });
        edit("in the castle, while the building world waits behind its door");

        s.section++;
        home();
        choose(OTHER);
        edit("in the castle, while the game reads another world for its door");
        s.act("look", () -> Scene.fact("the world that was being read is let go of", !isHeld(OTHER), ""));
    }

    /** The next start of the game. Wicket's own way of starting a castle copies the file; here a castle is lent, so it is laid there. */
    void next() {
        s.act("the castle's file", () -> {
            try {
                Path to = s.castleDir.resolve(Building.OWN);
                Files.createDirectories(to.getParent());
                Files.copy(Path.of(Building.OWN), to, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException x) { throw new IllegalStateException(x); }
        });
        s.first();
        s.lend();
        hall();
        s.act("look", () -> {
            read();
            Scene.fact("the next start: the castle is the saved one, with the block that was put into it", MC.level.getBlockState(MARK).is(Blocks.GOLD_BLOCK), MC.level.getBlockState(MARK));
            Scene.fact("the next start: its door is whole", wrong(MC.level) == 0, wrong(MC.level));
            Scene.shot("next");
        });
    }

    // ---------------------------------------------------------------- the ways

    private void hall() {
        s.until("the way in begins", 420, () -> Scene.is("Arrival"));
        s.until("the player is in the hall", 90, () -> MC.screen == null && FlightPart.door().inCastle());
        s.ticks(20);
    }

    /** Out of a world by the game's own menu. The castle has rested, so it takes the player at once. */
    private void home() {
        s.act("leave it by the menu", DoorPart::byTheMenu);
        s.until("the player is in the hall", 90, () -> MC.screen == null && FlightPart.door().inCastle());
        s.until("nothing lies behind the door any more", 60, () -> FlightPart.door().closed());
        s.ticks(20);
    }

    private void choose(String world) { s.act("choose " + world, () -> FlightPart.door().choose(new Beyond.Save(world))); }

    private static boolean isHeld(String world) {
        try { return DirectoryLock.isLocked(MC.getLevelSource().getLevelPath(world)); } catch (OverlappingFileLockException x) { return true; } catch (IOException x) { throw new IllegalStateException(x); }
    }

    private void through() {
        s.until("the door is open", 300, () -> { s.repairs(); return FlightPart.door().state().stage() == Beyond.Stage.READY; });
        s.ticks(60);
        s.act("through the door", () -> Passage.in(() -> { }));
        s.until("in the world behind it", 30, () -> !FlightPart.door().inCastle());
        s.inTheWorld();
        s.ticks(100);
    }

    private static void leave() {
        MC.level.disconnect();
        MC.disconnect();
    }

    private void edit(String from) {
        s.until("/wicket castle edit, " + from, 30, () -> {
            if (from.contains("reads") && !(Boolean) DoorPart.field("Reading", null, "waits")) return false;
            keptBehind = false;
            read();
            MC.player.connection.sendCommand("wicket castle edit");
            return true;
        });
        s.until("in the building world", 300, () -> { s.repairs(); return MC.level != null && MC.player != null && MC.screen == null && !FlightPart.door().inCastle() && own() && MC.level.getBlockState(STONE) == door.blocks().get(STONE); });
        s.ticks(60);
        s.act("look", () -> {
            read();
            Scene.fact("edit " + from + ": in the building world, in creative", MC.gameMode.getPlayerMode() == GameType.CREATIVE && MC.player.getY() > 99, MC.player.position());
            Scene.fact("edit " + from + ": no world's land was kept behind a door that nobody goes to", !keptBehind, "");
            whole("edit " + from);
        });
    }

    private static boolean own() {
        return MC.getSingleplayerServer() != null && Files.isRegularFile(MC.getSingleplayerServer().getWorldPath(LevelResource.ROOT).resolve(Building.PLAN));
    }

    // ---------------------------------------------------------------- the door

    private void read() {
        try { door = Building.door(); } catch (IOException x) { throw new IllegalStateException(x); }
    }

    private long wrong(BlockGetter l) { return door.blocks().entrySet().stream().filter(e -> l.getBlockState(e.getKey()) != e.getValue()).count(); }

    private static <T> T there(Function<ServerLevel, T> asks) {
        var server = MC.getSingleplayerServer();
        return server.submit(() -> asks.apply(server.overworld())).join();
    }

    private static void does(Consumer<ServerLevel> what) { there(l -> { what.accept(l); return true; }); }

    private void whole(String after) {
        long server = there(this::wrong), client = wrong(MC.level);
        Scene.fact(after + ": the door is whole", server == 0 && client == 0, server + " blocks are wrong, and " + client + " for the player");
    }

    private void command(String name, String command, int ticks) {
        s.act(name, () -> MC.player.connection.sendCommand(command));
        s.ticks(ticks);
        s.act("look", () -> whole(name));
    }

    /** As a hand does it: what the player sees at once, and what the world says later. */
    private void use(String name, Item with, BlockPos at, Direction face, Vec3 where, Runnable look) {
        s.act("in the hand", () -> {
            MC.player.getInventory().selected = 0;
            MC.player.getInventory().setItem(0, new ItemStack(with));
            MC.gameMode.handleCreativeModeItemAdd(new ItemStack(with), 36);
        });
        s.ticks(5);
        s.act(name, () -> MC.gameMode.useItemOn(MC.player, InteractionHand.MAIN_HAND, new BlockHitResult(where, face, at, false)));
        s.ticks(10);
        s.act("look", look);
    }

    private static long hangs(int x) {
        return there(l -> (long) l.getEntitiesOfClass(HangingEntity.class, new AABB(x - 1, 100, -2, x + 2, 106, 1)).size());
    }

    private static long stones(ServerLevel l) { return BlockPos.betweenClosedStream(-7, 97, -3, 8, 108, 8).filter(p -> !l.getBlockState(p).isAir()).count(); }

    private void harm() {
        s.section++;
        command("the player a step before the door", "tp @s 0.5 101.0 2.5 180 10", 20);

        s.act("by hand, a stone of the frame", () -> {
            MC.gameMode.startDestroyBlock(STONE, Direction.SOUTH);
            Scene.fact("by hand: the player doesn't even see it go", wrong(MC.level) == 0, wrong(MC.level));
            Scene.fact("by hand: one line says why", over().equals(I18n.get("wicket.works.door")), over());
            MC.gameMode.stopDestroyBlock();
        });
        s.ticks(10);
        s.act("its neighbour", () -> { whole("by hand"); MC.gameMode.startDestroyBlock(BESIDE, Direction.SOUTH); MC.gameMode.stopDestroyBlock(); });
        s.ticks(10);
        s.act("look", () -> Scene.fact("control: the stone beside the frame goes", there(l -> l.getBlockState(BESIDE).isAir()), ""));

        use("a block into the opening", Items.GOLD_BLOCK, OPEN.below(), Direction.UP, OPEN.getBottomCenter(), () -> whole("a block into the opening"));
        use("a block before it", Items.GOLD_BLOCK, BEFORE.below(), Direction.UP, BEFORE.getBottomCenter(), () -> {
            Scene.fact("control: a block before the opening stays", there(l -> l.getBlockState(BEFORE).is(Blocks.GOLD_BLOCK)), "");
            does(l -> l.removeBlock(BEFORE, false));
        });
        use("a painting into the opening", Items.PAINTING, OPEN.above().north(), Direction.SOUTH, new Vec3(0.5, 102.5, -1), () -> Scene.fact("a painting on the wall behind the opening is refused", hangs(0) == 0, hangs(0)));
        use("a painting beside the door", Items.PAINTING, new BlockPos(-4, 102, -1), Direction.SOUTH, new Vec3(-3.5, 102.5, 0), () -> Scene.fact("control: a painting beside the door hangs", hangs(-4) == 1, hangs(-4)));

        command("/fill over the whole door", "fill -2 100 -2 2 105 -1 minecraft:gold_block", 5);
        command("/fill with air", "fill -3 101 -2 2 105 -1 minecraft:air", 5);
        s.act("look", () -> Scene.fact("control: /fill took what lies beside the frame", there(l -> l.getBlockState(new BlockPos(-3, 103, -1)).isAir()), ""));
        command("/setblock, a chest in the opening", "setblock 0 101 -1 minecraft:chest", 5);

        s.act("past every event, into the land itself", () -> does(l -> {
            l.getChunkAt(STONE).setBlockState(STONE, Blocks.GOLD_BLOCK.defaultBlockState(), false);
            l.getChunkAt(OPEN).setBlockState(OPEN, Blocks.GOLD_BLOCK.defaultBlockState(), false);
        }));
        s.ticks(5);
        s.act("look", () -> whole("past every event"));

        s.act("water", () -> {
            counts = true;
            does(l -> l.setBlockAndUpdate(new BlockPos(0, 101, 1), Blocks.WATER.defaultBlockState()));
        });
        s.ticks(60);
        s.act("look", () -> {
            counts = false;
            Scene.fact("water: none stands in the opening, and the player sees none", there(this::wrong) == 0 && wrong(MC.level) == 0, "it was seen there in " + seenWrong + " of 60 ticks");
            Scene.fact("control: the water has come as far as the door", there(l -> !l.getFluidState(BEFORE).isEmpty()), "");
            // removeBlock leaves the water that was in the block, and so water itself
            does(l -> l.setBlockAndUpdate(new BlockPos(0, 101, 1), Blocks.AIR.defaultBlockState()));
        });
        // or it keeps the explosion from the floor
        s.until("the water is gone", 20, () -> there(l -> BlockPos.betweenClosedStream(-8, 101, -1, 8, 101, 9).allMatch(p -> l.getFluidState(p).isEmpty())));
        s.ticks(5);

        s.act("pistons", () -> does(l -> {
            l.setBlockAndUpdate(BESIDE, Blocks.PISTON.defaultBlockState().setValue(PistonBaseBlock.FACING, Direction.WEST));
            l.setBlockAndUpdate(BESIDE.above(2), Blocks.PISTON.defaultBlockState().setValue(PistonBaseBlock.FACING, Direction.SOUTH));
            l.setBlockAndUpdate(BESIDE.above(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        }));
        s.ticks(20);
        s.act("look", () -> {
            whole("a piston against the frame");
            Scene.fact("a piston against the frame: it doesn't move", !there(l -> l.getBlockState(BESIDE).getValue(PistonBaseBlock.EXTENDED)), "");
            Scene.fact("control: the one beside it does", there(l -> l.getBlockState(BESIDE.above(2)).getValue(PistonBaseBlock.EXTENDED)), "");
        });

        s.act("an explosion before the door", () -> {
            long[] n = there(l -> {
                long before = stones(l);
                l.explode(null, 0.5, 102.5, 0.6, 6, Level.ExplosionInteraction.TNT);
                return new long[] {before - stones(l), wrong(l)};
            });
            Scene.fact("control: an explosion takes what stands round the door", n[0] > 0, n[0] + " blocks");
            Scene.fact("an explosion: no stone of the door goes even for a tick, so none lies about", n[1] == 0, n[1]);
        });
        s.ticks(20);
        s.act("look", () -> {
            whole("an explosion");
            Scene.shot("harmed");
        });
        // the hall again, as far as one has to walk on it
        command("the floor again", "fill -5 94 0 5 100 6 minecraft:stone", 5);
        command("and the room over it", "fill -5 101 0 5 106 6 minecraft:air", 5);
    }

    // ---------------------------------------------------------------- saving

    private void save() {
        s.section++;
        s.act("the place of arrival walled in", () -> does(l -> {
            BlockPos.betweenClosed(-1, 101, 4, 1, 103, 7).forEach(p -> { if (p.getX() != 0 || p.getY() == 103 || p.getZ() == 4 || p.getZ() == 7) l.setBlockAndUpdate(p, Blocks.STONE.defaultBlockState()); });
            l.setBlockAndUpdate(MARK, Blocks.GOLD_BLOCK.defaultBlockState());
        }));
        s.ticks(20);
        s.act("/wicket castle save", () -> {
            Scene.fact("the place of arrival isn't protected", there(l -> l.getBlockState(AHEAD).is(Blocks.STONE)), "");
            Scene.fact("there is no castle of the player's yet", !Files.exists(Path.of(Building.OWN)), "");
            MC.player.connection.sendCommand("wicket castle save");
        });
        s.until("it is saved", 60, () -> Files.exists(Path.of(Building.OWN)) && said("wicket.works.saved") > 0);
        s.ticks(20);
        s.act("the walls away, and once more", () -> {
            Scene.fact("save: one line says that nobody gets to the door, and it is saved all the same", said("wicket.works.no_way") == 1, said("wicket.works.no_way") + " lines");
            Scene.shot("warned");
            try { first = Files.getLastModifiedTime(Path.of(Building.OWN)); } catch (IOException x) { throw new IllegalStateException(x); }
            does(l -> BlockPos.betweenClosed(-1, 101, 4, 1, 103, 7).forEach(p -> l.removeBlock(p, false)));
            MC.player.connection.sendCommand("wicket castle save");
        });
        s.until("it is saved again", 60, () -> said("wicket.works.saved") > 1);
        s.ticks(20);
        s.act("look", () -> {
            try {
                Scene.fact("save: the file is a new one, and nothing is said about the way", Files.getLastModifiedTime(Path.of(Building.OWN)).compareTo(first) > 0 && said("wicket.works.no_way") == 1, Files.size(Path.of(Building.OWN)) / 1024 + " KB, " + said("wicket.works.no_way") + " lines");
            } catch (IOException x) { throw new IllegalStateException(x); }
        });
    }

    /** How many lines of the chat hold the beginning of these words. */
    private static long said(String key) {
        // not by I18n: that one wants the numbers that belong into it
        String words = Language.getInstance().getOrDefault(key), begins = words.substring(0, Math.min(20, words.length()));
        return WorksPart.<List<GuiMessage>>of(ChatComponent.class, MC.gui.getChat(), "allMessages").stream().filter(m -> m.content().getString().contains(begins)).count();
    }

    /** The line over the hotbar. */
    private static String over() {
        net.minecraft.network.chat.Component c = of(Gui.class, MC.gui, "overlayMessageString");
        return c == null ? "" : c.getString();
    }

    @SuppressWarnings("unchecked")
    private static <T> T of(Class<?> c, Object o, String field) {
        try {
            Field f = c.getDeclaredField(field);
            f.setAccessible(true);
            return (T) f.get(o);
        } catch (ReflectiveOperationException x) { throw new IllegalStateException(x); }
    }
}
