package dev.acemagex.lode.rod;

import dev.acemagex.lode.Lode;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * {@code lode:dowsing_rod} (B-173): held in both hands as a map is, its two rods turn toward the nearest vein of the ore
 * it is attuned to and cross over one. What it is attuned to is its {@code lode:attunement} component, naming a
 * {@code lode:rod} file; it does nothing on use. The server's side is {@link DowsingServer}; the drawing is the client's.
 */
public final class DowsingRodItem extends Item {

    public static final String ATTUNED = "lode.rod.attuned";
    public static final String UNATTUNED = "lode.rod.unattuned";

    public DowsingRodItem(final Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(final ItemStack stack, final TooltipContext context, final List<Component> lines, final TooltipFlag flag) {
        final ResourceLocation rod = stack.get(Lode.ATTUNEMENT.get());
        lines.add(rod == null
                ? Component.translatable(UNATTUNED).withStyle(ChatFormatting.GRAY)
                : Component.translatable(ATTUNED, rod.toString()).withStyle(ChatFormatting.GRAY));
    }
}
