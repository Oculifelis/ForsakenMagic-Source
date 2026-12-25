package com.forsakenmagic;

import com.forsakenmagic.compat.FMCompat;

import com.forsakenmagic.block.WrathCageBlockEntity;
import com.forsakenmagic.item.MobCrystalItem;
import com.leclowndu93150.thaumaturge.api.entity.trait.MobTraits;
import com.leclowndu93150.thaumaturge.registry.TTMobTraits;
import com.forsakenmagic.data.FMTuning;
import com.forsakenmagic.event.FMCurioEvents;
import com.forsakenmagic.wand.BalanceCore;
import com.forsakenmagic.wand.PartRules;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaCrystalAccess;
import com.leclowndu93150.thaumaturge.content.infusion.InfusionInput;
import com.leclowndu93150.thaumaturge.content.infusion.InfusionRecipe;
import com.leclowndu93150.thaumaturge.content.spell.casting.SpellCasting;
import com.leclowndu93150.thaumaturge.content.wands.ItemWand;
import com.leclowndu93150.thaumaturge.content.wands.WandVisHelper;
import com.leclowndu93150.thaumaturge.api.capability.IPlayerKnowledge;
import com.leclowndu93150.thaumaturge.api.spell.CastStyle;
import com.leclowndu93150.thaumaturge.api.spell.Spell;
import com.leclowndu93150.thaumaturge.api.spell.SpellNode;
import com.leclowndu93150.thaumaturge.api.spell.Spells;
import com.leclowndu93150.thaumaturge.api.spell.part.SpellPart;
import com.leclowndu93150.thaumaturge.content.research.PlayerKnowledge;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/**
 * Runtime self-checks, run once the dev server has started when the JVM has {@code -Dforsakenmagic.selftest=true}
 * (only the Gradle server run sets it). Logs one {@code SELFTEST PASS} or {@code SELFTEST FAIL} line per check.
 */
final class SelfTest {
    private SelfTest() {
    }

