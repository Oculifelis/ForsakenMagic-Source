package com.forsakenmagic.item;

import com.forsakenmagic.FMEffects;
import com.forsakenmagic.compat.NeoVitaeCompat;
import com.forsakenmagic.data.FMTuning;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * FM ItemBloodRapier, Rapier of the Strix: a light, quick blade. Its victims barely rise from a hit and recover from it
 * faster, so blows land in quick succession. Against a player it drains {@code max(blood_rapier.drain_floor, a quarter)}
 * of their Neo Vitae soul network and seals it with Blood Seal. It mends itself like void metal; warp 2 while carried.
 */
public class BloodRapierItem extends SwordItem {
    public BloodRapierItem(Properties properties) {
        super(FMMaterials.BLOODSUCKER, properties);
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity victim, LivingEntity attacker) {
        super.hurtEnemy(stack, victim, attacker);
        Vec3 v = victim.getDeltaMovement();
        victim.setDeltaMovement(v.x, v.y * 0.8, v.z);
        if (victim.invulnerableTime > 18) {
            victim.invulnerableTime -= 5;
        }
        if (victim instanceof Player player && !player.level().isClientSide()) {
            NeoVitaeCompat.drain(player, (int) FMTuning.get("blood_rapier.drain_floor"));
            player.addEffect(new MobEffectInstance(FMEffects.BLOOD_SEAL, (int) FMTuning.get("blood_rapier.seal_ticks")));
        }
        return true;
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity owner, int slot, boolean selected) {
        if (level.isClientSide()) {
            return;
        }
        if (stack.isDamaged() && owner instanceof LivingEntity && owner.tickCount % 20 == 0) {
            stack.setDamageValue(stack.getDamageValue() - 1);
        }
    }
}
