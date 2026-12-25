package com.forsakenmagic.spell;

import com.leclowndu93150.thaumaturge.api.spell.Spells;
import com.leclowndu93150.thaumaturge.api.spell.behavior.SpellBehavior;
import com.leclowndu93150.thaumaturge.api.spell.behavior.SpellBehaviorType;
import com.leclowndu93150.thaumaturge.api.spell.cast.CastContext;
import com.leclowndu93150.thaumaturge.api.spell.cast.SpellContinuation;
import com.leclowndu93150.thaumaturge.api.spell.cast.SpellTarget;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Slothful Sigil (new, 0.17): the spell stops at the block it reaches and leaves a rune there. The rest of the spell
 * waits in the rune and is cast on the first creature that stands on the block, caster excepted. A rune holds
 * {@code charges} plus {@code charges_per_power} per power (at most {@code max_charges}), rests
 * {@code cooldown_ticks} between casts and fades after {@code lifetime_seconds}. Each caster keeps at most
 * {@code max_sigils} runes; a new one replaces the oldest. Runes are kept in memory only and fade when the server stops.
 */
public final class SlothfulSigilDelivery implements SpellBehavior {
    public static final MapCodec<SlothfulSigilDelivery> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.intRange(0, 64).optionalFieldOf("charges", 1).forGetter(e -> e.charges),
            Codec.floatRange(0, 16).optionalFieldOf("charges_per_power", 0.5F).forGetter(e -> e.chargesPerPower),
            Codec.intRange(1, 64).optionalFieldOf("max_charges", 4).forGetter(e -> e.maxCharges),
            Codec.intRange(1, 3600).optionalFieldOf("lifetime_seconds", 600).forGetter(e -> e.lifetimeSeconds),
            Codec.intRange(0, 1200).optionalFieldOf("cooldown_ticks", 20).forGetter(e -> e.cooldownTicks),
            Codec.intRange(1, 64).optionalFieldOf("max_sigils", 3).forGetter(e -> e.maxSigils),
            Codec.floatRange(1, 64).optionalFieldOf("reach", 16.0F).forGetter(e -> e.reach),
            FMSpell.SOUND.optionalFieldOf("sound").forGetter(e -> e.sound)).apply(i, SlothfulSigilDelivery::new));

    private static final class Sigil {
        final BlockPos pos;
        final SpellContinuation rest;
        final UUID caster;
        final long expires;
        final long order;
        final int cooldown;
        final Optional<Holder<SoundEvent>> sound;
        int charges;
        long readyAt;

        Sigil(BlockPos pos, SpellContinuation rest, UUID caster, long expires, long order, int cooldown, int charges,
              Optional<Holder<SoundEvent>> sound) {
            this.pos = pos;
            this.rest = rest;
            this.caster = caster;
            this.expires = expires;
            this.order = order;
            this.cooldown = cooldown;
            this.charges = charges;
            this.sound = sound;
        }
    }

    /** Live runes for each dimension, oldest first. */
    private static final Map<ResourceKey<Level>, List<Sigil>> SIGILS = new HashMap<>();

    private static long nextOrder;

    private final int charges;
    private final float chargesPerPower;
    private final int maxCharges;
    private final int lifetimeSeconds;
    private final int cooldownTicks;
    private final int maxSigils;
    private final float reach;
    private final Optional<Holder<SoundEvent>> sound;

    public SlothfulSigilDelivery(int charges, float chargesPerPower, int maxCharges, int lifetimeSeconds, int cooldownTicks,
                                 int maxSigils, float reach, Optional<Holder<SoundEvent>> sound) {
        this.charges = charges;
        this.chargesPerPower = chargesPerPower;
        this.maxCharges = maxCharges;
        this.lifetimeSeconds = lifetimeSeconds;
        this.cooldownTicks = cooldownTicks;
        this.maxSigils = maxSigils;
        this.reach = reach;
        this.sound = sound;
    }

    @Override
    public SpellBehaviorType<?> type() {
        return FMSpellBehaviors.SLOTHFUL_SIGIL.get();
    }

    @Override
    public void execute(CastContext ctx, List<SpellTarget> targets) {
        LivingEntity caster = ctx.caster();
        ServerLevel level = ctx.level();
        if (caster == null || !ctx.hasNext() || targets.isEmpty()) {
            return;
        }
        SpellTarget target = targets.get(0);
        BlockPos pos = FMSpell.block(ctx, target, reach).map(BlockHitResult::getBlockPos)
                .orElseGet(() -> target.entity().filter(e -> e != caster).map(e -> e.blockPosition().below()).orElse(null));
        if (pos == null || level.getBlockState(pos).isAir()) {
            level.sendParticles(ParticleTypes.SMOKE, caster.getX(), caster.getEyeY(), caster.getZ(), 6, 0.2, 0.2, 0.2, 0.02);
            return;
        }
        int count = Math.min(maxCharges, Math.max(1, charges + Math.round(chargesPerPower * ctx.power())));
        List<Sigil> list = SIGILS.computeIfAbsent(level.dimension(), k -> new ArrayList<>());
        list.removeIf(s -> s.pos.equals(pos));
        long now = level.getGameTime();
        List<Sigil> own = SIGILS.values().stream().flatMap(List::stream)
                .filter(s -> s.caster.equals(caster.getUUID()) && s.expires >= now && s.charges > 0)
                .sorted(java.util.Comparator.comparingLong(s -> s.order)).toList();
        for (int n = 0; n <= own.size() - maxSigils; n++) {
            Sigil oldest = own.get(n);
            SIGILS.values().forEach(runes -> runes.remove(oldest));
        }
        list.add(new Sigil(pos.immutable(), ctx.continuation(), caster.getUUID(), now + lifetimeSeconds * 20L,
                nextOrder++, cooldownTicks, count, sound));
        level.sendParticles(ParticleTypes.ENCHANT, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 20, 0.4, 0.05, 0.4, 0.3);
        FMSpell.play(ctx, sound, pos.getCenter(), 0.6F, 0.5F);
    }

    static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        List<Sigil> list = SIGILS.get(level.dimension());
        if (list == null || list.isEmpty()) {
            return;
        }
        long now = level.getGameTime();
        List<Runnable> pending = new ArrayList<>();
        for (Iterator<Sigil> it = list.iterator(); it.hasNext(); ) {
            Sigil sigil = it.next();
            if (now > sigil.expires || sigil.charges <= 0) {
                it.remove();
                continue;
            }
            if (now % 5 != 0 || !level.isLoaded(sigil.pos)) {
                continue;
            }
            if (level.getBlockState(sigil.pos).isAir()) {
                it.remove();
                continue;
            }
            if (now < sigil.readyAt) {
                continue;
            }
            if (now % 40 == 0) {
                level.sendParticles(ParticleTypes.ENCHANT, sigil.pos.getX() + 0.5, sigil.pos.getY() + 1.1, sigil.pos.getZ() + 0.5,
                        3, 0.3, 0.02, 0.3, 0.1);
            }
            AABB top = new AABB(sigil.pos.above()).setMaxY(sigil.pos.getY() + 1.5);
            Entity owner = level.getEntity(sigil.caster);
            LivingEntity stepper = level.getEntitiesOfClass(LivingEntity.class, top,
                    e -> e.isAlive() && !e.isSpectator() && !(e instanceof ArmorStand) && !e.getUUID().equals(sigil.caster)
                            && (owner == null || !owner.isAlliedTo(e) && !(e instanceof OwnableEntity pet && pet.getOwner() == owner))
                            && e.onGround()).stream()
                    .findFirst().orElse(null);
            if (stepper == null) {
                continue;
            }
            sigil.charges--;
            sigil.readyAt = now + sigil.cooldown;
            if (sigil.charges <= 0) {
                it.remove();
            }
            sigil.sound.ifPresent(s -> level.playSound(null, sigil.pos, s.value(), SoundSource.PLAYERS, 0.8F, 0.6F));
            level.sendParticles(ParticleTypes.WITCH, stepper.getX(), stepper.getY(0.2), stepper.getZ(), 12, 0.3, 0.2, 0.3, 0.05);
            final LivingEntity victim = stepper;
            pending.add(() -> Spells.resume(level, sigil.rest, List.of(SpellTarget.entity(victim, victim.getLookAngle()))));
        }
        // Resumed spells run after the loop so a spell that lays a new rune can't change the list mid-walk.
        pending.forEach(Runnable::run);
    }

    static void onStopping(ServerStoppingEvent event) {
        SIGILS.clear();
        nextOrder = 0;
    }
}
