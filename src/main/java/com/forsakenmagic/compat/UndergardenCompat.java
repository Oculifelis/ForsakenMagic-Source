package com.forsakenmagic.compat;

import com.forsakenmagic.FMComponents;
import com.forsakenmagic.FMRegistry;
import com.forsakenmagic.ForsakenMagic;
import com.forsakenmagic.data.FMTuning;
import com.forsakenmagic.spell.RotbaneModifier;
import com.leclowndu93150.thaumaturge.api.spell.event.SpellCastEvent;
import com.leclowndu93150.thaumaturge.api.spell.event.SpellEffectEvent;
import com.leclowndu93150.thaumaturge.content.wands.ItemWand;
import com.leclowndu93150.thaumaturge.content.wands.WandVisHelper;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Undergarden links (new, 0.17). No Undergarden class is needed: everything keys on Forsaken Magic's own parts, on tags
 * and on registry ids looked up at run time; the listeners only exist when the Undergarden is loaded.
 * <ul>
 *   <li>Utheric rot: a grongle-cored wand cast with an Utheric Shard ({@code #forsakenmagic:utheric_fuel}) in the off
 *   hand eats it for Utheric charges. Each charged cast costs the caster a little health, and for a few seconds its
 *   spells give the creatures they touch Virulence.</li>
 *   <li>Rotbane: spell parts after a Rotbane modifier hit {@code #undergarden:rotspawn} much harder (the multiplier rides
 *   in the spell state, see {@link RotbaneModifier}).</li>
 * </ul>
 * Froststeel caps need nothing here; their chill is a cap_rules hit effect.
 */
public final class UndergardenCompat {
    public static final String MODID = "undergarden";

    public static final TagKey<Item> UTHERIC_FUEL = TagKey.create(Registries.ITEM, ForsakenMagic.id("utheric_fuel"));
    public static final TagKey<EntityType<?>> ROTSPAWN = TagKey.create(Registries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(MODID, "rotspawn"));
    private static final ResourceLocation VIRULENCE = ResourceLocation.fromNamespaceAndPath(MODID, "virulence");

    private UndergardenCompat() {
    }

    public static boolean loaded() {
        return ModList.get().isLoaded(MODID);
    }

    public static void register() {
        if (!loaded()) {
            return;
        }
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, UndergardenCompat::onCast);
        NeoForge.EVENT_BUS.addListener(UndergardenCompat::onSpellEffect);
        NeoForge.EVENT_BUS.addListener(UndergardenCompat::onIncomingDamage);
    }

    private static ItemStack heldWand(LivingEntity entity) {
        return entity.getMainHandItem().getItem() instanceof ItemWand ? entity.getMainHandItem()
                : entity.getOffhandItem().getItem() instanceof ItemWand ? entity.getOffhandItem() : ItemStack.EMPTY;
    }

    // ---- Utheric rot ----

    /** Game tick until which a caster's spells rot what they touch. */
    private static final Map<UUID, Long> ROTTING = new HashMap<>();

    private static void onCast(SpellCastEvent.Pre event) {
        if (event.isCanceled() || !(event.caster() instanceof Player player) || !(player.level() instanceof ServerLevel level)) {
            return;
        }
        ItemStack wand = heldWand(player);
        if (wand.isEmpty() || WandVisHelper.getParts(wand).rod() != FMRegistry.ROD_GRONGLE.get()) {
            return;
        }
        int charges = wand.getOrDefault(FMComponents.UTHERIC_CHARGE.get(), 0);
        if (charges <= 0) {
            ItemStack shard = player.getOffhandItem();
            if (shard.isEmpty() || !shard.is(UTHERIC_FUEL)) {
                ROTTING.remove(player.getUUID());
                return;
            }
            if (!player.getAbilities().instabuild) {
                shard.shrink(1);
            }
            charges = (int) FMTuning.get("utheric_rot.charges_per_shard");
            player.displayClientMessage(Component.translatable("message.forsakenmagic.utheric_rot.charged", charges), true);
            if (charges <= 0) {
                return;
            }
        }
        wand.set(FMComponents.UTHERIC_CHARGE.get(), charges - 1);
        ROTTING.put(player.getUUID(), level.getGameTime() + (long) FMTuning.get("utheric_rot.window_ticks"));
        float cost = (float) FMTuning.get("utheric_rot.caster_damage");
        if (cost > 0) {
            player.hurt(level.damageSources().magic(), cost);
        }
        level.sendParticles(ParticleTypes.SPORE_BLOSSOM_AIR, player.getX(), player.getY(0.6), player.getZ(), 6, 0.3, 0.3, 0.3, 0.0);
    }

    // ---- per target: Utheric rot and Rotbane ----

    private record RotbaneMark(UUID caster, long tick, float multiplier) {
    }

    private static final Map<LivingEntity, RotbaneMark> ROTBANE_MARKS = new WeakHashMap<>();

    private static void onSpellEffect(SpellEffectEvent event) {
        var ctx = event.context();
        LivingEntity caster = ctx.caster();
        if (caster == null || !(event.target().entity().orElse(null) instanceof LivingEntity victim) || victim == caster
                || ctx.isAlly(victim) || victim.isAlliedTo(caster)
                || victim instanceof OwnableEntity pet && pet.getOwner() == caster) {
            return;
        }
        ServerLevel level = ctx.level();
        float multiplier = ctx.state().get(RotbaneModifier.STAT);
        if (multiplier > 1 && victim.getType().is(ROTSPAWN)) {
            ROTBANE_MARKS.put(victim, new RotbaneMark(caster.getUUID(), level.getGameTime(), multiplier));
        }
        Long until = ROTTING.get(caster.getUUID());
        if (until != null) {
            if (level.getGameTime() > until) {
                ROTTING.remove(caster.getUUID());
            } else {
                int ticks = (int) FMTuning.get("utheric_rot.virulence_ticks");
                int amplifier = (int) FMTuning.get("utheric_rot.virulence_level");
                BuiltInRegistries.MOB_EFFECT.getHolder(VIRULENCE)
                        .ifPresent(virulence -> victim.addEffect(new MobEffectInstance(virulence, ticks, amplifier), caster));
            }
        }
    }

    /** Rotbane: the marked spell's own hit on a rotspawn creature is multiplied. */
    private static void onIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        if (!(victim.level() instanceof ServerLevel level)) {
            return;
        }
        RotbaneMark mark = ROTBANE_MARKS.get(victim);
        if (mark == null) {
            return;
        }
        if (level.getGameTime() - mark.tick() > 1) {
            ROTBANE_MARKS.remove(victim);
            return;
        }
        var attacker = event.getSource().getEntity();
        if (attacker == null || !attacker.getUUID().equals(mark.caster())) {
            return;
        }
        event.setAmount(event.getAmount() * mark.multiplier());
        level.sendParticles(ParticleTypes.END_ROD, victim.getX(), victim.getY(0.5), victim.getZ(), 8, 0.3, 0.4, 0.3, 0.02);
    }
}
