package com.forsakenmagic.item;

import com.forsakenmagic.FMComponents;
import com.forsakenmagic.data.FMTuning;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * FM ItemManaInkwell, Botanurgist's Inkwell: scribing tools that hold Botania mana instead of ink. Thaumaturge's research
 * table and notes read ink as {@code maxDamage - damage} and spend it through {@link ItemStack#setDamageValue}, so the
 * damage here is worked out from the stored mana: every {@code mana_inkwell.mana_per_ink} mana is one use, and a use of ink
 * takes that much mana. A mana pool fills it (compat/botania InkwellMana); nothing else adds ink.
 */
public class ManaInkwellItem extends Item {
    /** Uses of ink when full, the same as Thaumaturge's scribing tools. */
    public static final int USES = 100;

    public ManaInkwellItem(Properties properties) {
        super(properties);
    }

    public static int manaPerInk() {
        return Math.max(1, (int) FMTuning.get("mana_inkwell.mana_per_ink"));
    }

    public static int maxMana() {
        return USES * manaPerInk();
    }

    public static int mana(ItemStack stack) {
        return Mth.clamp(stack.getOrDefault(FMComponents.INKWELL_MANA.get(), 0), 0, maxMana());
    }

    public static void setMana(ItemStack stack, int mana) {
        stack.set(FMComponents.INKWELL_MANA.get(), Mth.clamp(mana, 0, maxMana()));
    }

    @Override
    public int getDamage(ItemStack stack) {
        return USES - mana(stack) / manaPerInk();
    }

    @Override
    public void setDamage(ItemStack stack, int damage) {
        int spent = damage - getDamage(stack);
        if (spent > 0) {
            setMana(stack, mana(stack) - spent * manaPerInk());
        }
        // Ink never comes back by repair or dye; only mana fills it.
    }

    @Override
    public boolean isValidRepairItem(ItemStack stack, ItemStack repair) {
        return false;
    }

    @Override
    public boolean isEnchantable(ItemStack stack) {
        return false;
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return 0x4FA8E0;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.forsakenmagic.mana_inkwell.mana", mana(stack), maxMana())
                .withStyle(ChatFormatting.AQUA));
    }
}
