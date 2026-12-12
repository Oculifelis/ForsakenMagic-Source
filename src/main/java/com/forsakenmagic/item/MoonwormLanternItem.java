package com.forsakenmagic.item;

import com.forsakenmagic.ForsakenMagic;
import com.forsakenmagic.data.FMTuning;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;

/**
 * Moonworm Lantern (Twilight Forest compat, new, 0.17): shines a glowing trail ahead and lights up every block in
 * {@code #forsakenmagic:lantern_reveals} (taint and ores by default) inside a cone in front of the player.
 */
public class MoonwormLanternItem extends Item {
    public static final TagKey<Block> REVEALS = TagKey.create(Registries.BLOCK, ForsakenMagic.id("lantern_reveals"));

    public MoonwormLanternItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level instanceof ServerLevel server) {
            reveal(server, player);
            level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.6F, 1.4F);
            player.getCooldowns().addCooldown(this, Math.max(1, (int) FMTuning.get("moonworm_lantern.cooldown_ticks")));
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    /** Draws the trail along the look line and marks matching blocks in the cone, nearest first, up to the cap. */
    static void reveal(ServerLevel level, Player player) {
        int range = Mth.clamp((int) FMTuning.get("moonworm_lantern.range"), 1, 48);
        double cos = Math.cos(Math.toRadians(Mth.clamp(FMTuning.get("moonworm_lantern.cone_degrees"), 1.0, 90.0)));
        int cap = Math.max(0, (int) FMTuning.get("moonworm_lantern.max_marks"));
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        for (double d = 1.0; d <= range; d += 0.75) {
            Vec3 p = eye.add(look.scale(d));
            level.sendParticles(ParticleTypes.GLOW, p.x, p.y, p.z, 1, 0.05, 0.05, 0.05, 0.0);
        }
        if (cap == 0) {
            return;
        }
        var closest = java.util.Comparator.comparingDouble((BlockPos pos) -> pos.distToCenterSqr(eye));
        var found = new java.util.PriorityQueue<BlockPos>(closest.reversed());
        BlockPos origin = BlockPos.containing(eye);
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-range, -range, -range), origin.offset(range, range, range))) {
            double distance = pos.distToCenterSqr(eye);
            if (distance > range * range || (found.size() == cap && distance >= found.peek().distToCenterSqr(eye))) {
                continue;
            }
            double dot = (pos.getX() + 0.5 - eye.x) * look.x + (pos.getY() + 0.5 - eye.y) * look.y
                    + (pos.getZ() + 0.5 - eye.z) * look.z;
            if (dot >= cos * Math.sqrt(distance) && level.isLoaded(pos) && level.getBlockState(pos).is(REVEALS)) {
                if (found.size() == cap) {
                    found.poll();
                }
                found.add(pos.immutable());
            }
        }
        for (BlockPos pos : found.stream().sorted(closest).toList()) {
            level.sendParticles(ParticleTypes.GLOW, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 6, 0.35, 0.35, 0.35, 0.0);
        }
    }
}
