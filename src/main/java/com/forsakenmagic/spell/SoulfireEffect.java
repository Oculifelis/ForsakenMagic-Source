package com.forsakenmagic.spell;

import com.leclowndu93150.thaumaturge.api.spell.behavior.AbstractEffectBehavior;
import com.leclowndu93150.thaumaturge.api.spell.behavior.SpellBehaviorType;
import com.leclowndu93150.thaumaturge.api.spell.cast.CastContext;
import com.leclowndu93150.thaumaturge.api.spell.cast.SpellTarget;
import com.leclowndu93150.thaumaturge.content.spell.engine.SpellBlockAccess;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Soulfire: burns the creature reached with soul flame, {@code damage + damage_per_power * power} magic damage and
 * {@code fire_seconds} of burning. Striking a block in the {@code kindling} tag (soul sand and soul soil by default)
 * lights soul fire on top of it.
 */
public final class SoulfireEffect extends AbstractEffectBehavior {
    public static final MapCodec<SoulfireEffect> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.floatRange(0, 100).optionalFieldOf("damage", 3.0F).forGetter(e -> e.damage),
            Codec.floatRange(0, 100).optionalFieldOf("damage_per_power", 1.5F).forGetter(e -> e.perPower),
            Codec.intRange(0, 60).optionalFieldOf("fire_seconds", 4).forGetter(e -> e.fireSeconds),
            TagKey.codec(Registries.BLOCK).fieldOf("kindling").forGetter(e -> e.kindling),
            Codec.floatRange(1, 64).optionalFieldOf("reach", 16.0F).forGetter(e -> e.reach),
            FMSpell.SOUND.optionalFieldOf("sound").forGetter(e -> e.sound)).apply(i, SoulfireEffect::new));

    private final float damage;
    private final float perPower;
    private final int fireSeconds;
    private final TagKey<Block> kindling;
    private final float reach;
    private final Optional<Holder<SoundEvent>> sound;

    public SoulfireEffect(float damage, float perPower, int fireSeconds, TagKey<Block> kindling, float reach, Optional<Holder<SoundEvent>> sound) {
        this.damage = damage;
        this.perPower = perPower;
        this.fireSeconds = fireSeconds;
        this.kindling = kindling;
        this.reach = reach;
        this.sound = sound;
    }

    @Override
    public SpellBehaviorType<?> type() {
        return FMSpellBehaviors.SOULFIRE.get();
    }

    @Override
    protected void apply(CastContext ctx, SpellTarget target, float power, int index) {
        ServerLevel level = ctx.level();
        LivingEntity victim = FMSpell.victim(ctx, target, reach).orElse(null);
        if (victim != null && victim != ctx.caster()) {
            if (ctx.isAlly(victim) || !FMSpell.claim(ctx, target, victim)) {
                return;
            }
            if (victim.hurtServer(level, FMSpell.shadow(ctx), damage + perPower * power)) {
                com.fundamentum.api.SoulFire.ignite(victim, fireSeconds * 20);
            }
            FMSpell.play(ctx, sound, victim.position(), 1.0F, 0.8F);
            return;
        }
        BlockHitResult hit = FMSpell.block(ctx, target, reach).orElse(null);
        if (hit == null) {
            return;
        }
        BlockPos base = hit.getBlockPos();
        BlockPos above = base.above();
        if (!level.getBlockState(base).is(kindling) || !level.getBlockState(above).isAir() || !FMSpell.claim(ctx, target, above)) {
            return;
        }
        if (!SpellBlockAccess.mayPlace(ctx, above)) {
            return;
        }
        level.setBlockAndUpdate(above, Blocks.SOUL_FIRE.defaultBlockState());
        FMSpell.play(ctx, sound, above.getCenter(), 1.0F, 0.8F);
    }
}
