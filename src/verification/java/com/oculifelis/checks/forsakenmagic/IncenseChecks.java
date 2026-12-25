package com.oculifelis.checks.forsakenmagic;

import com.forsakenmagic.compat.BotaniaCompat;
import com.leclowndu93150.thaumaturge.registry.TTMobEffects;
import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import io.netty.channel.embedded.EmbeddedChannel;
import java.lang.reflect.Field;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.slf4j.Logger;

/**
 * Sane Thoughts on an incense stick, with whichever Botania the run loads (FM_BOTANIA=official or revived): the real
 * Botanical Brewery fills an incense stick from the Sane Thoughts recipe, the real Incense Plate burns it for Botania's
 * duration times 60 and gives a nearby player Warp Ward. The blood pendant still refuses the brew, as in 1.7.10.
 * Without Botania the check has nothing to test and passes.
 */
@GameTestHolder(VerificationChecks.ID)
@PrefixGameTestTemplate(false)
public final class IncenseChecks {
    private static final Logger LOG = LogUtils.getLogger();
    private static final String NS = VerificationChecks.ID;
    private static final BlockPos BREWERY = new BlockPos(2, 1, 2);
    private static final BlockPos PLATE = new BlockPos(6, 1, 6);
    private static final int WARD_TICKS = 12000;
    private static final int BURN_MULTIPLIER = 60;

    private IncenseChecks() {
    }

