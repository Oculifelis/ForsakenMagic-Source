package com.forsakenmagic;

import com.forsakenmagic.effect.BloodSealEffect;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffect;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** FM DarkPotions. */
public final class FMEffects {
    public static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, ForsakenMagic.MODID);

    public static final DeferredHolder<MobEffect, MobEffect> BLOOD_SEAL = EFFECTS.register("blood_seal", BloodSealEffect::new);

    private FMEffects() {
    }

    static void register(IEventBus bus) {
        EFFECTS.register(bus);
    }
}
