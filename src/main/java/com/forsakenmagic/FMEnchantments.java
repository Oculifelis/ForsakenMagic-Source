package com.forsakenmagic;

import com.forsakenmagic.item.MorphTools;
import com.leclowndu93150.thaumaturge.api.aspect.Aspects;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.essentia.EssentiaCrystalAccess;
import com.leclowndu93150.thaumaturge.registry.TTDataComponents;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.enchantment.LevelBasedValue;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jspecify.annotations.Nullable;

/**
 * FM DarkEnchantments. All eight are datapack enchantments (data/forsakenmagic/enchantment); Wrath is pure JSON (extra
 * damage). The rest carry the effect components below, which the handlers here read, so their numbers and lists are data.
 * They are never offered by the enchanting table or librarians: infusion makes their books, as FM's infusion
 * enchanting did.
 */
public final class FMEnchantments {
    public static final DeferredRegister<DataComponentType<?>> EFFECTS = DeferredRegister.create(Registries.ENCHANTMENT_EFFECT_COMPONENT_TYPE,
            ForsakenMagic.MODID);

    /** Fiery Core (FM cluster): with {@code chance}, a mined drop matching a {@code from} tag becomes its {@code to} cluster. */
    public record OreClusters(LevelBasedValue chance, List<Conversion> conversions) {
        public static final Codec<OreClusters> CODEC = RecordCodecBuilder.create(i -> i.group(
                LevelBasedValue.CODEC.fieldOf("chance").forGetter(OreClusters::chance),
                Conversion.CODEC.listOf().fieldOf("conversions").forGetter(OreClusters::conversions)).apply(i, OreClusters::new));
    }

    public record Conversion(TagKey<Item> from, Item to) {
        public static final Codec<Conversion> CODEC = RecordCodecBuilder.create(i -> i.group(
                TagKey.codec(Registries.ITEM).fieldOf("from").forGetter(Conversion::from),
                BuiltInRegistries.ITEM.byNameCodec().fieldOf("to").forGetter(Conversion::to)).apply(i, Conversion::new));
    }

    /** Capitalist (FM greedy): villagers drop {@code villager}; monsters drop {@code monster} {@code monster_odds} of the time. */
    public record Greed(Item villager, Item monster, float monsterOdds) {
        public static final Codec<Greed> CODEC = RecordCodecBuilder.create(i -> i.group(
                BuiltInRegistries.ITEM.byNameCodec().fieldOf("villager").forGetter(Greed::villager),
                BuiltInRegistries.ITEM.byNameCodec().fieldOf("monster").forGetter(Greed::monster),
                Codec.floatRange(0.0F, 1.0F).fieldOf("monster_odds").forGetter(Greed::monsterOdds)).apply(i, Greed::new));
    }

    /** Corrupting: from {@code blocks}, each drop in {@code drops} becomes a random vice crystal ({@code aspects}) or legacy shard ({@code shards}), {@code chance} of the time. */
    public record Corruption(TagKey<Block> blocks, TagKey<Item> drops, float chance, List<Item> shards, List<ResourceKey<IAspect>> aspects) {
        public static final Codec<Corruption> CODEC = RecordCodecBuilder.create(i -> i.group(
                TagKey.codec(Registries.BLOCK).fieldOf("blocks").forGetter(Corruption::blocks),
                TagKey.codec(Registries.ITEM).fieldOf("drops").forGetter(Corruption::drops),
                Codec.floatRange(0.0F, 1.0F).fieldOf("chance").forGetter(Corruption::chance),
                BuiltInRegistries.ITEM.byNameCodec().listOf().optionalFieldOf("shards", List.of()).forGetter(Corruption::shards),
                ResourceKey.codec(IAspect.REGISTRY_KEY).listOf().optionalFieldOf("aspects", List.of()).forGetter(Corruption::aspects))
                .apply(i, Corruption::new));
    }

