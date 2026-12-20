package dev.acemagex.stint.test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.CellChip;
import dev.acemagex.heddle.api.CellGrid;
import dev.acemagex.heddle.api.CellMask;
import dev.acemagex.heddle.api.PickSample;
import dev.acemagex.stint.Stint;
import dev.acemagex.stint.api.RecordView;
import dev.acemagex.stint.api.StepState;
import dev.acemagex.stint.api.StepView;
import dev.acemagex.stint.pattern.PatternConfig;
import dev.acemagex.stint.pattern.PatternEditor;
import dev.acemagex.stint.pattern.PatternFaces;
import dev.acemagex.stint.pattern.PatternFile;
import dev.acemagex.stint.pattern.PatternFolder;
import dev.acemagex.stint.pattern.PatternPayloads;
import dev.acemagex.stint.pattern.PatternServer;
import dev.acemagex.stint.pattern.PatternShapes;
import dev.acemagex.stint.pattern.Patterns;
import dev.acemagex.stint.pattern.Size;
import dev.acemagex.stint.run.Engine;
import dev.acemagex.stint.step.Carving;
import dev.acemagex.stint.work.Workpiece;
import dev.acemagex.stint.work.WorkpiecesImpl;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import org.slf4j.Logger;

/**
 * The pattern editor's server rows (docs/api-sketch-patterns.md, section 8), run and logged as {@link CarveRows}' are. A
 * stand-in of the owner's level edits through the server's own payload handlers; saves, loads and removals go through the
 * commands. Patterns are saved as {@code stint_test:...} in the folder the config names. Internal: test only.
 */
final class PatternRows {

    private static final Logger LOG = LogUtils.getLogger();
    private static final GameProfile AUTHOR = new GameProfile(UUID.fromString("5717a7e5-0000-4000-8000-00000000a197"), "stint_author");
    /** The one that sends more than it may: its own, so no other row finds its bucket full. */
    private static final GameProfile HASTY = new GameProfile(UUID.fromString("5717a7e5-0000-4000-8000-00000000a198"), "stint_hasty");
    private static final Size LOG_SIZE = Size.LOG;
    /** A shaft two cells square through both blocks, with a wider grip across the middle (y 15 to 17). */
    private static final CellMask STAVE = stave();

    private PatternRows() {
    }

    private static CellMask stave() {
        final IntArrayList c = new IntArrayList();
        for (int y = 2; y < 30; y++) for (int x = 7; x < 9; x++) for (int z = 7; z < 9; z++) c.add(LOG_SIZE.index(x, y, z));
        c.addAll(PatternShapes.plane(LOG_SIZE, LOG_SIZE.index(6, 15, 6), LOG_SIZE.index(9, 15, 9), Direction.Axis.Y));
        c.addAll(PatternShapes.plane(LOG_SIZE, LOG_SIZE.index(6, 16, 6), LOG_SIZE.index(9, 16, 9), Direction.Axis.Y));
        return LOG_SIZE.mask(c);
    }

    private static final List<String> ROWS = List.of("pattern-edit", "pattern-refuse", "pattern-save", "pattern-unsafe", "pattern-water", "pattern-load", "pattern-carve", "pattern-ruin",
            "pattern-resave", "workpiece-tall", "workpiece-pushed", "workpiece-old", "pattern-layers", "pattern-touched", "pattern-not-begun", "pattern-reloaded");

    /**
     * Runs a row at the next tick, not inside the command that asks for it: the game puts a command given inside another
     * off until that one is done, so a row's own saves and loads would come after its checks.
     */
    static boolean run(final ServerLevel level, final String row) {
        if (!ROWS.contains(row)) return false;
        CarveRows.later(row, 1, () -> check(level, row));
        return true;
    }

    private static String check(final ServerLevel level, final String row) {
        try {
            return switch (row) {
                case "pattern-edit" -> edit(level);
                case "pattern-refuse" -> refuse(level);
                case "pattern-save" -> save(level);
                case "pattern-unsafe" -> unsafe(level);
                case "pattern-water" -> water(level);
                case "pattern-load" -> load(level);
                case "pattern-carve" -> carve(level);
                case "pattern-ruin" -> ruin(level);
                case "pattern-resave" -> resave(level);
                case "workpiece-tall" -> tall(level);
                case "workpiece-pushed" -> pushed(level);
                case "workpiece-old" -> old(level);
                case "pattern-layers" -> layers(level);
                case "pattern-touched" -> touched(level);
                case "pattern-not-begun" -> notBegun(level);
                case "pattern-reloaded" -> reloaded();
                default -> "there is no such row";
            };
        } catch (final IOException | Patterns.Refused | RuntimeException ex) {
            LOG.error("Stint: row {} threw", row, ex);
            return "threw " + ex;
        } finally {
            // the list of operators outlives the server: with anyone on it the game protects the blocks round the spawn, and
            // a later run's rows there are refused their harvest (B-182's trace-body, 2026-12-15)
            for (final GameProfile who : List.of(AUTHOR, HASTY)) level.getServer().getPlayerList().deop(who);
        }
    }

