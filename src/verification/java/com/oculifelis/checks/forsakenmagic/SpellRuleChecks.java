package com.oculifelis.checks.forsakenmagic;

import com.forsakenmagic.FMBlocks;
import com.forsakenmagic.FMComponents;
import com.forsakenmagic.FMRegistry;
import com.forsakenmagic.ForsakenMagic;
import com.forsakenmagic.block.WrathCageBlockEntity;
import com.forsakenmagic.compat.TwilightCompat;
import com.forsakenmagic.compat.WitcheryCompat;
import com.forsakenmagic.data.FMTuning;
import com.forsakenmagic.item.TaintShovelItem;
import com.forsakenmagic.spell.HeldPrice;
import com.leclowndu93150.thaumaturge.api.spell.CastStyle;
import com.leclowndu93150.thaumaturge.api.spell.Spell;
import com.leclowndu93150.thaumaturge.api.spell.SpellNode;
import com.leclowndu93150.thaumaturge.api.spell.SpellSummary;
import com.leclowndu93150.thaumaturge.api.spell.Spells;
import com.leclowndu93150.thaumaturge.api.spell.cast.SpellTarget;
import com.leclowndu93150.thaumaturge.api.spell.event.SpellCastEvent;
import com.leclowndu93150.thaumaturge.api.spell.part.SpellPart;
import com.leclowndu93150.thaumaturge.api.warp.WarpHelper;
import com.leclowndu93150.thaumaturge.api.warp.WarpType;
import com.leclowndu93150.thaumaturge.content.research.ResearchGrants;
import com.leclowndu93150.thaumaturge.content.spell.casting.SpellCasting;
import com.leclowndu93150.thaumaturge.content.wands.WandParts;
import com.leclowndu93150.thaumaturge.content.wands.WandVisHelper;
import com.leclowndu93150.thaumaturge.registry.TTDataComponents;
import com.leclowndu93150.thaumaturge.registry.TTItems;
import com.mojang.logging.LogUtils;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.slf4j.Logger;

/** Checks for whom spells may touch (allies, bosses, armour stands), what they count, and the items and mobs fixed beside them. */
@GameTestHolder(VerificationChecks.ID)
@PrefixGameTestTemplate(false)
public final class SpellRuleChecks {
    private static final Logger LOG = LogUtils.getLogger();
    private static final String NS = VerificationChecks.ID;
    private static final BlockPos NEAR = new BlockPos(0, 1, 0);
    private static final BlockPos FAR = new BlockPos(2, 1, 2);

    private SpellRuleChecks() {
    }

    // ---- helpers ----

    private static ResourceKey<SpellPart> key(String name) {
        return ResourceKey.create(SpellPart.REGISTRY_KEY, ForsakenMagic.id(name));
    }

    private static void cast(LivingEntity caster, SpellNode node, SpellTarget target, float power) {
        Spells.cast(caster, ItemStack.EMPTY, new Spell(CastStyle.INSTANT, node), List.of(target), power);
    }

    private static void castAt(LivingEntity caster, String part, LivingEntity victim, float power) {
        cast(caster, SpellNode.of(key(part)), SpellTarget.entity(victim, caster.getLookAngle()), power);
    }

    /** A creature that stands still at {@code rel}, already in the level. */
    private static <T extends LivingEntity> T spawn(GameTestHelper h, EntityType<T> type, BlockPos rel) {
        ServerLevel level = h.getLevel();
        T made = type.create(level);
        h.assertTrue(made != null, "made a " + type);
        BlockPos at = h.absolutePos(rel);
        made.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        if (made instanceof Mob mob) {
            mob.setNoAi(true);
            mob.setPersistenceRequired();
        }
        made.setOnGround(true);
        level.addFreshEntity(made);
        return made;
    }

