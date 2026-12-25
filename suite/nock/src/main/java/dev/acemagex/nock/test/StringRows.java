package dev.acemagex.nock.test;

import dev.acemagex.nock.Nock;
import dev.acemagex.nock.item.LongbowItem;
import dev.acemagex.nock.item.NockItems;
import dev.acemagex.nock.rules.Figures;
import dev.acemagex.nock.rules.Shot;
import dev.acemagex.nock.stick.Word;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.LevelBasedValue;
import net.minecraft.world.item.enchantment.effects.MultiplyValue;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.util.FakePlayer;

/** The rows of a longbow's string: it gives way when it is worn out, and the bow takes another. Test only. */
final class StringRows {

    private static final Shot SHOT = new Shot(0.9, 0.95);
    private static final int BOWS = 200;

    private StringRows() {
    }

    static void addTo(final Map<String, Consumer<Scene>> rows) {
        rows.put("string-gives", StringRows::gives);
        rows.put("strings-again", StringRows::again);
        rows.put("string-anvil", StringRows::anvil);
    }

    /** A longbow with a name and an enchantment whose string bears one more shot. */
    private static ItemStack worn(final Scene s, final ResourceKey<Enchantment> enchantment) {
        final ItemStack bow = NockItems.longbow(SHOT);
        bow.set(DataComponents.CUSTOM_NAME, Component.literal("Old Yew"));
        bow.enchant(s.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(enchantment), 3);
        bow.setDamageValue(bow.getMaxDamage() - 1);
        return bow;
    }

    /** It shoots its last arrow and is still the bow it was, without a string: nobody draws it, and nothing wears it. */
    private static void gives(final Scene s) {
        final FakePlayer p = s.bowyer("nock-string-gives");
        final ItemStack bow = worn(s, Enchantments.POWER);
        final ItemStack fresh = bow.copy();
        fresh.setDamageValue(0);
        p.setItemInHand(InteractionHand.MAIN_HAND, bow);
        p.getInventory().setItem(9, new ItemStack(Items.ARROW, 8));
        p.setGameMode(GameType.CREATIVE);
        shoots(s, p, bow);
        s.check(!LongbowItem.unstrung(bow), "in creative mode no string wears out: " + bow.getComponentsPatch());
        p.setGameMode(GameType.SURVIVAL);
        s.check(draws(s, p) && skeletonDraws(s, bow), "with its string it is drawn");
        shoots(s, p, bow);
        s.check(p.getMainHandItem() == bow && bow.getCount() == 1 && LongbowItem.unstrung(bow) && bow.getDamageValue() == 0, "the bow is in the hand, without its string and its wear: " + p.getMainHandItem() + " " + bow.getComponentsPatch());
        s.check(ItemStack.matches(LongbowItem.restrung(bow), fresh), "its shot, name and enchantment stay: " + bow.getComponentsPatch());
        s.check(ItemStack.matches(ItemStack.parseOptional(s.level.registryAccess(), (CompoundTag) bow.save(s.level.registryAccess())), bow), "and a save keeps it so");
        s.check(!draws(s, p), "a player cannot draw it");
        s.check(!skeletonDraws(s, bow), "nor can a skeleton");
        bow.getItem().releaseUsing(bow, s.level, p, bow.getUseDuration(p) - SHOT.drawTicks());
        s.check(flying(s, p).isEmpty(), "nor does it shoot for whoever lets go of it all the same");
        final ItemStack before = bow.copy();
        bow.hurtAndBreak(5, p, EquipmentSlot.MAINHAND);
        s.check(ItemStack.matches(bow, before), "there is no string to wear out: " + bow.getComponentsPatch());
        // one that adds wear: the game would ask it after the item, and take the bow
        final ItemStack frail = NockItems.longbow(SHOT);
        frail.enchant(Holder.direct(Enchantment.enchantment(Enchantment.definition(HolderSet.direct(frail.getItemHolder()), 1, 1, Enchantment.constantCost(1), Enchantment.constantCost(1), 1, EquipmentSlotGroup.ANY))
                .withEffect(EnchantmentEffectComponents.ITEM_DAMAGE, new MultiplyValue(LevelBasedValue.constant(2))).build(Nock.id("frail"))), 1);
        frail.setDamageValue(frail.getMaxDamage() - 2);
        frail.hurtAndBreak(1, p, EquipmentSlot.MAINHAND);
        s.check(frail.getCount() == 1 && LongbowItem.unstrung(frail), "an enchantment that doubles the wear takes the string and leaves the bow: " + frail);
        // three times in four Unbreaking III spares a bow, the last time as any other
        int gave = 0;
        for (int i = 0; i < BOWS; i++) {
            final ItemStack tough = worn(s, Enchantments.UNBREAKING);
            tough.hurtAndBreak(1, p, EquipmentSlot.MAINHAND);
            if (LongbowItem.unstrung(tough)) gave++;
        }
        s.check(gave > BOWS / 10 && gave < BOWS * 45 / 100, "Unbreaking spares the last of a string too: " + gave + " of " + BOWS + " gave way");
        s.ok(gave + " of " + BOWS + " gave way under Unbreaking");
    }

