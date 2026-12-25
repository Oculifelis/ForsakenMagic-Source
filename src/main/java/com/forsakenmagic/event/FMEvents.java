package com.forsakenmagic.event;

import com.forsakenmagic.FMBlocks;
import com.forsakenmagic.FMComponents;
import com.forsakenmagic.item.MobCrystalItem;
import com.forsakenmagic.FMDataMaps;
import com.forsakenmagic.FMRegistry;
import com.forsakenmagic.ForsakenMagic;
import com.forsakenmagic.compat.FMCompat;
import com.forsakenmagic.data.FMTuning;
import com.forsakenmagic.item.MorphTools;
import com.leclowndu93150.thaumaturge.api.aspect.Aspects;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aspect.TTAspects;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaCrystalAccess;
import com.leclowndu93150.thaumaturge.api.infusion.InfusionCraftedEvent;
import com.leclowndu93150.thaumaturge.content.wands.WandParts;
import com.leclowndu93150.thaumaturge.content.wands.ItemWand;
import com.leclowndu93150.thaumaturge.content.wands.WandVisHelper;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.AnvilUpdateEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.BabyEntitySpawnEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

/**
 * FM FMEventHandler, the parts that are not loot modifiers: the vices that need game state to drop (sloth, lust, envy,
 * gluttony, greed from quartz), the taint tools, and the Axe of the Skulltaker's heads. Every chance is a tuning value.
 */
public final class FMEvents {
    /** Set on a zombified piglin once it had its chance at an invidia crystal. */
    private static final String ENVY_ROLLED = "forsakenmagic_envy_rolled";

    /** Blocks the Taint Shovel digs at full speed and may pull taint shards out of (FM Config.taintMaterial). */
    public static final TagKey<Item> GLUTTONY_TREATS = TagKey.create(Registries.ITEM, ForsakenMagic.id("gluttony_treats"));
    public static final TagKey<Item> GRIM_TREATS = TagKey.create(Registries.ITEM, ForsakenMagic.id("grim_treats"));
    public static final TagKey<Block> TAINT_MATERIAL = TagKey.create(Registries.BLOCK, ForsakenMagic.id("taint_material"));

    public static final ResourceKey<IAspect> DESIDERIUM = ResourceKey.create(IAspect.REGISTRY_KEY,
            Identifier.fromNamespaceAndPath("thaumaturge", "desiderium"));
    public static final ResourceKey<IAspect> DESIDIA = ResourceKey.create(IAspect.REGISTRY_KEY, ForsakenMagic.id("desidia"));
    public static final ResourceKey<IAspect> GULA = ResourceKey.create(IAspect.REGISTRY_KEY, ForsakenMagic.id("gula"));
    public static final ResourceKey<IAspect> INVIDIA = ResourceKey.create(IAspect.REGISTRY_KEY, ForsakenMagic.id("invidia"));
    public static final ResourceKey<IAspect> IRA = ResourceKey.create(IAspect.REGISTRY_KEY, ForsakenMagic.id("ira"));
    public static final ResourceKey<IAspect> LUXURIA = ResourceKey.create(IAspect.REGISTRY_KEY, ForsakenMagic.id("luxuria"));
    public static final ResourceKey<IAspect> SUPERBIA = ResourceKey.create(IAspect.REGISTRY_KEY, ForsakenMagic.id("superbia"));

