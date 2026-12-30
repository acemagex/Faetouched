package trulytiny;

import com.google.gson.JsonObject;
import dev.acemagex.nock.arrow.TrueStep;
import dev.acemagex.nock.rules.Truing;
import dev.acemagex.stint.golem.GolemThings;
import dev.acemagex.stint.golem.Golem;
import dev.acemagex.stint.api.ActResult;
import dev.acemagex.stint.api.RecordView;
import dev.acemagex.stint.api.StepState;
import dev.acemagex.stint.api.StepView;
import dev.acemagex.stint.api.StintApi;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Stint's golem at Nock's fletching table: the player makes a sheaf of arrows wearing the charm, and a golem makes the next ones. Every use of an item
 * goes through the server's own handling of a click. Compiled only for {@code --golem}, since it names classes of Nock and Stint.
 */
final class Golems implements Runnable {

    private static final int Y = Held.FLOOR;
    /** The player stands at the middle; before them the golem's place, and before that the table. */
    private static final BlockPos STAND = new BlockPos(0, Y, 0), PLACE = STAND.north(), TABLE = PLACE.north(), CHEST = PLACE.east(), HEARTH = PLACE.west();

    private final Driver d;
    private final Scene scene;
    private final Minecraft mc = Minecraft.getInstance();
    private double score;

    Golems(final Driver d, final Scene scene) {
        this.d = d;
        this.scene = scene;
    }

    @Override
    public void run() {
        Held.floor(d);
        d.section("a sheaf by hand");
        stand(0.5, 0.5, 180, 40);
        d.command("gamemode survival");
        d.command("clear @s");
        d.command("stint golem on");
        d.command("stint golem setup");
        d.server(() -> {
            final ServerPlayer p = Driver.player();
            final ItemStack charm = take(p, GolemThings.CHARM.get(), 1);
            p.setItemInHand(InteractionHand.OFF_HAND, charm);
            use(p, Items.FLINT, 4, TABLE, Direction.UP);
            if (sheaf().isEmpty()) throw new IllegalStateException("no sheaf begins on the table");
        });
        d.ticks(20);
        d.client(() -> Driver.shot("golem-0-by-hand"));
        final boolean[] over = new boolean[1];
        final int[] waited = {0};
        d.until(() -> {
            if (++waited[0] % 2 == 0) Driver.server().submit(() -> over[0] = tap()).join();
            return over[0];
        });
        d.section("a golem is woken");
        d.server(() -> {
            final ServerPlayer p = Driver.player();
            final ItemStack blank = take(p, GolemThings.BLANK.get(), 1);
            p.setItemInHand(InteractionHand.MAIN_HAND, blank);
            p.gameMode.useItem(p, p.level(), blank, InteractionHand.MAIN_HAND);
            if (!p.getMainHandItem().is(GolemThings.RECORDING)) throw new IllegalStateException("the blank did not become a recording: " + p.getMainHandItem());
            final ItemStack recording = p.getMainHandItem();
            p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            use(p, Items.COAL, 4, HEARTH, Direction.UP);
            use(p, GolemThings.BODY.get(), 1, PLACE.below(), Direction.UP);
            p.setItemInHand(InteractionHand.MAIN_HAND, recording);
            golem().interact(p, InteractionHand.MAIN_HAND);
            if (golem().work().craft() == null) throw new IllegalStateException("the golem did not learn");
            p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        });
        d.section("it works");
        // from aside and behind, so that chest, golem, table and hearth are all seen
        stand(3.2, 1.6, 128, 22);
        working(6, "golem-1-at-work");
        stand(-2.2, -3.6, -48, 25);
        working(12, "golem-2-from-before");
        // looked at, it says what it makes
        d.client(() -> mc.options.hideGui = false);
        stand(0.5, 1.8, 180, 2);
        working(4, "golem-3-says");
        final int[] at = {0};
        d.until(() -> {
            if (++at[0] % 20 == 0) Driver.server().submit(() -> over[0] = sheaves() >= 2).join();
            else over[0] = false;
            return over[0];
        });
        d.server(() -> {
            final JsonObject o = Driver.part("golem");
            o.addProperty("taught", score);
            o.addProperty("sheaves", sheaves());
            final ItemStack made = arrows();
            o.addProperty("arrows", made.toString() + made.getComponentsPatch());
            Driver.say(o);
        });
    }

