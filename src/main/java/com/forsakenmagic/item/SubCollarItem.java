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
        String owner = stack.get(FMComponents.COLLAR_OWNER.get());
        if (owner != null) {
            builder.accept(Component.translatable("tooltip.forsakenmagic.collar.owner", owner).withStyle(ChatFormatting.GRAY));
        }
    }

    /** FM: used on another player, the collar goes around their neck with the user as owner (needs Curios). */
    @Override
    public net.minecraft.world.InteractionResult interactLivingEntity(ItemStack stack, net.minecraft.world.entity.player.Player player,
            net.minecraft.world.entity.LivingEntity target, net.minecraft.world.InteractionHand hand) {
        if (target instanceof net.minecraft.world.entity.player.Player sub && sub != player && com.forsakenmagic.compat.FMCompat.enabled("curios")) {
            return com.forsakenmagic.compat.CollarOther.put(stack, player, sub);
        }
        return super.interactLivingEntity(stack, player, target, hand);
    }
}
