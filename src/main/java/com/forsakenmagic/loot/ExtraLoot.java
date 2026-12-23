package com.forsakenmagic.loot;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;

/** Extra rolls of a dead creature's own loot table. Its worn, held and picked-up gear is never repeated. */
public final class ExtraLoot {
    /** Tables of dying mobs that carry their own. A mob forgets its table once it has dropped from it. */
    private static final Map<LivingEntity, ResourceKey<LootTable>> OWN_TABLES = new WeakHashMap<>();

    private ExtraLoot() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, ExtraLoot::rememberTable);
    }

    private static void rememberTable(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof Mob mob) || mob.level().isClientSide()) {
            return;
        }
        ResourceKey<LootTable> table = mob.getLootTable();
        if (table != mob.getType().getDefaultLootTable()) {
            OWN_TABLES.put(mob, table);
        } else {
            OWN_TABLES.remove(mob);
        }
    }

    public static void add(LivingDropsEvent event, int rolls) {
        LivingEntity dead = event.getEntity();
        // The same creatures vanilla lets drop loot: no babies, except monsters.
        if (rolls <= 0 || !(dead.level() instanceof ServerLevel level) || dead.isBaby() && !(dead instanceof Monster)
                || !level.getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT)) {
            return;
        }
        // The parameters LivingEntity.dropFromLootTable uses; that method drops into the world instead of the event.
        DamageSource source = event.getSource();
        LootParams.Builder params = new LootParams.Builder(level)
                .withParameter(LootContextParams.THIS_ENTITY, dead)
                .withParameter(LootContextParams.ORIGIN, dead.position())
                .withParameter(LootContextParams.DAMAGE_SOURCE, source)
                .withOptionalParameter(LootContextParams.ATTACKING_ENTITY, source.getEntity())
                .withOptionalParameter(LootContextParams.DIRECT_ATTACKING_ENTITY, source.getDirectEntity());
        if (event.isRecentlyHit() && dead.getKillCredit() instanceof Player player) {
            params.withParameter(LootContextParams.LAST_DAMAGE_PLAYER, player).withLuck(player.getLuck());
        }
        LootParams built = params.create(LootContextParamSets.ENTITY);
        LootTable table = level.getServer().reloadableRegistries().getLootTable(OWN_TABLES.getOrDefault(dead, dead.getLootTable()));
        for (int i = 0; i < rolls; i++) {
            table.getRandomItems(built, dead.getLootTableSeed(), stack -> {
                ItemEntity drop = new ItemEntity(level, dead.getX(), dead.getY(), dead.getZ(), stack);
                drop.setDefaultPickUpDelay();
                event.getDrops().add(drop);
            });
        }
    }
}
