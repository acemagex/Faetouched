package dev.acemagex.lode.data;

import com.mojang.serialization.Codec;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryCodecs;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;

/**
 * One entry of the {@code lode:rod} datapack registry (B-173): a {@link RodFile} whose vein files are read as a holder
 * set of {@code lode:vein} entries, so a rod file naming a vein file that does not exist is refused at load, naming the
 * file. Files live at {@code data/<namespace>/lode/rod/<path>.json}; a dowsing rod names one with its
 * {@code lode:attunement} component. Server side: the client never reads it.
 */
public record RodSpec(RodFile<HolderSet<VeinSpec>> file) {

    public static final ResourceKey<Registry<RodSpec>> REGISTRY =
            ResourceKey.createRegistryKey(ResourceLocation.fromNamespaceAndPath("lode", "rod"));

    public static final Codec<RodSpec> CODEC = RodFile.codec(RegistryCodecs.homogeneousList(VeinSpec.REGISTRY),
                    (HolderSet<VeinSpec> s) -> s.unwrapKey().isEmpty() && s.size() == 0)
            .xmap(RodSpec::new, RodSpec::file);
}
