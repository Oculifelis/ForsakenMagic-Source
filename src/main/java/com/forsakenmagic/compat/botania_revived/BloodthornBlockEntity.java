package com.forsakenmagic.compat.botania_revived;

import com.forsakenmagic.data.FMTuning;
import net.minecraft.core.BlockPos;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import velrondevs.botania.api.block_entity.FunctionalFlowerBlockEntity;
import velrondevs.botania.api.block_entity.RadiusDescriptor;

/** FM SubTileBloodthorn: weakens every mob in range that is not weak already, for mana per mob. A redstone signal stops it. */
public final class BloodthornBlockEntity extends FunctionalFlowerBlockEntity {
    private int ticks;

    public BloodthornBlockEntity(BlockPos pos, BlockState state) {
        super(BotaniaContent.BLOODTHORN_BE.get(), pos, state);
    }

    @Override
    public void tickFlower() {
        if (!com.forsakenmagic.compat.BotaniaCompat.loaded()) {
            return;
        }
        super.tickFlower();
        ticks++;
        if (level == null || level.isClientSide() || redstoneSignal > 0 || ticks % 5 != 0) {
            return;
        }
        int range = (int) FMTuning.get("bloodthorn.range");
        int cost = (int) FMTuning.get("bloodthorn.mana_per_mob");
        BlockPos pos = getEffectivePos();
        boolean spent = false;
        for (LivingEntity entity : level.getEntitiesOfClass(LivingEntity.class, new AABB(pos).inflate(range))) {
            if (getMana() < cost) {
                break;
            }
            if (entity instanceof Player || entity.hasEffect(MobEffects.WEAKNESS)) {
                continue;
            }
            entity.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, (int) FMTuning.get("bloodthorn.weakness_ticks"),
                    (int) FMTuning.get("bloodthorn.weakness_amplifier")));
            addMana(-cost);
            spent = true;
        }
        if (spent) {
            setChanged();
        }
    }

    @Override
    public int getMaxMana() {
        return (int) FMTuning.get("bloodthorn.max_mana");
    }

    @Override
    public int getColor() {
        return 0x7D0600;
    }

    @Override
    public RadiusDescriptor getRadius() {
        return RadiusDescriptor.Rectangle.square(getEffectivePos(), (int) FMTuning.get("bloodthorn.range"));
    }
}
