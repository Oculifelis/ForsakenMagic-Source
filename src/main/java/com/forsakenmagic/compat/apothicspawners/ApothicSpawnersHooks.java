package com.forsakenmagic.compat.apothicspawners;

import com.forsakenmagic.block.CageUpgrades;
import com.forsakenmagic.block.WrathCageBlockEntity;
import dev.shadowsoffire.apothic_spawners.ASObjects;
import dev.shadowsoffire.apothic_spawners.modifiers.SpawnerModifier;
import dev.shadowsoffire.apothic_spawners.modifiers.StatModifier;
import dev.shadowsoffire.apothic_spawners.stats.SpawnerStats;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import javax.annotation.Nullable;

/**
 * Only loaded once Apothic Spawners is present (through {@link ApothicSpawnersCompat}). Reads that mod's
 * {@code apothic_spawners:spawner_modifier} recipes from the live recipe manager, so packs that add, change or remove
 * them change the cage too, inverse (quartz in the off hand) recipes included. The cage keeps its own stats in
 * {@link CageUpgrades}; each stat change follows Apothic Spawners: add or set, then clamp to the recipe's min and max.
 */
final class ApothicSpawnersHooks {
    private ApothicSpawnersHooks() {
    }

    static @Nullable Boolean use(ItemStack main, ItemStack off, Level level, BlockPos pos, Player player, WrathCageBlockEntity cage) {
        if (main.isEmpty()) {
            return null;
        }
        // 1.21.1 clients hold every recipe, so both sides pick the same way; only the server changes the cage.
        SpawnerModifier found = find(level, main, off);
        if (found == null) {
            return null;
        }
        if (level.isClientSide()) {
            return Boolean.TRUE;
        }
        SpawnerModifier pick = found;
        Map<String, Float> next = new HashMap<>(cage.upgrades());
        List<String> changed = new ArrayList<>();
        for (StatModifier<?> mod : pick.getStatModifiers()) {
            ResourceLocation id = SpawnerStats.REGISTRY.getKey(mod.stat());
            String stat = id == null ? "?" : id.getPath();
            if (id == null || !ApothicSpawnersCompat.MODID.equals(id.getNamespace()) || CageUpgrades.NO_MEANING.contains(stat)
                    || !CageUpgrades.known(stat)) {
                player.displayClientMessage(Component.translatable("message.forsakenmagic.wrath_cage.upgrade_no_meaning",
                        id == null ? Component.literal(stat) : CageUpgrades.name(stat)), true);
                return Boolean.FALSE;
            }
            float before = CageUpgrades.get(next, stat);
            CageUpgrades.put(next, stat, apply(mod, before));
            if (CageUpgrades.get(next, stat) != before) {
                changed.add(stat);
            }
        }
        if (changed.isEmpty()) {
            player.displayClientMessage(Component.translatable("message.forsakenmagic.wrath_cage.upgrade_no_change"), true);
            return Boolean.FALSE;
        }
        cage.setUpgrades(next);
        if (!player.hasInfiniteMaterials()) {
            main.shrink(1);
            if (pick.consumesOffhand()) {
                off.shrink(1);
            }
        }
        player.displayClientMessage(Component.translatable("message.forsakenmagic.wrath_cage.upgraded", CageUpgrades.line(next, changed.get(0))), true);
        return Boolean.TRUE;
    }

    /** Apothic Spawners' pick: a recipe whose off-hand item matches beats one with no off-hand item. */
    private static @Nullable SpawnerModifier find(Level level, ItemStack main, ItemStack off) {
        SpawnerModifier plain = null;
        for (RecipeHolder<SpawnerModifier> holder : level.getRecipeManager().getAllRecipesFor(ASObjects.SPAWNER_MODIFIER.get())) {
            SpawnerModifier r = holder.value();
            if (!r.getMainhandInput().test(main)) {
                continue;
            }
            net.minecraft.world.item.crafting.Ingredient offHand = r.getOffhandInput();
            if (offHand != null && !offHand.isEmpty()) {
                if (offHand.test(off)) {
                    return r;
                }
            } else if (plain == null) {
                plain = r;
            }
        }
        return plain;
    }

    private static float apply(StatModifier<?> mod, float current) {
        Object value = mod.value();
        if (value instanceof Boolean b) {
            return b ? 1F : 0F;
        }
        if (!(value instanceof Number n)) {
            return current;
        }
        float out = mod.mode() == StatModifier.Mode.SET ? n.floatValue() : current + n.floatValue();
        Optional<?> min = mod.min();
        Optional<?> max = mod.max();
        if (min.isPresent() && min.get() instanceof Number lo) {
            out = Math.max(out, lo.floatValue());
        }
        if (max.isPresent() && max.get() instanceof Number hi) {
            out = Math.min(out, hi.floatValue());
        }
        return out;
    }
}
