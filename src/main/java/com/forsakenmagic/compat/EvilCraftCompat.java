package com.forsakenmagic.compat;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;

/**
 * EvilCraft (or any mod) blood as blood-core fuel: drains fluid tagged {@code c:blood} from a container the holder
 * carries (EvilCraft's Blood Extractor, Dark Tank, ...). No EvilCraft classes: only the fluid capability and the tag.
 */
public final class EvilCraftCompat {
    private static final TagKey<Fluid> BLOOD = TagKey.create(Registries.FLUID, ResourceLocation.fromNamespaceAndPath("c", "blood"));

    private EvilCraftCompat() {
    }

    /** Takes exactly {@code mb} of blood from one carried container; false (and takes nothing) if none holds enough. */
    public static boolean drain(Player player, int mb) {
        if (mb <= 0) {
            return true;
        }
        if (!FMCompat.on("evilcraft")) {
            return false;
        }
        var inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.isEmpty()) {
                continue;
            }
            IFluidHandlerItem handler = stack.getCapability(Capabilities.FluidHandler.ITEM);
            if (handler == null) {
                continue;
            }
            for (int i = 0; i < handler.getTanks(); i++) {
                FluidStack fluid = handler.getFluidInTank(i);
                if (fluid.isEmpty() || !fluid.is(BLOOD) || fluid.getAmount() < mb) {
                    continue;
                }
                FluidStack want = fluid.copyWithAmount(mb);
                if (handler.drain(want, IFluidHandler.FluidAction.SIMULATE).getAmount() == mb) {
                    handler.drain(want, IFluidHandler.FluidAction.EXECUTE);
                    inventory.setItem(slot, handler.getContainer());
                    return true;
                }
            }
        }
        return false;
    }
}
