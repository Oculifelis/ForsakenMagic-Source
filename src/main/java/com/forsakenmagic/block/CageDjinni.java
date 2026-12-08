package com.forsakenmagic.block;

import com.forsakenmagic.FMRegistry;
import java.util.Iterator;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.jspecify.annotations.Nullable;

/**
 * The Bound Djinni on a Wrath Cage (new, 0.17). The item comes from an Occultism djinni ritual (a recipe that only loads
 * with Occultism); nothing here touches an Occultism type. A bound cage marks each mob it spawns with its own position.
 * When such a mob dies while its cage is loaded and still bound, its drops go into a container beside the cage; what
 * does not fit, or everything when there is no container, drops as usual. The binding lasts until the cage is broken,
 * and the djinni is not given back.
 */
public final class CageDjinni {
    /** Persistent data on a caged spawn: the packed position of the bound cage that made it. */
    public static final String TAG = "forsakenmagic:cage_djinni";

    private CageDjinni() {
    }

    public static void register() {
        // Low priority, so drops added by other listeners (echoing upgrades, loot mods) are gathered too.
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, CageDjinni::collect);
        NeoForge.EVENT_BUS.addListener(CageDjinni::tooltip);
    }

    /** The Bound Djinni used on a cage; null for any other item. */
    public static @Nullable Boolean useOnCage(ItemStack stack, Level level, BlockPos pos, Player player, WrathCageBlockEntity cage) {
        if (!stack.is(FMRegistry.BOUND_DJINNI.get())) {
            return null;
        }
        if (level.isClientSide()) {
            return Boolean.TRUE;
        }
        if (!cage.bindDjinni()) {
            player.sendOverlayMessage(Component.translatable("message.forsakenmagic.wrath_cage.djinni_already"));
            return Boolean.FALSE;
        }
        if (!player.hasInfiniteMaterials()) {
            stack.shrink(1);
        }
        level.playSound(null, pos, SoundEvents.BLAZE_SHOOT, SoundSource.BLOCKS, 0.6F, 0.7F);
        player.sendOverlayMessage(Component.translatable("message.forsakenmagic.wrath_cage.djinni_bound"));
        return Boolean.TRUE;
    }

    private static void collect(LivingDropsEvent event) {
        LivingEntity dead = event.getEntity();
        long packed = dead.getPersistentData().getLongOr(TAG, Long.MIN_VALUE);
        if (packed == Long.MIN_VALUE || event.getDrops().isEmpty() || !(dead.level() instanceof ServerLevel level)) {
            return;
        }
        BlockPos cagePos = BlockPos.of(packed);
        if (!level.isLoaded(cagePos) || !(level.getBlockEntity(cagePos) instanceof WrathCageBlockEntity cage) || !cage.djinni()) {
            return;
        }
        for (Direction d : Direction.values()) {
            ResourceHandler<ItemResource> handler = level.getCapability(Capabilities.Item.BLOCK, cagePos.relative(d), d.getOpposite());
            if (handler == null) {
                continue;
            }
            Iterator<ItemEntity> it = event.getDrops().iterator();
            while (it.hasNext()) {
                ItemEntity drop = it.next();
                ItemStack stack = drop.getItem();
                if (stack.isEmpty()) {
                    continue;
                }
                int moved;
                try (Transaction tx = Transaction.openRoot()) {
                    moved = ResourceHandlerUtil.insertStacking(handler, ItemResource.of(stack), stack.getCount(), tx);
                    tx.commit();
                }
                if (moved >= stack.getCount()) {
                    it.remove();
                } else if (moved > 0) {
                    drop.setItem(stack.copyWithCount(stack.getCount() - moved));
                }
            }
            if (event.getDrops().isEmpty()) {
                return;
            }
        }
    }

    private static void tooltip(ItemTooltipEvent event) {
        if (event.getItemStack().is(FMRegistry.BOUND_DJINNI.get())) {
            event.getToolTip().add(Component.translatable("item.forsakenmagic.bound_djinni.desc").withStyle(ChatFormatting.GRAY));
        }
    }
}
