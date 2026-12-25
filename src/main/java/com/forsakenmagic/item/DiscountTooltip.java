package com.forsakenmagic.item;

import com.forsakenmagic.ForsakenMagic;
import com.fundamentum.compat.discount.AspectDiscounts;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * Tooltip line for FM gear that is cheaper to cast with while worn (sin rings, vice robes): reads the same
 * fundamentum:aspect_discount data (stack component first, then the item data map) that the wand cost hook uses, so a
 * pack that changes a discount changes the tooltip too.
 */
public final class DiscountTooltip {
    private DiscountTooltip() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(DiscountTooltip::tooltip);
    }

    private static void tooltip(ItemTooltipEvent event) {
        lines(event.getItemStack(), event.getToolTip());
    }

    /** The discount and robe perk lines for one stack; the tooltip event calls this, and so can server-side checks. */
    public static void lines(ItemStack stack, List<Component> tip) {
        if (stack.isEmpty() || !ForsakenMagic.MODID.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace())) {
            return;
        }
        AspectDiscounts.Discount d = stack.get(AspectDiscounts.STACK.get());
        if (d == null) {
            d = stack.getItemHolder().getData(AspectDiscounts.ITEM_MAP);
        }
        if (d == null) {
            RobePerks.tooltip(stack, tip);
            return;
        }
        for (Map.Entry<ResourceLocation, Float> e : d.aspects().entrySet()) {
            float pct = e.getValue();
            if (pct <= 0) {
                continue;
            }
            String num = pct == Math.floor(pct) ? Integer.toString((int) pct) : Float.toString(pct);
            Component aspect = Component.translatable("aspect." + e.getKey().getNamespace() + "." + e.getKey().getPath());
            tip.add(Component.translatable("tooltip.forsakenmagic.aspect_discount", aspect, num)
                    .withStyle(ChatFormatting.GRAY));
        }
        RobePerks.tooltip(stack, tip);
    }
}
