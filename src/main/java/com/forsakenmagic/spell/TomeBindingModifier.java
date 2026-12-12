package com.forsakenmagic.spell;

import com.forsakenmagic.ForsakenMagic;
import com.forsakenmagic.compat.VoidscapeCompat;
import com.leclowndu93150.thaumaturge.api.spell.SpellNode;
import com.leclowndu93150.thaumaturge.api.spell.behavior.AbstractModifierBehavior;
import com.leclowndu93150.thaumaturge.api.spell.behavior.SpellBehaviorType;
import com.leclowndu93150.thaumaturge.api.spell.cast.CastContext;
import com.leclowndu93150.thaumaturge.api.spell.cast.SpellStat;
import com.leclowndu93150.thaumaturge.api.spell.cast.SpellState;
import com.leclowndu93150.thaumaturge.api.spell.event.SpellCastEvent;
import com.leclowndu93150.thaumaturge.api.spell.event.SpellEffectEvent;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Tome binding (new, 0.17 on 26.1.2, 0.19 on 1.21.1, Voidscape): a Voidscape spell tome bound into a spell. Inscribing the spell uses up one
 * tome per binding part. The parts after it deal Voidscape's voidic damage instead of their own, so Ichor (which
 * doubles voidic damage) and voidic armour count against them, and each tome adds its own touch: an optional effect on
 * every creature the spell reaches and an optional effect on the caster once per cast. The part files only load with
 * Voidscape; the listeners are added by compat/VoidscapeCompat.
 */
public final class TomeBindingModifier extends AbstractModifierBehavior implements InscriptionCosts.Cost {
    public static final MapCodec<TomeBindingModifier> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            BuiltInRegistries.ITEM.byNameCodec().fieldOf("tome").forGetter(e -> e.tome),
            Codec.INT.optionalFieldOf("color", 0x6A2C9E).forGetter(e -> e.color),
            ResourceLocation.CODEC.optionalFieldOf("target_effect").forGetter(e -> e.targetEffect),
            ResourceLocation.CODEC.optionalFieldOf("caster_effect").forGetter(e -> e.casterEffect),
            Codec.intRange(0, 600).optionalFieldOf("seconds", 10).forGetter(e -> e.seconds),
            Codec.intRange(0, 9).optionalFieldOf("level", 0).forGetter(e -> e.level)).apply(i, TomeBindingModifier::new));

    /** The binding behind each tome's spell stat, refreshed whenever a binding runs. */
    private static final Map<ResourceLocation, TomeBindingModifier> BY_STAT = new ConcurrentHashMap<>();

    private final Item tome;
    private final int color;
    private final Optional<ResourceLocation> targetEffect;
    private final Optional<ResourceLocation> casterEffect;
    private final int seconds;
    private final int level;
    private final SpellStat stat;

    public TomeBindingModifier(Item tome, int color, Optional<ResourceLocation> targetEffect, Optional<ResourceLocation> casterEffect,
                               int seconds, int level) {
        this.tome = tome;
        this.color = color;
        this.targetEffect = targetEffect;
        this.casterEffect = casterEffect;
        this.seconds = seconds;
        this.level = level;
        ResourceLocation tomeId = BuiltInRegistries.ITEM.getKey(tome);
        this.stat = new SpellStat(ForsakenMagic.id("tome_binding/" + tomeId.getNamespace() + "/" + tomeId.getPath()), 0.0F);
    }

    @Override
    public SpellBehaviorType<?> type() {
        return FMSpellBehaviors.TOME_BINDING.get();
    }

    @Override
    protected SpellState modify(CastContext ctx, SpellState state) {
        BY_STAT.put(stat.id(), this);
        return state.with(stat, 1.0F);
    }

    private static List<TomeBindingModifier> boundIn(SpellState state) {
        List<TomeBindingModifier> bound = new ArrayList<>();
        for (Map.Entry<ResourceLocation, Float> entry : state.stats().entrySet()) {
            if (entry.getValue() > 0) {
                TomeBindingModifier binding = BY_STAT.get(entry.getKey());
                if (binding != null) {
                    bound.add(binding);
                }
            }
        }
        return bound;
    }

    // ---- per target ----

    private record Mark(UUID caster, long tick, int color) {
    }

    private static final Map<LivingEntity, Mark> MARKS = new WeakHashMap<>();

    /** A bound spell touched a creature: note it so the hit that follows turns voidic, and give the tome's effect. */
    public static void onSpellEffect(SpellEffectEvent event) {
        var ctx = event.context();
        LivingEntity caster = ctx.caster();
        if (caster == null || !(event.target().entity().orElse(null) instanceof LivingEntity victim) || victim == caster
                || ctx.isAlly(victim) || victim.isAlliedTo(caster)
                || victim instanceof OwnableEntity pet && pet.getOwner() == caster) {
            return;
        }
        List<TomeBindingModifier> bound = boundIn(ctx.state());
        if (bound.isEmpty()) {
            return;
        }
        MARKS.put(victim, new Mark(caster.getUUID(), ctx.level().getGameTime(), bound.get(0).color));
        for (TomeBindingModifier binding : bound) {
            binding.targetEffect.flatMap(BuiltInRegistries.MOB_EFFECT::getHolder).ifPresent(effect ->
                    victim.addEffect(new MobEffectInstance(effect, binding.seconds * 20, binding.level), caster));
        }
    }

    /** The marked spell's own hit lands as voidic damage, same amount. */
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        if (!(victim.level() instanceof ServerLevel level)) {
            return;
        }
        Mark mark = MARKS.get(victim);
        if (mark == null) {
            return;
        }
        if (level.getGameTime() - mark.tick() > 1) {
            MARKS.remove(victim);
            return;
        }
        var attacker = event.getSource().getEntity();
        if (attacker == null || !attacker.getUUID().equals(mark.caster()) || event.getSource().is(VoidscapeCompat.VOIDIC)
                || !VoidscapeCompat.hasVoidic(level)) {
            return;
        }
        MARKS.remove(victim);
        float amount = event.getAmount();
        event.setCanceled(true);
        victim.hurt(VoidscapeCompat.voidicSource(level, attacker), amount);
        level.sendParticles(new DustParticleOptions(Vec3.fromRGB24(mark.color()).toVector3f(), 1.0F), victim.getX(), victim.getY(0.5), victim.getZ(),
                12, 0.3, 0.4, 0.3, 0.0);
    }

    // ---- per cast ----

    /** Each binding's caster effect once per cast. */
    static void onPost(SpellCastEvent.Post event) {
        LivingEntity caster = event.caster();
        if (caster == null || !(caster.level() instanceof ServerLevel level)) {
            return;
        }
        for (SpellNode node : event.spell().nodes()) {
            if (SpellParts.behavior(level, node) instanceof TomeBindingModifier binding && binding.casterEffect.isPresent()) {
                int ticks = binding.seconds * 20;
                int amplifier = binding.level;
                BuiltInRegistries.MOB_EFFECT.getHolder(binding.casterEffect.get())
                        .ifPresent(effect -> caster.addEffect(new MobEffectInstance(effect, ticks, amplifier)));
            }
        }
    }

    @Override
    public Item inscriptionItem() {
        return tome;
    }

    @Override
    public String missingMessage() {
        return "message.forsakenmagic.tome_binding.missing";
    }
}
