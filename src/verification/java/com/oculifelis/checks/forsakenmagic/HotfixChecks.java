package com.oculifelis.checks.forsakenmagic;

import com.forsakenmagic.FMComponents;
import com.forsakenmagic.FMRegistry;
import com.forsakenmagic.ForsakenMagic;
import com.forsakenmagic.block.CageUpgrades;
import com.forsakenmagic.compat.TwilightCompat;
import com.leclowndu93150.thaumaturge.api.spell.CastStyle;
import com.leclowndu93150.thaumaturge.api.spell.Spell;
import com.leclowndu93150.thaumaturge.api.spell.SpellNode;
import com.leclowndu93150.thaumaturge.api.spell.Spells;
import com.leclowndu93150.thaumaturge.api.spell.cast.SpellTarget;
import com.leclowndu93150.thaumaturge.api.spell.event.SpellCastEvent;
import com.leclowndu93150.thaumaturge.api.spell.part.SpellPart;
import com.leclowndu93150.thaumaturge.content.casters.CasterManager;
import com.leclowndu93150.thaumaturge.content.research.ResearchGrants;
import com.leclowndu93150.thaumaturge.content.spell.casting.SpellCasting;
import com.leclowndu93150.thaumaturge.content.wands.WandParts;
import com.leclowndu93150.thaumaturge.content.wands.WandVisHelper;
import com.leclowndu93150.thaumaturge.registry.TTDataComponents;
import com.leclowndu93150.thaumaturge.registry.TTItems;
import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import org.slf4j.Logger;

/** Checks for the 0.20.0.3 fixes: free casts, repeated drops, claims and PvP. */
public final class HotfixChecks {
    private static final Logger LOG = LogUtils.getLogger();
    private static final BlockPos SPOT = new BlockPos(1, 1, 1);
    private static final String SWORD = "borrowed sword";

    static final Map<String, Consumer<GameTestHelper>> TESTS = new LinkedHashMap<>();

    static {
        TESTS.put("scepter_core_casts_free", HotfixChecks::freeCast);
        TESTS.put("echo_never_copies_gear", HotfixChecks::echoNeverCopiesGear);
        TESTS.put("crushing_soulfire_respect_claims", HotfixChecks::crushingSoulfireRespectClaims);
        TESTS.put("disarm_respects_pvp", HotfixChecks::disarmRespectsPvp);
    }

    private HotfixChecks() {
    }

