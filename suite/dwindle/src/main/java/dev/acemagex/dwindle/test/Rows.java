package dev.acemagex.dwindle.test;

import dev.acemagex.dwindle.api.DwindleApi;
import dev.acemagex.dwindle.api.SizeChange;
import dev.acemagex.dwindle.body.Small;
import dev.acemagex.dwindle.net.NumbersMessage;
import dev.acemagex.dwindle.rules.Num;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The server's own rows ({@code /dwindle test row <name>}, testing/world.json): what only a running world shows, played with a stand-in
 * player. Under Heddle's test switch only.
 */
public final class Rows {

    private static final double TINY = Scene.TINY;
    /** Whatever makes a player small or large besides Dwindle. */
    private static final ResourceLocation FOREIGN = ResourceLocation.fromNamespaceAndPath("dwindle_test", "foreign");
    private static final Map<String, Consumer<Scene>> ROWS = new LinkedHashMap<>();
    private static boolean listening;
    /** Whom somebody else's rule keeps from leaving their world, by name. */
    private static String kept = "";

    static {
        ROWS.put("numbers", Rows::numbers);
        ROWS.put("sizes", Rows::sizes);
        ROWS.put("try", Rows::tries);
        ROWS.put("grow-open", Rows::growOpen);
        ROWS.put("grow-beside-wall", Rows::growBesideWall);
        ROWS.put("grow-in-hole", Rows::growInHole);
        ROWS.put("grow-not-through-wall", Rows::growNotThroughWall);
        ROWS.put("grow-walled", Rows::growWalled);
        ROWS.put("grow-far", Rows::growFar);
        ROWS.put("grow-riding", Rows::growRiding);
        ROWS.put("grown-by-others", Rows::grownByOthers);
        ROWS.put("kept", Rows::kept);
        ROWS.put("death", Rows::death);
        ROWS.put("end", Rows::end);
        ROWS.put("nether", Rows::nether);
        TinyRows.add(ROWS);
        MoveRows.add(ROWS);
        FirstRows.add(ROWS);
        CellRows.add(ROWS);
        CarryRows.add(ROWS);
        HandRows.add(ROWS);
        CarveRows.add(ROWS);
        SmallRows.add(ROWS);
        GradeRows.add(ROWS);
    }

    private Rows() {
    }

    public static Iterable<String> names() {
        return ROWS.keySet();
    }

