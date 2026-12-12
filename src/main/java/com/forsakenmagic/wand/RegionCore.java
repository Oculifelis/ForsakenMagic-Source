package com.forsakenmagic.wand;

import com.forsakenmagic.data.FMTuning;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.wands.IWandRodOnUpdate;
import com.leclowndu93150.thaumaturge.content.wands.WandVisHelper;
import java.util.function.BiPredicate;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;

/**
 * Compat cores (new) that refill every primal to a share of capacity only where their wood belongs: the darkwood core
 * in the Twilight Forest, the undead core in the dark, the stellar, grongle, thunder and skyroot cores in their mods'
 * dimensions, the wisproot core high up under open sky, the void worm core in the End, and the timewood core anywhere,
 * but four times as often. Tuning: {@code <key>.interval_ticks} and {@code <key>.fill}.
 */
public final class RegionCore implements IWandRodOnUpdate {
    private final String key;
    private final BiPredicate<Player, Level> where;

    public RegionCore(String key, BiPredicate<Player, Level> where) {
        this.key = key;
        this.where = where;
    }

    @Override
    public void onUpdate(ItemStack wand, Player player) {
        Level level = player.level();
        if (level.isClientSide() || player.tickCount % (int) FMTuning.get(key + ".interval_ticks") != 0
                || !PartRules.rod(wand).allows(level) || !where.test(player, level)) {
            return;
        }
        int ceiling = (int) (WandVisHelper.capacityOf(wand) * FMTuning.get(key + ".fill"));
        for (ResourceKey<IAspect> primal : PartRules.rod(wand).aspects()) {
            if (WandVisHelper.storedIn(wand, primal) < ceiling) {
                WandVisHelper.topUpCentivis(wand, primal, Math.min(100, ceiling - WandVisHelper.storedIn(wand, primal)), true);
            }
        }
    }

    /** At or above {@code <key>.min_y} with open sky overhead, in any dimension. */
    public static BiPredicate<Player, Level> highUp(String key) {
        return (player, level) -> player.getY() >= FMTuning.get(key + ".min_y") && level.canSeeSky(player.blockPosition());
    }

    /** Twilight Forest's own dimension; never true without the mod. */
    public static boolean inTwilight(Player player, Level level) {
        return level.dimension().identifier().getNamespace().equals("twilightforest");
    }

    /** Any dimension the given mod registers; never true without the mod. */
    public static BiPredicate<Player, Level> inDimensionsOf(String modid) {
        return (player, level) -> level.dimension().identifier().getNamespace().equals(modid);
    }

    /** Standing in a biome with this tag (e.g. {@code minecraft:is_forest}). */
    public static BiPredicate<Player, Level> inBiomes(String tag) {
        TagKey<Biome> key = TagKey.create(Registries.BIOME, Identifier.parse(tag));
        return (player, level) -> level.getBiome(player.blockPosition()).is(key);
    }

    /** The End. */
    public static boolean inEnd(Player player, Level level) {
        return level.dimension() == Level.END;
    }

    /** Anywhere. */
    public static boolean anywhere(Player player, Level level) {
        return true;
    }

    /** Standing where the light (block or sky) is below the tuned level. */
    public static boolean inDark(Player player, Level level) {
        return level.getMaxLocalRawBrightness(player.blockPosition()) < FMTuning.get("undead_core.max_light");
    }
}