    /** Voidtouched: mends {@code amount} durability every {@code interval} ticks and carries {@code warp} warp. */
    public record SelfRepair(int interval, int amount, int warp) {
        public static final Codec<SelfRepair> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.intRange(1, 1200).fieldOf("interval").forGetter(SelfRepair::interval),
                Codec.intRange(1, 64).fieldOf("amount").forGetter(SelfRepair::amount),
                Codec.intRange(0, 16).fieldOf("warp").forGetter(SelfRepair::warp)).apply(i, SelfRepair::new));
    }

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<OreClusters>> ORE_CLUSTERS = EFFECTS.register("ore_clusters",
            () -> DataComponentType.<OreClusters>builder().persistent(OreClusters.CODEC).build());
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Greed>> GREED = EFFECTS.register("greed",
            () -> DataComponentType.<Greed>builder().persistent(Greed.CODEC).build());
    /** Consuming: mined drops in this item tag vanish (FM Config "Garbage Blocks"). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<TagKey<Item>>> VOID_DROPS = EFFECTS.register("void_drops",
            () -> DataComponentType.<TagKey<Item>>builder().persistent(TagKey.codec(Registries.ITEM)).build());
    /** Educational: a kill drops this many times its experience on top (FM: 3 x level). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<LevelBasedValue>> BONUS_EXPERIENCE = EFFECTS.register("bonus_experience",
            () -> DataComponentType.<LevelBasedValue>builder().persistent(LevelBasedValue.CODEC).build());
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Corruption>> CORRUPTION = EFFECTS.register("corruption",
            () -> DataComponentType.<Corruption>builder().persistent(Corruption.CODEC).build());
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<SelfRepair>> SELF_REPAIR = EFFECTS.register("self_repair",
            () -> DataComponentType.<SelfRepair>builder().persistent(SelfRepair.CODEC).build());
    /** Impact: a block mined at full speed takes the 3x3 face around it with it. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Unit>> AREA_MINING = EFFECTS.register("area_mining",
            () -> DataComponentType.<Unit>builder().persistent(Unit.CODEC).build());

    private static final ThreadLocal<Boolean> AREA_BUSY = ThreadLocal.withInitial(() -> false);

    private FMEnchantments() {
    }

    static void register(IEventBus bus) {
        EFFECTS.register(bus);
        NeoForge.EVENT_BUS.addListener(FMEnchantments::onBlockDrops);
        NeoForge.EVENT_BUS.addListener(FMEnchantments::onLivingDrops);
        NeoForge.EVENT_BUS.addListener(FMEnchantments::onExperience);
        NeoForge.EVENT_BUS.addListener(FMEnchantments::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(FMEnchantments::onBreak);
    }

    /** The first enchantment on {@code stack} carrying {@code type}, with its level. */
    public record Found<T>(T value, int level) {
    }

    public static <T> @Nullable Found<T> find(ItemStack stack, DataComponentType<T> type) {
        ItemEnchantments enchantments = stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        for (var entry : enchantments.entrySet()) {
            Enchantment enchantment = entry.getKey().value();
            T value = enchantment.effects().get(type);
            if (value != null) {
                return new Found<>(value, entry.getIntValue());
            }
        }
        return null;
    }

    private static void onBlockDrops(BlockDropsEvent event) {
        if (!(event.getBreaker() instanceof Player) || event.getDrops().isEmpty()) {
            return;
        }
        ServerLevel level = event.getLevel();
        ItemStack tool = event.getTool();
        RandomSource rand = level.getRandom();
        Found<OreClusters> clusters = find(tool, ORE_CLUSTERS.get());
        if (clusters != null) {
            float chance = clusters.value().chance().calculate(clusters.level());
            boolean changed = false;
            for (ItemEntity drop : event.getDrops()) {
                ItemStack stack = drop.getItem();
                for (Conversion c : clusters.value().conversions()) {
                    if (stack.is(c.from()) && rand.nextFloat() < chance) {
                        drop.setItem(new ItemStack(c.to(), stack.getCount()));
                        changed = true;
                        break;
                    }
                }
            }
            if (changed) {
                BlockPos p = event.getPos();
                level.playSound(null, p, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.2F, 0.7F + rand.nextFloat() * 0.2F);
            }
        }
        Found<TagKey<Item>> junk = find(tool, VOID_DROPS.get());
        if (junk != null) {
            event.getDrops().removeIf(e -> e.getItem().is(junk.value()));
        }
        Found<Corruption> corruption = find(tool, CORRUPTION.get());
        if (corruption != null && event.getState().is(corruption.value().blocks()) && rand.nextFloat() < corruption.value().chance()) {
            List<ResourceKey<IAspect>> aspects = corruption.value().aspects().stream()
                    .filter(a -> a != com.forsakenmagic.event.FMEvents.LUXURIA || com.forsakenmagic.compat.FMCompat.feature("lust")).toList();
            List<Item> shards = corruption.value().shards();
            if (!aspects.isEmpty() || !shards.isEmpty()) {
                List<ItemEntity> extra = new ArrayList<>();
                event.getDrops().removeIf(e -> {
                    if (!e.getItem().is(corruption.value().drops())) {
                        return false;
                    }
                    int converted = 0;
                    for (int n = 0; n < e.getItem().getCount(); n++) {
                        ItemStack out = ItemStack.EMPTY;
                        if (!aspects.isEmpty()) {
                            Holder<IAspect> picked = Aspects.resolve(level, aspects.get(rand.nextInt(aspects.size())));
                            if (picked != null) {
                                out = EssentiaCrystalAccess.create(picked, 1);
                            }
                        }
                        if (out.isEmpty() && !shards.isEmpty()) {
                            out = new ItemStack(shards.get(rand.nextInt(shards.size())));
                        }
                        if (!out.isEmpty()) {
                            converted++;
                            extra.add(new ItemEntity(level, e.getX(), e.getY(), e.getZ(), out));
                        }
                    }
                    if (converted < e.getItem().getCount()) {
                        e.getItem().shrink(converted);
                        return false;
                    }
                    return true;
                });
                event.getDrops().addAll(extra);
            }
        }
    }

    /** FM onLivingDrops greedy: a villager or monster killed by a player with Capitalist and no Looting pays up. */
    private static void onLivingDrops(LivingDropsEvent event) {
        LivingEntity victim = event.getEntity();
        if (!event.isRecentlyHit() || !(event.getSource().getEntity() instanceof Player player) || player instanceof FakePlayer) {
            return;
        }
        Found<Greed> greed = find(player.getMainHandItem(), GREED.get());
        if (greed == null) {
            return;
        }
        ItemStack loot = ItemStack.EMPTY;
        if (victim instanceof AbstractVillager) {
            loot = new ItemStack(greed.value().villager());
        } else if (victim instanceof Enemy && victim.getRandom().nextFloat() < greed.value().monsterOdds()) {
            loot = new ItemStack(greed.value().monster());
        }
        if (!loot.isEmpty()) {
            ItemEntity item = new ItemEntity(victim.level(), victim.getX(), victim.getY(), victim.getZ(), loot);
            item.setPickUpDelay(10);
            event.getDrops().add(item);
        }
    }

    /**
     * FM onDeath educational: 3 x level times the victim's own experience value, on top. That value leaves out what the
     * mob's gear adds, and animals and villagers have none.
     */
    private static void onExperience(LivingExperienceDropEvent event) {
        Player player = event.getAttackingPlayer();
        if (player == null || player instanceof FakePlayer || !(event.getEntity() instanceof net.minecraft.world.entity.Mob mob) || !paysEducational(mob)) {
            return;
        }
        Found<LevelBasedValue> bonus = find(player.getMainHandItem(), BONUS_EXPERIENCE.get());
        if (bonus != null) {
            event.setDroppedExperience(event.getDroppedExperience()
                    + Math.round(ownExperience(mob) * bonus.value().calculate(bonus.level())));
        }
    }

    /** The experience a mob is worth by itself. */
    static int ownExperience(LivingEntity victim) {
        return victim instanceof com.forsakenmagic.mixin.MobXpAccess mob ? mob.forsakenmagic$xpReward() : 0;
    }

    /** Educational pays for mobs that have experience of their own, which leaves out animals and villagers. */
    static boolean paysEducational(LivingEntity victim) {
        return ownExperience(victim) > 0;
    }

    /** FM ItemMorph* onUpdate / getWarp: Voidtouched tools mend themselves anywhere in the inventory and carry warp. */
    private static void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.level().isClientSide()) {
            return;
        }
        var inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.isEmpty()) {
                continue;
            }
            Found<SelfRepair> repair = stack.isEnchanted() ? find(stack, SELF_REPAIR.get()) : null;
            if (repair == null) {
                if (MorphTools.isMorphic(stack) && stack.has(TTDataComponents.STACK_WARP.get())) {
                    stack.remove(TTDataComponents.STACK_WARP.get());
                }
                continue;
            }
            SelfRepair r = repair.value();
            if (stack.isDamaged() && player.tickCount % r.interval() == 0) {
                stack.setDamageValue(Math.max(0, stack.getDamageValue() - r.amount()));
            }
            if (r.warp() > 0 && stack.getOrDefault(TTDataComponents.STACK_WARP.get(), 0) < r.warp()) {
                stack.set(TTDataComponents.STACK_WARP.get(), r.warp());
            }
        }
    }

    /** Runs a claim check that posts a break event without setting off Area Mining. */
    public static boolean withoutAreaMining(java.util.function.BooleanSupplier check) {
        boolean was = AREA_BUSY.get();
        AREA_BUSY.set(true);
        try {
            return check.getAsBoolean();
        } finally {
            AREA_BUSY.set(was);
        }
    }

    /** FM ItemMorphPickaxe/Shovel onBlockDestroyed impact: the 3x3 face around the block, as far as the tool can mine. */
    private static void onBreak(BreakBlockEvent event) {
        if (event.isCanceled() || AREA_BUSY.get() || !(event.getPlayer() instanceof ServerPlayer player)
                || player instanceof FakePlayer || player.isShiftKeyDown()) {
            return;
        }
        ItemStack tool = player.getMainHandItem();
        BlockState state = event.getState();
        if (find(tool, AREA_MINING.get()) == null || !tool.isCorrectToolForDrops(state)) {
            return;
        }
        BlockPos centre = event.getPos();
        float centreHardness = state.getDestroySpeed(player.level(), centre);
        float maxHardness = centreHardness > 0.0F ? Math.max(centreHardness * 2.0F, 5.0F) : 5.0F;
        Direction face = hitFace(player);
        AREA_BUSY.set(true);
        try {
            for (int a = -1; a <= 1; a++) {
                for (int b = -1; b <= 1; b++) {
                    if (a == 0 && b == 0) {
                        continue;
                    }
                    BlockPos p = switch (face.getAxis()) {
                        case Y -> centre.offset(a, 0, b);
                        case Z -> centre.offset(a, b, 0);
                        case X -> centre.offset(0, b, a);
                    };
                    BlockState other = player.level().getBlockState(p);
                    float otherHardness = other.getDestroySpeed(player.level(), p);
                    if (tool.isEmpty() || other.isAir() || otherHardness < 0.0F || otherHardness > maxHardness
                            || !tool.isCorrectToolForDrops(other)) {
                        continue;
                    }
                    player.gameMode.destroyBlock(p);
                }
            }
        } finally {
            AREA_BUSY.set(false);
        }
    }

    private static Direction hitFace(ServerPlayer player) {
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getViewVector(1.0F).scale(player.blockInteractionRange() + 1.0));
        BlockHitResult hit = player.level().clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        return hit.getType() == HitResult.Type.BLOCK ? hit.getDirection() : Direction.UP;
    }
}
