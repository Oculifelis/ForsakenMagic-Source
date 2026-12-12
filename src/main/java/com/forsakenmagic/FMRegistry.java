package com.forsakenmagic;



import com.fundamentum.thrown.ThrownWeaponItem;
import com.forsakenmagic.wand.BalanceCore;

import com.forsakenmagic.wand.BloodCore;

import com.forsakenmagic.wand.WitherCore;

import com.forsakenmagic.wand.HerbCore;

import com.forsakenmagic.wand.ShiftingCore;

import com.forsakenmagic.wand.SmokeCore;

import com.forsakenmagic.wand.InfernalCore;

import com.forsakenmagic.wand.ManaCore;

import com.forsakenmagic.wand.LivingwoodCore;

import com.forsakenmagic.wand.OtherworldCore;

import com.forsakenmagic.wand.RegionCore;


import com.forsakenmagic.wand.ProfaneCore;

import com.forsakenmagic.wand.TaintedCore;

import com.forsakenmagic.wand.PartRules;


import com.leclowndu93150.thaumaturge.api.wands.WandCap;


import com.leclowndu93150.thaumaturge.api.wands.WandRod;

import com.leclowndu93150.thaumaturge.content.wands.ItemWandCap;

import com.leclowndu93150.thaumaturge.content.wands.ItemWandRod;

import com.leclowndu93150.thaumaturge.registry.TTDataComponents;

import com.forsakenmagic.item.BloodRapierItem;

import com.forsakenmagic.item.BloodwellItem;

import com.forsakenmagic.item.BoundwellItem;

import com.forsakenmagic.item.CrystalwellItem;

import com.forsakenmagic.item.FMMaterials;

import com.forsakenmagic.item.MobCrystalItem;

import com.forsakenmagic.item.MorphTools;


import com.forsakenmagic.item.SubCollarItem;

import com.forsakenmagic.item.TaintShovelItem;

import java.util.ArrayList;

import java.util.List;

import java.util.function.Function;

import java.util.function.Supplier;

import java.util.function.UnaryOperator;

import net.minecraft.core.component.DataComponents;

import net.minecraft.core.registries.BuiltInRegistries;

import net.minecraft.core.registries.Registries;

import net.minecraft.network.chat.Component;

import net.minecraft.util.Unit;

import net.minecraft.world.food.FoodProperties;

import net.minecraft.world.item.CreativeModeTab;

import net.minecraft.world.item.Item;

import net.minecraft.world.item.ItemStack;

import net.minecraft.world.item.PickaxeItem;

import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Rarity;

import net.minecraft.world.item.SwordItem;

import net.minecraft.world.item.TieredItem;

import net.minecraft.world.item.component.Unbreakable;

import net.neoforged.bus.api.IEventBus;

import net.neoforged.neoforge.registries.DeferredHolder;

import net.neoforged.neoforge.registries.DeferredItem;

import net.neoforged.neoforge.registries.DeferredRegister;



public final class FMRegistry {

