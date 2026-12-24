package dev.acemagex.handandhearth.host;

import dev.acemagex.handandhearth.rules.Fit;
import dev.acemagex.handandhearth.rules.Work;
import dev.acemagex.heddle.api.TouchActor;
import dev.acemagex.heddle.api.TouchKind;
import dev.acemagex.heddle.api.Verdict;
import dev.acemagex.helve.api.Answer;
import dev.acemagex.helve.api.HelveApi;
import dev.acemagex.helve.api.Look;
import dev.acemagex.helve.api.Offer;
import dev.acemagex.helve.api.Part;
import dev.acemagex.helve.api.Place;
import dev.acemagex.helve.api.Places;
import dev.acemagex.helve.api.SurfaceHandle;
import dev.acemagex.helve.api.SurfaceId;
import dev.acemagex.helve.api.SurfaceOwner;
import dev.acemagex.helve.api.Use;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.stream.IntStream;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * A station's slots as Helve's parts: what a player sees and works at them, and one click that sends what is finished on to a
 * station nearby. Kept while the block is loaded, on the server alone.
 */
public final class SlotsParts implements SurfaceOwner {

    /** The arrow: there only while something may be sent. */
    public static final String SEND = "send";

    private final SlotsEntity here;
    /** How each part was when it was last called changed. */
    private final Map<String, Standing> was = new HashMap<>();
    @Nullable
    private SurfaceHandle handle;

    /** What makes a click on what was seen before out of date. The thing counts as another when it is another object: nobody writes on one that lies here. */
    private record Standing(int slot, ItemStack thing, Optional<String> stage, Fit fit) { }

    SlotsParts(final SlotsEntity here) {
        this.here = here;
    }

    // ---- what is there -------------------------------------------------------------------------------------------------

    /** Puts them into the world, in place of any that are there. */
    void put() {
        was.clear();
        final List<Part> parts = new ArrayList<>();
        for (final int slot : here.worked()) {
            final Part part = here.part(slot);
            was.put(part.key(), standing(slot));
            parts.add(part);
        }
        if (sends().isPresent()) parts.add(here.arrow());
        handle = HelveApi.surfaces().put(here.server(), new SurfaceId(here.asker(), here.getBlockPos()), Vec3.atBottomCenterOf(here.getBlockPos()), parts, this);
    }

    /** Whether they are in the world. */
    public boolean there() {
        return handle != null && handle.live();
    }

    void remove() {
        if (handle != null) handle.remove();
        handle = null;
    }

    /** Another thing lies in this slot, or none. Helve goes by it when something fails later: call it before that can be. */
    void changed(final int slot) {
        if (handle == null) return;
        final Part part = here.part(slot);
        was.put(part.key(), standing(slot));
        handle.changed(part);
    }

    /** Draws them as they stand. What has gone over meanwhile is another thing than the one seen, and a click on that is refused. */
    void show() {
        if (handle == null) return;
        for (final int slot : here.worked()) {
            final Part part = here.part(slot);
            if (standing(slot).equals(was.get(part.key()))) handle.draw(part);
            else changed(slot);
        }
        if (sends().isPresent()) handle.draw(here.arrow());
        else handle.drop(SEND);
    }

    private Standing standing(final int slot) {
        return new Standing(slot, here.thing(slot), here.work(slot).map(Work::stage), here.stands(slot));
    }

    /** The slot whose thing goes next: the first that is finished, where no tool is needed. */
    private OptionalInt sends() {
        return IntStream.range(0, here.count()).filter(here::sendable).findFirst();
    }

    // ---- a player ------------------------------------------------------------------------------------------------------

    @Override
    public Look look(final ServerPlayer player, final String part) {
        final OptionalInt slot = here.slot(part);
        if (slot.isEmpty()) return Look.NOTHING;
        here.glance();
        final ItemStack held = player.getMainHandItem();
        return new Look(here.telling(slot.getAsInt()), here.takes(slot.getAsInt(), held) ? held.copyWithCount(1) : ItemStack.EMPTY);
    }

    /** Looks first, so that nobody takes something else than what they saw. */
    @Override
    public void beforeUse(final Use use) {
        here.look();
    }

    @Override
    public Answer mayUse(final Use use) {
        if (!use.part().equals(SEND)) return Answer.YES;
        if (!here.block().mayWork(use.player(), here.getBlockPos(), use.player().getMainHandItem())) return Answer.NO;
        return answer(here.mayTouch(new TouchActor.Player(use.player()), TouchKind.EXTRACT));
    }

    /** Helve hands over one press for each time the key goes down, so none of them goes on with the one before. */
    @Override
    public void used(final Use use) {
        if (use.phase() != Use.Phase.PRESS || !here.byParts()) return;
        here.slot(use.part()).ifPresent(slot -> here.block().used(use.player(), here, slot, use.player().getMainHandItem(), act -> true));
    }

    private static Answer answer(final Verdict v) {
        return v.passed() ? Answer.YES : v.reason().map(Answer::no).orElse(Answer.NO);
    }

    // ---- sending -------------------------------------------------------------------------------------------------------

    /** The thing is made for whoever looks at the arrow: what is given has to be the very thing that was offered. No call comes before this one as a click sends. */
    @Override
    public Optional<Offer> offers(final ServerPlayer player, final String arrow) {
        here.look();
        final OptionalInt slot = sends();
        if (slot.isEmpty()) return Optional.empty();
        final ItemStack thing = here.offered(slot.getAsInt(), player);
        return thing.isEmpty() ? Optional.empty() : Optional.of(new Offer(here.key(slot.getAsInt()), thing));
    }

    @Override
    public ItemStack give(final ServerPlayer player, final String arrow) {
        final OptionalInt slot = sends();
        return slot.isEmpty() ? ItemStack.EMPTY : here.lift(slot.getAsInt(), player).orElse(ItemStack.EMPTY);
    }

    /** The first slot that takes it: they are all alike, and the next click on the arrow goes to another station. */
    @Override
    public Places places(final ServerPlayer player, final ItemStack thing) {
        here.look();
        final Component name = here.getBlockState().getBlock().getName();
        final OptionalInt slot = IntStream.range(0, here.count()).filter(k -> here.takes(k, thing)).findFirst();
        if (slot.isPresent()) return Places.of(List.of(Place.empty(here.key(slot.getAsInt()), name, here.note(thing))));
        return here.knows(thing) ? Places.none(Component.translatable("handandhearth.send.no_room", name)) : Places.NONE;
    }

    @Override
    public Answer mayReceive(final ServerPlayer player, final String part, final ItemStack thing) {
        if (!here.block().mayWork(player, here.getBlockPos(), thing)) return Answer.NO;
        return answer(here.mayTouch(new TouchActor.Player(player), TouchKind.INSERT));
    }

    /** One of it goes where it was sent, and more of it into the other slots that take it; what is left over is the player's. */
    @Override
    public void receive(final ServerPlayer player, final String part, final ItemStack thing) {
        final ItemStack rest = thing.copy();
        here.slot(part).ifPresent(slot -> lay(slot, rest));
        for (int k = 0; k < here.count(); k++) lay(k, rest);
        final SoundType sound = here.getBlockState().getSoundType();
        HostBlock.sound(here, sound, sound.getPlaceSound());
        if (!rest.isEmpty()) ItemHandlerHelper.giveItemToPlayer(player, rest);
    }

    private void lay(final int slot, final ItemStack of) {
        if (!here.takes(slot, of)) return;
        here.lay(slot, of);
        of.shrink(1);
    }
}