    /** Runs a row by name; false when there is none. */
    public static boolean run(final MinecraftServer server, final String name) {
        final Consumer<Scene> row = ROWS.get(name);
        if (row == null) return false;
        if (!listening) {
            listening = true;
            NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, e -> Scene.tick(e.getServer()));
            NeoForge.EVENT_BUS.addListener(EntityTravelToDimensionEvent.class, e -> {
                if (e.getEntity().getScoreboardName().equals(kept)) e.setCanceled(true);
            });
        }
        final Scene s = new Scene(server, name, List.copyOf(ROWS.keySet()).indexOf(name));
        s.guard(() -> {
            s.types("dwindle try all back");
            s.floor(s.level, s.at);
            s.later(2, () -> {
                s.joins();
                s.later(2, () -> row.accept(s));
            });
        });
        return true;
    }

    // ---- the numbers --------------------------------------------------------------------------------------------------

    /** The numbers here stand on their own: what the game gives a player, times what the file says for a sixteenth and below. */
    private static void numbers(final Scene s) {
        final ServerPlayer p = s.who.player();
        s.check(s.types("dwindle @") == 1, "the command makes them small");
        s.later(1, () -> {
            small(s, p, TINY);
            p.setSprinting(true);
            s.later(1, () -> {
                is(s, p, Attributes.MOVEMENT_SPEED, 0.1 * 1.3 * 0.25);
                p.setSprinting(false);
                // a blow, on one who hangs in the air and moves nowhere
                p.setOnGround(false);
                p.setDeltaMovement(Vec3.ZERO);
                p.knockback(0.4, 1, 0);
                s.near(p.getDeltaMovement().x, -0.4 * 0.125, 1e-6, "how far a blow throws");
                p.setDeltaMovement(Vec3.ZERO);
                p.setOnGround(true);
                // as much larger again by somebody else's doing: a normal body, with nothing of ours on it
                p.getAttribute(Attributes.SCALE).addTransientModifier(new AttributeModifier(FOREIGN, 1 / TINY - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
                s.later(1, () -> {
                    s.near(p.getScale(), 1, 1e-6, "the size of both");
                    is(s, p, Attributes.MOVEMENT_SPEED, 0.1);
                    is(s, p, Attributes.JUMP_STRENGTH, 0.42);
                    is(s, p, Attributes.GRAVITY, 0.08);
                    is(s, p, Attributes.EXPLOSION_KNOCKBACK_RESISTANCE, 0);
                    is(s, p, Attributes.FALL_DAMAGE_MULTIPLIER, 1);
                    s.near(p.getBbWidth(), 0.6, 1e-5, "the width");
                    p.getAttribute(Attributes.SCALE).removeModifier(FOREIGN);
                    s.later(1, () -> {
                        small(s, p, TINY);
                        s.ok();
                    });
                });
            });
        });
    }

    /** The size of the body itself, and the paces and lengths that are the same for a sixteenth and for every smaller one. */
    private static void small(final Scene s, final ServerPlayer p, final double size) {
        s.near(p.getScale(), size, 1e-6, "the size");
        s.near(p.getBbWidth(), 0.6 * size, 1e-6, "the width");
        s.near(p.getBbHeight(), 1.8 * size, 1e-6, "the height");
        s.near(p.getEyeHeight(), 1.62 * size, 1e-6, "the eyes");
        s.near(p.getBoundingBox().getXsize(), 0.6 * size, 1e-6, "the box itself");
        is(s, p, Attributes.MOVEMENT_SPEED, 0.1 * 0.125);
        is(s, p, Attributes.JUMP_STRENGTH, 0.42 * 0.167);
        is(s, p, Attributes.GRAVITY, 0.08 * 0.25);
        is(s, p, Attributes.STEP_HEIGHT, 0.6 * 0.0625);
        is(s, p, Attributes.BLOCK_INTERACTION_RANGE, 1);
        is(s, p, Attributes.ENTITY_INTERACTION_RANGE, 0.67);
        is(s, p, Attributes.FALL_DAMAGE_MULTIPLIER, 0);
        is(s, p, NeoForgeMod.SWIM_SPEED, 0.25);
        // a blast asks this and not the event of a blow: the same eighth is left
        is(s, p, Attributes.EXPLOSION_KNOCKBACK_RESISTANCE, 0.875);
    }

    private static void is(final Scene s, final ServerPlayer p, final Holder<Attribute> attribute, final double should) {
        s.near(p.getAttributeValue(attribute), should, 1e-6, attribute.getRegisteredName());
    }

    /** The game itself stops at a sixteenth. */
    private static void sizes(final Scene s) {
        final ServerPlayer p = s.who.player();
        s.check(s.types("dwindle size @ 0.01") == 0 && p.getScale() == 1, "a size below the smallest is refused");
        s.check(s.types("dwindle size @ 0.03") == 1, "the smallest is given");
        s.later(1, () -> {
            small(s, p, 0.03);
            s.check(s.types("dwindle size @ 0.0625") == 1, "a sixteenth is given");
            s.later(1, () -> {
                small(s, p, 0.0625);
                s.check(s.types("dwindle size @ 0.03125") == 1, "half of that is given");
                s.later(1, () -> {
                    small(s, p, 0.03125);
                    s.ok();
                });
            });
        });
    }

    private static void tries(final Scene s) {
        final ServerPlayer p = s.who.player();
        final Path file = FMLPaths.CONFIGDIR.get().resolve("dwindle-server.toml");
        s.types("dwindle @");
        s.who.last(NumbersMessage.class);
        s.check(s.types("dwindle try walk 0.5") == 1, "the command changes a number");
        final NumbersMessage told = s.who.last(NumbersMessage.class);
        s.check(told != null && told.numbers().get(Num.WALK) == 0.5, "the player's own computer is told at once: " + told);
        s.check(read(file).contains("walk = 0.5"), "it stands in the file");
        s.later(1, () -> {
            is(s, p, Attributes.MOVEMENT_SPEED, 0.05);
            s.check(s.types("dwindle try gravity 0") == 0, "a number that lets everybody float is refused");
            s.check(s.types("dwindle try walk 0.0625") == 1 && s.types("dwindle try gravity 0.0625") == 1, "two more are changed");
            s.later(1, () -> {
                is(s, p, Attributes.MOVEMENT_SPEED, 0.1 * 0.0625);
                is(s, p, Attributes.GRAVITY, 0.08 * 0.0625);
                s.types("dwindle try walk back");
                s.later(1, () -> {
                    is(s, p, Attributes.MOVEMENT_SPEED, 0.1 * 0.125);
                    is(s, p, Attributes.GRAVITY, 0.08 * 0.0625);
                    s.types("dwindle try all back");
                    // and by hand, in the file
                    s.later(40, () -> {
                        is(s, p, Attributes.GRAVITY, 0.08 * 0.25);
                        final String is = read(file);
                        s.check(is.contains("walk = 0.125") && is.contains("tiny_size = 0.03125"), "the file is as shipped");
                        s.who.last(NumbersMessage.class);
                        // and with the size as 0.1.0 wrote it, when a sixteenth was shipped
                        write(file, is.replace("walk = 0.125", "walk = 0.75").replace("tiny_size = 0.03125", "size = 0.0625"));
                        s.until(400, () -> Math.abs(p.getAttributeValue(Attributes.MOVEMENT_SPEED) - 0.075) < 1e-6, "the changed file to count", () -> {
                            final NumbersMessage again = s.who.last(NumbersMessage.class);
                            s.check(again != null && again.numbers().get(Num.WALK) == 0.75, "the player's own computer is told of the file: " + again);
                            s.check(again.numbers().get(Num.SIZE) == TINY, "a file from before 1/32 takes over the new size: " + again);
                            s.types("dwindle try all back");
                            s.ok();
                        });
                    });
                });
            });
        });
    }

    private static String read(final Path file) {
        try {
            return Files.readString(file);
        } catch (final IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void write(final Path file, final String text) {
        try {
            Files.writeString(file, text);
        } catch (final IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    // ---- growing ------------------------------------------------------------------------------------------------------

    private static void growOpen(final Scene s) {
        final Vec3 at = Vec3.atBottomCenterOf(s.at).add(0.21, 0, -0.13);
        s.smallAt(s.level, at);
        s.later(5, () -> {
            s.who.player().setDeltaMovement(0.3, -1, 0);
            s.who.player().fallDistance = 30;
            s.check(s.types("dwindle grow @") == 1, "they grow");
            s.bigAndFree();
            s.isAt(s.level, at, 1e-6, "where they stood");
            s.check(Small.OF.get(s.who.player()).equals(Small.BIG), "nothing is kept of it");
            s.check(s.types("dwindle grow @") == 0, "one who is big doesn't grow");
            // on the highest block there can be: above it is room too
            final BlockPos top = s.at.atY(s.level.getMaxBuildHeight() - 1);
            Scene.fill(s.level, top, top, Blocks.STONE);
            s.smallAt(s.level, Vec3.atBottomCenterOf(top.above()));
            s.later(2, () -> {
                s.types("dwindle grow @");
                s.bigAndFree();
                s.isAt(s.level, Vec3.atBottomCenterOf(top.above()), 1e-6, "where they stood, at the build limit");
                Scene.fill(s.level, top, top, Blocks.AIR);
                s.ok();
            });
        });
    }

    private static void growBesideWall(final Scene s) {
        // a wall to the west whose face the small body touches
        Scene.fill(s.level, s.at.offset(-1, 0, -3), s.at.offset(-1, 3, 3), Blocks.STONE);
        final Vec3 at = Vec3.atLowerCornerOf(s.at).add(0.01876, 0, 0.5);
        s.smallAt(s.level, at);
        s.later(2, () -> {
            s.types("dwindle grow @");
            s.bigAndFree();
            s.isAt(s.level, at, 0.31, "just beside the wall");
            s.check(s.who.player().getX() > s.at.getX(), "on their own side of it");
            s.ok();
        });
    }

    /** Shrinks on the floor, walks to another place until that is remembered, and slips into a hole in solid stone. */
    private static void intoHole(final Scene s, final BlockPos other, final BlockPos hole, final Runnable then) {
        s.hole(s.level, hole);
        s.smallAt(s.level, Vec3.atBottomCenterOf(s.at));
        s.stands(s.level, Vec3.atBottomCenterOf(other));
        s.until(60, () -> Small.OF.get(s.who.player()).newest().filter(p -> p.at().distanceTo(Vec3.atBottomCenterOf(other)) < 0.4).isPresent(), "the new place to be remembered", () -> {
            s.stands(s.level, Vec3.atBottomCenterOf(hole));
            // longer than it takes to look for a place again: there is none here
            s.later(45, () -> {
                s.check(Small.OF.get(s.who.player()).newest().orElseThrow().at().distanceTo(Vec3.atBottomCenterOf(other)) < 0.4, "a hole is no place to remember");
                then.run();
            });
        });
    }

    private static void growInHole(final Scene s) {
        final BlockPos other = s.at.offset(4, 0, 3);
        intoHole(s, other, s.at.offset(0, 0, 20), () -> {
            s.types("dwindle grow @");
            s.bigAndFree();
            s.isAt(s.level, Vec3.atBottomCenterOf(other), 0.4, "at the newest place with room");
            s.ok();
        });
    }

    private static void growNotThroughWall(final Scene s) {
        final BlockPos hole = s.at.offset(0, 0, 20);
        final BlockPos wall = hole.east();
        final Vec3 room = Vec3.atBottomCenterOf(hole.east(2));
        s.hole(s.level, hole);
        Scene.fill(s.level, hole.east(2), hole.east(2).above(), Blocks.AIR);
        // first with a gap under the wall, to show that this room would do
        s.level.setBlock(wall, Blocks.STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP), 2);
        s.smallAt(s.level, Vec3.atBottomCenterOf(hole));
        s.later(2, () -> {
            s.types("dwindle grow @");
            s.bigAndFree();
            s.isAt(s.level, room, 0.01, "in the room they could see");
            s.stands(s.level, Vec3.atBottomCenterOf(s.at));
            s.smallAt(s.level, Vec3.atBottomCenterOf(hole));
            Scene.fill(s.level, wall, wall, Blocks.STONE);
            s.later(2, () -> {
                s.types("dwindle grow @");
                s.bigAndFree();
                s.isAt(s.level, Vec3.atBottomCenterOf(s.at), 0.01, "where they shrank, and not behind the wall");
                s.ok();
            });
        });
    }

    private static void growWalled(final Scene s) {
        final BlockPos other = s.at.offset(4, 0, 3);
        final BlockPos hole = s.at.offset(0, 0, 20);
        final BlockPos bed = s.at.offset(-4, 0, -4);
        final ServerPlayer p = s.who.player();
        p.setRespawnPosition(Level.OVERWORLD, bed, 0, true, false);
        intoHole(s, other, hole, () -> {
            Scene.fill(s.level, other.offset(-1, 0, -1), other.offset(1, 2, 1), Blocks.STONE);
            s.types("dwindle grow @");
            s.bigAndFree();
            s.isAt(s.level, Vec3.atBottomCenterOf(s.at), 0.01, "where they shrank");
            s.smallAt(s.level, Vec3.atBottomCenterOf(hole));
            Scene.fill(s.level, s.at.offset(-1, 0, -1), s.at.offset(1, 2, 1), Blocks.STONE);
            s.check(DwindleApi.grow(p) == SizeChange.HOME, "they are told that they grew where they would wake");
            s.bigAndFree();
            s.isAt(s.level, Vec3.atBottomCenterOf(bed), 0.2, "where they would wake");
            // shrinks at the bed itself, which is built over too
            s.smallAt(s.level, Vec3.atBottomCenterOf(hole));
            Scene.fill(s.level, bed.offset(-1, 0, -1), bed.offset(1, 2, 1), Blocks.STONE);
            s.types("dwindle grow @");
            s.bigAndFree();
            s.check(p.isAlive() && p.position().distanceTo(Vec3.atBottomCenterOf(hole)) > 5, "at the world's spawn, or the first room above it");
            s.ok();
        });
    }

    private static void growFar(final Scene s) {
        final BlockPos far = s.at.offset(640, 0, 0);
        final BlockPos hole = s.at.offset(0, 0, 20);
        s.floor(s.level, far);
        intoHole(s, far, hole, () -> gone(s, far, () -> {
            s.types("dwindle grow @");
            s.bigAndFree();
            s.isAt(s.level, Vec3.atBottomCenterOf(far), 0.4, "at the newest place, far away");
            s.stands(s.level, Vec3.atBottomCenterOf(s.at));
            Scene.keep(s.level, far, true);
            intoHole(s, far, hole, () -> {
                Scene.fill(s.level, far.offset(-6, 0, -6), far.offset(6, 6, 6), Blocks.STONE);
                gone(s, far, () -> {
                    s.types("dwindle grow @");
                    s.bigAndFree();
                    s.isAt(s.level, Vec3.atBottomCenterOf(s.at), 0.01, "where they shrank, since the far place is rock by now");
                    s.ok();
                });
            });
        }));
    }

    /** Goes on once the land there is no longer in memory. */
    private static void gone(final Scene s, final BlockPos there, final Runnable then) {
        Scene.keep(s.level, there, false);
        s.until(1200, () -> !s.level.hasChunkAt(there), "the far land to be put away", then);
    }

    private static void growRiding(final Scene s) {
        final ServerPlayer p = s.who.player();
        // a ledge over the boat, one block up
        Scene.fill(s.level, s.at.offset(-1, 1, -1), s.at.offset(1, 1, 1), Blocks.STONE);
        final Boat boat = EntityType.BOAT.create(s.level);
        boat.setPos(Vec3.atBottomCenterOf(s.at));
        s.level.addFreshEntity(boat);
        s.stands(s.level, Vec3.atBottomCenterOf(s.at.offset(4, 0, 0)));
        s.check(p.startRiding(boat, true) && s.types("dwindle @") == 0, "nobody shrinks in a boat");
        p.stopRiding();
        s.smallAt(s.level, Vec3.atBottomCenterOf(s.at.offset(4, 0, 0)));
        s.check(p.startRiding(boat, true), "a small one rides");
        s.later(3, () -> {
            s.check(p.isPassenger(), "and still rides");
            s.check(s.types("dwindle grow @") == 1, "they grow");
            s.bigAndFree();
            boat.discard();
            p.setGameMode(GameType.SPECTATOR);
            s.check(s.types("dwindle @") == 0, "a spectator has nothing to shrink");
            s.ok();
        });
    }

    private static void grownByOthers(final Scene s) {
        final ServerPlayer p = s.who.player();
        final BlockPos hole = s.at.offset(0, 0, 20);
        s.hole(s.level, hole);
        s.smallAt(s.level, Vec3.atBottomCenterOf(hole));
        s.later(3, () -> {
            foreign(p, 1 / TINY - 1);
            s.later(1, () -> {
                s.near(p.getBbWidth(), 0.6, 1e-5, "the width");
                s.check(p.level().noCollision(p, p.getBoundingBox().deflate(1e-6)), "they stand in a block");
                s.isAt(s.level, Vec3.atBottomCenterOf(s.at), 0.01, "where they shrank");
                foreign(p, 0);
                s.types("dwindle grow @");
                // one whom only somebody else made small and big: none of our business
                foreign(p, TINY - 1);
                s.stands(s.level, Vec3.atBottomCenterOf(hole));
                s.later(3, () -> {
                    s.near(p.getScale(), TINY, 1e-6, "the size by others");
                    is(s, p, Attributes.MOVEMENT_SPEED, 0.1 * 0.125);
                    foreign(p, 0);
                    s.later(3, () -> {
                        s.isAt(s.level, Vec3.atBottomCenterOf(hole), 1e-6, "left where they are");
                        s.ok();
                    });
                });
            });
        });
    }

    private static void foreign(final ServerPlayer p, final double amount) {
        p.getAttribute(Attributes.SCALE).removeModifier(FOREIGN);
        if (amount != 0) p.getAttribute(Attributes.SCALE).addTransientModifier(new AttributeModifier(FOREIGN, amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    // ---- what is kept -------------------------------------------------------------------------------------------------

    private static void kept(final Scene s) {
        final BlockPos hole = s.at.offset(0, 0, 20);
        intoHole(s, s.at.offset(4, 0, 3), hole, () -> {
            final ServerPlayer before = s.who.player();
            final Small was = Small.OF.get(before);
            s.check(was.size() == TINY && was.newest().isPresent() && was.shrank().isPresent(), "there is something to keep");
            final Vec3 at = before.position();
            s.who.leave();
            final String saved = saved(s, before).getList("attributes", 10).toString();
            s.check(saved.contains("movement_speed") && !saved.contains("dwindle"), "none of our numbers is saved, or everybody stays slow without the mod: " + saved);
            s.who = StandIn.join(s.server, before.getScoreboardName());
            final ServerPlayer now = s.who.player();
            s.check(now != before, "a new body");
            s.check(Small.OF.get(now).equals(was), "the same size and places: " + Small.OF.get(now));
            // at once, and not only after the first tick
            small(s, now, TINY);
            s.isAt(s.level, at, 1e-6, "where they left");
            s.later(5, () -> {
                small(s, now, TINY);
                s.isAt(s.level, at, 1e-6, "where they left");
                // while they are away again, rock fills their hole
                s.who.leave();
                Scene.fill(s.level, hole, hole, Blocks.STONE);
                s.who = StandIn.join(s.server, before.getScoreboardName());
                small(s, s.who.player(), TINY);
                s.isAt(s.level, Vec3.atBottomCenterOf(s.at.offset(4, 0, 3)), 0.4, "at the newest place with room, out of the rock");
                s.types("dwindle grow @");
                s.bigAndFree();
                s.who.leave();
                s.check(!saved(s, now).toString().contains("newest"), "of one who is big no place is saved");
                s.ok();
            });
        });
    }

    private static CompoundTag saved(final Scene s, final ServerPlayer p) {
        try {
            return NbtIo.readCompressed(s.server.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(p.getStringUUID() + ".dat"), NbtAccounter.unlimitedHeap());
        } catch (final IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void death(final Scene s) {
        final Vec3 at = Vec3.atBottomCenterOf(s.at);
        final BlockPos bed = s.at.offset(4, 0, 4);
        s.who.player().setRespawnPosition(Level.OVERWORLD, bed, 0, true, false);
        // the game wakes people under a flower pot; only a small one fits there
        Scene.fill(s.level, bed.above(), bed.above(), Blocks.FLOWER_POT);
        s.smallAt(s.level, at);
        s.later(2, () -> {
            s.who.player().kill();
            s.check(s.types("dwindle grow @") == 0, "a dead one doesn't grow");
            s.who.wakes(false);
            s.bigAndFree();
            s.isAt(s.level, Vec3.atBottomCenterOf(bed.above(2)), 0.01, "in the first room above where the game woke them");
            s.check(Small.OF.get(s.who.player()).equals(Small.BIG), "nothing is kept");
            s.check(s.types("dwindle try stay_tiny_after_death true") == 1, "small after death, if the file says so");
            s.smallAt(s.level, at);
            s.later(2, () -> {
                s.who.player().kill();
                s.who.wakes(false);
                s.types("dwindle try stay_tiny_after_death back");
                small(s, s.who.player(), TINY);
                s.check(Small.OF.get(s.who.player()).shrank().isEmpty(), "growing is no way back to where they died");
                s.later(2, () -> {
                    s.types("dwindle grow @");
                    s.bigAndFree();
                    s.ok();
                });
            });
        });
    }

    private static void end(final Scene s) {
        s.who.player().setRespawnPosition(Level.OVERWORLD, s.at.offset(4, 0, 4), 0, true, false);
        s.smallAt(s.level, Vec3.atBottomCenterOf(s.at));
        s.later(2, () -> {
            final ServerPlayer before = s.who.player();
            final Small was = Small.OF.get(before);
            s.who.wakes(true);
            s.check(s.who.player() != before, "a new body");
            s.check(Small.OF.get(s.who.player()).equals(was), "the same size and places: " + Small.OF.get(s.who.player()));
            small(s, s.who.player(), TINY);
            s.later(2, () -> {
                small(s, s.who.player(), TINY);
                s.ok();
            });
        });
    }

    private static void nether(final Scene s) {
        final ServerLevel nether = s.server.getLevel(Level.NETHER);
        s.check(nether != null, "there is a Nether");
        final BlockPos hole = new BlockPos(s.at.getX(), 60, s.at.getZ());
        s.hole(nether, hole);
        s.smallAt(nether, Vec3.atBottomCenterOf(hole));
        final ServerPlayer p = s.who.player();
        s.check(p.level() == nether, "they are in the Nether");
        s.later(3, () -> {
            small(s, p, TINY);
            s.types("dwindle grow @");
            s.bigAndFree();
            s.isAt(s.level, Vec3.atBottomCenterOf(s.at), 0.01, "where they shrank, in another world");
            // and once more, while somebody else's rule lets nobody out of the Nether
            s.smallAt(nether, Vec3.atBottomCenterOf(hole));
            kept = p.getScoreboardName();
            s.check(s.types("dwindle grow @") == 1, "they grow all the same");
            kept = "";
            s.check(p.level() == nether, "in the Nether still");
            s.bigAndFree();
            s.check(p.position().distanceTo(Vec3.atBottomCenterOf(hole)) > 4, "above the stone");
            s.ok();
        });
    }
}
