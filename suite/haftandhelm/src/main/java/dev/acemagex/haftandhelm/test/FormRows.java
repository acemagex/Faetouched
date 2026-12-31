package dev.acemagex.haftandhelm.test;

import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.DataResult;
import dev.acemagex.haftandhelm.HaftAndHelm;
import dev.acemagex.haftandhelm.form.Forms;
import dev.acemagex.haftandhelm.form.HalfSeams;
import dev.acemagex.haftandhelm.form.WorldForms;
import dev.acemagex.heddle.api.Touched;
import dev.acemagex.stint.api.RecordView;
import dev.acemagex.stint.api.StepContext;
import dev.acemagex.stint.api.StepView;
import dev.acemagex.stint.api.StintApi;
import dev.acemagex.stint.api.TracePathSource;
import dev.acemagex.stint.api.TracePoint;
import dev.acemagex.stint.api.Traced;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;

/**
 * The rows for what a form keeps (docs/forms.md), before there is one: a block stands in for it. The crashes are what they
 * leave on the disk: the form's file as it is after a move, beside the player's file from before it or from after it. As
 * a path source it gives one seam down a block's north face, sewn as far as the piece that lies there is.
 */
final class FormRows implements TracePathSource {

    static final ResourceLocation SEAM = HaftAndHelm.id("test_seam");
    private static final ResourceLocation TARGET = ResourceLocation.fromNamespaceAndPath("haftandhelm_test", "seam");
    private static final String PLACE = "chest";
    private static final String HEM = "hem";
    private static final double TOP = 0.9;
    private static final double MIDDLE = 0.55;
    private static final double FOOT = 0.2;

    private final WorldForms forms;
    private final Supplier<DataComponentType<HalfSeams>> seams;

    FormRows(final WorldForms forms, final Supplier<DataComponentType<HalfSeams>> seams) {
        this.forms = forms;
        this.seams = seams;
    }

    Map<String, Consumer<Rows.Row>> rows() {
        return Map.of("form-crash", MendRows.joined(this::crash), "seam-kept", MendRows.joined(this::seamKept));
    }

    /** A form this many blocks from the spot. */
    private static GlobalPos form(final Rows.Row r, final int east) {
        return GlobalPos.of(r.level.dimension(), Rows.SPOT.east(east));
    }

    // ---- a crash ----

    private void crash(final Rows.Row r, final StandIn who) {
        final GlobalPos at = form(r, 2);
        r.hold("test_pick").give(who.player);
        save(who);
        final CompoundTag before = who.file();
        final long from = System.nanoTime();
        r.want("it is laid", true, forms.lay(who.player, at, PLACE, InteractionHand.MAIN_HAND));
        final double took = (System.nanoTime() - from) / 1e6;
        r.want("in the hand", 0, who.player.getMainHandItem().getCount());
        r.want("on the form", 1, forms.forms().at(at, PLACE).getCount());
        r.want("no second beside it", false, forms.lay(who.player, at, PLACE, InteractionHand.MAIN_HAND));
        found(r, "laid", who, at, 1);
        older(who, before, () -> found(r, "cut off as it was laid", who, at, 0));
        swapped(who, before, () -> r.want("cut off as their file was put in place: on the form", 0, forms.read(r.level.getServer()).at(at, PLACE).getCount()));

        final CompoundTag without = who.file();
        r.want("it is taken", true, forms.take(who.player, at, PLACE));
        r.want("left on the form", 0, forms.forms().at(at, PLACE).getCount());
        found(r, "taken", who, at, 0);
        older(who, without, () -> found(r, "cut off as it was taken", who, at, 1));
        LogUtils.getLogger().info("[haftandhelm-test] laying a piece took {} ms, both files written", String.format(Locale.ROOT, "%.1f", took));
    }

    /** What a server that starts now would find: the piece on the form or not, and in the player's file if not on the form. */
    private void found(final Rows.Row r, final String when, final StandIn who, final GlobalPos at, final int onForm) {
        final Forms anew = forms.read(r.level.getServer());
        r.want(when + ", then a restart: on the form", onForm, anew.at(at, PLACE).getCount());
        r.want(when + ", then a restart: in the player's file", 1 - onForm, inFile(who.file()));
    }

    private static int inFile(final CompoundTag file) {
        int found = 0;
        for (final Tag each : file.getList("Inventory", Tag.TAG_COMPOUND)) if (((CompoundTag) each).getString("id").equals("haftandhelm:test_pick")) found++;
        return found;
    }

    private static void save(final StandIn who) {
        who.player.server.playerDataStorage.save(who.player);
    }

    /** With an older file of the player's on the disk; theirs of now afterwards. */
    private static void older(final StandIn who, final CompoundTag file, final Runnable then) {
        left(who, file, ".dat", then);
    }

    /** The game first renames the older file and then puts the newer one in its place: with only the renamed one on the disk. */
    private static void swapped(final StandIn who, final CompoundTag file, final Runnable then) {
        left(who, file, ".dat_old", then);
    }

