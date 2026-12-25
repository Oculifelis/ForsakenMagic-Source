package com.forsakenmagic.spell;

import com.leclowndu93150.thaumaturge.api.spell.behavior.AbstractEffectBehavior;
import com.leclowndu93150.thaumaturge.api.spell.behavior.SpellBehaviorType;
import com.leclowndu93150.thaumaturge.api.spell.cast.CastContext;
import com.leclowndu93150.thaumaturge.api.spell.cast.SpellTarget;
import com.leclowndu93150.thaumaturge.content.spell.engine.SpellBlockAccess;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Crushing: a weight that ignores armour. The creature reached takes {@code damage + damage_per_power * power} magic
 * damage and each armour piece it wears loses {@code armor_wear} durability per power. A block reached is ground down
 * one step along the {@code crush} map (stone to cobblestone, cobblestone to gravel, gravel to sand by default).
 */
public final class CrushingEffect extends AbstractEffectBehavior {
    public static final MapCodec<CrushingEffect> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.floatRange(0, 100).optionalFieldOf("damage", 2.0F).forGetter(e -> e.damage),
            Codec.floatRange(0, 100).optionalFieldOf("damage_per_power", 1.5F).forGetter(e -> e.perPower),
            Codec.intRange(0, 100).optionalFieldOf("armor_wear", 4).forGetter(e -> e.armorWear),
            Codec.unboundedMap(ResourceLocation.CODEC, ResourceLocation.CODEC).optionalFieldOf("crush", Map.of()).forGetter(e -> e.crush),
            Codec.floatRange(1, 64).optionalFieldOf("reach", 16.0F).forGetter(e -> e.reach),
            FMSpell.SOUND.optionalFieldOf("sound").forGetter(e -> e.sound)).apply(i, CrushingEffect::new));

    private final float damage;
    private final float perPower;
    private final int armorWear;
    private final Map<ResourceLocation, ResourceLocation> crush;
    private final float reach;
    private final Optional<Holder<SoundEvent>> sound;

    public CrushingEffect(float damage, float perPower, int armorWear, Map<ResourceLocation, ResourceLocation> crush, float reach, Optional<Holder<SoundEvent>> sound) {
        this.damage = damage;
        this.perPower = perPower;
        this.armorWear = armorWear;
        this.crush = crush;
        this.reach = reach;
        this.sound = sound;
    }

    @Override
    public SpellBehaviorType<?> type() {
        return FMSpellBehaviors.CRUSHING.get();
    }

    @Override
    protected void apply(CastContext ctx, SpellTarget target, float power, int index) {
        ServerLevel level = ctx.level();
        LivingEntity victim = FMSpell.victim(ctx, target, reach).orElse(null);
        if (victim != null && victim != ctx.caster()) {
            if (ctx.isAlly(victim) || !FMSpell.claim(ctx, target, victim)) {
                return;
            }
            boolean hurt = victim.hurt(FMSpell.arcane(ctx), damage + perPower * power);
            int wear = Math.round(armorWear * Math.max(1, power));
            if (hurt && wear > 0) {
                for (EquipmentSlot slot : EquipmentSlot.values()) {
                    ItemStack armour = slot.isArmor() ? victim.getItemBySlot(slot) : ItemStack.EMPTY;
                    if (!armour.isEmpty() && armour.isDamageableItem()) {
                        armour.hurtAndBreak(wear, victim, slot);
                    }
                }
            }
            FMSpell.play(ctx, sound, victim.position(), 1.0F, 0.6F);
            return;
        }
        BlockPos pos = FMSpell.block(ctx, target, reach).map(h -> h.getBlockPos()).orElse(null);
        if (pos == null) {
            return;
        }
        BlockState state = level.getBlockState(pos);
        ResourceLocation to = crush.get(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
        Optional<Block> next = to == null ? Optional.empty() : BuiltInRegistries.BLOCK.getOptional(to);
        if (next.isEmpty() || !FMSpell.claim(ctx, target, pos)) {
            return;
        }
        if (!com.forsakenmagic.FMEnchantments.withoutAreaMining(() -> SpellBlockAccess.mayBreak(ctx, pos))) {
            return;
        }
        level.setBlockAndUpdate(pos, next.get().defaultBlockState());
        FMSpell.play(ctx, sound, pos.getCenter(), 1.0F, 0.6F);
    }
}
