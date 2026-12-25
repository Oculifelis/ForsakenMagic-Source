package com.forsakenmagic.item;

import com.leclowndu93150.thaumaturge.api.aspect.Aspects;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import com.leclowndu93150.thaumaturge.api.research.pool.AspectPoolAccess;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import com.forsakenmagic.data.FMTuning;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.ItemStack;
import javax.annotation.Nullable;

/**
 * FM ItemCrystalwell: a hundred uses of scribing tools (in {@code #thaumaturge:scribing_tools}). Spent, it glows, and using
 * it dissolves the crystals: the player gains {@code crystalwell.aspect_min} to {@code aspect_max} of every primal aspect
 * for research and is left with empty scribing tools. {@code crystalwell.refill_ticks} above 0 brings back the
 * self-refilling well of 0.20 and older.
 */
public class CrystalwellItem extends Item {
    public CrystalwellItem(Properties properties) {
        super(properties);
    }

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity owner, int slot, boolean selected) {
        if (level.isClientSide()) {
            return;
        }
        if (FMTuning.get("crystalwell.refill_ticks") > 0 && stack.isDamaged() && owner.tickCount % (int) FMTuning.get("crystalwell.refill_ticks") == 0) {
            stack.setDamageValue(stack.getDamageValue() - 1);
        }
    }

    public static boolean spent(ItemStack stack) {
        return stack.getDamageValue() >= stack.getMaxDamage();
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return spent(stack) || super.isFoil(stack);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!spent(stack)) {
            return super.use(level, player, hand);
        }
        ItemStack empty = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("thaumaturge", "scribing_tools")));
        empty.setDamageValue(empty.getMaxDamage());
        if (player instanceof ServerPlayer reader) {
            int min = (int) FMTuning.get("crystalwell.aspect_min");
            int max = Math.max(min, (int) FMTuning.get("crystalwell.aspect_max"));
            for (ResourceKey<IAspect> primal : TTAspects.PRIMALS) {
                Holder<IAspect> aspect = Aspects.resolve(level, primal);
                if (aspect != null) {
                    AspectPoolAccess.grant(reader, aspect, min + level.random.nextInt(max - min + 1));
                }
            }
            level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.PLAYERS, 0.8F, 1.2F);
        }
        return InteractionResultHolder.sidedSuccess(empty, level.isClientSide());
    }
}