    static void register() {
        if (Boolean.getBoolean("forsakenmagic.selftest")) {
            NeoForge.EVENT_BUS.addListener((ServerStartedEvent e) -> {
                run(e.getServer().registryAccess());
                runAuditFixes(e.getServer().overworld());
                checkResearchMigration();
                checkViceCrafts(e.getServer().overworld());
                report(BuiltInRegistries.ITEM.getHolder(ForsakenMagic.id("wand_rod_witchwood"))
                        .map(h -> h.value() == FMRegistry.WAND_ROD_INFERNAL.get()).orElse(false),
                        "Concilium Witchwood trade resolves", "infernal rod");
                var level = e.getServer().overworld();
                var player = net.neoforged.neoforge.common.util.FakePlayerFactory.getMinecraft(level);
                var item = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("thaumaturge", "wand"));
                var wand = ItemWand.create(item, FMRegistry.CAP_ALCHEMICAL.get(), FMRegistry.ROD_INFERNAL.get(), false);
                item.onUseTick(level, player, wand, 19);
                report(!SpellCasting.channels(ItemStack.EMPTY), "unfocused wand loads SpellCasting", "empty focus");
                checkPaidSpell(e.getServer().overworld());
            });
        }
    }

    private static void run(HolderLookup.Provider reg) {
        try {
            Supplier<BlockEntity> cage = () -> new WrathCageBlockEntity(BlockPos.ZERO, FMBlocks.WRATH_CAGE.get().defaultBlockState());
            check(reg, "wrath_cage mode by name + slothful fuel", cage, tag("Mode", "desidia", "Fuel", 3, "Slothful", true, "Delay", 250),
                    tag("Mode", "desidia", "Fuel", 3, "Slothful", true, "Delay", 250));
            check(reg, "wrath_cage spent fuel drops slothful", cage, tag("Mode", "ira", "Fuel", 0, "Slothful", true),
                    tag("Mode", "ira"), "Fuel", "Slothful");
            check(reg, "wrath_cage tainted imprint survives save and reload", cage, tag("Mob", "minecraft:pig", "Tainted", true),
                    tag("Mob", "minecraft:pig", "Tainted", true));
            check(reg, "wrath_cage old imprint stays ordinary", cage, tag("Mob", "minecraft:pig"), tag("Mob", "minecraft:pig"), "Tainted");
            check(reg, "wrath_cage default", cage, tag(), tag("Mode", "mob", "Delay", 20), "Fuel", "Slothful");

            // Primewell must stay at 0 damage even when Thaumaturge calls setDamageValue directly.
            ItemStack primewell = new ItemStack(FMRegistry.PRIMEWELL.get());
            primewell.setDamageValue(50);
            report(primewell.getDamageValue() == 0, "primewell stays full ink", "damage=" + primewell.getDamageValue());

            // BalanceCore centivis math: no oscillation below 200 cv, exact 100 cv transfer above 200 cv, exact ceiling clamp.
            var wandItem = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("thaumaturge", "wand"));
            ItemStack rubeus = ItemWand.create(wandItem, FMRegistry.CAP_ALCHEMICAL.get(), FMRegistry.ROD_RUBEUS.get(), false);
            int ceiling = (int) (WandVisHelper.getMaxVis(rubeus) * FMTuning.get("rubeus_core.fill"));
            for (var p : TTAspects.PRIMALS) WandVisHelper.storeVis(rubeus, p, ceiling + 500);
            WandVisHelper.storeVis(rubeus, TTAspects.IGNIS, ceiling + 650);
            BalanceCore.balance(rubeus);
            boolean noOsc = WandVisHelper.getVis(rubeus, TTAspects.IGNIS) == ceiling + 650
                    && WandVisHelper.getVis(rubeus, TTAspects.AER) == ceiling + 500;
            WandVisHelper.storeVis(rubeus, TTAspects.IGNIS, ceiling + 750);
            BalanceCore.balance(rubeus);
            boolean xfer = WandVisHelper.getVis(rubeus, TTAspects.IGNIS) == ceiling + 650
                    && WandVisHelper.getVis(rubeus, TTAspects.AER) == ceiling + 600;
            for (var p : TTAspects.PRIMALS) WandVisHelper.storeVis(rubeus, p, ceiling - 25);
            BalanceCore.balance(rubeus);
            boolean clamp = WandVisHelper.getVis(rubeus, TTAspects.AER) == ceiling;
            report(noOsc && xfer && clamp, "balance_core centivis math",
                    "ceiling=" + ceiling + " noOsc=" + noOsc + " xfer=" + xfer + " clamp=" + clamp);

            // PartRules resolves Infernal passive Ignis.
            ItemStack infernal = ItemWand.create(wandItem, FMRegistry.CAP_ALCHEMICAL.get(), FMRegistry.ROD_INFERNAL.get(), false);
            boolean infernalPassive = PartRules.rod(infernal).passive()
                    .map(p -> p.aspect().equals(TTAspects.IGNIS)).orElse(false);
            report(infernalPassive, "part_rules infernal passive ignis", "passive=" + PartRules.rod(infernal).passive());

            // All 8 vice crystals resolve to valid essentia crystal stacks.
            var aspectReg = reg.lookupOrThrow(IAspect.REGISTRY_KEY);
            var vices = viceAspects();
            int validCrystals = 0;
            for (var key : vices) {
                var holder = aspectReg.get(key).orElse(null);
                if (holder != null && !EssentiaCrystalAccess.create(holder, 1).isEmpty()) validCrystals++;
            }
            report(validCrystals == 8, "vice crystals resolve all 8 aspects", validCrystals + "/8");

            // Taint tag integration with Thaumaturge.
            var ttBlocks = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("thaumaturge", "taint_blocks"));
            var ttTools = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("thaumaturge", "taint_tools"));
            boolean tagsOk = BuiltInRegistries.BLOCK.wrapAsHolder(FMBlocks.TAINT_LOG.get()).is(ttBlocks)
                    && BuiltInRegistries.ITEM.wrapAsHolder(FMRegistry.TAINT_SHOVEL.get()).is(ttTools)
                    && BuiltInRegistries.ITEM.wrapAsHolder(FMRegistry.TAINT_PICKAXE.get()).is(ttTools);
            report(tagsOk, "taint tags wired to thaumaturge", "ok=" + tagsOk);

            // Dragonsteel caps carry their element, and the cap_rules codec checks pack values.
            var fire = PartRules.cap(FMRegistry.CAP_DRAGONSTEEL_FIRE.get()).hitEffect();
            var ice = PartRules.cap(FMRegistry.CAP_DRAGONSTEEL_ICE.get()).hitEffect();
            var shock = PartRules.cap(FMRegistry.CAP_DRAGONSTEEL_LIGHTNING.get()).hitEffect();
            boolean elements = fire.map(e -> e.type() == PartRules.Element.FIRE).orElse(false)
                    && ice.map(e -> e.type() == PartRules.Element.ICE).orElse(false)
                    && shock.map(e -> e.type() == PartRules.Element.LIGHTNING).orElse(false);
            report(elements, "dragonsteel caps hit with fire, ice and lightning", fire + " " + ice + " " + shock);
            String plainCap = "{\"base\":1,\"special\":0,\"aspects\":[],\"craft_cost\":6";
            boolean plainOk = PartRules.Cap.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE,
                    com.google.gson.JsonParser.parseString(plainCap + "}")).result().map(c -> c.hitEffect().isEmpty()).orElse(false);
            boolean badDuration = PartRules.Cap.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE, com.google.gson.JsonParser.parseString(
                    plainCap + ",\"hit_effect\":{\"type\":\"fire\",\"duration\":0,\"strength\":1}}")).error().isPresent();
            boolean badType = PartRules.Cap.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE, com.google.gson.JsonParser.parseString(
                    plainCap + ",\"hit_effect\":{\"type\":\"poison\",\"duration\":20,\"strength\":1}}")).error().isPresent();
            report(plainOk && badDuration && badType, "cap_rules hit_effect is optional and validated",
                    "plain=" + plainOk + " badDuration=" + badDuration + " badType=" + badType);

            // Botania flowers on 1.21.1 must use their own block loot tables, never minecraft:blocks/poppy.
            if (FMCompat.enabled("botania")) {
                List<String> flowers = List.of("bloodthorn", "euclidaisy", "tainthistle", "whisperweed");
                int ownLoot = 0;
                for (String name : flowers) {
                    var block = BuiltInRegistries.BLOCK.get(ForsakenMagic.id(name));
                    if (block.getLootTable().location().equals(ForsakenMagic.id("blocks/" + name))) ownLoot++;
                }
                report(ownLoot == 4, "botania flowers use own loot tables", ownLoot + "/4");
            }
        } catch (Exception ex) {
            ForsakenMagic.LOG.error("SELFTEST FAIL crashed", ex);
        }
    }

    /** Educational pays only for monsters; the Collar of Pain tops up a wand short by less than one vis. */
    private static void runAuditFixes(ServerLevel level) {
        try {
            for (var type : List.of(EntityType.PIG, EntityType.SHEEP, EntityType.COW, EntityType.CHICKEN, EntityType.VILLAGER)) {
                var animal = type.create(level);
                var cage = new WrathCageBlockEntity(BlockPos.ZERO, FMBlocks.WRATH_CAGE.get().defaultBlockState());
                boolean healthy = animal != null && !MobCrystalItem.canImprintTaint(animal);
                boolean infected = healthy && MobTraits.add(animal, TTMobTraits.TAINTED) && MobCrystalItem.canImprintTaint(animal);
                cage.swapMob(type, infected);
                boolean vitium = cage.mobAspect().equals(TTAspects.VITIUM);
                ItemStack returned = cage.swapMob(type);
                report(infected && vitium && MobCrystalItem.isTainted(returned) && MobCrystalItem.mob(returned).orElse(null) == type,
                        "tainted cage imprint", type.toString());
            }
            var zombie = EntityType.ZOMBIE.create(level);
            var cow = EntityType.COW.create(level);
            var villager = EntityType.VILLAGER.create(level);
            boolean edu = FMEnchantments.paysEducational(zombie) && !FMEnchantments.paysEducational(cow)
                    && !FMEnchantments.paysEducational(villager);
            report(edu, "educational pays only for monsters", "zombie/cow/villager=" + FMEnchantments.paysEducational(zombie)
                    + "/" + FMEnchantments.paysEducational(cow) + "/" + FMEnchantments.paysEducational(villager));

            var wandItem = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("thaumaturge", "wand"));
            ItemStack wand = ItemWand.create(wandItem, FMRegistry.CAP_ALCHEMICAL.get(), FMRegistry.ROD_RUBEUS.get(), false);
            int cap = WandVisHelper.getMaxVis(wand);
            WandVisHelper.storeVis(wand, TTAspects.AER, cap - 50);
            boolean shortHalf = FMCurioEvents.hasRoom(wand, TTAspects.AER);
            WandVisHelper.storeVis(wand, TTAspects.AER, cap);
            boolean full = FMCurioEvents.hasRoom(wand, TTAspects.AER);
            boolean plain = FMCurioEvents.hasRoom(new ItemStack(FMRegistry.PRIMEWELL.get()), TTAspects.AER);
            report(shortHalf && !full && !plain, "sub_collar finds wand short by half a vis",
                    "cap=" + cap + " short50=" + shortHalf + " full=" + full + " nonWand=" + plain);
        } catch (Exception ex) {
            ForsakenMagic.LOG.error("SELFTEST FAIL audit fixes crashed", ex);
        }
    }

    private static void checkResearchMigration() {
        var backing = new PlayerKnowledge();
        var knowledge = IPlayerKnowledge.viewOf(backing);
        var base = ForsakenMagic.id("rod_infernal");
        var legacy = ForsakenMagic.legacyId("rod_tainted");
        var merged = ForsakenMagic.id("rods_forsaken");
        knowledge.addResearch(base);
        knowledge.addResearch(legacy);
        knowledge.setResearchStage(base, 2);
        knowledge.setResearchStage(legacy, 1);
        backing.markComplete(legacy);
        int migrated = LegacyIds.migrate(knowledge, backing::markComplete);
        if (migrated != 2 || !knowledge.isResearchComplete(merged) || knowledge.researchStage(merged) < 2
                || knowledge.researchList().contains(base) || knowledge.researchList().contains(legacy)
                || LegacyIds.migrate(knowledge, backing::markComplete) != 0) {
            throw new IllegalStateException("Research migration must retain progress and completion and be safe to repeat");
        }
        report(true, "merged rod research survives migration", merged.toString());
    }

    private static ItemStack craft(ServerLevel level, ItemStack... stacks) {
        var input = CraftingInput.of(stacks.length, 1, List.of(stacks));
        return level.getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level)
                .map(r -> r.value().assemble(input, level.registryAccess())).orElse(ItemStack.EMPTY);
    }

    private static List<ResourceKey<IAspect>> viceAspects() {
        return List.of(ResourceKey.create(IAspect.REGISTRY_KEY, ForsakenMagic.id("ira")),
                ResourceKey.create(IAspect.REGISTRY_KEY, ForsakenMagic.id("invidia")),
                ResourceKey.create(IAspect.REGISTRY_KEY, ForsakenMagic.id("superbia")),
                ResourceKey.create(IAspect.REGISTRY_KEY, ForsakenMagic.id("luxuria")),
                ResourceKey.create(IAspect.REGISTRY_KEY, ForsakenMagic.id("desidia")),
                ResourceKey.create(IAspect.REGISTRY_KEY, ForsakenMagic.id("gula")),
                TTAspects.DESIDERIUM, TTAspects.VITIUM);
    }

    private static boolean matchesInfusion(ServerLevel level, String path, ItemStack base, List<ItemStack> components) {
        var id = ForsakenMagic.id("infusion/" + path);
        return level.getServer().getRecipeManager().byKey(id)
                .map(holder -> holder.value() instanceof InfusionRecipe infusion
                        && infusion.matches(new InfusionInput(base, components), level)).orElse(false);
    }

    private static void checkViceCrafts(ServerLevel level) {
        var aspects = level.registryAccess().lookupOrThrow(IAspect.REGISTRY_KEY);
        var blank = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("thaumaturge", "seal_blank"));
        var names = List.of("wrath", "envy", "pride", "lust", "sloth", "gluttony", "greed", "taint");
        var keys = viceAspects();
        var sins = new java.util.ArrayList<ItemStack>();
        var focus = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("thaumaturge", "focus_2"));
        for (int i = 0; i < names.size(); i++) {
            String name = names.get(i);
            var crystal = EssentiaCrystalAccess.create(aspects.getOrThrow(keys.get(i)), 1);
            var shard = new ItemStack(BuiltInRegistries.ITEM.get(ForsakenMagic.id(name + "_shard")));
            report(ItemStack.matches(crystal, craft(level, shard)) && craft(level, crystal).isEmpty(),
                    "old shard turns into its crystal and crystals make no shard", name);
            if (!name.equals("taint")) {
                var seal = craft(level, new ItemStack(blank), crystal);
                report(BuiltInRegistries.ITEM.getKey(seal.getItem()).equals(ForsakenMagic.id("seal_" + name))
                        && ItemStack.matches(seal, craft(level, new ItemStack(blank), shard)),
                        "seal accepts matching crystal and shard", name);
                sins.add(crystal);
                var wrong = EssentiaCrystalAccess.create(aspects.getOrThrow(TTAspects.VITIUM), 1);
                String path = "sin_focus_" + name;
                report(matchesInfusion(level, path, new ItemStack(focus), List.of(crystal, crystal, crystal, crystal))
                        && matchesInfusion(level, path, new ItemStack(focus), List.of(crystal, shard, crystal, shard))
                        && !matchesInfusion(level, path, new ItemStack(focus), List.of(crystal, wrong, crystal, wrong)),
                        "sin focus accepts matching crystals and legacy mix, rejects Vitium", name);
            }
        }
        var fork = BuiltInRegistries.ITEM.get(ForsakenMagic.id("diabolist_fork"));
        report(matchesInfusion(level, "reaper_of_sins", new ItemStack(fork), sins),
                "Reaper of Sins accepts seven crystals", "no shards");
    }

    private static void checkPaidSpell(ServerLevel level) {
        var caster = EntityType.PIG.create(level);
        if (caster == null) {
            throw new IllegalStateException("Could not create Blood Price test caster");
        }
        var disarm = new SpellNode(ResourceKey.create(SpellPart.REGISTRY_KEY, ForsakenMagic.id("disarm")),
                Optional.empty(), Map.of(), List.of());
        var bloodPrice = new SpellNode(ResourceKey.create(SpellPart.REGISTRY_KEY, ForsakenMagic.id("blood_price")),
                Optional.empty(), Map.of("level", 1), List.of(disarm));
        Spell spell = new Spell(CastStyle.INSTANT, bloodPrice);
        float before = caster.getHealth();
        Spells.cast(caster, spell, 1);
        if (caster.getHealth() != before - 2) {
            throw new IllegalStateException("Blood Price must debit the quoted amount exactly once");
        }
        report(true, "Blood Price exact payment through spell API", "2 health");
        // The spell hooks are optional mixins, so nothing else fails when Thaumaturge changes under them.
        report(com.forsakenmagic.spell.EchoOfEnvyEffect.remembers(caster), "spell hooks applied", "cast recorded");
    }

    private static void report(boolean ok, String name, String detail) {
        ForsakenMagic.LOG.info("SELFTEST {} {}: {}", ok ? "PASS" : "FAIL", name, detail);
    }

    /** Loads {@code in}, saves, loads that save into a fresh one and saves again; both saves must match. */
    private static void check(HolderLookup.Provider reg, String name, Supplier<BlockEntity> make, CompoundTag in, CompoundTag expect,
            String... absent) {
        BlockEntity a = make.get();
        a.loadCustomOnly(in, reg);
        CompoundTag first = a.saveCustomOnly(reg);
        BlockEntity b = make.get();
        b.loadCustomOnly(first, reg);
        CompoundTag second = b.saveCustomOnly(reg);
        boolean ok = first.equals(second);
        for (String k : expect.getAllKeys()) {
            ok &= expect.get(k).equals(first.get(k));
        }
        for (String k : absent) {
            ok &= !first.contains(k);
        }
        ForsakenMagic.LOG.info("SELFTEST {} {}: {}", ok ? "PASS" : "FAIL", name, second);
    }

    private static CompoundTag tag(Object... kv) {
        CompoundTag t = new CompoundTag();
        for (int i = 0; i < kv.length; i += 2) {
            String k = (String) kv[i];
            switch (kv[i + 1]) {
                case String s -> t.putString(k, s);
                case Integer n -> t.putInt(k, n);
                case Boolean z -> t.putBoolean(k, z);
                default -> throw new IllegalArgumentException(k);
            }
        }
        return t;
    }
}
