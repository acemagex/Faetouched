package dev.acemagex.heddle.worn;

import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.Worn;
import dev.acemagex.heddle.api.WornChangeEvent;
import dev.acemagex.heddle.api.WornSlot;
import dev.acemagex.heddle.api.WornStack;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Properties;
import java.util.function.Predicate;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;
import org.slf4j.Logger;

/**
 * What a living entity wears (H-C5; suite/heddle/docs/zone-watches-and-input.md): its armour slots, then the Curios hook's slots when
 * Curios is present. The hook is named only in {@code META-INF/heddle/common-hooks.properties} and loaded by that name on
 * either side when {@code ModList} lists its mod ({@code tools/suite.js}, rule 4, checks the file). Armour changes come
 * from the game's {@code LivingEquipmentChangeEvent} and are posted again as {@code WornChangeEvent}. Internal.
 */
public final class WornService implements Worn {

    private static final Logger LOG = LogUtils.getLogger();
    static final String FILE = "META-INF/heddle/common-hooks.properties";

    private final Optional<WornSource> curios;

    private WornService(final Optional<WornSource> curios) {
        this.curios = curios;
    }

    /** Loads the Curios hook when {@code loaded} says Curios is present, from Heddle's own common hooks file. */
    public static WornService load(final Predicate<String> loaded) {
        return new WornService(one(ownFile(), "curios", loaded));
    }

    /** Heddle's own common hooks file: per optional mod, the class loaded by name when it is there. */
    public static Properties ownFile() {
        final Properties p = new Properties();
        try (InputStream in = WornService.class.getClassLoader().getResourceAsStream(FILE)) {
            if (in != null) p.load(in);
        } catch (final java.io.IOException | RuntimeException e) {
            LOG.error("Heddle: reading {} failed; no common hooks", FILE, e);
        }
        return p;
    }

    private static Optional<WornSource> one(final Properties p, final String mod, final Predicate<String> loaded) {
        final String name = p.getProperty(mod);
        if (name == null || !loaded.test(mod)) return Optional.empty();
        try {
            final Class<?> c = Class.forName(name, true, WornService.class.getClassLoader());
            if (!WornSource.class.isAssignableFrom(c)) {
                LOG.error("Heddle: common hook {} for {} is not a worn source; only armour is worn", name, mod);
                return Optional.empty();
            }
            final WornSource s = (WornSource) c.getDeclaredConstructor().newInstance();
            LOG.info("Heddle: {} hook loaded (what an entity wears)", mod);
            return Optional.of(s);
        } catch (final ReflectiveOperationException | LinkageError | RuntimeException e) {
            LOG.error("Heddle: loading the {} hook failed; only armour is worn", mod, e);
            return Optional.empty();
        }
    }

    /** Whether an equipment slot is worn: the armour slots (humanoid and animal), never the hands. */
    static boolean worn(final EquipmentSlot s) {
        return s.getType() == EquipmentSlot.Type.HUMANOID_ARMOR || s.getType() == EquipmentSlot.Type.ANIMAL_ARMOR;
    }

    @Override
    public List<WornStack> of(final LivingEntity entity) {
        Objects.requireNonNull(entity, "entity");
        final List<WornStack> out = new ArrayList<>();
        for (final EquipmentSlot s : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.BODY}) {
            final ItemStack stack = entity.getItemBySlot(s);
            if (!stack.isEmpty()) out.add(new WornStack(new WornSlot(WornSlot.ARMOR, s.getName(), 0), stack));
        }
        if (curios.isPresent()) {
            try {
                out.addAll(curios.get().stacks(entity));
            } catch (final RuntimeException | LinkageError e) {
                LOG.error("Heddle: the Curios hook failed to read what {} wears", entity, e);
            }
        }
        return List.copyOf(out);
    }

    @Override
    public boolean curios() {
        return curios.isPresent();
    }

    /** The game's armour change (server only), posted again as Heddle's; the hands are not worn. */
    public void onEquipmentChange(final LivingEquipmentChangeEvent e) {
        if (!worn(e.getSlot()) || e.getEntity().level().isClientSide()) return;
        NeoForge.EVENT_BUS.post(new WornChangeEvent(e.getEntity(), new WornSlot(WornSlot.ARMOR, e.getSlot().getName(), 0), e.getFrom(), e.getTo()));
    }
}
