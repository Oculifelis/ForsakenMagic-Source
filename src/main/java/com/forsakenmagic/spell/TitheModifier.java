package com.forsakenmagic.spell;

import com.leclowndu93150.thaumaturge.api.spell.behavior.AbstractModifierBehavior;
import com.leclowndu93150.thaumaturge.api.spell.behavior.SpellBehaviorType;
import com.leclowndu93150.thaumaturge.api.spell.cast.CastContext;
import com.leclowndu93150.thaumaturge.api.spell.cast.SpellState;
import com.leclowndu93150.thaumaturge.api.spell.cast.SpellStats;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;

/**
 * Tithe (with Thaumaturgic Concilium): the caster pays {@code health_per_level} health per level of the part, and the
 * spell's power is multiplied by {@code 1 + power_per_level * level}. Each worn piece in the {@code vestments} tag
 * (the Crimson Cult's robes and armour by default) cuts the price by {@code discount_per_piece}, down to
 * {@code min_fraction} of it. A caster too weak to pay casts the spell unchanged. The spell part file only loads when
 * Thaumaturgic Concilium is installed.
 */
public final class TitheModifier extends AbstractModifierBehavior {
    public static final MapCodec<TitheModifier> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.floatRange(0, 40).optionalFieldOf("health_per_level", 2.0F).forGetter(e -> e.healthPerLevel),
            Codec.floatRange(0, 10).optionalFieldOf("power_per_level", 0.35F).forGetter(e -> e.powerPerLevel),
            TagKey.codec(Registries.ITEM).fieldOf("vestments").forGetter(e -> e.vestments),
            Codec.floatRange(0, 1).optionalFieldOf("discount_per_piece", 0.2F).forGetter(e -> e.discount),
            Codec.floatRange(0, 1).optionalFieldOf("min_fraction", 0.25F).forGetter(e -> e.minFraction)).apply(i, TitheModifier::new));

    private final float healthPerLevel;
    private final float powerPerLevel;
    private final TagKey<Item> vestments;
    private final float discount;
    private final float minFraction;

    public TitheModifier(float healthPerLevel, float powerPerLevel, TagKey<Item> vestments, float discount, float minFraction) {
        this.healthPerLevel = healthPerLevel;
        this.powerPerLevel = powerPerLevel;
        this.vestments = vestments;
        this.discount = discount;
        this.minFraction = minFraction;
    }

    @Override
    public SpellBehaviorType<?> type() {
        return FMSpellBehaviors.TITHE.get();
    }

    @Override
    protected SpellState modify(CastContext ctx, SpellState state) {
        LivingEntity caster = ctx.caster();
        if (caster == null) {
            return state;
        }
        int level = Math.max(1, ctx.setting("level"));
        int pieces = 0;
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot.isArmor() && caster.getItemBySlot(slot).is(vestments)) {
                pieces++;
            }
        }
        float cost = healthPerLevel * level * Math.max(minFraction, 1 - discount * pieces) * state.get(HeldPrice.SHARE);
        if (!BloodPriceModifier.payHealth(caster, cost)) {
            return state;
        }
        return state.multiply(SpellStats.POWER, 1 + powerPerLevel * level);
    }
}
