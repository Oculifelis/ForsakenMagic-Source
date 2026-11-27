package com.forsakenmagic.wand;

import com.forsakenmagic.FMRegistry;
import com.forsakenmagic.data.FMTuning;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.wands.IWandRodOnUpdate;
import com.leclowndu93150.thaumaturge.content.wands.WandVisHelper;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Otherworld core (Occultism compat, new): drinks from the Otherworld only while the holder can see it. With Occultism's
 * Third Eye on (demon's dream essence, Otherworld goggles), every primal refills to half the wand's capacity; under
 * iesnium caps, to full. Without Occultism the effect never exists and the core never refills.
 */
public final class OtherworldCore implements IWandRodOnUpdate {
    private static final ResourceLocation THIRD_EYE = ResourceLocation.fromNamespaceAndPath("occultism", "third_eye");
    private static Holder<MobEffect> thirdEye;
    private static boolean looked;

    @Override
    public void onUpdate(ItemStack wand, Player player) {
        if (player.level().isClientSide() || player.tickCount % (int) FMTuning.get("otherworld_core.interval_ticks") != 0) {
            return;
        }
        Holder<MobEffect> eye = thirdEye();
        if (eye == null || !player.hasEffect(eye)) {
            return;
        }
        boolean iesnium = WandVisHelper.getParts(wand).cap() == FMRegistry.CAP_IESNIUM.get();
        int ceiling = (int) (WandVisHelper.getMaxVis(wand)
                * FMTuning.get(iesnium ? "otherworld_core.iesnium_fill" : "otherworld_core.fill"));
        for (ResourceKey<IAspect> primal : PartRules.rod(wand).aspects()) {
            if (WandVisHelper.getVis(wand, primal) < ceiling) {
                WandVisHelper.addVis(wand, primal, 1, true);
            }
        }
    }

    private static Holder<MobEffect> thirdEye() {
        if (!looked) {
            looked = true;
            thirdEye = BuiltInRegistries.MOB_EFFECT.getHolder(THIRD_EYE).orElse(null);
        }
        return thirdEye;
    }
}
