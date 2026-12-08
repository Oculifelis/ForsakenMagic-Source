package com.forsakenmagic.compat.apotheosis;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.shadowsoffire.apotheosis.affix.Affix;
import dev.shadowsoffire.apotheosis.socket.gem.GemClass;
import dev.shadowsoffire.apotheosis.socket.gem.GemInstance;
import dev.shadowsoffire.apotheosis.socket.gem.GemView;
import dev.shadowsoffire.apotheosis.socket.gem.Purity;
import dev.shadowsoffire.apotheosis.socket.gem.bonus.GemBonus;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.common.util.AttributeTooltipContext;

/**
 * Gem bonuses read by {@link ApotheosisContent} when a wand casts. Each holds one number per purity, written in the gem
 * files ({@code values}); the tooltip is {@code bonus.<type>.desc} with that number as a percentage.
 */
abstract class WandGemBonus extends GemBonus {
    protected final Map<Purity, Float> values;

    WandGemBonus(GemClass gemClass, Map<Purity, Float> values) {
        super(gemClass);
        this.values = values;
    }

    float value(GemInstance inst) {
        return this.values.getOrDefault(inst.purity(), 0F);
    }

    @Override
    public boolean supports(Purity purity) {
        return this.values.containsKey(purity);
    }

    @Override
    public Component getSocketBonusTooltip(GemView gem, AttributeTooltipContext ctx) {
        return Component.translatable("bonus." + this.getTypeKey() + ".desc", Affix.fmt(100F * this.values.get(gem.purity())))
                .withStyle(ChatFormatting.YELLOW);
    }

    /** Multiplies the spell's power by 1 + value. */
    static final class SpellPower extends WandGemBonus {
        static final Codec<SpellPower> CODEC = RecordCodecBuilder.create(inst -> inst.group(gemClass(),
                        Purity.mapCodec(Codec.floatRange(0F, 2F)).fieldOf("values").forGetter((SpellPower b) -> b.values))
                .apply(inst, SpellPower::new));

        SpellPower(GemClass gemClass, Map<Purity, Float> values) {
            super(gemClass, values);
        }

        @Override
        public Codec<? extends GemBonus> getCodec() {
            return CODEC;
        }
    }

    /** Takes value off the cast's vis cost (several gems add up, to at most 90%). */
    static final class VisDiscount extends WandGemBonus {
        static final Codec<VisDiscount> CODEC = RecordCodecBuilder.create(inst -> inst.group(gemClass(),
                        Purity.mapCodec(Codec.floatRange(0F, 0.9F)).fieldOf("values").forGetter((VisDiscount b) -> b.values))
                .apply(inst, VisDiscount::new));

        VisDiscount(GemClass gemClass, Map<Purity, Float> values) {
            super(gemClass, values);
        }

        @Override
        public Codec<? extends GemBonus> getCodec() {
            return CODEC;
        }
    }

    /** Spell power bonus that only counts when some part of the spell carries {@code aspect}. */
    static final class AspectPotency extends WandGemBonus {
        static final Codec<AspectPotency> CODEC = RecordCodecBuilder.create(inst -> inst.group(gemClass(),
                        ResourceLocation.CODEC.fieldOf("aspect").forGetter(AspectPotency::aspect),
                        Purity.mapCodec(Codec.floatRange(0F, 2F)).fieldOf("values").forGetter((AspectPotency b) -> b.values))
                .apply(inst, AspectPotency::new));

        private final ResourceLocation aspect;

        AspectPotency(GemClass gemClass, ResourceLocation aspect, Map<Purity, Float> values) {
            super(gemClass, values);
            this.aspect = aspect;
        }

        ResourceLocation aspect() {
            return this.aspect;
        }

        @Override
        public Component getSocketBonusTooltip(GemView gem, AttributeTooltipContext ctx) {
            return Component.translatable("bonus." + this.getTypeKey() + ".desc", Affix.fmt(100F * this.values.get(gem.purity())),
                    Component.translatable("aspect." + this.aspect.getNamespace() + "." + this.aspect.getPath()))
                    .withStyle(ChatFormatting.YELLOW);
        }

        @Override
        public Codec<? extends GemBonus> getCodec() {
            return CODEC;
        }
    }
}
