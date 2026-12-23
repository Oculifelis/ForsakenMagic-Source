package com.forsakenmagic.loot;

import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.storage.loot.LootTable;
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
        Optional<ResourceKey<LootTable>> table = mob.getLootTable();
        if (table.isPresent() && !table.equals(mob.getType().getDefaultLootTable())) {
            OWN_TABLES.put(mob, table.get());
        } else {
            OWN_TABLES.remove(mob);
        }
    }

    public static void add(LivingDropsEvent event, int rolls) {
        LivingEntity dead = event.getEntity();
        // The same creatures vanilla lets drop loot: no babies, except monsters.
        if (rolls <= 0 || !(dead.level() instanceof ServerLevel level) || dead.isBaby() && !(dead instanceof Monster)
                || !level.getGameRules().get(GameRules.MOB_DROPS)) {
            return;
        }
        ResourceKey<LootTable> table = OWN_TABLES.getOrDefault(dead, dead.getLootTable().orElse(null));
        if (table == null) {
            return;
        }
        for (int i = 0; i < rolls; i++) {
            dead.dropFromLootTable(level, event.getSource(), event.isRecentlyHit(), table, stack -> {
                ItemEntity drop = new ItemEntity(level, dead.getX(), dead.getY(), dead.getZ(), stack);
                drop.setDefaultPickUpDelay();
                event.getDrops().add(drop);
            });
        }
    }
}
