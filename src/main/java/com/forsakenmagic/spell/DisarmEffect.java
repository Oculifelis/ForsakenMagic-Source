package com.forsakenmagic.spell;

import com.leclowndu93150.thaumaturge.api.spell.behavior.AbstractEffectBehavior;
import com.leclowndu93150.thaumaturge.api.spell.behavior.SpellBehaviorType;
import com.leclowndu93150.thaumaturge.api.spell.cast.CastContext;
import com.leclowndu93150.thaumaturge.api.spell.cast.SpellTarget;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Disarm: knocks the main-hand item out of the creature reached, with a chance of {@code chance + chance_per_power *
 * power}. The item lands at its feet with a short pickup delay. Allies keep theirs, and players are only disarmed by
 * someone allowed to harm them. {@code affects_players} false spares players.
 */
public final class DisarmEffect extends AbstractEffectBehavior {
    public static final MapCodec<DisarmEffect> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.floatRange(0, 1).optionalFieldOf("chance", 0.4F).forGetter(e -> e.chance),
            Codec.floatRange(0, 1).optionalFieldOf("chance_per_power", 0.2F).forGetter(e -> e.perPower),
            Codec.BOOL.optionalFieldOf("affects_players", true).forGetter(e -> e.players),
            Codec.intRange(0, 600).optionalFieldOf("pickup_delay", 40).forGetter(e -> e.pickupDelay),
            Codec.floatRange(1, 64).optionalFieldOf("reach", 16.0F).forGetter(e -> e.reach),
            FMSpell.SOUND.optionalFieldOf("sound").forGetter(e -> e.sound)).apply(i, DisarmEffect::new));

    private final float chance;
    private final float perPower;
    private final boolean players;
    private final int pickupDelay;
    private final float reach;
    private final Optional<Holder<SoundEvent>> sound;

    public DisarmEffect(float chance, float perPower, boolean players, int pickupDelay, float reach, Optional<Holder<SoundEvent>> sound) {
        this.chance = chance;
        this.perPower = perPower;
        this.players = players;
        this.pickupDelay = pickupDelay;
        this.reach = reach;
        this.sound = sound;
    }

    @Override
    public SpellBehaviorType<?> type() {
        return FMSpellBehaviors.DISARM.get();
    }

    @Override
    protected void apply(CastContext ctx, SpellTarget target, float power, int index) {
        LivingEntity victim = FMSpell.victim(ctx, target, reach).orElse(null);
        LivingEntity caster = ctx.caster();
        if (victim == null || victim == caster || victim instanceof ArmorStand || ctx.isAlly(victim)) {
            return;
        }
        // No caster left to ask (a sigil or delay outlived it): leave players alone.
        if (victim instanceof Player other
                && (!players || caster == null || caster instanceof Player thief && !thief.canHarmPlayer(other))) {
            return;
        }
        if (!FMSpell.claim(ctx, target, victim)) {
            return;
        }
        ItemStack held = victim.getMainHandItem();
        if (held.isEmpty() || ctx.random().nextFloat() >= chance + perPower * power) {
            return;
        }
        ItemEntity dropped = new ItemEntity(ctx.level(), victim.getX(), victim.getEyeY() - 0.3, victim.getZ(), held.copy());
        dropped.setPickUpDelay(pickupDelay);
        if (!ctx.level().addFreshEntity(dropped)) {
            return;
        }
        if (victim.getMainHandItem() != held) {
            dropped.discard();
            return;
        }
        victim.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        FMSpell.play(ctx, sound, victim.position(), 0.9F, 1.1F);
    }
}
