package dev.acemagex.effluvia.compat.emi.client;

import dev.acemagex.effluvia.data.Definitions;
import dev.acemagex.effluvia.data.Reaction;
import dev.acemagex.effluvia.guide.ReactionPage;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.fluids.FluidType;

/** What EMI shows in a slot for what a data file names. */
final class Stacks {

    private Stacks() {
    }

    static EmiStack fluid(final String id, final int mb) {
        return EmiStack.of(BuiltInRegistries.FLUID.get(ResourceLocation.parse(id)), mb);
    }

    static EmiStack gas(final Definitions all, final String gas, final int mb) {
        return fluid(all.gases().get(all.gasIndex(gas)).fluid(), mb);
    }

    /** Everything a neighbour may be, one after another. A block with no item, as fire is, is left out. */
    static EmiIngredient partners(final ReactionPage page, final Definitions all) {
        final List<EmiStack> any = page.rule().with().stream().flatMap(p -> switch (p) {
            case final Reaction.OfGas g -> Stream.of(gas(all, g.gas(), page.otherMb()));
            case final Reaction.OfFluid f -> named(BuiltInRegistries.FLUID, f.ref()).filter(x -> x.isSource(x.defaultFluidState()))
                    .map(x -> EmiStack.of(x, FluidType.BUCKET_VOLUME));
            case final Reaction.OfBlock b -> named(BuiltInRegistries.BLOCK, b.ref()).flatMap(Stacks::block);
        }).toList();
        return any.isEmpty() ? EmiStack.EMPTY : EmiIngredient.of(any);
    }

    static EmiStack made(final ReactionPage page, final Definitions all) {
        return switch (page.made()) {
            case final Reaction.MakeGas g -> gas(all, g.gas(), page.madeMb());
            case final Reaction.PutFluid f -> fluid(f.fluid(), FluidType.BUCKET_VOLUME);
            case final Reaction.PutBlock b -> named(BuiltInRegistries.BLOCK, b.block()).flatMap(Stacks::block).findFirst().orElse(EmiStack.EMPTY);
            case null, default -> EmiStack.EMPTY;
        };
    }

    private static Stream<EmiStack> block(final Block block) {
        return block.asItem() == Items.AIR ? Stream.empty() : Stream.of(EmiStack.of(block));
    }

    /** What an id, or a tag with its {@code #}, names. */
    private static <T> Stream<T> named(final Registry<T> registry, final String ref) {
        if (!ref.startsWith("#")) {
            return Stream.of(registry.get(ResourceLocation.parse(ref)));
        }
        return registry.getTag(TagKey.create(registry.key(), ResourceLocation.parse(ref.substring(1)))).stream().flatMap(HolderSet.Named::stream).map(Holder::value);
    }
}
