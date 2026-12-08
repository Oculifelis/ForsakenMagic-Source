package com.forsakenmagic.compat;

import com.forsakenmagic.ForsakenMagic;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.neoforged.fml.ModList;

/**
 * Malum soul ward and spirit data. Safe to call without Malum: every call checks first, and only {@link Impl} touches
 * Malum classes.
 *
 * <p>Kills by Forsaken spells already drop a creature's own spirits through the data tag
 * {@code data/malum/tags/damage_type/can_soul_shatter.json}; nothing here is needed for that.
 */
public final class MalumCompat {
    public static final String MODID = "malum";
    private static final ResourceLocation CAP_WARD = ForsakenMagic.id("soul_stained_cap_ward");
    private static Boolean loaded;

    private MalumCompat() {
    }

    public static boolean loaded() {
        if (loaded == null) {
            loaded = ModList.get().isLoaded(MODID);
        }
        return loaded;
    }

    /** True when Malum knows which spirits this creature holds, so a soul-shattering kill drops them. */
    public static boolean hasSpirits(LivingEntity entity) {
        return loaded() && Impl.hasSpirits(entity);
    }

    /** Gives the entity up to {@code amount} soul ward, never past its soul ward capacity. */
    public static void ward(LivingEntity entity, double amount) {
        if (loaded() && amount > 0) {
            Impl.ward(entity, amount);
        }
    }

    /**
     * Keeps a transient soul ward capacity bonus of {@code capacity} on the entity, or removes it when {@code capacity}
     * is zero.
     */
    public static void capacityBonus(LivingEntity entity, double capacity) {
        if (loaded()) {
            Impl.capacityBonus(entity, capacity);
        }
    }

    private static final class Impl {
        static boolean hasSpirits(LivingEntity entity) {
            return com.sammy.malum.core.systems.spirit.EntitySpiritDropData.getSpiritData(entity).isPresent();
        }

        static void ward(LivingEntity entity, double amount) {
            AttributeInstance capacity = entity.getAttribute(com.sammy.malum.registry.common.MalumAttributes.SOUL_WARD_CAPACITY);
            if (capacity == null) {
                return;
            }
            com.sammy.malum.common.data.attachment.SoulWardData data =
                    entity.getData(com.sammy.malum.registry.common.MalumAttachmentTypes.SOUL_WARD);
            double room = capacity.getValue() - data.getSoulWard();
            if (room > 0) {
                data.addSoulWard(Math.min(room, amount));
            }
        }

        static void capacityBonus(LivingEntity entity, double amount) {
            AttributeInstance capacity = entity.getAttribute(com.sammy.malum.registry.common.MalumAttributes.SOUL_WARD_CAPACITY);
            if (capacity == null) {
                return;
            }
            if (amount > 0) {
                capacity.addOrUpdateTransientModifier(new AttributeModifier(CAP_WARD, amount, AttributeModifier.Operation.ADD_VALUE));
            } else if (capacity.hasModifier(CAP_WARD)) {
                capacity.removeModifier(CAP_WARD);
            }
        }
    }
}
