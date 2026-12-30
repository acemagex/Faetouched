package trulytiny;

import com.google.gson.JsonObject;
import dev.acemagex.nock.arrow.TrueStep;
import dev.acemagex.nock.rules.Truing;
import dev.acemagex.stint.golem.GolemThings;
import dev.acemagex.stint.golem.Golem;
import dev.acemagex.stint.api.ActResult;
import dev.acemagex.stint.api.StepState;
import dev.acemagex.stint.api.StintApi;
import dev.acemagex.stint.api.StintStart;
import dev.acemagex.heddle.api.Touched;
import dev.acemagex.stint.api.client.ClientRecord;
import dev.acemagex.stint.api.client.ClientStep;
import dev.acemagex.stint.api.client.StintClientApi;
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
    private boolean done;
    /** So many taps the sheaf by hand took. */
    private int taps;

    Golems(final Driver d, final Scene scene) {
        this.d = d;
        this.scene = scene;
    }

    @Override
    public void run() {
        Held.floor(d);
        d.section("a sheaf by hand");
        stand(0.5, 0.5, 180, 20);
        d.command("gamemode survival");
        d.command("clear @s");
        d.command("stint golem on");
        d.command("stint golem setup");
        d.server(() -> {
            final ServerPlayer p = Driver.player();
            final ItemStack charm = take(p, GolemThings.CHARM.get(), 1);
            p.setItemInHand(InteractionHand.OFF_HAND, charm);
            // a stint begins by a click that a client says nothing else took: here it is handed over as Stint gets it
            hold(p, take(p, Items.FLINT, 4));
            final StintStart start = StintApi.stints().touch(p, new Touched.Block(TABLE, Direction.UP, Vec3.atCenterOf(TABLE)));
            if (!(start instanceof StintStart.Begun)) throw new IllegalStateException("no sheaf begins on the table: " + start);
        });
        d.ticks(20);
        d.client(() -> Driver.shot("golem-0-by-hand"));
        final boolean[] over = new boolean[1];
        final int[] waited = {0};
        d.until(() -> {
            // a tap takes a moment to the server and back
            if (--waited[0] > 0) return false;
            waited[0] = tap() ? 6 : 1;
            return done;
        });
        d.section("a golem is woken");
        d.server(() -> {
            final ServerPlayer p = Driver.player();
            final ItemStack blank = take(p, GolemThings.BLANK.get(), 1);
            hold(p, blank);
            p.gameMode.useItem(p, p.level(), blank, InteractionHand.MAIN_HAND);
            if (!p.getMainHandItem().is(GolemThings.RECORDING)) throw new IllegalStateException("the blank did not become a recording: " + p.getMainHandItem());
            final ItemStack recording = p.getMainHandItem();
            p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            use(p, Items.COAL, 4, HEARTH, Direction.UP);
            use(p, GolemThings.BODY.get(), 1, PLACE.below(), Direction.UP);
            hold(p, recording);
            golem().interact(p, InteractionHand.MAIN_HAND);
            if (golem().work().craft() == null) throw new IllegalStateException("the golem did not learn");
            p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        });
        d.section("it works");
        // from aside and behind, so that chest, golem, table and hearth are all seen
        stand(3.2, 1.6, 128, 14);
        working(0.4, "golem-1-at-work");
        stand(-2.2, -3.6, -48, 16);
        working(0.7, "golem-2-from-before");
        // looked at, it says what it makes
        d.client(() -> mc.options.hideGui = false);
        stand(0.5, 1.8, 180, 2);
        working(0.3, "golem-3-says");
        final int[] at = {0};
        d.until(() -> {
            if (++at[0] % 20 == 0) Driver.server().submit(() -> over[0] = sheaves() >= 2).join();
            else over[0] = false;
            return over[0];
        });
        d.server(() -> {
            final JsonObject o = Driver.part("golem");
            o.addProperty("taught", score);
            o.addProperty("taps", taps);
            o.addProperty("sheaves", sheaves());
            o.addProperty("unlike", unlike());
            final ItemStack made = arrows();
            o.addProperty("arrows", made.toString() + made.getComponentsPatch());
            Driver.say(o);
        });
    }

    /** Waits until so much of a piece is made, and takes the picture. */
    private void working(final double part, final String name) {
        final boolean[] so = new boolean[1];
        d.until(() -> {
            final int acts = Math.max(1, Math.min(taps - 1, (int) Math.round(taps * part)));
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

    /** Into the hand; what was there goes into the pack, since the setup and every item put back fill the chosen slot first. */
    private static void hold(final ServerPlayer p, final ItemStack what) {
        final ItemStack was = p.getMainHandItem();
        p.setItemInHand(InteractionHand.MAIN_HAND, what);
        if (!was.isEmpty() && !p.getInventory().add(was)) throw new IllegalStateException("no room for " + was);
    }

    /** A right click on a block with this in the hand; what is left goes back into the pack. */
    private static void use(final ServerPlayer p, final Item what, final int count, final BlockPos at, final Direction face) {
        final ItemStack held = take(p, what, count);
        hold(p, held);
        final InteractionResult said = p.gameMode.useItemOn(p, p.level(), held, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(at).relative(face, 0.5), face, at, false));
        if (!said.consumesAction()) throw new IllegalStateException("a click with " + what + " did nothing: " + said);
        final ItemStack left = p.getMainHandItem();
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        p.getInventory().add(left);
    }

    /** On the client's thread, by what the client is shown: taps the part that stands highest over the line, once it does. Whether it tapped. */
    private boolean tap() {
        final Optional<ClientRecord> r = StintClientApi.records().at(TABLE).filter(c -> !c.released());
        done = r.isEmpty();
        if (done) return false;
        final Optional<ClientStep> step = r.get().steps().stream().filter(s -> s.state() == StepState.PENDING).findFirst();
        final Optional<Truing> shown = step.flatMap(ClientStep::shown).flatMap(tag -> TrueStep.State.CODEC.parse(NbtOps.INSTANCE, tag).result()).flatMap(TrueStep.State::truing);
        if (shown.isEmpty()) return false;
        final double angle = Truing.angle(mc.level.getGameTime(), 0);
        for (final Truing.Part part : Truing.Part.values()) {
            if (shown.get().off(part).isTrue() || shown.get().off(part).height(angle) < 0.97 * shown.get().off(part).size()) continue;
            // as ArrowPicks hands it over: a client names the part, and the server makes the tap
            Driver.server().submit(() -> {
                if (StintApi.stints().act(Driver.player(), r.get().identity(), step.get().id(), new TrueStep.Act.Tap(part, angle)) instanceof ActResult.Refused no) throw new IllegalStateException(no.reason().getString());
            }).join();
            taps++;
            score = Driver.round(shown.get().tapped(part, angle).score());
            return true;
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

    /** Stacks of arrows in the chest that are not like the first. */
    private static int unlike() {
        final Container chest = (Container) Scene.level().getBlockEntity(CHEST);
        final ItemStack first = arrows();
        int n = 0;
        for (int i = 0; i < chest.getContainerSize(); i++) if (chest.getItem(i).is(first.getItem()) && !ItemStack.isSameItemSameComponents(first, chest.getItem(i))) n++;
        return n;
    }

    /** Sheaves of four arrows in the chest, as one stack: two of the same worth lie together. */
    private static int sheaves() {
        if (!Scene.level().getBlockState(TABLE).is(Blocks.FLETCHING_TABLE)) throw new IllegalStateException("the table is gone");
        return arrows().getCount() / 4;
    }
}
