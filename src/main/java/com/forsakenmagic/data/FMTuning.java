package com.forsakenmagic.data;

import com.forsakenmagic.ForsakenMagic;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.profiling.ProfilerFiller;

/**
 * Every wand-core number. Read from {@code data/<ns>/forsakenmagic/tuning/*.json}: {@code {"blood_core": {"lp_per_vis": 400}}}.
 * Files merge in load order; an unknown key or a value out of range is skipped with a log line, the rest still applies.
 */
public final class FMTuning {
    public record Spec(double def, double min, double max) {
    }

    public static final Map<String, Spec> DEFAULTS = new LinkedHashMap<>();

    static {
        // FM: DarkWandRodOnUpdate.regenTimer() 100 for every core; fills are fractions of the wand's capacity.
        DEFAULTS.put("tainted_core.interval_ticks", new Spec(100, 1, 1200));
        DEFAULTS.put("tainted_core.max_fill", new Spec(0.1, 0, 1));
        DEFAULTS.put("infernal_core.interval_ticks", new Spec(100, 1, 1200));
        DEFAULTS.put("infernal_core.nether_fill", new Spec(0.1, 0, 1));
        DEFAULTS.put("infernal_core.ignis_fill", new Spec(0.2, 0, 1));
        DEFAULTS.put("infernal_core.ward", new Spec(1, 0, 1));
        // FM: Config.bloodvis 5 LP per centivis of deficit, one less with alchemical caps; 3 health while above 6.
        DEFAULTS.put("blood_core.interval_ticks", new Spec(100, 1, 1200));
        DEFAULTS.put("blood_core.lp_per_vis", new Spec(500, 0, 1_000_000));
        DEFAULTS.put("blood_core.alchemical_lp_per_vis", new Spec(400, 0, 1_000_000));
        DEFAULTS.put("blood_core.health_cost", new Spec(3, 0, 1000));
        DEFAULTS.put("blood_core.health_floor", new Spec(6, 0, 1000));
        // EvilCraft compat (new): blood (fluid tag c:blood) from a carried container when the soul network cannot pay.
        DEFAULTS.put("blood_core.blood_mb_per_vis", new Spec(50, 0, 100_000));
        DEFAULTS.put("blood_core.alchemical_blood_mb_per_vis", new Spec(40, 0, 100_000));
        DEFAULTS.put("blood_staff.blood_mb_per_vis", new Spec(50, 0, 100_000));
        DEFAULTS.put("blood_staff.alchemical_blood_mb_per_vis", new Spec(40, 0, 100_000));
        // Twilight Forest and EvilCraft compat (new): region cores refill every primal to a share of capacity.
        DEFAULTS.put("darkwood_core.interval_ticks", new Spec(100, 1, 1200));
        DEFAULTS.put("darkwood_core.fill", new Spec(0.2, 0, 1));
        DEFAULTS.put("undead_core.interval_ticks", new Spec(100, 1, 1200));
        DEFAULTS.put("undead_core.fill", new Spec(0.2, 0, 1));
        DEFAULTS.put("undead_core.max_light", new Spec(7, 0, 16));
        // Aerial Hell, Undergarden, Voidscape, Aether II compat (new): dimension cores.
        DEFAULTS.put("stellar_core.interval_ticks", new Spec(100, 1, 1200));
        DEFAULTS.put("stellar_core.fill", new Spec(0.2, 0, 1));
        DEFAULTS.put("grongle_core.interval_ticks", new Spec(100, 1, 1200));
        DEFAULTS.put("grongle_core.fill", new Spec(0.2, 0, 1));
        DEFAULTS.put("thunder_core.interval_ticks", new Spec(100, 1, 1200));
        DEFAULTS.put("thunder_core.fill", new Spec(0.25, 0, 1));
        DEFAULTS.put("skyroot_core.interval_ticks", new Spec(100, 1, 1200));
        DEFAULTS.put("skyroot_core.fill", new Spec(0.2, 0, 1));
        // Deeper compat (new, 0.10.0).
        DEFAULTS.put("time_core.interval_ticks", new Spec(25, 1, 1200));
        DEFAULTS.put("time_core.fill", new Spec(0.1, 0, 1));
        DEFAULTS.put("transformation_core.interval_ticks", new Spec(50, 1, 1200));
        DEFAULTS.put("transformation_core.fill", new Spec(0.25, 0, 1));
        DEFAULTS.put("transformation_core.vis", new Spec(2, 1, 1000));
        DEFAULTS.put("golden_beech_core.xp_share", new Spec(0.5, 0, 1));
        DEFAULTS.put("golden_beech_core.vis_per_xp", new Spec(1, 0, 100));
        DEFAULTS.put("smogstem_core.interval_ticks", new Spec(100, 1, 1200));
        DEFAULTS.put("smogstem_core.fill", new Spec(0.5, 0, 1));
        DEFAULTS.put("smogstem_core.radius", new Spec(4, 0, 8));
        DEFAULTS.put("smogstem_core.max_sources", new Spec(4, 1, 100));
        DEFAULTS.put("wisproot_core.interval_ticks", new Spec(60, 1, 1200));
        DEFAULTS.put("wisproot_core.fill", new Spec(0.4, 0, 1));
        DEFAULTS.put("wisproot_core.min_y", new Spec(150, -64, 2032));
        DEFAULTS.put("void_worm_core.interval_ticks", new Spec(100, 1, 1200));
        DEFAULTS.put("void_worm_core.fill", new Spec(0.2, 0, 1));
        DEFAULTS.put("wildwood_core.interval_ticks", new Spec(100, 1, 1200));
        DEFAULTS.put("wildwood_core.fill", new Spec(0.5, 0, 1));
        DEFAULTS.put("wildwood_core.vis_per_item", new Spec(5, 1, 1000));
        // Malum compat (new, 0.17): the soulwood core eats spirits; soul-stained caps raise soul ward capacity in hand.
        DEFAULTS.put("soulwood_core.interval_ticks", new Spec(100, 1, 1200));
        DEFAULTS.put("soulwood_core.fill", new Spec(0.5, 0, 1));
        DEFAULTS.put("soulwood_core.vis_per_item", new Spec(4, 1, 1000));
        DEFAULTS.put("soul_stained_steel_cap.ward_capacity", new Spec(6, 0, 2048));
        // Thaumaturgic Tinkerer (new, 0.17): Wrath Cage spawns bought with soul aspects, and the Ichorium Skulltaker.
        DEFAULTS.put("tinkerer.soul_spawns", new Spec(1, 0, 64));
        DEFAULTS.put("tinkerer.condensed_soul_spawns", new Spec(9, 0, 576));
        DEFAULTS.put("tinkerer.cage_max_spawns", new Spec(64, 1, 4096));
        DEFAULTS.put("tinkerer.ichorium_skull_bonus", new Spec(2, 0, 64));
        DEFAULTS.put("sinwoven_cap.per_warp", new Spec(1, 0, 100));
        DEFAULTS.put("sinwoven_cap.max_discount", new Spec(30, 0, 100));
        // Twilight Forest compat (new, 0.17).
        DEFAULTS.put("fiery_cap.refund_vis", new Spec(3, 0, 100));
        DEFAULTS.put("fiery_cap.window_ticks", new Spec(100, 1, 1200));
        DEFAULTS.put("knightmetal_cap.per_armor", new Spec(0.025, 0, 1));
        DEFAULTS.put("knightmetal_cap.max_bonus", new Spec(0.5, 0, 10));
        DEFAULTS.put("utheric_rot.charges_per_shard", new Spec(8, 0, 10000));
        DEFAULTS.put("utheric_rot.caster_damage", new Spec(1, 0, 100));
        DEFAULTS.put("utheric_rot.window_ticks", new Spec(100, 1, 12000));
        DEFAULTS.put("utheric_rot.virulence_ticks", new Spec(100, 1, 12000));
        DEFAULTS.put("utheric_rot.virulence_level", new Spec(0, 0, 9));
        DEFAULTS.put("steeleaf_cap.interval_ticks", new Spec(100, 1, 12000));
        DEFAULTS.put("steeleaf_cap.vis_per_pulse", new Spec(1, 0, 100));
        DEFAULTS.put("steeleaf_cap.max_fill", new Spec(0.25, 0, 1));
        DEFAULTS.put("scepter_cores.charges", new Spec(16, 0, 10000));
        DEFAULTS.put("scepter_cores.charges_per_fuel", new Spec(4, 0, 10000));
        DEFAULTS.put("twilight_ward.interval_ticks", new Spec(10, 1, 1200));
        DEFAULTS.put("twilight_ward.vis_cost", new Spec(0.25, 0, 100));
        DEFAULTS.put("sin_log_core.interval_ticks", new Spec(100, 20, 12000));
        DEFAULTS.put("sin_log_core.radius", new Spec(6, 1, 16));
        DEFAULTS.put("sin_log_core.vis_drain", new Spec(1, 0, 100));
        DEFAULTS.put("sin_log_core.cage_spawns", new Spec(1, 0, 64));
        DEFAULTS.put("sin_log_core.cage_max_spawns", new Spec(64, 1, 4096));
        DEFAULTS.put("sin_log_core.growth_tries", new Spec(4, 0, 64));
        // Integrations 0.17: Wyrmheart Brazier, dragon heart golem cores, tainted golems, sin seals.
        DEFAULTS.put("wyrmheart_brazier.fuel_ticks", new Spec(2400, 20, 72000));
        DEFAULTS.put("wyrmheart_brazier.forge_power", new Spec(1, 0, 1000));
        DEFAULTS.put("wyrmheart_brazier.vis_interval", new Spec(100, 20, 12000));
        DEFAULTS.put("wyrmheart_brazier.vis_drain", new Spec(0.5, 0, 100));
        DEFAULTS.put("heart_core.cooldown_ticks", new Spec(40, 1, 1200));
        DEFAULTS.put("heart_core.range", new Spec(6, 1, 32));
        DEFAULTS.put("heart_core.fire_seconds", new Spec(4, 0, 60));
        DEFAULTS.put("heart_core.fire_damage", new Spec(2, 0, 100));
        DEFAULTS.put("heart_core.ice_slow_ticks", new Spec(60, 0, 1200));
        DEFAULTS.put("heart_core.ice_damage", new Spec(2, 0, 100));
        DEFAULTS.put("heart_core.freeze_radius", new Spec(2, 0, 6));
        DEFAULTS.put("heart_core.lightning_damage", new Spec(3, 0, 100));
        DEFAULTS.put("heart_core.chain_targets", new Spec(2, 0, 16));
        DEFAULTS.put("heart_core.chain_range", new Spec(4, 0, 16));
        DEFAULTS.put("taint_golem.rot_interval", new Spec(200, 20, 72000));
        DEFAULTS.put("taint_golem.rot_damage", new Spec(1, 0, 100));
        DEFAULTS.put("sin_seals.greed_reach", new Spec(2, 0, 16));
        DEFAULTS.put("sin_seals.wrath_memory_ticks", new Spec(600, 20, 72000));
        DEFAULTS.put("sin_seals.sloth_player_range", new Spec(16, 0, 64));
        DEFAULTS.put("sin_seals.pride_radius", new Spec(8, 1, 32));
        DEFAULTS.put("sin_seals.pride_buff_ticks", new Spec(100, 20, 1200));
        DEFAULTS.put("sin_seals.envy_scan_range", new Spec(8, 1, 32));
        DEFAULTS.put("sin_seals.feed_stack", new Spec(16, 1, 64));
        // Situational caps (new, 0.10.0): extra vis discount in percent while the condition holds.
        DEFAULTS.put("utherium_cap.discount", new Spec(25, 0, 100));
        DEFAULTS.put("voidic_cap.discount", new Spec(35, 0, 100));
        DEFAULTS.put("voidic_cap.bottom_margin", new Spec(16, 0, 256));
        DEFAULTS.put("zanite_cap.max_discount", new Spec(30, 0, 100));
        DEFAULTS.put("arsonist_cap.discount", new Spec(25, 0, 100));
        DEFAULTS.put("lunatic_cap.discount", new Spec(10, 0, 100));
        DEFAULTS.put("lunatic_cap.full_moon_bonus", new Spec(25, 0, 100));
        DEFAULTS.put("shadow_cap.discount", new Spec(20, 0, 100));
        DEFAULTS.put("shadow_cap.max_light", new Spec(4, 0, 15));
        // Phase 9 (new, 0.11.0).
        DEFAULTS.put("rubeus_core.interval_ticks", new Spec(100, 1, 1200));
        DEFAULTS.put("rubeus_core.fill", new Spec(0.33, 0, 1));
        DEFAULTS.put("witch_brew.interval_ticks", new Spec(100, 1, 1200));
        DEFAULTS.put("witch_brew.fill", new Spec(0.5, 0, 1));
        DEFAULTS.put("witch_brew.vis_per_item", new Spec(15, 0, 1000));
        DEFAULTS.put("jellyshroom_core.blocks_per_vis", new Spec(2, 0.1, 100));
        DEFAULTS.put("jellyshroom_core.max_vis", new Spec(20, 0, 1000));
        DEFAULTS.put("jellyshroom_core.cushion", new Spec(0.5, 0, 1));
        DEFAULTS.put("wither_bone_core.interval_ticks", new Spec(20, 1, 1200));
        DEFAULTS.put("wither_bone_core.vis_per_wither", new Spec(2, 0, 100));
        DEFAULTS.put("dragonbone_core.interval_ticks", new Spec(100, 1, 1200));
        DEFAULTS.put("dragonbone_core.fill", new Spec(0.75, 0, 1));
        DEFAULTS.put("dragonbone_core.vis_per_item", new Spec(10, 1, 1000));
        DEFAULTS.put("dreadwood_core.vis_per_kill", new Spec(2, 0, 100));
        DEFAULTS.put("nebulous_core.blocks_per_vis", new Spec(2, 0.1, 100));
        DEFAULTS.put("nebulous_core.max_vis", new Spec(15, 0, 1000));
        DEFAULTS.put("cincinnasite_cap.discount", new Spec(20, 0, 100));
        DEFAULTS.put("cincinnasite_cap.min_light", new Spec(12, 0, 15));
        DEFAULTS.put("terminite_cap.max_discount", new Spec(30, 0, 100));
        DEFAULTS.put("titanite_cap.max_discount", new Spec(30, 0, 100));
        DEFAULTS.put("thallasium_cap.discount", new Spec(25, 0, 100));
        DEFAULTS.put("luminous_cap.per_luck", new Spec(5, 0, 100));
        DEFAULTS.put("luminous_cap.max_discount", new Spec(30, 0, 100));
        DEFAULTS.put("sunstone_cap.discount", new Spec(20, 0, 100));
        // Haunted Harvest treats count as Nether eating anywhere.
        DEFAULTS.put("gluttony_treats.chance", new Spec(0.2, 0, 1));
        // FM: ManaWandUpdate getCost 1.4 mana per centivis, 0.8 with vinteum caps (now per vis: x100).
        DEFAULTS.put("witchwood_core.interval_ticks", new Spec(100, 1, 1200));
        DEFAULTS.put("witchwood_core.mana_per_vis", new Spec(140, 0, 100_000));
        DEFAULTS.put("witchwood_core.vinteum_mana_per_vis", new Spec(80, 0, 100_000));
        // Occultism compat (new): the otherworld core refills only under the Third Eye.
        DEFAULTS.put("otherworld_core.interval_ticks", new Spec(100, 1, 1200));
        DEFAULTS.put("otherworld_core.fill", new Spec(0.5, 0, 1));
        DEFAULTS.put("otherworld_core.iesnium_fill", new Spec(1, 0, 1));
        // FM ItemTaintShovel: scours flux in an 11x9x11 box; digs taint at elemental speed; taint shards odds in 31.
        DEFAULTS.put("taint_shovel.radius_xz", new Spec(5, 0, 16));
        DEFAULTS.put("taint_shovel.radius_y", new Spec(4, 0, 16));
        DEFAULTS.put("taint_shovel.taint_speed", new Spec(10, 0, 100));
        DEFAULTS.put("taint_shovel.shard_in", new Spec(31, 1, 10_000));
        // FMEventHandler shard sources.
        DEFAULTS.put("sloth.chance", new Spec(4.0 / 30, 0, 1));
        DEFAULTS.put("sloth.max_count", new Spec(3, 1, 64));
        DEFAULTS.put("lust.chance", new Spec(1.0 / 3, 0, 1));
        DEFAULTS.put("envy.spawn_chance", new Spec(1.0 / 175, 0, 1));
        DEFAULTS.put("gluttony.chance", new Spec(0.2, 0, 1));
        DEFAULTS.put("greed.quartz_in", new Spec(61, 1, 10_000));
        // Phase 4: crystalwell refill, sub collar (vis in hundredths), hellfire trigger.
        DEFAULTS.put("crystalwell.refill_ticks", new Spec(200, 1, 72000));
        DEFAULTS.put("sub_collar.centivis_per_dose", new Spec(100, 1, 10000));
        DEFAULTS.put("sub_collar.capacity", new Spec(250, 1, 100000));
        DEFAULTS.put("hellfire.ignis_cost", new Spec(2, 0, 1000));

        DEFAULTS.put("wrath_cage.cost", new Spec(5, 0, 64));
        DEFAULTS.put("wrath_cage.spawns_per_fuel", new Spec(4, 1, 1000));
        DEFAULTS.put("wrath_cage.any_mob", new Spec(0, 0, 1));
        // Apothic Spawners Burning upgrade on the Wrath Cage (new, 0.17): how long each spawn burns.
        DEFAULTS.put("apothic_spawners.burning_seconds", new Spec(30, 1, 3600));

        DEFAULTS.put("profane_core.contract", new Spec(25000, 0, 10_000_000));
        DEFAULTS.put("profane_core.warp_in", new Spec(2501, 1, 10_000_000));

        // Phase 5 (Neo Vitae). FM BloodStaffUpdate: regenTimer 25, 3 health while above 3, then it kills.
        DEFAULTS.put("blood_staff.interval_ticks", new Spec(25, 1, 1200));
        DEFAULTS.put("blood_staff.lp_per_vis", new Spec(500, 0, 1_000_000));
        DEFAULTS.put("blood_staff.alchemical_lp_per_vis", new Spec(400, 0, 1_000_000));
        DEFAULTS.put("blood_staff.health_cost", new Spec(3, 0, 1000));
        DEFAULTS.put("blood_staff.health_floor", new Spec(3, 0, 1000));
        DEFAULTS.put("blood_staff.lethal", new Spec(1, 0, 1));
        // FM ItemBloodwell: 25 LP per use, else 2 health while above 6. ItemBoundwell: 10000 LP to refill.
        DEFAULTS.put("bloodwell.lp_per_use", new Spec(25, 0, 1_000_000));
        DEFAULTS.put("bloodwell.health_cost", new Spec(2, 0, 1000));
        DEFAULTS.put("bloodwell.health_floor", new Spec(6, 0, 1000));
        DEFAULTS.put("boundwell.lp", new Spec(10000, 0, 10_000_000));
        // Corrupted Primewell (new, 0.17): research table save chance added (total capped), and per aspect drawn a chance of
        // normal warp. Thaumaturge's own table aids cap at 0.5 and Research Mastery adds a flat 0.1 free stroke.
        DEFAULTS.put("corrupted_primewell.save_chance", new Spec(0.2, 0, 1));
        DEFAULTS.put("corrupted_primewell.save_cap", new Spec(0.7, 0, 1));
        DEFAULTS.put("corrupted_primewell.warp_chance", new Spec(0.03, 0, 1));
        DEFAULTS.put("corrupted_primewell.warp", new Spec(1, 0, 100));
        // FM ItemBloodRapier: drains max(4000, a quarter) LP, Blood Seal for 1200 ticks.
        DEFAULTS.put("blood_rapier.drain_floor", new Spec(4000, 0, 10_000_000));
        DEFAULTS.put("blood_rapier.seal_ticks", new Spec(1200, 0, 72000));
        // FM onGetHurt: an alchemical-capped blood wand inflicts Weakness III for 60 ticks.
        DEFAULTS.put("alchemical_cap.weakness_ticks", new Spec(60, 0, 72000));
        DEFAULTS.put("alchemical_cap.weakness_amplifier", new Spec(2, 0, 255));
        // Botanurgist's Inkwell (FM ItemManaInkwell): mana per use of ink; it holds 100 uses.
        DEFAULTS.put("mana_inkwell.mana_per_ink", new Spec(500, 1, 100000));
        // Everfull Urn on a Botania Petal Apothecary fills it with water for free (Thaumic Exploration config); 0 turns it off.
        DEFAULTS.put("everfull_urn.fills_apothecary", new Spec(1, 0, 1));
        // Sin Censer (new, 0.17): burn time of one crystal, crystals held per sin, reach to the matrix, flux multiplier while
        // burning, and the per-sin bonuses (Wrath speed divisor, Greed cost multiplier, Pride stability, Sloth fizzle chance,
        // Envy extra-item chance, Gluttony flux eaten, Lust experience).
        DEFAULTS.put("sin_censer.burn_ticks", new Spec(6000, 20, 720000));
        DEFAULTS.put("sin_censer.max_stock", new Spec(16, 1, 64));
        DEFAULTS.put("sin_censer.range", new Spec(4, 0, 16));
        DEFAULTS.put("sin_censer.range_y", new Spec(3, 0, 16));
        DEFAULTS.put("sin_censer.flux_mult", new Spec(1.2, 0, 10));
        DEFAULTS.put("sin_censer.wrath_speed", new Spec(1.2, 0.1, 10));
        DEFAULTS.put("sin_censer.greed_cost", new Spec(0.9, 0, 10));
        DEFAULTS.put("sin_censer.pride_stability", new Spec(0.1, -10, 10));
        DEFAULTS.put("sin_censer.sloth_fizzle", new Spec(0.25, 0, 1));
        DEFAULTS.put("sin_censer.envy_chance", new Spec(0.08, 0, 1));
        DEFAULTS.put("sin_censer.gluttony_flux", new Spec(5, 0, 1000));
        DEFAULTS.put("sin_censer.lust_xp", new Spec(5, 0, 10000));
        // Sin totems (new, 0.17, with Malum): a matching totem touching a Sin Censer makes its crystals burn this much
        // longer, and one touching a Wrath Cage cuts this much off each wait between spawns (0.1 = 10%).
        DEFAULTS.put("sin_totem.censer_boost", new Spec(0.1, 0, 10));
        DEFAULTS.put("sin_totem.cage_boost", new Spec(0.1, 0, 0.9));
        DEFAULTS.put("sin_totem.range", new Spec(8, 0, 64));
        DEFAULTS.put("sin_totem.pulse_ticks", new Spec(20, 1, 1200));
        DEFAULTS.put("sin_totem.wrath_interval_ticks", new Spec(200, 1, 72000));
        DEFAULTS.put("sin_totem.wrath_duration_ticks", new Spec(100, 1, 72000));
        DEFAULTS.put("sin_totem.envy_chance", new Spec(0.1, 0, 1));
        DEFAULTS.put("sin_totem.pride_health_fraction", new Spec(0.5, 0, 1));
        DEFAULTS.put("sin_totem.pride_reduction", new Spec(0.1, 0, 1));
        DEFAULTS.put("sin_totem.lust_xp_bonus", new Spec(0.1, 0, 10));
        DEFAULTS.put("sin_totem.sloth_amplifier", new Spec(0, 0, 9));
        DEFAULTS.put("sin_totem.greed_range", new Spec(6, 0, 32));
        DEFAULTS.put("sin_totem.greed_pull", new Spec(0.03, 0, 1));
        DEFAULTS.put("sin_totem.gluttony_food", new Spec(1, 0, 20));
        DEFAULTS.put("sin_totem.gluttony_food_interval_ticks", new Spec(400, 1, 72000));
        DEFAULTS.put("sin_totem.gluttony_growth", new Spec(0.2, 0, 10));
        DEFAULTS.put("sin_totem.corrupt_warp_chance", new Spec(0.02, 0, 1));
        DEFAULTS.put("sin_totem.corrupt_warp_interval_ticks", new Spec(1200, 1, 72000));
        DEFAULTS.put("sin_totem.corrupt_wrath_damage", new Spec(1, 0, 100));
        DEFAULTS.put("sin_totem.corrupt_wrath_interval_ticks", new Spec(60, 1, 72000));
        DEFAULTS.put("sin_totem.corrupt_pride_bonus", new Spec(0.1, 0, 10));
        DEFAULTS.put("sin_totem.corrupt_lust_interval_ticks", new Spec(2400, 1, 72000));
        DEFAULTS.put("sin_totem.corrupt_lust_max_animals", new Spec(16, 0, 256));
        DEFAULTS.put("sin_totem.corrupt_sloth_amplifier", new Spec(0, 0, 9));
        DEFAULTS.put("sin_totem.corrupt_greed_xp", new Spec(1, 0, 100));
        DEFAULTS.put("sin_totem.corrupt_gluttony_flux", new Spec(1, 0, 100));
        DEFAULTS.put("sin_totem.corrupt_gluttony_interval_ticks", new Spec(1200, 1, 72000));
        DEFAULTS.put("livingwood_core.interval_ticks", new Spec(40, 1, 72000));
        DEFAULTS.put("livingwood_core.mana_per_vis", new Spec(800, 0, 1000000));
        DEFAULTS.put("livingwood_core.cheap_mana_per_vis", new Spec(600, 0, 1000000));
        DEFAULTS.put("bloodthorn.range", new Spec(6, 0, 32));
        DEFAULTS.put("bloodthorn.mana_per_mob", new Spec(40, 0, 100000));
        DEFAULTS.put("bloodthorn.weakness_ticks", new Spec(60, 0, 72000));
        DEFAULTS.put("bloodthorn.weakness_amplifier", new Spec(2, 0, 255));
        DEFAULTS.put("bloodthorn.max_mana", new Spec(360, 1, 1000000));
        DEFAULTS.put("euclidaisy.interval_ticks", new Spec(400, 1, 72000));
        DEFAULTS.put("euclidaisy.mana_cost", new Spec(9000, 1, 1000000));
        DEFAULTS.put("euclidaisy.auram_chance", new Spec(0.4, 0, 1));
        DEFAULTS.put("euclidaisy.crystals", new Spec(2, 1, 64));
        DEFAULTS.put("whisperweed.interval_ticks", new Spec(300, 1, 72000));
        DEFAULTS.put("whisperweed.mana_cost", new Spec(6000, 1, 1000000));
        DEFAULTS.put("whisperweed.range", new Spec(3, 0, 32));
        DEFAULTS.put("whisperweed.warp_chance", new Spec(0.2, 0, 1));
        DEFAULTS.put("whisperweed.max_warp", new Spec(5, 1, 100));
        DEFAULTS.put("whisperweed.theory_chance", new Spec(0.12, 0, 1));
        DEFAULTS.put("tainthistle.interval_ticks", new Spec(80, 1, 72000));
        DEFAULTS.put("tainthistle.range", new Spec(4, 0, 16));
        DEFAULTS.put("tainthistle.burn_per_block", new Spec(140, 0, 72000));
        DEFAULTS.put("tainthistle.max_burn", new Spec(4000, 0, 1000000));
        DEFAULTS.put("tainthistle.mana_per_2_ticks", new Spec(3, 0, 10000));
        DEFAULTS.put("tainthistle.max_mana", new Spec(150, 1, 1000000));
        // Twilight Taint Wall (new, 0.17): ticks before a signalled wall vanishes and passes it on, ticks it stays gone, and the last
        // ticks of that time it glows before it returns. Twilight Forest reappearing block timing.
        DEFAULTS.put("twilight_taint_wall.chain_delay", new Spec(2, 1, 200));
        DEFAULTS.put("twilight_taint_wall.vanish_ticks", new Spec(80, 2, 72000));
        DEFAULTS.put("twilight_taint_wall.warn_ticks", new Spec(15, 1, 1200));
        // Smog Censer (new, 0.17): ticks between fills on a smog vent, Perditio and Vitium added each fill, and the most of each it holds.
        DEFAULTS.put("smog_censer.interval_ticks", new Spec(200, 1, 72000));
        DEFAULTS.put("smog_censer.essentia_per_fill", new Spec(1, 0, 64));
        DEFAULTS.put("smog_censer.capacity", new Spec(32, 1, 1024));
        // Warp Pact (Witchery): how long a signed pact holds warp still, and how far demons sense the holder.
        DEFAULTS.put("warp_pact.duration_ticks", new Spec(24000, 20, 1000000));
        DEFAULTS.put("warp_pact.hunt_range", new Spec(24, 0, 128));
        // Moonworm Lantern (Twilight Forest): how far and how wide it looks, how many blocks it lights, and its cooldown.
        DEFAULTS.put("moonworm_lantern.range", new Spec(16, 1, 48));
        DEFAULTS.put("moonworm_lantern.cone_degrees", new Spec(30, 1, 90));
        DEFAULTS.put("moonworm_lantern.max_marks", new Spec(64, 0, 512));
        DEFAULTS.put("moonworm_lantern.cooldown_ticks", new Spec(100, 1, 6000));
        // Vice robe sin perks (new, 0.19): Wrath Strength level below a share of max health, Envy Weakness level and seconds
        // on attackers, Pride armour toughness, Lust Regeneration level and seconds after a kill, Sloth share of hunger drain
        // kept while standing still, Greed Luck and extra experience share, Gluttony extra hunger per food.
        DEFAULTS.put("vice_robe.wrath_health_fraction", new Spec(0.5, 0, 1));
        DEFAULTS.put("vice_robe.wrath_strength_level", new Spec(1, 1, 5));
        DEFAULTS.put("vice_robe.envy_weakness_level", new Spec(1, 1, 5));
        DEFAULTS.put("vice_robe.envy_weakness_seconds", new Spec(3, 0, 600));
        DEFAULTS.put("vice_robe.pride_toughness", new Spec(2, 0, 20));
        DEFAULTS.put("vice_robe.lust_regen_level", new Spec(1, 1, 5));
        DEFAULTS.put("vice_robe.lust_regen_seconds", new Spec(4, 0, 600));
        DEFAULTS.put("vice_robe.sloth_drain_kept", new Spec(0, 0, 1));
        DEFAULTS.put("vice_robe.greed_luck", new Spec(1, 0, 10));
        DEFAULTS.put("vice_robe.greed_xp_bonus", new Spec(0.2, 0, 10));
        DEFAULTS.put("vice_robe.gluttony_hunger", new Spec(1, 0, 20));
    }

