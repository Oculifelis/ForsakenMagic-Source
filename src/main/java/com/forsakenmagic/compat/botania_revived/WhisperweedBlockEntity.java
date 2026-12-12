package com.forsakenmagic.compat.botania_revived;

import com.forsakenmagic.ForsakenMagic;
import com.forsakenmagic.data.FMTuning;
import com.leclowndu93150.thaumaturge.api.capability.IPlayerKnowledge;
import com.leclowndu93150.thaumaturge.api.capability.KnowledgeAccess;
import com.leclowndu93150.thaumaturge.api.capability.KnowledgeType;
import com.leclowndu93150.thaumaturge.api.research.IResearchCategory;
import com.leclowndu93150.thaumaturge.api.warp.WarpHelper;
import com.leclowndu93150.thaumaturge.api.warp.WarpType;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import velrondevs.botania.api.block_entity.FunctionalFlowerBlockEntity;
import velrondevs.botania.api.block_entity.RadiusDescriptor;

/**
 * FM SubTileWhisperweed: every 300 ticks with a full 6000 mana, one player in range learns 1-3 knowledge points, and
 * one time in five 1-3 more and 1-5 temporary warp. Each point goes to a random research category, as observation
 * (FM: a primal aspect, 22 in 25) or else theory (a compound aspect). A redstone signal stops it.
 */
public final class WhisperweedBlockEntity extends FunctionalFlowerBlockEntity {
    private static final ResourceKey<IResearchCategory> FALLBACK = ResourceKey.create(IResearchCategory.REGISTRY_KEY,
            ForsakenMagic.id("forsakenmagic"));
    private int ticks;

    public WhisperweedBlockEntity(BlockPos pos, BlockState state) {
        super(BotaniaContent.WHISPERWEED_BE.get(), pos, state);
    }

    @Override
    public void tickFlower() {
        if (!com.forsakenmagic.compat.BotaniaCompat.loaded()) {
            return;
        }
        super.tickFlower();
        ticks++;
        if (level == null || level.isClientSide() || redstoneSignal > 0) {
            return;
        }
        int cost = getMaxMana();
        if (getMana() < cost || ticks % (int) FMTuning.get("whisperweed.interval_ticks") != 0) {
            return;
        }
        int range = (int) FMTuning.get("whisperweed.range");
        List<ServerPlayer> players = level.getEntitiesOfClass(ServerPlayer.class, new AABB(getEffectivePos()).inflate(range));
        if (players.isEmpty()) {
            return;
        }
        RandomSource rand = level.random;
        ServerPlayer player = players.get(rand.nextInt(players.size()));
        int points = 1 + rand.nextInt(3);
        if (rand.nextDouble() < FMTuning.get("whisperweed.warp_chance")) {
            points += 1 + rand.nextInt(3);
            WarpHelper.addWarp(player, 1 + rand.nextInt((int) FMTuning.get("whisperweed.max_warp")), WarpType.TEMPORARY);
        }
        IPlayerKnowledge knowledge = KnowledgeAccess.of(player);
        if (knowledge != null) {
            List<ResourceKey<IResearchCategory>> categories = new ArrayList<>(level.registryAccess()
                    .registry(IResearchCategory.REGISTRY_KEY).map(r -> r.registryKeySet()).orElse(Set.of()));
            for (int i = 0; i < points; i++) {
                ResourceKey<IResearchCategory> category = categories.isEmpty() ? FALLBACK
                        : categories.get(rand.nextInt(categories.size()));
                KnowledgeType type = rand.nextDouble() < FMTuning.get("whisperweed.theory_chance")
                        ? KnowledgeType.THEORY : KnowledgeType.OBSERVATION;
                knowledge.addKnowledgePoints(type, category, 1);
            }
            knowledge.sync(player);
        }
        addMana(-cost);
        setChanged();
    }

    @Override
    public int getMaxMana() {
        return (int) FMTuning.get("whisperweed.mana_cost");
    }

    @Override
    public int getColor() {
        return 0x745380;
    }

    @Override
    public RadiusDescriptor getRadius() {
        return RadiusDescriptor.Rectangle.square(getEffectivePos(), (int) FMTuning.get("whisperweed.range"));
    }
}
