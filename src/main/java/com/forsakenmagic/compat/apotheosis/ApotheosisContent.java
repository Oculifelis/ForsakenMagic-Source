package com.forsakenmagic.compat.apotheosis;

import com.forsakenmagic.ForsakenMagic;
import com.leclowndu93150.thaumaturge.api.spell.event.SpellCastEvent;
import com.leclowndu93150.thaumaturge.content.wands.ItemWand;
import dev.shadowsoffire.apotheosis.Apoth;
import dev.shadowsoffire.apotheosis.loot.LootCategory;
import dev.shadowsoffire.apotheosis.socket.SocketHelper;
import dev.shadowsoffire.apotheosis.socket.gem.GemInstance;
import dev.shadowsoffire.apotheosis.socket.gem.bonus.GemBonus;
import dev.shadowsoffire.apothic_attributes.api.ALObjects.EquipmentSlotGroups;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.RegisterEvent;

/** Only loaded when Apotheosis is present (see {@link ApotheosisCompat}). */
final class ApotheosisContent {
    static final ResourceLocation WAND = ForsakenMagic.id("wand");
    /** Sorted before every Apotheosis category (they start at 1000), so a wand never reads as a melee weapon. */
    private static final int WAND_PRIORITY = 500;
    /** No stack of gems takes more than this share off a cast's vis cost. */
    private static final float MAX_DISCOUNT = 0.9F;

    private ApotheosisContent() {
    }

    static void init(IEventBus modBus) {
        // Apotheosis is ordered before us (mods.toml), so its codec map is built; it registers its own types the same way.
        GemBonus.CODEC.register(ForsakenMagic.id("spell_power"), WandGemBonus.SpellPower.CODEC);
        GemBonus.CODEC.register(ForsakenMagic.id("vis_discount"), WandGemBonus.VisDiscount.CODEC);
        GemBonus.CODEC.register(ForsakenMagic.id("aspect_potency"), WandGemBonus.AspectPotency.CODEC);
        modBus.addListener(ApotheosisContent::onRegister);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, ApotheosisContent::onCast);
    }

    private static void onRegister(RegisterEvent event) {
        event.register(Apoth.BuiltInRegs.LOOT_CATEGORY.key(), helper -> helper.register(WAND,
                new LootCategory(stack -> stack.getItem() instanceof ItemWand, EquipmentSlotGroups.HAND, WAND_PRIORITY)));
    }

    private static ItemStack heldWand(LivingEntity entity) {
        return entity.getMainHandItem().getItem() instanceof ItemWand ? entity.getMainHandItem()
                : entity.getOffhandItem().getItem() instanceof ItemWand ? entity.getOffhandItem() : ItemStack.EMPTY;
    }

    /** Sums the socketed wand gems: power bonuses add up, discounts add up (capped), aspect bonuses need their aspect. */
    private static void onCast(SpellCastEvent.Pre event) {
        if (event.isCanceled()) {
            return;
        }
        ItemStack wand = heldWand(event.caster());
        if (wand.isEmpty()) {
            return;
        }
        List<GemInstance> gems = SocketHelper.getGems(wand).streamValidGems().toList();
        if (gems.isEmpty()) {
            return;
        }
        Set<ResourceLocation> aspects = null;
        float power = 0F;
        float discount = 0F;
        for (GemInstance inst : gems) {
            GemBonus bonus = inst.getBonus().orElse(null);
            if (bonus instanceof WandGemBonus.SpellPower b) {
                power += b.value(inst);
            } else if (bonus instanceof WandGemBonus.VisDiscount b) {
                discount += b.value(inst);
            } else if (bonus instanceof WandGemBonus.AspectPotency b) {
                if (aspects == null) {
                    Set<ResourceLocation> found = new HashSet<>();
                    event.spell().root().forEach(node -> node.aspect().ifPresent(k -> found.add(k.location())));
                    aspects = found;
                }
                if (aspects.contains(b.aspect())) {
                    power += b.value(inst);
                }
            }
        }
        if (power != 0F) {
            event.setPower(event.power() * Math.max(0F, 1F + power));
        }
        if (discount > 0F) {
            event.setVisCost(event.visCost() * (1F - Math.min(MAX_DISCOUNT, discount)));
        }
    }
}
