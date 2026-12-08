package com.forsakenmagic.spell;

import com.leclowndu93150.thaumaturge.api.spell.SpellNode;
import com.leclowndu93150.thaumaturge.api.spell.behavior.SpellBehavior;
import com.leclowndu93150.thaumaturge.api.spell.event.SpellCastEvent;
import com.leclowndu93150.thaumaturge.api.spell.part.SpellPart;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/** Cast and death hooks for the parts that act outside a spell's own run: Vice Brand, Blood Price and Warp Surge. */
public final class SpellParts {
    private SpellParts() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, BloodPriceModifier::onPre);
        NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, SpellParts::onPost);
        NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, ViceBrandEffect::onDeath);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, InscriptionCosts::onInscribe);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, EchoOfEnvyEffect::onPre);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, EchoOfEnvyEffect::onEffect);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, FeastModifier::onEffect);
        NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, FeastModifier::onDamage);
        NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, SlothfulSigilDelivery::onLevelTick);
        NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, SlothfulSigilDelivery::onStopping);
    }

    private static void onPost(SpellCastEvent.Post event) {
        BloodPriceModifier.onPost(event);
        WarpSurgeModifier.onPost(event);
        FeastModifier.onPost(event);
        EchoOfEnvyEffect.onPost(event);
        RotbaneModifier.onPost(event);
        TomeBindingModifier.onPost(event);
    }

    /** The behaviour of a spell node's part, or null when the part is unknown. */
    static SpellBehavior behavior(ServerLevel level, SpellNode node) {
        return level.registryAccess().lookup(SpellPart.REGISTRY_KEY)
                .flatMap(registry -> registry.getOptional(node.part()))
                .map(SpellPart::behavior)
                .orElse(null);
    }
}
