package dev.acemagex.qualia.placed;

import com.mojang.serialization.MapCodec;
import dev.acemagex.qualia.Qualia;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;

/**
 * {@code qualia:placed} (0.12.0), the loot modifier that gives a placed block's values back to what it drops. Loot, and
 * not NeoForge's event for a block's drops: an explosion and Create's drills roll the loot themselves and post no event.
 * Listed in the jar's {@code data/neoforge/loot_modifiers/global_loot_modifiers.json}.
 */
public final class PlacedLoot implements IGlobalLootModifier {

    public static final PlacedLoot INSTANCE = new PlacedLoot();
    public static final MapCodec<PlacedLoot> CODEC = MapCodec.unit(INSTANCE);

    private PlacedLoot() {
    }

    @Override
    public ObjectArrayList<ItemStack> apply(final ObjectArrayList<ItemStack> loot, final LootContext context) {
        return Qualia.placed().onLoot(loot, context);
    }

    @Override
    public MapCodec<PlacedLoot> codec() {
        return CODEC;
    }
}