    private static final String MODID = ForsakenMagic.MODID;



    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MODID);
    /** Every vice robe set piece, for the client armour models (client/ViceRobeModels). */
    public static final java.util.List<DeferredItem<ArmorItem>> VICE_PIECES = new java.util.ArrayList<>();

    public static final DeferredRegister<WandRod> RODS = DeferredRegister.create(WandRod.REGISTRY_KEY, MODID);

    public static final DeferredRegister<WandCap> CAPS = DeferredRegister.create(WandCap.REGISTRY_KEY, MODID);

    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);



    private static final List<Supplier<? extends Item>> TAB_ITEMS = new ArrayList<>();



    /** The seven deadly shards. Their drops are loot modifiers (data/forsakenmagic/loot_modifiers), not code. */

    public static final List<DeferredItem<Item>> SHARDS = List.of(vice("wrath"), vice("envy"), vice("taint"),

            vice("pride"), vice("lust"), vice("sloth"), vice("greed"));

    /** FM ItemGluttonyShard: the eighth vice is edible (2 hunger, 0.1 saturation), so it is its own item. */

    public static final DeferredItem<Item> GLUTTONY_SHARD = tab(item("gluttony_shard", Item::new,

            p -> p.food(new FoodProperties.Builder().nutrition(2).saturationModifier(0.1F).build())));

    /** FM FMResource:0, an emerald nugget (nine make an emerald). */

    public static final DeferredItem<Item> EMERALD_NUGGET = tab(ITEMS.registerSimpleItem("emerald_nugget"));



    // FM: Config.taintedCoreCap 150, craft cost 12 (all cores share it). Refills only in tainted land.

    public static final DeferredHolder<WandRod, WandRod> ROD_TAINTED = RODS.register("tainted", () -> makeRod("tainted",

            ForsakenMagic.id("textures/models/wand_rod_tainted.png"), new TaintedCore(), false, false, false,

            ForsakenMagic.id("rods_forsaken")));

    // FM: Config.infernalCoreCap 150. Refills in the Nether, always keeps some ignis, wards off fire and wither.

    public static final DeferredHolder<WandRod, WandRod> ROD_INFERNAL = RODS.register("infernal", () -> makeRod("infernal",

            ForsakenMagic.id("textures/models/wand_rod_infernal.png"), new InfernalCore(), true, false, false,

            ForsakenMagic.id("rods_forsaken")));

    // FM: Config.bloodCoreCap 100. Refills from the holder's Neo Vitae soul network, or else from their health.

    public static final DeferredHolder<WandRod, WandRod> ROD_BLOOD = RODS.register("blood", () -> makeRod("blood",

            ForsakenMagic.id("textures/models/wand_rod_blood.png"), new BloodCore(), false, false, false,

            ForsakenMagic.id("rod_blood")));



    // FM: Config.bloodStaffCap 50 (half the wand: it refills four times as often, from the hotbar, and can kill).

    public static final DeferredHolder<WandRod, WandRod> ROD_BLOOD_STAFF = RODS.register("blood_staff", () -> makeRod("blood_staff",

            ForsakenMagic.id("textures/models/wand_rod_blood.png"), new BloodCore("blood_staff", true), false, true, false,

            ForsakenMagic.id("rod_blood_staff")));



    // FM: Config.witchwoodCoreCap 100. Refills from the holder's Ars Magica Legacy mana.

    public static final DeferredHolder<WandRod, WandRod> ROD_WITCHWOOD = RODS.register("witchwood", () -> makeRod("witchwood",

            ForsakenMagic.id("textures/models/wand_rod_witchwood.png"), new ManaCore(), false, false, false,

            ForsakenMagic.id("rod_witchwood")));

    // FM: STAFF_ROD_WITCHWOOD. Thaumaturge staves hold 2.5x their wand rod (silverwood 100 -> 250, cost 9 -> 24).

    public static final DeferredHolder<WandRod, WandRod> ROD_WITCHWOOD_STAFF = RODS.register("witchwood_staff", () -> makeRod("witchwood_staff",

            ForsakenMagic.id("textures/models/wand_rod_witchwood.png"), new ManaCore(), false, true, false,

            ForsakenMagic.id("rod_witchwood_staff")));

    // FM: Config.livingwoodCoreCap / dreamwoodCoreCap 100, YandereWandUpdate. Refill from Botania mana, hotbar only.

    public static final DeferredHolder<WandRod, WandRod> ROD_LIVINGWOOD = RODS.register("livingwood", () -> makeRod("livingwood",

            ForsakenMagic.id("textures/models/wand_rod_livingwood.png"), new LivingwoodCore(), false, false, false,

            ForsakenMagic.id("rod_livingwood")));

    public static final DeferredHolder<WandRod, WandRod> ROD_DREAMWOOD = RODS.register("dreamwood", () -> makeRod("dreamwood",

            ForsakenMagic.id("textures/models/wand_rod_dreamwood.png"), new LivingwoodCore(), false, false, false,

            ForsakenMagic.id("rod_dreamwood")));

    // FM: STAFF_ROD_DREAMWOOD, runes on. Sized like the witchwood staff.

    public static final DeferredHolder<WandRod, WandRod> ROD_DREAMWOOD_STAFF = RODS.register("dreamwood_staff", () -> makeRod("dreamwood_staff",

            ForsakenMagic.id("textures/models/wand_rod_dreamwood.png"), new LivingwoodCore(), false, true, true,

            ForsakenMagic.id("rod_dreamwood_staff")));

    // FM: Config.profaneCoreCap 50. Only on the heretic's wand: refills from a contract of free vis that costs warp,

    // then turns into the Profaned core (same capacity, no refill). Neither has a rod item; they cannot be assembled.

    public static final DeferredHolder<WandRod, WandRod> ROD_PROFANE = RODS.register("profane", () -> makeRod("profane",

            ForsakenMagic.id("textures/models/wand_rod_profane.png"), new ProfaneCore(), false, false, false,

            ForsakenMagic.id("rod_profane")));

    public static final DeferredHolder<WandRod, WandRod> ROD_PROFANED = RODS.register("profaned", () -> makeRod("profaned",

            ForsakenMagic.id("textures/models/wand_rod_profaned.png"), (wand, player) -> { }, false, false, false,

            ForsakenMagic.id("rod_profane")));



    // Occultism compat (new): Otherworld wood, refilling under the Third Eye. Recipes and research need Occultism.

    public static final DeferredHolder<WandRod, WandRod> ROD_OTHERWORLD = RODS.register("otherworld", () -> makeRod("otherworld",

            ForsakenMagic.id("textures/models/wand_rod_otherworld.png"), new OtherworldCore(), false, false, false,

            ForsakenMagic.id("rod_otherworld")));

    // Witchery compat (new): its three woods as TC4-style primal rods (60 vis, each tops up one primal to a tenth, as

    // Thaumaturge's blaze, ice and quartz rods do). Rowan wards (ordo), alder grows by water (aqua), hawthorn is fae (aer).

    public static final DeferredHolder<WandRod, WandRod> ROD_ROWAN = witchRod("rowan");

    public static final DeferredHolder<WandRod, WandRod> ROD_ALDER = witchRod("alder");

    public static final DeferredHolder<WandRod, WandRod> ROD_HAWTHORN = witchRod("hawthorn");



    // Twilight Forest compat (new): darkwood, refilling every primal to a fifth while in the Twilight Forest.

    public static final DeferredHolder<WandRod, WandRod> ROD_DARKWOOD = RODS.register("darkwood", () -> makeRod("darkwood",

            ForsakenMagic.id("textures/models/wand_rod_darkwood.png"), new RegionCore("darkwood_core", RegionCore::anywhere),

            false, false, false, ForsakenMagic.id("rods_trees_of_power")));

    // EvilCraft compat (new): undead wood, refilling every primal to a fifth while its holder stands in the dark.

    public static final DeferredHolder<WandRod, WandRod> ROD_UNDEAD = RODS.register("undead", () -> makeRod("undead",

            ForsakenMagic.id("textures/models/wand_rod_undead.png"), new RegionCore("undead_core", RegionCore::inDark),

            false, false, false, ForsakenMagic.id("rod_undead")));

    // Aerial Hell, Undergarden, Voidscape and Aether II compat (new): each wood refills every primal in its own dimension.

    public static final DeferredHolder<WandRod, WandRod> ROD_STELLAR = RODS.register("stellar", () -> makeRod("stellar",

            ForsakenMagic.id("textures/models/wand_rod_stellar.png"),

            new RegionCore("stellar_core", RegionCore::anywhere), false, false, false,

            ForsakenMagic.id("rods_aerialhell")));

    public static final DeferredHolder<WandRod, WandRod> ROD_GRONGLE = RODS.register("grongle", () -> makeRod("grongle",

            ForsakenMagic.id("textures/models/wand_rod_grongle.png"),

            new RegionCore("grongle_core", RegionCore::anywhere), false, false, false,

            ForsakenMagic.id("rods_undergarden")));

    public static final DeferredHolder<WandRod, WandRod> ROD_THUNDER = RODS.register("thunder", () -> makeRod("thunder",

            ForsakenMagic.id("textures/models/wand_rod_thunder.png"),

            new RegionCore("thunder_core", RegionCore::anywhere), false, false, false,

            ForsakenMagic.id("rod_thunder")));

    public static final DeferredHolder<WandRod, WandRod> ROD_SKYROOT = RODS.register("skyroot", () -> makeRod("skyroot",

            ForsakenMagic.id("textures/models/wand_rod_skyroot.png"),

            new RegionCore("skyroot_core", RegionCore::anywhere), false, false, false,

            ForsakenMagic.id("rods_aether")));

    // Deeper compat (new, 0.10.0). Twilight Forest's Trees of Power: timewood refills four times as often, transformation

    // wood feeds one random primal, mining wood tops up terra.

    public static final DeferredHolder<WandRod, WandRod> ROD_TIME = compatRod("time",

            new RegionCore("time_core", RegionCore::anywhere), "rods_trees_of_power");

    public static final DeferredHolder<WandRod, WandRod> ROD_TRANSFORMATION = compatRod("transformation",

            new ShiftingCore("transformation_core"), "rods_trees_of_power");

    public static final DeferredHolder<WandRod, WandRod> ROD_MINING = compatRod("mining",

            PartRules::passive, "rods_trees_of_power");
    // Twilight Forest scepter cores (new, 0.17): a core made from a spent scepter casts free for a number of spells,
    // then eats a fuel item for more (compat/TwilightCompat).
    public static final DeferredHolder<WandRod, WandRod> ROD_LIFEDRAIN = compatRod("lifedrain", PartRules::passive, "scepter_cores");
    public static final DeferredHolder<WandRod, WandRod> ROD_TWILIGHT = compatRod("twilight", PartRules::passive, "scepter_cores");
    public static final DeferredHolder<WandRod, WandRod> ROD_ZOMBIE = compatRod("zombie", PartRules::passive, "scepter_cores");

    // Aerial Hell: golden beech turns part of the holder's experience into vis (WandBonusEvents); shadow pine tops up

    // perditio.

    public static final DeferredHolder<WandRod, WandRod> ROD_GOLDEN_BEECH = compatRod("golden_beech",

            (wand, player) -> { }, "rods_aerialhell");

    public static final DeferredHolder<WandRod, WandRod> ROD_SHADOW_PINE = compatRod("shadow_pine",

            PartRules::passive, "rods_aerialhell");

    // Undergarden: smogstem, grown over the smog vents, breathes nearby smoke.

    public static final DeferredHolder<WandRod, WandRod> ROD_SMOGSTEM = compatRod("smogstem",

            new SmokeCore(), "rods_undergarden");

    // Aether II: wisproot drinks the light high up under open sky, in any world.

    public static final DeferredHolder<WandRod, WandRod> ROD_WISPROOT = compatRod("wisproot",

            new RegionCore("wisproot_core", RegionCore.highUp("wisproot_core")), "rods_aether");

    // Alex's Mobs: a void worm's mandible, refilling in the End.

    public static final DeferredHolder<WandRod, WandRod> ROD_VOID_WORM = compatRod("void_worm",

            new RegionCore("void_worm_core", RegionCore::anywhere), "rod_void_worm");

    // Roots Classic: wildwood eats Roots herbs, each for its own primal.

    public static final DeferredHolder<WandRod, WandRod> ROD_WILDWOOD = compatRod("wildwood",

            new HerbCore("wildwood_core"), "rod_wildwood");



    // Phase 9 (new, 0.11.0). BetterNether rubeus evens its vis out; BetterEnd jellyshroom turns falls into vis; NetherEx

    // wither bone drinks the Wither; Ice and Fire dragonbone eats dragon and dreadwood the undead it kills; Reliquary's

    // nebulous heart feeds on teleports. The event-fed cores do nothing on their own tick (WandBonusEvents).

    public static final DeferredHolder<WandRod, WandRod> ROD_RUBEUS = compatRod("rubeus", new BalanceCore(),

            "rod_rubeus");

    public static final DeferredHolder<WandRod, WandRod> ROD_JELLYSHROOM = compatRod("jellyshroom",

            (wand, player) -> { }, "rod_jellyshroom");

    public static final DeferredHolder<WandRod, WandRod> ROD_WITHER_BONE = compatRod("wither_bone",

            new WitherCore(), "rod_wither_bone");

    public static final DeferredHolder<WandRod, WandRod> ROD_DRAGONBONE = compatRod("dragonbone",

            new HerbCore("dragonbone_core"), "rods_iceandfire");

    public static final DeferredHolder<WandRod, WandRod> ROD_DREADWOOD = compatRod("dreadwood",

            (wand, player) -> { }, "rods_iceandfire");

    public static final DeferredHolder<WandRod, WandRod> ROD_NEBULOUS = compatRod("nebulous",

            (wand, player) -> { }, "rod_nebulous");

    // Malum compat (new, 0.17): a soulwood core eats Malum spirits as vis, each spirit for its own primal.
    public static final DeferredHolder<WandRod, WandRod> ROD_SOULWOOD = compatRod("soulwood",
            new HerbCore("soulwood_core"), "rod_soulwood");



    // Deeper compat caps (new, 0.10.0): volucite (Aerial Hell) cheaper aer. The rest cost as gold caps and are cheaper

    // only while their condition holds (WandBonusEvents): utherium (Undergarden) underground, voidic crystal

    // (Voidscape) over the void, zanite (Aether II) the emptier the wand, and Aerial Hell's arsonist metal while

    // burning, lunatic crystal under the night sky, shadow crystal in the dark.

    public static final DeferredHolder<WandCap, WandCap> CAP_VOLUCITE = cap("volucite");

    public static final DeferredHolder<WandCap, WandCap> CAP_UTHERIUM = cap("utherium");

    public static final DeferredHolder<WandCap, WandCap> CAP_ZANITE = cap("zanite");

    public static final DeferredHolder<WandCap, WandCap> CAP_VOIDIC = cap("voidic");

    public static final DeferredHolder<WandCap, WandCap> CAP_ARSONIST = cap("arsonist");

    public static final DeferredHolder<WandCap, WandCap> CAP_LUNATIC = cap("lunatic");

    public static final DeferredHolder<WandCap, WandCap> CAP_SHADOW = cap("shadow");

    // Phase 9 caps (0.11.0): cincinnasite (BetterNether) in bright light, terminite (BetterEnd) the lower your health,

    // thallasium (BetterEnd) in water or rain, luminous crystal (Apotheosis) with Luck, sunstone (Ars Magica Legacy) by

    // day. Aeternium (BetterEnd) is plainly better than thaumium; the Ice and Fire dragonsteels hold their element.

    public static final DeferredHolder<WandCap, WandCap> CAP_CINCINNASITE = cap("cincinnasite");

    public static final DeferredHolder<WandCap, WandCap> CAP_TERMINITE = cap("terminite");

    public static final DeferredHolder<WandCap, WandCap> CAP_THALLASIUM = cap("thallasium");

    public static final DeferredHolder<WandCap, WandCap> CAP_LUMINOUS = cap("luminous");
    // Thaumaturgic Tinkerer compat (new, 0.17): sinwoven caps cost less vis the more warp the caster carries
    // (event/WandBonusEvents).
    public static final DeferredHolder<WandCap, WandCap> CAP_SINWOVEN = cap("sinwoven");
    // Twilight Forest caps (new, 0.17): fiery refunds vis when a burning target dies, knightmetal hits armored targets
    // harder, steeleaf tops up terra in forests (compat/TwilightCompat).
    public static final DeferredHolder<WandCap, WandCap> CAP_FIERY = cap("fiery");
    public static final DeferredHolder<WandCap, WandCap> CAP_KNIGHTMETAL = cap("knightmetal");
    public static final DeferredHolder<WandCap, WandCap> CAP_STEELEAF = cap("steeleaf");
    // Undergarden Froststeel caps (new, 0.17): damaging spells chill and slow, twice as hard in the Undergarden
    // (cap_rules hit_effect).
    public static final DeferredHolder<WandCap, WandCap> CAP_FROSTSTEEL = cap("froststeel");
    // Voidscape caps (new, 0.19 on 1.21.1): ichor puts Voidscape's Ichor and a voidic hit on what damaging spells strike
    // (cap_rules hit_effect), titanite costs less vis the higher the caster's Voidscape paranoia (event/WandBonusEvents).
    public static final DeferredHolder<WandCap, WandCap> CAP_ICHOR = cap("ichor");
    public static final DeferredHolder<WandCap, WandCap> CAP_TITANITE = cap("titanite");

    public static final DeferredHolder<WandCap, WandCap> CAP_SUNSTONE = cap("sunstone");

    public static final DeferredHolder<WandCap, WandCap> CAP_AETERNIUM = cap("aeternium");

    public static final DeferredHolder<WandCap, WandCap> CAP_DRAGONSTEEL_FIRE = cap("dragonsteel_fire");

    public static final DeferredHolder<WandCap, WandCap> CAP_DRAGONSTEEL_ICE = cap("dragonsteel_ice");

    public static final DeferredHolder<WandCap, WandCap> CAP_DRAGONSTEEL_LIGHTNING = cap("dragonsteel_lightning");



    // Occultism compat (new): iesnium, the Otherworld metal. Every cost down a tenth, perditio a fifth; an otherworld

    // core under these caps refills to full.

    public static final DeferredHolder<WandCap, WandCap> CAP_IESNIUM = cap("iesnium");



    // FM: DarkWandCap("alchemical", 0.9, [WATER], 0.8, 7). Cheaper aqua; a blood core with these caps costs less LP.

    public static final DeferredHolder<WandCap, WandCap> CAP_ALCHEMICAL = cap("alchemical");

    // FM: DarkWandCap("vinteum", 0.9, 6). Every cost down a tenth; a witchwood core with these caps costs less mana.

    public static final DeferredHolder<WandCap, WandCap> CAP_VINTEUM = cap("vinteum");

    // FM: DarkWandCap("manasteel", 0.9, 6), ("elementium", 0.8, 9), ("terrasteel", 1.8, 1): terrasteel costs more, as in FM.

    // Manasteel and elementium caps lower a livingwood core's mana price. The inert caps are folded away.

    public static final DeferredHolder<WandCap, WandCap> CAP_MANASTEEL = cap("manasteel");

    public static final DeferredHolder<WandCap, WandCap> CAP_ELEMENTIUM = cap("elementium");

    public static final DeferredHolder<WandCap, WandCap> CAP_TERRASTEEL = cap("terrasteel");

    // Malum compat (new, 0.17): soul-stained steel caps give the caster soul ward when the wand's spells hit, and soul
    // ward capacity while the wand is in hand (event/WandBonusEvents).
    public static final DeferredHolder<WandCap, WandCap> CAP_SOUL_STAINED_STEEL = cap("soul_stained_steel");



    public static final DeferredItem<ItemWandRod> WAND_ROD_TAINTED = tab(item("wand_rod_tainted",

            p -> new ItemWandRod(p, ROD_TAINTED), p -> p.rarity(Rarity.UNCOMMON)));

    public static final DeferredItem<ItemWandRod> WAND_ROD_INFERNAL = tab(item("wand_rod_infernal",

            p -> new ItemWandRod(p, ROD_INFERNAL), p -> p.rarity(Rarity.UNCOMMON).fireResistant()));

    public static final DeferredItem<ItemWandRod> WAND_ROD_BLOOD = tab(item("wand_rod_blood",

            p -> new ItemWandRod(p, ROD_BLOOD), p -> p.rarity(Rarity.UNCOMMON)));

    /** FM WandCores:6, the Inert Blood Rod: the infusion's output, woken into a blood core at a Neo Vitae altar. */

    public static final DeferredItem<Item> WAND_ROD_BLOOD_INERT = tab(item("wand_rod_blood_inert", Item::new,

            p -> p.rarity(Rarity.UNCOMMON)));

    public static final DeferredItem<ItemWandRod> STAFF_ROD_BLOOD = tab(item("staff_rod_blood",

            p -> new ItemWandRod(p, ROD_BLOOD_STAFF), p -> p.rarity(Rarity.RARE)));

    public static final DeferredItem<ItemWandRod> WAND_ROD_WITCHWOOD = tab(item("wand_rod_witchwood",

            p -> new ItemWandRod(p, ROD_WITCHWOOD), p -> p.rarity(Rarity.UNCOMMON)));

    public static final DeferredItem<ItemWandRod> STAFF_ROD_WITCHWOOD = tab(item("staff_rod_witchwood",

            p -> new ItemWandRod(p, ROD_WITCHWOOD_STAFF), p -> p.rarity(Rarity.RARE)));

    public static final DeferredItem<ItemWandRod> WAND_ROD_OTHERWORLD = tab(item("wand_rod_otherworld",

            p -> new ItemWandRod(p, ROD_OTHERWORLD), p -> p.rarity(Rarity.UNCOMMON)));

    public static final DeferredItem<ItemWandRod> WAND_ROD_ROWAN = tab(item("wand_rod_rowan",

            p -> new ItemWandRod(p, ROD_ROWAN)));

    public static final DeferredItem<ItemWandRod> WAND_ROD_ALDER = tab(item("wand_rod_alder",

            p -> new ItemWandRod(p, ROD_ALDER)));

    public static final DeferredItem<ItemWandRod> WAND_ROD_HAWTHORN = tab(item("wand_rod_hawthorn",

            p -> new ItemWandRod(p, ROD_HAWTHORN)));

    public static final DeferredItem<ItemWandRod> WAND_ROD_DARKWOOD = tab(item("wand_rod_darkwood",

            p -> new ItemWandRod(p, ROD_DARKWOOD), p -> p.rarity(Rarity.UNCOMMON)));

    public static final DeferredItem<ItemWandRod> WAND_ROD_UNDEAD = tab(item("wand_rod_undead",

            p -> new ItemWandRod(p, ROD_UNDEAD)));

    public static final DeferredItem<ItemWandRod> WAND_ROD_STELLAR = tab(item("wand_rod_stellar",

            p -> new ItemWandRod(p, ROD_STELLAR), p -> p.rarity(Rarity.UNCOMMON)));

    public static final DeferredItem<ItemWandRod> WAND_ROD_GRONGLE = tab(item("wand_rod_grongle",

            p -> new ItemWandRod(p, ROD_GRONGLE)));

    public static final DeferredItem<ItemWandRod> WAND_ROD_THUNDER = tab(item("wand_rod_thunder",

            p -> new ItemWandRod(p, ROD_THUNDER), p -> p.rarity(Rarity.UNCOMMON)));

    public static final DeferredItem<ItemWandRod> WAND_ROD_SKYROOT = tab(item("wand_rod_skyroot",

            p -> new ItemWandRod(p, ROD_SKYROOT)));

    public static final DeferredItem<ItemWandRod> WAND_ROD_TIME = rodItem("time", ROD_TIME, Rarity.UNCOMMON);

    public static final DeferredItem<ItemWandRod> WAND_ROD_TRANSFORMATION = rodItem("transformation", ROD_TRANSFORMATION,

            Rarity.UNCOMMON);

    public static final DeferredItem<ItemWandRod> WAND_ROD_MINING = rodItem("mining", ROD_MINING, Rarity.COMMON);
    public static final DeferredItem<ItemWandRod> WAND_ROD_LIFEDRAIN = rodItem("lifedrain", ROD_LIFEDRAIN, Rarity.UNCOMMON);
    public static final DeferredItem<ItemWandRod> WAND_ROD_TWILIGHT = rodItem("twilight", ROD_TWILIGHT, Rarity.UNCOMMON);
    public static final DeferredItem<ItemWandRod> WAND_ROD_ZOMBIE = rodItem("zombie", ROD_ZOMBIE, Rarity.UNCOMMON);

    public static final DeferredItem<ItemWandRod> WAND_ROD_GOLDEN_BEECH = rodItem("golden_beech", ROD_GOLDEN_BEECH,

            Rarity.UNCOMMON);

    public static final DeferredItem<ItemWandRod> WAND_ROD_SHADOW_PINE = rodItem("shadow_pine", ROD_SHADOW_PINE, Rarity.COMMON);

    public static final DeferredItem<ItemWandRod> WAND_ROD_SMOGSTEM = rodItem("smogstem", ROD_SMOGSTEM, Rarity.COMMON);

    public static final DeferredItem<ItemWandRod> WAND_ROD_WISPROOT = rodItem("wisproot", ROD_WISPROOT, Rarity.UNCOMMON);

    public static final DeferredItem<ItemWandRod> WAND_ROD_VOID_WORM = rodItem("void_worm", ROD_VOID_WORM, Rarity.RARE);

    public static final DeferredItem<ItemWandRod> WAND_ROD_WILDWOOD = rodItem("wildwood", ROD_WILDWOOD, Rarity.UNCOMMON);

    public static final DeferredItem<ItemWandCap> WAND_CAP_VOLUCITE = capItem("volucite", CAP_VOLUCITE);

    public static final DeferredItem<ItemWandCap> WAND_CAP_UTHERIUM = capItem("utherium", CAP_UTHERIUM);

    public static final DeferredItem<ItemWandCap> WAND_CAP_ZANITE = capItem("zanite", CAP_ZANITE);

    public static final DeferredItem<ItemWandCap> WAND_CAP_VOIDIC = capItem("voidic", CAP_VOIDIC);

    public static final DeferredItem<ItemWandCap> WAND_CAP_ARSONIST = capItem("arsonist", CAP_ARSONIST);

    public static final DeferredItem<ItemWandCap> WAND_CAP_LUNATIC = capItem("lunatic", CAP_LUNATIC);

    public static final DeferredItem<ItemWandCap> WAND_CAP_SHADOW = capItem("shadow", CAP_SHADOW);

    public static final DeferredItem<ItemWandRod> WAND_ROD_RUBEUS = rodItem("rubeus", ROD_RUBEUS, Rarity.UNCOMMON);

    public static final DeferredItem<ItemWandRod> WAND_ROD_JELLYSHROOM = rodItem("jellyshroom", ROD_JELLYSHROOM, Rarity.UNCOMMON);

    public static final DeferredItem<ItemWandRod> WAND_ROD_WITHER_BONE = rodItem("wither_bone", ROD_WITHER_BONE, Rarity.UNCOMMON);

    public static final DeferredItem<ItemWandRod> WAND_ROD_DRAGONBONE = rodItem("dragonbone", ROD_DRAGONBONE, Rarity.RARE);

    public static final DeferredItem<ItemWandRod> WAND_ROD_DREADWOOD = rodItem("dreadwood", ROD_DREADWOOD, Rarity.UNCOMMON);

    public static final DeferredItem<ItemWandRod> WAND_ROD_NEBULOUS = rodItem("nebulous", ROD_NEBULOUS, Rarity.UNCOMMON);

    public static final DeferredItem<ItemWandCap> WAND_CAP_CINCINNASITE = capItem("cincinnasite", CAP_CINCINNASITE);

    public static final DeferredItem<ItemWandCap> WAND_CAP_TERMINITE = capItem("terminite", CAP_TERMINITE);

    public static final DeferredItem<ItemWandCap> WAND_CAP_THALLASIUM = capItem("thallasium", CAP_THALLASIUM);

    public static final DeferredItem<ItemWandCap> WAND_CAP_LUMINOUS = capItem("luminous", CAP_LUMINOUS);
    public static final DeferredItem<ItemWandCap> WAND_CAP_SINWOVEN = capItem("sinwoven", CAP_SINWOVEN);
    public static final DeferredItem<ItemWandCap> WAND_CAP_FIERY = capItem("fiery", CAP_FIERY);
    public static final DeferredItem<ItemWandCap> WAND_CAP_KNIGHTMETAL = capItem("knightmetal", CAP_KNIGHTMETAL);
    public static final DeferredItem<ItemWandCap> WAND_CAP_STEELEAF = capItem("steeleaf", CAP_STEELEAF);
    public static final DeferredItem<ItemWandCap> WAND_CAP_FROSTSTEEL = capItem("froststeel", CAP_FROSTSTEEL);
    public static final DeferredItem<ItemWandCap> WAND_CAP_ICHOR = capItem("ichor", CAP_ICHOR);
    public static final DeferredItem<ItemWandCap> WAND_CAP_TITANITE = capItem("titanite", CAP_TITANITE);
    // Twilight Forest trophy charges (new, 0.17): one is used up when a spell holding the matching trophy part is
    // inscribed (spell/TrophyTraitEffect).
    public static final DeferredItem<Item> TROPHY_CHARGE_NAGA = tab(item("trophy_charge_naga", Item::new,
            p -> p.rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<Item> TROPHY_CHARGE_LICH = tab(item("trophy_charge_lich", Item::new,
            p -> p.rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<Item> TROPHY_CHARGE_HYDRA = tab(item("trophy_charge_hydra", Item::new,
            p -> p.rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<Item> TROPHY_CHARGE_UR_GHAST = tab(item("trophy_charge_ur_ghast", Item::new,
            p -> p.rarity(Rarity.UNCOMMON)));
    // Twilight Ward (new, 0.17): carried in the Twilight Forest, it pays ordo vis to lift the locked-biome curses
    // (compat/TwilightCompat).
    public static final DeferredItem<Item> TWILIGHT_WARD = tab(item("twilight_ward", Item::new,
            p -> p.stacksTo(1).rarity(Rarity.UNCOMMON)));
    /** Witchery compat (0.17): a Demon Heart pact that holds warp still for a day. */
    public static final DeferredItem<com.forsakenmagic.item.WarpPactItem> WARP_PACT = tab(item("warp_pact",
            com.forsakenmagic.item.WarpPactItem::new, p -> p.stacksTo(16).rarity(Rarity.RARE)));
    /** Twilight Forest compat (0.17): shows taint and ores in a cone ahead. */
    public static final DeferredItem<com.forsakenmagic.item.MoonwormLanternItem> MOONWORM_LANTERN = tab(item("moonworm_lantern",
            com.forsakenmagic.item.MoonwormLanternItem::new, p -> p.stacksTo(1).rarity(Rarity.UNCOMMON)));
    /** Undergarden compat (0.17): vice crystals rotted with Utherium in the Infuser. */
    public static final DeferredItem<Item> ROTTEN_ENVY_CRYSTAL = tab(ITEMS.registerSimpleItem("rotten_envy_crystal"));
    public static final DeferredItem<Item> ROTTEN_GLUTTONY_CRYSTAL = tab(ITEMS.registerSimpleItem("rotten_gluttony_crystal"));
    public static final DeferredItem<Item> ROTTEN_GREED_CRYSTAL = tab(ITEMS.registerSimpleItem("rotten_greed_crystal"));
    public static final DeferredItem<Item> ROTTEN_LUST_CRYSTAL = tab(ITEMS.registerSimpleItem("rotten_lust_crystal"));
    public static final DeferredItem<Item> ROTTEN_PRIDE_CRYSTAL = tab(ITEMS.registerSimpleItem("rotten_pride_crystal"));
    public static final DeferredItem<Item> ROTTEN_SLOTH_CRYSTAL = tab(ITEMS.registerSimpleItem("rotten_sloth_crystal"));
    public static final DeferredItem<Item> ROTTEN_WRATH_CRYSTAL = tab(ITEMS.registerSimpleItem("rotten_wrath_crystal"));

    public static final DeferredItem<ItemWandCap> WAND_CAP_SUNSTONE = capItem("sunstone", CAP_SUNSTONE);

    public static final DeferredItem<ItemWandCap> WAND_CAP_AETERNIUM = capItem("aeternium", CAP_AETERNIUM);

    public static final DeferredItem<ItemWandCap> WAND_CAP_DRAGONSTEEL_FIRE = capItem("dragonsteel_fire", CAP_DRAGONSTEEL_FIRE);

    public static final DeferredItem<ItemWandCap> WAND_CAP_DRAGONSTEEL_ICE = capItem("dragonsteel_ice", CAP_DRAGONSTEEL_ICE);

    public static final DeferredItem<ItemWandCap> WAND_CAP_DRAGONSTEEL_LIGHTNING = capItem("dragonsteel_lightning",

            CAP_DRAGONSTEEL_LIGHTNING);

    public static final DeferredItem<ItemWandCap> WAND_CAP_IESNIUM = tab(item("wand_cap_iesnium",

            p -> new ItemWandCap(p, CAP_IESNIUM), p -> p.rarity(Rarity.UNCOMMON)));

    public static final DeferredItem<ItemWandCap> WAND_CAP_ALCHEMICAL = tab(item("wand_cap_alchemical",

            p -> new ItemWandCap(p, CAP_ALCHEMICAL), p -> p.rarity(Rarity.UNCOMMON)));

    public static final DeferredItem<ItemWandCap> WAND_CAP_VINTEUM = tab(item("wand_cap_vinteum",

            p -> new ItemWandCap(p, CAP_VINTEUM), p -> p.rarity(Rarity.UNCOMMON)));

    public static final DeferredItem<ItemWandRod> WAND_ROD_LIVINGWOOD = rodItem("livingwood", ROD_LIVINGWOOD, Rarity.UNCOMMON);

    public static final DeferredItem<ItemWandRod> WAND_ROD_DREAMWOOD = rodItem("dreamwood", ROD_DREAMWOOD, Rarity.UNCOMMON);

    public static final DeferredItem<ItemWandRod> STAFF_ROD_DREAMWOOD = tab(item("staff_rod_dreamwood",

            p -> new ItemWandRod(p, ROD_DREAMWOOD_STAFF), p -> p.rarity(Rarity.RARE)));

    public static final DeferredItem<ItemWandCap> WAND_CAP_MANASTEEL = capItem("manasteel", CAP_MANASTEEL);

    public static final DeferredItem<ItemWandCap> WAND_CAP_ELEMENTIUM = capItem("elementium", CAP_ELEMENTIUM);

    public static final DeferredItem<ItemWandCap> WAND_CAP_TERRASTEEL = capItem("terrasteel", CAP_TERRASTEEL);

    public static final DeferredItem<ItemWandRod> WAND_ROD_SOULWOOD = rodItem("soulwood", ROD_SOULWOOD, Rarity.UNCOMMON);

    public static final DeferredItem<ItemWandCap> WAND_CAP_SOUL_STAINED_STEEL = capItem("soul_stained_steel", CAP_SOUL_STAINED_STEEL);



    // ---- tools (FM ForbiddenItems: elemental/thaumium tool materials; FMMaterials keeps their numbers) ----

    public static final DeferredItem<TaintShovelItem> TAINT_SHOVEL = tab(item("taint_shovel",

            p -> new TaintShovelItem(FMMaterials.TAINTED, 1.5F, -3.0F, p), p -> p.rarity(Rarity.RARE)));

    public static final DeferredItem<Item> TAINT_PICKAXE = tab(item("taint_pickaxe", p -> new PickaxeItem(FMMaterials.TAINTED, p),

            p -> p.attributes(PickaxeItem.createAttributes(FMMaterials.TAINTED, 1.0F, -2.8F)).rarity(Rarity.RARE)));

    public static final DeferredItem<Item> SKULL_AXE = tab(item("skull_axe", p -> new SwordItem(FMMaterials.TAINTED, p),

            p -> p.attributes(SwordItem.createAttributes(FMMaterials.TAINTED, 3, -2.6F)).rarity(Rarity.UNCOMMON)));

    /** Thaumaturgic Tinkerer compat (new, 0.17): the Skulltaker remade in ichorium; better head odds (event/FMEvents). */
    public static final DeferredItem<Item> ICHORIUM_SKULL_AXE = tab(item("ichorium_skull_axe", p -> new SwordItem(FMMaterials.ICHORIUM, p),
            p -> p.attributes(SwordItem.createAttributes(FMMaterials.ICHORIUM, 3, -2.4F)).rarity(Rarity.EPIC)));

    public static final DeferredItem<MorphTools.Pick> MORPH_PICKAXE = tab(item("morph_pickaxe", MorphTools.Pick::new,

            p -> p.attributes(PickaxeItem.createAttributes(FMMaterials.MORPHIC, 1.0F, -2.8F)).rarity(Rarity.EPIC)));

    public static final DeferredItem<MorphTools.Sword> MORPH_SWORD = tab(item("morph_sword", MorphTools.Sword::new,

            p -> p.attributes(SwordItem.createAttributes(FMMaterials.MORPHIC, 3, -2.4F)).rarity(Rarity.EPIC)));

    public static final DeferredItem<MorphTools.Shovel> MORPH_SHOVEL = tab(item("morph_shovel",

            p -> new MorphTools.Shovel(FMMaterials.MORPHIC, 1.5F, -3.0F, p), p -> p.rarity(Rarity.EPIC)));

    public static final DeferredItem<MorphTools.Axe> MORPH_AXE = tab(item("morph_axe",

            p -> new MorphTools.Axe(FMMaterials.MORPHIC, 5.0F, -3.0F, p), p -> p.rarity(Rarity.EPIC)));

    /**
     * FM ItemDiabolistFork, now a spear in #fundamentum:spears. 1.21.1 has no vanilla spears, so it stays a sword with a block
     * of extra reach through fundamentum:spear_reach; sneak + use throws it (compat/FundamentumContent). It still imprints
     * mob crystals on a kill.
     */
    public static final DeferredItem<Item> DIABOLIST_FORK = tab(item("diabolist_fork", p -> new SwordItem(FMMaterials.FORK, p),
            p -> p.attributes(SwordItem.createAttributes(FMMaterials.FORK, 3, -2.4F).withModifierAdded(
                    com.fundamentum.spear.Spears.SPEAR_REACH, new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(MODID, "fork_reach"), 1.0,
                            net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE),
                    net.minecraft.world.entity.EquipmentSlotGroup.MAINHAND)).rarity(Rarity.UNCOMMON)));
    /**
     * FM ItemRidingCrop, now a short stiff Fundamentum whip (compat/FundamentumContent); no attack modifiers of its own. A plain
     * TieredItem on the crop material keeps its 59 uses, leather repair and enchantability 15, since 1.21.1 has no
     * repairable or enchantable item properties.
     */
    public static final DeferredItem<Item> RIDING_CROP = tab(item("riding_crop", p -> new TieredItem(FMMaterials.CROP, p)));
    /** Reaper of Sins (new): a Fundamentum scythe, its moves in data/forsakenmagic/fundamentum/scythes/reaper_of_sins.json. */
    public static final DeferredItem<Item> REAPER_OF_SINS = tab(item("reaper_of_sins", p -> new SwordItem(FMMaterials.FORK, p),
            p -> p.attributes(SwordItem.createAttributes(FMMaterials.FORK, 4, -2.9F)).rarity(Rarity.RARE)));
    /**
     * Demonic whips (new, 0.18): Fundamentum whips a step above the Riding Crop (compat/FundamentumContent), their numbers
     * in data/forsakenmagic/fundamentum/whips. Plain TieredItems on the whip material for uses, leather repair and
     * enchantability, like the crop; no attack modifiers of their own.
     */
    public static final DeferredItem<Item> BARBED_TAIL = demonicWhip("barbed_tail");
    public static final DeferredItem<Item> SPINE_LASH = demonicWhip("spine_lash");
    public static final DeferredItem<Item> EMBER_SCOURGE = demonicWhip("ember_scourge");

    private static DeferredItem<Item> demonicWhip(String name) {
        return tab(item(name, p -> new TieredItem(FMMaterials.DEMONIC_WHIP, p), p -> p.rarity(Rarity.UNCOMMON)));
    }

    /**
     * Ritual knife (new, 0.18): a Fundamentum thrown weapon (#fundamentum:thrown) that sticks in what it hits and is used
     * up; its numbers are in data/forsakenmagic/fundamentum/thrown/ritual_knife.json.
     */
    public static final DeferredItem<ThrownWeaponItem> RITUAL_KNIFE = tab(item("ritual_knife", ThrownWeaponItem::new,
            p -> p.stacksTo(16)));

    /**
     * Vice robes (new, 0.18; full sets 0.19): hood, robe, leggings and boots for each sin (item/FMArmor). Worn, each piece
     * counts toward its sin's aspect discount like the ring (data/fundamentum/data_maps); the robe also carries the sin
     * perk (item/RobePerks). The robe, hood and boots use their own models (client/ViceRobeModels).
     */
    public static final DeferredItem<ArmorItem> HOOD_WRATH = vice("hood", "wrath", ArmorItem.Type.HELMET);
    public static final DeferredItem<ArmorItem> ROBE_WRATH = vice("robe", "wrath", ArmorItem.Type.CHESTPLATE);
    public static final DeferredItem<ArmorItem> LEGGINGS_WRATH = vice("leggings", "wrath", ArmorItem.Type.LEGGINGS);
    public static final DeferredItem<ArmorItem> BOOTS_WRATH = vice("boots", "wrath", ArmorItem.Type.BOOTS);
    public static final DeferredItem<ArmorItem> HOOD_ENVY = vice("hood", "envy", ArmorItem.Type.HELMET);
    public static final DeferredItem<ArmorItem> ROBE_ENVY = vice("robe", "envy", ArmorItem.Type.CHESTPLATE);
    public static final DeferredItem<ArmorItem> LEGGINGS_ENVY = vice("leggings", "envy", ArmorItem.Type.LEGGINGS);
    public static final DeferredItem<ArmorItem> BOOTS_ENVY = vice("boots", "envy", ArmorItem.Type.BOOTS);
    public static final DeferredItem<ArmorItem> HOOD_GLUTTONY = vice("hood", "gluttony", ArmorItem.Type.HELMET);
    public static final DeferredItem<ArmorItem> ROBE_GLUTTONY = vice("robe", "gluttony", ArmorItem.Type.CHESTPLATE);
    public static final DeferredItem<ArmorItem> LEGGINGS_GLUTTONY = vice("leggings", "gluttony", ArmorItem.Type.LEGGINGS);
    public static final DeferredItem<ArmorItem> BOOTS_GLUTTONY = vice("boots", "gluttony", ArmorItem.Type.BOOTS);
    public static final DeferredItem<ArmorItem> HOOD_GREED = vice("hood", "greed", ArmorItem.Type.HELMET);
    public static final DeferredItem<ArmorItem> ROBE_GREED = vice("robe", "greed", ArmorItem.Type.CHESTPLATE);
    public static final DeferredItem<ArmorItem> LEGGINGS_GREED = vice("leggings", "greed", ArmorItem.Type.LEGGINGS);
    public static final DeferredItem<ArmorItem> BOOTS_GREED = vice("boots", "greed", ArmorItem.Type.BOOTS);
    public static final DeferredItem<ArmorItem> HOOD_LUST = vice("hood", "lust", ArmorItem.Type.HELMET);
    public static final DeferredItem<ArmorItem> ROBE_LUST = vice("robe", "lust", ArmorItem.Type.CHESTPLATE);
    public static final DeferredItem<ArmorItem> LEGGINGS_LUST = vice("leggings", "lust", ArmorItem.Type.LEGGINGS);
    public static final DeferredItem<ArmorItem> BOOTS_LUST = vice("boots", "lust", ArmorItem.Type.BOOTS);
    public static final DeferredItem<ArmorItem> HOOD_PRIDE = vice("hood", "pride", ArmorItem.Type.HELMET);
    public static final DeferredItem<ArmorItem> ROBE_PRIDE = vice("robe", "pride", ArmorItem.Type.CHESTPLATE);
    public static final DeferredItem<ArmorItem> LEGGINGS_PRIDE = vice("leggings", "pride", ArmorItem.Type.LEGGINGS);
    public static final DeferredItem<ArmorItem> BOOTS_PRIDE = vice("boots", "pride", ArmorItem.Type.BOOTS);
    public static final DeferredItem<ArmorItem> HOOD_SLOTH = vice("hood", "sloth", ArmorItem.Type.HELMET);
    public static final DeferredItem<ArmorItem> ROBE_SLOTH = vice("robe", "sloth", ArmorItem.Type.CHESTPLATE);
    public static final DeferredItem<ArmorItem> LEGGINGS_SLOTH = vice("leggings", "sloth", ArmorItem.Type.LEGGINGS);
    public static final DeferredItem<ArmorItem> BOOTS_SLOTH = vice("boots", "sloth", ArmorItem.Type.BOOTS);

    private static DeferredItem<ArmorItem> vice(String piece, String sin, ArmorItem.Type type) {
        var material = com.forsakenmagic.item.FMArmor.robe(sin);
        DeferredItem<ArmorItem> item = tab(item(piece + "_" + sin,
                p -> new ArmorItem(material, type, p),
                p -> p.durability(type.getDurability(com.forsakenmagic.item.FMArmor.ROBE_DURABILITY)).rarity(Rarity.UNCOMMON)));
        VICE_PIECES.add(item);
        return item;
    }

    // ---- phase 4: scribing tools, worn items ----

    /** FM ItemCrystalwell: 100 uses of scribing tools that refill themselves. */

    public static final DeferredItem<CrystalwellItem> CRYSTALWELL = tab(item("crystalwell", CrystalwellItem::new,

            p -> p.durability(100).rarity(Rarity.UNCOMMON)));

    /** FM ItemPrimewell: scribing tools that never run dry. */

    public static final DeferredItem<com.forsakenmagic.item.PrimewellItem> PRIMEWELL = tab(item("primewell",
            com.forsakenmagic.item.PrimewellItem::new,
            p -> p.durability(100).component(DataComponents.UNBREAKABLE, new Unbreakable(true)).rarity(Rarity.EPIC)));
    /**
     * Corrupted Primewell (new, 0.17): a Primewell from the Hephaestus Forge. Same endless ink; at a research table it
     * spares more aspects and each aspect drawn may give warp (item.CorruptedPrimewell, compatmixin.ResearchTableMixin).
     */
    public static final DeferredItem<com.forsakenmagic.item.PrimewellItem> CORRUPTED_PRIMEWELL = tab(item("corrupted_primewell",
            com.forsakenmagic.item.PrimewellItem::new,
            p -> p.durability(100).component(DataComponents.UNBREAKABLE, new Unbreakable(true)).rarity(Rarity.EPIC)));

    /**
     * FM ItemManaInkwell, Botanurgist's Inkwell: scribing tools whose ink is Botania mana. A mana pool fills it like a mana
     * tablet (compat/botania InkwellMana, registered only with Botania); each use of ink spends mana_inkwell.mana_per_ink.
     */
    public static final DeferredItem<com.forsakenmagic.item.ManaInkwellItem> MANA_INKWELL = tab(item("mana_inkwell",
            com.forsakenmagic.item.ManaInkwellItem::new,
            p -> p.durability(com.forsakenmagic.item.ManaInkwellItem.USES).rarity(Rarity.UNCOMMON)));

    /**
     * Sin foci (new, 0.17): Thaumaturge spell foci bound to one sin, made in the infusion matrix. Limits are the data map
     * thaumaturge:spell_focus, what each favours and taxes is forsakenmagic:sin_focus.
     */
    public static final List<DeferredItem<com.forsakenmagic.item.SinFocusItem>> SIN_FOCI = List.of(sinFocus("wrath"), sinFocus("envy"),
            sinFocus("pride"), sinFocus("lust"), sinFocus("sloth"), sinFocus("greed"), sinFocus("gluttony"));

    private static DeferredItem<com.forsakenmagic.item.SinFocusItem> sinFocus(String sin) {
        return tab(item("sin_focus_" + sin, p -> new com.forsakenmagic.item.SinFocusItem(sin, p), p -> p.stacksTo(1).rarity(Rarity.UNCOMMON)));
    }

    public static final DeferredItem<Item> RING_NUTRITION = tab(item("ring_nutrition", Item::new,

            p -> p.stacksTo(1).rarity(Rarity.UNCOMMON)));
    // Sin rings (new): Curios rings; what each takes off which aspect is the fundamentum:aspect_discount data map.
    public static final DeferredItem<Item> RING_WRATH = sinRing("wrath");
    public static final DeferredItem<Item> RING_ENVY = sinRing("envy");
    public static final DeferredItem<Item> RING_PRIDE = sinRing("pride");
    public static final DeferredItem<Item> RING_LUST = sinRing("lust");
    public static final DeferredItem<Item> RING_SLOTH = sinRing("sloth");
    public static final DeferredItem<Item> RING_GREED = sinRing("greed");
    public static final DeferredItem<Item> RING_GLUTTONY = sinRing("gluttony");

    public static final DeferredItem<SubCollarItem> SUB_COLLAR = tab(item("sub_collar", SubCollarItem::new,

            p -> p.stacksTo(1).rarity(Rarity.RARE)));

    // FM ItemMobCrystal: empty until a Diabolist Fork kill imprints a mob on it.

    public static final DeferredItem<MobCrystalItem> MOB_CRYSTAL = tab(item("mob_crystal", MobCrystalItem::new,

            p -> p.stacksTo(1).rarity(Rarity.UNCOMMON)));
    /** Bound Djinni (new, 0.17): an Occultism djinni ritual makes it; used on a Wrath Cage it gathers the spawns' drops (block.CageDjinni). */
    public static final DeferredItem<Item> BOUND_DJINNI = tab(item("bound_djinni", Item::new,
            p -> p.stacksTo(1).rarity(Rarity.RARE)));



    // ---- phase 5: Neo Vitae (the Eldritch Blood Orb lives in compat.NeoVitaeContent) ----

    /** FM FMResource:3: dropped by tainted mobs a player kills while they are weakened (a loot modifier). */

    public static final DeferredItem<Item> TAINTED_BLOOD_SHARD = tab(ITEMS.registerSimpleItem("tainted_blood_shard"));

    /** FM ItemBloodwell: five uses, refilled from the soul network. */

    public static final DeferredItem<BloodwellItem> BLOODWELL = tab(item("bloodwell", BloodwellItem::new,

            p -> p.durability(5).rarity(Rarity.UNCOMMON)));

    /** FM ItemBoundwell: a hundred uses, refilled all at once for 10000 LP. */

    public static final DeferredItem<BoundwellItem> BOUNDWELL = tab(item("boundwell", BoundwellItem::new,

            p -> p.durability(100).rarity(Rarity.RARE)));

    /** FM ItemBloodRapier. Warp 2 (IWarpingGear) is Thaumaturge's stack_warp component. */

    public static final DeferredItem<BloodRapierItem> BLOOD_RAPIER = tab(item("blood_rapier", BloodRapierItem::new,

            p -> p.attributes(SwordItem.createAttributes(FMMaterials.BLOODSUCKER, 3, -1.4F)).rarity(Rarity.RARE)

                    .component(TTDataComponents.STACK_WARP.get(), 2)));



    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.forsakenmagic"))
            .icon(() -> new ItemStack(SHARDS.get(0).get()))
            .displayItems((params, out) -> {
                params.holders().lookup(com.leclowndu93150.thaumaturge.api.aspect.IAspect.REGISTRY_KEY).ifPresent(reg -> {
                    for (var key : List.of(com.forsakenmagic.event.FMEvents.IRA, com.forsakenmagic.event.FMEvents.INVIDIA,
                            com.leclowndu93150.thaumaturge.api.aspect.TTAspects.VITIUM, com.forsakenmagic.event.FMEvents.SUPERBIA,
                            com.forsakenmagic.event.FMEvents.LUXURIA, com.forsakenmagic.event.FMEvents.DESIDIA,
                            com.forsakenmagic.event.FMEvents.DESIDERIUM, com.forsakenmagic.event.FMEvents.GULA)) {
                        reg.get(key).ifPresent(h -> out.accept(com.leclowndu93150.thaumaturge.api.essentia.EssentiaCrystalAccess.create(h, 1)));
                    }
                });
                TAB_ITEMS.forEach(i -> out.accept(i.get()));
            })
            .build());



    private FMRegistry() {

    }



    private static WandRod makeRod(String name, net.minecraft.resources.ResourceLocation texture,
            com.leclowndu93150.thaumaturge.api.wands.IWandRodOnUpdate update, boolean glow, boolean staff, boolean runes,
            net.minecraft.resources.ResourceLocation research) {
        PartRules.Rod rules = PartRules.initialRod(name);
        return new WandRod(rules.capacity(), rules.craftCost(), texture, update, glow, staff, runes, research);
    }

    private static DeferredHolder<WandRod, WandRod> witchRod(String wood) {
        return compatRod(wood, com.forsakenmagic.compat.WitcheryCompat::witchRodUpdate, "rods_witchery");
    }

    private static DeferredHolder<WandRod, WandRod> compatRod(String wood,
            com.leclowndu93150.thaumaturge.api.wands.IWandRodOnUpdate update, String research) {
        return RODS.register(wood, () -> makeRod(wood, ForsakenMagic.id("textures/models/wand_rod_" + wood + ".png"),
                update, false, false, false, ForsakenMagic.id(research)));
    }

    private static DeferredItem<ItemWandRod> rodItem(String wood, DeferredHolder<WandRod, WandRod> rod, Rarity rarity) {

        return tab(item("wand_rod_" + wood, p -> new ItemWandRod(p, rod), p -> p.rarity(rarity)));

    }



    private static DeferredHolder<WandCap, WandCap> cap(String metal) {
        return CAPS.register(metal, () -> {
            PartRules.Cap rules = PartRules.initialCap(metal);
            return new WandCap(rules.base(), rules.aspects(), rules.special(), rules.craftCost(),
                    ForsakenMagic.id("textures/models/wand_cap_" + metal + ".png"));
        });
    }

    private static DeferredItem<ItemWandCap> capItem(String metal, DeferredHolder<WandCap, WandCap> cap) {

        return tab(item("wand_cap_" + metal, p -> new ItemWandCap(p, cap), p -> p.rarity(Rarity.UNCOMMON)));

    }



    private static DeferredItem<Item> vice(String vice) {

        return tab(ITEMS.registerSimpleItem(vice + "_shard"));

    }



    /** The deadly shard of {@code vice} (wrath, envy, taint, pride, lust, sloth, greed). */

    public static Item shard(String vice) {

        return BuiltInRegistries.ITEM.get(ForsakenMagic.id(vice + "_shard"));

    }



    static <I extends Item> DeferredItem<I> item(String name, Function<Item.Properties, ? extends I> factory) {

        return item(name, factory, p -> p);

    }



    static <I extends Item> DeferredItem<I> item(String name, Function<Item.Properties, ? extends I> factory,

            UnaryOperator<Item.Properties> props) {

        return ITEMS.register(name, () -> factory.apply(props.apply(new Item.Properties())));

    }



    public static <T extends Item> DeferredItem<T> tab(DeferredItem<T> item) {

        TAB_ITEMS.add(item);

        return item;

    }

    private static DeferredItem<Item> sinRing(String sin) {
        return tab(item("ring_" + sin, Item::new, p -> p.stacksTo(1).rarity(Rarity.UNCOMMON)));
    }



    static void register(IEventBus bus) {

        FMBlocks.init();

        FMBlocks.register(bus);

        ITEMS.register(bus);

        RODS.register(bus);

        CAPS.register(bus);

        TABS.register(bus);

    }

}

