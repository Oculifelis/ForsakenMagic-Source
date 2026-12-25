package com.oculifelis.checks.forsakenmagic;

import com.forsakenmagic.block.SinCenser;
import com.forsakenmagic.compat.malum.SinTotemContent;
import com.forsakenmagic.compat.malum.SinTotemPoleBlockEntity;
import com.forsakenmagic.data.FMTuning;
import com.forsakenmagic.event.FMEvents;
import com.leclowndu93150.thaumaturge.api.aura.AuraHelper;
import com.leclowndu93150.thaumaturge.api.warp.WarpHelper;
import com.leclowndu93150.thaumaturge.api.warp.WarpType;
import com.leclowndu93150.thaumaturge.content.research.ResearchGrants;
import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import io.netty.channel.embedded.EmbeddedChannel;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.slf4j.Logger;

/**
 * Sin totem rites with Malum present: the corrupted warp roll and Gluttony flux drain, and Envy's extra loot. The totem is driven
 * through its own server tick in one go, so no other ticks (aura spread, other tests) run between the steps.
 */
@GameTestHolder(VerificationChecks.ID)
@PrefixGameTestTemplate(false)
public final class SinTotemChecks {
    private static final Logger LOG = LogUtils.getLogger();
    private static final String NS = VerificationChecks.ID;
    private static final BlockPos BASE = new BlockPos(4, 1, 4);
    private static final BlockPos POLE = BASE.above();

    private SinTotemChecks() {
    }

