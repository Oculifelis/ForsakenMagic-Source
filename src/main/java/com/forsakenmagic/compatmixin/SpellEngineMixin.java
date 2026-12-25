package com.forsakenmagic.compatmixin;

import com.forsakenmagic.spell.EchoOfEnvyEffect;
import com.forsakenmagic.spell.HeldPrice;
import com.leclowndu93150.thaumaturge.api.spell.Spell;
import com.leclowndu93150.thaumaturge.api.spell.cast.SpellState;
import com.leclowndu93150.thaumaturge.api.spell.cast.SpellTarget;
import com.leclowndu93150.thaumaturge.content.spell.engine.SpellEngine;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import java.util.List;
import java.util.UUID;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = SpellEngine.class, remap = false)
public abstract class SpellEngineMixin {
    // 1.1.1 creates the cast ID in an overload with a trailing InteractionHand. Match the sole UUID allocation.
    @ModifyExpressionValue(method = "execute*", at = @At(value = "INVOKE", target = "Ljava/util/UUID;randomUUID()Ljava/util/UUID;"))
    private static UUID forsakenmagic$rememberOrigin(UUID castId, LivingEntity caster, ItemStack focus,
            Spell spell, List<SpellTarget> targets, float power) {
        EchoOfEnvyEffect.rememberCast(caster, spell, power, castId);
        return castId;
    }

    // The state every part of the spell starts from.
    @ModifyExpressionValue(method = "execute*", at = @At(value = "INVOKE", target =
            "Lcom/leclowndu93150/thaumaturge/api/spell/cast/SpellState;with("
            + "Lcom/leclowndu93150/thaumaturge/api/spell/cast/SpellStat;F)"
            + "Lcom/leclowndu93150/thaumaturge/api/spell/cast/SpellState;"))
    private static SpellState forsakenmagic$markShare(SpellState state) {
        return HeldPrice.mark(state);
    }
}
