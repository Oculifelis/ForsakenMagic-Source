package com.forsakenmagic.item;

import com.leclowndu93150.thaumaturge.api.warp.WarpHelper;
import com.leclowndu93150.thaumaturge.api.warp.WarpType;
import com.leclowndu93150.thaumaturge.registry.TTMobEffects;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * FM ItemFruitTainted: 4 hunger, 0.8 saturation, and a price. Eating it gives one point of sticky warp, thirty seconds of
 * flux taint and hunger, and two times in five thirty seconds of thaumarhia with a whisper.
 */
public class TaintFruitItem extends Item {
    public TaintFruitItem(Properties properties) {
        super(properties);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (!level.isClientSide() && entity instanceof ServerPlayer player) {
            WarpHelper.addWarp(player, 1, WarpType.NORMAL);
            player.addEffect(new MobEffectInstance(TTMobEffects.FLUX_TAINT, 600));
            player.addEffect(new MobEffectInstance(MobEffects.HUNGER, 600));
            if (level.getRandom().nextFloat() < 0.4F) {
                player.sendSystemMessage(Component.translatable("message.forsakenmagic.taint_fruit").withStyle(ChatFormatting.DARK_PURPLE));
                player.addEffect(new MobEffectInstance(TTMobEffects.THAUMARHIA, 600, 0, true, true));
            }
        }
        return super.finishUsingItem(stack, level, entity);
    }
}
