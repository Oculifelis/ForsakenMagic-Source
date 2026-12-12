package com.forsakenmagic.compat;

import com.breakinblocks.neovitae.api.ritual.AreaDescriptor;
import com.breakinblocks.neovitae.ritual.EnumRuneType;
import com.breakinblocks.neovitae.ritual.IMasterRitualStone;
import com.breakinblocks.neovitae.ritual.Ritual;
import com.breakinblocks.neovitae.ritual.RitualComponent;
import com.breakinblocks.neovitae.ritual.RitualHelper;
import com.leclowndu93150.thaumaturge.api.warp.WarpHelper;
import com.leclowndu93150.thaumaturge.api.warp.WarpType;
import com.leclowndu93150.thaumaturge.registry.TTMobEffects;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;

/**
 * FM RitualSanity, "Plea of Delayed Insanity": each refresh (600 ticks, 15000 LP per player, in Neo Vitae's ritual_stats
 * data map) wards every player within 15 blocks against warp for one more refresh. Every fourth refresh a warded player
 * has 4 in 35 odds of 1-3 temporary warp anyway: delayed, not cured. If the network cannot pay for everyone, no one is
 * warded. The crystallos reagent that tripled the range is cut: Neo Vitae has no reagents.
 */
public class SanityRitual extends Ritual {
    static final String RANGE = "sanityRange";
    private int refreshes;

    public SanityRitual() {
        // FM: Rituals.registerRitual("SpiteSanity", 1, 20000, ...); Blood Magic 1.7's level 1 crystal is Neo Vitae's 0.
        super("sanity", 0, 20000, "ritual.forsakenmagic.sanity");
        addBlockRange(RANGE, new AreaDescriptor.Rectangle(new BlockPos(-15, -15, -15), 31, 31, 31));
    }

    @Override
    public void performRitual(IMasterRitualStone stone) {
        if (!NeoVitaeCompat.loaded()) {
            return;
        }
        RitualHelper.RitualContext ctx = RitualHelper.createContext(stone);
        if (ctx == null) {
            return;
        }
        List<Player> players = RitualHelper.getEntitiesInRange(ctx, this, RANGE, Player.class);
        int cost = getRefreshCost();
        if (players.isEmpty() || ctx.currentEV() < cost * players.size()) {
            return;
        }
        int refresh = getRefreshTime();
        boolean crazy = ++refreshes % 4 == 0;
        int warded = 0;
        for (Player player : players) {
            MobEffectInstance ward = player.getEffect(TTMobEffects.WARP_WARD);
            if (ward != null && ward.getDuration() > refresh) {
                continue;
            }
            player.addEffect(new MobEffectInstance(TTMobEffects.WARP_WARD, refresh + 2, 0, true, true));
            warded++;
            if (crazy && player instanceof ServerPlayer sp && player.getRandom().nextInt(35) <= 3) {
                WarpHelper.addWarp(sp, 1 + player.getRandom().nextInt(3), WarpType.TEMPORARY);
            }
        }
        if (warded > 0) {
            ctx.syphon(cost * warded);
        }
    }

    @Override
    public void gatherComponents(Consumer<RitualComponent> components) {
        // FM's layout: four pillars four blocks out, dusk/earth/dusk/air going up, a crossbar of earth and fire on top.
        // Blood Magic's dusk rune is Neo Vitae's tenebrae.
        int[][] arms = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int[] a : arms) {
            addRune(components, 4 * a[0], 1, 4 * a[1], EnumRuneType.TENEBRAE);
            addRune(components, 4 * a[0], 2, 4 * a[1], EnumRuneType.EARTH);
            addRune(components, 4 * a[0], 3, 4 * a[1], EnumRuneType.TENEBRAE);
            addRune(components, 4 * a[0], 4, 4 * a[1], EnumRuneType.AIR);
            addRune(components, 4 * a[0] + a[1], 4, 4 * a[1] + a[0], EnumRuneType.EARTH);
            addRune(components, 4 * a[0] - a[1], 4, 4 * a[1] - a[0], EnumRuneType.EARTH);
            addRune(components, 3 * a[0], 4, 3 * a[1], EnumRuneType.FIRE);
        }
    }

    @Override
    public Ritual getNewCopy() {
        return new SanityRitual();
    }
}