    /** Waits until so many acts of a piece are played, and takes the picture. */
    private void working(final int acts, final String name) {
        final boolean[] so = new boolean[1];
        d.until(() -> {
            Driver.server().submit(() -> so[0] = golem().work().played() >= acts).join();
            return so[0];
        });
        d.ticks(2);
        d.client(() -> Driver.shot(name));
    }

    private void stand(final double x, final double z, final float yaw, final float pitch) {
        scene.place(x, Y, z, yaw, pitch, false);
        d.ticks(4);
    }

    // ---- on the server's thread -----------------------------------------------------------------------------------

    private static ItemStack take(final ServerPlayer p, final Item what, final int count) {
        for (final ItemStack s : p.getInventory().items) if (s.is(what)) return s.split(count);
        throw new IllegalStateException("the player has no " + what);
    }

    /** A right click on a block with this in the hand; what is left goes back into the pack. */
    private static void use(final ServerPlayer p, final Item what, final int count, final BlockPos at, final Direction face) {
        final ItemStack held = take(p, what, count);
        p.setItemInHand(InteractionHand.MAIN_HAND, held);
        final InteractionResult said = p.gameMode.useItemOn(p, p.level(), held, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(at).relative(face, 0.5), face, at, false));
        if (!said.consumesAction()) throw new IllegalStateException("a click with " + what + " did nothing: " + said);
        final ItemStack left = p.getMainHandItem();
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        p.getInventory().add(left);
    }

    private static Optional<RecordView> sheaf() {
        return StintApi.records(Driver.server()).at(Scene.level().dimension(), TABLE).filter(r -> !r.released());
    }

    /** Taps the part that stands highest over the line, once it does; true when the sheaf is done. */
    private boolean tap() {
        final Optional<RecordView> r = sheaf();
        if (r.isEmpty()) return true;
        final StepView step = r.get().steps().stream().filter(s -> s.state() == StepState.PENDING).findFirst().orElseThrow();
        final Truing arrow = step.shown().flatMap(t -> TrueStep.State.CODEC.parse(NbtOps.INSTANCE, t).result()).flatMap(TrueStep.State::truing).orElseThrow();
        final double angle = Truing.angle(Scene.level().getGameTime(), 0);
        for (final Truing.Part part : Truing.Part.values()) {
            if (arrow.off(part).isTrue() || arrow.off(part).height(angle) < 0.97 * arrow.off(part).size()) continue;
            if (StintApi.stints().act(Driver.player(), r.get().identity(), step.id(), new TrueStep.Act.Tap(part, angle)) instanceof ActResult.Refused no) throw new IllegalStateException(no.reason().getString());
            score = Driver.round(arrow.tapped(part, angle).score());
            break;
        }
        return false;
    }

    private static Golem golem() {
        return Scene.level().getEntitiesOfClass(Golem.class, new AABB(PLACE).inflate(2)).getFirst();
    }

    private static ItemStack arrows() {
        final Container chest = (Container) Scene.level().getBlockEntity(CHEST);
        for (int i = 0; i < chest.getContainerSize(); i++) if (BuiltInRegistries.ITEM.getKey(chest.getItem(i).getItem()).toString().equals("nock:arrow")) return chest.getItem(i);
        return ItemStack.EMPTY;
    }

    /** Sheaves of four arrows in the chest, as one stack: two of the same worth lie together. */
    private static int sheaves() {
        if (!Scene.level().getBlockState(TABLE).is(Blocks.FLETCHING_TABLE)) throw new IllegalStateException("the table is gone");
        return arrows().getCount() / 4;
    }
}
