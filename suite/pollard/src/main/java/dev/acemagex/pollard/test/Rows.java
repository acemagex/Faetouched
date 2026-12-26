package dev.acemagex.pollard.test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.acemagex.heddle.api.FindContext;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.MadeEvent;
import dev.acemagex.heddle.api.Outputs;
import dev.acemagex.heddle.api.RuleContext;
import dev.acemagex.heddle.api.StillThere;
import dev.acemagex.heddle.api.Target;
import dev.acemagex.heddle.api.TargetFound;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.heddle.api.TargetQuery;
import dev.acemagex.heddle.api.TargetSpec;
import dev.acemagex.heddle.api.TargetView;
import dev.acemagex.heddle.api.Touched;
import dev.acemagex.heddle.api.TouchQuery;
import dev.acemagex.heddle.api.Verdict;
import dev.acemagex.pollard.rules.Lean;
import dev.acemagex.pollard.tree.FellOutcome;
import dev.acemagex.pollard.tree.TreeKind;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * The server's own rows ({@code /pollard test row <name>}, testing/world.json): what only a running world with Dynamic
 * Trees in it shows. Under Heddle's test switch only.
 */
public final class Rows {

    private static final Map<String, Consumer<Scene>> ROWS = new LinkedHashMap<>();
    private static final String OAK = "oak";
    /** The whole oak of the wood rows: 8 blocks of trunk and four limbs of 3, 12 logs and 5 sticks when chopped. */
    private static final int LIMB_UP = 4;
    /** One of Dynamic Trees' own oaks, as it writes the shape of a tree. */
    static final String GROWN = "JOJOOOJx+XfbPyy9xPvj+b0np9uZ9p+beePz98MP0yOJXU8xOPnkj9WJvWWJXWXvtv";

    private static boolean listening;
    /** While set, the guard of the tests refuses every touch, or the break event is called off. */
    private static boolean guarded;
    private static boolean calledOff;
    /** How many things whoever grades wood was told of since the row began, by how it was said to be. */
    private static final Map<ResourceLocation, Integer> TOLD = new HashMap<>();

    static {
        ROWS.put("finds", Rows::finds);
        ROWS.put("thin", Rows::thin);
        ROWS.put("guarded", Rows::guarded);
        ROWS.put("asked", Rows::asked);
        ROWS.put("ways", s -> ways(s, List.of(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST)));
        ROWS.put("leans", Rows::leans);
        ROWS.put("limbs", Rows::limbs);
        ROWS.put("tip", Rows::tip);
        ROWS.put("thick", Rows::thick);
        ROWS.put("grown", Rows::grown);
        ROWS.put("commanded", Rows::commanded);
        ROWS.put("chopped", Rows::chopped);
        FellRows.add(ROWS);
        LogRows.add(ROWS);
        CarryRows.add(ROWS);
        LeanRows.add(ROWS);
    }

    private Rows() {
    }

    public static Iterable<String> names() {
        return ROWS.keySet();
    }