    // ---- the stand-in and the editor -------------------------------------------------------------------------------

    /** A player of the owner's level, two blocks south of a place. */
    private static FakePlayer author(final ServerLevel level, final BlockPos pos) {
        return author(level, pos, AUTHOR);
    }

    private static FakePlayer author(final ServerLevel level, final BlockPos pos, final GameProfile who) {
        level.getServer().getPlayerList().op(who);
        final FakePlayer p = FakePlayerFactory.get(level, who);
        final Vec3 at = Vec3.atBottomCenterOf(pos).add(0, 0, 2.2);
        p.moveTo(at.x, at.y, at.z, 180F, 0F);
        return p;
    }

    private static PatternEditor.Entity editor(final ServerLevel level, final BlockPos pos) {
        level.setBlock(pos, PatternEditor.state(), 3);
        return PatternEditor.at(level, pos).orElseThrow();
    }

    /** Runs a command as the server's console would, standing at a place (the nearest editor is the one there). */
    private static void command(final ServerLevel level, final BlockPos pos, final String text) {
        level.getServer().getCommands().performPrefixedCommand(level.getServer().createCommandSourceStack().withLevel(level).withPosition(Vec3.atCenterOf(pos)), text);
    }

    private static int at(final int x, final int y, final int z) {
        return LOG_SIZE.index(x, y, z);
    }

    private static ResourceLocation id(final String path) {
        return ResourceLocation.fromNamespaceAndPath("stint_test", path);
    }

    private static CellMask mask(final int... cells) {
        return LOG_SIZE.mask(IntList.of(cells));
    }

    // ---- editing ---------------------------------------------------------------------------------------------------

    private static String edit(final ServerLevel level) {
        final BlockPos pos = CarveRows.place(level, 24);
        final FakePlayer p = author(level, pos);
        final PatternEditor.Entity e = editor(level, pos);
        PatternServer.edit(p, new PatternPayloads.Edit(pos, 1, 1, IntList.of(), IntList.of(at(1, 1, 1), at(2, 1, 1))));
        PatternServer.edit(p, new PatternPayloads.Edit(pos, 2, 1, IntList.of(), IntList.of(at(3, 1, 1))));
        PatternServer.edit(p, new PatternPayloads.Edit(pos, 3, 2, IntList.of(at(1, 1, 1)), IntList.of(at(1, 31, 1))));
        final CellMask last = mask(at(2, 1, 1), at(3, 1, 1), at(1, 31, 1));
        if (!e.cells().equals(last)) return "two strokes left " + Size.cells(e.cells());
        if (e.undos() != 2 || !e.unsaved()) return "two strokes are " + e.undos() + " to undo, unsaved " + e.unsaved();
        PatternServer.step(p, new PatternPayloads.Step(pos, 4, false));
        if (!e.cells().equals(mask(at(1, 1, 1), at(2, 1, 1), at(3, 1, 1)))) return "one undo left " + Size.cells(e.cells());
        PatternServer.step(p, new PatternPayloads.Step(pos, 5, false));
        if (e.cells().count() != 0) return "the first stroke's two edits did not undo together";
        PatternServer.step(p, new PatternPayloads.Step(pos, 6, true));
        PatternServer.step(p, new PatternPayloads.Step(pos, 7, true));
        if (!e.cells().equals(last)) return "two redos left " + Size.cells(e.cells());
        // a message that changes nothing is answered all the same: the update a client gets names it
        PatternServer.edit(p, new PatternPayloads.Edit(pos, 8, 3, IntList.of(at(9, 9, 9)), IntList.of()));
        final var tag = e.getUpdateTag(level.registryAccess());
        if (tag.getInt("seq") != 8 || !tag.hasUUID("by") || !tag.getUUID("by").equals(p.getUUID()) || tag.getInt("undos") != 2) return "the answer names message " + tag.getInt("seq") + " and " + tag.getInt("undos") + " to undo";
        // and it lives through a save of the world
        final var saved = e.saveWithFullMetadata(level.registryAccess());
        final var back = net.minecraft.world.level.block.entity.BlockEntity.loadStatic(pos, PatternEditor.state(), saved, level.registryAccess());
        return back instanceof PatternEditor.Entity b && b.cells().equals(last) && b.unsaved() ? null : "the block entity did not read back";
    }