    private FMEvents() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(FMEvents::onBreakSpeed);
        NeoForge.EVENT_BUS.addListener(FMEvents::onLivingDrops);
        NeoForge.EVENT_BUS.addListener(FMEvents::onBlockDrops);
        NeoForge.EVENT_BUS.addListener(FMEvents::onEat);
        NeoForge.EVENT_BUS.addListener(FMEvents::onJoin);
        NeoForge.EVENT_BUS.addListener(FMEvents::onBabySpawn);
        NeoForge.EVENT_BUS.addListener(FMEvents::onDeath);
        NeoForge.EVENT_BUS.addListener(FMEvents::onWandHit);
        NeoForge.EVENT_BUS.addListener(FMEvents::onInfusion);
        NeoForge.EVENT_BUS.addListener(com.forsakenmagic.block.SinCenser::onInfusion);
        NeoForge.EVENT_BUS.addListener(FMEvents::onAnvil);
    }

    public static ItemStack viceCrystal(Level level, ResourceKey<IAspect> aspect, int count) {
        Holder<IAspect> resolved = Aspects.resolve(level, aspect);
        return resolved == null ? ItemStack.EMPTY : EssentiaCrystalAccess.create(resolved, count);
    }

    /** Forbidden Magic 0.575: pain in the Nether sometimes leaves a luxuria crystal where it was felt. */
    public static void lustCrystal(LivingEntity at, String chance) {
        if (FMCompat.feature("lust") && at.level() instanceof ServerLevel level && level.dimension() == Level.NETHER && level.getRandom().nextFloat() < FMTuning.get(chance)) {
            ItemStack crystal = viceCrystal(level, LUXURIA, 1);
            if (!crystal.isEmpty()) {
                ItemEntity drop = new ItemEntity(level, at.getX(), at.getY(), at.getZ(), crystal);
                drop.setPickUpDelay(10);
                level.addFreshEntity(drop);
            }
        }
    }

    private static boolean isCrystalOf(ItemStack stack, ResourceKey<IAspect> aspect) {
        return EssentiaCrystalAccess.isConfigured(stack) && EssentiaCrystalAccess.aspect(stack).is(aspect);
    }

    static Holder<Enchantment> enchantment(Level level, ResourceKey<Enchantment> key) {
        return level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key);
    }

    static int level(Level level, ResourceKey<Enchantment> key, ItemStack stack) {
        return EnchantmentHelper.getItemEnchantmentLevel(enchantment(level, key), stack);
    }

    private static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        Player player = event.getEntity();
        ItemStack held = player.getMainHandItem();
        BlockState state = event.getState();
        if (held.is(FMRegistry.TAINT_PICKAXE.get())) {
            // FM: the taint pick is useless on soft blocks and fast on hard ones (obsidian, reinforced stone).
            float hardness = state.getDestroySpeed(player.level(), event.getPosition().orElse(player.blockPosition()));
            if (hardness <= 0.0F) {
                return;
            } else if (hardness < 5.0F) {
                event.setNewSpeed(0.1F);
            } else if (hardness < 20.0F) {
                event.setNewSpeed(hardness / 2.0F);
            } else {
                event.setNewSpeed(5.0F + hardness);
            }
        } else if (held.is(FMRegistry.TAINT_SHOVEL.get()) && state.is(TAINT_MATERIAL)) {
            event.setNewSpeed(Math.max(event.getNewSpeed(), (float) FMTuning.get("taint_shovel.taint_speed")));
        }
    }

    private static void onBlockDrops(BlockDropsEvent event) {
        if (!(event.getBreaker() instanceof Player player) || player instanceof FakePlayer) {
            return;
        }
        ServerLevel level = event.getLevel();
        ItemStack tool = event.getTool();
        RandomSource rand = level.getRandom();
        BlockState state = event.getState();
        int fortune = level(level, Enchantments.FORTUNE, tool);
        // FM: taint (not tainted leaves) dug with the taint shovel that dropped nothing yields a vitium crystal, (2 + 2 fortune, +6 silk) in 31.
        if (tool.is(FMRegistry.TAINT_SHOVEL.get()) && state.is(TAINT_MATERIAL) && !state.is(FMBlocks.TAINT_LEAVES.get())
                && event.getDrops().isEmpty()) {
            int odds = 1 + 2 * fortune + (level(level, Enchantments.SILK_TOUCH, tool) > 0 ? 6 : 0);
            if (rand.nextInt((int) FMTuning.get("taint_shovel.shard_in")) <= odds) {
                ItemStack crystal = viceCrystal(level, TTAspects.VITIUM, 1);
                if (!crystal.isEmpty()) {
                    drop(event, level, crystal);
                }
            }
        }
        // FM: nether quartz mined with Fortune in the Nether, (fortune + 1) in 60, yields a desiderium crystal.
        if (level.dimension() == Level.NETHER && state.is(Blocks.NETHER_QUARTZ_ORE) && fortune > 0
                && rand.nextInt((int) FMTuning.get("greed.quartz_in")) <= fortune) {
            ItemStack crystal = viceCrystal(level, DESIDERIUM, 1);
            if (!crystal.isEmpty()) {
                drop(event, level, crystal);
            }
        }
    }

    private static void drop(BlockDropsEvent event, ServerLevel level, ItemStack stack) {
        var p = event.getPos();
        event.getDrops().add(new ItemEntity(level, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, stack));
    }

    private static void onLivingDrops(LivingDropsEvent event) {
        LivingEntity victim = event.getEntity();
        if (!(victim.level() instanceof ServerLevel level)) {
            return;
        }
        RandomSource rand = level.getRandom();
        Player killer = event.getSource().getEntity() instanceof Player p && !(p instanceof FakePlayer) ? p : null;
        if (level.dimension() == Level.NETHER) {
            // FM: anything in the Nether that dies without a player's hand on it sheds 1-3 desidia crystals, 4 in 30.
            if (killer == null && rand.nextFloat() < FMTuning.get("sloth.chance")) {
                ItemStack crystal = viceCrystal(level, DESIDIA, 1 + rand.nextInt((int) FMTuning.get("sloth.max_count")));
                if (!crystal.isEmpty()) {
                    add(event, crystal);
                }
            }
            // FM: a zombified piglin carrying an invidia crystal (or legacy envy shard) always gives it up to the player who kills it.
            ItemStack held = victim.getMainHandItem();
            if (killer != null && victim.getType() == EntityType.ZOMBIFIED_PIGLIN
                    && (isCrystalOf(held, INVIDIA) || held.is(FMRegistry.shard("envy")))) {
                event.getDrops().removeIf(e -> isCrystalOf(e.getItem(), INVIDIA) || e.getItem().is(FMRegistry.shard("envy")));
                ItemStack crystal = viceCrystal(level, INVIDIA, 1);
                if (!crystal.isEmpty()) {
                    add(event, crystal);
                }
            }
        }
        if (killer == null) {
            return;
        }
        ItemStack weapon = killer.getMainHandItem();
        boolean ichorium = weapon.is(FMRegistry.ICHORIUM_SKULL_AXE.get());
        if (ichorium || weapon.is(FMRegistry.SKULL_AXE.get())) {
            // The ichorium Skulltaker takes heads as if it had tinkerer.ichorium_skull_bonus more levels of Looting.
            int looting = level(level, Enchantments.LOOTING, weapon) + (ichorium ? (int) FMTuning.get("tinkerer.ichorium_skull_bonus") : 0);
            ItemStack head = skull(victim, killer, looting, rand);
            if (head != null) {
                add(event, head);
            }
        }
    }

    /**
     * FM: the Axe of the Skulltaker takes heads, (base + per-looting x looting) in 26, from the
     * {@code forsakenmagic:skull_drop} entity data map; players 1 + looting in 11.
     */
    private static ItemStack skull(LivingEntity victim, Player killer, int looting, RandomSource rand) {
        EntityType<?> type = victim.getType();
        if (victim instanceof Player target) {
            if (rand.nextInt(11) <= 1 + looting) {
                ItemStack head = new ItemStack(Items.PLAYER_HEAD);
                head.set(DataComponents.PROFILE, ResolvableProfile.createResolved(target.getGameProfile()));
                return head;
            }
            return null;
        }
        FMDataMaps.SkullDrop drop = type.builtInRegistryHolder().getData(FMDataMaps.SKULL_DROP);
        if (drop == null) {
            return null;
        }
        int odds = drop.base() + drop.perLooting() * looting;
        return rand.nextInt(26) <= odds ? new ItemStack(drop.item()) : null;
    }

    private static void add(LivingDropsEvent event, ItemStack stack) {
        LivingEntity e = event.getEntity();
        ItemEntity item = new ItemEntity(e.level(), e.getX(), e.getY(), e.getZ(), stack);
        item.setPickUpDelay(10);
        event.getDrops().add(item);
    }

    /**
     * FM onEat: food eaten in the Nether (other than gluttony shards) sometimes coughs up a gluttony shard, 2 in 10. New:
     * treats in {@code #forsakenmagic:gluttony_treats} (Haunted Harvest's candy corn, popcorn ...) do so anywhere, and one in
     * {@code #forsakenmagic:grim_treats} (the grim apple) always does.
     */
    private static void onEat(LivingEntityUseItemEvent.Finish event) {
        LivingEntity eater = event.getEntity();
        ItemStack food = event.getItem();
        if (!(eater instanceof Player player) || !(eater.level() instanceof ServerLevel level)
                || !food.has(DataComponents.FOOD) || food.is(FMRegistry.GLUTTONY_SHARD.get())) {
            return;
        }
        float chance = food.is(GRIM_TREATS) ? 1 : food.is(GLUTTONY_TREATS) ? (float) FMTuning.get("gluttony_treats.chance")
                : level.dimension() == Level.NETHER ? (float) FMTuning.get("gluttony.chance") : 0;
        if (level.getRandom().nextFloat() < chance) {
            ItemStack crystal = viceCrystal(level, GULA, 1);
            if (!crystal.isEmpty()) {
                ItemEntity drop = player.drop(crystal, false, false);
                if (drop != null) {
                    drop.setDeltaMovement(drop.getDeltaMovement().add((level.getRandom().nextFloat() - level.getRandom().nextFloat()) * 0.1,
                            level.getRandom().nextFloat() * 0.05, (level.getRandom().nextFloat() - level.getRandom().nextFloat()) * 0.1));
                }
            }
        }
    }

    /**
     * FM onSpawn: one zombified piglin in 175 enters the Nether clutching an invidia crystal (checked on joining, after
     * its own gear is set). Each gets one roll in its life, so a later trip through a portal never swaps what it holds.
     */
    private static void onJoin(EntityJoinLevelEvent event) {
        if (event.loadedFromDisk() || !(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.NETHER) {
            return;
        }
        if (event.getEntity() instanceof LivingEntity piglin && piglin.getType() == EntityType.ZOMBIFIED_PIGLIN) {
            if (piglin.getPersistentData().getBooleanOr(ENVY_ROLLED, false)) {
                return;
            }
            piglin.getPersistentData().putBoolean(ENVY_ROLLED, true);
            if (level.getRandom().nextFloat() < FMTuning.get("envy.spawn_chance")) {
                ItemStack crystal = viceCrystal(level, INVIDIA, 1);
                if (!crystal.isEmpty()) {
                    piglin.setItemSlot(EquipmentSlot.MAINHAND, crystal);
                }
            }
        }
    }

    /** FM onBabySpawn: a baby animal bred in the Nether leaves a luxuria crystal behind, 1 in 3. */
    private static void onBabySpawn(BabyEntitySpawnEvent event) {
        if (event.isCanceled() || !FMCompat.feature("lust")) {
            return;
        }
        AgeableMob child = event.getChild();
        if (child == null || !(event.getParentA().level() instanceof ServerLevel level) || level.dimension() != Level.NETHER) {
            return;
        }
        if (level.getRandom().nextFloat() < FMTuning.get("lust.chance")) {
            ItemStack crystal = viceCrystal(level, LUXURIA, 1);
            if (!crystal.isEmpty()) {
                var parent = event.getParentA();
                ItemEntity drop = new ItemEntity(level, parent.getX(), parent.getY(), parent.getZ(), crystal);
                drop.setPickUpDelay(10);
                level.addFreshEntity(drop);
            }
        }
    }

    /**
     * FM onLivingDeath: a kill with the Diabolist Fork imprints the victim on the first empty mob crystal in the killer's
     * inventory, if a Wrath Cage can spawn it (the cage_aspect data map, or any non-boss with wrath_cage.any_mob, FM
     * wrathCrazy).
     */
    private static void onDeath(LivingDeathEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide() || !(event.getSource().getEntity() instanceof Player player) || player instanceof FakePlayer
                || !player.getMainHandItem().is(FMRegistry.DIABOLIST_FORK.get()) || victim instanceof Player) {
            return;
        }
        EntityType<?> type = victim.getType();
        boolean tainted = MobCrystalItem.canImprintTaint(victim);
        boolean listed = tainted || type.builtInRegistryHolder().getData(FMDataMaps.CAGE_ASPECT) != null;
        if (!listed && (FMTuning.get("wrath_cage.any_mob") <= 0 || type.builtInRegistryHolder().is(Tags.EntityTypes.BOSSES))) {
            return;
        }
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.is(FMRegistry.MOB_CRYSTAL.get()) && !stack.has(FMComponents.MOB.get())) {
                MobCrystalItem.imprint(stack, type, tainted);
                return;
            }
        }
    }

    /** FM onGetHurt: a blood-cored wand (wand or staff) with alchemical caps leaves what it strikes badly weakened. */
    private static void onWandHit(LivingDamageEvent.Post event) {
        if (!(event.getSource().getEntity() instanceof Player player) || player.level().isClientSide()) {
            return;
        }
        ItemStack held = player.getMainHandItem();
        if (!(held.getItem() instanceof ItemWand)) {
            return;
        }
        WandParts parts = WandVisHelper.partsOf(held);
        if (parts.cap() == FMRegistry.CAP_ALCHEMICAL.get()
                && (parts.rod() == FMRegistry.ROD_BLOOD.get() || parts.rod() == FMRegistry.ROD_BLOOD_STAFF.get())) {
            event.getEntity().addEffect(new MobEffectInstance(MobEffects.WEAKNESS,
                    (int) FMTuning.get("alchemical_cap.weakness_ticks"), (int) FMTuning.get("alchemical_cap.weakness_amplifier")));
        }
    }

    /** FM onCrafting: the infusion that makes the Eldritch Blood Orb gives its primordial pearl back. */
    private static void onInfusion(InfusionCraftedEvent event) {
        Player player = event.getPlayer();
        if (player == null) {
            return;
        }
        if (BuiltInRegistries.ITEM.getKey(event.getResult().getItem()).equals(ForsakenMagic.id("eldritch_orb"))) {
            ItemStack catalyst = event.getCatalyst();
            if (!com.forsakenmagic.compat.NeoVitaeCompat.loaded()
                    || !BuiltInRegistries.ITEM.getKey(catalyst.getItem()).equals(
                            Identifier.fromNamespaceAndPath("thaumaturge", "primordial_pearl"))) {
                return;
            }
            ItemStack pearl = catalyst.copyWithCount(1);
            if (!player.getInventory().add(pearl)) {
                player.drop(pearl, false);
            }
        }
    }

    /** Anvil repair for morphic tools using Invidia essentia crystals (legacy envy shards still work via repairs_morphic). */
    private static void onAnvil(AnvilUpdateEvent event) {
        ItemStack left = event.getLeft();
        ItemStack right = event.getRight();
        if (!(left.getItem() instanceof MorphTools.Plain || left.getItem() instanceof MorphTools.Axe
                || left.getItem() instanceof MorphTools.Shovel) || !left.isDamaged() || !isCrystalOf(right, INVIDIA)) {
            return;
        }
        int step = Math.max(1, left.getMaxDamage() / 4);
        int damage = left.getDamageValue();
        int used = 0;
        while (damage > 0 && used < right.getCount()) {
            damage = Math.max(0, damage - step);
            used++;
        }
        if (used <= 0) {
            return;
        }
        ItemStack out = left.copy();
        out.setDamageValue(damage);
        String name = event.getName();
        int renameCost = 0;
        if (name != null && !name.isBlank() && !name.equals(left.getHoverName().getString())) {
            out.set(DataComponents.CUSTOM_NAME, Component.literal(name));
            renameCost = 1;
        }
        int baseCost = left.getOrDefault(DataComponents.REPAIR_COST, 0);
        out.set(DataComponents.REPAIR_COST, baseCost * 2 + 1);
        event.setOutput(out);
        event.setMaterialCost(used);
        event.setXpCost(baseCost + used + renameCost);
    }
}
