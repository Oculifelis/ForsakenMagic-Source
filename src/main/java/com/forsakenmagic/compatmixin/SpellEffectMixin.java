package com.forsakenmagic.compatmixin;

import com.forsakenmagic.event.WandBonusEvents;
import com.forsakenmagic.spell.EchoOfEnvyEffect;
import com.leclowndu93150.thaumaturge.api.spell.behavior.AbstractEffectBehavior;
import com.leclowndu93150.thaumaturge.api.spell.cast.CastContext;
import com.leclowndu93150.thaumaturge.api.spell.cast.SpellTarget;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = AbstractEffectBehavior.class, remap = false)
public abstract class SpellEffectMixin {
    @WrapOperation(method = "execute", at = @At(value = "INVOKE", target =
            "Lcom/leclowndu93150/thaumaturge/api/spell/behavior/AbstractEffectBehavior;apply("
            + "Lcom/leclowndu93150/thaumaturge/api/spell/cast/CastContext;"
            + "Lcom/leclowndu93150/thaumaturge/api/spell/cast/SpellTarget;FI)V"))
    private void forsakenmagic$trackEffect(AbstractEffectBehavior behavior, CastContext context, SpellTarget target,
            float power, int index, Operation<Void> original) {
        EchoOfEnvyEffect.rememberHit(context, target);
        WandBonusEvents.applySpellEffect(context, target, () -> original.call(behavior, context, target, power, index));
    }
}
