package com.forsakenmagic.wand;

import com.forsakenmagic.FMRegistry;
import com.forsakenmagic.ForsakenMagic;
import com.forsakenmagic.compat.EvilCraftCompat;
import com.forsakenmagic.compat.NeoVitaeCompat;
import com.forsakenmagic.data.FMTuning;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.wands.IWandRodOnUpdate;
import com.leclowndu93150.thaumaturge.content.wands.WandVisHelper;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * FM BloodWandUpdate: every interval each primal short of full gains one vis, paid in LP from the holder's Neo Vitae soul
 * network, or else in blood (fluid tag {@code c:blood}, EvilCraft's) from a carried container (new, 0.9.0), or else
 * with one item from {@code #forsakenmagic:blood_core_fuel} (Voidscape ichor, Undergarden blood globules, ...; new, 0.10.0),
 * which pays for the rest of that interval. When none can pay the holder pays in health instead, once per interval,
 * while they have health above the floor. Alchemical caps lower the LP price. Creative players pay nothing.
 *
 * <p>FM BloodStaffUpdate (the {@code blood_staff} numbers): only from the hotbar, four times as often, and with
 * {@code blood_staff.lethal} it keeps drinking below the floor until it kills its holder.
 *
 * <p>Fixed from the original: it charged {@code bloodvis} LP per centivis of deficit, so a nearly empty wand cost 500 LP
 * for one vis while a nearly full one cost 5. The price is now flat per vis gained.
 */
public final class BloodCore implements IWandRodOnUpdate {
    /** FM DamageSource("blooderp"): "%1$s was bled dry". Bypasses armour and protection (damage_type tags). */
    public static final ResourceKey<DamageType> BLED_DRY = ResourceKey.create(Registries.DAMAGE_TYPE,
            ForsakenMagic.id("bled_dry"));

    /** Items that pay the rest of an interval's vis (new, 0.10.0). */
    public static final TagKey<Item> FUEL = TagKey.create(Registries.ITEM, ForsakenMagic.id("blood_core_fuel"));

    private final String key;
    private final boolean staff;

    public BloodCore() {
        this("blood_core", false);
    }

    public BloodCore(String key, boolean staff) {
        this.key = key;
        this.staff = staff;
    }

    @Override
    public void onUpdate(ItemStack wand, Player player) {
        if (player.level().isClientSide() || player.tickCount % (int) FMTuning.get(key + ".interval_ticks") != 0) {
            return;
        }
        if (staff && !inHotbar(wand, player)) {
            return;
        }
        boolean alchemical = WandVisHelper.partsOf(wand).cap() == FMRegistry.CAP_ALCHEMICAL.get();
        int lp = (int) FMTuning.get(key + (alchemical ? ".alchemical_lp_per_vis" : ".lp_per_vis"));
        int max = WandVisHelper.capacityOf(wand);
        boolean fed = false;
        for (ResourceKey<IAspect> primal : PartRules.rod(wand).aspects()) {
            if (WandVisHelper.storedIn(wand, primal) >= max) {
                continue;
            }
            if (fed || player.getAbilities().instabuild || NeoVitaeCompat.syphon(player, lp)
                    || EvilCraftCompat.drain(player, (int) FMTuning.get(key + (alchemical ? ".alchemical_blood_mb_per_vis" : ".blood_mb_per_vis")))) {
                WandVisHelper.topUp(wand, primal, 1, true);
            } else if (FuelCore.takeOne(player, FUEL)) {
                fed = true;
                WandVisHelper.topUp(wand, primal, 1, true);
            } else {
                if (payInHealth(player)) {
                    WandVisHelper.topUp(wand, primal, 1, true);
                }
                return;
            }
        }
    }

    private static boolean inHotbar(ItemStack wand, Player player) {
        for (int i = 0; i < 9; i++) {
            if (player.getInventory().getItem(i) == wand) {
                return true;
            }
        }
        return player.getOffhandItem() == wand;
    }

    private boolean payInHealth(Player player) {
        float cost = (float) FMTuning.get(key + ".health_cost");
        if (cost <= 0) {
            return false;
        }
        if (player.getHealth() > FMTuning.get(key + ".health_floor")) {
            player.setHealth(player.getHealth() - cost);
            return true;
        }
        if (staff && FMTuning.get("blood_staff.lethal") > 0 && player.level() instanceof ServerLevel level) {
            // FM: "blooderp", the staff bleeds its holder dry.
            player.hurtServer(level, player.damageSources().source(BLED_DRY), Float.MAX_VALUE);
            return true;
        }
        return false;
    }
}
