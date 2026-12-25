package com.forsakenmagic.compatmixin;

import com.forsakenmagic.spell.BloodPriceModifier;
import com.forsakenmagic.spell.HeldPrice;
import com.leclowndu93150.thaumaturge.api.spell.Spell;
import com.leclowndu93150.thaumaturge.api.spell.event.SpellCastEvent;
import com.leclowndu93150.thaumaturge.content.spell.engine.SpellBindings;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalFloatRef;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = SpellBindings.class, remap = false)
public abstract class SpellBindingsMixin {
    @WrapOperation(method = "cast", at = @At(value = "INVOKE", target =
            "Lcom/leclowndu93150/thaumaturge/content/spell/engine/SpellEngine;firePre("
            + "Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;"
            + "Lcom/leclowndu93150/thaumaturge/api/spell/Spell;FF)"
            + "Lcom/leclowndu93150/thaumaturge/api/spell/event/SpellCastEvent$Pre;"))
    private SpellCastEvent.Pre forsakenmagic$reservePrice(LivingEntity caster, ItemStack focus, Spell spell,
            float power, float vis, Operation<SpellCastEvent.Pre> original, @Share("outerShare") LocalFloatRef outer) {
        SpellCastEvent.Pre event = original.call(caster, focus, spell, power, vis);
        outer.set(HeldPrice.beginInner());
        BloodPriceModifier.reserve(event, HeldPrice.share());
        return event;
    }

    // Zero means the cast ended before it began.
    @Inject(method = "cast", at = @At("RETURN"))
    private void forsakenmagic$endShare(CallbackInfo info, @Share("outerShare") LocalFloatRef outer) {
        if (outer.get() > 0) {
            HeldPrice.end(outer.get());
        }
    }
}
