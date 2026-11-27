package com.forsakenmagic.validation;

import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.content.wands.WandVisHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;

final class WandCharge {
    static int read(ItemStack wand, ResourceKey<IAspect> aspect) {
        return WandVisHelper.storedIn(wand, aspect);
    }
}
