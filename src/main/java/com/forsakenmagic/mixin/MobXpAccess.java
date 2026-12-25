package com.forsakenmagic.mixin;

import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** A mob's own experience value, without what its gear adds (FM XPReflectionHelper). */
@Mixin(Mob.class)
public interface MobXpAccess {
    @Accessor("xpReward")
    int forsakenmagic$xpReward();
}