    private static void left(final StandIn who, final CompoundTag file, final String as, final Runnable then) {
        final Path files = who.player.server.getWorldPath(LevelResource.PLAYER_DATA_DIR);
        try {
            Files.deleteIfExists(files.resolve(who.player.getStringUUID() + ".dat"));
            NbtIo.writeCompressed(file, files.resolve(who.player.getStringUUID() + as));
        } catch (final IOException e) {
            throw new IllegalStateException(e);
        }
        then.run();
        save(who);
    }

    // ---- a seam ----

    /** Half a seam goes with its piece: off the form, through a restart, onto another form, and is sewn to its end there. */
    private void seamKept(final Rows.Row r, final StandIn who) {
        final GlobalPos here = form(r, 2);
        final GlobalPos there = form(r, -2);
        r.hold("test_pick").give(who.player);
        r.want("it is laid", true, forms.lay(who.player, here, PLACE, InteractionHand.MAIN_HAND));
        begin(r, who, here);
        r.want("sewn at first", Optional.of(Traced.NONE), sewn(r, here));
        sew(r, who, here, TOP, MIDDLE);
        final Traced half = sewn(r, here).orElse(Traced.NONE);
        r.want("stretches sewn", 1, half.stretches().size());
        r.want("it is kept", true, forms.forms().work(here, PLACE, p -> HalfSeams.sewn(p, seams, HEM, half)));

        r.want("it is lifted", true, forms.take(who.player, here, PLACE));
        r.level.setBlockAndUpdate(here.pos(), Blocks.AIR.defaultBlockState());
        final ItemStack lifted = who.player.getMainHandItem();
        r.want("the seam of the lifted piece", half, lifted.getOrDefault(seams.get(), HalfSeams.NONE).seam(HEM));
        r.want("it is laid elsewhere", true, forms.lay(who.player, there, PLACE, InteractionHand.MAIN_HAND));
        r.want("its seam after a restart", half, forms.read(r.level.getServer()).at(there, PLACE).getOrDefault(seams.get(), HalfSeams.NONE).seam(HEM));

        begin(r, who, there);
        r.want("sewn on the other form", Optional.of(half), sewn(r, there));
        sew(r, who, there, MIDDLE, FOOT);
        r.want("what is left of the work", Optional.empty(), sewn(r, there));
        r.want("the seam undone is on no piece", false, HalfSeams.sewn(forms.forms().at(there, PLACE), seams, HEM, Traced.NONE).has(seams.get()));
        r.level.setBlockAndUpdate(there.pos(), Blocks.AIR.defaultBlockState());
    }

    private static void begin(final Rows.Row r, final StandIn who, final GlobalPos form) {
        r.level.setBlockAndUpdate(form.pos(), Blocks.POLISHED_BLACKSTONE.defaultBlockState());
        StintApi.stints().begin(who.player, TARGET, new Touched.Block(form.pos(), Direction.NORTH, Vec3.atCenterOf(form.pos())));
    }

    private static Optional<RecordView> work(final Rows.Row r, final GlobalPos form) {
        return StintApi.records(r.level.getServer()).at(form.dimension(), form.pos());
    }

    /** How far the seam is; empty with no work under way there. */
    private static Optional<Traced> sewn(final Rows.Row r, final GlobalPos form) {
        return work(r, form).flatMap(w -> w.steps().stream().filter(s -> s.id().equals(HEM)).findFirst()).flatMap(StepView::traced);
    }

    private static void sew(final Rows.Row r, final StandIn who, final GlobalPos form, final double from, final double to) {
        for (double y = from; y >= to - 1e-9; y -= 0.05) {
            final double up = y;
            work(r, form).ifPresent(w -> StintApi.stints().trace(who.player, w.identity(), HEM, 1, Vec3.atLowerCornerOf(form.pos()).add(0.5, up, 0)));
        }
    }

    @Override
    public DataResult<Object> settings(final JsonObject json) {
        return json.isEmpty() ? DataResult.success(this) : DataResult.error(() -> SEAM + " has no settings");
    }

    private static BlockPos block(final StepContext<?, ?> ctx) {
        return ctx.record().target().members().getFirst();
    }

    @Override
    public List<List<TracePoint>> paths(final StepContext<?, ?> ctx, final Object settings) {
        final Vec3 corner = Vec3.atLowerCornerOf(block(ctx));
        final Vec3 out = new Vec3(0, 0, -1);
        return List.of(List.of(new TracePoint(corner.add(0.5, TOP, 0), out), new TracePoint(corner.add(0.5, FOOT, 0), out)));
    }

    @Override
    public Traced traced(final StepContext<?, ?> ctx, final Object settings) {
        return forms.forms().at(GlobalPos.of(ctx.level().dimension(), block(ctx)), PLACE).getOrDefault(seams.get(), HalfSeams.NONE).seam(HEM);
    }
}