    /** One arrow after a full draw, taken away as it leaves. */
    private static void shoots(final Scene s, final FakePlayer p, final ItemStack bow) {
        bow.getItem().releaseUsing(bow, s.level, p, bow.getUseDuration(p) - SHOT.drawTicks());
        final List<AbstractArrow> flying = flying(s, p);
        s.check(flying.size() == 1, "one arrow flies, not " + flying.size());
        flying.getFirst().discard();
    }

    private static List<AbstractArrow> flying(final Scene s, final FakePlayer p) {
        return s.level.getEntitiesOfClass(AbstractArrow.class, p.getBoundingBox().inflate(3));
    }

    /** Whether the use key draws what is in this player's main hand. */
    private static boolean draws(final Scene s, final FakePlayer p) {
        final InteractionResult what = p.gameMode.useItem(p, s.level, p.getMainHandItem(), InteractionHand.MAIN_HAND);
        final boolean draws = p.isUsingItem();
        p.stopUsingItem();
        s.check(draws == what.consumesAction(), "the other hand gets its turn only when this one does nothing: " + what);
        return draws;
    }

    private static boolean skeletonDraws(final Scene s, final ItemStack bow) {
        final Skeleton archer = EntityType.SKELETON.create(s.level);
        archer.setItemInHand(InteractionHand.MAIN_HAND, bow.copy());
        archer.startUsingItem(InteractionHand.MAIN_HAND);
        final boolean draws = archer.isUsingItem();
        archer.discard();
        return draws;
    }