    /** A box and a pulled face as the editor sends them, the cells of one press each: the pattern takes them, and one undo gives each back. */
    private static String layers(final ServerLevel level) {
        final BlockPos pos = CarveRows.place(level, 24);
        final FakePlayer p = author(level, pos);
        final PatternEditor.Entity e = editor(level, pos);
        final IntList base = PatternShapes.plane(LOG_SIZE, at(4, 4, 8), at(11, 27, 8), Direction.Axis.Z);
        PatternServer.edit(p, new PatternPayloads.Edit(pos, 1, 1, IntList.of(), PatternShapes.box(LOG_SIZE, base, Direction.NORTH, 4)));
        if (e.cells().count() != 8 * 24 * 4) return "a box of 8 by 24 by 4 is " + e.cells().count() + " cells";
        final CellMask box = e.cells();
        final IntList patch = PatternFaces.patch(e.cells(), at(5, 20, 8), Direction.SOUTH);
        PatternServer.edit(p, new PatternPayloads.Edit(pos, 2, 2, IntList.of(), PatternFaces.layers(e.cells(), patch, Direction.SOUTH, true, 3)));
        if (patch.size() != 8 * 24 || e.cells().count() != 8 * 24 * 7) return "a face of " + patch.size() + " cells pulled out three layers made " + e.cells().count();
        PatternServer.step(p, new PatternPayloads.Step(pos, 3, false));
        if (!e.cells().equals(box)) return "one undo did not take the pulled layers back";
        PatternServer.step(p, new PatternPayloads.Step(pos, 4, false));
        return e.cells().count() == 0 ? null : "one undo did not take the box back";
    }

    private static String refuse(final ServerLevel level) {
        final BlockPos pos = CarveRows.place(level, 25);
        final PatternEditor.Entity e = editor(level, pos);
        final FakePlayer other = CarveRows.standIn(level, Vec3.atBottomCenterOf(pos).add(0, 0, 2.2));
        final PatternPayloads.Edit one = new PatternPayloads.Edit(pos, 1, 1, IntList.of(), IntList.of(5));
        if (other.hasPermissions(1)) return "the stand-in is an operator, so this row shows nothing";
        if (PatternServer.edit(other, one) || PatternServer.step(other, new PatternPayloads.Step(pos, 2, false)) || e.cells().count() != 0) return "a player with no permission edited the pattern";
        final FakePlayer p = author(level, pos, HASTY);
        p.moveTo(p.getX(), p.getY(), p.getZ() + 20);
        if (PatternServer.edit(p, one) || e.cells().count() != 0) return "an edit from 22 blocks away was taken";
        author(level, pos, HASTY);
        if (PatternServer.edit(p, new PatternPayloads.Edit(pos, 3, 1, IntList.of(), IntList.of(5, LOG_SIZE.cells()))) || e.cells().count() != 0) return "a cell outside the log was taken";
        if (e.seq() != 3) return "a refused edit was not answered";
        if (PatternServer.edit(p, new PatternPayloads.Edit(pos.above(3), 4, 1, IntList.of(), IntList.of(5)))) return "an edit of no editor was taken";
        // all of this is one tick: a stall's worth goes in, and past the bucket the rest is refused and answered
        int taken = 0;
        for (int i = 0; i < PatternServer.BUCKET * 2; i++) if (PatternServer.edit(p, new PatternPayloads.Edit(pos, 10 + i, 10 + i, IntList.of(), IntList.of(i)))) taken++;
        // the edit outside the log was one of the bucket's
        if (taken != PatternServer.BUCKET - 1 || e.cells().count() != taken) return taken + " messages were taken in one tick, not " + (PatternServer.BUCKET - 1);
        return e.seq() == 10 + PatternServer.BUCKET * 2 - 1 ? null : "the last refused message was not answered";
    }

    // ---- saving and loading ----------------------------------------------------------------------------------------

    private static String save(final ServerLevel level) throws IOException {
        final BlockPos pos = CarveRows.place(level, 26);
        final FakePlayer p = author(level, pos);
        final PatternEditor.Entity e = editor(level, pos);
        final Path file = PatternFolder.file(PatternConfig.path(), id("row/save"));
        Files.deleteIfExists(file);
        PatternServer.edit(p, new PatternPayloads.Edit(pos, 1, 1, IntList.of(), Size.cells(STAVE)));
        command(level, pos, "stint pattern save stint_test:row/save");
        if (!Files.exists(file)) return "no file at " + file;
        if (!Patterns.get(id("row/save")).map(PatternFile::cells).equals(Optional.of(STAVE))) return "the saved pattern is not known at once";
        if (e.unsaved() || !e.name().equals(Optional.of(id("row/save")))) return "the editor does not know it is saved";
        // its own file again, with no word to overwrite; what another mod's key says in the file is kept
        final JsonObject json = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
        json.add("cantrip:stave", JsonParser.parseString("{\"slots\": 3}"));
        Files.writeString(file, json.toString());
        PatternServer.edit(p, new PatternPayloads.Edit(pos, 2, 2, IntList.of(), IntList.of(at(0, 0, 0))));
        command(level, pos, "stint pattern save");
        if (PatternFile.read(JsonParser.parseString(Files.readString(file))).cells().count() != STAVE.count() + 1) return "the second save did not write the new cell";
        // the word alone is no name: it saves under the one there is
        PatternServer.edit(p, new PatternPayloads.Edit(pos, 3, 3, IntList.of(), IntList.of(at(0, 1, 0))));
        command(level, pos, "stint pattern save overwrite");
        final PatternFile again = PatternFile.read(JsonParser.parseString(Files.readString(file)));
        if (e.unsaved() || again.cells().count() != STAVE.count() + 2) return "save overwrite did not save under the name there is";
        if (!again.others().equals(Map.of("cantrip:stave", JsonParser.parseString("{\"slots\": 3}")))) return "another mod's key was lost: " + again.others();
        // another editor may not take its name without the word
        final BlockPos two = pos.offset(-2, 0, 0);
        final PatternEditor.Entity other = editor(level, two);
        PatternServer.edit(p, new PatternPayloads.Edit(two, 3, 3, IntList.of(), IntList.of(7)));
        command(level, two, "stint pattern save stint_test:row/save");
        if (!PatternFile.read(JsonParser.parseString(Files.readString(file))).equals(again) || !other.unsaved()) return "another editor replaced the pattern unasked";
        command(level, two, "stint pattern save stint_test:row/save overwrite");
        final PatternFile replaced = PatternFile.read(JsonParser.parseString(Files.readString(file)));
        if (!replaced.cells().equals(mask(7)) || replaced.others().size() != 1) return "overwrite did not replace its cells alone";
        // an unsaved editor is not removed without the word, a saved one is
        PatternServer.edit(p, new PatternPayloads.Edit(two, 4, 4, IntList.of(), IntList.of(8)));
        command(level, two, "stint pattern remove");
        if (PatternEditor.at(level, two).isEmpty()) return "an editor with unsaved changes was removed";
        command(level, two, "stint pattern remove discard");
        return PatternEditor.at(level, two).isEmpty() ? null : "remove discard left the editor";
    }

