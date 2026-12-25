package com.forsakenmagic.spell;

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
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.neoforged.neoforge.common.Tags;

/**
 * Covet (new, 0.17): pulls something the target owns into the caster's inventory. A creature gives up what it holds in
 * its hands; one with empty hands gives one random stack from its own drops instead, once per creature (bosses never
 * give drops this way). Each try succeeds at {@code chance} plus {@code chance_per_power} per power. A player target
 * gives up a single item from the main hand at {@code player_chance}, and only where the caster could hurt that player.
 * What the caster can't carry drops at the caster's feet.
 */
public final class CovetEffect extends AbstractEffectBehavior {
    /** Entity tag for a creature that already gave a drop to Covet. */
    public static final String COVETED = "forsakenmagic.coveted";

    public static final MapCodec<CovetEffect> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.floatRange(0, 1).optionalFieldOf("chance", 0.4F).forGetter(e -> e.chance),
            Codec.floatRange(0, 1).optionalFieldOf("chance_per_power", 0.1F).forGetter(e -> e.chancePerPower),
            Codec.floatRange(0, 1).optionalFieldOf("player_chance", 0.05F).forGetter(e -> e.playerChance),
            Codec.BOOL.optionalFieldOf("drops", true).forGetter(e -> e.drops),
            Codec.floatRange(1, 64).optionalFieldOf("reach", 16.0F).forGetter(e -> e.reach),
            FMSpell.SOUND.optionalFieldOf("sound").forGetter(e -> e.sound)).apply(i, CovetEffect::new));

    private final float chance;
    private final float chancePerPower;
    private final float playerChance;
    private final boolean drops;
    private final float reach;
    private final Optional<Holder<SoundEvent>> sound;

    public CovetEffect(float chance, float chancePerPower, float playerChance, boolean drops, float reach,
                       Optional<Holder<SoundEvent>> sound) {
        this.chance = chance;
        this.chancePerPower = chancePerPower;
        this.playerChance = playerChance;
        this.drops = drops;
        this.reach = reach;
        this.sound = sound;
    }

    @Override
    public SpellBehaviorType<?> type() {
        return FMSpellBehaviors.COVET.get();
    }

    @Override
    protected void apply(CastContext ctx, SpellTarget target, float power, int index) {
        LivingEntity caster = ctx.caster();
        ServerLevel level = ctx.level();
        LivingEntity victim = FMSpell.victim(ctx, target, reach).orElse(null);
        if (caster == null || victim == null || victim == caster || victim instanceof ArmorStand || ctx.isAlly(victim) || !FMSpell.claim(ctx, target, victim)) {
            return;
        }
        ItemStack taken;
        if (victim instanceof Player player) {
            if (caster instanceof Player thief && !thief.canHarmPlayer(player) || ctx.random().nextFloat() >= playerChance
                    || player.getMainHandItem().isEmpty()) {
                return;
            }
            taken = player.getMainHandItem().split(1);
        } else {
            if (ctx.random().nextFloat() >= Math.min(1.0F, chance + chancePerPower * power)) {
                return;
            }
            taken = takeHeld(victim);
            if (taken.isEmpty() && drops && !victim.getType().builtInRegistryHolder().is(Tags.EntityTypes.BOSSES)
                    && victim.addTag(COVETED)) {
                taken = rollDrop(ctx, level, caster, victim);
            }
        }
        if (taken.isEmpty()) {
            return;
        }
        if (caster instanceof Player thief) {
            thief.getInventory().placeItemBackInInventory(taken);
        } else {
            caster.spawnAtLocation(level, taken);
        }
        level.sendParticles(ParticleTypes.ENCHANT, victim.getX(), victim.getY(0.6), victim.getZ(), 16, 0.3, 0.4, 0.3, 0.6);
        FMSpell.play(ctx, sound, caster.position(), 0.8F, 1.3F);
    }

    private static ItemStack takeHeld(LivingEntity victim) {
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack held = victim.getItemInHand(hand);
            if (!held.isEmpty()) {
                victim.setItemInHand(hand, ItemStack.EMPTY);
                return held;
            }
        }
        return ItemStack.EMPTY;
    }

    private static ItemStack rollDrop(CastContext ctx, ServerLevel level, LivingEntity caster, LivingEntity victim) {
        ResourceKey<LootTable> key = victim.getLootTable().orElse(null);
        if (key == null) {
            return ItemStack.EMPTY;
        }
        LootTable table = level.getServer().reloadableRegistries().getLootTable(key);
        LootParams.Builder builder = new LootParams.Builder(level)
                .withParameter(LootContextParams.THIS_ENTITY, victim)
                .withParameter(LootContextParams.ORIGIN, victim.position())
                .withParameter(LootContextParams.DAMAGE_SOURCE, FMSpell.magic(ctx))
                .withOptionalParameter(LootContextParams.ATTACKING_ENTITY, caster);
        if (caster instanceof Player player) {
            builder.withOptionalParameter(LootContextParams.LAST_DAMAGE_PLAYER, player);
        }
        List<ItemStack> stacks = table.getRandomItems(builder.create(LootContextParamSets.ENTITY));
        stacks.removeIf(ItemStack::isEmpty);
        return stacks.isEmpty() ? ItemStack.EMPTY : stacks.get(ctx.random().nextInt(stacks.size()));
    }
}
