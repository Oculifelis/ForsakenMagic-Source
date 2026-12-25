package com.forsakenmagic.spell;

import com.forsakenmagic.wand.PartRules;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.spell.behavior.AbstractEffectBehavior;
import com.leclowndu93150.thaumaturge.api.spell.behavior.SpellBehaviorType;
import com.leclowndu93150.thaumaturge.api.spell.cast.CastContext;
import com.leclowndu93150.thaumaturge.api.spell.cast.SpellTarget;
import com.leclowndu93150.thaumaturge.content.wands.ItemWand;
import com.leclowndu93150.thaumaturge.content.wands.WandVisHelper;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.lang.ref.WeakReference;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/**
 * Vice Brand: marks the creature reached for {@code seconds + seconds_per_power * power} seconds (at most
 * {@code max_seconds}). The brand takes the first sin in {@code sins} whose {@code sources} tag holds the creature. When
 * the caster kills a branded creature, it rolls that sin's {@code shard} loot table (with {@code shard_chance}) and puts
 * {@code vis} vis of the sin's {@code primal} into the wand the caster holds, never past capacity. A creature of no sin
 * is still branded, so Possession can use it, but yields nothing. The last creature a caster branded is the one
 * Possession casts from.
 */
public final class ViceBrandEffect extends AbstractEffectBehavior {
    /** One row of the sin table: which creatures belong to the sin, the shard they give and the matching primal. */
    public record Sin(TagKey<EntityType<?>> sources, ResourceKey<LootTable> shard, ResourceKey<IAspect> primal) {
        public static final Codec<Sin> CODEC = RecordCodecBuilder.create(i -> i.group(
                TagKey.codec(Registries.ENTITY_TYPE).fieldOf("sources").forGetter(Sin::sources),
                ResourceKey.codec(Registries.LOOT_TABLE).fieldOf("shard").forGetter(Sin::shard),
                ResourceKey.codec(IAspect.REGISTRY_KEY).fieldOf("primal").forGetter(Sin::primal)).apply(i, Sin::new));
    }