    private static String unsafe(final ServerLevel level) throws IOException {
        final BlockPos pos = CarveRows.place(level, 27);
        final FakePlayer p = author(level, pos);
        final PatternEditor.Entity e = editor(level, pos);
        PatternServer.edit(p, new PatternPayloads.Edit(pos, 1, 1, IntList.of(), IntList.of(1)));
        final Path game = PatternConfig.path().toAbsolutePath().normalize();
        Files.createDirectories(game);
        final Path above = game.getParent();
        final List<Path> before = files(above);
        for (final String bad : new String[] {"..:x", "stint_test:../../../x", "stint_test:a/../../../../x", "stint_test:con", "stint_test:a.b"}) {
            command(level, pos, "stint pattern save " + bad + " overwrite");
        }
        if (!files(above).equals(before)) return "an unsafe name wrote a file";
        return e.unsaved() && e.name().isEmpty() ? null : "an unsafe name was taken as saved";
    }

    private static List<Path> files(final Path dir) throws IOException {
        try (Stream<Path> s = Files.walk(dir)) {
            // the server's own logs and caches under its folder change as it runs
            return s.filter(Files::isRegularFile).filter(f -> f.toString().endsWith(".json") || f.toString().endsWith(".part")).filter(f -> !f.toString().contains("probe")).sorted().toList();
        }
    }

