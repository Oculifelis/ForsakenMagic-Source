package com.forsakenmagic.effect;

import com.forsakenmagic.compat.NeoVitaeCompat;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/** FM PotionBloodSeal (0xAC1919): while it lasts, the victim's Neo Vitae soul network can be spent but not refilled. */
public class BloodSealEffect extends MobEffect {
    public BloodSealEffect() {
        super(MobEffectCategory.HARMFUL, 0xAC1919);
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        return true;
    }

    @Override
    public boolean applyEffectTick(ServerLevel level, LivingEntity entity, int amplifier) {
        if (entity instanceof Player player) {
            NeoVitaeCompat.seal(player, level.getGameTime());
        }
        return true;
    }
}
