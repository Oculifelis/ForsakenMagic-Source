package com.forsakenmagic.spell;

import com.leclowndu93150.thaumaturge.api.spell.behavior.AbstractEffectBehavior;
import com.leclowndu93150.thaumaturge.api.spell.behavior.SpellBehaviorType;
import com.leclowndu93150.thaumaturge.api.spell.cast.CastContext;
import com.leclowndu93150.thaumaturge.api.spell.cast.SpellTarget;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.lang.reflect.Method;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Mana Drain (with Botania): pulls up to {@code mana + mana_per_power * power} mana out of a player's mana items and
 * pours {@code keep_fraction} of it into the caster's own. A creature with no mana takes {@code damage_per_power} magic
 * damage per power instead. Botania is reached by name at run time, so Forsaken Magic does not need it to load. The
 * spell part file only loads when Botania is installed.
 */
public final class ManaDrainEffect extends AbstractEffectBehavior {
    public static final MapCodec<ManaDrainEffect> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.intRange(0, 1_000_000).optionalFieldOf("mana", 1000).forGetter(e -> e.mana),
            Codec.intRange(0, 1_000_000).optionalFieldOf("mana_per_power", 1000).forGetter(e -> e.perPower),
            Codec.floatRange(0, 1).optionalFieldOf("keep_fraction", 0.75F).forGetter(e -> e.keep),
            Codec.floatRange(0, 100).optionalFieldOf("damage_per_power", 1.0F).forGetter(e -> e.damagePerPower),
            Codec.floatRange(1, 64).optionalFieldOf("reach", 16.0F).forGetter(e -> e.reach),
            FMSpell.SOUND.optionalFieldOf("sound").forGetter(e -> e.sound)).apply(i, ManaDrainEffect::new));

    private final int mana;
    private final int perPower;
    private final float keep;
    private final float damagePerPower;
    private final float reach;
    private final Optional<Holder<SoundEvent>> sound;

    public ManaDrainEffect(int mana, int perPower, float keep, float damagePerPower, float reach, Optional<Holder<SoundEvent>> sound) {
        this.mana = mana;
        this.perPower = perPower;
        this.keep = keep;
        this.damagePerPower = damagePerPower;
        this.reach = reach;
        this.sound = sound;
    }

    @Override
    public SpellBehaviorType<?> type() {
        return FMSpellBehaviors.MANA_DRAIN.get();
    }

    @Override
    protected void apply(CastContext ctx, SpellTarget target, float power, int index) {
        LivingEntity victim = FMSpell.victim(ctx, target, reach).orElse(null);
        if (victim == null || victim == ctx.caster() || !ctx.budget().claim(victim)) {
            return;
        }
        int taken = victim instanceof Player p ? Botania.request(p, Math.round(mana + perPower * power)) : 0;
        if (taken > 0) {
            if (ctx.caster() instanceof Player caster) {
                Botania.dispatch(caster, Math.round(taken * keep));
            }
            ctx.level().sendParticles(ParticleTypes.HAPPY_VILLAGER, victim.getX(), victim.getY(0.6), victim.getZ(), 10, 0.3, 0.4, 0.3, 0.05);
        } else if (damagePerPower > 0) {
            victim.hurtServer(ctx.level(), FMSpell.arcane(ctx), damagePerPower * Math.max(1, power));
        }
        FMSpell.play(ctx, sound, victim.position(), 0.8F, 1.4F);
    }

    /** Botania's (or Botania Revived's) ManaItemHandler, found by name; every call fails quietly if Botania is absent or changed. */
    static final class Botania {
        private static boolean looked;
        private static Object handler;
        private static Method request;
        private static Method dispatch;

        private static boolean ready() {
            if (!looked) {
                looked = true;
                Class<?> c = load("vazkii.botania.api.mana.ManaItemHandler");
                if (c == null) {
                    c = load("velrondevs.botania.api.mana.ManaItemHandler");
                }
                if (c != null) {
                    try {
                        handler = c.getMethod("instance").invoke(null);
                        request = c.getMethod("requestMana", ItemStack.class, Player.class, int.class, boolean.class);
                        dispatch = c.getMethod("dispatchMana", ItemStack.class, Player.class, int.class, boolean.class);
                    } catch (ReflectiveOperationException | LinkageError e) {
                        handler = null;
                    }
                }
            }
            return handler != null;
        }

        private static Class<?> load(String name) {
            try {
                return Class.forName(name);
            } catch (ClassNotFoundException | LinkageError e) {
                return null;
            }
        }

        static int request(Player player, int amount) {
            if (amount <= 0 || !ready()) {
                return 0;
            }
            try {
                return ((Number) request.invoke(handler, ItemStack.EMPTY, player, amount, true)).intValue();
            } catch (ReflectiveOperationException | RuntimeException e) {
                return 0;
            }
        }

        static void dispatch(Player player, int amount) {
            if (amount <= 0 || !ready()) {
                return;
            }
            try {
                dispatch.invoke(handler, ItemStack.EMPTY, player, amount, true);
            } catch (ReflectiveOperationException | RuntimeException e) {
                // Botania refused; the mana is lost.
            }
        }
    }
}
