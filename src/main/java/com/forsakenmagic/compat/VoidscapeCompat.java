package com.forsakenmagic.compat;

import com.forsakenmagic.ForsakenMagic;
import com.forsakenmagic.spell.TomeBindingModifier;
import java.lang.reflect.Method;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Voidscape links (new on 1.21.1 in 0.19, same as 26.1.2). Voidscape is only on the run classpath, so its player meters
 * (the {@code voidscape:insanity} attachment, Infusion and Paranoia, 0 to 600 each) are read and written by name at run
 * time. Everything here is quiet without Voidscape: the meters read 0 and the voidic damage type falls back to magic.
 * <ul>
 *   <li>Void Bargain (spell effect) trades Infusion for temporary warp and back.</li>
 *   <li>Titanite caps cost less vis the higher the caster's Paranoia (event/WandBonusEvents).</li>
 *   <li>Ichor caps strike with a voidic hit and Voidscape's Ichor (cap_rules hit effect {@code void}).</li>
 *   <li>Tome binding (spell modifier) turns a spell's damage voidic; its listeners live in {@link TomeBindingModifier}.</li>
 * </ul>
 */
public final class VoidscapeCompat {
    public static final String MODID = "voidscape";
    /** The top of both Voidscape meters. */
    public static final float MAX_METER = 600.0F;

    private static final ResourceLocation INSANITY = ResourceLocation.fromNamespaceAndPath(MODID, "insanity");
    public static final ResourceKey<DamageType> VOIDIC = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(MODID, "voidic"));

    private static boolean looked;
    private static AttachmentType<?> insanityType;
    private static Method getInfusion;
    private static Method setInfusion;
    private static Method getParanoia;

    private VoidscapeCompat() {
    }

    public static boolean loaded() {
        return FMCompat.enabled(MODID);
    }

    public static void register() {
        if (!loaded()) {
            return;
        }
        NeoForge.EVENT_BUS.addListener(TomeBindingModifier::onSpellEffect);
        NeoForge.EVENT_BUS.addListener(TomeBindingModifier::onIncomingDamage);
    }

    private static synchronized boolean lookUp() {
        if (looked) {
            return insanityType != null;
        }
        looked = true;
        if (!loaded()) {
            return false;
        }
        try {
            AttachmentType<?> type = NeoForgeRegistries.ATTACHMENT_TYPES.get(INSANITY);
            if (type == null) {
                return false;
            }
            Class<?> insanity = Class.forName("tamaized.voidscape.data.Insanity");
            getInfusion = insanity.getMethod("getInfusion");
            setInfusion = insanity.getMethod("setInfusion", float.class);
            getParanoia = insanity.getMethod("getParanoia");
            insanityType = type;
            return true;
        } catch (ReflectiveOperationException | RuntimeException e) {
            ForsakenMagic.LOG.warn("Voidscape meters not found, Voidscape links that read them stay idle", e);
            return false;
        }
    }

    private static Object insanity(Player player) {
        if (!lookUp() || !player.hasData(insanityType)) {
            return null;
        }
        return player.getData(insanityType);
    }

    private static float read(Player player, Method getter) {
        Object data = insanity(player);
        if (data == null) {
            return 0;
        }
        try {
            return ((Number) getter.invoke(data)).floatValue();
        } catch (ReflectiveOperationException | RuntimeException e) {
            return 0;
        }
    }

    /** The player's Voidscape Infusion, 0 to 600; 0 without Voidscape. */
    public static float infusion(Player player) {
        return read(player, getInfusion);
    }

    /** The player's Voidscape Paranoia, 0 to 600; 0 without Voidscape. */
    public static float paranoia(Player player) {
        return read(player, getParanoia);
    }

    /** Sets the player's Infusion (Voidscape clamps and syncs it). False when the meter can't be reached. */
    public static boolean setInfusion(Player player, float value) {
        if (!lookUp()) {
            return false;
        }
        Object data = player.getData(insanityType);
        try {
            setInfusion.invoke(data, value);
            return true;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return false;
        }
    }

    /** Voidscape's voidic damage from this attacker, or plain magic damage when the type isn't there. */
    public static DamageSource voidicSource(ServerLevel level, Entity attacker) {
        return hasVoidic(level) ? level.damageSources().source(VOIDIC, attacker) : level.damageSources().indirectMagic(attacker, attacker);
    }

    public static boolean hasVoidic(ServerLevel level) {
        return level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolder(VOIDIC).isPresent();
    }
}