    private static volatile Map<String, Double> values = Map.of();

    private FMTuning() {
    }

    public static double get(String key) {
        Double v = values.get(key);
        return v != null ? v : DEFAULTS.get(key).def();
    }

    public static final class Listener extends SimpleJsonResourceReloadListener {
        public Listener() {
            super(new com.google.gson.Gson(), "forsakenmagic/tuning");
        }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
            Map<String, Double> next = new LinkedHashMap<>();
            new java.util.TreeMap<>(files).forEach((file, json) -> {
                if (!json.isJsonObject()) {
                    ForsakenMagic.LOG.error("Forsaken Magic tuning {}: not an object (skipped)", file);
                    return;
                }
                for (Map.Entry<String, JsonElement> group : json.getAsJsonObject().entrySet()) {
                    if (!group.getValue().isJsonObject()) {
                        ForsakenMagic.LOG.error("Forsaken Magic tuning {}: '{}' is not an object (skipped)", file, group.getKey());
                        continue;
                    }
                    JsonObject g = group.getValue().getAsJsonObject();
                    for (Map.Entry<String, JsonElement> e : g.entrySet()) {
                        String key = group.getKey() + "." + e.getKey();
                        Spec spec = DEFAULTS.get(key);
                        if (spec == null || !e.getValue().isJsonPrimitive() || !e.getValue().getAsJsonPrimitive().isNumber()) {
                            ForsakenMagic.LOG.error("Forsaken Magic tuning {}: unknown or non-numeric '{}' (skipped)", file, key);
                            continue;
                        }
                        double v = e.getValue().getAsDouble();
                        if (v < spec.min() || v > spec.max()) {
                            ForsakenMagic.LOG.error("Forsaken Magic tuning {}: '{}' = {} outside {}..{} (skipped)", file, key, v, spec.min(), spec.max());
                            continue;
                        }
                        next.put(key, v);
                    }
                }
            });
            values = Map.copyOf(next);
            ForsakenMagic.LOG.info("Forsaken Magic tuning: {} files, {} values", files.size(), next.size());
        }
    }
}