    private static Block block(String id) {
        Block b = BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id));
        if (b == null || BuiltInRegistries.BLOCK.getKey(b).getPath().equals("air")) {
            throw new IllegalStateException("Missing block " + id);
        }
        return b;
    }

    private static int ticks(String key) {
        return Math.max(1, (int) FMTuning.get("sin_totem." + key));
    }

    /** Builds a running totem: a Malum Totem Base with one sin pole on it, started as a totemic staff would. */
    private static SinTotemPoleBlockEntity totem(GameTestHelper h, String base, Block pole, boolean corrupted) {
        h.setBlock(BASE, block(base));
        h.setBlock(POLE, pole);
        SinTotemPoleBlockEntity be = h.getBlockEntity(POLE);
        h.assertTrue(be != null, "sin totem pole has its block entity");
        h.assertTrue(be.onBase(), "pole stands on a Malum Totem Base");
        be.toggle(h.getLevel());
        h.assertTrue(be.active(), "totem started");
        h.assertTrue(be.corrupted() == corrupted, "totem runs the " + (corrupted ? "corrupted" : "plain") + " rite");
        return be;
    }

    private static void setAge(SinTotemPoleBlockEntity be, int age) {
        try {
            Field f = SinTotemPoleBlockEntity.class.getDeclaredField("age");
            f.setAccessible(true);
            f.setInt(be, age);
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static void tick(SinTotemPoleBlockEntity be, ServerLevel level) {
        try {
            Method m = SinTotemPoleBlockEntity.class.getDeclaredMethod("serverTick", ServerLevel.class);
            m.setAccessible(true);
            m.invoke(be, level);
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static ServerPlayer player(GameTestHelper h, BlockPos rel) {
        ServerLevel level = h.getLevel();
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "totem-check"), false);
        ServerPlayer player = new ServerPlayer(level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        net.neoforged.neoforge.network.registration.NetworkRegistry.configureMockConnection(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        BlockPos at = h.absolutePos(rel);
        player.teleportTo(level, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
        return player;
    }

    /** The first roll a seed gives, the same draw the rite makes on its warp tick. */
    private static double firstRoll(RandomSource random, long seed) {
        random.setSeed(seed);
        return random.nextDouble();
    }

    /** One warp tick of the rite with the level's random seeded first; returns the temporary warp gained. */
    private static int warpTick(SinTotemPoleBlockEntity be, ServerLevel level, ServerPlayer p, long seed) {
        int interval = ticks("corrupt_warp_interval_ticks");
        int before = WarpHelper.getWarp(p).get(WarpType.TEMPORARY);
        setAge(be, interval - 1);
        level.getRandom().setSeed(seed);
        tick(be, level);
        return WarpHelper.getWarp(p).get(WarpType.TEMPORARY) - before;
    }

    @GameTest(templateNamespace = NS, template = "totem_floor", batch = "sin_totem_warp", timeoutTicks = 100)
    public static void corruptedWarpRoll(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        // Pride on a soulwood base: the corrupted rite whose own effect works through events, so the tick is the warp roll.
        SinTotemPoleBlockEntity be = totem(h, "malum:soulwood_totem_base", SinTotemContent.RUNEWOOD.get(SinCenser.PRIDE).get(), true);
        ServerPlayer p = player(h, BASE.offset(2, 0, 0));
        try {
            double chance = FMTuning.get("sin_totem.corrupt_warp_chance");
            h.assertTrue(chance > 0 && chance < 1, "warp chance is between 0 and 1: " + chance);
            RandomSource random = level.getRandom();
            long hit = -1, miss = -1;
            for (long s = 1; s < 100000 && (hit < 0 || miss < 0); s++) {
                double d = firstRoll(random, s);
                if (d < chance && hit < 0) hit = s;
                if (d >= chance && miss < 0) miss = s;
            }
            h.assertTrue(hit > 0 && miss > 0, "seeds found for both outcomes");
            double hitRoll = firstRoll(random, hit), missRoll = firstRoll(random, miss);

            int gained = warpTick(be, level, p, hit);
            h.assertValueEqual(gained, 1, "temporary warp after a roll of " + hitRoll + " under chance " + chance);
            int none = warpTick(be, level, p, miss);
            h.assertValueEqual(none, 0, "temporary warp after a roll of " + missRoll + " at or over chance " + chance);

            // The tick between warp ticks never rolls.
            setAge(be, 0);
            int off = WarpHelper.getWarp(p).get(WarpType.TEMPORARY);
            random.setSeed(hit);
            tick(be, level);
            h.assertValueEqual(WarpHelper.getWarp(p).get(WarpType.TEMPORARY) - off, 0, "temporary warp off the warp tick");

            // Rate over many warp ticks from one seed.
            int rolls = 4000, hits = 0;
            int interval = ticks("corrupt_warp_interval_ticks");
            random.setSeed(20261211L);
            for (int i = 0; i < rolls; i++) {
                int before = WarpHelper.getWarp(p).get(WarpType.TEMPORARY);
                setAge(be, interval - 1);
                tick(be, level);
                hits += WarpHelper.getWarp(p).get(WarpType.TEMPORARY) - before;
            }
            double expected = rolls * chance, sd = Math.sqrt(rolls * chance * (1 - chance));
            h.assertTrue(Math.abs(hits - expected) <= 4 * sd, "warp rate " + hits + "/" + rolls + " within 4 sd of " + expected);
            LOG.info("CHECKS forsakenmagic corrupted warp roll: chance {}, seed {} rolled {} gave {}, seed {} rolled {} gave {}, off tick gave 0, rate {}/{} (expected {})",
                    chance, hit, hitRoll, gained, miss, missRoll, none, hits, rolls, expected);
        } finally {
            be.deactivate(level);
            level.getServer().getPlayerList().remove(p);
        }
        h.succeed();
    }

    @GameTest(templateNamespace = NS, template = "totem_floor", batch = "sin_totem_gluttony", timeoutTicks = 100)
    public static void corruptedGluttonyDrain(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        // Gluttony carved into soulwood on a runewood base: corrupted by the carving.
        SinTotemPoleBlockEntity be = totem(h, "malum:runewood_totem_base", SinTotemContent.SOULWOOD.get(SinCenser.GLUTTONY).get(), true);
        try {
            BlockPos at = be.getBlockPos();
            int interval = ticks("corrupt_gluttony_interval_ticks");
            double flux = FMTuning.get("sin_totem.corrupt_gluttony_flux");
            int cycles = 3, span = cycles * interval;
            double expected = cycles * flux;
            AuraHelper.addFlux(level, at, (float) (expected + 10));
            float start = AuraHelper.getFlux(level, at);
            h.assertTrue(start >= expected + 1, "aura holds enough flux to drain: " + start);

            float[] after = new float[cycles];
            int cycle = 0;
            for (int t = 1; t <= span; t++) {
                tick(be, level);
                if (t % interval == 0) after[cycle++] = AuraHelper.getFlux(level, at);
            }
            float end = AuraHelper.getFlux(level, at);
            double drained = start - end;
            h.assertTrue(Math.abs(drained - expected) < 1e-3, "flux drained over " + span + " ticks: " + drained + ", expected " + expected);
            float prev = start;
            for (int i = 0; i < cycles; i++) {
                h.assertTrue(Math.abs((prev - after[i]) - flux) < 1e-3, "drain in interval " + (i + 1) + ": " + (prev - after[i]) + ", expected " + flux);
                prev = after[i];
            }
            // One tick short of the next interval drains nothing more.
            for (int t = 1; t < interval; t++) tick(be, level);
            h.assertTrue(Math.abs(AuraHelper.getFlux(level, at) - end) < 1e-3, "no drain between intervals");
            LOG.info("CHECKS forsakenmagic corrupted gluttony drain: {} flux over {} ticks (tuning {} flux every {} ticks), start {} end {}",
                    drained, span, flux, interval, start, end);
        } finally {
            be.deactivate(level);
        }
        h.succeed();
    }

    /** Swaps the loaded tuning values and returns the ones that were there. */
    @SuppressWarnings("unchecked")
    private static Map<String, Double> tuning(Map<String, Double> values) {
        try {
            Field f = FMTuning.class.getDeclaredField("values");
            f.setAccessible(true);
            Map<String, Double> before = (Map<String, Double>) f.get(null);
            f.set(null, values);
            return before;
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException(ex);
        }
    }

    @GameTest(templateNamespace = NS, template = "totem_floor", batch = "sin_totem_envy", timeoutTicks = 100)
    public static void envyNeverCopiesGear(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        SinTotemPoleBlockEntity be = totem(h, "malum:runewood_totem_base", SinTotemContent.RUNEWOOD.get(SinCenser.ENVY).get(), false);
        ServerPlayer p = player(h, BASE.offset(2, 0, 0));
        Map<String, Double> before = tuning(Map.of());
        try {
            Map<String, Double> always = new HashMap<>(before);
            always.put("sin_totem.envy_chance", 1.0);
            tuning(always);
            BlockPos spot = BASE.offset(-2, 0, 0);
            int[] drops = HotfixChecks.killAndCount(h, HotfixChecks.armedZombie(h, spot, NS + ":one_bone"), p);
            h.assertTrue(drops[0] == 1 && drops[1] == 2, "Envy rolls the mob's table twice and never its gear: "
                    + drops[1] + " bones, " + drops[0] + " swords");
            LOG.info("CHECKS forsakenmagic envy totem: {} bones, {} sword", drops[1], drops[0]);
        } finally {
            tuning(before);
            be.deactivate(level);
            level.getServer().getPlayerList().remove(p);
        }
        h.succeed();
    }

    @GameTest(templateNamespace = NS, template = "totem_floor", batch = "sin_totem_carve", timeoutTicks = 100)
    public static void crystalCarvesTotem(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer p = player(h, BASE.offset(2, 0, 0));
        try {
            ResearchGrants.grantAll(p);
            BlockPos log = h.absolutePos(BASE);
            level.setBlockAndUpdate(log, block("malum:runewood_log").defaultBlockState());
            ItemStack crystals = FMEvents.viceCrystal(level, FMEvents.INVIDIA, 2);
            h.assertTrue(crystals.getCount() == 2, "made two invidia crystals: " + crystals);
            p.setItemInHand(InteractionHand.MAIN_HAND, crystals);
            p.gameMode.useItemOn(p, level, crystals, InteractionHand.MAIN_HAND, new BlockHitResult(log.getCenter(), Direction.EAST, log, false));
            h.assertTrue(level.getBlockState(log).is(SinTotemContent.RUNEWOOD.get(SinCenser.ENVY).get()), "the log became the Envy pole: " + level.getBlockState(log));
            h.assertTrue(p.getMainHandItem().getCount() == 1, "carving used one crystal");
            LOG.info("CHECKS forsakenmagic totem carving: an invidia crystal makes the Envy pole");
        } finally {
            h.setBlock(BASE, Blocks.AIR);
            level.getServer().getPlayerList().remove(p);
        }
        h.succeed();
    }
}
