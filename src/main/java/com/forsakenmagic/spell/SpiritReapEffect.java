package com.forsakenmagic.spell;

import com.forsakenmagic.compat.MalumCompat;
import com.leclowndu93150.thaumaturge.api.spell.behavior.AbstractEffectBehavior;
import com.leclowndu93150.thaumaturge.api.spell.behavior.SpellBehaviorType;
import com.leclowndu93150.thaumaturge.api.spell.cast.CastContext;
import com.leclowndu93150.thaumaturge.api.spell.cast.SpellTarget;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Spirit Reap (with Malum): {@code damage + damage_per_power * power} magic damage. Its damage shatters souls
 * (data/malum/tags/damage_type/can_soul_shatter.json), so a creature it kills drops its own Malum spirits. Only a
 * creature Malum has no spirit data for falls back to the {@code drops} list: each drop names an item id, a count range,
 * a chance and whether only hostile creatures give it. Ids that are not installed are skipped. The spell part file only
 * loads when Malum is installed.
 */
public final class SpiritReapEffect extends AbstractEffectBehavior {
    public record Drop(ResourceLocation item, int min, int max, float chance, boolean hostileOnly) {
        static final Codec<Drop> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResourceLocation.CODEC.fieldOf("item").forGetter(Drop::item),
                Codec.intRange(0, 64).optionalFieldOf("min", 1).forGetter(Drop::min),
                Codec.intRange(0, 64).optionalFieldOf("max", 1).forGetter(Drop::max),
                Codec.floatRange(0, 1).optionalFieldOf("chance", 1.0F).forGetter(Drop::chance),
                Codec.BOOL.optionalFieldOf("hostile_only", false).forGetter(Drop::hostileOnly)).apply(i, Drop::new));
    }

    public static final MapCodec<SpiritReapEffect> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.floatRange(0, 100).optionalFieldOf("damage", 3.0F).forGetter(e -> e.damage),
            Codec.floatRange(0, 100).optionalFieldOf("damage_per_power", 1.5F).forGetter(e -> e.perPower),
            Drop.CODEC.listOf().optionalFieldOf("drops", List.of()).forGetter(e -> e.drops),
            Codec.floatRange(1, 64).optionalFieldOf("reach", 16.0F).forGetter(e -> e.reach),
            FMSpell.SOUND.optionalFieldOf("sound").forGetter(e -> e.sound)).apply(i, SpiritReapEffect::new));

    private final float damage;
    private final float perPower;
    private final List<Drop> drops;
    private final float reach;
    private final Optional<Holder<SoundEvent>> sound;

    public SpiritReapEffect(float damage, float perPower, List<Drop> drops, float reach, Optional<Holder<SoundEvent>> sound) {
        this.damage = damage;
        this.perPower = perPower;
        this.drops = drops;
        this.reach = reach;
        this.sound = sound;
    }

    @Override
    public SpellBehaviorType<?> type() {
        return FMSpellBehaviors.SPIRIT_REAP.get();
    }

    @Override
    protected void apply(CastContext ctx, SpellTarget target, float power, int index) {
        LivingEntity victim = FMSpell.victim(ctx, target, reach).orElse(null);
        if (victim == null || victim == ctx.caster() || !FMSpell.claim(ctx, target, victim)) {
            return;
        }
        boolean wasAlive = victim.isAlive();
        boolean ownSpirits = MalumCompat.hasSpirits(victim);
        victim.hurt(FMSpell.shadow(ctx), damage + perPower * power);
        if (!wasAlive || victim.isAlive() || victim instanceof Player) {
            return;
        }
        boolean hostile = victim instanceof Enemy;
        for (Drop drop : ownSpirits ? List.<Drop>of() : drops) {
            if ((drop.hostileOnly() && !hostile) || ctx.random().nextFloat() >= drop.chance()) {
                continue;
            }
            Optional<Item> item = BuiltInRegistries.ITEM.getOptional(drop.item());
            int n = drop.min() + (drop.max() > drop.min() ? ctx.random().nextInt(drop.max() - drop.min() + 1) : 0);
            if (item.isEmpty() || n <= 0) {
                continue;
            }
            ctx.level().addFreshEntity(new ItemEntity(ctx.level(), victim.getX(), victim.getY(0.5), victim.getZ(), new ItemStack(item.get(), n)));
        }
        FMSpell.play(ctx, sound, victim.position(), 1.0F, 0.6F);
    }
}
