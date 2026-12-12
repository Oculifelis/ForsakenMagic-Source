package com.forsakenmagic.compatmixin;

import com.forsakenmagic.spell.BloodPriceModifier;
import com.leclowndu93150.thaumaturge.api.spell.Spell;
import com.leclowndu93150.thaumaturge.api.spell.event.SpellCastEvent;
import com.leclowndu93150.thaumaturge.content.spell.engine.SpellBindings;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = SpellBindings.class, remap = false)
public abstract class SpellBindingsMixin {
    @WrapOperation(method = "cast", at = @At(value = "INVOKE", target =
            "Lcom/leclowndu93150/thaumaturge/content/spell/engine/SpellEngine;firePre("
            + "Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;"
            + "Lcom/leclowndu93150/thaumaturge/api/spell/Spell;FF)"
            + "Lcom/leclowndu93150/thaumaturge/api/spell/event/SpellCastEvent$Pre;"))
    private SpellCastEvent.Pre forsakenmagic$reservePrice(LivingEntity caster, ItemStack focus, Spell spell,
            float power, float vis, Operation<SpellCastEvent.Pre> original) {
        SpellCastEvent.Pre event = original.call(caster, focus, spell, power, vis);
        BloodPriceModifier.reserve(event);
        return event;
    }
}
