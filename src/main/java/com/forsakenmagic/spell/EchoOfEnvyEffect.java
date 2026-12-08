package com.forsakenmagic.spell;

import com.leclowndu93150.thaumaturge.api.spell.Spell;
import com.leclowndu93150.thaumaturge.api.spell.SpellNode;
import com.leclowndu93150.thaumaturge.api.spell.Spells;
import com.leclowndu93150.thaumaturge.api.spell.behavior.AbstractEffectBehavior;
import com.leclowndu93150.thaumaturge.api.spell.behavior.SpellBehaviorType;
import com.leclowndu93150.thaumaturge.api.spell.cast.CastContext;
import com.leclowndu93150.thaumaturge.api.spell.cast.SpellTarget;
import com.leclowndu93150.thaumaturge.api.spell.event.SpellCastEvent;
import com.leclowndu93150.thaumaturge.api.spell.event.SpellEffectEvent;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/**
 * Echo of Envy (new, 0.17): the caster casts again the last spell the target cast or was struck by, whichever is newer,
 * aimed at the target. Only spells from the last {@code window_seconds} count, the echo works at a share of the power
 * the spell first had, and a spell that itself holds Echo of Envy is never echoed. One echo per caster per tick.
 *
 * <p>Wand casts are recorded with their power when they start; other casts (scrolls, other mods' casters) are recorded
 * once they finish, at power 1. A creature counts as struck by a spell when one of its effects reaches it; the spell
 * recorded is the striking caster's newest cast.
 */
public final class EchoOfEnvyEffect extends AbstractEffectBehavior {
    public static final MapCodec<EchoOfEnvyEffect> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.floatRange(0, 2).optionalFieldOf("power_fraction", 0.5F).forGetter(e -> e.fraction),
            Codec.floatRange(0, 2).optionalFieldOf("power_fraction_per_power", 0.1F).forGetter(e -> e.fractionPerPower),
            Codec.floatRange(0, 2).optionalFieldOf("max_power_fraction", 1.0F).forGetter(e -> e.maxFraction),
            Codec.intRange(1, 3600).optionalFieldOf("window_seconds", 30).forGetter(e -> e.windowSeconds),
            Codec.floatRange(1, 64).optionalFieldOf("reach", 16.0F).forGetter(e -> e.reach),
            FMSpell.SOUND.optionalFieldOf("sound").forGetter(e -> e.sound)).apply(i, EchoOfEnvyEffect::new));

    private record Memory(Spell spell, float power, long tick) {
    }

    /** The newest spell each creature cast. */
    private static final Map<LivingEntity, Memory> CAST = new WeakHashMap<>();
    /** The newest spell that reached each creature. */
    private static final Map<LivingEntity, Memory> STRUCK = new WeakHashMap<>();
    /** The tick of each caster's last echo. */
    private static final Map<LivingEntity, Long> LAST_ECHO = new WeakHashMap<>();
    private static boolean echoing;

    private final float fraction;
    private final float fractionPerPower;
    private final float maxFraction;
    private final int windowSeconds;
    private final float reach;
    private final Optional<Holder<SoundEvent>> sound;

    public EchoOfEnvyEffect(float fraction, float fractionPerPower, float maxFraction, int windowSeconds, float reach,
                            Optional<Holder<SoundEvent>> sound) {
        this.fraction = fraction;
        this.fractionPerPower = fractionPerPower;
        this.maxFraction = maxFraction;
        this.windowSeconds = windowSeconds;
        this.reach = reach;
        this.sound = sound;
    }

    @Override
    public SpellBehaviorType<?> type() {
        return FMSpellBehaviors.ECHO_OF_ENVY.get();
    }

    @Override
    protected void apply(CastContext ctx, SpellTarget target, float power, int index) {
        LivingEntity caster = ctx.caster();
        ServerLevel level = ctx.level();
        if (caster == null || echoing) {
            return;
        }
        LivingEntity source = FMSpell.victim(ctx, target, reach).orElse(null);
        if (source == null || source == caster) {
            return;
        }
        long now = level.getGameTime();
        Long last = LAST_ECHO.get(caster);
        if (last != null && last == now) {
            return;
        }
        Memory memory = newest(CAST.get(source), STRUCK.get(source));
        if (memory == null || now - memory.tick() > windowSeconds * 20L || holdsEcho(level, memory.spell())) {
            level.sendParticles(ParticleTypes.SMOKE, source.getX(), source.getY(0.8), source.getZ(), 6, 0.2, 0.2, 0.2, 0.02);
            return;
        }
        LAST_ECHO.put(caster, now);
        float share = Math.min(maxFraction, fraction + fractionPerPower * power);
        level.sendParticles(ParticleTypes.SCULK_SOUL, source.getX(), source.getY(0.8), source.getZ(), 10, 0.3, 0.4, 0.3, 0.02);
        FMSpell.play(ctx, sound, caster.position(), 0.8F, 0.7F);
        echoing = true;
        try {
            Spells.cast(caster, ItemStack.EMPTY, memory.spell(),
                    List.of(SpellTarget.originTowards(caster, source.getBoundingBox().getCenter())), memory.power() * share);
        } finally {
            echoing = false;
        }
    }

    private static Memory newest(Memory a, Memory b) {
        if (a == null) {
            return b;
        }
        return b == null || a.tick() >= b.tick() ? a : b;
    }

    private static boolean holdsEcho(ServerLevel level, Spell spell) {
        for (SpellNode node : spell.nodes()) {
            if (SpellParts.behavior(level, node) instanceof EchoOfEnvyEffect) {
                return true;
            }
        }
        return false;
    }

    static void onPre(SpellCastEvent.Pre event) {
        LivingEntity caster = event.caster();
        if (event.isCanceled() || echoing || caster == null || !(caster.level() instanceof ServerLevel level)) {
            return;
        }
        CAST.put(caster, new Memory(event.spell(), event.power(), level.getGameTime()));
    }

    static void onPost(SpellCastEvent.Post event) {
        LivingEntity caster = event.caster();
        if (echoing || caster == null || !(caster.level() instanceof ServerLevel level)) {
            return;
        }
        Memory known = CAST.get(caster);
        if (known != null && known.spell() == event.spell() && level.getGameTime() - known.tick() <= 1) {
            return;
        }
        CAST.put(caster, new Memory(event.spell(), 1.0F, level.getGameTime()));
    }

    static void onEffect(SpellEffectEvent event) {
        if (event.isCanceled() || echoing) {
            return;
        }
        LivingEntity caster = event.context().caster();
        if (caster == null || !(event.target().entity().orElse(null) instanceof LivingEntity struck) || struck == caster) {
            return;
        }
        Memory spell = CAST.get(caster);
        if (spell != null) {
            STRUCK.put(struck, new Memory(spell.spell(), spell.power(), event.context().level().getGameTime()));
        }
    }
}
