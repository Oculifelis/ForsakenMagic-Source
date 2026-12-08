package com.forsakenmagic.spell;

import com.forsakenmagic.ForsakenMagic;
import com.leclowndu93150.thaumaturge.api.spell.SpellNode;
import com.leclowndu93150.thaumaturge.api.spell.behavior.AbstractModifierBehavior;
import com.leclowndu93150.thaumaturge.api.spell.behavior.SpellBehaviorType;
import com.leclowndu93150.thaumaturge.api.spell.cast.CastContext;
import com.leclowndu93150.thaumaturge.api.spell.cast.SpellStat;
import com.leclowndu93150.thaumaturge.api.spell.cast.SpellState;
import com.leclowndu93150.thaumaturge.api.spell.event.SpellCastEvent;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;

/**
 * Rotbane (new, 0.17, Undergarden): the parts after it carry a damage multiplier against rotspawn (read by
 * compat/UndergardenCompat), and every cast of a spell holding it gives the caster the Undergarden's Purity.
 */
public final class RotbaneModifier extends AbstractModifierBehavior {
    /** The multiplier against {@code #undergarden:rotspawn} that the parts downstream carry; 0 means none. */
    public static final SpellStat STAT = new SpellStat(ForsakenMagic.id("rotbane"), 0.0F);
    private static final ResourceLocation PURITY = ResourceLocation.fromNamespaceAndPath("undergarden", "purity");

    public static final MapCodec<RotbaneModifier> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.floatRange(1, 20).optionalFieldOf("damage_multiplier", 2.5F).forGetter(e -> e.multiplier),
            Codec.intRange(0, 600).optionalFieldOf("purity_seconds", 10).forGetter(e -> e.puritySeconds),
            Codec.intRange(0, 9).optionalFieldOf("purity_level", 0).forGetter(e -> e.purityLevel)).apply(i, RotbaneModifier::new));

    private final float multiplier;
    private final int puritySeconds;
    private final int purityLevel;

    public RotbaneModifier(float multiplier, int puritySeconds, int purityLevel) {
        this.multiplier = multiplier;
        this.puritySeconds = puritySeconds;
        this.purityLevel = purityLevel;
    }

    @Override
    public SpellBehaviorType<?> type() {
        return FMSpellBehaviors.ROTBANE.get();
    }

    @Override
    protected SpellState modify(CastContext ctx, SpellState state) {
        return state.with(STAT, Math.max(state.get(STAT), multiplier));
    }

    /** Purity once per cast, the longest of the spell's Rotbane parts. */
    static void onPost(SpellCastEvent.Post event) {
        LivingEntity caster = event.caster();
        if (caster == null || !(caster.level() instanceof ServerLevel level)) {
            return;
        }
        RotbaneModifier best = null;
        for (SpellNode node : event.spell().nodes()) {
            if (SpellParts.behavior(level, node) instanceof RotbaneModifier rotbane
                    && (best == null || rotbane.puritySeconds > best.puritySeconds)) {
                best = rotbane;
            }
        }
        if (best == null || best.puritySeconds <= 0) {
            return;
        }
        int ticks = best.puritySeconds * 20;
        int amplifier = best.purityLevel;
        BuiltInRegistries.MOB_EFFECT.getHolder(PURITY).ifPresent(purity -> caster.addEffect(new MobEffectInstance(purity, ticks, amplifier)));
    }
}
