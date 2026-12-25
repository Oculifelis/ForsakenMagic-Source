package com.forsakenmagic.item;

import com.forsakenmagic.FMEnchantments;
import com.forsakenmagic.data.FMTuning;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.CommonHooks;

/**
 * FM ItemTaintShovel: use on any block to scour flux goo and gas ({@code #thaumaturge:physical_flux}) from an 11x9x11 box
 * around it, at one durability per block (at most 15 per use). It also digs taint fast and turns up taint shards (see
 * FMEvents).
 */
public class TaintShovelItem extends ShovelItem {
    public static final TagKey<Block> FLUX = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("thaumaturge", "physical_flux"));

    public TaintShovelItem(Tier material, float damage, float speed, Properties props) {
        super(material, props.attributes(ShovelItem.createAttributes(material, damage, speed)));
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        Player player = ctx.getPlayer();
        BlockPos at = ctx.getClickedPos();
        int rx = (int) FMTuning.get("taint_shovel.radius_xz");
        int ry = (int) FMTuning.get("taint_shovel.radius_y");
        int purified = 0;
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-rx, -ry, -rx), at.offset(rx, ry, rx))) {
            if (level.getBlockState(p).is(FLUX) && mayClean(level, player, p)) {
                purified++;
                if (level instanceof ServerLevel server) {
                    server.setBlockAndUpdate(p, Blocks.AIR.defaultBlockState());
                    server.sendParticles(ParticleTypes.WITCH, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 4, 0.3, 0.3, 0.3, 0.02);
                }
            }
        }
        if (purified == 0) {
            return super.useOn(ctx);
        }
        if (level instanceof ServerLevel) {
            if (player != null) {
                ctx.getItemInHand().hurtAndBreak(Math.min(purified, 15), player, LivingEntity.getSlotForHand(ctx.getHand()));
            }
            level.playSound(null, at, SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 0.2F, 0.2F + level.getRandom().nextFloat() * 0.2F);
        }
        return InteractionResult.SUCCESS;
    }

    /** Whether the player may clear this block, asked the way a normal dig asks, so claims and spawn protection count. */
    private static boolean mayClean(Level level, Player player, BlockPos pos) {
        if (!(level instanceof ServerLevel server) || !(player instanceof ServerPlayer digger)) {
            return true;
        }
        return digger.mayInteract(server, pos) && FMEnchantments.withoutAreaMining(() -> !CommonHooks.fireBlockBreak(server,
                digger.gameMode.getGameModeForPlayer(), digger, pos.immutable(), server.getBlockState(pos)).isCanceled());
    }
}
