package com.forsakenmagic.compat;

import com.forsakenmagic.FMComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.type.inventory.IDynamicStackHandler;

/**
 * FM ItemSubCollar.itemInteractionForEntity: using the collar on another player puts it in their neck slot (here the
 * first empty Curios necklace slot) with the user's name as its owner. Only called while Curios is loaded.
 */
public final class CollarOther {
    private CollarOther() {}

    public static InteractionResult put(ItemStack stack, Player player, Player sub) {
        if (player.level().isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        IDynamicStackHandler neck = CuriosApi.getCuriosInventory(sub).flatMap(h -> h.getStacksHandler("necklace"))
                .map(h -> h.getStacks()).orElse(null);
        if (neck == null || neck.getSlots() == 0) {
            player.sendSystemMessage(Component.translatable("message.forsakenmagic.collar.no_slot", sub.getDisplayName()));
            return InteractionResult.FAIL;
        }
        int free = -1;
        for (int i = 0; i < neck.getSlots(); i++) {
            if (neck.getStackInSlot(i).isEmpty()) {
                free = i;
                break;
            }
        }
        if (free < 0) {
            player.sendSystemMessage(Component.translatable("message.forsakenmagic.collar.already_wearing", sub.getDisplayName()));
            return InteractionResult.FAIL;
        }
        ItemStack worn = stack.copyWithCount(1);
        worn.set(FMComponents.COLLAR_OWNER.get(), player.getName().getString());
        neck.setStackInSlot(free, worn);
        stack.shrink(1);
        sub.sendSystemMessage(Component.translatable("message.forsakenmagic.collar.places", player.getDisplayName()));
        player.sendSystemMessage(Component.translatable("message.forsakenmagic.collar.you_place", sub.getDisplayName()));
        return InteractionResult.SUCCESS;
    }
}
