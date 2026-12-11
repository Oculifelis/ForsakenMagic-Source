package com.forsakenmagic.compat.malum;

import com.forsakenmagic.FMRegistry;
import com.forsakenmagic.ForsakenMagic;
import com.forsakenmagic.block.SinCenser;
import com.leclowndu93150.thaumaturge.api.capability.KnowledgeAccess;
import com.sammy.malum.common.block.curiosities.totem.TotemBaseBlock;
import com.sammy.malum.common.block.curiosities.totem.TotemPoleBlock;
import com.sammy.malum.common.data.map.TotemPoleMap;
import com.sammy.malum.registry.common.MalumDataMaps;
import com.sammy.malum.registry.common.MalumSoundEvents;
import com.sammy.malum.registry.common.MalumTags;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.PlayerXpEvent;

/** Carving, starting and stopping sin totems, and the rites that act through game events. */
final class SinTotemEvents {
    static final String RESEARCH = "sin_totems";

    private SinTotemEvents() {
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener(SinTotemEvents::onUseBlock);
        NeoForge.EVENT_BUS.addListener(SinTotemEvents::onDrops);
        NeoForge.EVENT_BUS.addListener(SinTotemEvents::onDamage);
        NeoForge.EVENT_BUS.addListener(SinTotemEvents::onXp);
        NeoForge.EVENT_BUS.addListener(SinTotemEvents::onXpDrop);
    }

    private static int sinOf(ItemStack stack) {
        if (stack.isEmpty()) {
            return -1;
        }
        for (int i = 0; i < SinCenser.SINS.length; i++) {
            if (stack.is(FMRegistry.shard(SinCenser.SINS[i]))) {
                return i;
            }
        }
        return -1;
    }

    private static boolean knows(Player player) {
        var knowledge = KnowledgeAccess.of(player);
        return knowledge != null && knowledge.isResearchComplete(ForsakenMagic.id(RESEARCH));
    }

    private static void done(PlayerInteractEvent.RightClickBlock event, Level level) {
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
    }

    private static void onUseBlock(PlayerInteractEvent.RightClickBlock event) {
        Level level = event.getLevel();
        BlockPos pos = event.getPos();
        BlockState state = level.getBlockState(pos);
        Player player = event.getEntity();
        ItemStack stack = event.getItemStack();

        // A totemic staff on a Totem Base under a sin pole starts or stops its rite.
        if (state.getBlock() instanceof TotemBaseBlock<?>) {
            if (stack.is(MalumTags.ItemTags.IS_TOTEMIC_TOOL)
                    && level.getBlockEntity(pos.above()) instanceof SinTotemPoleBlockEntity pole) {
                if (level instanceof ServerLevel server) {
                    pole.toggle(server);
                }
                done(event, level);
            }
            return;
        }

        // A sin shard on the side of an upright runewood or soulwood log carves it.
        int sin = sinOf(stack);
        if (sin < 0 || state.getBlock() instanceof TotemPoleBlock<?> || state.getBlock() instanceof SinTotemPoleBlock) {
            return;
        }
        Direction face = event.getFace();
        if (face == null || face.getAxis().isVertical()) {
            return;
        }
        if (!state.hasProperty(BlockStateProperties.AXIS) || state.getValue(BlockStateProperties.AXIS) != Direction.Axis.Y) {
            return;
        }
        TotemPoleMap conversion = state.getBlock().builtInRegistryHolder().getData(MalumDataMaps.TOTEM_POLE_CONVERSION);
        if (conversion == null || !(conversion.totemPoleVariant().value() instanceof TotemPoleBlock<?> variant)) {
            return;
        }
        if (!knows(player) || !player.mayUseItemAt(pos, face, stack)) {
            return;
        }
        if (level instanceof ServerLevel server) {
            Block pole = (variant.isSoulwood() ? SinTotemContent.SOULWOOD : SinTotemContent.RUNEWOOD).get(sin).get();
            server.setBlockAndUpdate(pos, pole.defaultBlockState().setValue(SinTotemPoleBlock.FACING, face));
            server.levelEvent(2001, pos, Block.getId(server.getBlockState(pos)));
            server.playSound(null, pos, MalumSoundEvents.TOTEM_ENGRAVE.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
            server.playSound(null, pos, SoundEvents.AXE_STRIP, SoundSource.BLOCKS, 1.0F, 1.0F);
            if (!player.isCreative()) {
                stack.shrink(1);
            }
        }
        done(event, level);
    }

    // Envy: a kill may drop its loot twice.
    private static void onDrops(LivingDropsEvent event) {
        var entity = event.getEntity();
        Level level = entity.level();
        if (level.isClientSide || !(entity instanceof Enemy) || event.getDrops().isEmpty()
                || !SinRites.near(level, entity.position(), SinCenser.ENVY, false)
                || level.getRandom().nextDouble() >= SinRites.tuning("envy_chance")) {
            return;
        }
        List<ItemEntity> copies = new ArrayList<>();
        for (ItemEntity drop : event.getDrops()) {
            ItemEntity copy = new ItemEntity(level, drop.getX(), drop.getY(), drop.getZ(), drop.getItem().copy());
            copy.setDefaultPickUpDelay();
            copies.add(copy);
        }
        event.getDrops().addAll(copies);
    }

    // Pride: healthy players shrug off a little damage. Corrupted Pride: monsters take more.
    private static void onDamage(LivingIncomingDamageEvent event) {
        var entity = event.getEntity();
        Level level = entity.level();
        if (level.isClientSide) {
            return;
        }
        if (entity instanceof Player player) {
            if (player.getHealth() > player.getMaxHealth() * SinRites.tuning("pride_health_fraction")
                    && SinRites.near(level, player.position(), SinCenser.PRIDE, false)) {
                event.setAmount(event.getAmount() * (float) (1.0 - SinRites.tuning("pride_reduction")));
            }
        } else if (SinRites.monster(entity) && SinRites.near(level, entity.position(), SinCenser.PRIDE, true)) {
            event.setAmount(event.getAmount() * (float) (1.0 + SinRites.tuning("corrupt_pride_bonus")));
        }
    }

    // Lust: experience picked up near the totem is worth more.
    private static void onXp(PlayerXpEvent.PickupXp event) {
        Player player = event.getEntity();
        Level level = player.level();
        if (level.isClientSide || !SinRites.near(level, player.position(), SinCenser.LUST, false)) {
            return;
        }
        double extra = event.getOrb().getValue() * SinRites.tuning("lust_xp_bonus");
        int whole = (int) extra;
        if (level.getRandom().nextDouble() < extra - whole) {
            whole++;
        }
        if (whole > 0) {
            player.giveExperiencePoints(whole);
        }
    }

    // Corrupted Greed: monsters give up more experience.
    private static void onXpDrop(LivingExperienceDropEvent event) {
        var entity = event.getEntity();
        Level level = entity.level();
        if (level.isClientSide || !(entity instanceof Enemy) || !SinRites.near(level, entity.position(), SinCenser.GREED, true)) {
            return;
        }
        event.setDroppedExperience(event.getDroppedExperience() + (int) SinRites.tuning("corrupt_greed_xp"));
    }
}