    /** It lies on the stick, takes neither a hand nor a knife, comes off as it was, and with a string is the bow it was, however far it was bent for it. */
    private static void again(final Scene s) {
        final FakePlayer p = s.bowyer("nock-strings-again");
        final ItemStack knife = p.getMainHandItem();
        final ItemStack strung = worn(s, Enchantments.POWER);
        p.setItemInHand(InteractionHand.MAIN_HAND, strung);
        s.use(p, s.at.above());
        s.check(p.getMainHandItem() == strung && s.stick().held().isEmpty(), "one that has its string stays in the hand: " + s.stick().held());
        final ItemStack bow = LongbowItem.withoutString(strung);
        p.setItemInHand(InteractionHand.MAIN_HAND, bow.copy());
        s.use(p, s.at.above());
        lies(s, bow, "laid on");
        s.check(p.getMainHandItem().isEmpty(), "it left the hand: " + p.getMainHandItem());
        s.press(p);
        lies(s, bow, "drawn");
        s.letGo(p);
        s.until(5, () -> s.stick().word().filter(w -> w == Word.WANTS_STRING).isPresent(), "the word that it wants only a string", () -> {
            p.setItemInHand(InteractionHand.MAIN_HAND, knife);
            s.scrape(p, 2);
            lies(s, bow, "scraped");
            s.check(knife.getDamageValue() == 0, "no wood came off, and the knife is not worn: " + knife.getDamageValue());
            // a press soon after another is the same one held down
            s.later(8, () -> {
                p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                p.setShiftKeyDown(true);
                s.use(p, s.at);
                p.setShiftKeyDown(false);
                s.check(ItemStack.matches(p.getMainHandItem(), bow) && s.stick().held().isEmpty(), "it comes off as it was: " + p.getMainHandItem().getComponentsPatch());
                s.stick().lay(p.getMainHandItem());
                p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(NockItems.BOWSTRING.get(), 2));
                s.press(p);
                s.later(Figures.PLACEHOLDER.meetTicks() * 3, () -> {
                    s.letGo(p);
                    final ItemStack made = p.getInventory().items.stream().filter(i -> i.is(NockItems.LONGBOW)).findFirst().orElse(ItemStack.EMPTY);
                    s.check(ItemStack.matches(made, LongbowItem.restrung(bow)) && !LongbowItem.unstrung(made), "it is the bow it was: " + made.getComponentsPatch() + ", not " + bow.getComponentsPatch());
                    s.check(p.getMainHandItem().is(NockItems.BOWSTRING) && p.getMainHandItem().getCount() == 1 && s.stick().held().isEmpty(), "one string is used up: " + p.getMainHandItem());
                    p.setItemInHand(InteractionHand.MAIN_HAND, made);
                    p.getInventory().setItem(9, new ItemStack(Items.ARROW));
                    s.check(draws(s, p), "it is drawn again");
                    s.until(5, () -> s.stick().word().filter(w -> w == Word.RESTRUNG).isPresent(), "the word that it has a string again", () -> {
                        s.stick().lay(bow);
                        s.level.destroyBlock(s.at, false);
                        final List<ItemStack> fell = s.level.getEntitiesOfClass(ItemEntity.class, new AABB(s.at).inflate(3)).stream().map(ItemEntity::getItem).filter(i -> i.is(NockItems.LONGBOW)).toList();
                        s.check(fell.size() == 1 && ItemStack.matches(fell.getFirst(), bow), "it falls once and as it was when its stick is broken: " + fell);
                        s.ok("");
                    });
                });
            });
        });
    }

    /** An anvil still joins two longbows and still puts a book on one without a string, but takes no string from one that has none, and gives it none. */
    private static void anvil(final Scene s) {
        final FakePlayer p = s.bowyer("nock-string-anvil");
        final ItemStack worn = worn(s, Enchantments.POWER);
        final ItemStack bare = LongbowItem.withoutString(worn(s, Enchantments.UNBREAKING));
        p.experienceLevel = 30;
        final ItemStack joined = forged(s, p, worn, worn(s, Enchantments.UNBREAKING));
        s.check(joined.is(NockItems.LONGBOW) && joined.getDamageValue() < worn.getDamageValue(), "two with their strings are joined: " + joined);
        s.check(forged(s, p, worn, bare).isEmpty(), "a bow without a string gives no new one");
        s.check(forged(s, p, bare, worn).isEmpty(), "and takes none, or the other would be lost for nothing");
        final Holder<Enchantment> flame = s.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.FLAME);
        final ItemStack read = forged(s, p, bare, EnchantedBookItem.createForEnchantment(new EnchantmentInstance(flame, 1)));
        s.check(LongbowItem.unstrung(read) && read.getEnchantmentLevel(flame) == 1, "a book is put on it as on any bow: " + read.getComponentsPatch());
        s.ok("");
    }

    /** What an anvil offers for these two. */
    private static ItemStack forged(final Scene s, final FakePlayer p, final ItemStack left, final ItemStack right) {
        final AnvilMenu anvil = new AnvilMenu(1, p.getInventory(), ContainerLevelAccess.create(s.level, s.at));
        anvil.getSlot(AnvilMenu.INPUT_SLOT).set(left.copy());
        anvil.getSlot(AnvilMenu.ADDITIONAL_SLOT).set(right.copy());
        return anvil.getSlot(AnvilMenu.RESULT_SLOT).getItem();
    }

    private static void lies(final Scene s, final ItemStack bow, final String when) {
        s.check(!s.stick().busy() && ItemStack.matches(s.stick().held(), bow), when + ", it lies there as it was: " + s.stick().held().getComponentsPatch());
    }
}
