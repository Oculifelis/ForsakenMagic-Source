package com.forsakenmagic.compat.apothicspawners;

import com.forsakenmagic.compat.FMCompat;

import com.forsakenmagic.FMComponents;
import com.forsakenmagic.block.CageUpgrades;
import com.forsakenmagic.block.WrathCageBlockEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import org.jspecify.annotations.Nullable;

/**
 * Apothic Spawners upgrades on the Wrath Cage (new, 0.17). This class touches no Apothic Spawners type, so it is safe
 * without the mod; {@link ApothicSpawnersHooks} reads that mod's spawner modifier recipes and only loads once it is
 * present. The echo drops, experience and the cage item tooltip run on plain NeoForge events and only act on what an
 * upgrade left behind.
 */
public final class ApothicSpawnersCompat {
    public static final String MODID = "apothic_spawners";

    private ApothicSpawnersCompat() {
    }

    public static boolean loaded() {
        return FMCompat.enabled(MODID);
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(ApothicSpawnersCompat::echoDrops);
        NeoForge.EVENT_BUS.addListener(ApothicSpawnersCompat::echoExperience);
        NeoForge.EVENT_BUS.addListener(ApothicSpawnersCompat::tooltip);
    }

    /**
     * A modifier item used on a cage. Null when Apothic Spawners is absent or the item is no modifier, so the cage's
     * other uses run; true when applied (or, on the client, when it looks like a modifier); false when refused.
     */
    public static @Nullable Boolean useOnCage(ItemStack main, ItemStack off, Level level, BlockPos pos, Player player, WrathCageBlockEntity cage) {
        return loaded() ? ApothicSpawnersHooks.use(main, off, level, pos, player, cage) : null;
    }

    /** Echoing: each level adds one more copy of the caged mob's drops. */
    private static void echoDrops(LivingDropsEvent event) {
        LivingEntity dead = event.getEntity();
        int echo = dead.getPersistentData().getIntOr(CageUpgrades.ECHO_TAG, 0);
        if (echo <= 0 || event.getDrops().isEmpty()) {
            return;
        }
        List<ItemEntity> extra = new ArrayList<>();
        for (int i = 0; i < echo; i++) {
            for (ItemEntity drop : event.getDrops()) {
                extra.add(new ItemEntity(dead.level(), drop.getX(), drop.getY(), drop.getZ(), drop.getItem().copy()));
            }
        }
        event.getDrops().addAll(extra);
    }

    private static void echoExperience(LivingExperienceDropEvent event) {
        int echo = event.getEntity().getPersistentData().getIntOr(CageUpgrades.ECHO_TAG, 0);
        if (echo > 0) {
            event.setDroppedExperience(event.getDroppedExperience() * (1 + echo));
        }
    }

    private static void tooltip(ItemTooltipEvent event) {
        Map<String, Float> held = event.getItemStack().get(FMComponents.CAGE_UPGRADES.get());
        if (held == null || held.isEmpty()) {
            return;
        }
        event.getToolTip().add(Component.translatable("tooltip.forsakenmagic.wrath_cage.upgrades").withStyle(ChatFormatting.GRAY));
        for (Component line : CageUpgrades.lines(held)) {
            event.getToolTip().add(Component.literal("  ").append(line).withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