    static ServerPlayer player(GameTestHelper h, BlockPos rel) {
        ServerLevel level = h.getLevel();
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "hotfix-check"), false);
        ServerPlayer player = new ServerPlayer(level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
        // NeoForge syncs configs each tick to every player that is not local, and stops the server for one that never logged in.
        Connection connection = new Connection(PacketFlow.SERVERBOUND) {
            @Override
            public boolean isMemoryConnection() {
                return true;
            }
        };
        new EmbeddedChannel(connection);
        net.neoforged.neoforge.network.registration.NetworkRegistry.configureMockConnection(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        BlockPos at = h.absolutePos(rel);
        player.teleportTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        return player;
    }

    static void remove(ServerPlayer... players) {
        for (ServerPlayer p : players) {
            p.level().getServer().getPlayerList().remove(p);
        }
    }

    private static SpellNode part(String name) {
        return SpellNode.of(ResourceKey.create(SpellPart.REGISTRY_KEY, ForsakenMagic.id(name)));
    }

    private static void cast(LivingEntity caster, String part, SpellTarget target) {
        Spells.cast(caster, ItemStack.EMPTY, new Spell(CastStyle.INSTANT, part(part)), List.of(target), 20);
    }

    // ---- free casts ----

    /** One full-charge release. True when the spell went off, which is what starts the cooldown. */
    private static boolean release(ServerLevel level, ServerPlayer p, ItemStack wand, ItemStack focus) {
        CasterManager.startCooldown(p, 0);
        SpellCasting.release(level, p, wand, focus, 10000);
        return CasterManager.isCoolingDown(p);
    }

    static void freeCast(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer p = player(h, SPOT);
        Consumer<SpellCastEvent.Pre> free = e -> {
            if (e.caster() == p) {
                e.setVisCost(0);
            }
        };
        try {
            ResearchGrants.grantAll(p);
            ItemStack focus = new ItemStack(TTItems.FOCUS_3.get());
            Spell spell = new Spell(CastStyle.CHARGED, SpellNode.of(Spell.ORIGIN).then(part("disarm")));
            Spells.setSpell(focus, spell);
            var summary = Spells.analyze(spell, Spells.tierOf(focus).orElse(null), level.registryAccess(), p);
            h.assertTrue(summary.valid() && summary.vis() > 0, "the test spell can be cast and has a price: " + summary);

            ItemStack wand = new ItemStack(TTItems.WAND.get());
            wand.set(TTDataComponents.WAND_PARTS.get(), WandParts.starter());
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, wand);
            h.assertTrue(!release(level, p, wand, focus), "an empty wand can't pay the full price");
            NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, SpellCastEvent.Pre.class, free);
            h.assertTrue(release(level, p, wand, focus), "a cast whose price came down to nothing goes off");
            NeoForge.EVENT_BUS.unregister(free);

            if (TwilightCompat.loaded()) {
                wand.set(TTDataComponents.WAND_PARTS.get(), new WandParts(WandParts.starter().cap(), FMRegistry.ROD_LIFEDRAIN.get(), false));
                WandVisHelper.fill(wand);
                var before = WandVisHelper.chargeOf(wand);
                wand.set(FMComponents.SCEPTER_CHARGES.get(), 16);
                h.assertTrue(release(level, p, wand, focus), "a charged scepter core casts");
                h.assertTrue(wand.getOrDefault(FMComponents.SCEPTER_CHARGES.get(), -1) == 15, "the cast used one charge");
                h.assertTrue(WandVisHelper.chargeOf(wand).equals(before), "the cast used no vis");
            }
            LOG.info("CHECKS forsakenmagic free cast: refused at full price, cast at none, scepter core checked: {}", TwilightCompat.loaded());
        } finally {
            NeoForge.EVENT_BUS.unregister(free);
            remove(p);
        }
        h.succeed();
    }

    // ---- extra loot ----

    /** A grown zombie with a named sword it always drops, on {@code lootTable} when one is given. */
    static Zombie armedZombie(GameTestHelper h, BlockPos rel, String lootTable) {
        ServerLevel level = h.getLevel();
        Zombie zombie = EntityType.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
        if (lootTable != null) {
            CompoundTag tag = new CompoundTag();
            tag.putString("DeathLootTable", lootTable);
            zombie.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag));
        }
        zombie.setBaby(false);
        BlockPos at = h.absolutePos(rel);
        zombie.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        sword.set(DataComponents.CUSTOM_NAME, Component.literal(SWORD));
        zombie.setItemSlot(EquipmentSlot.MAINHAND, sword);
        zombie.setDropChance(EquipmentSlot.MAINHAND, 2.0F);
        level.addFreshEntity(zombie);
        return zombie;
    }

    /** Kills the zombie by the player's hand and returns {named swords, bones} on the ground; the drops are cleared. */
    static int[] killAndCount(GameTestHelper h, Zombie zombie, ServerPlayer killer) {
        ServerLevel level = h.getLevel();
        AABB box = zombie.getBoundingBox().inflate(3);
        zombie.hurtServer(level, level.damageSources().playerAttack(killer), 10000);
        h.assertTrue(zombie.isDeadOrDying(), "the zombie died");
        int swords = 0, bones = 0;
        for (ItemEntity drop : level.getEntitiesOfClass(ItemEntity.class, box)) {
            ItemStack stack = drop.getItem();
            if (stack.is(Items.DIAMOND_SWORD) && stack.getHoverName().getString().equals(SWORD)) {
                swords += stack.getCount();
            } else if (stack.is(Items.BONE)) {
                bones += stack.getCount();
            }
            drop.discard();
        }
        zombie.discard();
        return new int[] {swords, bones};
    }

    static void echoNeverCopiesGear(GameTestHelper h) {
        ServerPlayer p = player(h, SPOT);
        try {
            Zombie plain = armedZombie(h, SPOT, null);
            plain.getPersistentData().putInt(CageUpgrades.ECHO_TAG, 3);
            int swords = killAndCount(h, plain, p)[0];
            h.assertTrue(swords == 1, "a zombie from an Echoing cage drops its sword once, got " + swords);
            Zombie bony = armedZombie(h, SPOT, VerificationChecks.ID + ":one_bone");
            bony.getPersistentData().putInt(CageUpgrades.ECHO_TAG, 3);
            int[] drops = killAndCount(h, bony, p);
            h.assertTrue(drops[0] == 1 && drops[1] == 4, "three Echoing levels roll the mob's own table four times: "
                    + drops[1] + " bones, " + drops[0] + " swords");
            LOG.info("CHECKS forsakenmagic Echoing cage: one sword, {} bones", drops[1]);
        } finally {
            remove(p);
        }
        h.succeed();
    }

    // ---- claims ----

    private static void crushAndBurn(GameTestHelper h, ServerPlayer p, BlockPos stone, BlockPos sand, boolean allowed) {
        ServerLevel level = h.getLevel();
        level.setBlockAndUpdate(stone, Blocks.STONE.defaultBlockState());
        level.setBlockAndUpdate(sand, Blocks.SOUL_SAND.defaultBlockState());
        level.setBlockAndUpdate(sand.above(), Blocks.AIR.defaultBlockState());
        Vec3 down = new Vec3(0, -1, 0);
        cast(p, "crushing", SpellTarget.of(new BlockHitResult(stone.getCenter(), Direction.UP, stone, false), down));
        cast(p, "soulfire", SpellTarget.of(new BlockHitResult(sand.getCenter(), Direction.UP, sand, false), down));
        Block ground = level.getBlockState(stone).getBlock(), above = level.getBlockState(sand.above()).getBlock();
        h.assertTrue(ground == (allowed ? Blocks.COBBLESTONE : Blocks.STONE), "Crushing, allowed " + allowed + ": " + ground);
        h.assertTrue(above == (allowed ? Blocks.SOUL_FIRE : Blocks.AIR), "Soulfire, allowed " + allowed + ": " + above);
        level.setBlockAndUpdate(sand.above(), Blocks.AIR.defaultBlockState());
    }

    static void crushingSoulfireRespectClaims(GameTestHelper h) {
        ServerPlayer p = player(h, SPOT);
        BlockPos stone = h.absolutePos(new BlockPos(0, 1, 0)), sand = h.absolutePos(new BlockPos(2, 1, 2));
        Consumer<BreakBlockEvent> noBreak = e -> {
            if (e.getPos().equals(stone)) {
                e.setCanceled(true);
            }
        };
        Consumer<BlockEvent.EntityPlaceEvent> noPlace = e -> {
            if (e.getPos().equals(sand.above())) {
                e.setCanceled(true);
            }
        };
        try {
            crushAndBurn(h, p, stone, sand, true);
            NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, BreakBlockEvent.class, noBreak);
            NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, BlockEvent.EntityPlaceEvent.class, noPlace);
            crushAndBurn(h, p, stone, sand, false);
            LOG.info("CHECKS forsakenmagic Crushing and Soulfire: both work in the open, neither changes a protected block");
        } finally {
            NeoForge.EVENT_BUS.unregister(noBreak);
            NeoForge.EVENT_BUS.unregister(noPlace);
            remove(p);
        }
        h.succeed();
    }

    // ---- PvP ----

    /** Casts Disarm at the victim holding a sword; true when the sword left its hand. */
    private static boolean disarmed(ServerPlayer caster, LivingEntity victim) {
        victim.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        cast(caster, "disarm", SpellTarget.entity(victim, caster.getLookAngle()));
        return victim.getMainHandItem().isEmpty();
    }

    static void disarmRespectsPvp(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer caster = player(h, SPOT), other = player(h, new BlockPos(2, 1, 2));
        var server = level.getServer();
        boolean pvp = level.isPvpAllowed();
        try {
            level.getGameRules().set(GameRules.PVP, false, server);
            h.assertTrue(!disarmed(caster, other), "with PvP off a player keeps the sword");
            level.getGameRules().set(GameRules.PVP, true, server);
            h.assertTrue(disarmed(caster, other), "with PvP on a player drops the sword");
            Wolf pet = EntityType.WOLF.create(level, EntitySpawnReason.COMMAND);
            BlockPos at = h.absolutePos(new BlockPos(0, 1, 2));
            pet.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
            level.addFreshEntity(pet);
            h.assertTrue(disarmed(caster, pet), "a wild wolf drops what it holds");
            pet.tame(caster);
            h.assertTrue(!disarmed(caster, pet), "the caster's own pet keeps what it holds");
            pet.discard();
            LOG.info("CHECKS forsakenmagic Disarm: PvP off keeps, PvP on drops, own pet keeps");
        } finally {
            level.getGameRules().set(GameRules.PVP, pvp, server);
            level.getEntitiesOfClass(ItemEntity.class, new AABB(h.absolutePos(SPOT)).inflate(4)).forEach(ItemEntity::discard);
            remove(caster, other);
        }
        h.succeed();
    }
}