    public static final MapCodec<ViceBrandEffect> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.intRange(1, 3600).optionalFieldOf("seconds", 30).forGetter(e -> e.seconds),
            Codec.intRange(0, 3600).optionalFieldOf("seconds_per_power", 30).forGetter(e -> e.perPower),
            Codec.intRange(1, 3600).optionalFieldOf("max_seconds", 300).forGetter(e -> e.maxSeconds),
            Codec.floatRange(0, 1).optionalFieldOf("shard_chance", 1.0F).forGetter(e -> e.shardChance),
            Codec.intRange(0, 100).optionalFieldOf("vis", 2).forGetter(e -> e.vis),
            Codec.BOOL.optionalFieldOf("glowing", true).forGetter(e -> e.glowing),
            Codec.floatRange(1, 64).optionalFieldOf("reach", 16.0F).forGetter(e -> e.reach),
            Sin.CODEC.listOf().optionalFieldOf("sins", List.of()).forGetter(e -> e.sins),
            FMSpell.SOUND.optionalFieldOf("sound").forGetter(e -> e.sound)).apply(i, ViceBrandEffect::new));

    private record Brand(ViceBrandEffect from, Sin sin, UUID caster, long until) {
    }

    private static final Map<LivingEntity, Brand> BRANDS = new WeakHashMap<>();
    private static final Map<UUID, WeakReference<LivingEntity>> LAST = new HashMap<>();

    private static long nextCleanup;

    private final int seconds;
    private final int perPower;
    private final int maxSeconds;
    private final float shardChance;
    private final int vis;
    private final boolean glowing;
    private final float reach;
    private final List<Sin> sins;
    private final Optional<Holder<SoundEvent>> sound;

    public ViceBrandEffect(int seconds, int perPower, int maxSeconds, float shardChance, int vis, boolean glowing, float reach,
                           List<Sin> sins, Optional<Holder<SoundEvent>> sound) {
        this.seconds = seconds;
        this.perPower = perPower;
        this.maxSeconds = maxSeconds;
        this.shardChance = shardChance;
        this.vis = vis;
        this.glowing = glowing;
        this.reach = reach;
        this.sins = sins;
        this.sound = sound;
    }

    @Override
    public SpellBehaviorType<?> type() {
        return FMSpellBehaviors.VICE_BRAND.get();
    }

    @Override
    protected void apply(CastContext ctx, SpellTarget target, float power, int index) {
        LivingEntity victim = FMSpell.victim(ctx, target, reach).orElse(null);
        LivingEntity caster = ctx.caster();
        if (victim == null || caster == null || victim == caster || !FMSpell.claim(ctx, target, victim)) {
            return;
        }
        Sin sin = null;
        for (Sin s : sins) {
            if (victim.getType().builtInRegistryHolder().is(s.sources())) {
                sin = s;
                break;
            }
        }
        int time = Math.min(maxSeconds, seconds + Math.round(perPower * Math.max(0, power))) * 20;
        BRANDS.put(victim, new Brand(this, sin, caster.getUUID(), ctx.level().getGameTime() + time));
        LAST.put(caster.getUUID(), new WeakReference<>(victim));
        if (glowing) {
            victim.addEffect(new MobEffectInstance(MobEffects.GLOWING, time, 0, false, false), caster);
        }
        ctx.level().sendParticles(ParticleTypes.WITCH, victim.getX(), victim.getY(0.6), victim.getZ(), 12, 0.3, 0.4, 0.3, 0.05);
        FMSpell.play(ctx, sound, victim.position(), 0.8F, 0.8F);
    }

    static void clean(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event) {
        long now = event.getServer().overworld().getGameTime();
        if (now < nextCleanup) {
            return;
        }
        nextCleanup = now + 200;
        LAST.entrySet().removeIf(entry -> {
            LivingEntity host = entry.getValue().get();
            Brand brand = host == null ? null : BRANDS.get(host);
            return brand == null || !host.isAlive() || brand.until() < host.level().getGameTime()
                    || !brand.caster().equals(entry.getKey());
        });
    }

    static void clear(net.neoforged.neoforge.event.server.ServerStoppingEvent event) {
        LAST.clear();
        BRANDS.clear();
        nextCleanup = 0;
    }

    /** The creature this caster branded last, while the brand holds, it lives in this level and is within {@code range}. */
    static Optional<LivingEntity> marked(LivingEntity caster, ServerLevel level, double range) {
        WeakReference<LivingEntity> ref = LAST.get(caster.getUUID());
        LivingEntity host = ref == null ? null : ref.get();
        if (host == null || !host.isAlive() || host.level() != level || host.distanceToSqr(caster) > range * range) {
            return Optional.empty();
        }
        Brand brand = BRANDS.get(host);
        if (brand == null || brand.until() < level.getGameTime() || !brand.caster().equals(caster.getUUID())) {
            return Optional.empty();
        }
        return Optional.of(host);
    }

    /** A branded creature killed by the one who branded it gives its sin's shard and a little matching vis. */
    static void onDeath(LivingDeathEvent event) {
        LivingEntity dead = event.getEntity();
        if (!(dead.level() instanceof ServerLevel level)) {
            return;
        }
        Brand brand = BRANDS.remove(dead);
        if (brand == null || brand.sin() == null || brand.until() < level.getGameTime()
                || !(event.getSource().getEntity() instanceof LivingEntity killer) || !killer.getUUID().equals(brand.caster())) {
            return;
        }
        ViceBrandEffect from = brand.from();
        boolean off = brand.sin().shard().identifier().getPath().contains("lust") && !com.forsakenmagic.compat.FMCompat.feature("lust");
        if (!off && level.getRandom().nextFloat() < from.shardChance) {
            LootTable table = level.getServer().reloadableRegistries().getLootTable(brand.sin().shard());
            LootParams params = new LootParams.Builder(level)
                    .withParameter(LootContextParams.THIS_ENTITY, dead)
                    .withParameter(LootContextParams.ORIGIN, dead.position())
                    .withParameter(LootContextParams.DAMAGE_SOURCE, event.getSource())
                    .create(LootContextParamSets.ENTITY);
            for (ItemStack stack : table.getRandomItems(params)) {
                dead.spawnAtLocation(level, stack);
            }
        }
        if (from.vis > 0 && killer instanceof Player player) {
            ItemStack wand = heldWand(player);
            ResourceKey<IAspect> primal = brand.sin().primal();
            if (!wand.isEmpty() && PartRules.rod(wand).aspects().contains(primal)) {
                int room = WandVisHelper.capacityOf(wand) - WandVisHelper.storedIn(wand, primal);
                if (room > 0) {
                    WandVisHelper.topUpCentivis(wand, primal, Math.min(from.vis * 100, room), true);
                }
            }
        }
    }

    private static ItemStack heldWand(Player player) {
        if (player.getMainHandItem().getItem() instanceof ItemWand) {
            return player.getMainHandItem();
        }
        return player.getOffhandItem().getItem() instanceof ItemWand ? player.getOffhandItem() : ItemStack.EMPTY;
    }
}
