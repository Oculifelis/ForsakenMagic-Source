package com.forsakenmagic.item;

import com.forsakenmagic.FMComponents;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/**
 * FM ItemSubCollar: a vis amulet (Curios necklace) that fills from its wearer's pain. Vis is kept in hundredths, as TC4
 * did, in the {@code forsakenmagic:collar_vis} component; see {@code FMCurioEvents} for how it fills and drains.
 */
public class SubCollarItem extends Item {
    public SubCollarItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> builder,
                                TooltipFlag flag) {
        Map<ResourceKey<IAspect>, Integer> vis = stack.getOrDefault(FMComponents.COLLAR_VIS.get(), Map.of());
        for (ResourceKey<IAspect> primal : TTAspects.PRIMALS) {
            int centi = vis.getOrDefault(primal, 0);
            if (centi > 0) {
                builder.accept(Component.translatable("aspect." + primal.identifier().getNamespace() + "." + primal.identifier().getPath())
                        .append(String.format(" x %.2f", centi / 100.0)).withStyle(ChatFormatting.GRAY));
            }
        }
    }
}
