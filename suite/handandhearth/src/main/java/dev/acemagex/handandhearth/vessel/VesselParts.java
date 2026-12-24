package dev.acemagex.handandhearth.vessel;

import dev.acemagex.handandhearth.host.SlotsParts;
import dev.acemagex.heddle.api.PropPose;
import dev.acemagex.heddle.api.TouchKind;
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
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import org.joml.Vector3f;

/** A vessel as Helve's parts: its mouth, its lid, and the arrow that sends what is finished on. Kept while the block is loaded, on the server alone. */
public final class VesselParts implements SurfaceOwner {

    /** All that is in it. Under a lid its box is inside the block, where no click meets it. */
    public static final String BATCH = "batch";
    public static final String LID = "lid";
    /** The size of a box that nobody is to meet, and of a thing that is shown lying in the mouth. */
    private static final double HIDDEN = 0.05;
    private static final float SHOWN = 0.5F;

    private final VesselEntity here;
    /** How the batch was when it was last called changed. */
    private List<Object> was = List.of();
    @Nullable
    private SurfaceHandle handle;

    VesselParts(final VesselEntity here) {
        this.here = here;
    }

    // ---- what is there -------------------------------------------------------------------------------------------------

    private Body body() {
        return here.block().body();
    }

    private static Part part(final String key, final AABB box) {
        return new Part(key, box, Optional.empty(), new PropPose(box.getCenter(), new Vector3f(), 1, Vec3.ZERO), 1, false);
    }

    private Part batch() {
        final Vec3 middle = new Vec3(0, body().height() / 2, 0);
        return part(BATCH, here.open() ? body().mouth(here.front(), false) : AABB.ofSize(middle, HIDDEN, HIDDEN, HIDDEN))
                .posed(new PropPose(new Vec3(0, body().height() + Body.RIM / 2, 0), new Vector3f(-90, -here.front().toYRot(), 0), SHOWN, Vec3.ZERO));
    }

    private Part lid() {
        return part(LID, body().lid(here.front(), !here.open()));
    }

    private Part arrow() {
        return part(SlotsParts.SEND, body().arrow(here.front())).asArrow();
    }

    /** Puts them into the world, in place of any that are there. */
    void put() {
        was = here.standing();
        final List<Part> parts = new ArrayList<>(List.of(batch()));
        if (body().lidded()) parts.add(lid());
        if (here.sendable()) parts.add(arrow());
        handle = HelveApi.surfaces().put((ServerLevel) here.getLevel(), new SurfaceId(VesselEntity.ASKER, here.getBlockPos()), Vec3.atBottomCenterOf(here.getBlockPos()), parts, this);
    }

    /** Whether they are in the world. */
    public boolean there() {
        return handle != null && handle.live();
    }

    void remove() {
        if (handle != null) handle.remove();
        handle = null;
    }

    /** Something else is in it now. Helve goes by it when something fails later: call it before that can be. */
    void changed() {
        if (handle == null) return;
        was = here.standing();
        handle.changed(batch());
    }

    /** The lid is on now, or off. */
    void turned() {
        if (handle == null) return;
        handle.changed(lid());
        changed();
    }

    /** Draws them as they stand. What has gone over meanwhile is another thing than the one seen, and a click on that is refused. */
    void show() {
        if (handle == null) return;
        if (!here.standing().equals(was)) changed();
        if (here.sendable()) handle.draw(arrow());
        else handle.drop(SlotsParts.SEND);
    }

    // ---- a player ------------------------------------------------------------------------------------------------------

    @Override
    public Look look(final ServerPlayer player, final String part) {
        if (part.equals(SlotsParts.SEND)) return Look.NOTHING;
        here.glance();
        final ItemStack held = player.getMainHandItem();
        final boolean goes = part.equals(BATCH) && here.fills(held).isEmpty() && here.fits(held.copyWithCount(1), true) > 0;
        return new Look(here.telling(0), goes ? held.copyWithCount(1) : ItemStack.EMPTY);
    }

    /** Looks first, so that nobody takes something else than what they saw. */
    @Override
    public void beforeUse(final Use use) {
        here.look();
    }

    /** The mouth asks for itself, by what is done there. */
    @Override
    public Answer mayUse(final Use use) {
        if (use.part().equals(SlotsParts.SEND)) return here.answer(use.player(), TouchKind.EXTRACT);
        if (use.part().equals(LID) && here.fills(use.player().getMainHandItem()).isEmpty()) return here.answer(use.player(), TouchKind.INTERACT);
        return Answer.YES;
    }

    /** Helve hands over one press for each time the key goes down, so none of them goes on with the one before. */
    @Override
    public void used(final Use use) {
        if (use.phase() != Use.Phase.PRESS) return;
        if (use.part().equals(LID)) here.block().turn(use.player(), here, use.player().getMainHandItem());
        else if (use.part().equals(BATCH)) here.block().used(use.player(), here, use.player().getMainHandItem(), act -> true);
    }

    // ---- sending -------------------------------------------------------------------------------------------------------

    /** Made for whoever looks at the arrow: what is given has to be the very thing that was offered. */
    @Override
    public Optional<Offer> offers(final ServerPlayer player, final String arrow) {
        here.look();
        final OptionalInt place = here.first();
        final ItemStack thing = place.isEmpty() ? ItemStack.EMPTY : here.offered(place.getAsInt(), player);
        return thing.isEmpty() ? Optional.empty() : Optional.of(new Offer(BATCH, thing));
    }

    @Override
    public ItemStack give(final ServerPlayer player, final String arrow) {
        final OptionalInt place = here.first();
        final ItemStack thing = place.isEmpty() ? ItemStack.EMPTY : here.offered(place.getAsInt(), player);
        return thing.isEmpty() ? ItemStack.EMPTY : here.hand(place.getAsInt(), thing.getCount(), player);
    }

    /** One click never makes a wrong mix: it takes no more than some batch does together with what is there. */
    @Override
    public Places places(final ServerPlayer player, final ItemStack thing) {
        here.look();
        final Component name = here.getBlockState().getBlock().getName();
        if (here.fills(thing).isEmpty() && here.fits(thing, false) > 0) return Places.of(List.of(Place.empty(BATCH, name, Component.empty())));
        if (!here.wants(thing)) return Places.NONE;
        return Places.none(Component.translatable(here.open() ? "handandhearth.send.no_room" : "handandhearth.send.shut", name));
    }

    @Override
    public Answer mayReceive(final ServerPlayer player, final String part, final ItemStack thing) {
        return here.answer(player, TouchKind.INSERT);
    }

    /** As much as goes in; what is left over is the player's. */
    @Override
    public void receive(final ServerPlayer player, final String part, final ItemStack thing) {
        final int goes = here.fits(thing, false);
        if (goes > 0) here.block().put(here, thing, goes);
        if (goes < thing.getCount()) ItemHandlerHelper.giveItemToPlayer(player, thing.copyWithCount(thing.getCount() - goes));
    }
}
