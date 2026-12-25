package com.forsakenmagic.item;

import com.forsakenmagic.FMComponents;
import com.forsakenmagic.FMComponents.Morph;
import com.forsakenmagic.FMEnchantments;
import com.leclowndu93150.thaumaturge.registry.TTDataComponents;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.Level;

/**
 * FM ItemMorphPickaxe/Sword/Shovel/Axe: sneak-use shifts the tool into its next of three forms. Each form keeps its own
 * enchantments, so one tool can carry three loadouts (say Fortune, Silk Touch and Efficiency). A shift costs 5
 * durability and is refused below that. The form's colour (red, blue, gold, as in the original) is the tint of the
 * item's second layer, read from custom model data.
 */
public final class MorphTools {
    /** FM getColorFromItemStack: 0x980000, 0x0010CC, 0xE5DA00 (opaque ARGB for the tint). */
    public static final int[] COLOURS = {0xFF980000, 0xFF0010CC, 0xFFE5DA00};
    private static final int COST = 5;

    private MorphTools() {
    }

    public static InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!player.isShiftKeyDown() || stack.getMaxDamage() - stack.getDamageValue() <= COST) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide()) {
            Morph morph = stack.getOrDefault(FMComponents.MORPH.get(), Morph.EMPTY);
            Morph next = morph.shift(stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY), stack.get(DataComponents.CUSTOM_NAME));
            stack.set(DataComponents.ENCHANTMENTS, next.stored().get(next.phase()));
            var repair = FMEnchantments.find(stack, FMEnchantments.SELF_REPAIR.get());
            if (repair != null && repair.value().warp() > 0) {
                stack.set(TTDataComponents.STACK_WARP.get(), repair.value().warp());
            } else {
                stack.remove(TTDataComponents.STACK_WARP.get());
            }
            stack.set(FMComponents.MORPH.get(), next);
            next.names().get(next.phase()).ifPresentOrElse(n -> stack.set(DataComponents.CUSTOM_NAME, n), () -> stack.remove(DataComponents.CUSTOM_NAME));
            stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(List.of(), List.of(), List.of(),
                    List.of(COLOURS[next.phase()])));
            stack.hurtAndBreak(COST, player, hand.asEquipmentSlot());
            level.playSound(null, player.getX(), player.getY(), player.getZ(), com.leclowndu93150.thaumaturge.registry.TTSounds.WANDFAIL.get(), SoundSource.PLAYERS,
                    0.4F, 0.4F + level.getRandom().nextFloat() * 0.2F);
        }
        player.swing(hand);
        return InteractionResult.SUCCESS;
    }

    /** A morphic pickaxe or sword (plain items with tool properties). */
    public static class Plain extends Item {
        public Plain(Properties props) {
            super(props);
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            InteractionResult r = MorphTools.use(level, player, hand);
            return r == InteractionResult.PASS ? super.use(level, player, hand) : r;
        }
    }

    public static class Axe extends AxeItem {
        public Axe(ToolMaterial material, float damage, float speed, Properties props) {
            super(material, damage, speed, props);
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            InteractionResult r = MorphTools.use(level, player, hand);
            return r == InteractionResult.PASS ? super.use(level, player, hand) : r;
        }
    }

    public static class Shovel extends ShovelItem {
        public Shovel(ToolMaterial material, float damage, float speed, Properties props) {
            super(material, damage, speed, props);
        }

        @Override
        public InteractionResult use(Level level, Player player, InteractionHand hand) {
            InteractionResult r = MorphTools.use(level, player, hand);
            return r == InteractionResult.PASS ? super.use(level, player, hand) : r;
        }
    }

    /** True when {@code stack} is one of the four morphic tools. */
    public static boolean isMorphic(ItemStack stack) {
        Item item = stack.getItem();
        return item instanceof Plain || item instanceof Axe || item instanceof Shovel;
    }

    /** True while {@code entity} holds a morphic tool in its main hand. */
    public static boolean holding(LivingEntity entity) {
        return isMorphic(entity.getMainHandItem());
    }
}