    /** Runs a row by name; false when there is none. */
    public static boolean run(final ServerLevel level, final String name) {
        final Consumer<Scene> row = ROWS.get(name);
        if (row == null) return false;
        if (!listening) {
            listening = true;
            NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, e -> Scene.tick(e.getServer().overworld()));
            NeoForge.EVENT_BUS.addListener(BlockEvent.BreakEvent.class, e -> {
                if (calledOff) e.setCanceled(true);
            });
            NeoForge.EVENT_BUS.addListener(MadeEvent.class, e -> {
                if (e.process().getNamespace().equals("pollard")) TOLD.merge(e.process(), e.outputs().items().stream().mapToInt(ItemStack::getCount).sum(), Integer::sum);
            });
        }
        guarded = false;
        calledOff = false;
        TOLD.clear();
        final Scene s = new Scene(level, name);
        s.guard(() -> s.lay(() -> row.accept(s)));
        return true;
    }

    /** The tests' own touch guard, registered under the test switch only. */
    public static Verdict guard(final TouchQuery query) {
        return guarded ? Verdict.no(Component.literal("a test says no")) : Verdict.yes();
    }

    static void guarded(final boolean on) {
        guarded = on;
    }

    static Map<ResourceLocation, Integer> told() {
        return TOLD;
    }

    static void calledOff(final boolean on) {
        calledOff = on;
    }

    // ---- what the rows ask -----------------------------------------------------------------------------------------

    private static TargetSpec kind(final String settings) {
        final JsonObject json = JsonParser.parseString(settings).getAsJsonObject();
        json.addProperty("kind", TreeKind.ID.toString());
        return HeddleApi.targets().read(json, Set.of(), HeddleApi.rules()).getOrThrow(why -> new IllegalStateException("the kind was refused: " + why));
    }

    private static TargetFound touch(final Scene s, final TargetSpec kind, final BlockPos pos) {
        return kind.find(new FindContext(s.level, Optional.empty(), new Touched.Block(pos, Direction.WEST, Vec3.atCenterOf(pos))));
    }

    private static Target found(final Scene s, final TargetSpec kind, final BlockPos pos) {
        final TargetFound found = touch(s, kind, pos);
        s.check(found instanceof TargetFound.Found, "a touch at " + pos.subtract(s.base).toShortString() + " from the foot found no tree: " + found);
        return ((TargetFound.Found) found).target();
    }

    /** Fells the row's tree through the outcome, as a stint's end would. */
    private static void fell(final Scene s, final String toward, @Nullable final Player actor) {
        fell(s, toward, false, actor);
    }

    static void fell(final Scene s, final String toward, final boolean lies, @Nullable final Player actor) {
        final JsonObject json = new JsonObject();
        json.addProperty("type", FellOutcome.ID.toString());
        json.addProperty("toward", toward);
        if (lies) json.addProperty("log", true);
        final TargetIdentity tree = TargetIdentity.of(TreeKind.ID, s.level.dimension(), new TargetId.AtBlock(s.base));
        HeddleApi.rules().outcome(json).getOrThrow(why -> new IllegalStateException("the outcome was refused: " + why))
                .apply(RuleContext.of(s.level).target(TargetView.of(tree, Map.of())).actor(actor).build(), Outputs.none());
    }

    static void wholeOak(final Scene s) {
        s.trunk(OAK, 8, 8);
        for (final Direction out : Direction.Plane.HORIZONTAL) s.limb(OAK, LIMB_UP, out, 3, 5);
    }

    // ---- the target ------------------------------------------------------------------------------------------------

    /** A touch near the foot of the trunk is the tree, known by its lowest block; one on a limb, too high or beside it is not. */
    private static void finds(final Scene s) {
        s.trunk(OAK, 6, 8);
        s.limb(OAK, 2, Direction.EAST, 2, 3);
        final TargetSpec kind = kind("{}");
        for (final int up : new int[] {0, 2, 4}) {
            final Target t = found(s, kind, s.base.above(up));
            s.check(t.identity().id().equals(new TargetId.AtBlock(s.base)) && t.members().equals(List.of(s.base)), "the tree is known by " + t.identity().asKey() + ", not by its foot");
        }
        for (final BlockPos no : List.of(s.base.above(5), s.base.above(6), s.base.offset(1, 2, 0), s.base.below(), s.base.west())) {
            s.check(touch(s, kind, no) instanceof TargetFound.NotThis, "a touch at " + no.subtract(s.base).toShortString() + " from the foot is no tree's trunk");
        }
        final TargetQuery query = new TargetQuery(s.level.getServer(), found(s, kind, s.base));
        final Map<String, Double> numbers = kind.numbers(query);
        s.check(numbers.equals(Map.of("radius", 6.0, "height", 8.0, "lean", Lean.at(s.base).degrees())), "its numbers are " + numbers);
        s.check(kind.stillThere(query) == StillThere.THERE, "it is not there");
        s.check(kind.claimBlocks().contains(s.level.getBlockState(s.base).getBlock()) && !kind.claimBlocks().contains(Blocks.OAK_LOG), "the kind claims the wrong blocks");
        s.ok();
    }

    /** A thin or short tree is refused with a word, and another species passed over, each as the file says. */
    private static void thin(final Scene s) {
        // a birch: in a swamp Dynamic Trees takes a plain oak for a swamp oak
        s.trunk("birch", 4, 4);
        s.check(touch(s, kind("{}"), s.base) instanceof TargetFound.Refused, "a trunk of radius 4 was not refused");
        found(s, kind("{\"min_radius\":4}"), s.base);
        s.check(touch(s, kind("{\"min_radius\":4,\"min_height\":5}"), s.base) instanceof TargetFound.Refused, "a trunk of 4 blocks was not refused where 5 are asked");
        found(s, kind("{\"min_radius\":4,\"min_height\":4,\"species\":[\"dynamictrees:birch\"]}"), s.base);
        s.check(touch(s, kind("{\"min_radius\":4,\"species\":[\"dynamictrees:oak\"]}"), s.base) instanceof TargetFound.NotThis, "a birch was taken for an oak");
        s.ok();
    }

    // ---- whether it may be felled ------------------------------------------------------------------------------------

    /** Where a guard says no the tree stands, whoever fells it. */
    private static void guarded(final Scene s) {
        s.trunk(OAK, 6, 6);
        guarded = true;
        fell(s, "north", null);
        fell(s, "north", s.feller(GameType.SURVIVAL, Direction.NORTH));
        guarded = false;
        s.check(s.falling().isEmpty() && s.stands(), "it was felled against a guard's no");
        s.ok();
    }

    /** Where the game's break event is called off, as a claim does it, a player fells nothing; else they do. */
    private static void asked(final Scene s) {
        s.trunk(OAK, 6, 6);
        final FakePlayer p = s.feller(GameType.SURVIVAL, Direction.NORTH);
        calledOff = true;
        fell(s, "north", p);
        calledOff = false;
        s.check(s.falling().isEmpty() && s.stands(), "it was felled though the break was called off");
        fell(s, "north", p);
        s.check(s.falling().size() == 1, "it was not felled once it might be");
        s.ok();
    }

    // ---- the fall --------------------------------------------------------------------------------------------------

    /** It lies down the way it was told, on what stands there and on nothing else, and leaves neither stump nor soil. */
    private static void ways(final Scene s, final List<Direction> left) {
        if (left.isEmpty()) {
            s.ok();
            return;
        }
        final Direction way = left.get(0);
        s.trunk(OAK, 8, 8);
        final Map<Direction, Pig> pigs = new EnumMap<>(Direction.class);
        for (final Direction d : Direction.Plane.HORIZONTAL) pigs.put(d, s.pig(s.base.relative(d, 4)));
        fell(s, way.getSerializedName(), null);
        s.check(s.way() == way, "told to fall " + way + " it falls " + s.way());
        s.fallen(() -> {
            pigs.forEach((d, pig) -> s.check(Scene.hurt(pig) == (d == way), "told to fall " + way + " it " + (d == way ? "missed" : "hit") + " the pig to the " + d));
            s.check(!s.stands(), "something of it still stands");
            s.gave(Items.OAK_LOG, 8, 0);
            s.lay(() -> ways(s, left.subList(1, left.size())));
        });
    }

    /** Told to fall as it leans it does, and told to fall away from the player it falls the way they face. */
    private static void leans(final Scene s) {
        final Direction lean = Lean.at(s.base).toward();
        s.trunk(OAK, 6, 6);
        fell(s, "lean", null);
        s.check(s.way() == lean, "it leans " + lean + " and falls " + s.way());
        s.lay(() -> {
            s.trunk(OAK, 6, 6);
            fell(s, "away", s.feller(GameType.SURVIVAL, lean.getOpposite()));
            s.check(s.way() == lean.getOpposite(), "the player faces " + lean.getOpposite() + " and it falls " + s.way());
            s.ok();
        });
    }

    // ---- the wood --------------------------------------------------------------------------------------------------

    /** The limb it falls on breaks into sticks; the wood is as much as chopping gives. */
    private static void limbs(final Scene s) {
        wholeOak(s);
        fell(s, "north", null);
        s.fallen(() -> {
            // 51,968 voxels less the north limb's 4,800: 11 logs and 4 sticks; the whole is worth 101 sticks, the kept 92
            s.gave(Items.OAK_LOG, 11, 13);
            s.ok();
        });
    }

    /** A limb at the side breaks as well where its tip comes to lie in stone, and not where it comes to lie in leaves. */
    private static void tip(final Scene s) {
        wholeOak(s);
        s.level.setBlockAndUpdate(s.base.offset(3, 0, -LIMB_UP), Blocks.STONE.defaultBlockState());
        s.level.setBlockAndUpdate(s.base.offset(-3, 0, -LIMB_UP), Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
        fell(s, "north", null);
        s.fallen(() -> {
            // two limbs of 4,800 less: 10 logs and 2 sticks, worth 82 of the 101
            s.gave(Items.OAK_LOG, 10, 21);
            s.ok();
        });
    }

    /** A trunk thicker than a block is found by its bark, and all of it falls. */
    private static void thick(final Scene s) {
        s.trunk("dark_oak", 12, 6);
        final Target t = found(s, kind("{}"), s.base.offset(1, 1, 1));
        s.check(t.members().equals(List.of(s.base)), "its bark is known by " + t.identity().asKey() + ", not by the foot of the trunk");
        fell(s, "west", null);
        s.check(s.way() == Direction.WEST, "it falls " + s.way());
        s.fallen(() -> {
            s.check(!s.stands(), "something of it still stands");
            s.gave(Items.DARK_OAK_LOG, 13, 4);
            s.ok();
        });
    }

    /** A grown oak, leaves and all, gives as much wood whichever of the four ways it falls as when it is chopped, and more of it in sticks. */
    private static void grown(final Scene s) {
        s.grown(OAK, GROWN);
        s.feller(GameType.SURVIVAL, Direction.NORTH).gameMode.destroyBlock(s.base);
        s.until(20, () -> !s.falling().isEmpty(), "the chopped tree to fall", () -> {
            final int[] chopped = s.wood();
            s.check(chopped[0] >= 3, "the grown tree is a small one: " + chopped[0] + " logs");
            s.lay(() -> grownFalls(s, chopped, 0, List.of(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST)));
        });
    }

    private static void grownFalls(final Scene s, final int[] chopped, final int broke, final List<Direction> left) {
        final Direction way = left.get(0);
        s.grown(OAK, GROWN);
        found(s, kind("{\"min_radius\":1}"), s.base);
        fell(s, way.getSerializedName(), null);
        s.check(s.way() == way, "told to fall " + way + " it falls " + s.way());
        final int[] felled = s.wood();
        s.check(felled[0] * 8 + felled[1] == chopped[0] * 8 + chopped[1],
                "chopped it gives " + chopped[0] + " logs and " + chopped[1] + " sticks, felled " + way + " " + felled[0] + " and " + felled[1]);
        final int more = broke + felled[1] - chopped[1];
        if (left.size() > 1) {
            s.lay(() -> grownFalls(s, chopped, more, left.subList(1, left.size())));
            return;
        }
        s.check(more > 0, "no branch of it broke, whichever way it fell");
        s.fallen(() -> {
            s.check(!s.stands(), "something of it still stands");
            s.ok();
        });
    }

    /** The two commands take a tree by any part of it, the end of a limb too. */
    private static void commanded(final Scene s) {
        wholeOak(s);
        final BlockPos end = s.base.offset(3, LIMB_UP, 0);
        s.check(command(s, "pollard tree", end) && s.falling().isEmpty(), "/pollard tree read no tree at the end of a limb");
        s.check(!command(s, "pollard tree", s.base.offset(6, 0, 6)), "/pollard tree read a tree in the air");
        s.check(command(s, "pollard fell south", end), "/pollard fell found no tree at the end of a limb");
        s.check(s.way() == Direction.SOUTH, "told to fall south it falls " + s.way());
        s.ok();
    }

    private static boolean command(final Scene s, final String command, final BlockPos at) {
        final boolean[] done = new boolean[1];
        s.level.getServer().getCommands().performPrefixedCommand(s.level.getServer().createCommandSourceStack().withLevel(s.level).withCallback((so, result) -> done[0] = so),
                command + " " + at.getX() + " " + at.getY() + " " + at.getZ());
        return done[0];
    }

    /** Chopped the ordinary way it falls as Dynamic Trees has it, for as much wood; the target is gone at once, and unknown where nothing is loaded. */
    private static void chopped(final Scene s) {
        wholeOak(s);
        final TargetSpec kind = kind("{}");
        final TargetQuery query = new TargetQuery(s.level.getServer(), found(s, kind, s.base));
        final BlockPos far = s.base.offset(4096, 0, 4096);
        final Target away = new Target(TargetIdentity.of(TreeKind.ID, s.level.dimension(), new TargetId.AtBlock(far)), List.of(far), query.target().data());
        s.check(kind.stillThere(new TargetQuery(s.level.getServer(), away)) == StillThere.UNKNOWN && !s.level.isLoaded(far), "a tree in no loaded chunk is not left unknown");
        s.feller(GameType.SURVIVAL, Direction.NORTH).gameMode.destroyBlock(s.base);
        s.until(20, () -> !s.falling().isEmpty(), "the chopped tree to fall", () -> {
            s.check(kind.stillThere(query) == StillThere.GONE, "the chopped tree is still there");
            s.fallen(() -> {
                s.gave(Items.OAK_LOG, 12, 5);
                s.ok();
            });
        });
    }
}
