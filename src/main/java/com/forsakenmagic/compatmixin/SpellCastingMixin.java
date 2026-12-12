package com.forsakenmagic.compatmixin;

import com.forsakenmagic.spell.BloodPriceModifier;
import com.leclowndu93150.thaumaturge.api.spell.Spell;
import com.leclowndu93150.thaumaturge.api.spell.event.SpellCastEvent;
import com.leclowndu93150.thaumaturge.content.spell.casting.SpellCasting;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalFloatRef;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import com.leclowndu93150.thaumaturge.api.spell.SpellSummary;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = SpellCasting.class, remap = false)
public abstract class SpellCastingMixin {
    @WrapOperation(method = "cast", at = @At(value = "INVOKE", target =
            "Lcom/leclowndu93150/thaumaturge/content/spell/engine/SpellEngine;firePre("
            + "Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;"
            + "Lcom/leclowndu93150/thaumaturge/api/spell/Spell;FF)"
            + "Lcom/leclowndu93150/thaumaturge/api/spell/event/SpellCastEvent$Pre;"))
    private static SpellCastEvent.Pre forsakenmagic$reservePrice(LivingEntity caster, ItemStack focus, Spell spell,
            float power, float vis, Operation<SpellCastEvent.Pre> original, @Share("bloodPrice") LocalFloatRef paid) {
        SpellCastEvent.Pre event = original.call(caster, focus, spell, power, vis);
        paid.set(BloodPriceModifier.reserve(event));
        return event;
    }

    @Inject(method = "cast", at = @At("RETURN"))
    private static void forsakenmagic$refundFailedCast(Player player, ItemStack wand, ItemStack focus, Spell spell,
            SpellSummary summary, float power, float visFactor, CallbackInfoReturnable<Boolean> result,
            @Share("bloodPrice") LocalFloatRef paid) {
        if (!result.getReturnValue() && paid.get() > 0 && player.isAlive()) {
            player.setHealth(Math.min(player.getMaxHealth(), player.getHealth() + paid.get()));
        }
    }
}
