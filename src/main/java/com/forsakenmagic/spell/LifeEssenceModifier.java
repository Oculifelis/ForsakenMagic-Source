package com.forsakenmagic.spell;

import com.forsakenmagic.compat.NeoVitaeCompat;
import com.leclowndu93150.thaumaturge.api.spell.behavior.AbstractModifierBehavior;
import com.leclowndu93150.thaumaturge.api.spell.behavior.SpellBehaviorType;
import com.leclowndu93150.thaumaturge.api.spell.cast.CastContext;
import com.leclowndu93150.thaumaturge.api.spell.cast.SpellState;
import com.leclowndu93150.thaumaturge.api.spell.cast.SpellStats;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.entity.player.Player;

/**
 * Life Essence (with Neo Vitae or Blood Magic): the caster's soul network pays {@code lp_per_level} life essence per
 * level of the part, and the spell's power is multiplied by {@code 1 + power_per_level * level}. Neo Vitae is used when
 * present, otherwise Blood Magic (reached by name at run time). A network that cannot pay casts the spell unchanged.
 * The spell part file only loads when one of the two is installed.
 */
public final class LifeEssenceModifier extends AbstractModifierBehavior {
    public static final MapCodec<LifeEssenceModifier> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.intRange(0, 1_000_000).optionalFieldOf("lp_per_level", 500).forGetter(e -> e.lpPerLevel),
            Codec.floatRange(0, 10).optionalFieldOf("power_per_level", 0.3F).forGetter(e -> e.powerPerLevel)).apply(i, LifeEssenceModifier::new));

    private final int lpPerLevel;
    private final float powerPerLevel;

    public LifeEssenceModifier(int lpPerLevel, float powerPerLevel) {
        this.lpPerLevel = lpPerLevel;
        this.powerPerLevel = powerPerLevel;
    }

    @Override
    public SpellBehaviorType<?> type() {
        return FMSpellBehaviors.LIFE_ESSENCE.get();
    }

    @Override
    protected SpellState modify(CastContext ctx, SpellState state) {
        if (!(ctx.caster() instanceof Player player)) {
            return state;
        }
        int level = Math.max(1, ctx.setting("level"));
        int full = lpPerLevel * level;
        int lp = full == 0 ? 0 : Math.max(1, Math.round(full * state.get(HeldPrice.SHARE)));
        boolean paid = NeoVitaeCompat.loaded() ? NeoVitaeCompat.syphon(player, lp) : BloodMagic.syphon(player, lp);
        return paid ? state.multiply(SpellStats.POWER, 1 + powerPerLevel * level) : state;
    }

    /** Blood Magic's soul network, found by name; fails quietly when Blood Magic is absent or changed. */
    static final class BloodMagic {
        static boolean syphon(Player player, int lp) {
            try {
                Class<?> helper = Class.forName("wayoftime.bloodmagic.util.helper.NetworkHelper");
                Object network = helper.getMethod("getSoulNetwork", Player.class).invoke(null, player);
                if (network == null) {
                    return false;
                }
                int have = ((Number) network.getClass().getMethod("getCurrentEssence").invoke(network)).intValue();
                if (have < lp) {
                    return false;
                }
                network.getClass().getMethod("setCurrentEssence", int.class).invoke(network, have - lp);
                return true;
            } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
                return false;
            }
        }
    }
}
