package com.forsakenmagic.compat.jade;

import com.forsakenmagic.compat.FMCompat;

import com.forsakenmagic.ForsakenMagic;
import com.forsakenmagic.block.CageUpgrades;
import com.forsakenmagic.block.WrathCageBlock;
import com.forsakenmagic.block.WrathCageBlockEntity;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;

/**
 * Optional Jade support (new, 0.17): the Wrath Cage lists its Apothic Spawners upgrades. Jade finds this class by its
 * annotation and only when Jade is installed; nothing else in the mod refers to it. The cage does not send its upgrades
 * to clients, so the server adds them to Jade's data for the block being looked at.
 */
@WailaPlugin
public final class FMJadePlugin implements IWailaPlugin {
    static final ResourceLocation CAGE_UPGRADES = ForsakenMagic.id("wrath_cage_upgrades");
    private static final String KEY = "forsakenmagic_cage_upgrades";

    @Override
    public void register(IWailaCommonRegistration registration) {
        if (!FMCompat.on("jade")) {
            return;
        }
        registration.registerBlockDataProvider(CageData.INSTANCE, WrathCageBlockEntity.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        if (!FMCompat.on("jade")) {
            return;
        }
        registration.registerBlockComponent(CageLines.INSTANCE, WrathCageBlock.class);
    }

    private enum CageData implements IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (accessor.getBlockEntity() instanceof WrathCageBlockEntity cage && !cage.upgrades().isEmpty()) {
                CompoundTag upgrades = new CompoundTag();
                cage.upgrades().forEach(upgrades::putFloat);
                data.put(KEY, upgrades);
            }
        }

        @Override
        public ResourceLocation getUid() {
            return CAGE_UPGRADES;
        }
    }

    private enum CageLines implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag upgrades = accessor.getServerData().getCompound(KEY);
            if (upgrades.isEmpty()) {
                return;
            }
            Map<String, Float> map = new HashMap<>();
            for (String stat : upgrades.getAllKeys()) {
                map.put(stat, upgrades.getFloat(stat));
            }
            List<Component> lines = CageUpgrades.lines(map);
            if (lines.isEmpty()) {
                return;
            }
            tooltip.add(Component.translatable("tooltip.forsakenmagic.wrath_cage.upgrades").withStyle(ChatFormatting.GRAY));
            for (Component line : lines) {
                tooltip.add(Component.literal(" ").append(line).withStyle(ChatFormatting.DARK_AQUA));
            }
        }

        @Override
        public ResourceLocation getUid() {
            return CAGE_UPGRADES;
        }
    }
}
