package com.forsakenmagic.loot;

import com.leclowndu93150.thaumaturge.api.spell.Spell;
import com.leclowndu93150.thaumaturge.api.spell.SpellNode;
import com.leclowndu93150.thaumaturge.api.spell.Spells;
import com.leclowndu93150.thaumaturge.api.spell.part.SpellPart;
import com.leclowndu93150.thaumaturge.content.casters.SocketedFocus;
import com.leclowndu93150.thaumaturge.registry.TTDataComponents;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemConditionType;
import net.neoforged.neoforge.common.util.FakePlayer;

/**
 * FM onLivingDrops, the wrath and greed rolls: {@code base} chances in {@code in}, plus what the killer holds. An item in
 * {@code weapon_damage} adds the attack damage it gives, each listed enchantment adds its level (only against its
 * {@code victim} type, or not against {@code not_fire_immune} creatures), and a wand adds the highest value of
 * {@code focus_setting} in its focus's spell, counted only on {@code focus_part} when one is named. With
 * {@code needs_bonus} nothing drops unless something was added; {@code hostile} asks for a monster. Fake players never count.
 */
public record WeaponOdds(int base, int in, Optional<TagKey<Item>> weaponDamage, List<Bonus> enchantments,
                         Optional<String> focusSetting, Optional<ResourceKey<SpellPart>> focusPart, boolean needsBonus,
                         boolean hostile) implements LootItemCondition {
    public record Bonus(ResourceKey<Enchantment> enchantment, int perLevel, Optional<TagKey<EntityType<?>>> victim, boolean notFireImmune) {
        static final Codec<Bonus> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResourceKey.codec(Registries.ENCHANTMENT).fieldOf("enchantment").forGetter(Bonus::enchantment),
                Codec.INT.optionalFieldOf("per_level", 1).forGetter(Bonus::perLevel),
                TagKey.hashedCodec(Registries.ENTITY_TYPE).optionalFieldOf("victim").forGetter(Bonus::victim),
                Codec.BOOL.optionalFieldOf("not_fire_immune", false).forGetter(Bonus::notFireImmune)).apply(i, Bonus::new));

        boolean fits(LivingEntity target) {
            return (victim.isEmpty() || target.getType().builtInRegistryHolder().is(victim.get())) && !(notFireImmune && target.fireImmune());
        }
    }

    public static final MapCodec<WeaponOdds> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.intRange(0, 1_000_000).fieldOf("base").forGetter(WeaponOdds::base),
            Codec.intRange(1, 1_000_000).fieldOf("in").forGetter(WeaponOdds::in),
            TagKey.hashedCodec(Registries.ITEM).optionalFieldOf("weapon_damage").forGetter(WeaponOdds::weaponDamage),
            Bonus.CODEC.listOf().optionalFieldOf("enchantments", List.of()).forGetter(WeaponOdds::enchantments),
            Codec.STRING.optionalFieldOf("focus_setting").forGetter(WeaponOdds::focusSetting),
            ResourceKey.codec(SpellPart.REGISTRY_KEY).optionalFieldOf("focus_part").forGetter(WeaponOdds::focusPart),
            Codec.BOOL.optionalFieldOf("needs_bonus", false).forGetter(WeaponOdds::needsBonus),
            Codec.BOOL.optionalFieldOf("hostile", false).forGetter(WeaponOdds::hostile)).apply(i, WeaponOdds::new));

    @Override
    public LootItemConditionType getType() {
        return FMLootModifiers.WEAPON_ODDS.get();
    }

    @Override
    public boolean test(LootContext context) {
        if (!(context.getParamOrNull(LootContextParams.THIS_ENTITY) instanceof LivingEntity victim) || hostile && !(victim instanceof Enemy)
                || !(context.getParamOrNull(LootContextParams.ATTACKING_ENTITY) instanceof LivingEntity killer) || killer instanceof FakePlayer) {
            return false;
        }
        int odds = odds(killer.getMainHandItem(), victim);
        return odds > 0 && context.getRandom().nextInt(in) < odds;
    }

    /** Chances in {@code in} for a kill of {@code victim} with {@code held}. */
    public int odds(ItemStack held, LivingEntity victim) {
        int bonus = 0;
        if (weaponDamage.isPresent() && held.is(weaponDamage.get())) {
            double damage = 0;
            for (var entry : held.getAttributeModifiers().modifiers()) {
                if (entry.attribute().is(Attributes.ATTACK_DAMAGE) && entry.modifier().operation() == AttributeModifier.Operation.ADD_VALUE) {
                    damage += entry.modifier().amount();
                }
            }
            // FM adds the material's damage + 4, which is the sword's shown damage: its modifier and the bare hand's 1.
            bonus += damage > 0 ? (int) damage + 1 : 0;
        }
        var registry = victim.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        for (Bonus b : enchantments) {
            if (b.fits(victim)) {
                bonus += registry.get(b.enchantment()).map(e -> EnchantmentHelper.getItemEnchantmentLevel(e, held)).orElse(0) * b.perLevel();
            }
        }
        if (focusSetting.isPresent()) {
            bonus += focus(held);
        }
        return bonus <= 0 && needsBonus ? 0 : base + bonus;
    }

    private int focus(ItemStack wand) {
        SocketedFocus socket = wand.get(TTDataComponents.SOCKETED_FOCUS.get());
        Spell spell = socket == null || socket.focus().isEmpty() ? null : Spells.spellOf(socket.focus());
        int best = 0;
        if (spell != null) {
            for (SpellNode node : spell.nodes()) {
                if (focusPart.isEmpty() || focusPart.get().equals(node.part())) {
                    best = Math.max(best, node.settings().getOrDefault(focusSetting.get(), 0));
                }
            }
        }
        return best;
    }
}
