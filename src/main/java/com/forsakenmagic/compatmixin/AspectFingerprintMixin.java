package com.forsakenmagic.compatmixin;

import com.forsakenmagic.compat.AspectBonus;
import com.leclowndu93150.thaumaturge.content.aspect.AspectIndexFingerprint;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Thaumaturge saves its aspect index and reuses it while items, base aspects and recipes stay the same; FM's aspect_bonus counts too. */
@Mixin(value = AspectIndexFingerprint.class, remap = false)
public abstract class AspectFingerprintMixin {
    @Inject(method = "compute", at = @At("RETURN"), cancellable = true, require = 0)
    private static void forsakenmagic$withBonus(MinecraftServer server, CallbackInfoReturnable<AspectIndexFingerprint> cir) {
        AspectIndexFingerprint base = cir.getReturnValue();
        if (base == null) {
            return;
        }
        String bonus = AspectBonus.fingerprint();
        Map<String, String> sections = new LinkedHashMap<>(base.sections());
        sections.put("forsakenmagic:aspect_bonus", bonus);
        cir.setReturnValue(new AspectIndexFingerprint(base.digest() + "+fm" + bonus, sections));
    }
}