    /** Water beside an editor runs round it, not through it. */
    private static String water(final ServerLevel level) {
        final BlockPos pos = CarveRows.place(level, 21);
        final PatternEditor.Entity e = editor(level, pos);
        PatternServer.edit(author(level, pos), new PatternPayloads.Edit(pos, 1, 1, IntList.of(), IntList.of(3)));
        final BlockPos beyond = pos.offset(-1, 0, 1);
        // a rim round the floor: water runs only toward a drop when there is one near, and would never go round the editor
        for (int i = -3; i <= 4; i++) {
            for (final BlockPos p : new BlockPos[] {pos.offset(i, 0, -3), pos.offset(i, 0, 4), pos.offset(-3, 0, i), pos.offset(4, 0, i)}) {
                level.setBlock(p, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
            }
        }
        level.setBlock(pos.offset(1, 0, 0), net.minecraft.world.level.block.Blocks.WATER.defaultBlockState(), 3);
        CarveRows.once("pattern-water", () -> !level.getFluidState(beyond).isEmpty(), () -> {
            final boolean ran = !level.getFluidState(beyond).isEmpty();
            final boolean stands = PatternEditor.at(level, pos).map(x -> x == e && x.cells().equals(mask(3))).orElse(false);
            level.setBlock(pos.offset(1, 0, 0), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            return !stands ? "the water washed the editor away" : ran ? null : "the water did not run, so this row shows nothing";
        });
        return CarveRows.GOING_ON;
    }

    private static String load(final ServerLevel level) throws Patterns.Refused {
        final BlockPos pos = CarveRows.place(level, 16);
        final FakePlayer p = author(level, pos);
        final PatternEditor.Entity e = editor(level, pos);
        Patterns.save(PatternConfig.path(), id("row/load"), STAVE, Map.of("cantrip:stave", JsonParser.parseString("{\"slots\": 2}")), true);
        PatternServer.edit(p, new PatternPayloads.Edit(pos, 1, 1, IntList.of(), IntList.of(1, 2)));
        command(level, pos, "stint pattern load stint_test:row/load");
        if (!e.cells().equals(STAVE) || e.unsaved() || !e.name().equals(Optional.of(id("row/load")))) return "the pattern did not open in the editor";
        if (e.others().size() != 1) return "the other mods' keys did not come with it";
        PatternServer.step(p, new PatternPayloads.Step(pos, 2, false));
        if (!e.cells().equals(mask(1, 2))) return "one undo did not take the load back";
        // and the name with it: a save with no name may not write these cells over the pattern that was loaded
        command(level, pos, "stint pattern save");
        if (e.name().isPresent() || !Patterns.get(id("row/load")).map(PatternFile::cells).equals(Optional.of(STAVE))) return "cells from before a load were saved under its name";
        command(level, pos, "stint pattern load stint_test:no/such");
        return e.cells().equals(mask(1, 2)) ? null : "a pattern nobody has changed the editor";
    }

    /** For a full-pack run after a {@code /reload}: what {@code pattern-save} and {@code pattern-load} wrote is read back through the data pack. */
    private static String reloaded() {
        final Optional<PatternFile> p = Patterns.get(id("row/load"));
        if (p.isEmpty()) return "the pattern saved before the reload is not in the data pack (" + Patterns.all().size() + " known)";
        return p.get().cells().equals(STAVE) && p.get().others().size() == 1 ? null : "it read back as another pattern";
    }

    // ---- carving a saved pattern -----------------------------------------------------------------------------------

    private static final ResourceLocation TARGET = dev.acemagex.stint.pattern.PatternCommands.TEST_TARGET;

    /** Each carving is a stroke of its own, as a player's are: the server counts chips a second within one. */
    private static int stroke = 1970;

    /** A tall workpiece named for a pattern saved under a name, its stint begun; or why not. */
    private static Optional<String> begun(final ServerLevel level, final BlockPos pos, final FakePlayer p, final ResourceLocation id, final CellMask cells) throws Patterns.Refused {
        Patterns.save(PatternConfig.path(), id, cells, Map.of(), true);
        if (!WorkpiecesImpl.INSTANCE.placeTall(level, pos, Optional.of(id))) return Optional.of("the tall workpiece did not place");
        stroke++;
        // touched on its upper block: either belongs to it
        final var s = Stint.engine().begin(p, TARGET, new dev.acemagex.heddle.api.Touched.Block(pos.above(), Direction.SOUTH, Vec3.atCenterOf(pos.above())));
        return open(level, pos) ? Optional.empty() : Optional.of("the carve did not begin: " + s);
    }

    private static Optional<StepView> carving(final ServerLevel level, final BlockPos pos) {
        return Stint.engine().at(level.dimension(), pos).flatMap(r -> r.steps().stream().filter(x -> x.id().equals("carve")).findFirst());
    }

    private static boolean open(final ServerLevel level, final BlockPos pos) {
        return carving(level, pos).map(StepView::state).orElse(null) == StepState.PENDING;
    }

    /** One chip through the path a player's picks take, its hit on the piece's own anchor (the lower block's top). */
    private static void chip(final ServerLevel level, final BlockPos pos, final FakePlayer p, final int x, final int y, final int z, final Direction face, final int size, final int millis) {
        final CellGrid g = Workpiece.at(level, pos).orElseThrow().grid();
        final CellChip c = new CellChip(g.index(x, y, z), face, Carving.tag(size, 0.5, 0.5));
        final RecordView r = Stint.engine().at(level.dimension(), pos).orElseThrow();
        Stint.CARVE_PICKS.replayForTest(p, r, new PickSample(Optional.of(new Anchor.Face(pos, Direction.UP, 0.5F, 0.5F)), face, c.cell(), millis, List.of(c)), stroke);
    }

    private static String carve(final ServerLevel level) throws Patterns.Refused {
        final BlockPos pos = CarveRows.place(level, 17);
        final FakePlayer p = author(level, pos);
        // on a ledge in front of the log's middle, so both its blocks are within reach
        p.moveTo(p.getX(), p.getY() + 0.5, p.getZ());
        final Optional<String> no = begun(level, pos, p, id("row/carve"), STAVE);
        if (no.isPresent()) return no.get();
        final Workpiece.Entity e = Workpiece.at(level, pos.above()).orElseThrow();
        int millis = 0;
        for (int round = 0; round < 64 && open(level, pos); round++) {
            final CellGrid g = e.grid();
            final List<int[]> chips = new ArrayList<>();
            for (int i = 0; i < g.size(); i++) {
                if (!g.solid(i) || STAVE.has(i)) continue;
                for (final Direction d : Direction.values()) {
                    if (!g.open(i, d)) continue;
                    chips.add(new int[] {i, d.get3DDataValue()});
                    break;
                }
            }
            for (final int[] c : chips) {
                if (!open(level, pos)) break;
                millis += 10;
                chip(level, pos, p, g.x(c[0]), g.y(c[0]), g.z(c[0]), Direction.from3DDataValue(c[1]), 1, millis);
            }
        }
        // the sequence is the mark and the carve, so its stint ends complete, and with "harvest": false the piece stands
        if (Stint.engine().at(level.dimension(), pos).isPresent()) return "the carve is not complete: " + carving(level, pos);
        final CellGrid g = e.grid();
        if (Carving.guideLeft(g, STAVE) != STAVE.count() || !Carving.free(g, STAVE)) return "the stave is not whole and free: " + Carving.guideLeft(g, STAVE) + " of " + STAVE.count();
        return Carving.guideLeft(g, STAVE) > 0 && Workpiece.is(level.getBlockState(pos.above())) ? null : "the upper block is gone";
    }

    private static String ruin(final ServerLevel level) throws Patterns.Refused {
        final BlockPos pos = CarveRows.place(level, 18);
        final FakePlayer p = author(level, pos);
        final Optional<String> no = begun(level, pos, p, id("row/ruin"), STAVE);
        if (no.isPresent()) return no.get();
        // straight in from the south in the upper block (y 24): wood to z 9, then the shaft at z 8
        for (int z = 15; z >= 9; z--) chip(level, pos, p, 8, 24, z, Direction.SOUTH, 1, (16 - z) * 100);
        if (!open(level, pos)) return "chips that took only wood ended the stint";
        if (Workpiece.at(level, pos).orElseThrow().grid().solid(at(8, 24, 9))) return "the wood in front of the shaft was not taken in the upper block";
        chip(level, pos, p, 8, 24, 8, Direction.SOUTH, 1, 900);
        return Stint.engine().at(level.dimension(), pos).isEmpty() ? null : "a cell of the pattern chipped away did not ruin it";
    }

    private static String resave(final ServerLevel level) throws Patterns.Refused {
        final BlockPos pos = CarveRows.place(level, 19);
        final FakePlayer p = author(level, pos);
        final Optional<String> no = begun(level, pos, p, id("row/resave"), STAVE);
        if (no.isPresent()) return no.get();
        // the same name saved again as the log's south face: carving goes on round what it began with
        Patterns.save(PatternConfig.path(), id("row/resave"), LOG_SIZE.mask(PatternShapes.plane(LOG_SIZE, at(0, 0, 15), at(15, 31, 15), Direction.Axis.Z)), Map.of(), true);
        chip(level, pos, p, 8, 20, 15, Direction.SOUTH, 1, 100);
        if (Workpiece.at(level, pos).orElseThrow().grid().solid(at(8, 20, 15))) return "the chip was not taken, so this row shows nothing";
        if (!open(level, pos)) return "a pattern saved again changed the carve under way";
        // a second workpiece takes the new one
        Stint.engine().end(Stint.engine().file().at(level.dimension(), pos).orElseThrow(), dev.acemagex.stint.api.StintEndReason.RESET_BY_COMMAND, Optional.empty(), Optional.empty());
        WorkpiecesImpl.INSTANCE.placeTall(level, pos, Optional.of(id("row/resave")));
        stroke++;
        Stint.engine().begin(p, TARGET, new dev.acemagex.heddle.api.Touched.Block(pos, Direction.SOUTH, Vec3.atCenterOf(pos)));
        if (!open(level, pos)) return "the second carve did not begin";
        chip(level, pos, p, 8, 20, 15, Direction.SOUTH, 1, 100);
        return open(level, pos) ? "the second carve did not take the pattern as saved again" : null;
    }

    /** A right-click on each size of workpiece finds the target file that takes it, though one that cannot is asked first; a pile none takes is refused, with why. */
    private static String touched(final ServerLevel level) throws Patterns.Refused {
        final BlockPos pos = CarveRows.place(level, 26);
        final FakePlayer p = author(level, pos);
        final Engine e = Stint.engine();
        Patterns.save(PatternConfig.path(), id("row/touched"), STAVE, Map.of(), true);
        // each piece on a place of its own, none beside another: a place keeps the record of what was worked there
        final BlockPos low = pos.offset(-3, 0, 0);
        final BlockPos high = pos.offset(-1, 0, 0);
        for (final BlockPos tall : new BlockPos[] {low, high}) {
            if (!WorkpiecesImpl.INSTANCE.placeTall(level, tall, Optional.of(id("row/touched")))) return "the tall workpiece did not place";
            final BlockPos at = tall.equals(high) ? tall.above() : tall;
            if (!CarveRows.mark(e, p, at, Direction.SOUTH).map(RecordView::targetFile).equals(Optional.of(TARGET))) {
                return "a tall workpiece touched on its " + (tall.equals(high) ? "upper" : "lower") + " block did not begin its carve: " + CarveRows.lastStart;
            }
        }
        final BlockPos single = pos.offset(1, 0, 0);
        WorkpiecesImpl.INSTANCE.place(level, single);
        final Optional<RecordView> one = CarveRows.mark(e, p, single, Direction.SOUTH);
        if (!one.map(r -> r.targetFile().getPath()).equals(Optional.of("test/carve"))) return "a workpiece of one block did not begin its own carve: " + CarveRows.lastStart;
        final BlockPos pile = pos.offset(3, 0, 0);
        for (int i = 0; i < 3; i++) WorkpiecesImpl.INSTANCE.place(level, pile.above(i));
        if (CarveRows.mark(e, p, pile, Direction.SOUTH).isPresent()) return "a pile of three was begun";
        return CarveRows.lastStart.startsWith("refused: ") ? null : "a pile of three was not refused: " + CarveRows.lastStart;
    }

    /** {@code /stint test pattern}: in creative, or for a player busy with something else, it begins nothing and leaves no log; free and in survival it begins. */
    private static String notBegun(final ServerLevel level) throws Patterns.Refused {
        final BlockPos pos = CarveRows.place(level, 27);
        final FakePlayer p = author(level, pos);
        Patterns.save(PatternConfig.path(), id("row/not_begun"), STAVE, Map.of(), true);
        // the rows share one stand-in, which may hold an earlier row's stint still
        for (final var held : dev.acemagex.heddle.api.HeddleApi.activities().list(p)) {
            dev.acemagex.heddle.api.HeddleApi.activities().get(p, held.kind(), held.key()).ifPresent(dev.acemagex.heddle.api.Activity::end);
        }
        final String command = "stint test pattern stint_test:row/not_begun";
        final net.minecraft.world.level.GameType was = p.gameMode.getGameModeForPlayer();
        try {
            p.gameMode.changeGameModeForPlayer(net.minecraft.world.level.GameType.CREATIVE);
            level.getServer().getCommands().performPrefixedCommand(p.createCommandSourceStack(), command);
            if (!level.getBlockState(pos).isAir() || !level.getBlockState(pos.above()).isAir()) return "a start refused in creative left its log";
        } finally {
            p.gameMode.changeGameModeForPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        }
        try {
            final var busy = dev.acemagex.heddle.api.HeddleApi.activities().begin(p, dev.acemagex.heddle.api.BeginRequest.of(dev.acemagex.stint.run.Sessions.LIVE, "stint_test:busy"));
            if (!(busy instanceof dev.acemagex.heddle.api.Begun.Started s)) return "the stand-in could not be made busy, so this row shows nothing: " + busy;
            level.getServer().getCommands().performPrefixedCommand(p.createCommandSourceStack(), command);
            final boolean left = !level.getBlockState(pos).isAir() || !level.getBlockState(pos.above()).isAir();
            final boolean began = Stint.engine().at(level.dimension(), pos).isPresent();
            s.activity().end();
            if (began) return "a busy player began the carve, so this row shows nothing";
            if (left) return "a start refused to a busy player left its log";
            level.getServer().getCommands().performPrefixedCommand(p.createCommandSourceStack(), command);
            return open(level, pos) ? null : "free and in survival, the carve did not begin";
        } finally {
            p.gameMode.changeGameModeForPlayer(was);
        }
    }

    // ---- the tall workpiece ----------------------------------------------------------------------------------------

    private static String tall(final ServerLevel level) {
        final BlockPos pos = CarveRows.place(level, 20);
        final BlockPos top = pos.above();
        final Engine e = Stint.engine();
        if (!WorkpiecesImpl.INSTANCE.placeTall(level, pos, Optional.empty())) return "it did not place";
        final Workpiece.Entity be = Workpiece.at(level, top).orElseThrow();
        if (be.grid().ny() != 32 || !be.getBlockPos().equals(pos)) return "the upper block does not read the lower one's cells";
        // the upper block's west half carved away: a player walks into it and stops at its cells; the lower block is whole
        final IntArrayList west = new IntArrayList();
        for (int y = 16; y < 32; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 8; x++) west.add(be.grid().index(x, y, z));
        be.carve(west);
        final FakePlayer p = CarveRows.standIn(level, new Vec3(pos.getX() - 1.0, top.getY(), pos.getZ() + 0.5));
        p.move(MoverType.SELF, new Vec3(1.5, 0, 0));
        final double want = 0.5 - p.getBbWidth() / 2;
        if (Math.abs(p.getX() - pos.getX() - want) > 0.01) return "a player walking into the upper half stopped at x " + (p.getX() - pos.getX()) + ", not " + want;
        p.move(MoverType.SELF, new Vec3(0, -0.5, 0));
        if (Math.abs(p.getY() - top.getY()) > 0.01) return "the lower block's cells did not hold the player up: y " + (p.getY() - top.getY());
        // then the lower block's west half too: the same player falls to the floor beside its cells, and walks into them there
        final IntArrayList low = new IntArrayList();
        for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 8; x++) low.add(be.grid().index(x, y, z));
        be.carve(low);
        p.move(MoverType.SELF, new Vec3(0, -2, 0));
        if (Math.abs(p.getY() - pos.getY()) > 0.01) return "a player over the carved lower half stayed at y " + (p.getY() - pos.getY());
        p.move(MoverType.SELF, new Vec3(0.5, 0, 0));
        if (Math.abs(p.getX() - pos.getX() - want) > 0.01) return "the lower half's cells stopped a player at x " + (p.getX() - pos.getX()) + ", not " + want;
        // either block gone takes the other
        level.removeBlock(top, false);
        if (!level.getBlockState(pos).isAir()) return "the lower block stayed without its upper";
        WorkpiecesImpl.INSTANCE.placeTall(level, pos, Optional.empty());
        level.removeBlock(pos, false);
        if (!level.getBlockState(top).isAir()) return "the upper block stayed without its lower";
        // a single one placed over either block of a tall one is single, whole and sixteen high
        for (final BlockPos over : new BlockPos[] {pos, top}) {
            WorkpiecesImpl.INSTANCE.placeTall(level, pos, Optional.empty());
            if (!WorkpiecesImpl.INSTANCE.place(level, over)) return "a single workpiece did not place over a tall one";
            final Workpiece.Entity one = Workpiece.at(level, over).orElseThrow();
            if (one.grid().ny() != 16 || !Workpiece.part(level.getBlockState(over)).equals(Optional.of(Workpiece.Part.SINGLE)) || !level.getBlockState(over.equals(pos) ? top : pos).isAir()) return "what is left of a tall piece under a single one: " + one.grid();
            level.removeBlock(over, false);
        }
        // two single ones, one on the other, are no tall piece: the carve refuses them
        WorkpiecesImpl.INSTANCE.place(level, pos);
        WorkpiecesImpl.INSTANCE.place(level, top);
        final FakePlayer a = author(level, pos);
        e.begin(a, TARGET, new dev.acemagex.heddle.api.Touched.Block(pos, Direction.SOUTH, Vec3.atCenterOf(pos)));
        // the stint is there, its carve never ready: no chip is taken
        stroke++;
        if (e.at(level.dimension(), pos).isPresent()) chip(level, pos, a, 8, 8, 15, Direction.SOUTH, 1, 100);
        return Workpiece.at(level, pos).orElseThrow().grid().solidCount() == 4096 ? null : "two single workpieces were carved as a tall one";
    }

    /** A piston at each half, and one at a stone that shows they push: neither half moves, and no cell is lost. */
    private static String pushed(final ServerLevel level) {
        final BlockPos pos = CarveRows.place(level, 22);
        if (!WorkpiecesImpl.INSTANCE.placeTall(level, pos, Optional.empty())) return "it did not place";
        final Workpiece.Entity be = Workpiece.at(level, pos).orElseThrow();
        be.carve(IntList.of(at(0, 0, 0), at(0, 31, 0)));
        final CellMask was = be.grid().mask();
        final BlockPos stone = pos.offset(0, 0, 3);
        level.setBlock(stone, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
        for (final BlockPos at : new BlockPos[] {pos, pos.above(), stone}) {
            level.setBlock(at.east(), net.minecraft.world.level.block.Blocks.PISTON.defaultBlockState().setValue(net.minecraft.world.level.block.piston.PistonBaseBlock.FACING, Direction.WEST), 3);
            level.setBlock(at.east(2), net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
        }
        // once the stone has been pushed, the others have had their turn too: they were powered before it
        CarveRows.once("workpiece-pushed", () -> level.getBlockState(stone.west()).is(net.minecraft.world.level.block.Blocks.STONE), () -> {
            if (!level.getBlockState(stone.west()).is(net.minecraft.world.level.block.Blocks.STONE)) return "the pistons do not push, so this row shows nothing";
            final Optional<Workpiece.Entity> e = Workpiece.whole(level, List.of(pos, pos.above()));
            return e.isPresent() && e.get().grid().mask().equals(was) ? null : "a piston moved or broke a tall workpiece";
        });
        return CarveRows.GOING_ON;
    }

    /** A one-block workpiece as Stint 0.7.3 saved it: no part in its state, its cells alone in its data. */
    private static String old(final ServerLevel level) {
        final BlockPos pos = CarveRows.place(level, 23);
        WorkpiecesImpl.INSTANCE.place(level, pos);
        final Workpiece.Entity e = Workpiece.at(level, pos).orElseThrow();
        e.carve(IntList.of(0, 17, 4095));
        final var ops = net.minecraft.nbt.NbtOps.INSTANCE;
        final net.minecraft.nbt.CompoundTag data = new net.minecraft.nbt.CompoundTag();
        data.putString("id", "stint:workpiece");
        data.put("cells", CellGrid.CODEC.encodeStart(ops, e.grid()).getOrThrow());
        final net.minecraft.nbt.CompoundTag name = new net.minecraft.nbt.CompoundTag();
        name.putString("Name", "stint:workpiece");
        final var state = net.minecraft.world.level.block.state.BlockState.CODEC.parse(ops, name).getOrThrow();
        if (!Workpiece.part(state).equals(Optional.of(Workpiece.Part.SINGLE))) return "a state saved with no part is " + state;
        final var back = net.minecraft.world.level.block.entity.BlockEntity.loadStatic(pos, state, data, level.registryAccess());
        return back instanceof Workpiece.Entity b && b.grid().snapshot().equals(e.grid().snapshot()) ? null : "its cells did not read back";
    }
}