    private static Item item(String id) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
    }

    private static Block block(String id) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id));
    }

    private static ServerPlayer player(GameTestHelper h, BlockPos rel) {
        ServerLevel level = h.getLevel();
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "incense-check"), false);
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

    /** The two Botanias put the same blocks under different classes; this hides which one runs. */
    private interface Side {
        String breweryId();

        void feedBrewery(BlockEntity brewery);

        boolean addToBrewery(BlockEntity brewery, ItemStack stack);

        boolean isSaneThoughts(ItemStack stack);

        boolean pendantTakes();

        boolean plateAccepts(BlockEntity plate, ItemStack stack);

        void lightPlate(BlockEntity plate, ItemStack stack);
    }

    private static final class Official implements Side {
        @Override
        public String breweryId() {
            return "botania:botanical_brewery";
        }

        @Override
        public void feedBrewery(BlockEntity brewery) {
            var be = (vazkii.botania.common.block.block_entity.BotanicalBreweryBlockEntity) brewery;
            be.receiveMana(Math.max(1, be.getManaCost()));
        }

        @Override
        public boolean addToBrewery(BlockEntity brewery, ItemStack stack) {
            return ((vazkii.botania.common.block.block_entity.BotanicalBreweryBlockEntity) brewery).addItem(null, stack, InteractionHand.MAIN_HAND);
        }

        @Override
        public boolean isSaneThoughts(ItemStack stack) {
            var brew = ((vazkii.botania.common.item.brew.IncenseStickItem) stack.getItem()).getBrew(stack);
            return brew == com.forsakenmagic.compat.botania.BotaniaContent.SANE_THOUGHTS.get();
        }

        @Override
        public boolean pendantTakes() {
            return com.forsakenmagic.compat.botania.BotaniaContent.SANE_THOUGHTS.get().canInfuseBloodPendant();
        }

        @Override
        public boolean plateAccepts(BlockEntity plate, ItemStack stack) {
            return ((vazkii.botania.common.block.block_entity.IncensePlateBlockEntity) plate).acceptsItem(stack);
        }

        @Override
        public void lightPlate(BlockEntity plate, ItemStack stack) {
            var be = (vazkii.botania.common.block.block_entity.IncensePlateBlockEntity) plate;
            be.getItemHandler().setItem(0, stack);
            be.ignite();
        }
    }

    private static final class Revived implements Side {
        @Override
        public String breweryId() {
            return "botania:brewery";
        }

        @Override
        public void feedBrewery(BlockEntity brewery) {
            var be = (velrondevs.botania.common.block.block_entity.BreweryBlockEntity) brewery;
            be.receiveMana(Math.max(1, be.getManaCost()));
        }

        @Override
        public boolean addToBrewery(BlockEntity brewery, ItemStack stack) {
            return ((velrondevs.botania.common.block.block_entity.BreweryBlockEntity) brewery).addItem(null, stack, InteractionHand.MAIN_HAND);
        }

        @Override
        public boolean isSaneThoughts(ItemStack stack) {
            var brew = ((velrondevs.botania.common.item.brew.IncenseStickItem) stack.getItem()).getBrew(stack);
            return brew == com.forsakenmagic.compat.botania_revived.BotaniaContent.SANE_THOUGHTS.get();
        }

        @Override
        public boolean pendantTakes() {
            return com.forsakenmagic.compat.botania_revived.BotaniaContent.SANE_THOUGHTS.get().canInfuseBloodPendant();
        }

        @Override
        public boolean plateAccepts(BlockEntity plate, ItemStack stack) {
            return ((velrondevs.botania.common.block.block_entity.IncensePlateBlockEntity) plate).acceptsItem(stack);
        }

        @Override
        public void lightPlate(BlockEntity plate, ItemStack stack) {
            var be = (velrondevs.botania.common.block.block_entity.IncensePlateBlockEntity) plate;
            be.getItemHandler().setItem(0, stack);
            be.ignite();
        }
    }

    private static int timeLeft(BlockEntity plate) {
        try {
            Field f = plate.getClass().getDeclaredField("timeLeft");
            f.setAccessible(true);
            return f.getInt(plate);
        } catch (ReflectiveOperationException e) {
            return -1;
        }
    }

    @GameTest(templateNamespace = NS, template = "totem_floor", batch = "sane_thoughts_incense", timeoutTicks = 400)
    public static void saneThoughtsIncense(GameTestHelper h) {
        if (!ModList.get().isLoaded("botania") || !BotaniaCompat.loaded()) {
            LOG.info("[IncenseChecks] no Botania in this run; nothing to check");
            h.succeed();
            return;
        }
        boolean revived = BotaniaCompat.revived();
        Side side = revived ? new Revived() : new Official();
        String variant = revived ? "Botania Revived" : "Botania";
        if (side.pendantTakes()) {
            h.fail("Sane Thoughts must not go into the Tainted Blood Pendant (1.7.10 refused it)");
            return;
        }

        h.setBlock(BREWERY, block(side.breweryId()));
        BlockEntity brewery = h.getBlockEntity(BREWERY);
        String[] inputs = {"botania:incense_stick", "minecraft:nether_wart", "thaumaturge:bath_salts", "thaumaturge:amber"};
        for (String id : inputs) {
            if (!side.addToBrewery(brewery, new ItemStack(item(id)))) {
                h.fail("Brewery refused " + id);
                return;
            }
        }
        ServerLevel level = h.getLevel();
        BlockPos abs = h.absolutePos(BREWERY);
        AABB around = new AABB(abs).inflate(3);
        Item stick = item("botania:incense_stick");
        ItemStack[] made = {ItemStack.EMPTY};
        int[] ticks = {0};
        h.onEachTick(() -> {
            if (!made[0].isEmpty()) return;
            ticks[0]++;
            side.feedBrewery(brewery);
            List<ItemEntity> drops = level.getEntitiesOfClass(ItemEntity.class, around, e -> e.getItem().is(stick));
            for (ItemEntity drop : drops) {
                ItemStack s = drop.getItem();
                if (side.isSaneThoughts(s)) {
                    made[0] = s.copy();
                    drop.discard();
                    startBurn(h, side, made[0], ticks[0], variant);
                    return;
                }
            }
            if (ticks[0] == 200) {
                h.fail("Brewery made no Sane Thoughts incense stick in 200 ticks on " + variant);
            }
        });
    }

    private static void startBurn(GameTestHelper h, Side side, ItemStack stick, int brewTicks, String variant) {
        h.setBlock(PLATE, block("botania:incense_plate"));
        BlockEntity plate = h.getBlockEntity(PLATE);
        if (!side.plateAccepts(plate, stick)) {
            h.fail("Incense Plate refused the Sane Thoughts stick on " + variant);
            return;
        }
        ServerPlayer p = player(h, PLATE.east(2));
        side.lightPlate(plate, stick);
        int burn = timeLeft(plate);
        h.runAfterDelay(30, () -> {
            MobEffectInstance ward = p.getEffect(TTMobEffects.WARP_WARD);
            int left = timeLeft(plate);
            h.getLevel().getServer().getPlayerList().remove(p);
            if (ward == null) {
                h.fail("No Warp Ward from the burning Sane Thoughts incense on " + variant);
                return;
            }
            if (burn != -1 && burn != WARD_TICKS * BURN_MULTIPLIER) {
                h.fail("Incense burn time " + burn + ", expected " + WARD_TICKS * BURN_MULTIPLIER + " on " + variant);
                return;
            }
            LOG.info("[IncenseChecks] {}: brewed in {} ticks, burn {} ticks ({} h), {} left after 30, Warp Ward {} ticks amp {}",
                    variant, brewTicks, burn, burn / 72000.0, left, ward.getDuration(), ward.getAmplifier());
            h.succeed();
        });
    }
}
