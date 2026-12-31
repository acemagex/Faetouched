package dev.acemagex.haftandhelm.form;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.stint.api.Traced;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Random;
import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** Pieces that go between players and forms, with a crash at every moment at which something is written. */
class FormsTest {

    private static final List<Item> PIECES = List.of(Items.DIAMOND, Items.EMERALD, Items.AMETHYST_SHARD);
    private static final List<String> PLACES = List.of("chest", "arm");
    private static final GlobalPos HERE = GlobalPos.of(Level.OVERWORLD, BlockPos.ZERO);
    private static final GlobalPos THERE = GlobalPos.of(Level.NETHER, new BlockPos(5, -3, 9));
    private static HolderLookup.Provider registries;

    @BeforeAll
    static void theGamesItems() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        registries = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
    }

    private static final class Crash extends RuntimeException { }

    /** The disk, and everything on it: what is not here is gone after a crash. */
    private static final class World implements Forms.Disk {
        final Map<GlobalPos, CompoundTag> files = new HashMap<>();
        final Map<UUID, Saved> saves = new HashMap<>();
        /** Writes until the crash; none comes while it is below 0. */
        int left = -1;
        boolean full;

        record Saved(List<Item> pack, long moves) { }

        private void moment() {
            if (left >= 0 && left-- == 0) throw new Crash();
        }

        @Override
        public Map<GlobalPos, Optional<CompoundTag>> all() {
            final Map<GlobalPos, Optional<CompoundTag>> out = new HashMap<>();
            files.forEach((at, file) -> out.put(at, Optional.of(file.copy())));
            return out;
        }

        @Override
        public void write(final GlobalPos form, final CompoundTag file) throws IOException {
            moment();
            if (full) throw new IOException("the disk is full");
            if (file == null) files.remove(form);
            else files.put(form, file.copy());
            moment();
        }

        @Override
        public OptionalLong moves(final UUID player) {
            return saves.containsKey(player) ? OptionalLong.of(saves.get(player).moves()) : OptionalLong.empty();
        }
    }

    private static final class Player implements Forms.Mover {
        final World world;
        final UUID id;
        final List<Item> pack;
        long moves;

        /** As their save has them. */
        Player(final World world, final UUID id) {
            this.world = world;
            this.id = id;
            this.pack = new ArrayList<>(world.saves.get(id).pack());
            this.moves = world.saves.get(id).moves();
        }

        @Override
        public UUID id() {
            return id;
        }

        @Override
        public long moves() {
            return moves;
        }

        @Override
        public void moves(final long count) {
            moves = count;
        }

        @Override
        public void save() {
            world.moment();
            world.saves.put(id, new World.Saved(List.copyOf(pack), moves));
            world.moment();
        }

        boolean lay(final Forms forms, final GlobalPos at, final String place, final Item piece) {
            return forms.lay(this, at, place, new ItemStack(piece), () -> pack.remove(piece));
        }

        boolean take(final Forms forms, final GlobalPos at, final String place, final boolean room) {
            return forms.take(this, at, place, s -> room && pack.add(s.getItem()));
        }
    }

    private static List<Item> all(final Forms forms, final List<Player> players) {
        final List<Item> out = new ArrayList<>();
        for (final Player p : players) out.addAll(p.pack);
        for (final GlobalPos at : List.of(HERE, THERE)) for (final String place : PLACES) if (!forms.at(at, place).isEmpty()) out.add(forms.at(at, place).getItem());
        out.sort(java.util.Comparator.comparing(i -> PIECES.indexOf(i)));
        return out;
    }

    /** Two players, two forms: some moves, then a crash within the next writes, then on from what the disk has. */
    @Test
    void howeverACrashComesEachPieceIsInOnePlace() {
        int crashes = 0;
        for (int seed = 0; seed < 300; seed++) {
            final Random random = new Random(seed);
            final World world = new World();
            final List<UUID> ids = List.of(new UUID(0, 1), new UUID(0, 2));
            world.saves.put(ids.get(0), new World.Saved(PIECES, 0));
            world.saves.put(ids.get(1), new World.Saved(List.of(), 0));
            for (int life = 0; life < 8; life++) {
                world.left = -1;
                final Forms forms = new Forms(world, registries);
                final List<Player> players = ids.stream().map(id -> new Player(world, id)).toList();
                assertEquals(PIECES, all(forms, players), "seed " + seed + ", as world " + life + " opens");
                world.left = random.nextInt(14);
                try {
                    for (int n = 0; n < 40; n++) {
                        final Player p = players.get(random.nextInt(2));
                        final GlobalPos at = random.nextBoolean() ? HERE : THERE;
                        final String place = PLACES.get(random.nextInt(2));
                        switch (random.nextInt(6)) {
                            case 0, 1, 2 -> { if (!p.pack.isEmpty()) p.lay(forms, at, place, p.pack.get(random.nextInt(p.pack.size()))); }
                            case 3, 4 -> p.take(forms, at, place, random.nextInt(4) > 0);
                            default -> { if (random.nextBoolean()) forms.save(); else p.save(); }
                        }
                        assertEquals(PIECES, all(forms, players), "seed " + seed + ", in world " + life);
                    }
                } catch (final Crash now) {
                    crashes++;
                }
            }
        }
        assertTrue(crashes > 1500, "so many crashes came: " + crashes);
    }

    private static World with(final UUID id, final Item... pack) {
        final World world = new World();
        world.saves.put(id, new World.Saved(List.of(pack), 0));
        return world;
    }

    @Test
    void whereNothingCanBeWrittenNothingMoves() {
        final World world = with(new UUID(0, 1), Items.DIAMOND, Items.EMERALD);
        final Player p = new Player(world, new UUID(0, 1));
        final Forms forms = new Forms(world, registries);
        assertTrue(p.lay(forms, HERE, "chest", Items.DIAMOND));
        world.full = true;
        assertFalse(p.lay(forms, HERE, "arm", Items.EMERALD));
        assertFalse(p.take(forms, HERE, "chest", true));
        assertEquals(List.of(Items.EMERALD), p.pack);
        assertEquals(Items.DIAMOND, forms.at(HERE, "chest").getItem());
        assertTrue(forms.at(HERE, "arm").isEmpty());
    }

    @Test
    void aPlayerWithNoSaveLeavesThePieceOnTheForm() {
        final UUID id = new UUID(0, 1);
        final World world = with(id, Items.DIAMOND);
        final Player p = new Player(world, id);
        p.lay(new Forms(world, registries), HERE, "chest", Items.DIAMOND);
        world.saves.remove(id);
        assertEquals(Items.DIAMOND, new Forms(world, registries).at(HERE, "chest").getItem());
    }

    /** A piece of a mod that is away, a newer version's file, a broken one. */
    @Test
    void whatCannotBeReadStaysAsItIs() throws IOException {
        final UUID id = new UUID(0, 1);
        final World world = with(id, Items.DIAMOND, Items.EMERALD);
        final Player p = new Player(world, id);
        p.lay(new Forms(world, registries), HERE, "chest", Items.DIAMOND);
        final CompoundTag gone = world.files.get(HERE).getList("lying", 10).getCompound(0).getCompound("piece");
        gone.putString("id", "gone_mod:plate");
        final Forms forms = new Forms(world, registries);
        assertTrue(forms.at(HERE, "chest").isEmpty());
        assertFalse(p.lay(forms, HERE, "chest", Items.EMERALD), "its place is taken");
        assertFalse(p.take(forms, HERE, "chest", true));
        assertTrue(p.lay(forms, HERE, "arm", Items.EMERALD), "the other places are not");
        assertTrue(world.files.get(HERE).toString().contains("gone_mod:plate"), "and it is written again with them");

        world.files.get(HERE).putInt("format", 99);
        final CompoundTag newer = world.files.get(HERE).copy();
        final Forms older = new Forms(world, registries);
        p.pack.add(Items.AMETHYST_SHARD);
        assertFalse(p.lay(older, HERE, "leg", Items.AMETHYST_SHARD));
        older.save();
        assertEquals(newer, world.files.get(HERE), "an older version never writes over it");
    }

    @Test
    void anEmptyFormHasNoFile() {
        final World world = with(new UUID(0, 1), Items.DIAMOND);
        final Player p = new Player(world, new UUID(0, 1));
        final Forms forms = new Forms(world, registries);
        p.lay(forms, HERE, "chest", Items.DIAMOND);
        assertTrue(forms.work(HERE, "chest", s -> s.copyWithCount(2)));
        forms.save();
        assertEquals(2, new Forms(world, registries).at(HERE, "chest").getCount(), "work done on it is saved with the world");
        assertFalse(forms.work(HERE, "arm", s -> s));
        p.take(forms, HERE, "chest", true);
        forms.save();
        assertTrue(world.files.isEmpty());
    }

    @Test
    void aSeamNotBegunIsNotKept() {
        final Traced half = new Traced(List.of(new Traced.Stretch(0, 0, 0.4)), 7, 7);
        final HalfSeams one = HalfSeams.NONE.with("hem", half);
        assertEquals(half, one.seam("hem"));
        assertEquals(Traced.NONE, one.seam("side"));
        assertEquals(HalfSeams.NONE, one.with("hem", Traced.NONE));
    }
}