    private static void clearItems(GameTestHelper h) {
        h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(h.absolutePos(new BlockPos(1, 1, 1))).inflate(4)).forEach(ItemEntity::discard);
    }

    private static Object field(Class<?> owner, Object on, String name) {
        try {
            Field f = owner.getDeclaredField(name);
            f.setAccessible(true);
            return f.get(on);
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static void tuning(Map<String, Double> values) {
        try {
            Field f = FMTuning.class.getDeclaredField("values");
            f.setAccessible(true);
            f.set(null, values);
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException(ex);
        }
    }

    /** Runs one step of a check that lasts several ticks; a failure still takes the test player out. */
    private static Runnable step(ServerPlayer p, Runnable body) {
        return () -> {
            try {
                body.run();
            } catch (RuntimeException ex) {
                HotfixChecks.remove(p);
                throw ex;
            }
        };
    }

    // ---- allies ----

    private static String state(ServerPlayer caster, LivingEntity victim) {
        return victim.getHealth() + " health, " + victim.getRemainingFireTicks() + " fire, "
                + victim.getItemBySlot(EquipmentSlot.CHEST).getDamageValue() + " wear, " + victim.getActiveEffects().size() + " effects, "
                + WarpHelper.getWarp(caster).get(WarpType.TEMPORARY) + " warp";
    }

    @GameTest(templateNamespace = NS, template = "totem_floor", batch = "harmful_parts_spare_allies", timeoutTicks = 100)
    public static void sparesAllies(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer p = HotfixChecks.player(h, NEAR);
        var board = level.getScoreboard();
        var team = board.addPlayerTeam("fm_checks_" + p.getId());
        List<String> seen = new ArrayList<>();
        try {
            board.addPlayerToTeam(p.getScoreboardName(), team);
            for (String part : List.of("crushing", "soulfire", "hexblight", "warp_transfer", "mana_drain")) {
                if (Spells.part(level.registryAccess(), key(part)).isEmpty()) {
                    continue; // its mod is not in this run, or the part left this version
                }
                for (boolean ally : new boolean[] {true, false}) {
                    WarpHelper.addWarp(p, 2, WarpType.TEMPORARY);
                    LivingEntity victim = spawn(h, EntityType.VINDICATOR, FAR);
                    victim.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
                    if (ally) {
                        board.addPlayerToTeam(victim.getScoreboardName(), team);
                    }
                    String before = state(p, victim);
                    castAt(p, part, victim, 1);
                    String after = state(p, victim);
                    h.assertTrue(before.equals(after) == ally, part + ", ally " + ally + ": " + before + " -> " + after);
                    victim.discard();
                }
                seen.add(part);
            }
            h.assertTrue(seen.contains("crushing") && seen.contains("soulfire"), "the parts without a mod of their own were checked: " + seen);
            LOG.info("CHECKS forsakenmagic allies: {} spare the caster's team and reach everyone else", seen);
        } finally {
            board.removePlayerTeam(team);
            clearItems(h);
            HotfixChecks.remove(p);
        }
        h.succeed();
    }

    // ---- Hellblink ----

    private static void blink(GameTestHelper h, ServerPlayer p, int mode, Vec3 to) {
        cast(p, SpellNode.of(key("hellblink")).withSetting("mode", mode),
                SpellTarget.of(new BlockHitResult(to, Direction.UP, BlockPos.containing(to).below(), false), new Vec3(0, -1, 0)), 1);
    }

    @GameTest(templateNamespace = NS, template = "totem_floor", batch = "hellblink_leaves_bosses", timeoutTicks = 100)
    public static void hellblinkBosses(GameTestHelper h) {
        ServerPlayer p = HotfixChecks.player(h, NEAR.above());
        LivingEntity wither = null, zombie = null;
        try {
            wither = spawn(h, EntityType.WITHER, FAR.above());
            zombie = spawn(h, EntityType.ZOMBIE, FAR.above()); // on top of the floor
            Vec3 start = wither.position(), from = p.position();
            blink(h, p, 2, start);
            h.assertTrue(p.position().distanceTo(start) < 0.01, "the caster landed at " + p.position());
            h.assertTrue(zombie.position().distanceTo(from) < 0.01, "the zombie went where the caster was, now at " + zombie.position());
            h.assertTrue(wither.position().equals(start), "the Wither stayed, now at " + wither.position());
            LOG.info("CHECKS forsakenmagic Hellblink: the zombie moved, the Wither did not");
        } finally {
            if (wither != null) {
                wither.discard();
            }
            if (zombie != null) {
                zombie.discard();
            }
            HotfixChecks.remove(p);
        }
        h.succeed();
    }

    @GameTest(templateNamespace = NS, template = "totem_floor", batch = "hellblink_feeds_nebulous", timeoutTicks = 100)
    public static void hellblinkTeleport(GameTestHelper h) {
        ServerPlayer p = HotfixChecks.player(h, NEAR);
        Consumer<EntityTeleportEvent> stop = e -> {
            if (e.getEntity() == p) {
                e.setCanceled(true);
            }
        };
        try {
            ItemStack wand = new ItemStack(TTItems.WAND.get());
            wand.set(TTDataComponents.WAND_PARTS.get(), new WandParts(WandParts.starter().cap(), FMRegistry.ROD_NEBULOUS.get(), false));
            p.setItemInHand(InteractionHand.MAIN_HAND, wand);
            var empty = WandVisHelper.getAllVis(wand);
            Vec3 start = p.position();
            blink(h, p, 0, start.add(0, 10, 0));
            h.assertTrue(p.getY() > start.y + 9, "the caster went up ten blocks, now at " + p.position());
            h.assertTrue(!WandVisHelper.getAllVis(p.getMainHandItem()).equals(empty), "the Nebulous core gained vis");
            p.teleportTo(start.x, start.y, start.z);
            NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, EntityTeleportEvent.class, stop);
            blink(h, p, 0, start.add(0, 10, 0));
            h.assertTrue(p.position().distanceTo(start) < 0.01, "a stopped teleport leaves the caster in place, now at " + p.position());
            LOG.info("CHECKS forsakenmagic Hellblink: feeds the Nebulous core, and a mod can stop it");
        } finally {
            NeoForge.EVENT_BUS.unregister(stop);
            HotfixChecks.remove(p);
        }
        h.succeed();
    }

    // ---- armour stands, resistance, brains, Feast ----

    @GameTest(templateNamespace = NS, template = "totem_floor", batch = "armour_stand_keeps_item", timeoutTicks = 100)
    public static void armourStand(GameTestHelper h) {
        ServerPlayer p = HotfixChecks.player(h, NEAR);
        LivingEntity stand = spawn(h, EntityType.ARMOR_STAND, FAR);
        try {
            stand.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
            castAt(p, "disarm", stand, 20);
            h.assertTrue(stand.getMainHandItem().is(Items.IRON_SWORD), "the armour stand keeps its sword after Disarm");
            castAt(p, "covet", stand, 20);
            h.assertTrue(stand.getMainHandItem().is(Items.IRON_SWORD), "the armour stand keeps its sword after Covet");
            LOG.info("CHECKS forsakenmagic armour stand: keeps its sword");
        } finally {
            stand.discard();
            clearItems(h);
            HotfixChecks.remove(p);
        }
        h.succeed();
    }

    @GameTest(templateNamespace = NS, template = "totem_floor", batch = "recall_respects_resistance", timeoutTicks = 100)
    public static void recallResistance(GameTestHelper h) {
        ServerPlayer p = HotfixChecks.player(h, NEAR);
        try {
            for (double resistance : new double[] {1, 0}) {
                LivingEntity zombie = spawn(h, EntityType.ZOMBIE, FAR);
                zombie.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(resistance);
                zombie.setDeltaMovement(Vec3.ZERO);
                castAt(p, "recall", zombie, 1);
                boolean moved = zombie.getDeltaMovement().length() > 0.01;
                zombie.discard();
                h.assertTrue(moved == (resistance == 0), "Recall at resistance " + resistance + ", moved " + moved);
            }
            LOG.info("CHECKS forsakenmagic Recall: full resistance holds, none is pulled");
        } finally {
            HotfixChecks.remove(p);
        }
        h.succeed();
    }

    @GameTest(templateNamespace = NS, template = "totem_floor", batch = "decoy_pulls_piglin_brute", timeoutTicks = 100)
    public static void decoyBrute(GameTestHelper h) {
        ServerPlayer p = HotfixChecks.player(h, NEAR);
        var brute = spawn(h, EntityType.PIGLIN_BRUTE, new BlockPos(1, 1, 1));
        LivingEntity cow = spawn(h, EntityType.COW, FAR);
        try {
            castAt(p, "decoy", cow, 1);
            h.assertTrue(brute.getTarget() == cow, "the brute turned on the cow, target " + brute.getTarget());
            LOG.info("CHECKS forsakenmagic Decoy: the piglin brute turned on the marked cow");
        } finally {
            brute.discard();
            cow.discard();
            HotfixChecks.remove(p);
        }
        h.succeed();
    }

    @GameTest(templateNamespace = NS, template = "totem_floor", batch = "feast_heals_real_damage_only", timeoutTicks = 100)
    public static void feastOverkill(GameTestHelper h) {
        ServerPlayer p = HotfixChecks.player(h, NEAR);
        LivingEntity chicken = spawn(h, EntityType.CHICKEN, FAR);
        try {
            p.setHealth(10);
            float had = chicken.getHealth();
            cast(p, SpellNode.of(key("feast")).withSetting("level", 1).then(SpellNode.of(key("crushing"))),
                    SpellTarget.entity(chicken, p.getLookAngle()), 20);
            h.assertTrue(chicken.isDeadOrDying(), "the chicken died");
            float gained = p.getHealth() - 10;
            h.assertTrue(Math.abs(gained - had * 0.15F) < 0.01F, "Feast healed " + gained + " from a chicken with " + had + " health");
            LOG.info("CHECKS forsakenmagic Feast: healed {} from {} health", gained, had);
        } finally {
            chicken.discard();
            clearItems(h);
            HotfixChecks.remove(p);
        }
        h.succeed();
    }

    // ---- Slothful Sigil ----

    /** Charges left on the rune at {@code pos}, or -1 when there is none. */
    private static int charges(ServerLevel level, BlockPos pos) {
        try {
            Class<?> owner = Class.forName("com.forsakenmagic.spell.SlothfulSigilDelivery");
            Object list = ((Map<?, ?>) field(owner, null, "SIGILS")).get(level.dimension());
            for (Object sigil : list == null ? List.of() : (List<?>) list) {
                if (field(sigil.getClass(), sigil, "pos").equals(pos)) {
                    return (int) field(sigil.getClass(), sigil, "charges");
                }
            }
            return -1;
        } catch (ClassNotFoundException ex) {
            throw new IllegalStateException(ex);
        }
    }

    @GameTest(templateNamespace = NS, template = "totem_floor", batch = "sigil_skips_stand_and_air", timeoutTicks = 100)
    public static void sigilSteppers(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer p = HotfixChecks.player(h, NEAR);
        BlockPos rune = h.absolutePos(FAR), top = FAR.above();
        List<LivingEntity> on = new ArrayList<>();
        int[] laid = new int[1];
        level.setBlockAndUpdate(rune, Blocks.STONE.defaultBlockState());
        step(p, () -> {
            cast(p, SpellNode.of(key("slothful_sigil")).then(SpellNode.of(key("crushing"))),
                    SpellTarget.of(new BlockHitResult(rune.getCenter(), Direction.UP, rune, false), new Vec3(0, -1, 0)), 1);
            laid[0] = charges(level, rune);
            h.assertTrue(laid[0] > 0, "the rune was laid, charges " + laid[0]);
            on.add(spawn(h, EntityType.ARMOR_STAND, top));
            TamableAnimal pet = spawn(h, EntityType.WOLF, top);
            pet.tame(p);
            on.add(pet);
        }).run();
        h.startSequence().thenExecuteAfter(7, step(p, () -> {
            h.assertTrue(charges(level, rune) == laid[0], "an armour stand and the caster's pet use no charge");
            on.forEach(LivingEntity::discard);
            on.clear();
            on.add(spawn(h, EntityType.COW, top));
        })).thenExecuteAfter(7, step(p, () -> {
            int left = charges(level, rune);
            h.assertTrue(left == (laid[0] == 1 ? -1 : laid[0] - 1), "a cow uses one charge of " + laid[0] + ", left " + left);
            on.forEach(LivingEntity::discard);
            cast(p, SpellNode.of(key("slothful_sigil")).then(SpellNode.of(key("crushing"))),
                    SpellTarget.of(new BlockHitResult(rune.getCenter(), Direction.UP, rune, false), new Vec3(0, -1, 0)), 1);
            h.assertTrue(charges(level, rune) == laid[0], "a new rune was laid");
            level.setBlockAndUpdate(rune, Blocks.AIR.defaultBlockState());
        })).thenExecuteAfter(7, step(p, () -> {
            h.assertTrue(charges(level, rune) == -1, "the rune goes with its block");
            clearItems(h);
            HotfixChecks.remove(p);
            LOG.info("CHECKS forsakenmagic Slothful Sigil: stand and pet ignored, cow triggers, rune goes with its block");
        })).thenSucceed();
    }

    // ---- zombified piglins ----

    @GameTest(templateNamespace = NS, template = "totem_floor", batch = "piglin_rolls_once", timeoutTicks = 100)
    @SuppressWarnings("unchecked")
    public static void piglinRollsOnce(GameTestHelper h) {
        ServerLevel nether = h.getLevel().getServer().getLevel(Level.NETHER);
        h.assertTrue(nether != null, "the test server has a Nether");
        Map<String, Double> before = (Map<String, Double>) field(FMTuning.class, null, "values");
        try {
            Map<String, Double> always = new HashMap<>(before);
            always.put("envy.spawn_chance", 1.0);
            tuning(always);
            LivingEntity piglin = EntityType.ZOMBIFIED_PIGLIN.create(nether);
            NeoForge.EVENT_BUS.post(new EntityJoinLevelEvent(piglin, nether));
            h.assertTrue(!piglin.getMainHandItem().isEmpty() && !piglin.getMainHandItem().is(Items.GOLDEN_SWORD),
                    "a new zombified piglin gets its crystal, holds " + piglin.getMainHandItem());
            piglin.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.GOLDEN_SWORD));
            NeoForge.EVENT_BUS.post(new EntityJoinLevelEvent(piglin, nether));
            h.assertTrue(piglin.getMainHandItem().is(Items.GOLDEN_SWORD), "coming back it keeps its sword, holds " + piglin.getMainHandItem());
            LOG.info("CHECKS forsakenmagic zombified piglin: one roll, then it keeps what it holds");
        } finally {
            tuning(before);
        }
        h.succeed();
    }

    // ---- items ----

    @GameTest(templateNamespace = NS, template = "totem_floor", batch = "taint_shovel_respects_claims", timeoutTicks = 100)
    public static void taintShovel(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer p = HotfixChecks.player(h, new BlockPos(1, 1, 1));
        BlockPos kept = h.absolutePos(NEAR), open = h.absolutePos(FAR), floor = h.absolutePos(new BlockPos(1, 0, 1));
        Consumer<BlockEvent.BreakEvent> claim = e -> {
            if (e.getPos().equals(kept)) {
                e.setCanceled(true);
            }
        };
        try {
            Block flux = BuiltInRegistries.BLOCK.stream().filter(b -> b.defaultBlockState().is(TaintShovelItem.FLUX)).findFirst().orElseThrow();
            level.setBlock(kept, flux.defaultBlockState(), Block.UPDATE_CLIENTS);
            level.setBlock(open, flux.defaultBlockState(), Block.UPDATE_CLIENTS);
            ItemStack shovel = new ItemStack(FMRegistry.TAINT_SHOVEL.get());
            p.setItemInHand(InteractionHand.MAIN_HAND, shovel);
            NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, BlockEvent.BreakEvent.class, claim);
            shovel.useOn(new UseOnContext(p, InteractionHand.MAIN_HAND, new BlockHitResult(floor.getCenter(), Direction.UP, floor, false)));
            h.assertTrue(level.getBlockState(kept).is(flux), "flux in a claim stays");
            h.assertTrue(level.getBlockState(open).isAir(), "flux in the open goes");
            h.assertTrue(shovel.getDamageValue() == 1, "one durability for one block, used " + shovel.getDamageValue());
            LOG.info("CHECKS forsakenmagic Purifying Shovel: cleans the open block, leaves the claimed one");
        } finally {
            NeoForge.EVENT_BUS.unregister(claim);
            level.setBlock(kept, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            level.setBlock(open, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            HotfixChecks.remove(p);
        }
        h.succeed();
    }

    @GameTest(templateNamespace = NS, template = "totem_floor", batch = "sin_ward_one_per_hit", timeoutTicks = 100)
    public static void sinWard(GameTestHelper h) {
        if (!WitcheryCompat.loaded()) {
            LOG.info("CHECKS forsakenmagic sin ward: skipped, Witchery is not in this run");
            h.succeed();
            return;
        }
        ServerLevel level = h.getLevel();
        ServerPlayer p = HotfixChecks.player(h, NEAR);
        Item poppet = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("witchery", "poppet"));
        CompoundTag tag = new CompoundTag();
        tag.putString(WitcheryCompat.SIN_KEY, "wrath");
        ItemStack wards = new ItemStack(poppet, 5);
        wards.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        p.getInventory().setItem(9, wards);
        // The hit is asked about directly: a player who just joined can't be hurt yet.
        Runnable burn = step(p, () -> h.assertTrue(
                CommonHooks.onEntityIncomingDamage(p, new DamageContainer(level.damageSources().onFire(), 1)), "a ward stops the fire"));
        burn.run();
        var sequence = h.startSequence();
        for (int i = 1; i < 10; i++) {
            sequence.thenExecuteAfter(1, burn);
        }
        sequence.thenExecute(step(p, () -> {
            int left = p.getInventory().getItem(9).getCount();
            h.assertTrue(left == 4, "ten ticks of fire use one ward, left " + left);
            HotfixChecks.remove(p);
            LOG.info("CHECKS forsakenmagic sin ward: {} of 5 left after ten ticks of fire", left);
        })).thenSucceed();
    }

    // ---- held spells ----

    /** Casts from a wand by the same private path the wand's use, hold and release take. */
    private static boolean wandCast(ServerPlayer p, Spell spell, float visShare) {
        try {
            var cast = SpellCasting.class.getDeclaredMethod("cast", Player.class, ItemStack.class, ItemStack.class, Spell.class,
                    SpellSummary.class, float.class, float.class);
            cast.setAccessible(true);
            var summary = new SpellSummary(1, 10, 1, 0, Map.of(), 1, 1, 1, 0, 0, 5, List.of());
            return (boolean) cast.invoke(null, p, p.getMainHandItem(), ItemStack.EMPTY, spell, summary, visShare, visShare);
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException(ex);
        }
    }

    @GameTest(templateNamespace = NS, template = "totem_floor", batch = "held_spell_price", timeoutTicks = 100)
    public static void heldPrice(GameTestHelper h) {
        ServerPlayer p = HotfixChecks.player(h, NEAR);
        Consumer<SpellCastEvent.Pre> free = e -> {
            if (e.caster() == p) {
                e.setVisCost(0);
            }
        };
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, false, SpellCastEvent.Pre.class, free);
        try {
            SpellNode parts = SpellNode.of(Spell.ORIGIN).then(SpellNode.of(key("blood_price")).withSetting("level", 1)
                    .then(SpellNode.of(key("warp_surge")).then(SpellNode.of(key("recall")))));
            for (CastStyle style : new CastStyle[] {CastStyle.INSTANT, CastStyle.CHANNELED}) {
                boolean held = style == CastStyle.CHANNELED;
                p.setHealth(p.getMaxHealth());
                int warp = WarpHelper.getWarp(p).get(WarpType.TEMPORARY);
                for (int pulse = 0; pulse < (held ? 4 : 1); pulse++) {
                    h.assertTrue(wandCast(p, new Spell(style, parts), held ? 0.25F : 1), style + " cast went off");
                    h.assertTrue(HeldPrice.share() == 1, "the share is put back after a cast");
                }
                float lost = p.getMaxHealth() - p.getHealth();
                int gained = WarpHelper.getWarp(p).get(WarpType.TEMPORARY) - warp;
                h.assertTrue(Math.abs(lost - 2) < 0.01F, style + " cost " + lost + " health in a second, not 2");
                h.assertTrue(gained == 2, style + " gave " + gained + " warp in a second, not 2");
                LOG.info("CHECKS forsakenmagic held price: {} cost {} health and gave {} warp", style, lost, gained);
            }
        } finally {
            NeoForge.EVENT_BUS.unregister(free);
            HotfixChecks.remove(p);
        }
        h.succeed();
    }

    // ---- one claim for each target ----

    @GameTest(templateNamespace = NS, template = "totem_floor", batch = "spell_hits_once", timeoutTicks = 100)
    public static void hurtCooldownKept(GameTestHelper h) {
        ServerPlayer p = HotfixChecks.player(h, NEAR);
        LivingEntity victim = spawn(h, EntityType.VINDICATOR, FAR);
        try {
            castAt(p, "crushing", victim, 1);
            float once = victim.getHealth();
            h.assertTrue(once < victim.getMaxHealth(), "the first cast hurt");
            castAt(p, "crushing", victim, 1);
            h.assertTrue(victim.getHealth() == once, "a second cast in the same tick got through the hurt cooldown: " + once + " -> " + victim.getHealth());
            LOG.info("CHECKS forsakenmagic hurt cooldown kept at {} health", once);
        } finally {
            victim.discard();
            HotfixChecks.remove(p);
        }
        h.succeed();
    }

    // ---- scepter cores ----

    @GameTest(templateNamespace = NS, template = "totem_floor", batch = "empty_scepter_casts", timeoutTicks = 100)
    public static void emptyScepter(GameTestHelper h) {
        ServerPlayer p = HotfixChecks.player(h, NEAR);
        try {
            ItemStack wand = new ItemStack(TTItems.WAND.get());
            p.setItemInHand(InteractionHand.MAIN_HAND, wand);
            wand.set(TTDataComponents.WAND_PARTS.get(), WandParts.starter());
            h.assertTrue(!TwilightCompat.paysForCast(p, wand), "a plain wand has no core to pay");
            if (TwilightCompat.loaded()) {
                wand.set(TTDataComponents.WAND_PARTS.get(), new WandParts(WandParts.starter().cap(), FMRegistry.ROD_ZOMBIE.get(), false));
                wand.set(FMComponents.SCEPTER_CHARGES.get(), 1);
                h.assertTrue(TwilightCompat.paysForCast(p, wand), "one charge pays");
                wand.set(FMComponents.SCEPTER_CHARGES.get(), 0);
                h.assertTrue(!TwilightCompat.paysForCast(p, wand), "a spent core with no fuel can't pay");
                var fuel = TagKey.create(Registries.ITEM, ForsakenMagic.id("core_fuel/zombie"));
                Item item = BuiltInRegistries.ITEM.stream().filter(i -> new ItemStack(i).is(fuel)).findFirst().orElse(null);
                h.assertTrue(item != null, "the zombie core has a fuel");
                p.getInventory().add(new ItemStack(item, 2));
                h.assertTrue(TwilightCompat.paysForCast(p, wand), "fuel in the inventory pays");
                h.assertTrue(p.getInventory().countItem(item) == 2, "asking takes no fuel");

                ResearchGrants.grantAll(p);
                ItemStack focus = new ItemStack(TTItems.FOCUS_3.get());
                Spells.setSpell(focus, new Spell(CastStyle.INSTANT, SpellNode.of(Spell.ORIGIN).then(SpellNode.of(key("disarm")))));
                SpellCasting.use(h.getLevel(), p, InteractionHand.MAIN_HAND, wand, focus);
                h.assertTrue(p.getInventory().countItem(item) == 1 && wand.getOrDefault(FMComponents.SCEPTER_CHARGES.get(), 0) > 0,
                        "an instant spell from an empty wand used one fuel");
            }
            LOG.info("CHECKS forsakenmagic empty scepter: core checked {}", TwilightCompat.loaded());
        } finally {
            HotfixChecks.remove(p);
        }
        h.succeed();
    }

    // ---- Warp Pact ----

    @GameTest(templateNamespace = NS, template = "totem_floor", batch = "warp_pact_ends_on_death", timeoutTicks = 100)
    public static void pactEndsOnDeath(GameTestHelper h) {
        ServerPlayer old = HotfixChecks.player(h, NEAR);
        ServerPlayer back = HotfixChecks.player(h, FAR);
        String tag = "forsakenmagic_warp_pact";
        try {
            CompoundTag pact = new CompoundTag();
            pact.putLong("End", h.getLevel().getGameTime() + 24000);
            old.getPersistentData().put(tag, pact);
            NeoForge.EVENT_BUS.post(new PlayerEvent.Clone(back, old, true));
            h.assertTrue(!back.getPersistentData().contains(tag), "death ends the pact");
            NeoForge.EVENT_BUS.post(new PlayerEvent.Clone(back, old, false));
            h.assertTrue(back.getPersistentData().contains(tag), "leaving the End keeps the pact");
            LOG.info("CHECKS forsakenmagic warp pact: gone after death, kept otherwise");
        } finally {
            HotfixChecks.remove(old, back);
        }
        h.succeed();
    }

    // ---- Wrath Cage ----

    @GameTest(templateNamespace = NS, template = "totem_floor", batch = "cage_fuel_goes_with_mob", timeoutTicks = 100)
    public static void cageFuel(GameTestHelper h) {
        BlockPos pos = new BlockPos(1, 1, 1);
        h.setBlock(pos, FMBlocks.WRATH_CAGE.get());
        var cage = (WrathCageBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(pos));
        h.assertTrue(cage != null, "Wrath Cage block entity placed");
        cage.swapMob(EntityType.ZOMBIE);
        cage.addSpawns(5, 10);
        cage.swapMob(EntityType.ZOMBIE);
        h.assertTrue((int) field(WrathCageBlockEntity.class, cage, "fuel") == 5, "the same mob keeps its paid spawns");
        cage.swapMob(EntityType.BLAZE);
        h.assertTrue((int) field(WrathCageBlockEntity.class, cage, "fuel") == 0, "another mob starts with none");
        LOG.info("CHECKS forsakenmagic cage fuel: kept for the same mob, cleared for another");
        h.succeed();
    }
}
