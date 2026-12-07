package com.forsakenmagic.item;

import com.forsakenmagic.FMComponents;
import com.forsakenmagic.FMDataMaps;
import com.leclowndu93150.thaumaturge.api.entity.trait.MobTraits;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/**
 * FM ItemMobCrystal: a diamond that remembers one kind of mob, the one last killed with a Diabolist Fork while it sat
 * empty in the killer's inventory. Set into a Wrath Cage it decides what the cage spawns. The mob is the
 * {@code forsakenmagic:mob} component; the item model swaps to the filled texture when it is present.
 */
public class MobCrystalItem extends Item {
    public MobCrystalItem(Properties properties) {
        super(properties);
    }

    public static Optional<EntityType<?>> mob(ItemStack stack) {
        Identifier id = stack.get(FMComponents.MOB.get());
        return id == null ? Optional.empty() : BuiltInRegistries.ENTITY_TYPE.getOptional(id);
    }

    public static ItemStack of(Item crystal, EntityType<?> type) {
        return of(crystal, type, false);
    }

    public static boolean isTainted(ItemStack crystal) {
        return crystal.getOrDefault(FMComponents.TAINTED_IMPRINT.get(), false);
    }

    public static Component mobName(EntityType<?> type, boolean tainted) {
        return tainted ? Component.translatable("item.forsakenmagic.mob_crystal.tainted_mob", type.getDescription()) : type.getDescription();
    }

    public static ItemStack of(Item crystal, EntityType<?> type, boolean tainted) {
        ItemStack stack = new ItemStack(crystal);
        imprint(stack, type, tainted);
        return stack;
    }

    public static boolean canImprintTaint(LivingEntity victim) {
        return victim.getType().builtInRegistryHolder().getData(FMDataMaps.TAINTED_CAGE_ASPECT) != null && MobTraits.isTainted(victim);
    }

    public static void imprint(ItemStack stack, EntityType<?> type, boolean tainted) {
        stack.set(FMComponents.MOB.get(), BuiltInRegistries.ENTITY_TYPE.getKey(type));
        if (tainted) {
            stack.set(FMComponents.TAINTED_IMPRINT.get(), true);
        } else {
            stack.remove(FMComponents.TAINTED_IMPRINT.get());
        }
    }

    @Override
    public Component getName(ItemStack stack) {
        return mob(stack).<Component>map(t -> Component.translatable("item.forsakenmagic.mob_crystal.filled", mobName(t, isTainted(stack))))
                .orElseGet(() -> super.getName(stack));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> builder,
                                TooltipFlag flag) {
        mob(stack).ifPresent(type -> {
            Holder<EntityType<?>> holder = BuiltInRegistries.ENTITY_TYPE.wrapAsHolder(type);
            ResourceKey<IAspect> aspect = holder.getData(isTainted(stack) ? FMDataMaps.TAINTED_CAGE_ASPECT : FMDataMaps.CAGE_ASPECT);
            if (aspect != null) {
                builder.accept(Component.translatable("aspect." + aspect.identifier().getNamespace() + "." + aspect.identifier().getPath())
                        .withStyle(ChatFormatting.GRAY));
            }
        });
    }
}
