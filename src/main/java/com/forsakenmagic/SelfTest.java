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
import com.leclowndu93150.thaumaturge.api.research.IResearchEntry;
import com.leclowndu93150.thaumaturge.content.wands.ItemWand;
import com.leclowndu93150.thaumaturge.content.wands.WandVisHelper;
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
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.util.ProblemReporter;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.TagValueInput;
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
            var wandItem = BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath("thaumaturge", "wand"));
            ItemStack rubeus = ItemWand.create(wandItem, FMRegistry.CAP_ALCHEMICAL.get(), FMRegistry.ROD_RUBEUS.get(), false);
            int ceiling = (int) (WandVisHelper.capacityOf(rubeus) * FMTuning.get("rubeus_core.fill"));
            for (var p : TTAspects.PRIMALS) WandVisHelper.setStored(rubeus, p, ceiling + 500);
            WandVisHelper.setStored(rubeus, TTAspects.IGNIS, ceiling + 650);
            BalanceCore.balance(rubeus);
            boolean noOsc = WandVisHelper.storedIn(rubeus, TTAspects.IGNIS) == ceiling + 650
                    && WandVisHelper.storedIn(rubeus, TTAspects.AER) == ceiling + 500;
            WandVisHelper.setStored(rubeus, TTAspects.IGNIS, ceiling + 750);
            BalanceCore.balance(rubeus);
            boolean xfer = WandVisHelper.storedIn(rubeus, TTAspects.IGNIS) == ceiling + 650
                    && WandVisHelper.storedIn(rubeus, TTAspects.AER) == ceiling + 600;
            for (var p : TTAspects.PRIMALS) WandVisHelper.setStored(rubeus, p, ceiling - 25);
            BalanceCore.balance(rubeus);
            boolean clamp = WandVisHelper.storedIn(rubeus, TTAspects.AER) == ceiling;
            report(noOsc && xfer && clamp, "balance_core centivis math",
                    "ceiling=" + ceiling + " noOsc=" + noOsc + " xfer=" + xfer + " clamp=" + clamp);

            // PartRules resolves Infernal passive Ignis.
            ItemStack infernal = ItemWand.create(wandItem, FMRegistry.CAP_ALCHEMICAL.get(), FMRegistry.ROD_INFERNAL.get(), false);
            boolean infernalPassive = PartRules.rod(infernal).passive()
                    .map(p -> p.aspect().equals(TTAspects.IGNIS)).orElse(false);
            report(infernalPassive, "part_rules infernal passive ignis", "passive=" + PartRules.rod(infernal).passive());

            // All 8 vice crystals resolve to valid essentia crystal stacks.
            var aspectReg = reg.lookupOrThrow(IAspect.REGISTRY_KEY);
            List<ResourceKey<IAspect>> vices = List.of(
                    ResourceKey.create(IAspect.REGISTRY_KEY, ForsakenMagic.id("ira")),
                    ResourceKey.create(IAspect.REGISTRY_KEY, ForsakenMagic.id("invidia")),
                    ResourceKey.create(IAspect.REGISTRY_KEY, ForsakenMagic.id("superbia")),
                    ResourceKey.create(IAspect.REGISTRY_KEY, ForsakenMagic.id("luxuria")),
                    ResourceKey.create(IAspect.REGISTRY_KEY, ForsakenMagic.id("desidia")),
                    ResourceKey.create(IAspect.REGISTRY_KEY, ForsakenMagic.id("gula")),
                    TTAspects.DESIDERIUM, TTAspects.VITIUM);
            int validCrystals = 0;
            for (var key : vices) {
                var holder = aspectReg.get(key).orElse(null);
                if (holder != null && !EssentiaCrystalAccess.create(holder, 1).isEmpty()) validCrystals++;
            }
            report(validCrystals == 8, "vice crystals resolve all 8 aspects", validCrystals + "/8");

            // Taint tag integration with Thaumaturge.
            var ttBlocks = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath("thaumaturge", "taint_blocks"));
            var ttTools = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("thaumaturge", "taint_tools"));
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

            // Dragonsteel cap research entry exists when Ice and Fire is loaded.
            if (FMCompat.enabled("iceandfire")) {
                boolean hasDragonsteel = reg.lookupOrThrow(IResearchEntry.REGISTRY_KEY)
                        .get(ResourceKey.create(IResearchEntry.REGISTRY_KEY, ForsakenMagic.id("cap_dragonsteel"))).isPresent();
                report(hasDragonsteel, "dragonsteel cap research entry exists", "present=" + hasDragonsteel);
            }
        } catch (Exception ex) {
            ForsakenMagic.LOG.error("SELFTEST FAIL crashed", ex);
        }
    }

    /** Educational pays only for monsters; the Collar of Pain tops up a wand short by less than one vis. */
    private static void runAuditFixes(ServerLevel level) {
        try {
            for (var type : List.of(EntityType.PIG, EntityType.SHEEP, EntityType.COW, EntityType.CHICKEN, EntityType.VILLAGER)) {
                var animal = type.create(level, EntitySpawnReason.COMMAND);
                var cage = new WrathCageBlockEntity(BlockPos.ZERO, FMBlocks.WRATH_CAGE.get().defaultBlockState());
                boolean healthy = animal != null && !MobCrystalItem.canImprintTaint(animal);
                boolean infected = healthy && MobTraits.add(animal, TTMobTraits.TAINTED) && MobCrystalItem.canImprintTaint(animal);
                cage.swapMob(type, infected);
                boolean vitium = cage.mobAspect().equals(TTAspects.VITIUM);
                ItemStack returned = cage.swapMob(type);
                report(infected && vitium && MobCrystalItem.isTainted(returned) && MobCrystalItem.mob(returned).orElse(null) == type,
                        "tainted cage imprint", type.toString());
            }
            var zombie = EntityType.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
            var cow = EntityType.COW.create(level, EntitySpawnReason.COMMAND);
            var villager = EntityType.VILLAGER.create(level, EntitySpawnReason.COMMAND);
            boolean edu = FMEnchantments.paysEducational(zombie) && !FMEnchantments.paysEducational(cow)
                    && !FMEnchantments.paysEducational(villager);
            report(edu, "educational pays only for monsters", "zombie/cow/villager=" + FMEnchantments.paysEducational(zombie)
                    + "/" + FMEnchantments.paysEducational(cow) + "/" + FMEnchantments.paysEducational(villager));

            var wandItem = BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath("thaumaturge", "wand"));
            ItemStack wand = ItemWand.create(wandItem, FMRegistry.CAP_ALCHEMICAL.get(), FMRegistry.ROD_RUBEUS.get(), false);
            int cap = WandVisHelper.capacityOf(wand);
            WandVisHelper.setStored(wand, TTAspects.AER, cap - 50);
            boolean shortHalf = FMCurioEvents.hasRoom(wand, TTAspects.AER);
            WandVisHelper.setStored(wand, TTAspects.AER, cap);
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
        var knowledge = backing;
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

    private static void checkPaidSpell(ServerLevel level) {
        var caster = EntityType.PIG.create(level, EntitySpawnReason.COMMAND);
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
    }

    private static void report(boolean ok, String name, String detail) {
        ForsakenMagic.LOG.info("SELFTEST {} {}: {}", ok ? "PASS" : "FAIL", name, detail);
    }

    /** Loads {@code in}, saves, loads that save into a fresh one and saves again; both saves must match. */
    private static void check(HolderLookup.Provider reg, String name, Supplier<BlockEntity> make, CompoundTag in, CompoundTag expect,
            String... absent) {
        BlockEntity a = make.get();
        a.loadCustomOnly(TagValueInput.create(ProblemReporter.DISCARDING, reg, in));
        CompoundTag first = a.saveCustomOnly(reg);
        BlockEntity b = make.get();
        b.loadCustomOnly(TagValueInput.create(ProblemReporter.DISCARDING, reg, first));
        CompoundTag second = b.saveCustomOnly(reg);
        boolean ok = first.equals(second);
        for (String k : expect.keySet()) {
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
